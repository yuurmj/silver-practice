package com.silverpractice.backend.practice;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import com.silverpractice.backend.assignment.Assignment;
import com.silverpractice.backend.common.JsonListConverter;
import com.silverpractice.backend.common.JsonMapConverter;
import com.silverpractice.backend.user.User;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;

/**
 * 연습 1회 (SRS 8.1 PracticeSession).
 * 상태: 진행 중 → 중단 ↔ 진행 중(이어 하기) → 완료 (그림 8-2).
 * 새로고침해도 현재 단계(currentStepId)와 선택값(answers)으로 화면을 되살릴 수 있다 (NFR-13).
 */
@Entity
public class PracticeSession {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "assignment_id", nullable = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	private Assignment assignment;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "learner_id", nullable = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	private User learner;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private PracticeMode mode;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private SessionKind kind;

	/** 복습 세션이 참조하는 원래 연습 세션 (DR-04) */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "original_session_id")
	@OnDelete(action = OnDeleteAction.CASCADE)
	private PracticeSession originalSession;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private SessionStatus status;

	/** 이 세션에서 수행할 단계 ID 순서. 원래 연습은 시나리오 전체, 복습은 고른 단계만 (BR-10) */
	@Convert(converter = JsonListConverter.class)
	@Column(nullable = false, length = 1000)
	private List<String> stepIds = new ArrayList<>();

	/** 지금 보고 있는 단계. 마지막 단계를 통과하면 null(완료 요청만 남음) */
	@Column(length = 64)
	private String currentStepId;

	/** 단계 ID → 현재 선택값 (제출 전 선택도 포함, NFR-13) */
	@Convert(converter = JsonMapConverter.class)
	@Column(nullable = false, length = 4000)
	private Map<String, Object> answers = new LinkedHashMap<>();

	/** 복습 세션에서 과제 목표값으로 미리 채운 단계 값 (BR-10, FR-REV-04) */
	@Convert(converter = JsonMapConverter.class)
	@Column(nullable = false, length = 4000)
	private Map<String, Object> prefilled = new LinkedHashMap<>();

	/** 현재 단계에 들어온 시각. 소요 시간 계산용. 중단 중에는 null이라 시간이 쌓이지 않는다 (BR-08) */
	private Instant currentStepEnteredAt;

	@Column(nullable = false)
	private Instant startedAt;

	private Instant endedAt;

	/** 완료 처리 때 복습 대상 판정을 했는지 (따라 하기는 false, BR-06) */
	@Column(nullable = false)
	private boolean selectionApplied;

	/** 완료 처리 때 새로 복습 대상이 된 단계 (결과 화면용, 다시 조회해도 같은 값) */
	@Convert(converter = JsonListConverter.class)
	@Column(nullable = false, length = 1000)
	private List<String> selectedStepIds = new ArrayList<>();

	/** 완료 처리 때 복습 대상에서 해제된 단계 (BR-05) */
	@Convert(converter = JsonListConverter.class)
	@Column(nullable = false, length = 1000)
	private List<String> releasedStepIds = new ArrayList<>();

	/** 같은 세션을 동시에 고치는 요청을 막는다 (완료 요청 중복 방지, NFR-14) */
	@Version
	private long version;

	@OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<StepAttempt> attempts = new ArrayList<>();

	protected PracticeSession() {
	}

	public PracticeSession(Assignment assignment, PracticeMode mode, SessionKind kind, PracticeSession originalSession,
			List<String> stepIds, Map<String, Object> prefilled, Instant now) {
		this.assignment = assignment;
		this.learner = assignment.getLearner();
		this.mode = mode;
		this.kind = kind;
		this.originalSession = originalSession;
		this.status = SessionStatus.IN_PROGRESS;
		this.stepIds = new ArrayList<>(stepIds);
		this.prefilled = new LinkedHashMap<>(prefilled);
		this.answers = new LinkedHashMap<>(prefilled);
		this.startedAt = now;
		enterStep(stepIds.get(0), now);
	}

	// ---- 상태 변경 ----

	/** 단계에 들어간다. 처음 들어가는 단계면 시도 기록을 만든다 (BR-08). */
	public void enterStep(String stepId, Instant now) {
		accrueElapsed(now);
		this.currentStepId = stepId;
		this.currentStepEnteredAt = stepId == null ? null : now;
		if (stepId != null) {
			attemptFor(stepId, now);
		}
	}

	/** 현재 단계에 머문 시간을 그 단계 시도의 소요 시간에 더한다. */
	public void accrueElapsed(Instant now) {
		if (currentStepId != null && currentStepEnteredAt != null) {
			long ms = Math.max(0, Duration.between(currentStepEnteredAt, now).toMillis());
			findAttempt(currentStepId).ifPresent(a -> a.addElapsed(ms));
			currentStepEnteredAt = now;
		}
	}

	public void abort(Instant now) {
		accrueElapsed(now);
		this.status = SessionStatus.ABORTED;
		this.currentStepEnteredAt = null;
	}

	public void resume(Instant now) {
		this.status = SessionStatus.IN_PROGRESS;
		if (currentStepId != null) {
			this.currentStepEnteredAt = now;
			attemptFor(currentStepId, now);
		}
	}

	public void complete(Instant now, boolean selectionApplied, List<String> selected, List<String> released) {
		accrueElapsed(now);
		this.status = SessionStatus.COMPLETED;
		this.currentStepEnteredAt = null;
		this.endedAt = now;
		this.selectionApplied = selectionApplied;
		this.selectedStepIds = new ArrayList<>(selected);
		this.releasedStepIds = new ArrayList<>(released);
	}

	/** 확인 단계에서 취소하고 처음부터: 선택값을 미리 채운 값만 남기고 첫 단계로 (FR-EDT-05, BR-08) */
	public void restart(Instant now) {
		this.answers = new LinkedHashMap<>(prefilled);
		enterStep(stepIds.get(0), now);
	}

	public void putAnswer(String stepId, Object value) {
		Map<String, Object> copy = new LinkedHashMap<>(answers);
		copy.put(stepId, value);
		this.answers = copy;
	}

	public StepAttempt attemptFor(String stepId, Instant now) {
		return findAttempt(stepId).orElseGet(() -> {
			StepAttempt attempt = new StepAttempt(this, stepId, now);
			attempts.add(attempt);
			return attempt;
		});
	}

	public Optional<StepAttempt> findAttempt(String stepId) {
		return attempts.stream().filter(a -> a.getStepId().equals(stepId)).findFirst();
	}

	// ---- 조회 ----

	public int indexOf(String stepId) {
		return stepIds.indexOf(stepId);
	}

	/** 다음 단계 ID. 마지막 단계면 null */
	public String nextStepId(String stepId) {
		int i = stepIds.indexOf(stepId);
		return i >= 0 && i + 1 < stepIds.size() ? stepIds.get(i + 1) : null;
	}

	public boolean isFinished() {
		return status == SessionStatus.IN_PROGRESS && currentStepId == null;
	}

	public boolean countsForReview() {
		return kind == SessionKind.REVIEW || mode == PracticeMode.SOLO;
	}

	public Long getId() {
		return id;
	}

	public Assignment getAssignment() {
		return assignment;
	}

	public User getLearner() {
		return learner;
	}

	public PracticeMode getMode() {
		return mode;
	}

	public SessionKind getKind() {
		return kind;
	}

	public PracticeSession getOriginalSession() {
		return originalSession;
	}

	public SessionStatus getStatus() {
		return status;
	}

	public List<String> getStepIds() {
		return stepIds;
	}

	public String getCurrentStepId() {
		return currentStepId;
	}

	public Map<String, Object> getAnswers() {
		return answers;
	}

	public Map<String, Object> getPrefilled() {
		return prefilled;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public Instant getEndedAt() {
		return endedAt;
	}

	public boolean isSelectionApplied() {
		return selectionApplied;
	}

	public List<String> getSelectedStepIds() {
		return selectedStepIds;
	}

	public List<String> getReleasedStepIds() {
		return releasedStepIds;
	}

	public List<StepAttempt> getAttempts() {
		return attempts;
	}
}
