package com.silverpractice.backend.setting;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.silverpractice.backend.support.IntegrationTestSupport;

/** 8단계 SC-07 설정 (FR-SET-01, 03, 04, BR-07) */
class SettingsTest extends IntegrationTestSupport {

	private MockHttpSession learner;

	@BeforeEach
	void setUp() throws Exception {
		createLinkedLearner("김순자", "KA2817", "1234");
		learner = login("KA2817", "1234");
	}

	@Test
	void 처음에는_기본값_보통_글자와_60초() throws Exception {
		getJson("/api/v1/learner/settings", learner)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.textSize").value("normal"))
				.andExpect(jsonPath("$.idleSeconds").value(60));
	}

	@Test
	void 설정을_저장하면_다음_로그인에도_유지된다() throws Exception {
		putJson("/api/v1/learner/settings", Map.of("textSize", "xlarge", "idleSeconds", 0), learner)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.textSize").value("xlarge"))
				.andExpect(jsonPath("$.idleSeconds").value(0));

		MockHttpSession again = login("KA2817", "1234");
		getJson("/api/v1/learner/settings", again)
				.andExpect(jsonPath("$.textSize").value("xlarge"))
				.andExpect(jsonPath("$.idleSeconds").value(0));
	}

	@Test
	void 바꿀_값만_보내도_된다() throws Exception {
		putJson("/api/v1/learner/settings", Map.of("textSize", "large"), learner)
				.andExpect(jsonPath("$.textSize").value("large"))
				.andExpect(jsonPath("$.idleSeconds").value(60));
		putJson("/api/v1/learner/settings", Map.of("idleSeconds", 90), learner)
				.andExpect(jsonPath("$.textSize").value("large"))
				.andExpect(jsonPath("$.idleSeconds").value(90));
	}

	@Test
	void 정해진_선택지가_아니면_400() throws Exception {
		putJson("/api/v1/learner/settings", Map.of("idleSeconds", 45), learner)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_IDLE_SECONDS"));
		putJson("/api/v1/learner/settings", Map.of("textSize", "huge"), learner)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_TEXT_SIZE"));
	}

	@Test
	void 강사는_학습자_설정_API를_쓸_수_없다() throws Exception {
		getJson("/api/v1/learner/settings", loginInstructor()).andExpect(status().isForbidden());
	}
}
