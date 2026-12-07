package com.silverpractice.backend.instructor;

import java.io.IOException;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class ScenarioCatalog {
    public record Option(String value, String label) {}
    public record Step(String id, String label, String kind, List<Option> options, Integer min, Integer max) {
        boolean accepts(Object value) {
            if ("count".equals(kind)) {
                return value instanceof Number number && number.doubleValue() == number.intValue()
                    && number.intValue() >= min && number.intValue() <= max;
            }
            return options.stream().anyMatch(option -> option.value().equals(value));
        }

        String valueLabel(Object value) {
            if ("count".equals(kind)) return ((Number) value).intValue() + "명";
            return options.stream().filter(option -> option.value().equals(value)).findFirst().orElseThrow().label();
        }
    }
    public record Scenario(String id, String title, List<Step> steps) {}
    private final List<Scenario> scenarios;

    public ScenarioCatalog(ObjectMapper mapper) throws IOException {
        try (var stream = new ClassPathResource("scenarios.json").getInputStream()) {
            scenarios = List.of(mapper.readValue(stream, Scenario[].class));
        }
    }

    public List<Scenario> all() { return scenarios; }

    public Scenario get(String id) {
        return scenarios.stream().filter(item -> item.id().equals(id)).findFirst()
            .orElseThrow(() -> new ApiFailure(404, "SCENARIO_NOT_FOUND", "시나리오를 찾을 수 없어요."));
    }
}
