package com.silverpractice.backend.auth;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.silverpractice.backend.support.IntegrationTestSupport;

/** 1단계 SC-01 로그인 (FR-ACC-03~06, NFR-12) */
class AuthTest extends IntegrationTestSupport {

	@BeforeEach
	void setUp() {
		createLinkedLearner("김순자", "KA2817", "1234");
	}

	private org.springframework.test.web.servlet.ResultActions tryLogin(String code, String pin) throws Exception {
		return postJson("/api/v1/auth/login", Map.of("code", code, "pin", pin), null);
	}

	@Test
	void 학습자가_코드와_PIN으로_로그인하고_역할을_받는다() throws Exception {
		tryLogin("KA2817", "1234")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("learner"))
				.andExpect(jsonPath("$.name").value("김순자"))
				.andExpect(jsonPath("$.loginCode").value("KA2817"))
				.andExpect(jsonPath("$.id").isString());
	}

	@Test
	void 소문자_코드도_대문자로_처리한다_FR_ACC_03() throws Exception {
		tryLogin(" ka2817 ", "1234").andExpect(status().isOk());
	}

	@Test
	void 강사는_instructor_역할로_로그인한다_FR_ACC_05() throws Exception {
		tryLogin(INSTRUCTOR_CODE, INSTRUCTOR_PIN)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("instructor"));
	}

	@Test
	void 로그인_후_me로_사용자를_확인하고_로그아웃하면_401() throws Exception {
		MockHttpSession session = login("KA2817", "1234");
		getJson("/api/v1/auth/me", session)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("learner"));

		deleteJson("/api/v1/auth/session", session).andExpect(status().isNoContent());
		getJson("/api/v1/auth/me", session).andExpect(status().isUnauthorized());
	}

	@Test
	void 로그인하지_않고_로그아웃해도_204() throws Exception {
		deleteJson("/api/v1/auth/session", null).andExpect(status().isNoContent());
	}

	@Test
	void PIN이_틀리면_401과_실패_횟수_FR_ACC_04() throws Exception {
		tryLogin("KA2817", "9999")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
				.andExpect(jsonPath("$.message").isNotEmpty())
				.andExpect(jsonPath("$.details.failedCount").value(1))
				.andExpect(jsonPath("$.details.remainingAttempts").value(4));
	}

	@Test
	void 없는_코드는_401() throws Exception {
		tryLogin("ZZ0000", "1234")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void 연속_5회_실패하면_5분간_429_그_뒤에는_허용_NFR12() throws Exception {
		for (int i = 1; i <= 4; i++) {
			tryLogin("KA2817", "0000").andExpect(status().isUnauthorized());
		}
		tryLogin("KA2817", "0000")
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("LOGIN_LOCKED"))
				.andExpect(jsonPath("$.details.lockedUntil").value(clock.instant().plus(Duration.ofMinutes(5)).toEpochMilli()))
				.andExpect(jsonPath("$.details.retryAfterSeconds").value(300))
				.andExpect(header().string("Retry-After", "300"));

		// 제한 중에는 맞는 PIN도 거부
		clock.advance(Duration.ofMinutes(4));
		tryLogin("KA2817", "1234")
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.details.retryAfterSeconds").value(60));

		// 5분이 지나면 허용
		clock.advance(Duration.ofMinutes(1));
		tryLogin("KA2817", "1234").andExpect(status().isOk());
	}

	@Test
	void 제한이_풀린_뒤에는_실패_횟수를_처음부터_센다() throws Exception {
		for (int i = 1; i <= 5; i++) {
			tryLogin("KA2817", "0000");
		}
		clock.advance(Duration.ofMinutes(5));
		tryLogin("KA2817", "0000")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.details.failedCount").value(1));
	}

	@Test
	void 성공하면_실패_횟수가_초기화된다() throws Exception {
		tryLogin("KA2817", "0000");
		tryLogin("KA2817", "0000");
		tryLogin("KA2817", "1234").andExpect(status().isOk());
		tryLogin("KA2817", "0000").andExpect(jsonPath("$.details.failedCount").value(1));
	}

	@Test
	void 코드나_PIN이_비어_있으면_400() throws Exception {
		postJson("/api/v1/auth/login", Map.of("code", "KA2817"), null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void 학습자는_강사_API에_403_강사는_학습자_API에_403() throws Exception {
		getJson("/api/v1/instructor/learners", login("KA2817", "1234"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		getJson("/api/v1/learner/home", loginInstructor()).andExpect(status().isForbidden());
	}

	@Test
	void 없는_주소는_404_JSON() throws Exception {
		getJson("/api/v1/auth/nothing-here", loginInstructor())
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
	}

	@Test
	void 로그인하면_세션이_새로_만들어진다() throws Exception {
		MockHttpSession before = new MockHttpSession();
		org.springframework.test.web.servlet.MvcResult result = perform(
				org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/auth/login")
						.contentType(org.springframework.http.MediaType.APPLICATION_JSON)
						.content(toJson(Map.of("code", "KA2817", "pin", "1234"))),
				before).andExpect(status().isOk()).andReturn();
		org.assertj.core.api.Assertions.assertThat(before.isInvalid()).isTrue();
		org.assertj.core.api.Assertions.assertThat(result.getRequest().getSession(false)).isNotSameAs(before);
		org.assertj.core.api.Assertions.assertThat(body(result).get("id").asString().length()).isGreaterThan(0);
	}
}
