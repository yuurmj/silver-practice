package com.silverpractice.backend.learner;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.silverpractice.backend.auth.AuthUser;
import com.silverpractice.backend.learner.LearnerHomeService.LearnerHome;

/** 학습자 홈 (SC-02). /api/v1/learner/** 는 학습자만 쓸 수 있다. */
@RestController
@RequestMapping("/api/v1/learner")
public class LearnerHomeController {

	private final LearnerHomeService homeService;

	public LearnerHomeController(LearnerHomeService homeService) {
		this.homeService = homeService;
	}

	@GetMapping("/home")
	public LearnerHome home(@AuthenticationPrincipal AuthUser me) {
		return homeService.home(me.id());
	}
}
