package com.planova.backend.workspace.dto.request;

import tools.jackson.databind.JsonNode;

public class CreateWorkspace {
    private JsonNode name;

    public CreateWorkspace() {
    }

    public JsonNode getName() {
        return name;
    }

    public void setName(JsonNode name) {
        this.name = name;
    }
}
