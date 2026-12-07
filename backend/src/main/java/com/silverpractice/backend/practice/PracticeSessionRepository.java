package com.silverpractice.backend.practice;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PracticeSessionRepository extends JpaRepository<PracticeSession, Long> {

	List<PracticeSession> findByLearnerIdOrderByStartedAtDescIdDesc(Long learnerId);

	List<PracticeSession> findByAssignmentIdOrderByStartedAtDescIdDesc(Long assignmentId);

	List<PracticeSession> findByAssignmentIdInOrderByStartedAtDescIdDesc(Collection<Long> assignmentIds);

	List<PracticeSession> findByAssignmentIdAndStatus(Long assignmentId, SessionStatus status);
}
