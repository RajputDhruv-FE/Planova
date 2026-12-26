package com.planova.backend.auth.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;

/** Login needs the verified identity only. Do not cache provider credentials, even in an HTTP session. */
public final class TransientGoogleClients implements OAuth2AuthorizedClientRepository {
    @Override
    public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(String id, Authentication principal,
                                                                    HttpServletRequest request) {
        return null;
    }

    @Override
    public void saveAuthorizedClient(OAuth2AuthorizedClient client, Authentication principal,
                                     HttpServletRequest request, HttpServletResponse response) {
        // Deliberately discard provider tokens.
    }

    @Override
    public void removeAuthorizedClient(String id, Authentication principal, HttpServletRequest request,
                                       HttpServletResponse response) {
        // No stored clients.
    }
}
