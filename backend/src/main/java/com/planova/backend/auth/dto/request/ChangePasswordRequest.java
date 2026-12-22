package com.planova.backend.auth.dto.request;

import tools.jackson.databind.JsonNode;

public class ChangePasswordRequest {
    private JsonNode currentPassword;
    private JsonNode newPassword;

    public ChangePasswordRequest() {
    }

    public ChangePasswordRequest(JsonNode currentPassword, JsonNode newPassword) {
        this.currentPassword = currentPassword;
        this.newPassword = newPassword;
    }

    public JsonNode getCurrentPassword() {
        return currentPassword;
    }

    public void setCurrentPassword(JsonNode currentPassword) {
        this.currentPassword = currentPassword;
    }

    public JsonNode getNewPassword() {
        return newPassword;
    }

    public void setNewPassword(JsonNode newPassword) {
        this.newPassword = newPassword;
    }

    @Override
    public String toString() {
        return "ChangePasswordRequest[redacted]";
    }
}
