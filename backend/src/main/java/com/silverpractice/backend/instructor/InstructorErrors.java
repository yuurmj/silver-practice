package com.silverpractice.backend.instructor;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = InstructorController.class)
public class InstructorErrors {
    @ExceptionHandler(ApiFailure.class)
    ResponseEntity<?> failure(ApiFailure error) {
        return ResponseEntity.status(error.status).body(Map.of(
            "code", error.code, "message", error.getMessage(), "details", error.details));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<?> malformed() {
        return ResponseEntity.badRequest().body(Map.of("code", "INVALID_REQUEST", "message", "요청 형식을 확인해 주세요."));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<?> unexpected() {
        return ResponseEntity.internalServerError().body(Map.of(
            "code", "INTERNAL_ERROR", "message", "요청을 처리하지 못했어요. 다시 시도해 주세요."));
    }
}
