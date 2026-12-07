package com.silverpractice.backend.learner;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.silverpractice.backend.support.IntegrationTestSupport;
import com.silverpractice.backend.user.User;

/** 4단계 SC-02 학습자 홈 (FR-SCN-01) */
class LearnerHomeTest extends IntegrationTestSupport {

	private User soonja;
	private MockHttpSession learnerSession;
	private MockHttpSession instructorSession;

	@BeforeEach
	void setUp() throws Exception {
		soonja = createLinkedLearner("김순자", "KA2817", "1234");
		learnerSession = login("KA2817", "1234");
		instructorSession = loginInstructor();
	}

	private void assign(String scenarioId, Map<String, Object> targets) throws Exception {
		postJson("/api/v1/instructor/assignments",
				Map.of("scenarioId", scenarioId, "targets", targets, "learnerIds", List.of(String.valueOf(soonja.getId()))), instructorSession)
				.andExpect(status().isCreated());
	}

	@Test
	void 과제가_없으면_이름과_활성_시나리오_목록만_보인다() throws Exception {
		getJson("/api/v1/learner/home", learnerSession)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("김순자"))
				.andExpect(jsonPath("$.assignments", hasSize(0)))
				.andExpect(jsonPath("$.otherScenarios[0].id").value("cafe"))
				.andExpect(jsonPath("$.otherScenarios[0].title").value("카페 주문"))
				.andExpect(jsonPath("$.otherScenarios[0].subtitle").value("5단계"))
				.andExpect(jsonPath("$.otherScenarios[0].selfAssignmentId").isEmpty())
				.andExpect(jsonPath("$.otherScenarios[0].reviewStepCount").value(0))
				.andExpect(jsonPath("$.otherScenarios[1].id").value("reservation"));
	}

	@Test
	void 배정된_과제를_목표_요약과_함께_최신순으로_보여준다() throws Exception {
		assign("cafe", Map.of("drink", "latte", "temperature", "hot", "size", "large", "place", "dine-in"));
		clock.advance(java.time.Duration.ofMinutes(1));
		assign("reservation", Map.of("date", "dec-4", "time", "18", "people", 2));

		getJson("/api/v1/learner/home", learnerSession)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assignments", hasSize(2)))
				.andExpect(jsonPath("$.assignments[0].scenarioId").value("reservation"))
				.andExpect(jsonPath("$.assignments[0].title").value("식당 예약"))
				.andExpect(jsonPath("$.assignments[0].task").value("12월 4일 (목) · 오후 6시 · 2명"))
				.andExpect(jsonPath("$.assignments[1].scenarioId").value("cafe"))
				.andExpect(jsonPath("$.assignments[1].summaryLines", contains("카페 라떼", "따뜻하게 (HOT)", "큰 것", "매장에서 마시기")))
				.andExpect(jsonPath("$.assignments[1].status").value("not_started"))
				.andExpect(jsonPath("$.assignments[1].instructorName").value("개발용 강사"))
				.andExpect(jsonPath("$.assignments[1].assignmentId").isString())
				.andExpect(jsonPath("$.assignments[1].resumableSession").isEmpty())
				.andExpect(jsonPath("$.assignments[1].reviewStepCount").value(0));
	}

	@Test
	void 연결_해제로_종료된_과제는_보이지_않는다_BR17() throws Exception {
		assign("cafe", Map.of("drink", "latte", "temperature", "hot", "size", "large", "place", "dine-in"));
		deleteJson("/api/v1/instructor/learners/" + soonja.getId() + "/link", instructorSession);
		getJson("/api/v1/learner/home", learnerSession)
				.andExpect(jsonPath("$.assignments", hasSize(0)))
				.andExpect(jsonPath("$.otherScenarios", hasSize(3)));
	}
}
