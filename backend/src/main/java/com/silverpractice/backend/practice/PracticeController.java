package com.silverpractice.backend.practice;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.silverpractice.backend.auth.AuthUser;
import com.silverpractice.backend.practice.PracticeViews.ActionRequest;
import com.silverpractice.backend.practice.PracticeViews.ActionResult;
import com.silverpractice.backend.practice.PracticeViews.ScenarioView;
import com.silverpractice.backend.practice.PracticeViews.SessionList;
import com.silverpractice.backend.practice.PracticeViews.SessionView;
import com.silverpractice.backend.practice.PracticeViews.StartRequest;

/** 학습자 연습 API (SC-03 ~ SC-06) */
@RestController
@RequestMapping("/api/v1/learner")
public class PracticeController {

	private final PracticeService practiceService;

	public PracticeController(PracticeService practiceService) {
		this.practiceService = practiceService;
	}

	@GetMapping("/scenarios/{scenarioId}")
	public ScenarioView scenario(@AuthenticationPrincipal AuthUser me, @PathVariable String scenarioId,
			@RequestParam(required = false) String assignmentId) {
		return practiceService.scenario(me.id(), scenarioId, assignmentId);
	}

	@PostMapping("/sessions")
	public ResponseEntity<SessionView> start(@AuthenticationPrincipal AuthUser me, @RequestBody StartRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(practiceService.start(me.id(), body));
	}

	@GetMapping("/sessions")
	public SessionList list(@AuthenticationPrincipal AuthUser me) {
		return new SessionList(practiceService.list(me.id()));
	}

	@GetMapping("/sessions/{sessionId}")
	public SessionView get(@AuthenticationPrincipal AuthUser me, @PathVariable Long sessionId) {
		return practiceService.get(me.id(), sessionId);
	}

	@PatchMapping("/sessions/{sessionId}")
	public ActionResult act(@AuthenticationPrincipal AuthUser me, @PathVariable Long sessionId, @RequestBody ActionRequest body) {
		return practiceService.act(me.id(), sessionId, body);
	}
}
