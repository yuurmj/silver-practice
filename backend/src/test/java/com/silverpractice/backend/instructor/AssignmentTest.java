package com.silverpractice.backend.instructor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import com.silverpractice.backend.assignment.Assignment;
import com.silverpractice.backend.assignment.AssignmentRepository;
import com.silverpractice.backend.assignment.AssignmentType;
import com.silverpractice.backend.support.IntegrationTestSupport;
import com.silverpractice.backend.user.User;

/** 3단계 SC-09 과제 배정 (UC-15, FR-INS-02~04, DR-01, BR-14) */
class AssignmentTest extends IntegrationTestSupport {

	static final Map<String, Object> CAFE_TARGETS = Map.of("drink", "latte", "temperature", "hot", "size", "large", "place", "dine-in");

	@Autowired
	private AssignmentRepository assignmentRepository;

	private MockHttpSession instructorSession;
	private User soonja;
	private User youngho;

	@BeforeEach
	void setUp() throws Exception {
		soonja = createLinkedLearner("김순자", "KA2817", "1234");
		youngho = createLinkedLearner("박영호", "KA2818", "1234");
		instructorSession = loginInstructor();
	}

	private Map<String, Object> request(String scenarioId, Map<String, Object> targets, List<String> learnerIds) {
		Map<String, Object> body = new HashMap<>();
		body.put("scenarioId", scenarioId);
		body.put("targets", targets);
		body.put("learnerIds", learnerIds);
		return body;
	}

	@Test
	void 시나리오_목록은_확인_단계를_뺀_목표_단계를_보여준다() throws Exception {
		getJson("/api/v1/instructor/scenarios", instructorSession)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.scenarios[0].id").value("cafe"))
				.andExpect(jsonPath("$.scenarios[0].title").value("카페 주문"))
				.andExpect(jsonPath("$.scenarios[0].steps[*].id", contains("drink", "temperature", "size", "place")))
				.andExpect(jsonPath("$.scenarios[0].steps[0].kind").value("choice"))
				.andExpect(jsonPath("$.scenarios[0].steps[0].label").value("음료"))
				.andExpect(jsonPath("$.scenarios[0].steps[0].options[1].value").value("latte"))
				.andExpect(jsonPath("$.scenarios[0].steps[0].options[1].label").value("카페 라떼"))
				.andExpect(jsonPath("$.scenarios[0].steps[0].min").doesNotExist())
				.andExpect(jsonPath("$.scenarios[1].id").value("reservation"))
				.andExpect(jsonPath("$.scenarios[1].steps[0].type").value("date-choice"))
				.andExpect(jsonPath("$.scenarios[1].steps[2].id").value("people"))
				.andExpect(jsonPath("$.scenarios[1].steps[2].kind").value("count"))
				.andExpect(jsonPath("$.scenarios[1].steps[2].min").value(1))
				.andExpect(jsonPath("$.scenarios[1].steps[2].max").value(10))
				.andExpect(jsonPath("$.scenarios[1].steps[2].options").doesNotExist());
	}

	@Test
	void 여러_학습자에게_과제를_배정하고_목표값을_과제에_저장한다_DR01() throws Exception {
		postJson("/api/v1/instructor/assignments",
				request("cafe", CAFE_TARGETS, List.of(String.valueOf(soonja.getId()), String.valueOf(youngho.getId()))), instructorSession)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.assignments", hasSize(2)))
				.andExpect(jsonPath("$.assignments[0].learnerId").value(String.valueOf(soonja.getId())))
				.andExpect(jsonPath("$.assignments[0].status").value("not_started"))
				.andExpect(jsonPath("$.assignments[0].id").isString());

		List<Assignment> saved = assignmentRepository.findAll();
		assertThat(saved).hasSize(2);
		assertThat(saved).allSatisfy(a -> {
			assertThat(a.getType()).isEqualTo(AssignmentType.ASSIGNED);
			assertThat(a.getTargets()).isEqualTo(CAFE_TARGETS);
			assertThat(a.getInstructor().getId()).isEqualTo(instructor().getId());
		});

		getJson("/api/v1/instructor/learners", instructorSession)
				.andExpect(jsonPath("$.learners[0].assignmentCounts.not_started").value(1));
	}

	@Test
	void 같은_시나리오라도_목표가_다른_과제를_배정할_수_있다_예약_인원은_숫자() throws Exception {
		postJson("/api/v1/instructor/assignments",
				request("reservation", Map.of("date", "dec-3", "time", "11", "people", 4), List.of(String.valueOf(soonja.getId()))), instructorSession)
				.andExpect(status().isCreated());
		postJson("/api/v1/instructor/assignments",
				request("reservation", Map.of("date", "dec-5", "time", "19", "people", 2), List.of(String.valueOf(soonja.getId()))), instructorSession)
				.andExpect(status().isCreated());
		assertThat(assignmentRepository.findAll()).extracting(a -> a.getTargets().get("people")).containsExactlyInAnyOrder(4, 2);
	}

	@Test
	void 목표값이_빠진_단계가_있으면_저장하지_않고_누락_단계를_알린다_FR_INS_04() throws Exception {
		postJson("/api/v1/instructor/assignments",
				request("cafe", Map.of("drink", "latte", "temperature", "hot"), List.of(String.valueOf(soonja.getId()))), instructorSession)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("MISSING_TARGETS"))
				.andExpect(jsonPath("$.message").value("단계별 목표를 선택해 주세요."))
				.andExpect(jsonPath("$.details.missingStepIds", contains("size", "place")));
		assertThat(assignmentRepository.count()).isZero();
	}

	@Test
	void 선택지에_없는_목표값은_거부한다() throws Exception {
		Map<String, Object> bad = new HashMap<>(CAFE_TARGETS);
		bad.put("size", "huge");
		postJson("/api/v1/instructor/assignments", request("cafe", bad, List.of(String.valueOf(soonja.getId()))), instructorSession)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_TARGETS"))
				.andExpect(jsonPath("$.details.invalidStepIds", contains("size")));
	}

	@Test
	void 시나리오나_학습자를_고르지_않으면_400() throws Exception {
		postJson("/api/v1/instructor/assignments", request("nothing", CAFE_TARGETS, List.of(String.valueOf(soonja.getId()))), instructorSession)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("SCENARIO_REQUIRED"));
		postJson("/api/v1/instructor/assignments", request("cafe", CAFE_TARGETS, List.of()), instructorSession)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("LEARNERS_REQUIRED"));
	}

	@Test
	void 연결되지_않은_학습자가_섞이면_403이고_아무에게도_배정하지_않는다_BR14_E1() throws Exception {
		createInstructor("다른 강사", "TC0002", "1111");
		MockHttpSession other = login("TC0002", "1111");
		postJson("/api/v1/instructor/assignments", request("cafe", CAFE_TARGETS, List.of(String.valueOf(soonja.getId()))), other)
				.andExpect(status().isForbidden());

		deleteJson("/api/v1/instructor/learners/" + youngho.getId() + "/link", instructorSession);
		postJson("/api/v1/instructor/assignments",
				request("cafe", CAFE_TARGETS, List.of(String.valueOf(soonja.getId()), String.valueOf(youngho.getId()))), instructorSession)
				.andExpect(status().isForbidden());
		assertThat(assignmentRepository.count()).isZero();
	}

	@Test
	void 같은_목표의_미완료_과제가_있으면_알리고_강사가_원하면_배정한다_UC15_A2() throws Exception {
		List<String> ids = List.of(String.valueOf(soonja.getId()), String.valueOf(youngho.getId()));
		postJson("/api/v1/instructor/assignments", request("cafe", CAFE_TARGETS, List.of(String.valueOf(soonja.getId()))), instructorSession)
				.andExpect(status().isCreated());

		postJson("/api/v1/instructor/assignments", request("cafe", CAFE_TARGETS, ids), instructorSession)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("DUPLICATE_ASSIGNMENT"))
				.andExpect(jsonPath("$.details.duplicateLearnerIds", contains(String.valueOf(soonja.getId()))));
		assertThat(assignmentRepository.count()).isEqualTo(1);

		Map<String, Object> again = request("cafe", CAFE_TARGETS, ids);
		again.put("allowDuplicate", true);
		postJson("/api/v1/instructor/assignments", again, instructorSession)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.assignments", hasSize(2)));
		assertThat(assignmentRepository.count()).isEqualTo(3);
	}
}
