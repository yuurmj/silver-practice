package com.silverpractice.backend.instructor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import com.silverpractice.backend.assignment.Assignment;
import com.silverpractice.backend.assignment.AssignmentRepository;
import com.silverpractice.backend.assignment.AssignmentStatus;
import com.silverpractice.backend.support.IntegrationTestSupport;
import com.silverpractice.backend.user.User;

import tools.jackson.databind.JsonNode;

/** 2단계 SC-08 강사 홈 (FR-INS-01, 01A, 05, FR-ACC-02, BR-14, BR-17) */
class InstructorHomeTest extends IntegrationTestSupport {

	private static final Map<String, Object> CAFE_TARGETS = Map.of("drink", "latte", "temperature", "hot", "size", "large", "place", "dine-in");

	@Autowired
	private AssignmentRepository assignmentRepository;

	private MockHttpSession instructorSession;
	private User soonja;

	@BeforeEach
	void setUp() throws Exception {
		soonja = createLinkedLearner("김순자", "KA2817", "1234");
		instructorSession = loginInstructor();
	}

	@Test
	void 연결된_학습자_목록을_과제_상태별_개수와_함께_보여준다_FR_INS_05() throws Exception {
		Assignment notStarted = Assignment.assigned(soonja, instructor(), "cafe", CAFE_TARGETS, clock.instant());
		Assignment inProgress = Assignment.assigned(soonja, instructor(), "cafe", CAFE_TARGETS, clock.instant());
		inProgress.markInProgress();
		Assignment closed = Assignment.assigned(soonja, instructor(), "cafe", CAFE_TARGETS, clock.instant());
		closed.close(clock.instant());
		assignmentRepository.save(notStarted);
		assignmentRepository.save(inProgress);
		assignmentRepository.save(closed);

		getJson("/api/v1/instructor/learners", instructorSession)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.learners", hasSize(1)))
				.andExpect(jsonPath("$.learners[0].id").value(String.valueOf(soonja.getId())))
				.andExpect(jsonPath("$.learners[0].name").value("김순자"))
				.andExpect(jsonPath("$.learners[0].loginCode").value("KA2817"))
				.andExpect(jsonPath("$.learners[0].assignmentCounts.not_started").value(1))
				.andExpect(jsonPath("$.learners[0].assignmentCounts.in_progress").value(1))
				.andExpect(jsonPath("$.learners[0].assignmentCounts.aborted").value(0))
				.andExpect(jsonPath("$.learners[0].assignmentCounts.completed").value(0))
				.andExpect(jsonPath("$.learners[0].assignmentCounts.closed").doesNotExist())
				.andExpect(jsonPath("$.learners[0].reviewStepCount").value(0));
	}

	@Test
	void 다른_강사의_학습자는_목록에_없다_BR14() throws Exception {
		User other = createInstructor("다른 강사", "TC0002", "1111");
		userRepository.save(other);
		getJson("/api/v1/instructor/learners", login("TC0002", "1111"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.learners", hasSize(0)));
	}

	@Test
	void 학습자를_등록하면_로그인_코드를_발급하고_그_PIN으로_로그인된다_FR_ACC_02() throws Exception {
		JsonNode created = body(postJson("/api/v1/instructor/learners", Map.of("name", "  박영호 ", "pin", "4321"), instructorSession)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("박영호"))
				.andExpect(jsonPath("$.assignmentCounts.not_started").value(0))
				.andExpect(jsonPath("$.reviewStepCount").value(0))
				.andReturn());
		String code = created.get("loginCode").asString();
		assertThat(code).matches("[A-Z]{2}\\d{4}");

		login(code, "4321");
		getJson("/api/v1/instructor/learners", instructorSession).andExpect(jsonPath("$.learners", hasSize(2)));
	}

	@Test
	void 발급한_로그인_코드는_겹치지_않는다() throws Exception {
		Set<String> codes = new HashSet<>();
		codes.add("KA2817");
		for (int i = 0; i < 15; i++) {
			JsonNode created = body(postJson("/api/v1/instructor/learners", Map.of("name", "학습자" + i, "pin", "1234"), instructorSession)
					.andExpect(status().isCreated()).andReturn());
			assertThat(codes.add(created.get("loginCode").asString())).isTrue();
		}
	}

	@Test
	void 등록할_때_PIN은_숫자_4자리_이름은_필수() throws Exception {
		postJson("/api/v1/instructor/learners", Map.of("name", "박영호", "pin", "12a4"), instructorSession)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.message").value("PIN은 숫자 4자리로 입력해 주세요."));
		postJson("/api/v1/instructor/learners", Map.of("name", "  ", "pin", "1234"), instructorSession)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("학습자 이름을 입력해 주세요."));
	}

	@Test
	void PIN을_재지정하면_로그인_제한이_즉시_풀린다_FR_INS_01A_NFR12() throws Exception {
		for (int i = 0; i < 5; i++) {
			postJson("/api/v1/auth/login", Map.of("code", "KA2817", "pin", "0000"), null);
		}
		postJson("/api/v1/auth/login", Map.of("code", "KA2817", "pin", "1234"), null).andExpect(status().isTooManyRequests());

		// 이전과 같은 PIN으로도 재지정할 수 있다
		putJson("/api/v1/instructor/learners/" + soonja.getId() + "/pin", Map.of("pin", "1234"), instructorSession)
				.andExpect(status().isNoContent());
		postJson("/api/v1/auth/login", Map.of("code", "KA2817", "pin", "1234"), null).andExpect(status().isOk());

		putJson("/api/v1/instructor/learners/" + soonja.getId() + "/pin", Map.of("pin", "5678"), instructorSession)
				.andExpect(status().isNoContent());
		postJson("/api/v1/auth/login", Map.of("code", "KA2817", "pin", "1234"), null).andExpect(status().isUnauthorized());
		login("KA2817", "5678");
	}

	@Test
	void 연결되지_않은_학습자의_PIN은_403_없는_학습자는_404_BR14() throws Exception {
		createInstructor("다른 강사", "TC0002", "1111");
		MockHttpSession other = login("TC0002", "1111");
		putJson("/api/v1/instructor/learners/" + soonja.getId() + "/pin", Map.of("pin", "5678"), other)
				.andExpect(status().isForbidden());
		putJson("/api/v1/instructor/learners/99999/pin", Map.of("pin", "5678"), instructorSession)
				.andExpect(status().isNotFound());
		putJson("/api/v1/instructor/learners/abc/pin", Map.of("pin", "5678"), instructorSession)
				.andExpect(status().isNotFound());
		putJson("/api/v1/instructor/learners/" + instructor().getId() + "/pin", Map.of("pin", "5678"), instructorSession)
				.andExpect(status().isNotFound());
		putJson("/api/v1/instructor/learners/" + soonja.getId() + "/pin", Map.of("pin", "56789"), instructorSession)
				.andExpect(status().isBadRequest());
	}

	@Test
	void 연결을_해제하면_미완료_과제는_종료되고_완료_과제와_로그인은_남는다_BR17() throws Exception {
		Assignment open = assignmentRepository.save(Assignment.assigned(soonja, instructor(), "cafe", CAFE_TARGETS, clock.instant()));
		Assignment done = Assignment.assigned(soonja, instructor(), "cafe", CAFE_TARGETS, clock.instant());
		done.markCompleted(clock.instant());
		done = assignmentRepository.save(done);

		deleteJson("/api/v1/instructor/learners/" + soonja.getId() + "/link", instructorSession)
				.andExpect(status().isNoContent());

		assertThat(assignmentRepository.findById(open.getId()).orElseThrow().getStatus()).isEqualTo(AssignmentStatus.CLOSED);
		assertThat(assignmentRepository.findById(done.getId()).orElseThrow().getStatus()).isEqualTo(AssignmentStatus.COMPLETED);
		getJson("/api/v1/instructor/learners", instructorSession).andExpect(jsonPath("$.learners", hasSize(0)));

		// 해제 후에는 강사가 접근할 수 없다
		putJson("/api/v1/instructor/learners/" + soonja.getId() + "/pin", Map.of("pin", "5678"), instructorSession)
				.andExpect(status().isForbidden());
		// 해제를 한 번 더 보내도 성공하고 아무것도 바뀌지 않는다 (버튼 두 번 누름 대비)
		deleteJson("/api/v1/instructor/learners/" + soonja.getId() + "/link", instructorSession)
				.andExpect(status().isNoContent());
		assertThat(assignmentRepository.findById(done.getId()).orElseThrow().getStatus()).isEqualTo(AssignmentStatus.COMPLETED);
		// 학습자 계정과 기록은 그대로
		login("KA2817", "1234");
	}

	@Test
	void 연결된_적_없는_학습자는_해제해도_403_없는_학습자는_404() throws Exception {
		createInstructor("다른 강사", "TC0002", "1111");
		MockHttpSession other = login("TC0002", "1111");
		deleteJson("/api/v1/instructor/learners/" + soonja.getId() + "/link", other).andExpect(status().isForbidden());
		deleteJson("/api/v1/instructor/learners/99999/link", instructorSession).andExpect(status().isNotFound());
		// 다른 강사의 요청은 원래 연결에 영향이 없다
		getJson("/api/v1/instructor/learners", instructorSession).andExpect(jsonPath("$.learners", hasSize(1)));
	}

	@Test
	void 연결_해제와_과제_배정이_동시에_와도_끝나지_않은_과제가_남지_않는다_BR17() throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			for (int round = 0; round < 10; round++) {
				User learner = createLinkedLearner("동시" + round, "KB" + (1000 + round), "1234");
				String path = "/api/v1/instructor/learners/" + learner.getId() + "/link";
				Map<String, Object> body = Map.of("scenarioId", "cafe", "targets", CAFE_TARGETS,
						"learnerIds", List.of(String.valueOf(learner.getId())));
				CountDownLatch ready = new CountDownLatch(1);
				Future<Integer> unlink = pool.submit(() -> {
					ready.await();
					return deleteJson(path, instructorSession).andReturn().getResponse().getStatus();
				});
				Future<Integer> assign = pool.submit(() -> {
					ready.await();
					return postJson("/api/v1/instructor/assignments", body, instructorSession).andReturn().getResponse().getStatus();
				});
				ready.countDown();

				assertThat(unlink.get()).isEqualTo(204);
				// 배정이 먼저 처리되면 201(이후 해제로 종료), 해제가 먼저면 403
				assertThat(assign.get()).isIn(201, 403);
				assertThat(assignmentRepository.findAll().stream()
						.filter(a -> a.getLearner().getId().equals(learner.getId()))
						.map(Assignment::getStatus))
						.allMatch(s -> s == AssignmentStatus.CLOSED);
			}
		}
		finally {
			pool.shutdown();
		}
	}
}
