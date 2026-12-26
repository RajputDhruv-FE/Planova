package com.planova.backend.auth.controller;

import com.planova.backend.auth.dto.response.ProviderAvailability;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GoogleAuthController {
    private final boolean enabled;

    @Autowired
    public GoogleAuthController(ObjectProvider<ClientRegistration> registration) {
        enabled = registration.getIfAvailable() != null;
    }

    @GetMapping("/api/v1/auth/providers")
    public ResponseEntity<ProviderAvailability> providers() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new ProviderAvailability(enabled));
    }
}
