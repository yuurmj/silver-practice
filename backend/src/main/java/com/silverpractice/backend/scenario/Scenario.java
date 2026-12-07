package com.silverpractice.backend.scenario;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import com.silverpractice.backend.common.ApiException;
import com.silverpractice.backend.scenario.ScenarioFile.OptionFile;
import com.silverpractice.backend.scenario.ScenarioFile.StepFile;

/**
 * 검사를 통과한 시나리오 (SRS 8.1 Scenario, 8.3). 서버가 시작할 때 JSON 파일에서 만들어 메모리에 둔다.
 * 단계별 정답은 시나리오에 두지 않고 과제(Assignment)의 목표값을 쓴다 (DR-01). defaultTargets는 자율 연습용이다 (FR-SCN-04).
 */
public class Scenario {

	private final ScenarioFile file;
	private final List<Step> steps;
	private final Map<String, Object> defaultTargets;

	Scenario(ScenarioFile file) {
		this.file = file;
		this.steps = file.steps().stream().map(Step::new).toList();
		this.defaultTargets = normalizeTargets(file.defaultTargets());
	}

	public String id() {
		return file.id();
	}

	public String title() {
		return file.title();
	}

	public String subtitle() {
		return file.subtitle() != null ? file.subtitle() : (steps.size() + "단계");
	}

	public int order() {
		return file.order() != null ? file.order() : Integer.MAX_VALUE;
	}

	public boolean active() {
		return file.active() == null || file.active();
	}

	public List<Step> steps() {
		return steps;
	}

	public List<String> stepIds() {
		return steps.stream().map(Step::id).toList();
	}

	/** 목표값이 필요한 단계 (확인 단계 제외) */
	public List<Step> targetSteps() {
		return steps.stream().filter(s -> s.type() != StepType.CONFIRM).toList();
	}

	public Optional<Step> step(String stepId) {
		return steps.stream().filter(s -> s.id().equals(stepId)).findFirst();
	}

	public Map<String, Object> defaultTargets() {
		return defaultTargets;
	}

	/** 목표값 한 줄 요약 (예: 카페 라떼 · 따뜻하게 (HOT) · 큰 것 · 매장에서 마시기) */
	public List<String> summaryLines(Map<String, Object> targets) {
		return targetSteps().stream().map(s -> s.valueLabel(targets.get(s.id()))).toList();
	}

	public String task(Map<String, Object> targets) {
		return String.join(" · ", summaryLines(targets));
	}

	/**
	 * 목표값 맵을 검사한다. 누락 단계가 있으면 details.missingStepIds와 함께 400 (FR-INS-04).
	 * 값이 선택지에 없거나 범위를 벗어나거나 모르는 단계가 있으면 400.
	 * 통과하면 정규화한 맵(선택 단계는 문자열, 수량 단계는 정수)을 돌려준다.
	 */
	public Map<String, Object> validateTargets(Map<String, Object> raw) {
		Map<String, Object> input = raw == null ? Map.of() : raw;
		List<String> missing = targetSteps().stream()
				.map(Step::id)
				.filter(id -> input.get(id) == null || "".equals(input.get(id)))
				.toList();
		if (!missing.isEmpty()) {
			throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "MISSING_TARGETS",
					"단계별 목표를 선택해 주세요.", Map.of("missingStepIds", missing));
		}
		List<String> targetIds = targetSteps().stream().map(Step::id).toList();
		List<String> unknown = input.keySet().stream().filter(k -> !targetIds.contains(k)).toList();
		if (!unknown.isEmpty()) {
			throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "INVALID_TARGETS",
					"단계별 목표를 다시 확인해 주세요.", Map.of("invalidStepIds", unknown));
		}
		Map<String, Object> normalized = new LinkedHashMap<>();
		List<String> invalid = new ArrayList<>();
		for (Step step : targetSteps()) {
			Optional<Object> value = step.normalize(input.get(step.id()));
			if (value.isEmpty()) {
				invalid.add(step.id());
			}
			else {
				normalized.put(step.id(), value.get());
			}
		}
		if (!invalid.isEmpty()) {
			throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "INVALID_TARGETS",
					"단계별 목표를 다시 확인해 주세요.", Map.of("invalidStepIds", invalid));
		}
		return normalized;
	}

	private Map<String, Object> normalizeTargets(Map<String, Object> raw) {
		Map<String, Object> result = new LinkedHashMap<>();
		for (Step step : targetSteps()) {
			Object value = raw == null ? null : raw.get(step.id());
			result.put(step.id(), step.normalize(value).orElseThrow(() -> new IllegalStateException(
					"시나리오 '" + file.id() + "'의 defaultTargets." + step.id() + " 값이 없거나 잘못되었습니다: " + value)));
		}
		return result;
	}

	/** 시나리오의 한 단계 */
	public static class Step {

		private final StepFile file;
		private final StepType type;

		Step(StepFile file) {
			this.file = file;
			this.type = StepType.fromJson(file.type())
					.orElseThrow(() -> new IllegalStateException("모르는 단계 유형: " + file.type()));
		}

		public String id() {
			return file.id();
		}

		public StepType type() {
			return type;
		}

		public StepFile file() {
			return file;
		}

		/** 결과 화면·강사 화면에 쓰는 짧은 이름 (예: 온도, 주문 확인) */
		public String resultLabel() {
			return firstNonBlank(file.resultLabel(), file.summaryLabel(), file.label(), file.id());
		}

		/** 확인 화면·과제 배정 화면의 항목 이름 (예: 음료) */
		public String summaryLabel() {
			return firstNonBlank(file.summaryLabel(), file.resultLabel(), file.label(), file.id());
		}

		public List<OptionFile> options() {
			return file.options() == null ? List.of() : file.options();
		}

		public Optional<OptionFile> option(String optionId) {
			return options().stream().filter(o -> o.id().equals(optionId)).findFirst();
		}

		/**
		 * 입력값을 이 단계의 값으로 바꾼다. 선택 단계는 선택지 id 문자열, 수량 단계는 min~max 정수.
		 * 맞지 않는 값이면 empty.
		 */
		public Optional<Object> normalize(Object raw) {
			if (raw == null) {
				return Optional.empty();
			}
			if (type.isChoice()) {
				String value = String.valueOf(raw);
				return option(value).isPresent() ? Optional.of(value) : Optional.empty();
			}
			if (type == StepType.COUNT) {
				Integer number = toInteger(raw);
				if (number == null || number < file.min() || number > file.max()) {
					return Optional.empty();
				}
				return Optional.of(number);
			}
			return Optional.empty();
		}

		/** 화면에 보일 값 이름 (예: 따뜻하게 (HOT), 2명) */
		public String valueLabel(Object value) {
			if (value == null) {
				return "";
			}
			if (type == StepType.COUNT) {
				return value + (file.unit() != null ? file.unit() : "");
			}
			return option(String.valueOf(value)).map(o -> firstNonBlank(o.summary(), o.title(), o.id())).orElse("");
		}

		/** 선택지 칸 이름 (예: 카페 라떼). 안내 문구의 {target} 자리에 넣는다 */
		public String shortValueLabel(Object value) {
			if (value == null) {
				return "";
			}
			if (type == StepType.COUNT) {
				return valueLabel(value);
			}
			return option(String.valueOf(value)).map(o -> firstNonBlank(o.title(), o.id())).orElse("");
		}

		/** 안내 문구의 {target}을 목표값 이름으로 바꾼다 */
		public String fill(String template, Object target) {
			if (template == null) {
				return null;
			}
			return template.replace("{target}", shortValueLabel(target));
		}

		private static Integer toInteger(Object raw) {
			if (raw instanceof Integer i) {
				return i;
			}
			if (raw instanceof Number n) {
				double d = n.doubleValue();
				return d == Math.rint(d) ? (int) d : null;
			}
			if (raw instanceof String s) {
				try {
					return Integer.parseInt(s.trim());
				}
				catch (NumberFormatException e) {
					return null;
				}
			}
			return null;
		}
	}

	static String firstNonBlank(String... values) {
		for (String v : values) {
			if (v != null && !v.isBlank()) {
				return v;
			}
		}
		return "";
	}

	@Override
	public String toString() {
		return "Scenario[" + id() + ": " + steps.stream().map(Step::id).collect(Collectors.joining(",")) + "]";
	}
}
