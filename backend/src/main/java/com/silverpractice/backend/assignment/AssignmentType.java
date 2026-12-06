package com.silverpractice.backend.assignment;

/** 과제 유형: 강사가 배정한 과제(ASSIGNED) / 과제 없이 연습할 때 쓰는 자율 연습 과제(SELF) */
public enum AssignmentType {
	ASSIGNED, SELF;

	public String apiName() {
		return name().toLowerCase();
	}
}
