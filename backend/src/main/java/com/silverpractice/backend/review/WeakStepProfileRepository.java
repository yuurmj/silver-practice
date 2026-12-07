package com.silverpractice.backend.review;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface WeakStepProfileRepository extends JpaRepository<WeakStepProfile, Long> {

	List<WeakStepProfile> findByAssignmentId(Long assignmentId);

	List<WeakStepProfile> findByAssignmentIdAndStatus(Long assignmentId, WeakStepStatus status);

	List<WeakStepProfile> findByAssignmentIdInAndStatus(Collection<Long> assignmentIds, WeakStepStatus status);

	Optional<WeakStepProfile> findByAssignmentIdAndStepId(Long assignmentId, String stepId);
}
