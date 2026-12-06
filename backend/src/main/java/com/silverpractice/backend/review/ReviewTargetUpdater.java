package com.silverpractice.backend.review;

import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.silverpractice.backend.assignment.Assignment;

/** ReviewRules의 결정을 과제·단계별 복습 대상 기록(WeakStepProfile)에 반영한다 */
@Component
public class ReviewTargetUpdater {

	private final WeakStepProfileRepository profiles;

	public ReviewTargetUpdater(WeakStepProfileRepository profiles) {
		this.profiles = profiles;
	}

	/** 혼자 하기·복습 세션에서 마친 한 단계의 결과를 반영하고, 내린 결정을 돌려준다 */
	public ReviewRules.Decision apply(Assignment assignment, String stepId, int errors, int hints, Instant now) {
		Optional<WeakStepProfile> existing = profiles.findByAssignmentIdAndStepId(assignment.getId(), stepId);
		ReviewRules.Decision decision = ReviewRules.decide(
				existing.map(WeakStepProfile::getStatus).orElse(null),
				existing.map(WeakStepProfile::getConsecutiveCleanCount).orElse(0),
				errors, hints);
		if (decision == ReviewRules.Decision.NONE) {
			return decision;
		}
		WeakStepProfile profile = existing.orElseGet(() -> profiles.save(new WeakStepProfile(assignment, stepId, now)));
		profile.apply(decision, errors, hints, now);
		return decision;
	}
}
