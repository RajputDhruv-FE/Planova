package com.planova.backend.auth.config;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GoogleAuthConfigurationTest {
    private final GoogleAuthConfiguration configuration = new GoogleAuthConfiguration();

    @Test
    void registrationUsesOnlyRequiredScopesAndFixedEndpoints() {
        ClientRegistration registration = configuration.googleRegistration("offline.apps.googleusercontent.com", "fixture");
        assertEquals("http://localhost:8080/login/oauth2/code/google", registration.getRedirectUri());
        assertEquals(Set.of("openid", "email", "profile"), registration.getScopes());
        assertEquals(AuthorizationGrantType.AUTHORIZATION_CODE, registration.getAuthorizationGrantType());
        assertTrue(registration.getClientSettings().isRequireProofKey());
        assertEquals("https://accounts.google.com/o/oauth2/v2/auth", registration.getProviderDetails().getAuthorizationUri());
        assertEquals("https://oauth2.googleapis.com/token", registration.getProviderDetails().getTokenUri());
        assertEquals("https://accounts.google.com", registration.getProviderDetails().getIssuerUri());
    }

    @Test
    void incompleteSettingsFailClosed() {
        assertThrows(IllegalStateException.class, () -> configuration.googleRegistration("", "fixture"));
        assertThrows(IllegalStateException.class,
                () -> configuration.googleRegistration("offline.apps.googleusercontent.com", ""));
    }
}
