package com.silverpractice.backend.setting;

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
import jakarta.persistence.OneToOne;

/** 접근성 설정 (SRS 8.1 AccessibilitySetting): 글자 크기, 안내 제안 대기 시간 */
@Entity
public class AccessibilitySetting {

	/** 안내 제안 대기 시간 기본값 60초 (BR-07) */
	public static final int DEFAULT_IDLE_SECONDS = 60;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, unique = true)
	@OnDelete(action = OnDeleteAction.CASCADE)
	private User user;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private TextSize textSize = TextSize.NORMAL;

	/** 0(안 함), 30, 60, 90 중 하나 */
	@Column(nullable = false)
	private int idleSeconds = DEFAULT_IDLE_SECONDS;

	protected AccessibilitySetting() {
	}

	public AccessibilitySetting(User user) {
		this.user = user;
	}

	public void update(TextSize textSize, int idleSeconds) {
		this.textSize = textSize;
		this.idleSeconds = idleSeconds;
	}

	public Long getId() {
		return id;
	}

	public User getUser() {
		return user;
	}

	public TextSize getTextSize() {
		return textSize;
	}

	public int getIdleSeconds() {
		return idleSeconds;
	}
}
