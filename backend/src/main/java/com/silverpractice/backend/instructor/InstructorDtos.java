package com.silverpractice.backend.instructor;

import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 강사 API의 요청·응답 모양. 프론트 src/types/instructor.ts와 필드 이름을 맞춘다. */
public final class InstructorDtos {

	private InstructorDtos() {
	}

	// ---- SC-08 강사 홈 ----

	public record NewLearnerRequest(
			@NotBlank(message = "학습자 이름을 입력해 주세요.") @Size(max = 50, message = "이름은 50자 이내로 입력해 주세요.") String name,
			@NotNull(message = "PIN은 숫자 4자리로 입력해 주세요.") @Pattern(regexp = "\\d{4}", message = "PIN은 숫자 4자리로 입력해 주세요.") String pin) {
	}

	public record PinRequest(
			@NotNull(message = "PIN은 숫자 4자리로 입력해 주세요.") @Pattern(regexp = "\\d{4}", message = "PIN은 숫자 4자리로 입력해 주세요.") String pin) {
	}

	/** assignmentCounts 키: not_started, in_progress, aborted, completed */
	public record LearnerSummary(String id, String name, String loginCode, Map<String, Integer> assignmentCounts, int reviewStepCount) {
	}

	public record LearnerList(List<LearnerSummary> learners) {
	}

	// ---- SC-09 과제 배정 ----

	public record ScenarioOption(String value, String label) {
	}

	/** kind가 choice면 options, count면 min/max가 있다 (null 필드는 응답에서 빠진다) */
	@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
	public record ScenarioStep(String id, String label, String kind, String type, List<ScenarioOption> options, Integer min, Integer max,
			String unit) {
	}

	public record ScenarioSummary(String id, String title, List<ScenarioStep> steps) {
	}

	public record ScenarioList(List<ScenarioSummary> scenarios) {
	}

	public record NewAssignmentRequest(String scenarioId, Map<String, Object> targets, List<String> learnerIds, Boolean allowDuplicate) {
	}

	public record CreatedAssignmentItem(String id, String learnerId, String status) {
	}

	public record CreatedAssignment(List<CreatedAssignmentItem> assignments) {
	}

	// ---- SC-10 강사 결과 ----

	public record StepRecord(String stepId, String label, int errors, int hints, int explains, long elapsedMs) {
	}

	public record SessionRecord(String id, String kind, String mode, String status, String originalSessionId, String startedAt,
			String endedAt, List<StepRecord> steps) {
	}

	public record Reason(String kind, int count) {
	}

	public record ReviewStep(String stepId, String label, List<Reason> reasons) {
	}

	public record TargetLabel(String stepLabel, String valueLabel) {
	}

	public record AssignmentResult(String id, String type, String scenarioId, String scenarioTitle, String status, String assignedAt,
			List<TargetLabel> targetLabels, List<SessionRecord> sessions, List<ReviewStep> reviewSteps) {
	}

	public record LearnerRef(String id, String name) {
	}

	public record LearnerResults(LearnerRef learner, List<AssignmentResult> assignments) {
	}
}
