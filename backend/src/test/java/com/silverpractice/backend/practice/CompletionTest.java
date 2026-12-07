package com.silverpractice.backend.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/** 6단계 SC-05 결과: 연습 완료와 복습 대상 선정·해제 (FR-PRC-09, FR-RES-01, FR-REV-01, BR-03, BR-05, BR-06, NFR-14) */
class CompletionTest extends PracticeTestSupport {

	private int profileCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM weak_step_profile", Integer.class);
	}

	private List<String> ids(JsonNode array) {
		List<String> result = new ArrayList<>();
		array.forEach(n -> result.add(n.isObject() ? n.get("stepId").asString() : n.asString()));
		return result;
	}

	@Test
	void 표_6_2_예시를_완료하면_온도와_주문_확인이_복습_대상이_된다_BR03() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		String id = startWithAssignment("solo", assignmentId).get("id").asString();
		act(id, "select", "drink", "americano");
		act(id, "select", "drink", "latte");
		submit(id, "drink", "latte");
		submit(id, "temperature", "ice");
		submit(id, "temperature", "ice");
		submit(id, "temperature", "hot");
		submit(id, "size", "regular");
		submit(id, "size", "large");
		act(id, "idle", "place", null);
		submit(id, "place", "dine-in");
		act(id, "hint", "confirm", null);
		submit(id, "confirm", null);

		JsonNode session = complete(id);
		assertThat(session.get("status").asString()).isEqualTo("completed");
		assertThat(session.get("endedAt").isNull()).isFalse();
		assertThat(session.get("readyToComplete").asBoolean()).isFalse();
		JsonNode result = session.get("result");
		assertThat(result.get("selectionApplied").asBoolean()).isTrue();
		assertThat(ids(result.get("reviewSteps"))).containsExactly("temperature", "confirm");
		assertThat(ids(result.get("selectedStepIds"))).containsExactly("temperature", "confirm");
		assertThat(result.get("reviewSteps").get(0).get("label").asString()).isEqualTo("온도");
		assertThat(result.get("reviewSteps").get(0).get("reasons").get(0).get("kind").asString()).isEqualTo("errors");
		assertThat(result.get("reviewSteps").get(0).get("reasons").get(0).get("count").asInt()).isEqualTo(2);
		assertThat(result.get("reviewSteps").get(1).get("reasons").get(0).get("kind").asString()).isEqualTo("hints");
		assertThat(result.get("reviewSteps").get(1).get("reasons").get(0).get("count").asInt()).isEqualTo(1);

		// 세션 조회로도 같은 결과를 본다 (연습 기록에서 다시 열기)
		assertThat(ids(getSession(id).get("result").get("reviewSteps"))).containsExactly("temperature", "confirm");

		getJson("/api/v1/learner/home", learner)
				.andExpect(jsonPath("$.assignments[0].status").value("completed"))
				.andExpect(jsonPath("$.assignments[0].resumableSession").isEmpty())
				.andExpect(jsonPath("$.assignments[0].reviewStepCount").value(2));
		getJson("/api/v1/instructor/learners", instructorSession)
				.andExpect(jsonPath("$.learners[0].assignmentCounts.completed").value(1))
				.andExpect(jsonPath("$.learners[0].reviewStepCount").value(2));
	}

	@Test
	void 따라_하기_결과는_복습_대상을_고르지_않는다_BR06_UC10_A2() throws Exception {
		String id = startSelf("follow", "cafe").get("id").asString();
		submit(id, "drink", "americano");
		submit(id, "drink", "americano");
		act(id, "hint", "drink", null);
		submit(id, "drink", "latte");
		submit(id, "temperature", "hot");
		submit(id, "size", "large");
		submit(id, "place", "dine-in");
		submit(id, "confirm", null);
		JsonNode result = complete(id).get("result");
		assertThat(result.get("selectionApplied").asBoolean()).isFalse();
		assertThat(result.get("reviewSteps")).isEmpty();
		assertThat(profileCount()).isZero();
	}

	@Test
	void 완료_요청을_여러_번_보내도_한_번만_반영한다_NFR14() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		String id = startWithAssignment("solo", assignmentId).get("id").asString();
		submit(id, "drink", "latte");
		submit(id, "temperature", "ice");
		submit(id, "temperature", "ice");
		submit(id, "temperature", "hot");
		submit(id, "size", "large");
		submit(id, "place", "dine-in");
		submit(id, "confirm", null);

		JsonNode first = complete(id);
		clock.advance(java.time.Duration.ofMinutes(1));
		JsonNode second = complete(id);
		JsonNode third = complete(id);
		assertThat(second.get("result")).isEqualTo(first.get("result"));
		assertThat(third.get("endedAt")).isEqualTo(first.get("endedAt"));
		assertThat(profileCount()).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT consecutive_clean_count FROM weak_step_profile", Integer.class)).isZero();
	}

	@Test
	void 완료_요청이_동시에_와도_한_번만_반영한다_NFR14() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		String id = startWithAssignment("solo", assignmentId).get("id").asString();
		submit(id, "drink", "latte");
		submit(id, "temperature", "ice");
		submit(id, "temperature", "ice");
		submit(id, "temperature", "hot");
		submit(id, "size", "large");
		submit(id, "place", "dine-in");
		submit(id, "confirm", null);

		int threads = 4;
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		CountDownLatch ready = new CountDownLatch(1);
		List<Future<Integer>> results = new ArrayList<>();
		for (int i = 0; i < threads; i++) {
			Callable<Integer> call = () -> {
				ready.await();
				return putJson("/api/v1/learner/sessions/" + id + "/completion", null, learner).andReturn().getResponse().getStatus();
			};
			results.add(pool.submit(call));
		}
		ready.countDown();
		for (Future<Integer> r : results) {
			assertThat(r.get()).isEqualTo(200);
		}
		pool.shutdown();
		assertThat(profileCount()).isEqualTo(1);
		assertThat(getSession(id).get("status").asString()).isEqualTo("completed");
	}

	@Test
	void 남은_단계가_있거나_중단된_세션은_완료할_수_없다() throws Exception {
		String id = startSelf("solo", "cafe").get("id").asString();
		submit(id, "drink", "latte");
		putJson("/api/v1/learner/sessions/" + id + "/completion", null, learner)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SESSION_NOT_FINISHED"))
				.andExpect(jsonPath("$.details.currentStepId").value("temperature"));
		act(id, "abort", null, null);
		putJson("/api/v1/learner/sessions/" + id + "/completion", null, learner)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SESSION_ABORTED"));
	}

	@Test
	void 완료한_세션은_더_진행할_수_없다() throws Exception {
		String id = startSelf("solo", "cafe").get("id").asString();
		passCafe(id);
		complete(id);
		patchJson("/api/v1/learner/sessions/" + id, Map.of("action", "hint"), learner)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SESSION_COMPLETED"));
		patchJson("/api/v1/learner/sessions/" + id, Map.of("action", "abort"), learner)
				.andExpect(status().isConflict());
	}

	@Test
	void 혼자_하기를_오류_힌트_없이_2회_연속하면_해제된다_BR05() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		JsonNode r1 = soloCafeWithTemperatureErrors(assignmentId, 2, 0).get("result");
		assertThat(ids(r1.get("reviewSteps"))).containsExactly("temperature");

		JsonNode r2 = soloCafeWithTemperatureErrors(assignmentId, 0, 0).get("result");
		assertThat(ids(r2.get("reviewSteps"))).containsExactly("temperature"); // 한 번의 성공으로는 해제하지 않음
		assertThat(ids(r2.get("releasedStepIds"))).isEmpty();

		JsonNode r3 = soloCafeWithTemperatureErrors(assignmentId, 0, 0).get("result");
		assertThat(ids(r3.get("reviewSteps"))).isEmpty();
		assertThat(ids(r3.get("releasedStepIds"))).containsExactly("temperature");
		getJson("/api/v1/learner/home", learner).andExpect(jsonPath("$.assignments[0].reviewStepCount").value(0));
	}

	@Test
	void 오류_1회는_대상_선정은_아니지만_연속_횟수를_끊는다_BR05() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		soloCafeWithTemperatureErrors(assignmentId, 0, 1); // 힌트 1회 → 대상
		soloCafeWithTemperatureErrors(assignmentId, 0, 0); // 연속 1
		soloCafeWithTemperatureErrors(assignmentId, 1, 0); // 오류 1회 → 연속 0, 대상 유지
		JsonNode r = soloCafeWithTemperatureErrors(assignmentId, 0, 0).get("result"); // 연속 1
		assertThat(ids(r.get("reviewSteps"))).containsExactly("temperature");
		r = soloCafeWithTemperatureErrors(assignmentId, 0, 0).get("result"); // 연속 2 → 해제
		assertThat(ids(r.get("reviewSteps"))).isEmpty();
	}

	@Test
	void 따라_하기_성공은_해제_연속_횟수에_넣지_않는다_BR06() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		soloCafeWithTemperatureErrors(assignmentId, 2, 0);
		String follow = startWithAssignment("follow", assignmentId).get("id").asString();
		passCafe(follow);
		complete(follow);
		JsonNode r = soloCafeWithTemperatureErrors(assignmentId, 0, 0).get("result");
		assertThat(ids(r.get("reviewSteps"))).containsExactly("temperature");
	}

	@Test
	void 과제가_다르면_복습_대상도_따로_센다_BR05() throws Exception {
		String a1 = assign("cafe", CAFE_TARGETS);
		String a2 = assign("cafe", Map.of("drink", "americano", "temperature", "ice", "size", "regular", "place", "take-out"));
		soloCafeWithTemperatureErrors(a1, 2, 0);
		assertThat(profileCount()).isEqualTo(1);
		String id = startWithAssignment("solo", a2).get("id").asString();
		submit(id, "drink", "americano");
		submit(id, "temperature", "ice");
		submit(id, "size", "regular");
		submit(id, "place", "take-out");
		submit(id, "confirm", null);
		assertThat(complete(id).get("result").get("reviewSteps")).isEmpty();
	}
}
