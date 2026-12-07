package com.silverpractice.backend.assignment;

/**
 * 과제 수행 상태 (SRS 8.1: 미시작/진행 중/중단/완료/종료).
 * API에는 not_started, in_progress, aborted, completed, closed로 내보낸다 (프론트 types/instructor.ts와 같은 값).
 */
public enum AssignmentStatus {
	NOT_STARTED, IN_PROGRESS, ABORTED, COMPLETED, CLOSED;

	public String apiName() {
		return name().toLowerCase();
	}
}
