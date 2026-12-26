package com.planova.backend.auth.config;

import com.planova.backend.auth.security.GoogleTokenVerifier;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.web.client.RestTemplate;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "google.auth.enabled", havingValue = "true")
public class GoogleAuthConfiguration {
    @Bean
    GoogleTokenVerifier googleTokenVerifier(@Value("${google.client.id:}") String clientId) {
        if (!clientId.matches("[A-Za-z0-9-]+[.]apps[.]googleusercontent[.]com")) {
            throw new IllegalStateException("Configure a Google web client ID before enabling sign-in");
        }
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .restOperations(new RestTemplate(factory)).build();
        return new GoogleTokenVerifier(clientId, decoder);
    }
}
