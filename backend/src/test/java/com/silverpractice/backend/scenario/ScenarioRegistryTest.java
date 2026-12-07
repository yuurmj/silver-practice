package com.silverpractice.backend.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.silverpractice.backend.common.ApiException;
import com.silverpractice.backend.scenario.ScenarioFile.OptionFile;
import com.silverpractice.backend.scenario.ScenarioFile.StepFile;

/** 시나리오 JSON 읽기와 검사 (FR-SCN-05, FR-SCN-06, NFR-17) */
class ScenarioRegistryTest {

	private final ScenarioRegistry registry = new ScenarioRegistry("classpath*:scenarios/*.json");

	@Test
	void 카페_주문은_음료_온도_크기_포장_확인_5단계다() {
		Scenario cafe = registry.find("cafe").orElseThrow();
		assertThat(cafe.stepIds()).containsExactly("drink", "temperature", "size", "place", "confirm");
		assertThat(cafe.steps().get(4).type()).isEqualTo(StepType.CONFIRM);
		assertThat(cafe.defaultTargets()).containsEntry("drink", "latte").containsEntry("temperature", "hot");
	}

	@Test
	void 예약은_날짜_시간_인원_확인_4단계다() {
		Scenario reservation = registry.find("reservation").orElseThrow();
		assertThat(reservation.stepIds()).containsExactly("date", "time", "people", "confirm");
		assertThat(reservation.step("date").orElseThrow().type()).isEqualTo(StepType.DATE_CHOICE);
		assertThat(reservation.step("time").orElseThrow().type()).isEqualTo(StepType.TIME_CHOICE);
		assertThat(reservation.step("people").orElseThrow().type()).isEqualTo(StepType.COUNT);
		assertThat(reservation.defaultTargets()).containsEntry("people", 2);
	}

	@Test
	void 데이터_파일만_추가한_시나리오도_읽힌다_NFR17() {
		// src/test/resources/scenarios/food-takeout.json 은 코드 수정 없이 추가한 파일이다
		Scenario food = registry.find("food-takeout").orElseThrow();
		assertThat(food.stepIds()).containsExactly("menu", "count", "pickup", "confirm");
		assertThat(registry.activeScenarios()).extracting(Scenario::id).startsWith("cafe", "reservation");
	}

	@Test
	void 목표값_요약과_안내문구의_target을_채운다() {
		Scenario cafe = registry.find("cafe").orElseThrow();
		assertThat(cafe.task(cafe.defaultTargets())).isEqualTo("카페 라떼 · 따뜻하게 (HOT) · 큰 것 · 매장에서 마시기");
		Scenario.Step drink = cafe.step("drink").orElseThrow();
		assertThat(drink.fill(drink.file().hint(), "americano")).contains("‘아메리카노’");
		Scenario reservation = registry.find("reservation").orElseThrow();
		assertThat(reservation.task(reservation.defaultTargets())).isEqualTo("12월 4일 (목) · 오후 6시 · 2명");
	}

	@Test
	void 목표값_누락은_missingStepIds로_알린다_FR_INS_04() {
		Scenario cafe = registry.find("cafe").orElseThrow();
		assertThatThrownBy(() -> cafe.validateTargets(Map.of("drink", "latte")))
				.isInstanceOfSatisfying(ApiException.class, e -> {
					assertThat(e.getCode()).isEqualTo("MISSING_TARGETS");
					assertThat(e.getDetails().get("missingStepIds")).isEqualTo(List.of("temperature", "size", "place"));
				});
	}

	@Test
	void 선택지에_없는_값과_범위밖_수량은_거부한다() {
		Scenario cafe = registry.find("cafe").orElseThrow();
		Map<String, Object> bad = new HashMap<>(cafe.defaultTargets());
		bad.put("size", "huge");
		assertThatThrownBy(() -> cafe.validateTargets(bad)).isInstanceOf(ApiException.class);

		Scenario reservation = registry.find("reservation").orElseThrow();
		Map<String, Object> tooMany = new HashMap<>(reservation.defaultTargets());
		tooMany.put("people", 11);
		assertThatThrownBy(() -> reservation.validateTargets(tooMany)).isInstanceOf(ApiException.class);

		Map<String, Object> ok = new HashMap<>(reservation.defaultTargets());
		ok.put("people", "3");
		assertThat(reservation.validateTargets(ok)).containsEntry("people", 3);
	}

	@Test
	void 잘못된_시나리오_파일은_이유와_함께_거부한다() {
		StepFile confirmFirst = new StepFile("confirm", "confirm", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
		StepFile choice = new StepFile("a", "single-choice", null, null, null, null, null, null, null, null,
				List.of(new OptionFile("x", "X", null, null), new OptionFile("y", "Y", null, null)), null, null, null, null, null, null);
		ScenarioFile file = new ScenarioFile("bad", "잘못된", null, 1, true, Map.of("a", "x"), List.of(confirmFirst, choice));
		assertThatThrownBy(() -> ScenarioRegistry.validate(file, "bad.json"))
				.hasMessageContaining("확인(confirm) 단계는 마지막에만");

		StepFile unknownType = new StepFile("a", "slider", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
		ScenarioFile file2 = new ScenarioFile("bad2", "잘못된", null, 1, true, Map.of(), List.of(unknownType));
		assertThatThrownBy(() -> ScenarioRegistry.validate(file2, "bad2.json")).hasMessageContaining("모르는 type");
	}
}
