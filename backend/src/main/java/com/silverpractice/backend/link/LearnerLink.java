package com.silverpractice.backend.link;

import java.time.Instant;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import com.silverpractice.backend.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * 학습자와 강사(또는 보조자)의 연결 (SRS 8.1 LearnerLink).
 * 이번 구현은 강사 연결만 쓴다. 강사가 학습자를 등록하면 ACTIVE로 만들고, 연결 해제 시 UNLINKED가 된다 (BR-17).
 * 학습자 계정이 삭제되면 DB가 연결 정보도 함께 지운다 (NFR-16).
 */
@Entity
public class LearnerLink {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "learner_id", nullable = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	private User learner;

	/** 상대 사용자 (강사 또는 보조자) */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "partner_id", nullable = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	private User partner;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private LinkType type;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private LinkStatus status;

	@Column(nullable = false)
	private Instant createdAt;

	private Instant consentedAt;

	private Instant rejectedAt;

	private Instant revokedAt;

	private Instant unlinkedAt;

	protected LearnerLink() {
	}

	public static LearnerLink instructorLink(User learner, User instructor, Instant now) {
		LearnerLink link = new LearnerLink();
		link.learner = learner;
		link.partner = instructor;
		link.type = LinkType.INSTRUCTOR;
		link.status = LinkStatus.ACTIVE;
		link.createdAt = now;
		link.consentedAt = now;
		return link;
	}

	public void unlink(Instant now) {
		this.status = LinkStatus.UNLINKED;
		this.unlinkedAt = now;
	}

	public Long getId() {
		return id;
	}

	public User getLearner() {
		return learner;
	}

	public User getPartner() {
		return partner;
	}

	public LinkType getType() {
		return type;
	}

	public LinkStatus getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getConsentedAt() {
		return consentedAt;
	}

	public Instant getRejectedAt() {
		return rejectedAt;
	}

	public Instant getRevokedAt() {
		return revokedAt;
	}

	public Instant getUnlinkedAt() {
		return unlinkedAt;
	}
}
