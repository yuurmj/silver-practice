package com.silverpractice.backend.user;

import java.security.SecureRandom;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.silverpractice.backend.common.ApiException;

/**
 * 학습자 로그인 코드 발급기 (FR-ACC-02).
 * 영문 대문자 2자리 + 숫자 4자리(예: KA2817)를 무작위로 만들고, 다른 사용자의 코드와 겹치면 다시 만든다.
 * DB의 unique 제약이 마지막 안전장치다.
 */
@Component
public class LoginCodeGenerator {

	private static final int MAX_TRIES = 100;

	private final SecureRandom random = new SecureRandom();
	private final UserRepository users;

	public LoginCodeGenerator(UserRepository users) {
		this.users = users;
	}

	public String next() {
		for (int i = 0; i < MAX_TRIES; i++) {
			String code = randomCode();
			if (!users.existsByLoginCode(code)) {
				return code;
			}
		}
		throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "CODE_EXHAUSTED", "로그인 코드를 만들지 못했어요. 다시 시도해 주세요.");
	}

	String randomCode() {
		char first = (char) ('A' + random.nextInt(26));
		char second = (char) ('A' + random.nextInt(26));
		return "%c%c%04d".formatted(first, second, random.nextInt(10000));
	}
}
