package com.silverpractice.backend.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.silverpractice.backend.common.ApiException;
import com.silverpractice.backend.user.User;
import com.silverpractice.backend.user.UserRepository;

/**
 * 로그인 코드 + PIN 확인 (FR-ACC-03, FR-ACC-04, NFR-12).
 * PIN을 연속 5회 틀리면 5분 동안 로그인을 막는다. 5분이 지나면 실패 횟수를 처음부터 센다.
 */
@Service
public class AuthService {

	public static final int MAX_FAILED_ATTEMPTS = 5;
	public static final Duration LOCK_DURATION = Duration.ofMinutes(5);

	private final UserRepository users;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;

	public AuthService(UserRepository users, PasswordEncoder passwordEncoder, Clock clock) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
	}

	/** 로그인 코드는 앞뒤 공백을 지우고 대문자로 처리한다 (FR-ACC-03) */
	public static String normalizeCode(String code) {
		return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
	}

	/**
	 * 성공하면 사용자를 돌려준다. 실패하면 401(INVALID_CREDENTIALS) 또는 429(LOGIN_LOCKED).
	 * 실패 횟수는 예외를 던져도 저장되어야 하므로 ApiException에서는 롤백하지 않는다.
	 */
	@Transactional(noRollbackFor = ApiException.class)
	public User login(String rawCode, String pin) {
		Instant now = clock.instant();
		User user = users.findByLoginCode(normalizeCode(rawCode))
				.filter(User::isActive)
				.orElseThrow(() -> invalid(null));

		if (user.getLockedUntil() != null) {
			if (user.getLockedUntil().isAfter(now)) {
				throw locked(user.getLockedUntil(), now);
			}
			// 제한 시간이 지났으면 처음부터 다시 센다
			user.clearLoginFailures();
		}

		if (passwordEncoder.matches(pin, user.getPinHash())) {
			user.clearLoginFailures();
			return user;
		}

		user.recordLoginFailure();
		if (user.getFailedLoginCount() >= MAX_FAILED_ATTEMPTS) {
			user.lockUntil(now.plus(LOCK_DURATION));
			throw locked(user.getLockedUntil(), now);
		}
		throw invalid(user.getFailedLoginCount());
	}

	private ApiException invalid(Integer failedCount) {
		Map<String, Object> details = new LinkedHashMap<>();
		details.put("maxAttempts", MAX_FAILED_ATTEMPTS);
		if (failedCount != null) {
			details.put("failedCount", failedCount);
			details.put("remainingAttempts", MAX_FAILED_ATTEMPTS - failedCount);
		}
		return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
				"로그인 코드나 PIN이 맞지 않아요. 확인하고 다시 입력해 주세요.", details);
	}

	private ApiException locked(Instant until, Instant now) {
		long seconds = Math.max(1, Duration.between(now, until).toSeconds());
		Map<String, Object> details = new LinkedHashMap<>();
		details.put("lockedUntil", until.toEpochMilli());
		details.put("lockedUntilAt", until.toString());
		details.put("retryAfterSeconds", seconds);
		return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "LOGIN_LOCKED",
				"PIN을 5번 틀려서 잠시 로그인할 수 없어요. 5분 뒤에 다시 해 보시거나, 선생님께 도움을 받으세요.", details);
	}
}
