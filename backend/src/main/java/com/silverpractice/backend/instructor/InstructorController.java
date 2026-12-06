package com.silverpractice.backend.instructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.silverpractice.backend.auth.AuthUser;
import com.silverpractice.backend.instructor.InstructorDtos.CreatedAssignment;
import com.silverpractice.backend.instructor.InstructorDtos.LearnerList;
import com.silverpractice.backend.instructor.InstructorDtos.LearnerResults;
import com.silverpractice.backend.instructor.InstructorDtos.NewAssignmentRequest;
import com.silverpractice.backend.instructor.InstructorDtos.ScenarioList;
import com.silverpractice.backend.instructor.InstructorDtos.LearnerSummary;
import com.silverpractice.backend.instructor.InstructorDtos.NewLearnerRequest;
import com.silverpractice.backend.instructor.InstructorDtos.PinRequest;

import jakarta.validation.Valid;

/** 강사 API (SC-08 ~ SC-10). /api/v1/instructor/** 는 강사만 쓸 수 있다. */
@RestController
@RequestMapping("/api/v1/instructor")
public class InstructorController {

	private final InstructorLearnerService learnerService;
	private final AssignmentService assignmentService;
	private final InstructorResultService resultService;

	public InstructorController(InstructorLearnerService learnerService, AssignmentService assignmentService,
			InstructorResultService resultService) {
		this.learnerService = learnerService;
		this.assignmentService = assignmentService;
		this.resultService = resultService;
	}

	// ---- SC-10 강사 결과 ----

	@GetMapping("/learners/{learnerId}/results")
	public LearnerResults results(@AuthenticationPrincipal AuthUser me, @PathVariable Long learnerId) {
		return resultService.results(me.id(), learnerId);
	}

	// ---- SC-08 강사 홈 ----

	@GetMapping("/learners")
	public LearnerList listLearners(@AuthenticationPrincipal AuthUser me) {
		return new LearnerList(learnerService.listLearners(me.id()));
	}

	@PostMapping("/learners")
	public ResponseEntity<LearnerSummary> registerLearner(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody NewLearnerRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(learnerService.register(me.id(), body.name(), body.pin()));
	}

	@PutMapping("/learners/{learnerId}/pin")
	public ResponseEntity<Void> resetPin(@AuthenticationPrincipal AuthUser me, @PathVariable Long learnerId, @Valid @RequestBody PinRequest body) {
		learnerService.resetPin(me.id(), learnerId, body.pin());
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/learners/{learnerId}/link")
	public ResponseEntity<Void> unlink(@AuthenticationPrincipal AuthUser me, @PathVariable Long learnerId) {
		learnerService.unlink(me.id(), learnerId);
		return ResponseEntity.noContent().build();
	}

	// ---- SC-09 과제 배정 ----

	@GetMapping("/scenarios")
	public ScenarioList listScenarios() {
		return new ScenarioList(assignmentService.listScenarios());
	}

	@PostMapping("/assignments")
	public ResponseEntity<CreatedAssignment> createAssignments(@AuthenticationPrincipal AuthUser me, @RequestBody NewAssignmentRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(assignmentService.create(me.id(), body));
	}
}
