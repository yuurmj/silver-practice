package com.silverpractice.backend.common;

import java.util.Map;

/**
 * 모든 에러 응답의 본문 형식.
 * 프론트(instructorApi.ts)는 message와 details.missingStepIds를 읽는다.
 */
public record ErrorResponse(String code, String message, Map<String, Object> details) {

	public static ErrorResponse of(String code, String message) {
		return new ErrorResponse(code, message, Map.of());
	}
}
