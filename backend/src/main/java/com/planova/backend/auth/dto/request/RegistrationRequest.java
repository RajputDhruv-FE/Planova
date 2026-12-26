package com.planova.backend.auth.dto.request;

import tools.jackson.databind.JsonNode;

public class RegistrationRequest {
    private JsonNode name;
    private JsonNode email;
    private JsonNode password;

    public RegistrationRequest() {
    }

    public RegistrationRequest(JsonNode name, JsonNode email, JsonNode password) {
        this.name = name;
        this.email = email;
        this.password = password;
    }

    public JsonNode getName() {
        return name;
    }

    public void setName(JsonNode name) {
        this.name = name;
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
        return "RegistrationRequest[redacted]";
    }
}
