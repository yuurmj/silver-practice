package com.silverpractice.backend.practice;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 단계별 수행 기록 = 시도 (BR-08, SRS 8.1 StepAttempt).
 * 한 세션 × 한 단계에 1건만 있다. 이전 단계로 갔다 오거나 이어 하기, 확인 단계에서 취소 후 다시 해도 같은 시도에 이어서 기록한다.
 * 오류 횟수, 힌트 횟수, 설명 다시 보기 횟수, 소요 시간은 서로 다른 칸에 저장한다 (DR-02, BR-04).
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = { "session_id", "step_id" }))
public class StepAttempt {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "session_id", nullable = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	private PracticeSession session;

	@Column(name = "step_id", nullable = false, length = 64)
	private String stepId;

	/** '다음'/'확인'에서 목표와 다른 값을 제출한 횟수 (BR-01) */
	@Column(nullable = false)
	private int errorCount;

	/** 힌트를 연 횟수 (BR-03) */
	@Column(nullable = false)
	private int hintCount;

	/** 설명 다시 보기 횟수. 힌트와 따로 센다 (BR-04) */
	@Column(nullable = false)
	private int explainCount;

	/** 무입력으로 '설명 다시 보기'를 제안한 횟수. 기록만 하고 판정에 쓰지 않는다 (BR-07) */
	@Column(nullable = false)
	private int idlePromptCount;

	/** 소요 시간(ms). 중단되어 있던 시간은 빠진다. 판정에 쓰지 않는다 (DR-03) */
	@Column(nullable = false)
	private long elapsedMs;

	/** 목표에 맞는 값을 한 번이라도 제출했는지 */
	@Column(nullable = false)
	private boolean passed;

	@Column(nullable = false)
	private Instant startedAt;

	private Instant passedAt;

	@OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<StepSubmission> submissions = new ArrayList<>();

	protected StepAttempt() {
	}

	StepAttempt(PracticeSession session, String stepId, Instant now) {
		this.session = session;
		this.stepId = stepId;
		this.startedAt = now;
	}

	public void recordSubmission(String value, boolean correct, Instant now) {
		submissions.add(new StepSubmission(this, value, correct, now));
		if (correct) {
			if (!passed) {
				passed = true;
				passedAt = now;
			}
		}
		else {
			errorCount++;
		}
	}

	public void recordHint() {
		hintCount++;
	}

	public void recordExplain() {
		explainCount++;
	}

	public void recordIdlePrompt() {
		idlePromptCount++;
	}

	void addElapsed(long ms) {
		elapsedMs += ms;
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

	public int getErrorCount() {
		return errorCount;
	}

	public int getHintCount() {
		return hintCount;
	}

	public int getExplainCount() {
		return explainCount;
	}

	public int getIdlePromptCount() {
		return idlePromptCount;
	}

	public long getElapsedMs() {
		return elapsedMs;
	}

	public boolean isPassed() {
		return passed;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public Instant getPassedAt() {
		return passedAt;
	}

	public List<StepSubmission> getSubmissions() {
		return submissions;
	}
}
