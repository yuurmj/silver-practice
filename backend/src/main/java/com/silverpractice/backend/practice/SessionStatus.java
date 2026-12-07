package com.silverpractice.backend.practice;

/** 세션 상태: 진행 중 / 중단 / 완료 (그림 8-2) */
public enum SessionStatus {
	IN_PROGRESS, ABORTED, COMPLETED;

	public String apiName() {
		return name().toLowerCase();
	}
}
