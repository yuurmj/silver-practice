package com.silverpractice.backend.practice;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.PutMapping;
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

	/** 부분 복습 준비 (SC-06): 지금 다시 연습할 단계와, 복습을 시작할 원래 세션. assignmentId가 없으면 자율 연습 */
	@GetMapping("/review-plan")
	public PracticeViews.ReviewPlan reviewPlan(@AuthenticationPrincipal AuthUser me, @RequestParam String scenarioId,
			@RequestParam(required = false) Long assignmentId) {
		return practiceService.reviewPlan(me.id(), scenarioId, assignmentId);
	}

	/** 부분 복습 시작 (SC-06). 원래 세션 id와 다시 연습할 단계 1~3개 */
	@PostMapping("/sessions/{sessionId}/reviews")
	public ResponseEntity<SessionView> startReview(@AuthenticationPrincipal AuthUser me, @PathVariable Long sessionId,
			@RequestBody PracticeViews.ReviewRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(practiceService.startReview(me.id(), sessionId, body.stepIds()));
	}

	/**
	 * 연습 완료 (본문 없음). 같은 요청이 동시에 두 번 와서 하나가 충돌하면, 다시 읽어 이미 완료된 결과를 돌려준다 (NFR-14).
	 */
	@PutMapping("/sessions/{sessionId}/completion")
	public SessionView complete(@AuthenticationPrincipal AuthUser me, @PathVariable Long sessionId) {
		try {
			return practiceService.complete(me.id(), sessionId);
		}
		catch (ObjectOptimisticLockingFailureException | DataIntegrityViolationException e) {
			return practiceService.complete(me.id(), sessionId);
		}
	}
}
