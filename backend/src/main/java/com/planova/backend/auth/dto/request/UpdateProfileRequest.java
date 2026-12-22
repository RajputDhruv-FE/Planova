package com.planova.backend.auth.dto.request;

import tools.jackson.databind.JsonNode;

public class UpdateProfileRequest {
    private JsonNode name;
    private JsonNode version;

    public UpdateProfileRequest() {
    }

    public UpdateProfileRequest(JsonNode name, JsonNode version) {
        this.name = name;
        this.version = version;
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

    @Override
    public String toString() {
        return "UpdateProfileRequest[redacted]";
    }
}
