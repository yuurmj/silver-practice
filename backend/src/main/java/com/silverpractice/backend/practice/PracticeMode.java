package com.silverpractice.backend.practice;

import java.util.Arrays;
import java.util.Optional;

/** 수행 모드: 따라 하기(follow) / 혼자 하기(solo) */
public enum PracticeMode {
	FOLLOW, SOLO;

	public String apiName() {
		return name().toLowerCase();
	}

	public static Optional<PracticeMode> fromApi(String value) {
		return Arrays.stream(values()).filter(m -> m.apiName().equals(value)).findFirst();
	}
}
