package com.planova.backend.auth.security;

import com.planova.backend.auth.entity.IdentityProvider;
import com.planova.backend.auth.exception.AuthenticationException;
import com.planova.backend.auth.service.ExternalIdentityService;
import com.planova.backend.auth.service.RegistrationService;
import com.planova.backend.auth.service.SessionService;
import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.sql.SQLException;
import java.time.Instant;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.Date;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.address=127.0.0.1")
@ActiveProfiles("test")
@Import(GoogleAuthenticationTest.Fixture.class)
class GoogleAuthenticationTest {
    @TestConfiguration(proxyBeanMethods = false)
    static class Fixture {
        @Bean
        MockGoogle mockGoogle() throws Exception {
            return new MockGoogle();
        }

        @Bean
        ClientRegistration google(MockGoogle mock) {
            return mock.registration();
        }
    }

    private static final String ORIGIN = "http://localhost:5173";
    private static final String RESULT = ORIGIN + "/auth/callback?result=";
    private final String subject = UUID.randomUUID().toString();
    private final String email = subject + "@gmail.com";
    private final MockGoogle mock;
    private final ExternalIdentityService identities;
    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final ObjectMapper mapper;
    private final MockMvc app;

    @Autowired
    GoogleAuthenticationTest(ExternalIdentityService identities, MockGoogle mock, FilterChainProxy security,
                             JdbcClient jdbc, PlatformTransactionManager manager, ObjectMapper mapper,
                             WebApplicationContext context) {
        this.identities = identities;
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(manager);
        this.mapper = mapper;
        this.mock = mock;
        app = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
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

    private record Attempt(Map<String, String> parameters, Cookie cookie) {
        @Override
        public String toString() {
            return "Attempt[redacted]";
        }
    }

    private Attempt start(String extra) throws Exception {
        MockHttpServletResponse response = app.perform(get(MockGoogle.START + extra))
                .andExpect(status().isFound()).andExpect(cookie().doesNotExist("JSESSIONID"))
                .andReturn().getResponse();
        URI url = URI.create(response.getHeader("Location"));
        assertEquals("127.0.0.1", url.getHost());
        Map<String, String> parameters = MockGoogle.parameters(url.getRawQuery());
        assertEquals(MockGoogle.CALLBACK, parameters.get("redirect_uri"));
        assertEquals("code", parameters.get("response_type"));
        assertEquals("offline", parameters.get("client_id"));
        assertEquals("S256", parameters.get("code_challenge_method"));
        assertEquals(Set.of("openid", "profile", "email"), Set.of(parameters.get("scope").split(" ")));
        assertFalse(parameters.containsKey("client_secret") || parameters.containsKey("code_verifier"));
        assertNotNull(parameters.get("nonce"));
        assertNotNull(parameters.get("state"));
        Cookie cookie = response.getCookies()[0];
        assertTrue(cookie.isHttpOnly());
        assertEquals("Lax", cookie.getAttribute("SameSite"));
        assertEquals(300, cookie.getMaxAge());
        return new Attempt(parameters, cookie);
    }

    private ResultActions callback(Attempt attempt, String code) throws Exception {
        return app.perform(get(MockGoogle.CALLBACK).cookie(attempt.cookie())
                        .param("state", attempt.parameters().get("state")).param("code", code))
                .andExpect(status().isSeeOther()).andExpect(cookie().doesNotExist("JSESSIONID"));
    }

    @Test
    void rejectsBadClaimsAndSignature() throws Exception {
        for (Map.Entry<String, ?> entry : Map.of("aud", "other", "azp", "other", "nonce", "wrong",
                "sub", "", "iss", "https://example.invalid", "email_verified", false, "bad_signature", true,
                "exp", Date.from(Instant.now().minusSeconds(120)), "iat", Date.from(Instant.now().plusSeconds(120)))
                .entrySet()) {
            Attempt attempt = start("");
            callback(attempt, mock.grant(attempt.parameters(), subject, email, entry.getKey(), entry.getValue()))
                    .andExpect(cookie().doesNotExist("planova_refresh"))
                    .andExpect(header().string("Location", RESULT + "authentication_failed"));
        }
    }

    @Test
    void invalidStateBrowserCancellationAndReplayDoNotExchange() throws Exception {
        int before = mock.exchanges.get();
        String popup = "a".repeat(32);
        Attempt first = start("?popup=" + popup);
        Attempt second = start("");
        callback(new Attempt(first.parameters(), second.cookie()), "unused")
                .andExpect(header().string("Location", RESULT + "expired"));
        app.perform(get(MockGoogle.CALLBACK).cookie(first.cookie())
                        .param("state", first.parameters().get("state")).param("error", "access_denied")
                        .param("error_description", "never echo"))
                .andExpect(header().string("Location", RESULT + "cancelled&popup=" + popup))
                .andExpect(cookie().maxAge(first.cookie().getName(), 0));
        callback(first, "unused").andExpect(header().string("Location", RESULT + "expired"));
        app.perform(get(MockGoogle.CALLBACK).cookie(second.cookie()).param("state", second.parameters().get("state"))
                .param("code", "one", "two")).andExpect(header().string("Location", RESULT + "authentication_failed"));
        app.perform(get(MockGoogle.START).param("next", "https://invalid.example")).andExpect(status().isBadRequest());
        assertEquals(before, mock.exchanges.get());
        callback(start(""), "invalid").andExpect(cookie().doesNotExist("planova_refresh"));
    }

    @Test
    void rejectsUnverifiedThirdPartyEnrollmentAndIncorrectPkce() throws Exception {
        Attempt attempt = start("");
        callback(attempt, mock.grant(attempt.parameters(), subject, "other@example.invalid", "name", "Ada"))
                .andExpect(header().string("Location", RESULT + "profile_incomplete"));
        Attempt wrong = start("");
        wrong.parameters().put("code_challenge", "mismatch");
        callback(wrong, mock.grant(wrong.parameters(), subject, email, "name", "Ada"))
                .andExpect(cookie().doesNotExist("planova_refresh"));
        assertEquals(0, jdbc.sql("SELECT count(*) FROM users WHERE email=?").param(email).query(Integer.class).single());
    }

    @Test
    void exchangeTimeoutDoesNotRetryOrEstablishSession() throws Exception {
        int before = mock.exchanges.get();
        callback(start(""), "timeout").andExpect(cookie().doesNotExist("planova_refresh"))
                .andExpect(header().string("Location", RESULT + "provider_unavailable"));
        assertEquals(before + 1, mock.exchanges.get());
    }

    @Test
    void filterChainIsScopedAndNoSessionOrClientIsRetained(@Autowired FilterChainProxy chain,
                                                           @Autowired WebApplicationContext context) throws Exception {
        assertTrue(context.getBeansOfType(UserDetailsService.class).isEmpty());
        assertTrue(context.getBeansOfType(OAuth2AuthorizedClientService.class)
                .isEmpty());
        assertTrue(CollectionUtils.isEmpty(chain.getFilters("/api/v1/auth/me")));
        assertTrue(CollectionUtils.isEmpty(chain.getFilters("/api/v1/auth/login")));
        assertTrue(chain.getFilters(GoogleAuthorizationRequests.CALLBACK).stream()
                .anyMatch(OAuth2LoginAuthenticationFilter.class::isInstance));
        app.perform(get(MockGoogle.START).header("Sec-Fetch-Site", "cross-site")).andExpect(status().isBadRequest());
        app.perform(get(MockGoogle.START).with(request -> {
            request.setRemoteAddr("192.0.2.10");
            return request;
        })).andExpect(status().isForbidden());
        Attempt attempt = start("");
        String code = mock.grant(attempt.parameters(), subject, email, "name", "Ada");
        callback(attempt, code).andExpect(header().string("Location", RESULT + "success"))
                .andExpect(result -> assertTrue(result.getRequest().getSession(false) == null));
        assertTrue(SecurityContextHolder.getContext().getAuthentication() == null);
    }

    @Test
    void existingIdentityPreservesStoredNameAndEmailAcrossProtocols() throws Exception {
        identities.authenticate(identity(email));
        long original = jdbc.sql("SELECT id FROM users WHERE email=?").param(email).query(Long.class).single();
        jdbc.sql("UPDATE users SET name='Edited' WHERE id=?").param(original).update();
        Attempt attempt = start("");
        callback(attempt, mock.grant(attempt.parameters(), subject, "other-" + email, "name", "Changed"))
                .andExpect(header().string("Location", RESULT + "success"));
        assertEquals("Edited", jdbc.sql("SELECT name FROM users WHERE id=? AND email=?")
                .params(original, email).query(String.class).single());
        assertEquals(1, jdbc.sql("SELECT count(*) FROM user_identities WHERE provider_subject=?")
                .param(subject).query(Integer.class).single());
    }

    @Test
    void offlineSignInAndProfileUseTheRealSessionContract(@Autowired SessionService sessions) throws Exception {
        app.perform(get("/api/v1/auth/providers")).andExpect(status().isOk())
                .andExpect(jsonPath("$.google").value(true)).andExpect(jsonPath("$.length()").value(1));
        app.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"));
        Attempt attempt = start("");
        String code = mock.grant(attempt.parameters(), subject, email, "name", "Ada");
        MockHttpServletResponse login = callback(attempt, code)
                .andExpect(header().string("Location", RESULT + "success"))
                .andExpect(cookie().httpOnly("planova_refresh", true)).andReturn().getResponse();
        callback(attempt, code).andExpect(header().string("Location", RESULT + "expired"));
        MockHttpServletResponse restored = app.perform(post("/api/v1/auth/refresh").header("Origin", ORIGIN)
                        .cookie(login.getCookie("planova_refresh"))).andExpect(status().isOk()).andReturn().getResponse();
        String bearer = "Bearer " + mapper.readTree(restored.getContentAsString()).get("accessToken").stringValue();
        app.perform(get("/api/v1/auth/me").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hasPassword").value(false))
                .andExpect(jsonPath("$.authProviders[0]").value("GOOGLE")).andExpect(jsonPath("$.length()").value(6));
        app.perform(post("/api/v1/auth/change-password").header("Authorization", bearer)
                        .contentType("application/json").content(mapper.writeValueAsString(
                                Map.of("currentPassword", "test-password", "newPassword", "test-replacement"))))
                .andExpect(status().is(422)).andExpect(jsonPath("$.code").value("PASSWORD_AUTH_UNAVAILABLE"));
        assertThrows(AuthenticationException.class, () -> sessions.login(email, "test-password"));
        sessions.rotate(restored.getCookie("planova_refresh").getValue());
        jdbc.sql("UPDATE users SET name='Edited' WHERE email=?").param(email).update();
        identities.authenticate(new VerifiedIdentity(IdentityProvider.GOOGLE, subject, "other-" + email, "Changed", true));
        assertEquals("Edited", jdbc.sql("SELECT name FROM users WHERE email=?").param(email).query(String.class).single());
    }

    private VerifiedIdentity identity(String address) {
        return new VerifiedIdentity(IdentityProvider.GOOGLE, subject, address, "Ada", true);
    }

    @Test
    void sameEmailNeverLinksToPasswordAccount(@Autowired RegistrationService register) throws Exception {
        register.register("Ada", email, "test-password");
        Attempt attempt = start("");
        callback(attempt, mock.grant(attempt.parameters(), subject, email, "name", "Ada"))
                .andExpect(header().string("Location", RESULT + "account_conflict"))
                .andExpect(cookie().doesNotExist("planova_refresh"));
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
        assertTrue(cause instanceof SQLException);
        assertEquals("23514", ((SQLException) cause).getSQLState());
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
