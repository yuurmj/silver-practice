package com.silverpractice.backend.config;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.silverpractice.backend.link.LearnerLink;
import com.silverpractice.backend.link.LearnerLinkRepository;
import com.silverpractice.backend.user.Role;
import com.silverpractice.backend.user.User;
import com.silverpractice.backend.user.UserRepository;

/**
 * 초기 데이터.
 * - 강사 계정은 개발팀이 넣는다 (A-4). 설정의 코드로 된 강사가 없으면 만든다.
 * - app.seed.demo-data=true(개발 프로필)이면 프론트 개발용 학습자 1명도 만들어 강사와 연결한다.
 */
@Component
public class DataInitializer implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

	private final UserRepository users;
	private final LearnerLinkRepository links;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;
	private final String instructorCode;
	private final String instructorPin;
	private final String instructorName;
	private final boolean demoData;

	public DataInitializer(UserRepository users, LearnerLinkRepository links, PasswordEncoder passwordEncoder, Clock clock,
			@Value("${app.seed.instructor.code}") String instructorCode,
			@Value("${app.seed.instructor.pin}") String instructorPin,
			@Value("${app.seed.instructor.name:}") String instructorName,
			@Value("${app.seed.demo-data:false}") boolean demoData) {
		this.users = users;
		this.links = links;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
		this.instructorCode = instructorCode;
		this.instructorPin = instructorPin;
		this.instructorName = instructorName == null || instructorName.isBlank() ? "개발용 강사" : instructorName;
		this.demoData = demoData;
	}

	@Override
	public void run(ApplicationArguments args) {
		seed();
	}

	public void seed() {
		User instructor = users.findByLoginCode(instructorCode).orElseGet(() -> {
			log.info("개발용 강사 계정을 만듭니다: 코드 {}", instructorCode);
			return users.save(new User(Role.INSTRUCTOR, instructorName, instructorCode, passwordEncoder.encode(instructorPin), clock.instant()));
		});
		if (demoData && !users.existsByLoginCode("KA2817")) {
			log.info("개발용 학습자 계정을 만듭니다: 코드 KA2817");
			User learner = users.save(new User(Role.LEARNER, "김순자", "KA2817", passwordEncoder.encode("1234"), clock.instant()));
			links.save(LearnerLink.instructorLink(learner, instructor, clock.instant()));
		}
	}
}
