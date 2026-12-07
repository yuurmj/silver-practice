package com.silverpractice.backend.assignment;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import com.silverpractice.backend.common.JsonMapConverter;
import com.silverpractice.backend.user.User;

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

/**
 * 학습자에게 배정된 과제 (SRS 8.1 Assignment).
 * 단계별 목표값은 시나리오가 아니라 여기에 저장한다 (DR-01).
 * 과제 없이 시나리오를 직접 연습하면 자율 연습 과제(SELF)를 학습자·시나리오마다 하나만 만든다 (FR-SCN-04, DR-07).
 */
@Entity
public class Assignment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "learner_id", nullable = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	private User learner;

	/** 배정한 강사. 자율 연습 과제는 null */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "instructor_id")
	@OnDelete(action = OnDeleteAction.SET_NULL)
	private User instructor;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private AssignmentType type;

	@Column(nullable = false, length = 64)
	private String scenarioId;

	/** 단계 ID → 목표값 (선택 단계는 선택지 id 문자열, 수량 단계는 정수) */
	@Convert(converter = JsonMapConverter.class)
	@Column(nullable = false, length = 4000)
	private Map<String, Object> targets = new LinkedHashMap<>();

	/** 수정 목표 (추가 구현 FR-INS-04A). 이번 구현에서는 저장만 할 수 있게 칸만 둔다 */
	@Convert(converter = JsonMapConverter.class)
	@Column(length = 4000)
	private Map<String, Object> editTargets;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private AssignmentStatus status;

	/**
	 * 자율 연습 과제의 중복 방지 키 ("학습자ID:시나리오ID"). 배정 과제는 null.
	 * unique 제약으로 학습자·시나리오당 자율 연습 과제가 하나만 생기게 한다 (DR-07).
	 */
	@Column(unique = true, length = 100)
	private String selfPracticeKey;

	@Column(nullable = false)
	private Instant createdAt;

	private Instant completedAt;

	private Instant closedAt;

	protected Assignment() {
	}

	public static Assignment assigned(User learner, User instructor, String scenarioId, Map<String, Object> targets, Instant now) {
		Assignment a = new Assignment();
		a.learner = learner;
		a.instructor = instructor;
		a.type = AssignmentType.ASSIGNED;
		a.scenarioId = scenarioId;
		a.targets = new LinkedHashMap<>(targets);
		a.status = AssignmentStatus.NOT_STARTED;
		a.createdAt = now;
		return a;
	}

	public static Assignment selfPractice(User learner, String scenarioId, Map<String, Object> defaultTargets, Instant now) {
		Assignment a = new Assignment();
		a.learner = learner;
		a.type = AssignmentType.SELF;
		a.scenarioId = scenarioId;
		a.targets = new LinkedHashMap<>(defaultTargets);
		a.status = AssignmentStatus.NOT_STARTED;
		a.selfPracticeKey = selfKey(learner.getId(), scenarioId);
		a.createdAt = now;
		return a;
	}

	public static String selfKey(Long learnerId, String scenarioId) {
		return learnerId + ":" + scenarioId;
	}

	/** 연습을 시작하거나 이어 하면 진행 중이 된다. 이미 완료한 과제는 완료로 남는다. */
	public void markInProgress() {
		if (status == AssignmentStatus.NOT_STARTED || status == AssignmentStatus.ABORTED) {
			status = AssignmentStatus.IN_PROGRESS;
		}
	}

	public void markAborted() {
		if (status == AssignmentStatus.IN_PROGRESS) {
			status = AssignmentStatus.ABORTED;
		}
	}

	public void markCompleted(Instant now) {
		if (status != AssignmentStatus.CLOSED && status != AssignmentStatus.COMPLETED) {
			status = AssignmentStatus.COMPLETED;
			completedAt = now;
		}
	}

	/** 연결 해제로 종료 (BR-17). 완료한 과제는 그대로 둔다. */
	public void close(Instant now) {
		if (status != AssignmentStatus.COMPLETED && status != AssignmentStatus.CLOSED) {
			status = AssignmentStatus.CLOSED;
			closedAt = now;
		}
	}

	public boolean isClosed() {
		return status == AssignmentStatus.CLOSED;
	}

	public Long getId() {
		return id;
	}

	public User getLearner() {
		return learner;
	}

	public User getInstructor() {
		return instructor;
	}

	public AssignmentType getType() {
		return type;
	}

	public String getScenarioId() {
		return scenarioId;
	}

	public Map<String, Object> getTargets() {
		return targets;
	}

	public Map<String, Object> getEditTargets() {
		return editTargets;
	}

	public AssignmentStatus getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getCompletedAt() {
		return completedAt;
	}

	public Instant getClosedAt() {
		return closedAt;
	}
}
