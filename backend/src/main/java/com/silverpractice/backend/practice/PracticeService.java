package com.silverpractice.backend.practice;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.silverpractice.backend.assignment.Assignment;
import com.silverpractice.backend.assignment.AssignmentRepository;
import com.silverpractice.backend.common.ApiException;
import com.silverpractice.backend.practice.PracticeViews.ActionRequest;
import com.silverpractice.backend.practice.PracticeViews.ActionResult;
import com.silverpractice.backend.practice.PracticeViews.Judgement;
import com.silverpractice.backend.practice.PracticeViews.ScenarioView;
import com.silverpractice.backend.practice.PracticeViews.SessionSummary;
import com.silverpractice.backend.practice.PracticeViews.SessionView;
import com.silverpractice.backend.practice.PracticeViews.StartRequest;
import com.silverpractice.backend.review.ReviewRules;
import com.silverpractice.backend.review.ReviewTargetUpdater;
import com.silverpractice.backend.review.WeakStepProfile;
import com.silverpractice.backend.review.WeakStepProfileRepository;
import com.silverpractice.backend.review.WeakStepStatus;
import com.silverpractice.backend.scenario.Scenario;
import com.silverpractice.backend.scenario.ScenarioRegistry;
import com.silverpractice.backend.scenario.StepType;
import com.silverpractice.backend.user.User;
import com.silverpractice.backend.user.UserRepository;

/**
 * 연습 수행 (SC-03 연습 화면, SC-04 확인 화면, UC-03, UC-04, UC-07, UC-08).
 * 판정은 '다음'/'확인'(action=submit)에서만 하고, 그때 목표와 다르면 오류 1회다 (BR-01).
 * 선택 변경(select), 이전 단계(back), 확인 단계 항목 수정(edit)은 오류로 세지 않는다 (BR-02).
 */
@Service
@Transactional
public class PracticeService {

	private final PracticeSessionRepository sessions;
	private final AssignmentRepository assignments;
	private final UserRepository users;
	private final ScenarioRegistry scenarios;
	private final SessionViewFactory views;
	/** 한 복습 세션에 넣을 수 있는 최대 단계 수 (BR-10) */
	public static final int MAX_REVIEW_STEPS = 3;

	private final ReviewTargetUpdater reviewTargets;
	private final WeakStepProfileRepository weakStepProfiles;
	private final Clock clock;

	public PracticeService(PracticeSessionRepository sessions, AssignmentRepository assignments, UserRepository users,
			ScenarioRegistry scenarios, SessionViewFactory views, ReviewTargetUpdater reviewTargets,
			WeakStepProfileRepository weakStepProfiles, Clock clock) {
		this.sessions = sessions;
		this.assignments = assignments;
		this.users = users;
		this.scenarios = scenarios;
		this.views = views;
		this.reviewTargets = reviewTargets;
		this.weakStepProfiles = weakStepProfiles;
		this.clock = clock;
	}

	// ---- 연습 시나리오 조회 ----

	/**
	 * 과제를 고르면 그 과제의 목표값으로, 과제 없이 고르면 시나리오의 기본 목표로 채운 시나리오 (FR-SCN-03, FR-SCN-04).
	 * 이 조회만으로는 자율 연습 과제를 만들지 않는다(연습을 시작할 때 만든다).
	 */
	@Transactional(readOnly = true)
	public ScenarioView scenario(Long learnerId, String scenarioId, String assignmentId) {
		Scenario scenario = scenarios.find(scenarioId).orElseThrow(() -> ApiException.notFound("연습을 찾을 수 없어요."));
		if (assignmentId != null && !assignmentId.isBlank()) {
			Assignment assignment = ownOpenAssignment(learnerId, parseId(assignmentId, "과제를 찾을 수 없어요."));
			if (!assignment.getScenarioId().equals(scenarioId)) {
				throw ApiException.badRequest("SCENARIO_MISMATCH", "과제와 연습 종류가 맞지 않아요.");
			}
			return views.scenarioView(scenario, assignment, assignment.getTargets());
		}
		if (!scenario.active()) {
			throw ApiException.notFound("연습을 찾을 수 없어요.");
		}
		Assignment self = assignments.findBySelfPracticeKey(Assignment.selfKey(learnerId, scenarioId)).orElse(null);
		return views.scenarioView(scenario, self, self != null ? self.getTargets() : scenario.defaultTargets());
	}

	// ---- 세션 시작·조회 ----

	/** 연습 시작 (FR-SCN-02). 같은 과제의 진행 중 세션이 있으면 중단 상태로 돌려 두고(나중에 이어 하기 가능) 새로 시작한다. */
	public SessionView start(Long learnerId, StartRequest request) {
		PracticeMode mode = PracticeMode.fromApi(request.mode())
				.orElseThrow(() -> ApiException.badRequest("MODE_REQUIRED", "따라 하기와 혼자 하기 중에서 골라 주세요."));
		Assignment assignment;
		if (request.assignmentId() != null && !request.assignmentId().isBlank()) {
			assignment = ownOpenAssignment(learnerId, parseId(request.assignmentId(), "과제를 찾을 수 없어요."));
			if (request.scenarioId() != null && !request.scenarioId().equals(assignment.getScenarioId())) {
				throw ApiException.badRequest("SCENARIO_MISMATCH", "과제와 연습 종류가 맞지 않아요.");
			}
		}
		else if (request.scenarioId() != null && !request.scenarioId().isBlank()) {
			assignment = selfAssignment(learnerId, request.scenarioId());
		}
		else {
			throw ApiException.badRequest("TARGET_REQUIRED", "연습할 과제나 상황을 골라 주세요.");
		}
		Scenario scenario = scenarioOf(assignment);
		Instant now = clock.instant();
		abortOthers(assignment, null, now);
		PracticeSession session = new PracticeSession(assignment, mode, SessionKind.PRACTICE, null, scenario.stepIds(), Map.of(), now);
		sessions.save(session);
		assignment.markInProgress();
		return views.sessionView(session, scenario);
	}

	/** 과제 없이 연습할 때 쓰는 자율 연습 과제. 학습자·시나리오마다 하나만 만들고 다시 쓴다 (FR-SCN-04, DR-07) */
	private Assignment selfAssignment(Long learnerId, String scenarioId) {
		Scenario scenario = scenarios.find(scenarioId).filter(Scenario::active)
				.orElseThrow(() -> ApiException.notFound("연습을 찾을 수 없어요."));
		return assignments.findBySelfPracticeKey(Assignment.selfKey(learnerId, scenarioId)).orElseGet(() -> {
			User learner = users.findById(learnerId).orElseThrow();
			return assignments.saveAndFlush(Assignment.selfPractice(learner, scenarioId, scenario.defaultTargets(), clock.instant()));
		});
	}

	@Transactional(readOnly = true)
	public SessionView get(Long learnerId, Long sessionId) {
		PracticeSession s = own(learnerId, sessionId);
		return views.sessionView(s, scenarioOf(s.getAssignment()));
	}

	/** 내 연습 기록 목록, 최신순 (FR-RES-02). 연결 해제로 종료된 과제의 기록도 본인은 볼 수 있다 (BR-17) */
	@Transactional(readOnly = true)
	public List<SessionSummary> list(Long learnerId) {
		return sessions.findByLearnerIdOrderByStartedAtDescIdDesc(learnerId).stream()
				.map(s -> views.summary(s, scenarios.find(s.getAssignment().getScenarioId()).map(Scenario::title).orElse(s.getAssignment().getScenarioId())))
				.toList();
	}

	// ---- 연습 완료 (SC-05) ----

	/**
	 * 마지막 단계까지 통과한 세션을 완료하고 복습 대상을 갱신한다 (FR-PRC-09, BR-03, BR-05, BR-06, BR-09).
	 * 같은 세션에 완료 요청을 여러 번 보내도 처음 한 번만 반영하고, 그 뒤에는 같은 결과를 돌려준다 (NFR-14, DR-05).
	 */
	public SessionView complete(Long learnerId, Long sessionId) {
		PracticeSession s = own(learnerId, sessionId);
		Scenario scenario = scenarioOf(s.getAssignment());
		if (s.getStatus() == SessionStatus.COMPLETED) {
			return views.sessionView(s, scenario);
		}
		if (s.getStatus() == SessionStatus.ABORTED) {
			throw ApiException.conflict("SESSION_ABORTED", "멈춘 연습이에요. 이어 하기를 눌러 주세요.");
		}
		if (!s.isFinished()) {
			throw new ApiException(HttpStatus.CONFLICT, "SESSION_NOT_FINISHED", "아직 남은 단계가 있어요.",
					Map.of("currentStepId", s.getCurrentStepId()));
		}

		Instant now = clock.instant();
		List<String> selected = new ArrayList<>();
		List<String> released = new ArrayList<>();
		boolean applies = s.countsForReview();
		if (applies) {
			for (String stepId : s.getStepIds()) {
				StepAttempt attempt = s.findAttempt(stepId).orElseThrow();
				ReviewRules.Decision decision = reviewTargets.apply(s.getAssignment(), stepId, attempt.getErrorCount(), attempt.getHintCount(), now);
				if (decision == ReviewRules.Decision.SELECT) {
					selected.add(stepId);
				}
				else if (decision == ReviewRules.Decision.RELEASE) {
					released.add(stepId);
				}
			}
		}
		s.complete(now, applies, selected, released);
		if (s.getKind() == SessionKind.PRACTICE) {
			s.getAssignment().markCompleted(now);
		}
		sessions.saveAndFlush(s);
		return views.sessionView(s, scenario);
	}

	// ---- 부분 복습 (SC-06) ----

	/**
	 * 결과 화면에서 고른 '다시 연습할 단계'(1~3개)로 복습 세션을 만든다 (UC-11, FR-REV-02~05, BR-09, BR-10).
	 * 단계는 원래 시나리오 순서대로 놓고, 고르지 않은 단계의 값은 과제 목표값으로 미리 채운다.
	 * 복습 세션은 혼자 하기 방식이고, 원래 연습 세션을 참조한다 (DR-04).
	 */
	public SessionView startReview(Long learnerId, Long sessionId, List<String> stepIds) {
		PracticeSession original = own(learnerId, sessionId);
		if (original.getStatus() != SessionStatus.COMPLETED) {
			throw ApiException.conflict("SESSION_NOT_COMPLETED", "연습을 끝낸 뒤에 복습할 수 있어요.");
		}
		Assignment assignment = original.getAssignment();
		if (assignment.isClosed()) {
			throw ApiException.notFound("과제를 찾을 수 없어요.");
		}
		Scenario scenario = scenarioOf(assignment);

		List<String> requested = stepIds == null ? List.of() : stepIds.stream().filter(Objects::nonNull).distinct().toList();
		if (requested.isEmpty()) {
			throw ApiException.badRequest("STEPS_REQUIRED", "다시 연습할 단계를 골라 주세요.");
		}
		if (requested.size() > MAX_REVIEW_STEPS) {
			throw ApiException.badRequest("TOO_MANY_STEPS", "한 번에 3개까지 고를 수 있어요.");
		}
		List<String> targets = weakStepTargets(assignment.getId());
		List<String> notTargets = requested.stream().filter(id -> !targets.contains(id)).toList();
		if (!notTargets.isEmpty()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "NOT_REVIEW_TARGET", "다시 연습할 단계 목록에 없는 단계예요.",
					Map.of("invalidStepIds", notTargets));
		}

		List<String> ordered = scenario.stepIds().stream().filter(requested::contains).toList();
		Map<String, Object> prefilled = new LinkedHashMap<>();
		for (Scenario.Step step : scenario.targetSteps()) {
			if (!ordered.contains(step.id())) {
				prefilled.put(step.id(), assignment.getTargets().get(step.id()));
			}
		}

		PracticeSession root = original.getKind() == SessionKind.REVIEW && original.getOriginalSession() != null
				? original.getOriginalSession()
				: original;
		Instant now = clock.instant();
		abortOthers(assignment, null, now);
		PracticeSession review = new PracticeSession(assignment, PracticeMode.SOLO, SessionKind.REVIEW, root, ordered, prefilled, now);
		sessions.save(review);
		return views.sessionView(review, scenario);
	}

	/**
	 * 부분 복습 준비 정보 (FR-REV-01, FR-REV-02). assignmentId가 없으면 이 시나리오의 자율 연습 과제를 쓴다 (DR-07).
	 * 아직 그 과제가 없으면 빈 목록.
	 */
	@Transactional(readOnly = true)
	public PracticeViews.ReviewPlan reviewPlan(Long learnerId, String scenarioId, Long assignmentId) {
		Assignment assignment = assignmentId != null
				? ownOpenAssignment(learnerId, assignmentId)
				: assignments.findBySelfPracticeKey(Assignment.selfKey(learnerId, scenarioId)).orElse(null);
		if (assignment == null) {
			return new PracticeViews.ReviewPlan(null, null, List.of());
		}
		if (scenarioId != null && !scenarioId.equals(assignment.getScenarioId())) {
			throw ApiException.notFound("과제를 찾을 수 없어요.");
		}
		Scenario scenario = scenarioOf(assignment);
		List<String> order = scenario.stepIds();
		List<PracticeViews.ReviewPlanStep> steps = weakStepProfiles.findByAssignmentIdAndStatus(assignment.getId(), WeakStepStatus.TARGET)
				.stream()
				.sorted(java.util.Comparator.comparingInt(p -> order.indexOf(p.getStepId())))
				.map(p -> new PracticeViews.ReviewPlanStep(p.getStepId(),
						scenario.step(p.getStepId()).map(Scenario.Step::resultLabel).orElse(p.getStepId()),
						SessionViewFactory.reasons(p), p.getConsecutiveCleanCount()))
				.toList();
		String original = sessions.findByAssignmentIdOrderByStartedAtDescIdDesc(assignment.getId()).stream()
				.filter(s -> s.getStatus() == SessionStatus.COMPLETED)
				.findFirst()
				.map(s -> String.valueOf(s.getId()))
				.orElse(null);
		return new PracticeViews.ReviewPlan(String.valueOf(assignment.getId()), original, steps);
	}

	private List<String> weakStepTargets(Long assignmentId) {
		return weakStepProfiles.findByAssignmentIdAndStatus(assignmentId, WeakStepStatus.TARGET).stream()
				.map(WeakStepProfile::getStepId)
				.toList();
	}

	// ---- 연습 저장 ----

	public ActionResult act(Long learnerId, Long sessionId, ActionRequest request) {
		PracticeSession s = own(learnerId, sessionId);
		Scenario scenario = scenarioOf(s.getAssignment());
		Instant now = clock.instant();
		String action = request.action() == null ? "" : request.action();
		Judgement judgement = null;

		switch (action) {
			case "abort" -> abort(s, now);
			case "resume" -> resume(s, now);
			case "select" -> {
				Scenario.Step step = currentStep(s, scenario, request.stepId());
				requireNotConfirm(step);
				s.putAnswer(step.id(), normalize(step, request.value()));
			}
			case "submit" -> judgement = submit(s, scenario, currentStep(s, scenario, request.stepId()), request.value(), now);
			case "hint" -> attemptOf(s, currentStep(s, scenario, request.stepId()), now).recordHint();
			case "explain" -> attemptOf(s, currentStep(s, scenario, request.stepId()), now).recordExplain();
			case "idle" -> attemptOf(s, currentStep(s, scenario, request.stepId()), now).recordIdlePrompt();
			case "back" -> back(s, request.stepId(), now);
			case "edit" -> edit(s, scenario, request.stepId(), request.value());
			case "restart" -> {
				requireInProgress(s);
				requireAtConfirm(s, scenario);
				s.restart(now);
			}
			default -> throw ApiException.badRequest("UNKNOWN_ACTION",
					"알 수 없는 요청이에요. (action: select, submit, hint, explain, idle, back, edit, restart, abort, resume)");
		}
		sessions.saveAndFlush(s);
		return new ActionResult(views.sessionView(s, scenario), judgement);
	}

	private Judgement submit(PracticeSession s, Scenario scenario, Scenario.Step step, Object rawValue, Instant now) {
		StepAttempt attempt = attemptOf(s, step, now);
		Map<String, Object> targets = s.getAssignment().getTargets();
		if (step.type() == StepType.CONFIRM) {
			// 확인 단계: 지금까지의 선택 내용 전체를 과제 목표와 비교한다 (UC-08 ⑥, A3)
			List<String> mismatched = new ArrayList<>();
			for (Scenario.Step target : scenario.targetSteps()) {
				if (!Objects.equals(s.getAnswers().get(target.id()), targets.get(target.id()))) {
					mismatched.add(target.id());
				}
			}
			boolean correct = mismatched.isEmpty();
			attempt.recordSubmission(null, correct, now);
			if (correct) {
				s.enterStep(s.nextStepId(step.id()), now);
			}
			return new Judgement(step.id(), correct, mismatched, s.getCurrentStepId(), s.isFinished());
		}

		Object value = rawValue != null ? normalize(step, rawValue) : s.getAnswers().get(step.id());
		if (value == null) {
			throw ApiException.badRequest("VALUE_REQUIRED", "먼저 하나를 골라 주세요.");
		}
		boolean correct = Objects.equals(value, targets.get(step.id()));
		s.putAnswer(step.id(), value);
		attempt.recordSubmission(String.valueOf(value), correct, now);
		if (correct) {
			s.enterStep(s.nextStepId(step.id()), now);
		}
		return new Judgement(step.id(), correct, correct ? List.of() : List.of(step.id()), s.getCurrentStepId(), s.isFinished());
	}

	/** 이전 단계로 (FR-EDT-01, 02). stepId가 없으면 바로 앞 단계. 앞쪽 단계로만 갈 수 있다 */
	private void back(PracticeSession s, String stepId, Instant now) {
		requireInProgress(s);
		if (s.getCurrentStepId() == null) {
			throw ApiException.conflict("SESSION_FINISHED", "모든 단계를 마쳤어요. 결과를 확인해 주세요.");
		}
		int current = s.indexOf(s.getCurrentStepId());
		String target = stepId == null || stepId.isBlank() ? (current > 0 ? s.getStepIds().get(current - 1) : null) : stepId;
		int targetIndex = target == null ? -1 : s.indexOf(target);
		if (targetIndex < 0 || targetIndex >= current) {
			throw ApiException.badRequest("CANNOT_GO_BACK", "이 단계에서는 이전 단계로 갈 수 없어요.");
		}
		s.enterStep(target, now);
	}

	/** 확인 단계에서 항목 값 바꾸기 (FR-EDT-04, UC-08). 제출이 아니므로 오류로 세지 않는다 (BR-02) */
	private void edit(PracticeSession s, Scenario scenario, String stepId, Object rawValue) {
		requireInProgress(s);
		requireAtConfirm(s, scenario);
		Scenario.Step step = scenario.step(stepId == null ? "" : stepId)
				.filter(st -> st.type() != StepType.CONFIRM)
				.orElseThrow(() -> ApiException.badRequest("INVALID_STEP", "바꿀 항목을 다시 골라 주세요."));
		s.putAnswer(step.id(), normalize(step, rawValue));
	}

	/** 중단 (FR-PRC-06). 중단 중인 시간은 소요 시간에 들어가지 않는다 (BR-08) */
	private void abort(PracticeSession s, Instant now) {
		if (s.getStatus() == SessionStatus.COMPLETED) {
			throw ApiException.conflict("SESSION_COMPLETED", "이미 끝난 연습이에요.");
		}
		if (s.getStatus() == SessionStatus.IN_PROGRESS) {
			s.abort(now);
			boolean othersRunning = sessions.findByAssignmentIdAndStatus(s.getAssignment().getId(), SessionStatus.IN_PROGRESS).stream()
					.anyMatch(other -> !other.getId().equals(s.getId()));
			if (!othersRunning) {
				s.getAssignment().markAborted();
			}
		}
	}

	/** 이어 하기 (FR-PRC-07). 마지막으로 저장된 단계와 선택값에서 다시 시작한다 */
	private void resume(PracticeSession s, Instant now) {
		if (s.getStatus() == SessionStatus.COMPLETED) {
			throw ApiException.conflict("SESSION_COMPLETED", "이미 끝난 연습이에요.");
		}
		if (s.getStatus() == SessionStatus.ABORTED) {
			abortOthers(s.getAssignment(), s.getId(), now);
			s.resume(now);
			s.getAssignment().markInProgress();
		}
	}

	private void abortOthers(Assignment assignment, Long exceptSessionId, Instant now) {
		for (PracticeSession other : sessions.findByAssignmentIdAndStatus(assignment.getId(), SessionStatus.IN_PROGRESS)) {
			if (!other.getId().equals(exceptSessionId)) {
				other.abort(now);
			}
		}
	}

	// ---- 검사 도우미 ----

	PracticeSession own(Long learnerId, Long sessionId) {
		return sessions.findById(sessionId)
				.filter(s -> s.getLearner().getId().equals(learnerId))
				.orElseThrow(() -> ApiException.notFound("연습 기록을 찾을 수 없어요."));
	}

	private Assignment ownOpenAssignment(Long learnerId, Long assignmentId) {
		return assignments.findById(assignmentId)
				.filter(a -> a.getLearner().getId().equals(learnerId))
				.filter(a -> !a.isClosed())
				.orElseThrow(() -> ApiException.notFound("과제를 찾을 수 없어요."));
	}

	Scenario scenarioOf(Assignment assignment) {
		return scenarios.find(assignment.getScenarioId())
				.orElseThrow(() -> new ApiException(HttpStatus.GONE, "SCENARIO_GONE", "이 연습은 지금 사용할 수 없어요."));
	}

	private static void requireInProgress(PracticeSession s) {
		if (s.getStatus() == SessionStatus.COMPLETED) {
			throw ApiException.conflict("SESSION_COMPLETED", "이미 끝난 연습이에요.");
		}
		if (s.getStatus() == SessionStatus.ABORTED) {
			throw ApiException.conflict("SESSION_ABORTED", "멈춘 연습이에요. 이어 하기를 눌러 주세요.");
		}
	}

	/** 지금 단계를 돌려준다. stepId를 보냈는데 지금 단계가 아니면 409 (다른 탭·늦게 도착한 요청 대비) */
	private static Scenario.Step currentStep(PracticeSession s, Scenario scenario, String stepId) {
		requireInProgress(s);
		String current = s.getCurrentStepId();
		if (current == null) {
			throw ApiException.conflict("SESSION_FINISHED", "모든 단계를 마쳤어요. 결과를 확인해 주세요.");
		}
		if (stepId != null && !stepId.isBlank() && !stepId.equals(current)) {
			throw new ApiException(HttpStatus.CONFLICT, "STEP_NOT_CURRENT", "화면이 최신 상태가 아니에요. 다시 불러올게요.",
					Map.of("currentStepId", current));
		}
		return scenario.step(current).orElseThrow();
	}

	private static void requireAtConfirm(PracticeSession s, Scenario scenario) {
		boolean atConfirm = s.getCurrentStepId() != null
				&& scenario.step(s.getCurrentStepId()).map(st -> st.type() == StepType.CONFIRM).orElse(false);
		if (!atConfirm) {
			throw ApiException.conflict("NOT_AT_CONFIRM", "확인 화면에서만 할 수 있어요.");
		}
	}

	private static void requireNotConfirm(Scenario.Step step) {
		if (step.type() == StepType.CONFIRM) {
			throw ApiException.badRequest("INVALID_STEP", "확인 화면에서는 '바꾸기'로 항목을 고쳐 주세요.");
		}
	}

	private static StepAttempt attemptOf(PracticeSession s, Scenario.Step step, Instant now) {
		return s.attemptFor(step.id(), now);
	}

	private static Object normalize(Scenario.Step step, Object raw) {
		return step.normalize(raw).orElseThrow(() -> ApiException.badRequest("INVALID_VALUE", "고를 수 있는 값이 아니에요. 다시 골라 주세요."));
	}

	static Long parseId(String raw, String notFoundMessage) {
		try {
			return Long.valueOf(raw.trim());
		}
		catch (NumberFormatException e) {
			throw ApiException.notFound(notFoundMessage);
		}
	}
}
