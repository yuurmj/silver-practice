package com.silverpractice.backend.practice;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.mock.web.MockHttpSession;

import com.silverpractice.backend.support.IntegrationTestSupport;
import com.silverpractice.backend.user.User;

import tools.jackson.databind.JsonNode;

/** 연습 API 테스트 공통 도우미 */
public abstract class PracticeTestSupport extends IntegrationTestSupport {

	protected static final Map<String, Object> CAFE_TARGETS = Map.of("drink", "latte", "temperature", "hot", "size", "large", "place", "dine-in");

	protected User soonja;
	protected MockHttpSession learner;
	protected MockHttpSession instructorSession;

	@BeforeEach
	void setUpLearner() throws Exception {
		soonja = createLinkedLearner("김순자", "KA2817", "1234");
		learner = login("KA2817", "1234");
		instructorSession = loginInstructor();
	}

	protected String assign(String scenarioId, Map<String, Object> targets) throws Exception {
		JsonNode created = body(postJson("/api/v1/instructor/assignments",
				Map.of("scenarioId", scenarioId, "targets", targets, "learnerIds", List.of(String.valueOf(soonja.getId()))), instructorSession)
				.andExpect(status().isCreated()).andReturn());
		return created.get("assignments").get(0).get("id").asString();
	}

	protected JsonNode startWithAssignment(String mode, String assignmentId) throws Exception {
		return body(postJson("/api/v1/learner/sessions", Map.of("mode", mode, "assignmentId", assignmentId), learner)
				.andExpect(status().isCreated()).andReturn());
	}

	protected JsonNode startSelf(String mode, String scenarioId) throws Exception {
		return body(postJson("/api/v1/learner/sessions", Map.of("mode", mode, "scenarioId", scenarioId), learner)
				.andExpect(status().isCreated()).andReturn());
	}

	/** PATCH 요청을 보내고 200 응답 본문을 돌려준다 */
	protected JsonNode act(String sessionId, String action, String stepId, Object value) throws Exception {
		Map<String, Object> request = new HashMap<>();
		request.put("action", action);
		if (stepId != null) {
			request.put("stepId", stepId);
		}
		if (value != null) {
			request.put("value", value);
		}
		return body(patchJson("/api/v1/learner/sessions/" + sessionId, request, learner)
				.andExpect(status().isOk()).andReturn());
	}

	protected JsonNode submit(String sessionId, String stepId, Object value) throws Exception {
		return act(sessionId, "submit", stepId, value);
	}

	protected JsonNode getSession(String sessionId) throws Exception {
		return body(getJson("/api/v1/learner/sessions/" + sessionId, learner).andExpect(status().isOk()).andReturn());
	}

	protected JsonNode stepRecord(JsonNode session, String stepId) {
		for (JsonNode step : session.get("steps")) {
			if (step.get("stepId").asString().equals(stepId)) {
				return step;
			}
		}
		throw new AssertionError("no step " + stepId);
	}

	/** 카페 주문을 오류·힌트 없이 끝까지 (완료 요청 직전까지) */
	protected void passCafe(String sessionId) throws Exception {
		submit(sessionId, "drink", "latte");
		submit(sessionId, "temperature", "hot");
		submit(sessionId, "size", "large");
		submit(sessionId, "place", "dine-in");
		submit(sessionId, "confirm", null);
	}

	protected JsonNode complete(String sessionId) throws Exception {
		return body(putJson("/api/v1/learner/sessions/" + sessionId + "/completion", null, learner)
				.andExpect(status().isOk()).andReturn());
	}

	/** 카페 주문 혼자 하기 1회를 끝까지: 온도 단계에서만 지정한 횟수만큼 틀린다 */
	protected JsonNode soloCafeWithTemperatureErrors(String assignmentId, int temperatureErrors, int temperatureHints) throws Exception {
		String id = startWithAssignment("solo", assignmentId).get("id").asString();
		submit(id, "drink", "latte");
		for (int i = 0; i < temperatureErrors; i++) {
			submit(id, "temperature", "ice");
		}
		for (int i = 0; i < temperatureHints; i++) {
			act(id, "hint", "temperature", null);
		}
		submit(id, "temperature", "hot");
		submit(id, "size", "large");
		submit(id, "place", "dine-in");
		submit(id, "confirm", null);
		return complete(id);
	}

	protected long elapsedMs(String sessionId, String stepId) {
		return jdbc.queryForObject("SELECT elapsed_ms FROM step_attempt WHERE session_id = ? AND step_id = ?", Long.class,
				Long.valueOf(sessionId), stepId);
	}
}
