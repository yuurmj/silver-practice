package com.silverpractice.backend.practice;

import java.time.Instant;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/** 시도 안의 제출 이력 한 줄: 제출값, 판정, 시각 (SRS 8.1 StepAttempt의 제출 이력) */
@Entity
public class StepSubmission {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "attempt_id", nullable = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	private StepAttempt attempt;

	/** 제출값을 문자열로 저장 (수량은 "2"처럼). 확인 단계는 null */
	@Column(length = 200)
	private String submittedValue;

	@Column(nullable = false)
	private boolean correct;

	@Column(nullable = false)
	private Instant submittedAt;

	protected StepSubmission() {
	}

	StepSubmission(StepAttempt attempt, String submittedValue, boolean correct, Instant submittedAt) {
		this.attempt = attempt;
		this.submittedValue = submittedValue;
		this.correct = correct;
		this.submittedAt = submittedAt;
	}

	public Long getId() {
		return id;
	}

	public String getSubmittedValue() {
		return submittedValue;
	}

	public boolean isCorrect() {
		return correct;
	}

	public Instant getSubmittedAt() {
		return submittedAt;
	}
}
