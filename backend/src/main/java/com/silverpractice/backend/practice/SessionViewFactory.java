package com.silverpractice.backend.practice;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.silverpractice.backend.assignment.Assignment;
import com.silverpractice.backend.practice.PracticeViews.Coach;
import com.silverpractice.backend.practice.PracticeViews.Option;
import com.silverpractice.backend.practice.PracticeViews.PrefilledStep;
import com.silverpractice.backend.practice.PracticeViews.Reason;
import com.silverpractice.backend.practice.PracticeViews.ReviewStep;
import com.silverpractice.backend.practice.PracticeViews.ScenarioView;
import com.silverpractice.backend.practice.PracticeViews.SessionResult;
import com.silverpractice.backend.practice.PracticeViews.SessionSummary;
import com.silverpractice.backend.practice.PracticeViews.SessionView;
import com.silverpractice.backend.practice.PracticeViews.StepRecord;
import com.silverpractice.backend.practice.PracticeViews.StepView;
import com.silverpractice.backend.practice.PracticeViews.Submission;
import com.silverpractice.backend.review.WeakStepProfile;
import com.silverpractice.backend.review.WeakStepProfileRepository;
import com.silverpractice.backend.review.WeakStepStatus;
import com.silverpractice.backend.scenario.Scenario;
import com.silverpractice.backend.scenario.ScenarioFile.StepFile;
import com.silverpractice.backend.scenario.StepType;

/** 엔티티를 학습자 API 응답 모양으로 바꾼다 */
@Component
public class SessionViewFactory {

	private final WeakStepProfileRepository weakSteps;

	public SessionViewFactory(WeakStepProfileRepository weakSteps) {
		this.weakSteps = weakSteps;
	}

	/** 과제 목표값으로 정답·힌트 문구를 채운 연습 시나리오 (FR-SCN-03, FR-GUD-01) */
	public ScenarioView scenarioView(Scenario scenario, Assignment assignment, Map<String, Object> targets) {
		List<StepView> steps = scenario.steps().stream().map(step -> stepView(step, targets.get(step.id()))).toList();
		return new ScenarioView(scenario.id(), scenario.title(), scenario.title(), scenario.task(targets), scenario.summaryLines(targets),
				assignment == null ? null : String.valueOf(assignment.getId()),
				assignment == null ? "self" : assignment.getType().apiName(),
				targets, steps);
	}

	private static StepView stepView(Scenario.Step step, Object target) {
		StepFile f = step.file();
		Coach coach = f.coach() == null ? null : new Coach(f.coach().title(), step.fill(f.coach().body(), target));
		List<Option> options = step.type().isChoice()
				? step.options().stream().map(o -> new Option(o.id(), o.title(), o.sub(), o.summary())).toList()
				: null;
		boolean count = step.type() == StepType.COUNT;
		return new StepView(step.id(), step.type().kind(), step.type().jsonName(), f.label(), step.resultLabel(), step.summaryLabel(),
				f.question(), f.explain(), step.fill(f.hint(), target), coach, f.layout(), options,
				step.type().isChoice() ? (String) target : null,
				count ? f.unit() : null, count ? f.min() : null, count ? f.max() : null,
				count ? (f.start() != null ? f.start() : f.min()) : null,
				count ? (Integer) target : null,
				f.confirmLabel(), f.cancelLabel());
	}

	public SessionView sessionView(PracticeSession s, Scenario scenario) {
		Assignment a = s.getAssignment();
		List<StepRecord> steps = new ArrayList<>();
		for (String stepId : s.getStepIds()) {
			Optional<Scenario.Step> step = scenario.step(stepId);
			String label = step.map(Scenario.Step::resultLabel).orElse(stepId);
			Optional<StepAttempt> attempt = s.findAttempt(stepId);
			List<Submission> submissions = attempt.map(at -> at.getSubmissions().stream()
					.map(sub -> new Submission(step.flatMap(st -> st.normalize(sub.getSubmittedValue())).orElse(sub.getSubmittedValue()),
							sub.isCorrect(), sub.getSubmittedAt().toString()))
					.toList()).orElse(List.of());
			steps.add(new StepRecord(stepId, label,
					attempt.map(StepAttempt::getErrorCount).orElse(0),
					attempt.map(StepAttempt::getHintCount).orElse(0),
					attempt.map(StepAttempt::getExplainCount).orElse(0),
					attempt.map(StepAttempt::getIdlePromptCount).orElse(0),
					attempt.map(StepAttempt::isPassed).orElse(false),
					submissions));
		}
		List<PrefilledStep> prefilledSteps = new ArrayList<>();
		for (Scenario.Step step : scenario.targetSteps()) {
			if (s.getPrefilled().containsKey(step.id())) {
				Object value = s.getPrefilled().get(step.id());
				prefilledSteps.add(new PrefilledStep(step.id(), step.summaryLabel(), value, step.valueLabel(value)));
			}
		}
		Integer index = s.getCurrentStepId() == null ? null : s.indexOf(s.getCurrentStepId());
		return new SessionView(String.valueOf(s.getId()), String.valueOf(a.getId()), a.getType().apiName(), a.getScenarioId(),
				scenario.title(), s.getKind().apiName(), s.getMode().apiName(), s.getStatus().apiName(),
				s.getOriginalSession() == null ? null : String.valueOf(s.getOriginalSession().getId()),
				s.getStepIds(), s.getCurrentStepId(), index, s.getStepIds().size(),
				new LinkedHashMap<>(s.getAnswers()), new LinkedHashMap<>(s.getPrefilled()), prefilledSteps,
				s.isFinished(), s.getStartedAt().toString(), s.getEndedAt() == null ? null : s.getEndedAt().toString(),
				steps, s.getStatus() == SessionStatus.COMPLETED ? result(s, scenario) : null);
	}

	/**
	 * 결과 화면 정보 (FR-RES-01, FR-REV-01).
	 * reviewSteps는 이 과제의 현재 '다시 연습할 단계' 전체(이전 세션에서 선정된 것 포함)다. 따라 하기 세션이면 빈 목록 (UC-10 A2).
	 */
	public SessionResult result(PracticeSession s, Scenario scenario) {
		List<ReviewStep> reviewSteps = s.isSelectionApplied() ? reviewSteps(s.getAssignment().getId(), scenario) : List.of();
		return new SessionResult(s.isSelectionApplied(), reviewSteps, s.getSelectedStepIds(), s.getReleasedStepIds());
	}

	/** 과제의 현재 복습 대상을 시나리오 순서대로 */
	public List<ReviewStep> reviewSteps(Long assignmentId, Scenario scenario) {
		List<String> order = scenario.stepIds();
		return weakSteps.findByAssignmentIdAndStatus(assignmentId, WeakStepStatus.TARGET).stream()
				.sorted(Comparator.comparingInt(p -> order.indexOf(p.getStepId())))
				.map(p -> new ReviewStep(p.getStepId(), scenario.step(p.getStepId()).map(Scenario.Step::resultLabel).orElse(p.getStepId()),
						reasons(p)))
				.toList();
	}

	public static List<Reason> reasons(WeakStepProfile p) {
		List<Reason> reasons = new ArrayList<>();
		if (p.getErrorCount() > 0) {
			reasons.add(new Reason("errors", p.getErrorCount()));
		}
		if (p.getHintCount() > 0) {
			reasons.add(new Reason("hints", p.getHintCount()));
		}
		return reasons;
	}

	public SessionSummary summary(PracticeSession s, String scenarioTitle) {
		Assignment a = s.getAssignment();
		int passed = (int) s.getAttempts().stream().filter(StepAttempt::isPassed).count();
		return new SessionSummary(String.valueOf(s.getId()), String.valueOf(a.getId()), a.getType().apiName(), a.getScenarioId(),
				scenarioTitle, s.getKind().apiName(), s.getMode().apiName(), s.getStatus().apiName(),
				s.getOriginalSession() == null ? null : String.valueOf(s.getOriginalSession().getId()),
				s.getStartedAt().toString(), s.getEndedAt() == null ? null : s.getEndedAt().toString(), s.getCurrentStepId(),
				s.getStepIds().size(), passed);
	}
}
