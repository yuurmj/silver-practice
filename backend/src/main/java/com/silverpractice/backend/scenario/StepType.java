package com.silverpractice.backend.scenario;

import java.util.Arrays;
import java.util.Optional;

/**
 * 단계 유형 (SRS 표 8-3). 시나리오 JSON의 "type" 값.
 * 화면 그리는 방식(kind)은 프론트 타입과 같게 choice / count / confirm 세 가지로 묶는다.
 * 새 유형이 필요하면 여기에 추가하고 프로그램을 고쳐야 한다 (C-3).
 */
public enum StepType {
	SINGLE_CHOICE("single-choice", "choice"),
	DATE_CHOICE("date-choice", "choice"),
	TIME_CHOICE("time-choice", "choice"),
	COUNT("count", "count"),
	CONFIRM("confirm", "confirm");

	private final String jsonName;
	private final String kind;

	StepType(String jsonName, String kind) {
		this.jsonName = jsonName;
		this.kind = kind;
	}

	public String jsonName() {
		return jsonName;
	}

	public String kind() {
		return kind;
	}

	public boolean isChoice() {
		return "choice".equals(kind);
	}

	public static Optional<StepType> fromJson(String value) {
		return Arrays.stream(values()).filter(t -> t.jsonName.equals(value)).findFirst();
	}
}
