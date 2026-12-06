package com.silverpractice.backend.instructor;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.silverpractice.backend.link.LearnerLink;
import com.silverpractice.backend.practice.PracticeTestSupport;
import com.silverpractice.backend.user.User;

/** 9단계 SC-10 강사 결과 화면 (FR-INS-05~07, UC-16, UC-17, BR-14, BR-17, NFR-10) */
class InstructorResultsTest extends PracticeTestSupport {

	private String url() {
		return "/api/v1/instructor/learners/" + soonja.getId() + "/results";
	}

	@Test
	void 단계별_오류_힌트_소요_시간과_복습_대상_원래_연습과_복습을_구분해_보여준다() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		String original = startWithAssignment("solo", assignmentId).get("id").asString();
		clock.advance(Duration.ofSeconds(12));
		submit(original, "drink", "latte");
		clock.advance(Duration.ofSeconds(30));
		submit(original, "temperature", "ice");
		submit(original, "temperature", "ice");
		clock.advance(Duration.ofSeconds(18));
		submit(original, "temperature", "hot");
		submit(original, "size", "large");
		submit(original, "place", "dine-in");
		act(original, "explain", "confirm", null);
		submit(original, "confirm", null);
		complete(original);
		clock.advance(Duration.ofMinutes(5));
		String review = body(postJson("/api/v1/learner/sessions/" + original + "/reviews", Map.of("stepIds", List.of("temperature")), learner)
				.andReturn()).get("id").asString();
		clock.advance(Duration.ofSeconds(16));
		submit(review, "temperature", "hot");
		complete(review);

		getJson(url(), instructorSession)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.learner.id").value(String.valueOf(soonja.getId())))
				.andExpect(jsonPath("$.learner.name").value("김순자"))
				.andExpect(jsonPath("$.assignments", hasSize(1)))
				.andExpect(jsonPath("$.assignments[0].id").value(assignmentId))
				.andExpect(jsonPath("$.assignments[0].type").value("assigned"))
				.andExpect(jsonPath("$.assignments[0].scenarioTitle").value("카페 주문"))
				.andExpect(jsonPath("$.assignments[0].status").value("completed"))
				.andExpect(jsonPath("$.assignments[0].targetLabels[0].stepLabel").value("음료"))
				.andExpect(jsonPath("$.assignments[0].targetLabels[0].valueLabel").value("카페 라떼"))
				.andExpect(jsonPath("$.assignments[0].targetLabels", hasSize(4)))
				// 최신 세션이 먼저: 복습 → 원래 연습 (FR-INS-07)
				.andExpect(jsonPath("$.assignments[0].sessions[*].kind", contains("review", "practice")))
				.andExpect(jsonPath("$.assignments[0].sessions[0].originalSessionId").value(original))
				.andExpect(jsonPath("$.assignments[0].sessions[0].mode").value("solo"))
				.andExpect(jsonPath("$.assignments[0].sessions[0].steps", hasSize(1)))
				.andExpect(jsonPath("$.assignments[0].sessions[0].steps[0].elapsedMs").value(16000))
				.andExpect(jsonPath("$.assignments[0].sessions[1].originalSessionId").isEmpty())
				.andExpect(jsonPath("$.assignments[0].sessions[1].status").value("completed"))
				.andExpect(jsonPath("$.assignments[0].sessions[1].steps[*].stepId", contains("drink", "temperature", "size", "place", "confirm")))
				.andExpect(jsonPath("$.assignments[0].sessions[1].steps[0].elapsedMs").value(12000))
				.andExpect(jsonPath("$.assignments[0].sessions[1].steps[1].label").value("온도"))
				.andExpect(jsonPath("$.assignments[0].sessions[1].steps[1].errors").value(2))
				.andExpect(jsonPath("$.assignments[0].sessions[1].steps[1].hints").value(0))
				.andExpect(jsonPath("$.assignments[0].sessions[1].steps[1].elapsedMs").value(48000))
				.andExpect(jsonPath("$.assignments[0].sessions[1].steps[4].explains").value(1))
				.andExpect(jsonPath("$.assignments[0].sessions[1].steps[4].hints").value(0))
				// 복습 1회 깨끗 → 아직 대상 (연속 1)
				.andExpect(jsonPath("$.assignments[0].reviewSteps[0].stepId").value("temperature"))
				.andExpect(jsonPath("$.assignments[0].reviewSteps[0].label").value("온도"))
				.andExpect(jsonPath("$.assignments[0].reviewSteps[0].reasons[0].kind").value("errors"))
				.andExpect(jsonPath("$.assignments[0].reviewSteps[0].reasons[0].count").value(2));
	}

	@Test
	void 미시작_과제와_자율_연습도_보인다() throws Exception {
		assign("reservation", Map.of("date", "dec-4", "time", "18", "people", 2));
		String self = startSelf("follow", "cafe").get("id").asString();
		submit(self, "drink", "latte");
		act(self, "abort", null, null);

		getJson(url(), instructorSession)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assignments", hasSize(2)))
				.andExpect(jsonPath("$.assignments[0].type").value("self"))
				.andExpect(jsonPath("$.assignments[0].status").value("aborted"))
				.andExpect(jsonPath("$.assignments[0].sessions[0].status").value("aborted"))
				.andExpect(jsonPath("$.assignments[0].sessions[0].mode").value("follow"))
				.andExpect(jsonPath("$.assignments[0].sessions[0].endedAt").isEmpty())
				.andExpect(jsonPath("$.assignments[1].type").value("assigned"))
				.andExpect(jsonPath("$.assignments[1].status").value("not_started"))
				.andExpect(jsonPath("$.assignments[1].targetLabels[2].valueLabel").value("2명"))
				.andExpect(jsonPath("$.assignments[1].sessions", hasSize(0)))
				.andExpect(jsonPath("$.assignments[1].reviewSteps", hasSize(0)));
	}

	@Test
	void 연결되지_않은_강사는_볼_수_없다_BR14_NFR10() throws Exception {
		createInstructor("다른 강사", "TC0002", "1111");
		MockHttpSession other = login("TC0002", "1111");
		getJson(url(), other).andExpect(status().isForbidden());
		getJson("/api/v1/instructor/learners/99999/results", instructorSession).andExpect(status().isNotFound());
		getJson(url(), learner).andExpect(status().isForbidden());
	}

	@Test
	void 연결을_해제하면_강사는_더_볼_수_없지만_학습자는_기록을_본다_BR17() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		String id = startWithAssignment("solo", assignmentId).get("id").asString();
		passCafe(id);
		complete(id);
		deleteJson("/api/v1/instructor/learners/" + soonja.getId() + "/link", instructorSession).andExpect(status().isNoContent());

		getJson(url(), instructorSession).andExpect(status().isForbidden());
		getJson("/api/v1/learner/sessions", learner).andExpect(jsonPath("$.sessions", hasSize(1)));
		getJson("/api/v1/learner/sessions/" + id, learner).andExpect(status().isOk());
	}

	@Test
	void 다른_강사가_배정한_과제는_보이지_않는다() throws Exception {
		User other = createInstructor("다른 강사", "TC0002", "1111");
		linkRepository.save(LearnerLink.instructorLink(soonja, other, clock.instant()));
		MockHttpSession otherSession = login("TC0002", "1111");
		postJson("/api/v1/instructor/assignments",
				Map.of("scenarioId", "cafe", "targets", CAFE_TARGETS, "learnerIds", List.of(String.valueOf(soonja.getId()))), otherSession)
				.andExpect(status().isCreated());

		getJson(url(), instructorSession).andExpect(jsonPath("$.assignments", hasSize(0)));
		getJson(url(), otherSession).andExpect(jsonPath("$.assignments", hasSize(1)));
		getJson("/api/v1/instructor/learners", instructorSession)
				.andExpect(jsonPath("$.learners[0].assignmentCounts.not_started").value(0));
	}
}
