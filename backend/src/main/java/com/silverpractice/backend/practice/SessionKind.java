package com.silverpractice.backend.practice;

/** 세션 유형: 원래 연습(practice) / 복습(review) (DR-04) */
public enum SessionKind {
	PRACTICE, REVIEW;

	public String apiName() {
		return name().toLowerCase();
	}
}
