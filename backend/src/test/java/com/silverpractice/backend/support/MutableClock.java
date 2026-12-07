package com.silverpractice.backend.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** 테스트에서 시간을 앞으로 돌릴 수 있는 시계 (5분 로그인 제한, 소요 시간 검증용) */
public class MutableClock extends Clock {

	public static final Instant START = Instant.parse("2026-12-07T01:00:00Z");

	private Instant now = START;

	public void reset() {
		now = START;
	}

	public void advance(Duration duration) {
		now = now.plus(duration);
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return this;
	}

	@Override
	public Instant instant() {
		return now;
	}
}
