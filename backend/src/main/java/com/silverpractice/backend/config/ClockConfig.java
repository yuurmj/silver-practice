package com.silverpractice.backend.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 현재 시각을 한곳에서 얻는다. 테스트에서는 시계를 바꿔 끼워 5분 제한, 소요 시간을 검증한다. */
@Configuration
public class ClockConfig {

	@Bean
	public Clock clock() {
		return Clock.systemUTC();
	}
}
