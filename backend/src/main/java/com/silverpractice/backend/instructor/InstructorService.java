package com.silverpractice.backend.instructor;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
@Transactional
public class InstructorService {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final ScenarioCatalog catalog;
    private final PasswordEncoder pins = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    public InstructorService(JdbcTemplate db, ObjectMapper json, ScenarioCatalog catalog) {
        this.db = db;
        this.json = json;
        this.catalog = catalog;
    }

    // Serialize mutations for one instructor, including unlink versus assignment creation.
    private void instructor(String id) {
        var users = db.queryForList("SELECT role, active FROM app_user WHERE id = ? FOR UPDATE", id);
        if (users.isEmpty() || !Boolean.TRUE.equals(users.getFirst().get("active"))) {
            throw new ApiFailure(401, "UNAUTHENTICATED", "다시 로그인해 주세요.");
        }
        if (!"instructor".equals(users.getFirst().get("role"))) {
            throw new ApiFailure(403, "FORBIDDEN", "강사만 사용할 수 있어요.");
        }
    }

    private Map<String, Object> learner(String instructorId, String learnerId) {
        var rows = db.queryForList("""
            SELECT u.id, u.name, u.login_code FROM app_user u
            JOIN instructor_link l ON l.learner_id = u.id
            WHERE l.instructor_id = ? AND l.learner_id = ? AND l.linked = TRUE
            AND u.role = 'learner' AND u.active = TRUE
            """, instructorId, learnerId);
        if (rows.isEmpty()) throw new ApiFailure(404, "LEARNER_NOT_FOUND", "연결된 학습자를 찾을 수 없어요.");
        return rows.getFirst();
    }

    private Map<String, Object> summary(String instructorId, Map<String, Object> learner) {
        var counts = new LinkedHashMap<String, Integer>();
        for (String status : List.of("not_started", "in_progress", "aborted", "completed")) counts.put(status, 0);
        db.query("""
            SELECT status, COUNT(*) AS amount FROM assignment
            WHERE instructor_id = ? AND learner_id = ? AND status <> 'closed' GROUP BY status
            """, (org.springframework.jdbc.core.RowCallbackHandler) row -> counts.put(row.getString("status"), row.getInt("amount")),
            instructorId, learner.get("id"));
        var reviewCount = db.queryForObject("""
            SELECT COUNT(*) FROM review_step r JOIN assignment a ON r.assignment_id = a.id
            WHERE a.instructor_id = ? AND a.learner_id = ? AND a.status <> 'closed'
            """, Integer.class, instructorId, learner.get("id"));
        return Map.of("id", learner.get("id"), "name", learner.get("name"),
            "loginCode", learner.get("login_code"), "assignmentCounts", counts, "reviewStepCount", reviewCount);
    }

    public Map<String, ?> learners(String instructorId) {
        instructor(instructorId);
        var rows = db.queryForList("""
            SELECT u.id, u.name, u.login_code FROM app_user u
            JOIN instructor_link l ON u.id = l.learner_id
            WHERE l.instructor_id = ? AND l.linked = TRUE AND u.active = TRUE AND u.role = 'learner'
            ORDER BY l.linked_at, u.id
            """, instructorId);
        return Map.of("learners", rows.stream().map(row -> summary(instructorId, row)).toList());
    }

    private String validatePin(Object value) {
        if (!(value instanceof String pin) || !pin.matches("[0-9]{4}")) {
            throw new ApiFailure(422, "INVALID_PIN", "PIN은 숫자 4자리로 입력해 주세요.");
        }
        return pin;
    }

    public Map<String, ?> register(String instructorId, InstructorController.RegisterRequest input) {
        instructor(instructorId);
        String pin = validatePin(input.pin());
        if (input.name() == null || input.name().isBlank() || input.name().strip().length() > 100) {
            throw new ApiFailure(422, "INVALID_REQUEST", "이름은 1~100자로 입력해 주세요.");
        }
        String id = UUID.randomUUID().toString();
        String hash = pins.encode(pin);
        // Sequence avoids learner collisions. The unique index also guards instructor codes.
        for (int attempt = 0; attempt < 100; attempt++) {
            long number = db.queryForObject("SELECT NEXT VALUE FOR learner_code_sequence", Long.class);
            int prefix = (int) (number / 10000);
            String code = "" + (char) ('A' + prefix / 26) + (char) ('A' + prefix % 26)
                + String.format(java.util.Locale.ROOT, "%04d", number % 10000);
            try {
                db.update("INSERT INTO app_user(id, name, role, login_code, pin_hash) VALUES(?, ?, 'learner', ?, ?)",
                    id, input.name().strip(), code, hash);
            } catch (DuplicateKeyException conflict) {
                // A code reserved by an existing account is skipped.
                continue;
            }
            db.update("INSERT INTO instructor_link(instructor_id, learner_id, linked_at) VALUES(?, ?, ?)",
                instructorId, id, OffsetDateTime.now(ZoneOffset.UTC));
            return summary(instructorId, learner(instructorId, id));
        }
        throw new ApiFailure(409, "CODE_UNAVAILABLE", "로그인 코드를 발급하지 못했어요. 다시 시도해 주세요.");
    }

    public void resetPin(String instructorId, String learnerId, Object pin) {
        instructor(instructorId);
        learner(instructorId, learnerId);
        db.update("UPDATE app_user SET pin_hash = ?, failed_count = 0, locked_until = NULL WHERE id = ?",
            pins.encode(validatePin(pin)), learnerId);
    }

    public void unlink(String instructorId, String learnerId) {
        instructor(instructorId);
        // Repeated DELETE succeeds without changing retained history.
        var existing = db.queryForList("SELECT linked FROM instructor_link WHERE instructor_id = ? AND learner_id = ?",
            instructorId, learnerId);
        if (existing.isEmpty()) throw new ApiFailure(404, "LEARNER_NOT_FOUND", "연결된 학습자를 찾을 수 없어요.");
        db.update("UPDATE assignment SET status = 'closed' WHERE instructor_id = ? AND learner_id = ? AND status <> 'completed'",
            instructorId, learnerId);
        db.update("UPDATE instructor_link SET linked = FALSE, unlinked_at = COALESCE(unlinked_at, ?) WHERE instructor_id = ? AND learner_id = ?",
            OffsetDateTime.now(ZoneOffset.UTC), instructorId, learnerId);
    }

    public Map<String, ?> scenarios(String instructorId) {
        instructor(instructorId);
        return Map.of("scenarios", catalog.all());
    }

    public Map<String, ?> assign(String instructorId, InstructorController.AssignmentRequest input) {
        instructor(instructorId);
        var scenario = catalog.get(input.scenarioId());
        var targets = input.targets() == null ? Map.<String, Object>of() : input.targets();
        var missing = scenario.steps().stream().map(ScenarioCatalog.Step::id).filter(id -> !targets.containsKey(id)).toList();
        if (!missing.isEmpty()) throw new ApiFailure(422, "MISSING_TARGETS", "단계별 목표를 선택해 주세요.", Map.of("missingStepIds", missing));
        if (targets.size() != scenario.steps().size() || scenario.steps().stream().anyMatch(step -> !step.accepts(targets.get(step.id())))) {
            throw new ApiFailure(422, "INVALID_TARGETS", "단계별 목표를 확인해 주세요.");
        }
        if (input.learnerIds() == null || input.learnerIds().isEmpty() || input.learnerIds().contains(null)) {
            throw new ApiFailure(422, "INVALID_LEARNERS", "학습자를 한 명 이상 선택해 주세요.");
        }
        var recipients = new LinkedHashSet<>(input.learnerIds());
        for (String id : recipients) learner(instructorId, id);
        var labels = scenario.steps().stream().map(step -> Map.of(
            "stepLabel", step.label(), "valueLabel", step.valueLabel(targets.get(step.id())))).toList();
        var created = new ArrayList<Map<String, String>>();
        for (String learnerId : recipients) {
            String id = UUID.randomUUID().toString();
            db.update("""
                INSERT INTO assignment(id, instructor_id, learner_id, scenario_id, scenario_title,
                    targets_json, target_labels_json, status, assigned_at)
                VALUES(?, ?, ?, ?, ?, ?, ?, 'not_started', ?)
                """, id, instructorId, learnerId, scenario.id(), scenario.title(), json.writeValueAsString(targets),
                json.writeValueAsString(labels), OffsetDateTime.now(ZoneOffset.UTC));
            created.add(Map.of("id", id, "learnerId", learnerId, "status", "not_started"));
        }
        return Map.of("assignments", created);
    }

    public Map<String, ?> results(String instructorId, String learnerId) {
        instructor(instructorId);
        var user = learner(instructorId, learnerId);
        var assignments = db.query("""
            SELECT * FROM assignment WHERE instructor_id = ? AND learner_id = ? AND status <> 'closed'
            ORDER BY assigned_at DESC, id
            """, (row, index) -> assignmentResult(row), instructorId, learnerId);
        return Map.of("learner", Map.of("id", learnerId, "name", user.get("name")), "assignments", assignments);
    }

    private Map<String, Object> assignmentResult(ResultSet row) throws SQLException {
        String id = row.getString("id");
        var result = new LinkedHashMap<String, Object>();
        result.put("id", id);
        result.put("scenarioId", row.getString("scenario_id"));
        result.put("scenarioTitle", row.getString("scenario_title"));
        result.put("status", row.getString("status"));
        result.put("assignedAt", row.getObject("assigned_at", OffsetDateTime.class));
        result.put("targetLabels", json.readValue(row.getString("target_labels_json"), List.class));
        result.put("sessions", db.query("SELECT * FROM practice_session WHERE assignment_id = ? ORDER BY started_at DESC, id",
            (session, index) -> {
                var value = new LinkedHashMap<String, Object>();
                value.put("id", session.getString("id"));
                value.put("kind", session.getString("kind"));
                value.put("mode", session.getString("mode"));
                value.put("status", session.getString("status"));
                value.put("originalSessionId", session.getString("original_session_id"));
                value.put("startedAt", session.getObject("started_at", OffsetDateTime.class));
                value.put("endedAt", session.getObject("ended_at", OffsetDateTime.class));
                value.put("steps", json.readValue(session.getString("steps_json"), List.class));
                return value;
            }, id));
        result.put("reviewSteps", db.query("SELECT * FROM review_step WHERE assignment_id = ? ORDER BY step_id",
            (step, index) -> Map.of("stepId", step.getString("step_id"), "label", step.getString("label"),
                "reasons", json.readValue(step.getString("reasons_json"), List.class)), id));
        return result;
    }
}
