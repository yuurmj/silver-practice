package com.silverpractice.backend.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import org.springframework.security.crypto.password.PasswordEncoder;

import com.silverpractice.backend.config.DataInitializer;
import com.silverpractice.backend.link.LearnerLink;
import com.silverpractice.backend.link.LearnerLinkRepository;
import com.silverpractice.backend.user.Role;
import com.silverpractice.backend.user.User;
import com.silverpractice.backend.user.UserRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * API 통합 테스트의 공통 부분.
 * 서버를 실제로 띄우지 않고 MockMvc로 요청을 흉내 낸다. 테스트마다 DB를 비우고 개발용 강사 계정만 다시 넣는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegrationTestSupport.TestClockConfig.class)
public abstract class IntegrationTestSupport {

	public static final String INSTRUCTOR_CODE = "TC0001";
	public static final String INSTRUCTOR_PIN = "0000";

	@Autowired
	protected MockMvc mvc;

	@Autowired
	protected JsonMapper json;

	@Autowired
	protected MutableClock clock;

	@Autowired
	protected JdbcTemplate jdbc;

	@Autowired
	private DataInitializer dataInitializer;

	@TestConfiguration
	public static class TestClockConfig {

		@Bean
		@Primary
		public MutableClock testClock() {
			return new MutableClock();
		}
	}

	@BeforeEach
	void resetDatabase() {
		clock.reset();
		List<String> tables = jdbc.queryForList(
				"SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_TYPE = 'BASE TABLE'",
				String.class);
		jdbc.execute("SET REFERENTIAL_INTEGRITY FALSE");
		for (String table : tables) {
			jdbc.execute("TRUNCATE TABLE \"" + table + "\" RESTART IDENTITY");
		}
		jdbc.execute("SET REFERENTIAL_INTEGRITY TRUE");
		dataInitializer.seed();
	}

	// ---- 요청 도우미 ----

	protected String toJson(Object body) {
		return json.writeValueAsString(body);
	}

	protected JsonNode body(MvcResult result) throws Exception {
		return json.readTree(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
	}

	protected ResultActions perform(MockHttpServletRequestBuilder request, MockHttpSession session) throws Exception {
		if (session != null) {
			request.session(session);
		}
		return mvc.perform(request);
	}

	protected ResultActions getJson(String url, MockHttpSession session) throws Exception {
		return perform(get(url), session);
	}

	protected ResultActions postJson(String url, Object body, MockHttpSession session) throws Exception {
		return perform(post(url).contentType(MediaType.APPLICATION_JSON).content(toJson(body)), session);
	}

	protected ResultActions putJson(String url, Object body, MockHttpSession session) throws Exception {
		MockHttpServletRequestBuilder request = put(url);
		if (body != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(toJson(body));
		}
		return perform(request, session);
	}

	protected ResultActions patchJson(String url, Object body, MockHttpSession session) throws Exception {
		return perform(patch(url).contentType(MediaType.APPLICATION_JSON).content(toJson(body)), session);
	}

	protected ResultActions deleteJson(String url, MockHttpSession session) throws Exception {
		return perform(delete(url), session);
	}

	/** 로그인하고 세션 쿠키 대신 MockHttpSession을 돌려준다 */
	protected MockHttpSession login(String code, String pin) throws Exception {
		MvcResult result = postJson("/api/v1/auth/login", Map.of("code", code, "pin", pin), null)
				.andExpect(status().isOk())
				.andReturn();
		return (MockHttpSession) result.getRequest().getSession(false);
	}

	protected MockHttpSession loginInstructor() throws Exception {
		return login(INSTRUCTOR_CODE, INSTRUCTOR_PIN);
	}

	// ---- 데이터 도우미 ----

	@Autowired
	protected UserRepository userRepository;

	@Autowired
	protected LearnerLinkRepository linkRepository;

	@Autowired
	protected PasswordEncoder passwordEncoder;

	protected User instructor() {
		return userRepository.findByLoginCode(INSTRUCTOR_CODE).orElseThrow();
	}

	/** 개발용 강사와 연결된 학습자를 DB에 바로 만든다 */
	protected User createLinkedLearner(String name, String code, String pin) {
		User learner = userRepository.save(new User(Role.LEARNER, name, code, passwordEncoder.encode(pin), clock.instant()));
		linkRepository.save(LearnerLink.instructorLink(learner, instructor(), clock.instant()));
		return learner;
	}

	/** 다른 강사를 만든다 (BR-14 권한 시험용) */
	protected User createInstructor(String name, String code, String pin) {
		return userRepository.save(new User(Role.INSTRUCTOR, name, code, passwordEncoder.encode(pin), clock.instant()));
	}
}
