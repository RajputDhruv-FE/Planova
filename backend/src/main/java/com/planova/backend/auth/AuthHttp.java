package com.planova.backend.auth;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.http.*;
import tools.jackson.databind.JsonNode;

final class AuthHttp {
    private AuthHttp() {}

    static String text(JsonNode value) {
        if (value == null || !value.isString()) return "";
        String s = value.stringValue();
        return s.indexOf(0) >= 0 || !StandardCharsets.UTF_8.newEncoder().canEncode(s) ? "" : s;
    }

    static ResponseEntity<ProblemDetail> malformed() {
        return problem(400, "MALFORMED_REQUEST", "Expected a JSON object.", Map.of());
    }

    static ResponseEntity<ProblemDetail> problem(int status, String code, String detail,
                                                          Map<String, String> fields) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), detail);
        body.setProperty("code", code);
        body.setProperty("fieldErrors", fields);
        body.setProperty("traceId", UUID.randomUUID().toString());
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
    }
}
