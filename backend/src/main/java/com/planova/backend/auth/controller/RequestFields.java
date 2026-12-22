package com.planova.backend.auth.controller;

import java.nio.charset.StandardCharsets;
import tools.jackson.databind.JsonNode;

final class RequestFields {
    private RequestFields() {
    }

    // Preserve field-level semantic errors instead of coercing scalars during binding.
    static String text(JsonNode value) {
        if (value == null || !value.isString()) {
            return "";
        }
        String text = value.stringValue();
        if (text.indexOf(0) >= 0 || !StandardCharsets.UTF_8.newEncoder().canEncode(text)) {
            return "";
        }
        return text;
    }

    static long version(JsonNode value) {
        if (value == null || !value.isIntegralNumber() || !value.canConvertToLong()) {
            return -1;
        }
        return value.longValue();
    }
}
