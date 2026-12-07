package com.silverpractice.backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

import com.silverpractice.backend.support.IntegrationTestSupport;
import com.silverpractice.backend.user.Role;
import com.silverpractice.backend.user.User;
import com.silverpractice.backend.user.UserRepository;

/** 0단계: 서버 기본 구성 (보안, CORS, 에러 형식, 초기 강사 계정) */
class FoundationTest extends IntegrationTestSupport {

	@Autowired
	private UserRepository users;

	@Test
	void 개발용_강사_계정이_PIN_해시로_저장된다_A4_NFR12() {
		User instructor = users.findByLoginCode(INSTRUCTOR_CODE).orElseThrow();
		assertThat(instructor.getRole()).isEqualTo(Role.INSTRUCTOR);
		assertThat(instructor.getPinHash()).isNotEqualTo(INSTRUCTOR_PIN).startsWith("$2");
	}

	@Test
	void 로그인하지_않으면_401_JSON() throws Exception {
		getJson("/api/v1/learner/home", null)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
				.andExpect(jsonPath("$.message").isNotEmpty());
		getJson("/api/v1/instructor/learners", null).andExpect(status().isUnauthorized());
	}

	@Test
	void 프론트_개발_서버의_쿠키_포함_요청을_허용한다_CORS() throws Exception {
		mvc.perform(options("/api/v1/auth/login")
				.header(HttpHeaders.ORIGIN, "http://localhost:5173")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("PATCH")));
	}

	@Test
	void 허용하지_않은_출처는_CORS를_거부한다() throws Exception {
		mvc.perform(options("/api/v1/auth/login")
				.header(HttpHeaders.ORIGIN, "http://evil.example")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
				.andExpect(status().isForbidden());
	}
}
