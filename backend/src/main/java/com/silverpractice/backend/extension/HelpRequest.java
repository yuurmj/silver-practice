package com.silverpractice.backend.extension;

import java.time.Instant;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import com.silverpractice.backend.practice.PracticeSession;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * 도움 요청 (SRS 8.1 HelpRequest). 추가 구현 기능(FR-HLP)이라 이번에는 테이블 구조만 두고 API는 만들지 않는다.
 */
@Entity
public class HelpRequest {

	public enum Status {
		WAITING, ANSWERED
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "session_id", nullable = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	private PracticeSession session;

	@Column(nullable = false, length = 64)
	private String stepId;

	/** 직전 오류 내역 (최근 제출값과 판정, BR-11) */
	@Column(length = 2000)
	private String recentErrors;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private Status status = Status.WAITING;

	@Column(length = 2000)
	private String response;

	@Column(nullable = false)
	private Instant requestedAt;

	private Instant respondedAt;

	protected HelpRequest() {
	}

	public Long getId() {
		return id;
	}

	public PracticeSession getSession() {
		return session;
	}

	public String getStepId() {
		return stepId;
	}

	public String getRecentErrors() {
		return recentErrors;
	}

	public Status getStatus() {
		return status;
	}

	public String getResponse() {
		return response;
	}

	public Instant getRequestedAt() {
		return requestedAt;
	}

	public Instant getRespondedAt() {
		return respondedAt;
	}
}
