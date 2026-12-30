package com.planova.backend.workspace.exception;

import com.planova.backend.auth.exception.AuthenticationAdvice;
import com.planova.backend.workspace.controller.WorkspaceController;
import com.planova.backend.project.controller.ProjectController;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.hibernate.exception.ConstraintViolationException;

@RestControllerAdvice(assignableTypes = {WorkspaceController.class, ProjectController.class})
public class WorkspaceAdvice extends AuthenticationAdvice {
    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ProblemDetail> malformedParameter() {
        return problem(400, "MALFORMED_REQUEST", "Check the path and query parameters.");
    }

    @ExceptionHandler(WorkspaceException.class)
    public ResponseEntity<ProblemDetail> handleWorkspace(WorkspaceException failure) {
        return problem(failure.getStatus(), failure.getCode(), failure.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> duplicate(DataIntegrityViolationException failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException project
                    && "project_workspace_name".equals(project.getConstraintName())) {
                return problem(409, "PROJECT_NAME_EXISTS", "This workspace already has a project with this name.");
            }
            if (cause instanceof ConstraintViolationException violation
                    && "workspace_creator_name".equals(violation.getConstraintName())) {
                return problem(409, "WORKSPACE_NAME_EXISTS", "That creator already has a workspace with this name.");
            }
        }
        throw failure;
    }

    private ResponseEntity<ProblemDetail> problem(int status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), detail);
        problem.setProperty("code", code);
        problem.setProperty("fieldErrors", Map.of());
        problem.setProperty("traceId", UUID.randomUUID().toString());
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }
}
