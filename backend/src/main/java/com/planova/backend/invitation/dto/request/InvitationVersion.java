package com.planova.backend.invitation.dto.request;

import tools.jackson.databind.JsonNode;

public class InvitationVersion {
    private JsonNode version;

    public InvitationVersion() {
    }

    public JsonNode getVersion() {
        return version;
    }

    public void setVersion(JsonNode version) {
        this.version = version;
    }
}
