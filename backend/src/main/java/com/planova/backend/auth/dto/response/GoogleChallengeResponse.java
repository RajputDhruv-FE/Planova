package com.planova.backend.auth.dto.response;

public final class GoogleChallengeResponse {
    private final String challengeId;
    private final String nonce;
    private final int expiresIn;

    public GoogleChallengeResponse(String challengeId, String nonce, int expiresIn) {
        this.challengeId = challengeId;
        this.nonce = nonce;
        this.expiresIn = expiresIn;
    }

    public String getChallengeId() {
        return challengeId;
    }

    public String getNonce() {
        return nonce;
    }

    public int getExpiresIn() {
        return expiresIn;
    }
}
