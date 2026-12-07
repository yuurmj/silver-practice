package com.silverpractice.backend.instructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.silverpractice.backend.assignment.Assignment;
import com.silverpractice.backend.instructor.InstructorDtos.AssignmentResult;
import com.silverpractice.backend.instructor.InstructorDtos.LearnerRef;
import com.silverpractice.backend.instructor.InstructorDtos.LearnerResults;
import com.silverpractice.backend.instructor.InstructorDtos.Reason;
import com.silverpractice.backend.instructor.InstructorDtos.ReviewStep;
import com.silverpractice.backend.instructor.InstructorDtos.SessionRecord;
import com.silverpractice.backend.instructor.InstructorDtos.StepRecord;
import com.silverpractice.backend.instructor.InstructorDtos.TargetLabel;
import com.silverpractice.backend.link.LearnerAccess;
import com.silverpractice.backend.practice.PracticeSession;
import com.silverpractice.backend.practice.PracticeSessionRepository;
import com.silverpractice.backend.practice.SessionViewFactory;
import com.silverpractice.backend.practice.StepAttempt;
import com.silverpractice.backend.scenario.Scenario;
import com.silverpractice.backend.scenario.ScenarioRegistry;
import com.silverpractice.backend.user.User;

/**
 * 강사 결과 화면 (SC-10, FR-INS-05~07, UC-16, UC-17).
 * 연결된 학습자의 과제별 수행 상태, 단계별 오류·힌트·소요 시간, 복습 대상, 원래 연습과 복습 기록을 구분해 보여 준다.
 */
@Service
@Transactional(readOnly = true)
public class InstructorResultService {

	private final LearnerAccess access;
	private final InstructorLearnerService learnerService;
	private final PracticeSessionRepository sessions;
	private final ScenarioRegistry scenarios;
	private final SessionViewFactory views;

	public InstructorResultService(LearnerAccess access, InstructorLearnerService learnerService, PracticeSessionRepository sessions,
			ScenarioRegistry scenarios, SessionViewFactory views) {
		this.access = access;
		this.learnerService = learnerService;
		this.sessions = sessions;
		this.scenarios = scenarios;
		this.views = views;
	}

	public LearnerResults results(Long instructorId, Long learnerId) {
		User learner = access.requireLinkedLearner(instructorId, learnerId);
		List<AssignmentResult> results = new ArrayList<>();
		for (Assignment a : learnerService.visibleAssignments(instructorId, learnerId)) {
			Optional<Scenario> scenario = scenarios.find(a.getScenarioId());
			if (scenario.isEmpty()) {
				continue;
			}
			results.add(toResult(a, scenario.get()));
		}
		return new LearnerResults(new LearnerRef(String.valueOf(learner.getId()), learner.getName()), results);
	}

	private AssignmentResult toResult(Assignment a, Scenario scenario) {
		List<TargetLabel> targetLabels = scenario.targetSteps().stream()
				.map(step -> new TargetLabel(step.summaryLabel(), step.valueLabel(a.getTargets().get(step.id()))))
				.toList();
		List<SessionRecord> sessionRecords = sessions.findByAssignmentIdOrderByStartedAtDescIdDesc(a.getId()).stream()
				.map(s -> toRecord(s, scenario))
				.toList();
		List<ReviewStep> reviewSteps = views.reviewSteps(a.getId(), scenario).stream()
				.map(r -> new ReviewStep(r.stepId(), r.label(), r.reasons().stream().map(x -> new Reason(x.kind(), x.count())).toList()))
				.toList();
		return new AssignmentResult(String.valueOf(a.getId()), a.getType().apiName(), a.getScenarioId(), scenario.title(),
				a.getStatus().apiName(), a.getCreatedAt().toString(), targetLabels, sessionRecords, reviewSteps);
	}

	private static SessionRecord toRecord(PracticeSession s, Scenario scenario) {
		List<StepRecord> steps = s.getStepIds().stream().map(stepId -> {
			String label = scenario.step(stepId).map(Scenario.Step::resultLabel).orElse(stepId);
			Optional<StepAttempt> attempt = s.findAttempt(stepId);
			return new StepRecord(stepId, label,
					attempt.map(StepAttempt::getErrorCount).orElse(0),
					attempt.map(StepAttempt::getHintCount).orElse(0),
					attempt.map(StepAttempt::getExplainCount).orElse(0),
					attempt.map(StepAttempt::getElapsedMs).orElse(0L));
		}).toList();
		return new SessionRecord(String.valueOf(s.getId()), s.getKind().apiName(), s.getMode().apiName(), s.getStatus().apiName(),
				s.getOriginalSession() == null ? null : String.valueOf(s.getOriginalSession().getId()),
				s.getStartedAt().toString(), s.getEndedAt() == null ? null : s.getEndedAt().toString(), steps);
	}
}
