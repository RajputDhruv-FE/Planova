package com.planova.backend.invitation.dto.request;

import tools.jackson.databind.JsonNode;

public class CreateInvitation {
    private JsonNode email;
    private JsonNode role;

    public CreateInvitation() {
    }

    public JsonNode getEmail() {
        return email;
    }

    public void setEmail(JsonNode email) {
        this.email = email;
    }

    public JsonNode getRole() {
        return role;
    }

    public void setRole(JsonNode role) {
        this.role = role;
    }
}
