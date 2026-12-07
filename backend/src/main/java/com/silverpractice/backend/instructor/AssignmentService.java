package com.silverpractice.backend.instructor;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.silverpractice.backend.assignment.Assignment;
import com.silverpractice.backend.assignment.AssignmentRepository;
import com.silverpractice.backend.assignment.AssignmentStatus;
import com.silverpractice.backend.common.ApiException;
import com.silverpractice.backend.instructor.InstructorDtos.CreatedAssignment;
import com.silverpractice.backend.instructor.InstructorDtos.CreatedAssignmentItem;
import com.silverpractice.backend.instructor.InstructorDtos.NewAssignmentRequest;
import com.silverpractice.backend.instructor.InstructorDtos.ScenarioOption;
import com.silverpractice.backend.instructor.InstructorDtos.ScenarioStep;
import com.silverpractice.backend.instructor.InstructorDtos.ScenarioSummary;
import com.silverpractice.backend.link.LearnerAccess;
import com.silverpractice.backend.scenario.Scenario;
import com.silverpractice.backend.scenario.ScenarioRegistry;
import com.silverpractice.backend.scenario.StepType;
import com.silverpractice.backend.user.User;
import com.silverpractice.backend.user.UserRepository;

/** 과제 배정 (SC-09, UC-15, FR-INS-02~04, DR-01, BR-14) */
@Service
@Transactional
public class AssignmentService {

	private static final Set<AssignmentStatus> UNFINISHED = EnumSet.of(
			AssignmentStatus.NOT_STARTED, AssignmentStatus.IN_PROGRESS, AssignmentStatus.ABORTED);

	private final ScenarioRegistry scenarios;
	private final AssignmentRepository assignments;
	private final UserRepository users;
	private final LearnerAccess access;
	private final Clock clock;

	public AssignmentService(ScenarioRegistry scenarios, AssignmentRepository assignments, UserRepository users, LearnerAccess access,
			Clock clock) {
		this.scenarios = scenarios;
		this.assignments = assignments;
		this.users = users;
		this.access = access;
		this.clock = clock;
	}

	/** 활성 시나리오와 목표값을 정할 단계(확인 단계 제외) */
	@Transactional(readOnly = true)
	public List<ScenarioSummary> listScenarios() {
		return scenarios.activeScenarios().stream().map(AssignmentService::toSummary).toList();
	}

	static ScenarioSummary toSummary(Scenario scenario) {
		List<ScenarioStep> steps = scenario.targetSteps().stream().map(step -> {
			if (step.type() == StepType.COUNT) {
				return new ScenarioStep(step.id(), step.summaryLabel(), step.type().kind(), step.type().jsonName(), null,
						step.file().min(), step.file().max(), step.file().unit());
			}
			List<ScenarioOption> options = step.options().stream()
					.map(o -> new ScenarioOption(o.id(), step.valueLabel(o.id())))
					.toList();
			return new ScenarioStep(step.id(), step.summaryLabel(), step.type().kind(), step.type().jsonName(), options, null, null, null);
		}).toList();
		return new ScenarioSummary(scenario.id(), scenario.title(), steps);
	}

	/**
	 * 과제를 학습자마다 하나씩 만든다. 한 명이라도 실패하면 아무에게도 배정하지 않는다 (UC-15 E1).
	 * 같은 시나리오·같은 목표의 미완료 과제가 이미 있으면 409로 알리고, allowDuplicate=true로 다시 보내면 배정한다 (UC-15 A2).
	 */
	public CreatedAssignment create(Long instructorId, NewAssignmentRequest request) {
		Scenario scenario = (request.scenarioId() == null ? null : scenarios.find(request.scenarioId()).filter(Scenario::active).orElse(null));
		if (scenario == null) {
			throw ApiException.badRequest("SCENARIO_REQUIRED", "배정할 시나리오를 고르세요.");
		}
		Map<String, Object> targets = scenario.validateTargets(request.targets());

		Set<String> rawIds = new LinkedHashSet<>(request.learnerIds() == null ? List.of() : request.learnerIds());
		if (rawIds.isEmpty()) {
			throw ApiException.badRequest("LEARNERS_REQUIRED", "과제를 배정할 학습자를 고르세요.");
		}
		// 강사 행을 잠근 뒤에 연결을 확인한다. 같은 강사의 연결 해제와 동시에 와도 차례대로 처리된다 (BR-17)
		User instructor = users.findByIdForUpdate(instructorId).orElseThrow();
		List<User> learners = new ArrayList<>();
		for (String rawId : rawIds) {
			learners.add(access.requireLinkedLearner(instructorId, parseId(rawId)));
		}

		if (!Boolean.TRUE.equals(request.allowDuplicate())) {
			List<String> duplicates = learners.stream()
					.filter(l -> assignments.findByLearnerIdAndInstructorIdAndScenarioIdAndStatusIn(l.getId(), instructorId, scenario.id(), UNFINISHED)
							.stream().anyMatch(a -> a.getTargets().equals(targets)))
					.map(l -> String.valueOf(l.getId()))
					.toList();
			if (!duplicates.isEmpty()) {
				throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_ASSIGNMENT",
						"같은 내용의 끝나지 않은 과제가 이미 있어요. 그래도 배정할까요?", Map.of("duplicateLearnerIds", duplicates));
			}
		}

		Instant now = clock.instant();
		List<CreatedAssignmentItem> created = learners.stream()
				.map(l -> assignments.save(Assignment.assigned(l, instructor, scenario.id(), targets, now)))
				.map(a -> new CreatedAssignmentItem(String.valueOf(a.getId()), String.valueOf(a.getLearner().getId()), a.getStatus().apiName()))
				.toList();
		return new CreatedAssignment(created);
	}

	private static Long parseId(String raw) {
		try {
			return Long.valueOf(raw);
		}
		catch (NumberFormatException | NullPointerException e) {
			throw ApiException.notFound("학습자를 찾을 수 없어요.");
		}
	}
}
