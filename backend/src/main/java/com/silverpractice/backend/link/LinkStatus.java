package com.silverpractice.backend.link;

/**
 * 연결 상태 (SRS 8.1: 요청/동의됨/거절/철회/해제).
 * ACTIVE가 '동의됨(연결됨)'에 해당한다. 강사 연결은 강사가 등록하는 즉시 ACTIVE다.
 */
public enum LinkStatus {
	REQUESTED, ACTIVE, REJECTED, REVOKED, UNLINKED
}
