package com.silverpractice.backend.user;

/** 사용자 역할 (FR-ACC-01). 이번 구현에서 로그인해 쓰는 역할은 LEARNER, INSTRUCTOR 두 가지다. */
public enum Role {
	LEARNER, INSTRUCTOR, ASSISTANT, ADMIN;

	/** API 응답에 쓰는 소문자 이름 (learner, instructor ...) */
	public String apiName() {
		return name().toLowerCase();
	}
}
