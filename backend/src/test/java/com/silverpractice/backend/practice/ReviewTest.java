package com.silverpractice.backend.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/** 7단계 SC-06 부분 복습 (UC-11, FR-REV-02~05, BR-09, BR-10, DR-04) */
class ReviewTest extends PracticeTestSupport {

	private String assignmentId;
	/** 표 6-2처럼 온도(오류 2)와 주문 확인(힌트 1)이 복습 대상이 된 원래 세션 */
	private String originalId;

	@BeforeEach
	void finishTable62Session() throws Exception {
		assignmentId = assign("cafe", CAFE_TARGETS);
		originalId = startWithAssignment("solo", assignmentId).get("id").asString();
		submit(originalId, "drink", "latte");
		submit(originalId, "temperature", "ice");
		submit(originalId, "temperature", "ice");
		submit(originalId, "temperature", "hot");
		submit(originalId, "size", "large");
		submit(originalId, "place", "dine-in");
		act(originalId, "hint", "confirm", null);
		submit(originalId, "confirm", null);
		complete(originalId);
	}

	private JsonNode startReview(String sessionId, List<String> stepIds) throws Exception {
		return body(postJson("/api/v1/learner/sessions/" + sessionId + "/reviews", Map.of("stepIds", stepIds), learner)
				.andExpect(status().isCreated()).andReturn());
	}

	private List<String> texts(JsonNode array) {
		List<String> result = new ArrayList<>();
		array.forEach(n -> result.add(n.isObject() ? n.get("stepId").asString() : n.asString()));
		return result;
	}

	@Test
	void 고른_단계를_원래_순서로_놓고_나머지는_목표값으로_미리_채운다_BR10_FR_REV_03_04() throws Exception {
		JsonNode review = startReview(originalId, List.of("confirm", "temperature"));
		assertThat(review.get("kind").asString()).isEqualTo("review");
		assertThat(review.get("mode").asString()).isEqualTo("solo");
		assertThat(review.get("originalSessionId").asString()).isEqualTo(originalId);
		assertThat(review.get("assignmentId").asString()).isEqualTo(assignmentId);
		assertThat(texts(review.get("stepIds"))).containsExactly("temperature", "confirm");
		assertThat(review.get("currentStepId").asString()).isEqualTo("temperature");
		assertThat(review.get("totalSteps").asInt()).isEqualTo(2);
		assertThat(review.get("prefilled").get("drink").asString()).isEqualTo("latte");
		assertThat(review.get("prefilled").get("size").asString()).isEqualTo("large");
		assertThat(review.get("prefilled").get("place").asString()).isEqualTo("dine-in");
		assertThat(review.get("prefilled").has("temperature")).isFalse();
		assertThat(review.get("answers").get("drink").asString()).isEqualTo("latte");
		JsonNode drink = review.get("prefilledSteps").get(0);
		assertThat(drink.get("stepId").asString()).isEqualTo("drink");
		assertThat(drink.get("label").asString()).isEqualTo("음료");
		assertThat(drink.get("valueLabel").asString()).isEqualTo("카페 라떼");
	}

	@Test
	void 복습_결과는_원래_연습과_구분해_저장하고_연속_횟수에_반영한다_BR09_FR_REV_05() throws Exception {
		String r1 = startReview(originalId, List.of("temperature", "confirm")).get("id").asString();
		submit(r1, "temperature", "hot");
		JsonNode judged = submit(r1, "confirm", null);
		assertThat(judged.get("judgement").get("correct").asBoolean()).isTrue();
		JsonNode result = complete(r1).get("result");
		assertThat(result.get("selectionApplied").asBoolean()).isTrue();
		assertThat(texts(result.get("reviewSteps"))).containsExactly("temperature", "confirm"); // 연속 1회로는 해제 안 됨

		// 원래 세션의 기록은 그대로
		JsonNode original = getSession(originalId);
		assertThat(stepRecord(original, "temperature").get("errors").asInt()).isEqualTo(2);
		assertThat(original.get("kind").asString()).isEqualTo("practice");

		// 두 번째 복습도 깨끗하면 해제 (복습으로 복습 대상을 해제할 수 있다)
		String r2 = startReview(r1, List.of("temperature", "confirm")).get("id").asString();
		assertThat(getSession(r2).get("originalSessionId").asString()).isEqualTo(originalId); // 항상 원래 연습을 가리킨다
		submit(r2, "temperature", "hot");
		submit(r2, "confirm", null);
		result = complete(r2).get("result");
		assertThat(result.get("reviewSteps")).isEmpty();
		assertThat(texts(result.get("releasedStepIds"))).containsExactly("temperature", "confirm");

		getJson("/api/v1/learner/sessions", learner)
				.andExpect(jsonPath("$.sessions[0].kind").value("review"))
				.andExpect(jsonPath("$.sessions[0].originalSessionId").value(originalId))
				.andExpect(jsonPath("$.sessions[2].kind").value("practice"));
		getJson("/api/v1/learner/home", learner).andExpect(jsonPath("$.assignments[0].reviewStepCount").value(0));
	}

	@Test
	void 복습_중_오류나_힌트가_있으면_연속_횟수를_0으로_되돌린다_BR09() throws Exception {
		String r1 = startReview(originalId, List.of("temperature")).get("id").asString();
		submit(r1, "temperature", "hot");
		complete(r1); // 연속 1
		String r2 = startReview(originalId, List.of("temperature")).get("id").asString();
		submit(r2, "temperature", "ice");
		submit(r2, "temperature", "hot");
		complete(r2); // 오류 1 → 연속 0
		String r3 = startReview(originalId, List.of("temperature")).get("id").asString();
		submit(r3, "temperature", "hot");
		JsonNode result = complete(r3).get("result"); // 연속 1 → 아직 대상
		assertThat(texts(result.get("reviewSteps"))).contains("temperature");
	}

	@Test
	void 확인_단계_없이_고른_단계만_마치면_완료할_수_있다() throws Exception {
		JsonNode review = startReview(originalId, List.of("temperature"));
		String id = review.get("id").asString();
		JsonNode r = submit(id, "temperature", "hot");
		assertThat(r.get("judgement").get("readyToComplete").asBoolean()).isTrue();
		assertThat(r.get("session").get("currentStepId").isNull()).isTrue();
		complete(id);
		// 복습 세션을 완료해도 과제 상태는 바뀌지 않는다
		getJson("/api/v1/learner/home", learner).andExpect(jsonPath("$.assignments[0].status").value("completed"));
	}

	@Test
	void 확인_단계를_복습할_때는_미리_채운_값으로_판정한다() throws Exception {
		String id = startReview(originalId, List.of("confirm")).get("id").asString();
		JsonNode session = getSession(id);
		assertThat(session.get("answers").size()).isEqualTo(4);
		JsonNode r = submit(id, "confirm", null);
		assertThat(r.get("judgement").get("correct").asBoolean()).isTrue();
	}

	@Test
	void 고른_단계가_없거나_3개를_넘거나_대상이_아니면_시작하지_않는다_UC11_A1() throws Exception {
		postJson("/api/v1/learner/sessions/" + originalId + "/reviews", Map.of("stepIds", List.of()), learner)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("STEPS_REQUIRED"));
		postJson("/api/v1/learner/sessions/" + originalId + "/reviews", Map.of("stepIds", List.of("drink")), learner)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("NOT_REVIEW_TARGET"))
				.andExpect(jsonPath("$.details.invalidStepIds[0]").value("drink"));
	}

	@Test
	void 대상이_3개를_넘으면_3개까지만_고를_수_있다_BR10() throws Exception {
		String id = startWithAssignment("solo", assignmentId).get("id").asString();
		for (String[] step : new String[][] { { "drink", "americano", "latte" }, { "temperature", "ice", "hot" }, { "size", "regular", "large" },
				{ "place", "take-out", "dine-in" } }) {
			submit(id, step[0], step[1]);
			submit(id, step[0], step[1]);
			submit(id, step[0], step[2]);
		}
		submit(id, "confirm", null);
		JsonNode result = complete(id).get("result");
		assertThat(texts(result.get("reviewSteps"))).containsExactly("drink", "temperature", "size", "place", "confirm");

		postJson("/api/v1/learner/sessions/" + id + "/reviews", Map.of("stepIds", List.of("drink", "temperature", "size", "place")), learner)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("TOO_MANY_STEPS"));
		JsonNode review = startReview(id, List.of("place", "drink", "size"));
		assertThat(texts(review.get("stepIds"))).containsExactly("drink", "size", "place");
	}

	@Test
	void 끝나지_않은_세션으로는_복습할_수_없다() throws Exception {
		String id = startWithAssignment("solo", assignmentId).get("id").asString();
		postJson("/api/v1/learner/sessions/" + id + "/reviews", Map.of("stepIds", List.of("temperature")), learner)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SESSION_NOT_COMPLETED"));
	}

	@Test
	void 복습_준비_정보는_서버_기록_기준의_복습_대상과_가장_최근_완료_세션을_준다_FR_REV_01() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		String first = soloCafeWithTemperatureErrors(assignmentId, 2, 0).get("id").asString();
		String second = soloCafeWithTemperatureErrors(assignmentId, 0, 0).get("id").asString();

		getJson("/api/v1/learner/review-plan?scenarioId=cafe&assignmentId=" + assignmentId, learner)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assignmentId").value(assignmentId))
				.andExpect(jsonPath("$.originalSessionId").value(second))
				.andExpect(jsonPath("$.reviewSteps[0].stepId").value("temperature"))
				.andExpect(jsonPath("$.reviewSteps[0].label").value("온도"))
				.andExpect(jsonPath("$.reviewSteps[0].reasons[0].kind").value("errors"))
				.andExpect(jsonPath("$.reviewSteps[0].reasons[0].count").value(2))
				// 두 번째 연습에서 오류 없이 한 번 해냄 (BR-05: 한 번 더 해내면 빠진다)
				.andExpect(jsonPath("$.reviewSteps[0].consecutiveCleanCount").value(1));
		assertThat(first).isNotEqualTo(second);
	}

	@Test
	void 과제_없이_한_연습은_자율_연습_과제로_찾고_없으면_빈_목록() throws Exception {
		getJson("/api/v1/learner/review-plan?scenarioId=cafe", learner)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assignmentId").isEmpty())
				.andExpect(jsonPath("$.originalSessionId").isEmpty())
				.andExpect(jsonPath("$.reviewSteps").isEmpty());

		String id = startSelf("solo", "cafe").get("id").asString();
		act(id, "hint", "drink", null);
		submit(id, "drink", "latte");
		submit(id, "temperature", "hot");
		submit(id, "size", "large");
		submit(id, "place", "dine-in");
		submit(id, "confirm", null);
		complete(id);

		getJson("/api/v1/learner/review-plan?scenarioId=cafe", learner)
				.andExpect(jsonPath("$.originalSessionId").value(id))
				.andExpect(jsonPath("$.reviewSteps[0].stepId").value("drink"))
				.andExpect(jsonPath("$.reviewSteps[0].reasons[0].kind").value("hints"));
		// 다른 시나리오의 과제 id를 섞으면 404
		String assignmentId = assign("reservation", Map.of("date", "dec-4", "time", "18", "people", 2));
		getJson("/api/v1/learner/review-plan?scenarioId=cafe&assignmentId=" + assignmentId, learner)
				.andExpect(status().isNotFound());
	}
}
