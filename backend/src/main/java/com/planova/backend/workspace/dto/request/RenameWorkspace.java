package com.planova.backend.workspace.dto.request;

import tools.jackson.databind.JsonNode;

public class RenameWorkspace {
    private JsonNode name;
    private JsonNode version;

    public RenameWorkspace() {
    }

    public JsonNode getName() {
        return name;
    }

    public void setName(JsonNode name) {
        this.name = name;
    }

    public JsonNode getVersion() {
        return version;
    }

    public void setVersion(JsonNode version) {
        this.version = version;
    }
}
