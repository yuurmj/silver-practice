package com.silverpractice.backend.instructor;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.silverpractice.backend.assignment.Assignment;
import com.silverpractice.backend.assignment.AssignmentRepository;
import com.silverpractice.backend.assignment.AssignmentStatus;
import com.silverpractice.backend.assignment.AssignmentType;
import com.silverpractice.backend.instructor.InstructorDtos.LearnerSummary;
import com.silverpractice.backend.link.LearnerAccess;
import com.silverpractice.backend.link.LearnerLink;
import com.silverpractice.backend.link.LearnerLinkRepository;
import com.silverpractice.backend.review.WeakStepProfileRepository;
import com.silverpractice.backend.review.WeakStepStatus;
import com.silverpractice.backend.user.LoginCodeGenerator;
import com.silverpractice.backend.user.Role;
import com.silverpractice.backend.user.User;
import com.silverpractice.backend.user.UserRepository;

/** 강사 홈 (SC-08): 학습자 목록·등록·PIN 재지정·연결 해제 (FR-INS-01, 01A, 05, FR-ACC-02, BR-14, BR-17) */
@Service
@Transactional
public class InstructorLearnerService {

	/** 학습자 목록에 세는 상태 (종료된 과제는 제외, FR-INS-05) */
	private static final List<AssignmentStatus> COUNTED = List.of(
			AssignmentStatus.NOT_STARTED, AssignmentStatus.IN_PROGRESS, AssignmentStatus.ABORTED, AssignmentStatus.COMPLETED);

	private final UserRepository users;
	private final LearnerLinkRepository links;
	private final AssignmentRepository assignments;
	private final WeakStepProfileRepository weakSteps;
	private final LoginCodeGenerator codeGenerator;
	private final PasswordEncoder passwordEncoder;
	private final LearnerAccess access;
	private final Clock clock;

	public InstructorLearnerService(UserRepository users, LearnerLinkRepository links, AssignmentRepository assignments,
			WeakStepProfileRepository weakSteps, LoginCodeGenerator codeGenerator, PasswordEncoder passwordEncoder, LearnerAccess access,
			Clock clock) {
		this.users = users;
		this.links = links;
		this.assignments = assignments;
		this.weakSteps = weakSteps;
		this.codeGenerator = codeGenerator;
		this.passwordEncoder = passwordEncoder;
		this.access = access;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<LearnerSummary> listLearners(Long instructorId) {
		List<User> learners = links.findActiveLearnersOf(instructorId).stream().map(LearnerLink::getLearner).toList();
		return learners.stream().map(l -> summarize(instructorId, l)).toList();
	}

	public LearnerSummary register(Long instructorId, String name, String pin) {
		User instructor = users.findById(instructorId).orElseThrow();
		Instant now = clock.instant();
		User learner = users.save(new User(Role.LEARNER, name.trim(), codeGenerator.next(), passwordEncoder.encode(pin), now));
		links.save(LearnerLink.instructorLink(learner, instructor, now));
		return summarize(instructorId, learner);
	}

	/** PIN을 바꾸면 실패 횟수와 로그인 제한도 풀린다 (FR-INS-01A). 같은 PIN으로도 바꿀 수 있다 */
	public void resetPin(Long instructorId, Long learnerId, String pin) {
		User learner = access.requireLinkedLearner(instructorId, learnerId);
		learner.changePin(passwordEncoder.encode(pin));
	}

	/** 연결 해제: 이 강사가 배정한 미완료 과제는 '종료'. 연습 기록은 지우지 않는다 (BR-17) */
	/**
	 * 연결 해제 (BR-17).
	 * - 강사 행을 먼저 잠근다. 같은 강사의 과제 배정과 동시에 와도 차례대로 처리되어, 해제 직후 만들어진 과제가 '종료'를 놓치지 않는다.
	 * - 이미 해제된 학습자에게 다시 보내면 아무것도 바꾸지 않고 성공한다(버튼 두 번 누름 대비). 연결된 적이 없으면 403.
	 */
	public void unlink(Long instructorId, Long learnerId) {
		users.findByIdForUpdate(instructorId).orElseThrow();
		if (links.findActiveInstructorLink(learnerId, instructorId).isEmpty() && links.wasUnlinked(learnerId, instructorId)) {
			return;
		}
		LearnerLink link = access.requireLink(instructorId, learnerId);
		Instant now = clock.instant();
		link.unlink(now);
		assignments.findByLearnerIdAndInstructorIdAndStatusIn(learnerId, instructorId,
				EnumSet.of(AssignmentStatus.NOT_STARTED, AssignmentStatus.IN_PROGRESS, AssignmentStatus.ABORTED))
				.forEach(a -> a.close(now));
	}

	LearnerSummary summarize(Long instructorId, User learner) {
		Map<String, Integer> counts = new LinkedHashMap<>();
		COUNTED.forEach(s -> counts.put(s.apiName(), 0));
		List<Assignment> visible = visibleAssignments(instructorId, learner.getId());
		for (Assignment a : visible) {
			if (a.getType() == AssignmentType.ASSIGNED) {
				counts.merge(a.getStatus().apiName(), 1, Integer::sum);
			}
		}
		List<Long> ids = visible.stream().map(Assignment::getId).toList();
		int reviewStepCount = ids.isEmpty() ? 0 : weakSteps.findByAssignmentIdInAndStatus(ids, WeakStepStatus.TARGET).size();
		return new LearnerSummary(String.valueOf(learner.getId()), learner.getName(), learner.getLoginCode(), counts, reviewStepCount);
	}

	/**
	 * 강사가 볼 수 있는 과제: 이 강사가 배정한 과제 + 학습자의 자율 연습 과제. 종료된 과제는 뺀다.
	 * (다른 강사가 배정한 과제는 보이지 않는다)
	 */
	public List<Assignment> visibleAssignments(Long instructorId, Long learnerId) {
		List<Assignment> result = new ArrayList<>();
		for (Assignment a : assignments.findByLearnerIdAndStatusNotOrderByCreatedAtDescIdDesc(learnerId, AssignmentStatus.CLOSED)) {
			boolean mine = a.getType() == AssignmentType.ASSIGNED && a.getInstructor() != null
					&& a.getInstructor().getId().equals(instructorId);
			if (mine || a.getType() == AssignmentType.SELF) {
				result.add(a);
			}
		}
		return result;
	}
}
