package com.silverpractice.backend.instructor;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/instructor")
public class InstructorController {
    private final InstructorService service;

    public InstructorController(InstructorService service) { this.service = service; }

    // Common authentication sets userId after successful login. Read existing sessions only.
    private String identity(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session == null || !(session.getAttribute("userId") instanceof String id) || id.isBlank()) {
            throw new ApiFailure(401, "UNAUTHENTICATED", "로그인해 주세요.");
        }
        return id;
    }

    public record RegisterRequest(String name, Object pin) {}
    public record PinRequest(Object pin) {}
    public record AssignmentRequest(String scenarioId, Map<String, Object> targets, List<String> learnerIds) {}

    @GetMapping("/learners")
    Map<String, ?> learners(HttpServletRequest request) { return service.learners(identity(request)); }

    @PostMapping("/learners")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, ?> register(HttpServletRequest request, @RequestBody RegisterRequest input) {
        return service.register(identity(request), input);
    }

    @PutMapping("/learners/{id}/pin")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void pin(HttpServletRequest request, @PathVariable String id, @RequestBody PinRequest input) {
        service.resetPin(identity(request), id, input.pin());
    }

    @DeleteMapping("/learners/{id}/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unlink(HttpServletRequest request, @PathVariable String id) { service.unlink(identity(request), id); }

    @GetMapping("/scenarios")
    Map<String, ?> scenarios(HttpServletRequest request) { return service.scenarios(identity(request)); }

    @PostMapping("/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, ?> assign(HttpServletRequest request, @RequestBody AssignmentRequest input) {
        return service.assign(identity(request), input);
    }

    @GetMapping("/learners/{id}/results")
    Map<String, ?> results(HttpServletRequest request, @PathVariable String id) {
        return service.results(identity(request), id);
    }
}
