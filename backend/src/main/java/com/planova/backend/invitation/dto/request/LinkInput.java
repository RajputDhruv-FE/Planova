package com.planova.backend.invitation.dto.request;

import tools.jackson.databind.JsonNode;

public class LinkInput {
    private JsonNode token;

    public LinkInput() {
    }

    public JsonNode getToken() {
        return token;
    }

    public void setToken(JsonNode token) {
        this.token = token;
    }
}
