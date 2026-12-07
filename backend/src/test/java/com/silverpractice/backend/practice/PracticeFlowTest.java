package com.silverpractice.backend.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import tools.jackson.databind.JsonNode;

/** 5단계 SC-03 연습 화면, SC-04 확인 화면 (UC-03, UC-04, UC-07, UC-08, BR-01, BR-02, BR-07, BR-08, NFR-13) */
class PracticeFlowTest extends PracticeTestSupport {

	// ---- 연습 시나리오 조회 ----

	@Test
	void 과제_없이_고르면_기본_목표로_채운_시나리오를_준다_FR_SCN_04() throws Exception {
		getJson("/api/v1/learner/scenarios/cafe", learner)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value("cafe"))
				.andExpect(jsonPath("$.name").value("카페 주문"))
				.andExpect(jsonPath("$.assignmentId").isEmpty())
				.andExpect(jsonPath("$.assignmentType").value("self"))
				.andExpect(jsonPath("$.task").value("카페 라떼 · 따뜻하게 (HOT) · 큰 것 · 매장에서 마시기"))
				.andExpect(jsonPath("$.steps", hasSize(5)))
				.andExpect(jsonPath("$.steps[0].kind").value("choice"))
				.andExpect(jsonPath("$.steps[0].correctId").value("latte"))
				.andExpect(jsonPath("$.steps[0].hint").value("‘카페 라떼’ 칸을 누르면 아래 다음 버튼이 켜져요"))
				.andExpect(jsonPath("$.steps[0].options[1].title").value("카페 라떼"))
				.andExpect(jsonPath("$.steps[0].layout").value("row2"))
				.andExpect(jsonPath("$.steps[0].target").doesNotExist())
				.andExpect(jsonPath("$.steps[4].kind").value("confirm"))
				.andExpect(jsonPath("$.steps[4].confirmLabel").value("이대로 주문하기"));

		getJson("/api/v1/learner/scenarios/reservation", learner)
				.andExpect(jsonPath("$.steps[2].kind").value("count"))
				.andExpect(jsonPath("$.steps[2].target").value(2))
				.andExpect(jsonPath("$.steps[2].start").value(1))
				.andExpect(jsonPath("$.steps[2].unit").value("명"))
				.andExpect(jsonPath("$.steps[2].correctId").doesNotExist());
	}

	@Test
	void 과제를_고르면_그_과제의_목표값으로_채운다_DR01_FR_SCN_03() throws Exception {
		String assignmentId = assign("cafe", Map.of("drink", "americano", "temperature", "ice", "size", "regular", "place", "take-out"));
		getJson("/api/v1/learner/scenarios/cafe?assignmentId=" + assignmentId, learner)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assignmentId").value(assignmentId))
				.andExpect(jsonPath("$.assignmentType").value("assigned"))
				.andExpect(jsonPath("$.targets.drink").value("americano"))
				.andExpect(jsonPath("$.steps[0].correctId").value("americano"))
				.andExpect(jsonPath("$.steps[0].coach.body").value("할 일에 적힌 ‘아메리카노’ 칸을 눌러 주세요."))
				.andExpect(jsonPath("$.task").value("아메리카노 · 차갑게 (ICE) · 보통 · 포장해서 가져가기"));

		getJson("/api/v1/learner/scenarios/reservation?assignmentId=" + assignmentId, learner)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("SCENARIO_MISMATCH"));
		getJson("/api/v1/learner/scenarios/nothing", learner).andExpect(status().isNotFound());
	}

	@Test
	void 다른_학습자의_과제와_세션은_404() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		String sessionId = startWithAssignment("solo", assignmentId).get("id").asString();

		createLinkedLearner("박영호", "KA2818", "1234");
		MockHttpSession other = login("KA2818", "1234");
		getJson("/api/v1/learner/scenarios/cafe?assignmentId=" + assignmentId, other).andExpect(status().isNotFound());
		getJson("/api/v1/learner/sessions/" + sessionId, other).andExpect(status().isNotFound());
		postJson("/api/v1/learner/sessions", Map.of("mode", "solo", "assignmentId", assignmentId), other).andExpect(status().isNotFound());
		patchJson("/api/v1/learner/sessions/" + sessionId, Map.of("action", "hint"), other).andExpect(status().isNotFound());
	}

	// ---- 연습 시작 ----

	@Test
	void 과제로_연습을_시작하면_첫_단계와_순서를_준다_FR_PRC_08() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		JsonNode session = startWithAssignment("follow", assignmentId);
		assertThat(session.get("status").asString()).isEqualTo("in_progress");
		assertThat(session.get("mode").asString()).isEqualTo("follow");
		assertThat(session.get("kind").asString()).isEqualTo("practice");
		assertThat(session.get("assignmentId").asString()).isEqualTo(assignmentId);
		assertThat(session.get("currentStepId").asString()).isEqualTo("drink");
		assertThat(session.get("currentStepIndex").asInt()).isZero();
		assertThat(session.get("totalSteps").asInt()).isEqualTo(5);
		assertThat(session.get("readyToComplete").asBoolean()).isFalse();

		getJson("/api/v1/learner/home", learner)
				.andExpect(jsonPath("$.assignments[0].status").value("in_progress"))
				.andExpect(jsonPath("$.assignments[0].resumableSession.id").value(session.get("id").asString()));
	}

	@Test
	void 과제_없이_같은_시나리오를_다시_연습하면_같은_자율_연습_과제를_쓴다_DR07() throws Exception {
		String first = startSelf("solo", "cafe").get("assignmentId").asString();
		String second = startSelf("follow", "cafe").get("assignmentId").asString();
		assertThat(second).isEqualTo(first);
		assertThat(startSelf("solo", "reservation").get("assignmentId").asString()).isNotEqualTo(first);

		getJson("/api/v1/learner/home", learner)
				.andExpect(jsonPath("$.assignments", hasSize(0)))
				.andExpect(jsonPath("$.otherScenarios[0].selfAssignmentId").value(first));
		getJson("/api/v1/learner/scenarios/cafe", learner).andExpect(jsonPath("$.assignmentId").value(first));
	}

	@Test
	void 시작_요청_검증() throws Exception {
		postJson("/api/v1/learner/sessions", Map.of("mode", "fast", "scenarioId", "cafe"), learner)
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MODE_REQUIRED"));
		postJson("/api/v1/learner/sessions", Map.of("mode", "solo"), learner)
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("TARGET_REQUIRED"));
		postJson("/api/v1/learner/sessions", Map.of("mode", "solo", "scenarioId", "nothing"), learner)
				.andExpect(status().isNotFound());
	}

	@Test
	void 연결_해제로_종료된_과제로는_시작할_수_없다_BR17() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		deleteJson("/api/v1/instructor/learners/" + soonja.getId() + "/link", instructorSession);
		postJson("/api/v1/learner/sessions", Map.of("mode", "solo", "assignmentId", assignmentId), learner)
				.andExpect(status().isNotFound());
	}

	// ---- 판정과 기록 ----

	@Test
	void 표_6_2_예시대로_수행하면_단계별로_구분해_기록한다_BR01_BR02_BR07_FR_PRC_05() throws Exception {
		String id = startSelf("solo", "cafe").get("id").asString();

		// 음료: 제출 전에 선택을 세 번 바꾼 뒤 목표대로 제출 → 오류 0 (BR-02)
		act(id, "select", "drink", "americano");
		act(id, "select", "drink", "latte");
		act(id, "select", "drink", "americano");
		JsonNode r = submit(id, "drink", "latte");
		assertThat(r.get("judgement").get("correct").asBoolean()).isTrue();
		assertThat(r.get("judgement").get("nextStepId").asString()).isEqualTo("temperature");

		// 온도: 목표와 다른 값을 두 번 제출한 뒤 통과 → 오류 2 (BR-01)
		r = submit(id, "temperature", "ice");
		assertThat(r.get("judgement").get("correct").asBoolean()).isFalse();
		assertThat(r.get("judgement").get("nextStepId").asString()).isEqualTo("temperature");
		assertThat(r.get("session").get("currentStepId").asString()).isEqualTo("temperature");
		submit(id, "temperature", "ice");
		submit(id, "temperature", "hot");

		// 크기: 한 번 틀린 뒤 통과 → 오류 1
		submit(id, "size", "regular");
		submit(id, "size", "large");

		// 포장 여부: 오래 고민(무입력 안내 제안 2회) 뒤 목표대로 → 오류 0 (BR-07)
		act(id, "idle", "place", null);
		act(id, "idle", "place", null);
		act(id, "explain", "place", null);
		submit(id, "place", "dine-in");

		// 주문 확인: 힌트를 한 번 보고 통과 → 힌트 1
		act(id, "hint", "confirm", null);
		r = submit(id, "confirm", null);
		assertThat(r.get("judgement").get("correct").asBoolean()).isTrue();
		assertThat(r.get("judgement").get("readyToComplete").asBoolean()).isTrue();

		JsonNode session = r.get("session");
		assertThat(session.get("currentStepId").isNull()).isTrue();
		assertThat(session.get("readyToComplete").asBoolean()).isTrue();
		assertThat(stepRecord(session, "drink").get("errors").asInt()).isZero();
		assertThat(stepRecord(session, "temperature").get("errors").asInt()).isEqualTo(2);
		assertThat(stepRecord(session, "temperature").get("submissions")).hasSize(3);
		assertThat(stepRecord(session, "temperature").get("submissions").get(0).get("value").asString()).isEqualTo("ice");
		assertThat(stepRecord(session, "temperature").get("submissions").get(0).get("correct").asBoolean()).isFalse();
		assertThat(stepRecord(session, "size").get("errors").asInt()).isEqualTo(1);
		assertThat(stepRecord(session, "place").get("errors").asInt()).isZero();
		assertThat(stepRecord(session, "place").get("idlePrompts").asInt()).isEqualTo(2);
		assertThat(stepRecord(session, "place").get("explains").asInt()).isEqualTo(1);
		assertThat(stepRecord(session, "place").get("hints").asInt()).isZero(); // 설명 다시 보기는 힌트가 아니다 (BR-04)
		assertThat(stepRecord(session, "confirm").get("hints").asInt()).isEqualTo(1);
		assertThat(stepRecord(session, "confirm").get("errors").asInt()).isZero();
		// 학습자 화면에는 소요 시간을 보내지 않는다 (UC-10 비고)
		assertThat(stepRecord(session, "drink").has("elapsedMs")).isFalse();
	}

	@Test
	void 수량_단계는_숫자로_판정한다() throws Exception {
		String id = startSelf("solo", "reservation").get("id").asString();
		submit(id, "date", "dec-4");
		submit(id, "time", "18");
		JsonNode r = submit(id, "people", 3);
		assertThat(r.get("judgement").get("correct").asBoolean()).isFalse();
		r = submit(id, "people", "2");
		assertThat(r.get("judgement").get("correct").asBoolean()).isTrue();
		assertThat(r.get("session").get("answers").get("people").asInt()).isEqualTo(2);
		assertThat(stepRecord(r.get("session"), "people").get("errors").asInt()).isEqualTo(1);
	}

	@Test
	void 고를_수_없는_값은_400이고_오류로_세지_않는다() throws Exception {
		String id = startSelf("solo", "cafe").get("id").asString();
		patchJson("/api/v1/learner/sessions/" + id, Map.of("action", "submit", "stepId", "drink", "value", "coke"), learner)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_VALUE"));
		patchJson("/api/v1/learner/sessions/" + id, Map.of("action", "submit", "stepId", "drink"), learner)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALUE_REQUIRED"));
		assertThat(stepRecord(getSession(id), "drink").get("errors").asInt()).isZero();
	}

	@Test
	void 값_없이_제출하면_마지막으로_고른_값을_제출한다() throws Exception {
		String id = startSelf("solo", "cafe").get("id").asString();
		act(id, "select", "drink", "latte");
		JsonNode r = submit(id, "drink", null);
		assertThat(r.get("judgement").get("correct").asBoolean()).isTrue();
	}

	@Test
	void 지금_단계가_아닌_단계로_보낸_요청은_409() throws Exception {
		String id = startSelf("solo", "cafe").get("id").asString();
		patchJson("/api/v1/learner/sessions/" + id, Map.of("action", "submit", "stepId", "size", "value", "large"), learner)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("STEP_NOT_CURRENT"))
				.andExpect(jsonPath("$.details.currentStepId").value("drink"));
		patchJson("/api/v1/learner/sessions/" + id, Map.of("action", "jump"), learner)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("UNKNOWN_ACTION"));
	}

	// ---- 이전 단계 (UC-07) ----

	@Test
	void 이전_단계로_가면_그때_값이_보이고_오류가_아니며_같은_시도에_이어서_기록한다_FR_EDT_01_02_BR08() throws Exception {
		String id = startSelf("solo", "cafe").get("id").asString();
		submit(id, "drink", "latte");
		submit(id, "temperature", "ice");
		submit(id, "temperature", "hot");

		JsonNode r = act(id, "back", null, null);
		JsonNode session = r.get("session");
		assertThat(session.get("currentStepId").asString()).isEqualTo("temperature");
		assertThat(session.get("answers").get("temperature").asString()).isEqualTo("hot");

		// 첫 단계로 한 번 더
		session = act(id, "back", "drink", null).get("session");
		assertThat(session.get("currentStepId").asString()).isEqualTo("drink");
		patchJson("/api/v1/learner/sessions/" + id, Map.of("action", "back"), learner)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("CANNOT_GO_BACK"));

		submit(id, "drink", "latte");
		session = submit(id, "temperature", "hot").get("session");
		assertThat(session.get("currentStepId").asString()).isEqualTo("size");
		JsonNode temperature = stepRecord(session, "temperature");
		assertThat(temperature.get("errors").asInt()).isEqualTo(1);
		assertThat(temperature.get("submissions")).hasSize(3);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM step_attempt WHERE session_id = ?", Integer.class, Long.valueOf(id)))
				.isEqualTo(3);
	}

	// ---- 확인 화면 (UC-08) ----

	@Test
	void 확인_단계에서_항목을_바꾸는_것은_오류가_아니고_확인할_때_전체를_판정한다_FR_EDT_03_04_BR02() throws Exception {
		String id = startSelf("solo", "cafe").get("id").asString();
		submit(id, "drink", "latte");
		submit(id, "temperature", "hot");
		submit(id, "size", "large");
		JsonNode session = submit(id, "place", "dine-in").get("session");
		assertThat(session.get("currentStepId").asString()).isEqualTo("confirm");
		assertThat(session.get("answers").get("drink").asString()).isEqualTo("latte");

		// 확인 화면에서 온도를 바꾼다 → 오류 아님
		session = act(id, "edit", "temperature", "ice").get("session");
		assertThat(session.get("currentStepId").asString()).isEqualTo("confirm");
		assertThat(session.get("answers").get("temperature").asString()).isEqualTo("ice");
		assertThat(stepRecord(session, "confirm").get("errors").asInt()).isZero();
		assertThat(stepRecord(session, "temperature").get("errors").asInt()).isZero();

		// 목표와 다른 내용으로 '확인' → 확인 단계 오류 1, 화면에 머문다 (UC-08 A3)
		JsonNode r = submit(id, "confirm", null);
		assertThat(r.get("judgement").get("correct").asBoolean()).isFalse();
		assertThat(r.get("judgement").get("mismatchedStepIds").get(0).asString()).isEqualTo("temperature");
		assertThat(r.get("session").get("currentStepId").asString()).isEqualTo("confirm");
		assertThat(stepRecord(r.get("session"), "confirm").get("errors").asInt()).isEqualTo(1);

		act(id, "edit", "temperature", "hot");
		r = submit(id, "confirm", null);
		assertThat(r.get("judgement").get("correct").asBoolean()).isTrue();
		assertThat(r.get("session").get("readyToComplete").asBoolean()).isTrue();
	}

	@Test
	void 확인_화면이_아닐_때_수정과_취소는_409() throws Exception {
		String id = startSelf("solo", "cafe").get("id").asString();
		patchJson("/api/v1/learner/sessions/" + id, Map.of("action", "edit", "stepId", "drink", "value", "latte"), learner)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("NOT_AT_CONFIRM"));
		patchJson("/api/v1/learner/sessions/" + id, Map.of("action", "restart"), learner)
				.andExpect(status().isConflict());
	}

	@Test
	void 확인_단계에서_취소하면_처음부터_다시_하고_기존_시도에_이어서_기록한다_FR_EDT_05_BR08() throws Exception {
		String id = startSelf("solo", "cafe").get("id").asString();
		submit(id, "drink", "americano");
		submit(id, "drink", "latte");
		submit(id, "temperature", "hot");
		submit(id, "size", "large");
		submit(id, "place", "dine-in");

		JsonNode session = act(id, "restart", null, null).get("session");
		assertThat(session.get("currentStepId").asString()).isEqualTo("drink");
		assertThat(session.get("answers").size()).isZero();
		assertThat(session.get("status").asString()).isEqualTo("in_progress");

		session = submit(id, "drink", "americano").get("session");
		assertThat(stepRecord(session, "drink").get("errors").asInt()).isEqualTo(2);
		assertThat(stepRecord(session, "drink").get("submissions")).hasSize(3);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM practice_session", Integer.class)).isEqualTo(1);
	}

	// ---- 중단·이어 하기·소요 시간 ----

	@Test
	void 중단했다가_이어_하면_마지막_단계부터이고_중단_시간은_소요_시간에서_빠진다_FR_PRC_06_07_BR08() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		String id = startWithAssignment("solo", assignmentId).get("id").asString();

		clock.advance(Duration.ofSeconds(10));
		submit(id, "drink", "latte");
		assertThat(elapsedMs(id, "drink")).isEqualTo(10_000);

		clock.advance(Duration.ofSeconds(5));
		act(id, "select", "temperature", "ice");
		JsonNode session = act(id, "abort", null, null).get("session");
		assertThat(session.get("status").asString()).isEqualTo("aborted");
		getJson("/api/v1/learner/home", learner).andExpect(jsonPath("$.assignments[0].status").value("aborted"));

		// 중단 중에는 진행할 수 없다
		patchJson("/api/v1/learner/sessions/" + id, Map.of("action", "submit", "stepId", "temperature", "value", "hot"), learner)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SESSION_ABORTED"));

		clock.advance(Duration.ofHours(1));
		session = act(id, "resume", null, null).get("session");
		assertThat(session.get("status").asString()).isEqualTo("in_progress");
		assertThat(session.get("currentStepId").asString()).isEqualTo("temperature");
		assertThat(session.get("answers").get("temperature").asString()).isEqualTo("ice");
		getJson("/api/v1/learner/home", learner).andExpect(jsonPath("$.assignments[0].status").value("in_progress"));

		clock.advance(Duration.ofSeconds(3));
		submit(id, "temperature", "hot");
		assertThat(elapsedMs(id, "temperature")).isEqualTo(8_000);
	}

	@Test
	void 입력이_없어도_세션은_종료되지_않고_선택값이_유지된다_NFR08_NFR13() throws Exception {
		String id = startSelf("solo", "cafe").get("id").asString();
		submit(id, "drink", "latte");
		act(id, "select", "temperature", "ice");
		clock.advance(Duration.ofMinutes(10));
		act(id, "idle", "temperature", null);

		// 새로고침: 세션 조회만으로 마지막 단계와 선택값을 되살린다
		JsonNode session = getSession(id);
		assertThat(session.get("status").asString()).isEqualTo("in_progress");
		assertThat(session.get("currentStepId").asString()).isEqualTo("temperature");
		assertThat(session.get("currentStepIndex").asInt()).isEqualTo(1);
		assertThat(session.get("answers").get("drink").asString()).isEqualTo("latte");
		assertThat(session.get("answers").get("temperature").asString()).isEqualTo("ice");
		assertThat(stepRecord(session, "temperature").get("errors").asInt()).isZero();
		assertThat(stepRecord(session, "temperature").get("idlePrompts").asInt()).isEqualTo(1);
	}

	@Test
	void 새로_시작하면_같은_과제의_진행_중_세션은_중단_상태가_되어_이어_할_수_있다() throws Exception {
		String assignmentId = assign("cafe", CAFE_TARGETS);
		String first = startWithAssignment("solo", assignmentId).get("id").asString();
		String second = startWithAssignment("follow", assignmentId).get("id").asString();
		assertThat(getSession(first).get("status").asString()).isEqualTo("aborted");
		assertThat(getSession(second).get("status").asString()).isEqualTo("in_progress");

		act(first, "resume", null, null);
		assertThat(getSession(second).get("status").asString()).isEqualTo("aborted");
	}

	@Test
	void 내_연습_기록_목록은_최신순이다_FR_RES_02() throws Exception {
		String a = startSelf("solo", "cafe").get("id").asString();
		clock.advance(Duration.ofMinutes(1));
		String b = startSelf("follow", "reservation").get("id").asString();
		submit(b, "date", "dec-4");

		getJson("/api/v1/learner/sessions", learner)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sessions[*].id", contains(b, a)))
				.andExpect(jsonPath("$.sessions[0].scenarioTitle").value("식당 예약"))
				.andExpect(jsonPath("$.sessions[0].mode").value("follow"))
				.andExpect(jsonPath("$.sessions[0].kind").value("practice"))
				.andExpect(jsonPath("$.sessions[0].currentStepId").value("time"))
				.andExpect(jsonPath("$.sessions[0].passedSteps").value(1))
				.andExpect(jsonPath("$.sessions[0].totalSteps").value(4))
				.andExpect(jsonPath("$.sessions[1].assignmentType").value("self"));
	}

	@Test
	void 따라_하기에서도_같은_방식으로_기록한다() throws Exception {
		String id = startSelf("follow", "cafe").get("id").asString();
		submit(id, "drink", "americano");
		passCafe(id);
		JsonNode session = getSession(id);
		assertThat(session.get("readyToComplete").asBoolean()).isTrue();
		assertThat(stepRecord(session, "drink").get("errors").asInt()).isEqualTo(1);
	}
}
