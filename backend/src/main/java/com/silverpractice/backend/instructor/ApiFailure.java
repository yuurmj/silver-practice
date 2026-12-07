package com.silverpractice.backend.instructor;

import java.util.Map;

public class ApiFailure extends RuntimeException {
    final int status;
    final String code;
    final Map<String, ?> details;

    public ApiFailure(int status, String code, String message) {
        this(status, code, message, Map.of());
    }

    public ApiFailure(int status, String code, String message, Map<String, ?> details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details;
    }
}
