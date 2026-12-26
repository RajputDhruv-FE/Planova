package com.planova.backend.auth.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;

@Configuration(proxyBeanMethods = false)
@Profile("dev | local")
@ConditionalOnProperty(name = "google.auth.enabled", havingValue = "true")
public class GoogleAuthConfiguration {
    @Bean
    ClientRegistration googleRegistration(@Value("${google.client.id:}") String id,
                                          @Value("${google.client.secret:}") String secret) {
        if (!id.matches("[A-Za-z0-9-]+[.]apps[.]googleusercontent[.]com") || secret.isBlank()
                || secret.startsWith("YOUR_")) {
            throw new IllegalStateException("Google web client configuration is incomplete");
        }
        return ClientRegistration.withRegistrationId("google")
                .clientId(id).clientSecret(secret)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .clientSettings(ClientRegistration.ClientSettings.builder().requireProofKey(true).build())
                .scope("openid", "profile", "email")
                .redirectUri("http://localhost:8080/login/oauth2/code/google")
                .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .tokenUri("https://oauth2.googleapis.com/token")
                .issuerUri("https://accounts.google.com")
                .jwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
                .userNameAttributeName("sub")
                .clientName("Google").build();
    }
}
