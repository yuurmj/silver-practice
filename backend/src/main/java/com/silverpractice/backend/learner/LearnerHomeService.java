package com.silverpractice.backend.learner;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.silverpractice.backend.assignment.Assignment;
import com.silverpractice.backend.assignment.AssignmentRepository;
import com.silverpractice.backend.assignment.AssignmentStatus;
import com.silverpractice.backend.assignment.AssignmentType;
import com.silverpractice.backend.practice.PracticeSession;
import com.silverpractice.backend.practice.PracticeSessionRepository;
import com.silverpractice.backend.practice.SessionStatus;
import com.silverpractice.backend.review.WeakStepProfileRepository;
import com.silverpractice.backend.review.WeakStepStatus;
import com.silverpractice.backend.scenario.Scenario;
import com.silverpractice.backend.scenario.ScenarioRegistry;
import com.silverpractice.backend.user.User;
import com.silverpractice.backend.user.UserRepository;

/** 학습자 홈 (SC-02, FR-SCN-01): 배정된 과제 목록과 활성 시나리오 목록 */
@Service
@Transactional(readOnly = true)
public class LearnerHomeService {

	private final UserRepository users;
	private final AssignmentRepository assignments;
	private final PracticeSessionRepository sessions;
	private final WeakStepProfileRepository weakSteps;
	private final ScenarioRegistry scenarios;

	public LearnerHomeService(UserRepository users, AssignmentRepository assignments, PracticeSessionRepository sessions,
			WeakStepProfileRepository weakSteps, ScenarioRegistry scenarios) {
		this.users = users;
		this.assignments = assignments;
		this.sessions = sessions;
		this.weakSteps = weakSteps;
		this.scenarios = scenarios;
	}

	/** 이어 할 수 있는 세션 (진행 중 또는 중단, FR-PRC-07) */
	public record ResumableSession(String id, String kind, String mode, String status, String currentStepId) {

		static ResumableSession from(PracticeSession s) {
			return new ResumableSession(String.valueOf(s.getId()), s.getKind().apiName(), s.getMode().apiName(), s.getStatus().apiName(),
					s.getCurrentStepId());
		}
	}

	public record HomeAssignment(String assignmentId, String scenarioId, String title, String task, List<String> summaryLines,
			String status, String assignedAt, String instructorName, ResumableSession resumableSession, int reviewStepCount) {
	}

	public record HomeScenario(String id, String title, String subtitle, String selfAssignmentId, ResumableSession resumableSession,
			int reviewStepCount) {
	}

	public record LearnerHome(String name, List<HomeAssignment> assignments, List<HomeScenario> otherScenarios) {
	}

	public LearnerHome home(Long learnerId) {
		User learner = users.findById(learnerId).orElseThrow();

		List<HomeAssignment> assigned = new ArrayList<>();
		for (Assignment a : assignments.findByLearnerIdAndTypeAndStatusNotOrderByCreatedAtDescIdDesc(learnerId, AssignmentType.ASSIGNED,
				AssignmentStatus.CLOSED)) {
			Optional<Scenario> scenario = scenarios.find(a.getScenarioId());
			if (scenario.isEmpty()) {
				continue; // 시나리오 파일이 없어진 과제는 보여 줄 수 없다
			}
			assigned.add(new HomeAssignment(String.valueOf(a.getId()), a.getScenarioId(), scenario.get().title(),
					scenario.get().task(a.getTargets()), scenario.get().summaryLines(a.getTargets()), a.getStatus().apiName(),
					a.getCreatedAt().toString(), a.getInstructor() == null ? null : a.getInstructor().getName(),
					resumable(a.getId()).orElse(null), reviewStepCount(a.getId())));
		}

		Map<String, Assignment> selfByScenario = assignments
				.findByLearnerIdAndTypeAndStatusNotOrderByCreatedAtDescIdDesc(learnerId, AssignmentType.SELF, AssignmentStatus.CLOSED)
				.stream().collect(Collectors.toMap(Assignment::getScenarioId, Function.identity(), (x, y) -> x));
		List<HomeScenario> others = scenarios.activeScenarios().stream().map(s -> {
			Assignment self = selfByScenario.get(s.id());
			if (self == null) {
				return new HomeScenario(s.id(), s.title(), s.subtitle(), null, null, 0);
			}
			return new HomeScenario(s.id(), s.title(), s.subtitle(), String.valueOf(self.getId()), resumable(self.getId()).orElse(null),
					reviewStepCount(self.getId()));
		}).toList();

		return new LearnerHome(learner.getName(), assigned, others);
	}

	private Optional<ResumableSession> resumable(Long assignmentId) {
		return sessions.findByAssignmentIdOrderByStartedAtDescIdDesc(assignmentId).stream()
				.filter(s -> s.getStatus() == SessionStatus.IN_PROGRESS || s.getStatus() == SessionStatus.ABORTED)
				.findFirst()
				.map(ResumableSession::from);
	}

	private int reviewStepCount(Long assignmentId) {
		return weakSteps.findByAssignmentIdAndStatus(assignmentId, WeakStepStatus.TARGET).size();
	}
}
