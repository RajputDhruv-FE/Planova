package com.planova.backend.auth.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.planova.backend.auth.controller.GoogleAuthController;
import com.planova.backend.auth.entity.IdentityProvider;
import com.planova.backend.auth.exception.AuthenticationAdvice;
import com.planova.backend.auth.exception.AuthenticationException;
import com.planova.backend.auth.service.ExternalIdentityService;
import com.planova.backend.auth.service.RegistrationService;
import com.planova.backend.auth.service.SessionService;
import jakarta.servlet.http.Cookie;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.address=127.0.0.1")
@ActiveProfiles("test")
class GoogleAuthenticationTest {
    private static final String PATH = "/api/v1/auth/google";
    private static final String ORIGIN = "http://localhost:5173";
    private final String subject = UUID.randomUUID().toString();
    private final String email = subject + "@gmail.com";
    private final KeyPair keys;
    private final GoogleTokenVerifier verifier;
    private final ExternalIdentityService identities;
    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final ObjectMapper mapper;
    private final MockMvc google;
    private final MockMvc app;

    @Autowired
    GoogleAuthenticationTest(ExternalIdentityService identities, OriginPolicy origins, LoginRateLimiter limiter,
                             GoogleChallengeStore challenges, JdbcClient jdbc, PlatformTransactionManager manager,
                             ObjectMapper mapper, WebApplicationContext context) throws Exception {
        this.identities = identities;
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(manager);
        this.mapper = mapper;
        this.app = MockMvcBuilders.webAppContextSetup(context).build();
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keys = generator.generateKeyPair();
        verifier = new GoogleTokenVerifier("offline", NimbusJwtDecoder
                .withPublicKey((RSAPublicKey) keys.getPublic()).build());
        google = MockMvcBuilders.standaloneSetup(new GoogleAuthController(origins, limiter, challenges,
                verifier, identities)).setControllerAdvice(new AuthenticationAdvice()).build();
    }

    @AfterEach
    void cleanup() {
        transaction.executeWithoutResult(status -> {
            for (Long id : jdbc.sql("SELECT id FROM users WHERE email IN (?,?)")
                    .params(email, "other-" + email).query(Long.class).list()) {
                jdbc.sql("DELETE FROM refresh_sessions WHERE user_id=?").param(id).update();
                jdbc.sql("DELETE FROM user_identities WHERE user_id=?").param(id).update();
                jdbc.sql("DELETE FROM users WHERE id=?").param(id).update();
            }
        });
    }

    private String signed(String nonce, String claim, Object value) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder().subject(subject).issuer("https://accounts.google.com")
                .audience("offline").issueTime(new Date()).expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .claim("nonce", nonce).claim("email", email).claim("email_verified", true)
                .claim("name", "Ada").claim(claim, value).build();
        SignedJWT token = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        token.sign(new RSASSASigner(keys.getPrivate()));
        return token.serialize();
    }

    @Test
    void rejectsBadClaimsAndSignature() throws Exception {
        for (Map.Entry<String, ?> entry : Map.of("aud", "other", "azp", "other", "nonce", "other",
                "sub", "", "iss", "https://example.invalid", "email_verified", false,
                "exp", Date.from(Instant.now().minusSeconds(120)), "iat", Date.from(Instant.now().plusSeconds(120)))
                .entrySet()) {
            String token = signed("nonce", entry.getKey(), entry.getValue());
            assertThrows(AuthenticationException.class, () -> verifier.verify(token, "nonce"));
        }
        String good = signed("nonce", "name", "Ada");
        int index = good.lastIndexOf('.') + 1;
        String bad = good.substring(0, index) + (good.charAt(index) == 'a' ? 'b' : 'a') + good.substring(index + 1);
        assertThrows(AuthenticationException.class, () -> verifier.verify(bad, "nonce"));
        VerifiedIdentity ineligible = verifier.verify(signed("nonce", "email", "other@example.invalid"), "nonce");
        assertFalse(ineligible.isEligible());
        assertThrows(AuthenticationException.class, () -> identities.authenticate(ineligible));
    }

    @Test
    void offlineSignInAndProfileUseTheRealSessionContract(@Autowired SessionService sessions) throws Exception {
        app.perform(post(PATH + "/challenge").header("Origin", ORIGIN)).andExpect(status().isNotFound());
        google.perform(post(PATH + "/challenge")).andExpect(status().isForbidden());
        MockHttpServletResponse result = google.perform(post(PATH + "/challenge").header("Origin", ORIGIN))
                .andExpect(status().isOk()).andExpect(jsonPath("$.expiresIn").value(300)).andReturn().getResponse();
        JsonNode challenge = mapper.readTree(result.getContentAsString());
        String id = challenge.get("challengeId").stringValue();
        Cookie binding = result.getCookie("planova_g_" + id);
        assertNotNull(binding);
        String token = signed(challenge.get("nonce").stringValue(), "name", "Ada");
        String body = mapper.writeValueAsString(Map.of("challengeId", id, "idToken", token));
        google.perform(post(PATH).header("Origin", ORIGIN).contentType("application/json").content(body))
                .andExpect(status().isUnauthorized());
        MockHttpServletResponse login = google.perform(post(PATH).header("Origin", ORIGIN).cookie(binding)
                        .contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(cookie().httpOnly("planova_refresh", true))
                .andExpect(jsonPath("$.expiresIn").value(900)).andReturn().getResponse();
        google.perform(post(PATH).header("Origin", ORIGIN).cookie(binding).contentType("application/json").content(body))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_AUTH_CHALLENGE"));
        String bearer = "Bearer " + mapper.readTree(login.getContentAsString()).get("accessToken").stringValue();
        app.perform(get("/api/v1/auth/me").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hasPassword").value(false))
                .andExpect(jsonPath("$.authProviders[0]").value("GOOGLE")).andExpect(jsonPath("$.length()").value(6));
        app.perform(post("/api/v1/auth/change-password").header("Authorization", bearer)
                        .contentType("application/json").content(mapper.writeValueAsString(
                                Map.of("currentPassword", "test-password", "newPassword", "test-replacement"))))
                .andExpect(status().is(422)).andExpect(jsonPath("$.code").value("PASSWORD_AUTH_UNAVAILABLE"));
        assertThrows(AuthenticationException.class, () -> sessions.login(email, "test-password"));
        sessions.rotate(login.getCookie("planova_refresh").getValue());
        jdbc.sql("UPDATE users SET name='Edited' WHERE email=?").param(email).update();
        identities.authenticate(new VerifiedIdentity(IdentityProvider.GOOGLE, subject, "other-" + email, "Changed", true));
        assertEquals("Edited", jdbc.sql("SELECT name FROM users WHERE email=?").param(email).query(String.class).single());
    }

    private VerifiedIdentity identity(String address) {
        return new VerifiedIdentity(IdentityProvider.GOOGLE, subject, address, "Ada", true);
    }

    @Test
    void sameEmailNeverLinksToPasswordAccount(@Autowired RegistrationService register) {
        register.register("Ada", email, "test-password");
        assertThrows(AuthenticationException.class, () -> identities.authenticate(identity(email)));
        assertEquals(0, jdbc.sql("SELECT count(*) FROM user_identities WHERE provider_subject=?")
                .param(subject).query(Integer.class).single());
    }

    @Test
    void failedCommitRollsBackIdentityUserAndRefreshSession() {
        RuntimeException failure = assertThrows(RuntimeException.class, () -> transaction.executeWithoutResult(status -> {
            identities.authenticate(identity(email));
            assertEquals(1, jdbc.sql("""
                    SELECT count(*) FROM refresh_sessions s JOIN users u ON u.id=s.user_id WHERE u.email=?
                    """).param(email).query(Integer.class).single());
            jdbc.sql("DELETE FROM user_identities WHERE provider_subject=?").param(subject).update();
        }));
        Throwable cause = failure;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        assertTrue(cause instanceof java.sql.SQLException);
        assertEquals("23514", ((java.sql.SQLException) cause).getSQLState());
        assertEquals(0, jdbc.sql("SELECT count(*) FROM users WHERE email=?").param(email).query(Integer.class).single());
        assertEquals(0, jdbc.sql("SELECT count(*) FROM user_identities WHERE provider_subject=?")
                .param(subject).query(Integer.class).single());
    }

    @Test
    void concurrentRegistrationLeavesOneCompleteAccount() throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Boolean> first = pool.submit(() -> register(barrier, email));
            Future<Boolean> second = pool.submit(() -> register(barrier, "other-" + email));
            boolean one = first.get(15, TimeUnit.SECONDS);
            boolean two = second.get(15, TimeUnit.SECONDS);
            assertTrue(one || two);
        }
        assertEquals(1, jdbc.sql("SELECT count(*) FROM users WHERE email IN (?,?)")
                .params(email, "other-" + email).query(Integer.class).single());
        assertEquals(1, jdbc.sql("SELECT count(*) FROM user_identities WHERE provider_subject=?")
                .param(subject).query(Integer.class).single());
    }

    private boolean register(CyclicBarrier barrier, String address) throws Exception {
        barrier.await(5, TimeUnit.SECONDS);
        try {
            identities.authenticate(identity(address));
            return true;
        } catch (AuthenticationException conflict) {
            assertEquals("ACCOUNT_LINK_REQUIRED", conflict.getMessage());
            return false;
        }
    }
}
