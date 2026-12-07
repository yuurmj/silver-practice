package com.silverpractice.backend.link;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LearnerLinkRepository extends JpaRepository<LearnerLink, Long> {

	@Query("select l from LearnerLink l join fetch l.learner where l.partner.id = :partnerId and l.type = :type and l.status = :status order by l.createdAt, l.id")
	List<LearnerLink> findByPartner(Long partnerId, LinkType type, LinkStatus status);

	Optional<LearnerLink> findFirstByLearnerIdAndPartnerIdAndTypeAndStatus(Long learnerId, Long partnerId, LinkType type, LinkStatus status);

	boolean existsByLearnerIdAndPartnerIdAndTypeAndStatus(Long learnerId, Long partnerId, LinkType type, LinkStatus status);

	/** 이 강사와 연결되었다가 해제된 적이 있는지 */
	default boolean wasUnlinked(Long learnerId, Long instructorId) {
		return existsByLearnerIdAndPartnerIdAndTypeAndStatus(learnerId, instructorId, LinkType.INSTRUCTOR, LinkStatus.UNLINKED);
	}

	default Optional<LearnerLink> findActiveInstructorLink(Long learnerId, Long instructorId) {
		return findFirstByLearnerIdAndPartnerIdAndTypeAndStatus(learnerId, instructorId, LinkType.INSTRUCTOR, LinkStatus.ACTIVE);
	}

	default List<LearnerLink> findActiveLearnersOf(Long instructorId) {
		return findByPartner(instructorId, LinkType.INSTRUCTOR, LinkStatus.ACTIVE);
	}
}
