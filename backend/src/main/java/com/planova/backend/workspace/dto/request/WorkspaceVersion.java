package com.planova.backend.workspace.dto.request;

import tools.jackson.databind.JsonNode;

public class WorkspaceVersion {
    private JsonNode version;

    public WorkspaceVersion() {
    }

    public JsonNode getVersion() {
        return version;
    }

    public void setVersion(JsonNode version) {
        this.version = version;
    }
}
