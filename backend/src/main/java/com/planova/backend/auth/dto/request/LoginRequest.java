package com.planova.backend.auth.dto.request;

import tools.jackson.databind.JsonNode;

public class LoginRequest {
    private JsonNode email;
    private JsonNode password;

    public LoginRequest() {
    }

    public LoginRequest(JsonNode email, JsonNode password) {
        this.email = email;
        this.password = password;
    }

    public JsonNode getEmail() {
        return email;
    }

    public void setEmail(JsonNode email) {
        this.email = email;
    }

    public JsonNode getPassword() {
        return password;
    }

    public void setPassword(JsonNode password) {
        this.password = password;
    }

    @Override
    public String toString() {
        return "LoginRequest[redacted]";
    }
}
