package com.silverpractice.backend.scenario;

import java.util.List;
import java.util.Map;

/**
 * resources/scenarios/*.json 파일 한 개의 모양. 파일을 읽을 때만 쓰고, 검사를 통과하면 Scenario로 바꾼다.
 * 필드 설명은 backend/README.md의 "시나리오 추가하기"에 있다.
 */
public record ScenarioFile(
		String id,
		String title,
		String subtitle,
		Integer order,
		Boolean active,
		Map<String, Object> defaultTargets,
		List<StepFile> steps) {

	public record StepFile(
			String id,
			String type,
			String label,
			String resultLabel,
			String summaryLabel,
			String question,
			String explain,
			String hint,
			Coach coach,
			String layout,
			List<OptionFile> options,
			String unit,
			Integer min,
			Integer max,
			Integer start,
			String confirmLabel,
			String cancelLabel) {
	}

	public record OptionFile(String id, String title, String sub, String summary) {
	}

	public record Coach(String title, String body) {
	}
}
