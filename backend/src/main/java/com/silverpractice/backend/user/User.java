package com.silverpractice.backend.user;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 시스템 사용자 (SRS 8.1 User).
 * PIN은 BCrypt 해시로만 저장한다 (NFR-12). 수집하는 개인정보는 이름, 로그인 코드, PIN뿐이다 (C-6).
 */
@Entity
@Table(name = "users")
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private Role role;

	@Column(nullable = false, length = 50)
	private String name;

	@Column(nullable = false, unique = true, length = 12)
	private String loginCode;

	@Column(nullable = false, length = 100)
	private String pinHash;

	@Column(nullable = false)
	private boolean active = true;

	/** 연속 로그인 실패 횟수 (NFR-12) */
	@Column(nullable = false)
	private int failedLoginCount;

	/** 로그인 제한 해제 시각. null이면 제한 없음 (NFR-12) */
	private Instant lockedUntil;

	@Column(nullable = false)
	private Instant createdAt;

	protected User() {
	}

	public User(Role role, String name, String loginCode, String pinHash, Instant createdAt) {
		this.role = role;
		this.name = name;
		this.loginCode = loginCode;
		this.pinHash = pinHash;
		this.createdAt = createdAt;
	}

	/** PIN을 바꾸고 실패 횟수와 로그인 제한을 함께 초기화한다 (FR-INS-01A). */
	public void changePin(String newPinHash) {
		this.pinHash = newPinHash;
		clearLoginFailures();
	}

	public void clearLoginFailures() {
		this.failedLoginCount = 0;
		this.lockedUntil = null;
	}

	public void recordLoginFailure() {
		this.failedLoginCount++;
	}

	public void lockUntil(Instant until) {
		this.lockedUntil = until;
	}

	public Long getId() {
		return id;
	}

	public Role getRole() {
		return role;
	}

	public String getName() {
		return name;
	}

	public String getLoginCode() {
		return loginCode;
	}

	public String getPinHash() {
		return pinHash;
	}

	public boolean isActive() {
		return active;
	}

	public int getFailedLoginCount() {
		return failedLoginCount;
	}

	public Instant getLockedUntil() {
		return lockedUntil;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
