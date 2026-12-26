package com.planova.backend.auth.dto.request;

import tools.jackson.databind.JsonNode;

public class GoogleLoginRequest {
    private JsonNode challengeId;
    private JsonNode idToken;

    public GoogleLoginRequest() {
    }

    public JsonNode getChallengeId() {
        return challengeId;
    }

    public void setChallengeId(JsonNode challengeId) {
        this.challengeId = challengeId;
    }

    public JsonNode getIdToken() {
        return idToken;
    }

    public void setIdToken(JsonNode idToken) {
        this.idToken = idToken;
    }

    @Override
    public String toString() {
        return "GoogleLoginRequest[redacted]";
    }
}
