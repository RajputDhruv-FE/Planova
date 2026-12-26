package com.planova.backend.auth.dto.response;

public final class ProviderAvailability {
    private final boolean google;

    public ProviderAvailability(boolean google) {
        this.google = google;
    }

    public boolean isGoogle() {
        return google;
    }
}
