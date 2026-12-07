package com.silverpractice.backend.scenario;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import com.silverpractice.backend.scenario.ScenarioFile.StepFile;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * 서버가 시작할 때 classpath의 scenarios/*.json 파일을 모두 읽어 메모리에 둔다.
 * 새 JSON 파일만 추가하면 코드 수정 없이 새 시나리오가 동작한다 (FR-ADM-02, NFR-17).
 * 파일 내용이 잘못되면 어느 파일의 무엇이 틀렸는지 알려 주며 서버 시작을 멈춘다.
 */
@Component
public class ScenarioRegistry {

	private static final Logger log = LoggerFactory.getLogger(ScenarioRegistry.class);

	private final Map<String, Scenario> scenarios;

	public ScenarioRegistry(@Value("${app.scenarios.location:classpath*:scenarios/*.json}") String location) {
		this.scenarios = load(location);
		log.info("시나리오 {}개를 읽었습니다: {}", scenarios.size(), scenarios.keySet());
	}

	/** 화면 순서(order)대로 정렬한 활성 시나리오 */
	public List<Scenario> activeScenarios() {
		return scenarios.values().stream().filter(Scenario::active).toList();
	}

	public Optional<Scenario> find(String id) {
		return Optional.ofNullable(scenarios.get(id));
	}

	static Map<String, Scenario> load(String location) {
		JsonMapper mapper = JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
		List<Scenario> loaded = new ArrayList<>();
		try {
			Resource[] resources = new PathMatchingResourcePatternResolver().getResources(location);
			for (Resource resource : resources) {
				try (InputStream in = resource.getInputStream()) {
					ScenarioFile file = mapper.readValue(in, ScenarioFile.class);
					validate(file, resource.getFilename());
					loaded.add(new Scenario(file));
				}
				catch (RuntimeException e) {
					throw new IllegalStateException("시나리오 파일 " + resource.getFilename() + "을(를) 읽지 못했습니다: " + e.getMessage(), e);
				}
			}
		}
		catch (IOException e) {
			throw new IllegalStateException("시나리오 파일을 찾지 못했습니다: " + location, e);
		}
		loaded.sort(Comparator.comparingInt(Scenario::order).thenComparing(Scenario::id));
		Map<String, Scenario> result = new LinkedHashMap<>();
		for (Scenario s : loaded) {
			if (result.put(s.id(), s) != null) {
				throw new IllegalStateException("시나리오 id가 겹칩니다: " + s.id());
			}
		}
		return result;
	}

	static void validate(ScenarioFile file, String fileName) {
		require(file.id() != null && !file.id().isBlank(), fileName + ": id가 없습니다");
		require(file.title() != null && !file.title().isBlank(), fileName + ": title이 없습니다");
		require(file.steps() != null && !file.steps().isEmpty(), fileName + ": steps가 비어 있습니다");
		Set<String> ids = new HashSet<>();
		for (int i = 0; i < file.steps().size(); i++) {
			StepFile step = file.steps().get(i);
			String where = fileName + " steps[" + i + "]";
			require(step.id() != null && !step.id().isBlank(), where + ": id가 없습니다");
			require(ids.add(step.id()), where + ": 단계 id가 겹칩니다 (" + step.id() + ")");
			StepType type = StepType.fromJson(step.type())
					.orElseThrow(() -> new IllegalStateException(where + ": 모르는 type '" + step.type() + "' (가능: single-choice, date-choice, time-choice, count, confirm)"));
			if (type.isChoice()) {
				require(step.options() != null && step.options().size() >= 2, where + ": 선택지(options)가 2개 이상 있어야 합니다");
				Set<String> optionIds = new HashSet<>();
				step.options().forEach(o -> require(o.id() != null && optionIds.add(o.id()), where + ": 선택지 id가 없거나 겹칩니다"));
			}
			if (type == StepType.COUNT) {
				require(step.min() != null && step.max() != null && step.min() <= step.max(), where + ": min/max가 잘못되었습니다");
			}
			if (type == StepType.CONFIRM) {
				require(i == file.steps().size() - 1, where + ": 확인(confirm) 단계는 마지막에만 둘 수 있습니다");
			}
		}
	}

	private static void require(boolean condition, String message) {
		if (!condition) {
			throw new IllegalStateException(message);
		}
	}
}
