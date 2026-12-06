package com.silverpractice.backend.review;

import java.time.Instant;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import com.silverpractice.backend.assignment.Assignment;
import com.silverpractice.backend.user.User;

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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 복습 대상 집계 (SRS 8.1 WeakStepProfile). 과제 × 단계마다 1건.
 * 학습자 화면에서는 '취약' 대신 '다시 연습할 단계'로 부른다 (BR-15).
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = { "assignment_id", "step_id" }))
public class WeakStepProfile {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "learner_id", nullable = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	private User learner;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "assignment_id", nullable = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	private Assignment assignment;

	@Column(name = "step_id", nullable = false, length = 64)
	private String stepId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private WeakStepStatus status;

	/** 선정 사유: 선정한 세션에서의 오류 횟수 */
	@Column(nullable = false)
	private int errorCount;

	/** 선정 사유: 선정한 세션에서의 힌트 횟수 */
	@Column(nullable = false)
	private int hintCount;

	/** 오류·힌트 없이 혼자 수행한 연속 횟수 (BR-05) */
	@Column(nullable = false)
	private int consecutiveCleanCount;

	@Column(nullable = false)
	private Instant selectedAt;

	private Instant releasedAt;

	@Column(nullable = false)
	private Instant updatedAt;

	protected WeakStepProfile() {
	}

	public WeakStepProfile(Assignment assignment, String stepId, Instant now) {
		this.learner = assignment.getLearner();
		this.assignment = assignment;
		this.stepId = stepId;
		this.status = WeakStepStatus.TARGET;
		this.selectedAt = now;
		this.updatedAt = now;
	}

	/** ReviewRules가 정한 결정을 반영한다. */
	public void apply(ReviewRules.Decision decision, int errors, int hints, Instant now) {
		switch (decision) {
			case SELECT -> {
				status = WeakStepStatus.TARGET;
				errorCount = errors;
				hintCount = hints;
				consecutiveCleanCount = 0;
				selectedAt = now;
				releasedAt = null;
			}
			case COUNT_CLEAN -> consecutiveCleanCount++;
			case RELEASE -> {
				consecutiveCleanCount++;
				status = WeakStepStatus.RELEASED;
				releasedAt = now;
			}
			case RESET_STREAK -> consecutiveCleanCount = 0;
			case NONE -> {
				return;
			}
		}
		updatedAt = now;
	}

	public boolean isTarget() {
		return status == WeakStepStatus.TARGET;
	}

	public Long getId() {
		return id;
	}

	public User getLearner() {
		return learner;
	}

	public Assignment getAssignment() {
		return assignment;
	}

	public String getStepId() {
		return stepId;
	}

	public WeakStepStatus getStatus() {
		return status;
	}

	public int getErrorCount() {
		return errorCount;
	}

	public int getHintCount() {
		return hintCount;
	}

	public int getConsecutiveCleanCount() {
		return consecutiveCleanCount;
	}

	public Instant getSelectedAt() {
		return selectedAt;
	}

	public Instant getReleasedAt() {
		return releasedAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
