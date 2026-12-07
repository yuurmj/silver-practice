package com.silverpractice.backend.setting;

import java.util.Arrays;
import java.util.Optional;

/** 글자 크기 3단계 (프론트 settings.ts: normal 18px / large 24px / xlarge 32px, NFR-04) */
public enum TextSize {
	NORMAL, LARGE, XLARGE;

	public String apiName() {
		return name().toLowerCase();
	}

	public static Optional<TextSize> fromApi(String value) {
		return Arrays.stream(values()).filter(t -> t.apiName().equals(value)).findFirst();
	}
}
