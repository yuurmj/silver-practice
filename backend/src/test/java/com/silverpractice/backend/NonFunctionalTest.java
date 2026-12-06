package com.silverpractice.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.silverpractice.backend.practice.PracticeTestSupport;
import com.silverpractice.backend.user.User;

import tools.jackson.databind.JsonNode;

/** 10단계 마무리: 비기능 요구사항 점검 (NFR-09, NFR-12, NFR-16, NFR-17) */
class NonFunctionalTest extends PracticeTestSupport {

	private int count(String table) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
	}

	private int countFor(String table, String column, Long id) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?", Integer.class, id);
	}

	@Test
	void 학습자_계정을_DB에서_지우면_관련_데이터가_함께_지워진다_NFR16() throws Exception {
		// 김순자: 배정 과제·자율 연습·세션·시도·제출·복습 대상·복습 세션·설정·연결을 모두 만든다
		String assignmentId = assign("cafe", CAFE_TARGETS);
		JsonNode done = soloCafeWithTemperatureErrors(assignmentId, 2, 0);
		body(postJson("/api/v1/learner/sessions/" + done.get("id").asString() + "/reviews", Map.of("stepIds", List.of("temperature")), learner)
				.andExpect(status().isCreated()).andReturn());
		String self = startSelf("follow", "reservation").get("id").asString();
		submit(self, "date", "dec-4");
		putJson("/api/v1/learner/settings", Map.of("textSize", "large"), learner).andExpect(status().isOk());

		// 다른 학습자의 데이터는 남아야 한다
		User youngho = createLinkedLearner("박영호", "KA2818", "1234");
		var other = login("KA2818", "1234");
		String otherSession = body(postJson("/api/v1/learner/sessions", Map.of("mode", "solo", "scenarioId", "cafe"), other)
				.andExpect(status().isCreated()).andReturn()).get("id").asString();

		Long id = soonja.getId();
		assertThat(countFor("practice_session", "learner_id", id)).isEqualTo(3);
		assertThat(countFor("weak_step_profile", "learner_id", id)).isEqualTo(1);
		int otherAttempts = jdbc.queryForObject("SELECT COUNT(*) FROM step_attempt WHERE session_id = ?", Integer.class, Long.valueOf(otherSession));

		// 개발팀이 DB에서 직접 삭제하는 상황 (NFR-16 검증 방법)
		jdbc.update("DELETE FROM users WHERE id = ?", id);

		assertThat(countFor("assignment", "learner_id", id)).isZero();
		assertThat(countFor("practice_session", "learner_id", id)).isZero();
		assertThat(countFor("weak_step_profile", "learner_id", id)).isZero();
		assertThat(countFor("learner_link", "learner_id", id)).isZero();
		assertThat(countFor("accessibility_setting", "user_id", id)).isZero();
		assertThat(count("step_attempt")).isEqualTo(otherAttempts);
		assertThat(count("step_submission")).isZero(); // 박영호는 아직 제출하지 않았다
		// 다른 학습자와 강사는 그대로
		assertThat(countFor("learner_link", "learner_id", youngho.getId())).isEqualTo(1);
		assertThat(userRepository.findByLoginCode(INSTRUCTOR_CODE)).isPresent();
		getJson("/api/v1/learner/sessions/" + otherSession, other).andExpect(status().isOk());
	}

	@Test
	void PIN은_평문으로_저장하지_않는다_NFR12() throws Exception {
		JsonNode created = body(postJson("/api/v1/instructor/learners", Map.of("name", "정복례", "pin", "8642"), instructorSession)
				.andExpect(status().isCreated()).andReturn());
		String hash = jdbc.queryForObject("SELECT pin_hash FROM users WHERE login_code = ?", String.class, created.get("loginCode").asString());
		assertThat(hash).doesNotContain("8642").startsWith("$2");
		Integer plainColumns = jdbc.queryForObject(
				"SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = 'USERS' AND COLUMN_NAME = 'PIN'", Integer.class);
		assertThat(plainColumns).isZero();
	}

	@Test
	void 데이터_파일만_추가한_시나리오로_배정부터_완료까지_동작한다_NFR17() throws Exception {
		// food-takeout.json은 테스트 resources에만 있는 '새 시나리오' 파일이다 (코드 변경 없음)
		getJson("/api/v1/instructor/scenarios", instructorSession)
				.andExpect(jsonPath("$.scenarios[2].id").value("food-takeout"))
				.andExpect(jsonPath("$.scenarios[2].steps[1].kind").value("count"));
		String assignmentId = assign("food-takeout", Map.of("menu", "tteokbokki", "count", 3, "pickup", "later"));
		String id = startWithAssignment("solo", assignmentId).get("id").asString();
		submit(id, "menu", "tteokbokki");
		submit(id, "count", 2);
		submit(id, "count", 1);
		submit(id, "count", 3);
		submit(id, "pickup", "later");
		submit(id, "confirm", null);
		JsonNode result = complete(id).get("result");
		assertThat(result.get("reviewSteps").get(0).get("stepId").asString()).isEqualTo("count");
		assertThat(result.get("reviewSteps").get(0).get("label").asString()).isEqualTo("수량");
	}

	@Test
	void 단계_전환_요청_30회_중_95퍼센트_이상이_1초_안에_끝난다_NFR09_서버측() throws Exception {
		List<Long> millis = new ArrayList<>();
		for (int round = 0; round < 6; round++) {
			String id = startSelf("solo", "cafe").get("id").asString();
			for (String[] step : new String[][] { { "drink", "latte" }, { "temperature", "hot" }, { "size", "large" }, { "place", "dine-in" } }) {
				long start = System.nanoTime();
				submit(id, step[0], step[1]);
				millis.add((System.nanoTime() - start) / 1_000_000);
			}
			long start = System.nanoTime();
			submit(id, "confirm", null);
			millis.add((System.nanoTime() - start) / 1_000_000);
		}
		assertThat(millis).hasSize(30);
		Collections.sort(millis);
		long p95 = millis.get((int) Math.ceil(millis.size() * 0.95) - 1);
		assertThat(p95).isLessThan(1000);
	}
}
