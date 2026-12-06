package com.silverpractice.backend.link;

import org.springframework.stereotype.Component;

import com.silverpractice.backend.common.ApiException;
import com.silverpractice.backend.user.Role;
import com.silverpractice.backend.user.User;
import com.silverpractice.backend.user.UserRepository;

/**
 * 강사가 학습자에게 접근할 수 있는지 확인한다 (BR-14, NFR-10).
 * 없는 학습자 → 404, 있지만 이 강사와 연결되지 않았으면(해제 포함) → 403.
 */
@Component
public class LearnerAccess {

	private final UserRepository users;
	private final LearnerLinkRepository links;

	public LearnerAccess(UserRepository users, LearnerLinkRepository links) {
		this.users = users;
		this.links = links;
	}

	public LearnerLink requireLink(Long instructorId, Long learnerId) {
		User learner = users.findById(learnerId)
				.filter(u -> u.getRole() == Role.LEARNER)
				.orElseThrow(() -> ApiException.notFound("학습자를 찾을 수 없어요."));
		return links.findActiveInstructorLink(learner.getId(), instructorId)
				.orElseThrow(() -> ApiException.forbidden("연결된 학습자가 아니에요."));
	}

	public User requireLinkedLearner(Long instructorId, Long learnerId) {
		return requireLink(instructorId, learnerId).getLearner();
	}
}
