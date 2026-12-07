package com.silverpractice.backend.practice;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/** 학습자 연습 API의 응답 모양 */
public final class PracticeViews {

	private PracticeViews() {
	}

	// ---- 연습 시나리오 조회 (GET /learner/scenarios/{id}) ----

	public record Coach(String title, String body) {
	}

	public record Option(String id, String title, String sub, String summary) {
	}

	/** 프론트 lib/practice.ts의 PracticeStep과 같은 필드. 단계 종류에 없는 필드는 응답에서 빠진다 */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record StepView(String id, String kind, String type, String label, String resultLabel, String summaryLabel, String question,
			String explain, String hint, Coach coach, String layout, List<Option> options, String correctId, String unit, Integer min,
			Integer max, Integer start, Integer target, String confirmLabel, String cancelLabel) {
	}

	public record ScenarioView(String id, String name, String title, String task, List<String> summaryLines, String assignmentId,
			String assignmentType, Map<String, Object> targets, List<StepView> steps) {
	}

	// ---- 세션 ----

	public record Submission(Object value, boolean correct, String submittedAt) {
	}

	/** 학습자에게 보이는 단계 기록. 소요 시간은 학습자 화면에 보이지 않으므로 넣지 않는다 (UC-10 비고) */
	public record StepRecord(String stepId, String label, int errors, int hints, int explains, int idlePrompts, boolean passed,
			List<Submission> submissions) {
	}

	public record PrefilledStep(String stepId, String label, Object value, String valueLabel) {
	}

	public record Reason(String kind, int count) {
	}

	public record ReviewStep(String stepId, String label, List<Reason> reasons) {
	}

	/** 지금 다시 연습할 단계 하나. consecutiveCleanCount: 뽑힌 뒤 오류·힌트 없이 이어서 해낸 횟수(2가 되면 빠진다, BR-05) */
	public record ReviewPlanStep(String stepId, String label, List<Reason> reasons, int consecutiveCleanCount) {
	}

	/**
	 * 부분 복습 준비 정보 (SC-06). 서버 기록 기준이라 다른 기기에서 한 연습도 반영된다.
	 * originalSessionId: 부분 복습을 시작할 때 쓸 이 과제의 가장 최근 완료 세션. 완료한 연습이 없으면 null.
	 */
	public record ReviewPlan(String assignmentId, String originalSessionId, List<ReviewPlanStep> reviewSteps) {
	}

	/** 완료한 세션의 결과 (SC-05). selectionApplied=false면 따라 하기라서 복습 대상을 고르지 않은 것 (BR-06) */
	public record SessionResult(boolean selectionApplied, List<ReviewStep> reviewSteps, List<String> selectedStepIds,
			List<String> releasedStepIds) {
	}

	public record SessionView(String id, String assignmentId, String assignmentType, String scenarioId, String scenarioTitle, String kind,
			String mode, String status, String originalSessionId, List<String> stepIds, String currentStepId, Integer currentStepIndex,
			int totalSteps, Map<String, Object> answers, Map<String, Object> prefilled, List<PrefilledStep> prefilledSteps,
			boolean readyToComplete, String startedAt, String endedAt, List<StepRecord> steps, SessionResult result) {
	}

	public record Judgement(String stepId, boolean correct, List<String> mismatchedStepIds, String nextStepId, boolean readyToComplete) {

		public Judgement {
			mismatchedStepIds = new ArrayList<>(mismatchedStepIds);
		}
	}

	public record ActionResult(SessionView session, Judgement judgement) {
	}

	public record SessionSummary(String id, String assignmentId, String assignmentType, String scenarioId, String scenarioTitle, String kind,
			String mode, String status, String originalSessionId, String startedAt, String endedAt, String currentStepId, int totalSteps,
			int passedSteps) {
	}

	public record SessionList(List<SessionSummary> sessions) {
	}

	// ---- 요청 ----

	public record StartRequest(String mode, String assignmentId, String scenarioId) {
	}

	/**
	 * 연습 저장 요청. action 값:
	 * select(선택만 바꿈), submit('다음'/'확인'), hint, explain(설명 다시 보기), idle(무입력 안내 제안),
	 * back(이전 단계), edit(확인 단계 항목 수정), restart(확인 단계에서 취소하고 처음부터), abort(중단), resume(이어 하기)
	 */
	public record ActionRequest(String action, String stepId, Object value) {
	}

	public record ReviewRequest(List<String> stepIds) {
	}
}
