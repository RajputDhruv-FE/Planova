package com.planova.backend.workspace.dto.request;

import tools.jackson.databind.JsonNode;

public class ChangeRole {
    private JsonNode role;
    private JsonNode version;

    public ChangeRole() {
    }

    public JsonNode getRole() {
        return role;
    }

    public void setRole(JsonNode role) {
        this.role = role;
    }

    public JsonNode getVersion() {
        return version;
    }

    public void setVersion(JsonNode version) {
        this.version = version;
    }
}
