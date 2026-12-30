package com.planova.backend.project.service;

import com.planova.backend.project.dto.request.ProjectInput;
import com.planova.backend.project.entity.Project;
import com.planova.backend.workspace.exception.WorkspaceException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import tools.jackson.databind.JsonNode;

public final class ProjectFields {
    private ProjectFields() {
    }

    public static void apply(ProjectInput input, Project project) {
        String name = string(input.getName(), project.getName(), 100);
        String description = input.getDescription() != null && input.getDescription().isNull()
                ? null : string(input.getDescription(), project.getDescription(), 2000);
        LocalDate start = date(input.getStartDate(), project.getStartDate());
        LocalDate deadline = date(input.getTargetDeadline(), project.getTargetDeadline());
        if (name == null || name.codePointCount(0, name.length()) < 2) {
            throw invalid("Use 2 to 100 characters for the project name.");
        }
        if (start == null || deadline == null || deadline.isBefore(start)) {
            throw invalid("Provide a start date and a deadline on or after it.");
        }
        project.edit(name, description, start, deadline);
    }

    private static String string(JsonNode node, String existing, int max) {
        if (node == null) {
            return existing;
        }
        if (!node.isString()) {
            throw invalid("Expected a text value.");
        }
        String value = node.stringValue().strip();
        if (value.indexOf(0) >= 0 || !StandardCharsets.UTF_8.newEncoder().canEncode(value)
                || value.codePointCount(0, value.length()) > max) {
            throw invalid("Check project field length and characters.");
        }
        return value;
    }

    private static LocalDate date(JsonNode node, LocalDate existing) {
        if (node == null) {
            return existing;
        }
        String value = string(node, null, 10);
        if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") || value.startsWith("0000")) {
            throw invalid("Use a calendar date in YYYY-MM-DD format.");
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException malformed) {
            throw invalid("Use a valid calendar date.");
        }
    }

    public static WorkspaceException invalid(String detail) {
        return new WorkspaceException(422, "VALIDATION_FAILED", detail);
    }
}
