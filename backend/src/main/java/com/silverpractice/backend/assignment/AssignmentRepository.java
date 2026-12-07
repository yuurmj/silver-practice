package com.silverpractice.backend.assignment;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

	Optional<Assignment> findBySelfPracticeKey(String selfPracticeKey);

	List<Assignment> findByLearnerIdAndTypeAndStatusNotOrderByCreatedAtDescIdDesc(Long learnerId, AssignmentType type, AssignmentStatus status);

	List<Assignment> findByLearnerIdAndStatusNotOrderByCreatedAtDescIdDesc(Long learnerId, AssignmentStatus status);

	List<Assignment> findByLearnerIdAndInstructorIdAndStatusNotOrderByCreatedAtDescIdDesc(Long learnerId, Long instructorId, AssignmentStatus status);

	List<Assignment> findByLearnerIdInAndInstructorIdAndStatusNot(Collection<Long> learnerIds, Long instructorId, AssignmentStatus status);

	List<Assignment> findByLearnerIdAndInstructorIdAndScenarioIdAndStatusIn(Long learnerId, Long instructorId, String scenarioId, Collection<AssignmentStatus> statuses);

	List<Assignment> findByLearnerIdAndInstructorIdAndStatusIn(Long learnerId, Long instructorId, Collection<AssignmentStatus> statuses);
}
