package com.planova.backend.workspace.exception;



public class WorkspaceException extends RuntimeException {
    private final int status;
    private final String code;

    public WorkspaceException(int status, String code, String detail) {
        super(detail);
        this.status = status;
        this.code = code;
    }

    public int getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
