package com.silverpractice.backend.extension;

import java.time.Instant;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import com.silverpractice.backend.practice.PracticeSession;
import com.silverpractice.backend.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * 강사 피드백 (SRS 8.1 Feedback). 추가 구현 기능(FR-INS-08, FR-RES-03)이라 이번에는 테이블 구조만 두고 API는 만들지 않는다.
 */
@Entity
public class Feedback {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "session_id", nullable = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	private PracticeSession session;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "instructor_id")
	@OnDelete(action = OnDeleteAction.SET_NULL)
	private User instructor;

	@Column(nullable = false, length = 2000)
	private String content;

	@Column(nullable = false)
	private Instant createdAt;

	private Instant updatedAt;

	protected Feedback() {
	}

	public Long getId() {
		return id;
	}

	public PracticeSession getSession() {
		return session;
	}

	public User getInstructor() {
		return instructor;
	}

	public String getContent() {
		return content;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
