package com.planova.backend.auth;

import com.planova.backend.auth.dto.response.UserProfileResponse;
import com.planova.backend.auth.entity.User;
import com.planova.backend.auth.mapper.UserMapper;
import com.planova.backend.auth.security.AccessTokens;
import com.planova.backend.auth.security.RefreshTokens;
import com.planova.backend.auth.service.RegistrationService;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import java.net.CookieManager;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.address=127.0.0.1")
@ActiveProfiles("test")
class SessionTest {
    private static final String ROOT = "/api/v1/auth/";
    private static final String ORIGIN = "http://127.0.0.1:18082";
    private static final String COOKIE = "planova_refresh";
    private final JdbcClient jdbc;
    private final RegistrationService registrations;
    private final AccessTokens tokens;
    private final ObjectMapper mapper;
    private MockMvc mvc;
    private final String email = UUID.randomUUID() + "@example.invalid";
    private long user;

    @Autowired
    SessionTest(JdbcClient jdbc, RegistrationService registrations, AccessTokens tokens, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.registrations = registrations;
        this.tokens = tokens;
        this.mapper = mapper;
    }

    @Test
    void loopbackClientReusesRotatedCookies(@LocalServerPort int port) throws Exception {
        String base = "http://127.0.0.1:" + port + ROOT;
        try (HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build()) {
            String body = mapper.writeValueAsString(Map.of("email", email, "password", "test-password"));
            HttpRequest login = HttpRequest.newBuilder(URI.create(base + "login")).header("Origin", ORIGIN)
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpRequest rotate = HttpRequest.newBuilder(URI.create(base + "refresh")).header("Origin", ORIGIN)
                    .POST(HttpRequest.BodyPublishers.noBody()).build();
            for (HttpRequest request : List.of(login, rotate, rotate)) {
                HttpResponse<String> result = client.send(request, HttpResponse.BodyHandlers.ofString());
                assertEquals(200, result.statusCode());
                String access = mapper.readTree(result.body()).get("accessToken").stringValue();
                HttpRequest me = HttpRequest.newBuilder(URI.create(base + "me"))
                        .header("Authorization", "Bearer " + access).GET().build();
                HttpResponse<String> profile = client.send(me, HttpResponse.BodyHandlers.ofString());
                assertEquals(200, profile.statusCode());
                assertEquals(email, mapper.readTree(profile.body()).get("email").stringValue());
            }
        }
    }

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        user = Long.parseLong(registrations.register("Ada", email, "test-password").getId());
    }

    @AfterEach
    void cleanup() {
        jdbc.sql("DELETE FROM refresh_sessions WHERE user_id = ?").param(user).update();
        jdbc.sql("DELETE FROM users WHERE id = ? AND email = ?").params(user, email).update();
    }

    private ResultActions login(String address, String password) throws Exception {
        return mvc.perform(post(ROOT + "login").header("Origin", ORIGIN).contentType("application/json")
                .content(mapper.writeValueAsString(Map.of("email", address, "password", password))));
    }

    @Test
    void errorPrecedenceAndStrictFields() throws Exception {
        String bearer = "Bearer " + tokens.issue(user);
        mvc.perform(patch(ROOT + "me").contentType("application/json").content("{"))
                .andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.code").value("INVALID_ACCESS_TOKEN"));
        mvc.perform(get(ROOT + "me").header("Authorization", bearer, bearer))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(ROOT + "me").header("Authorization", "Bearer " + tokens.issue(Long.MAX_VALUE)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(ROOT + "login").contentType("application/json").content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        mvc.perform(post(ROOT + "login").contentType("application/json").content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ORIGIN_DENIED"));
        mvc.perform(post(ROOT + "refresh").header("Origin", ORIGIN, ORIGIN)).andExpect(status().isForbidden());
        for (String version : List.of("\"0\"", "null", "true", "1.0", "-1", "[]", "{}", "9223372036854775808")) {
            mvc.perform(patch(ROOT + "me").header("Authorization", bearer).contentType("application/json")
                    .content("{\"name\":\"Valid\",\"version\":" + version + "}"))
                    .andExpect(status().is(422)).andExpect(jsonPath("$.fieldErrors.version").exists())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.traceId").isString())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        }
        for (String value : List.of("true", "12345678", "null", "{}", "[]")) {
            mvc.perform(post(ROOT + "change-password").header("Authorization", bearer)
                    .contentType("application/json").content("{\"currentPassword\":\"test-password\",\"newPassword\":" + value + "}"))
                    .andExpect(status().is(422)).andExpect(jsonPath("$.fieldErrors.newPassword").exists());
        }
        mvc.perform(patch(ROOT + "me").header("Authorization", bearer).contentType("application/json")
                .content("{\"name\":\"First\",\"name\":\"Last\",\"id\":\"42\",\"role\":\"admin\",\"version\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Last"))
                .andExpect(jsonPath("$.id").value(Long.toString(user))).andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$.hasPassword").value(true)).andExpect(jsonPath("$.authProviders[0]").value("PASSWORD"));
    }

    @Test
    void whitespaceAndByteLimits() throws Exception {
        String auth = "Bearer " + tokens.issue(user);
        change(auth, "test-password", "1234567").andExpect(status().is(422));
        change(auth, "test-password", " abcdef ").andExpect(status().isNoContent());
        login(email, "abcdef").andExpect(status().isUnauthorized());
        login(email, " abcdef ").andExpect(status().isOk());
    }

    @Test
    void rotationRollsBackTogether(@Autowired PlatformTransactionManager manager) throws Exception {
        Cookie original = start();
        mvc.perform(post(ROOT + "refresh").header("Origin", ORIGIN).cookie(original, original))
                .andExpect(status().isUnauthorized());
        new TransactionTemplate(manager).executeWithoutResult(tx -> {
            assertDoesNotThrow(() -> refresh(original).andExpect(status().isOk()));
            tx.setRollbackOnly();
        });
        assertEquals(1, jdbc.sql("SELECT count(*) FROM refresh_sessions WHERE user_id = ?")
                .param(user).query(Integer.class).single());
        refresh(original).andExpect(status().isOk());
    }

    @Test
    void simultaneousProfileUpdatesHaveOneWinner() throws Exception {
        String bearer = "Bearer " + tokens.issue(user);
        CyclicBarrier gate = new CyclicBarrier(2);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Callable<Integer> update = () -> {
                gate.await(5, TimeUnit.SECONDS);
                return mvc.perform(patch(ROOT + "me").header("Authorization", bearer).contentType("application/json")
                        .content("{\"name\":\"Updated\",\"version\":0}")).andReturn().getResponse().getStatus();
            };
            Future<Integer> first = pool.submit(update);
            Future<Integer> second = pool.submit(update);
            assertEquals(List.of(200, 409), java.util.stream.Stream.of(first.get(), second.get()).sorted().toList());
        }
    }

    @Test
    void oldPasswordLoginCannotSurviveChange() throws Exception {
        String bearer = "Bearer " + tokens.issue(user);
        CyclicBarrier gate = new CyclicBarrier(2);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Integer> old = pool.submit(() -> {
                gate.await(5, TimeUnit.SECONDS);
                return login(email, "test-password").andReturn().getResponse().getStatus();
            });
            gate.await(5, TimeUnit.SECONDS);
            change(bearer, "test-password", "replacement").andExpect(status().isNoContent());
            assertTrue(List.of(200, 401).contains(old.get()));
        }
        assertEquals(0, jdbc.sql("SELECT count(*) FROM refresh_sessions WHERE user_id = ? AND revoked_at IS NULL")
                .param(user).query(Integer.class).single());
    }

    @Test
    void wrongCookieAndBadInputDoNotConsumeTheLiveSession() throws Exception {
        Cookie original = start();
        refresh(new Cookie(COOKIE, "invalid")).andExpect(status().isUnauthorized());
        refresh(new Cookie(COOKIE, "a".repeat(43))).andExpect(status().isUnauthorized());
        mvc.perform(post(ROOT + "logout").header("Origin", "http://localhost:5173/").cookie(original))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Set-Cookie"));
        refresh(original).andExpect(status().isOk());
    }

    @Test
    void sameNameStillAdvancesVersionAndPasswordChangeRollsBackAsOneUnit(
            @Autowired PlatformTransactionManager manager) throws Exception {
        String bearer = "Bearer " + tokens.issue(user);
        mvc.perform(patch(ROOT + "me").header("Authorization", bearer).contentType("application/json")
                .content("{\"name\":\"Ada\",\"version\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        Cookie initial = start();
        new TransactionTemplate(manager).executeWithoutResult(tx -> {
            assertDoesNotThrow(() -> change(bearer, "test-password", "replacement")
                    .andExpect(status().isNoContent()));
            tx.setRollbackOnly();
        });
        refresh(initial).andExpect(status().isOk());
        login(email, "test-password").andExpect(status().isOk());
        mvc.perform(get(ROOT + "me").header("Authorization", bearer))
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    void rejectsSignedInvalidClaims() throws Exception {
        JwtEncoder encoder =
                (JwtEncoder) ReflectionTestUtils
                        .getField(tokens, "encoder");
        Instant now = Instant.now();
        for (String bad : List.of("issuer", "subject", "expiration")) {
            JwtClaimsSet claims =
                    JwtClaimsSet.builder()
                            .issuer(bad.equals("issuer") ? "other" : "planova")
                            .subject(bad.equals("subject") ? "0" : Long.toString(user))
                            .issuedAt(now.minusSeconds(120))
                            .expiresAt(bad.equals("expiration") ? now.minusSeconds(1) : now.plusSeconds(120)).build();
            String value = encoder.encode(JwtEncoderParameters.from(
                    JwsHeader.with(
                            MacAlgorithm.HS256).build(), claims)).getTokenValue();
            mvc.perform(get(ROOT + "me").header("Authorization", "Bearer " + value))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void mapsHibernateReferenceAndRollsBackRegistration(
            @Autowired PlatformTransactionManager manager,
            @Autowired UserMapper profiles,
            @Autowired EntityManager entities) {
        String address = "rollback-" + email;
        new TransactionTemplate(manager).executeWithoutResult(tx -> {
            long id = Long.parseLong(registrations.register("Proxy", address, "test-password").getId());
            entities.clear();
            User reference =
                    entities.getReference(User.class, id);
            UserProfileResponse response = profiles.toProfile(reference);
            assertEquals(Long.toString(id), response.getId());
            assertEquals("Proxy", response.getName());
            assertEquals(address, response.getEmail());
            assertEquals(0L, response.getVersion());
            tx.setRollbackOnly();
        });
        assertEquals(0, jdbc.sql("SELECT count(*) FROM users WHERE email = ?")
                .param(address).query(Integer.class).single());
    }

    private ResultActions refresh(Cookie cookie) throws Exception {
        return mvc.perform(post(ROOT + "refresh").header("Origin", ORIGIN).cookie(cookie));
    }

    private Cookie start() throws Exception {
        MockHttpServletResponse response = login(email.toUpperCase(Locale.ROOT), "test-password")
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.expiresIn").value(900)).andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.length()").value(3)).andReturn().getResponse();
        String access = mapper.readTree(response.getContentAsString()).get("accessToken").stringValue();
        Jwt jwt = tokens.verify(access);
        assertEquals(Long.toString(user), jwt.getSubject());
        assertEquals(Duration.ofMinutes(15), Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()));
        assertThrows(JwtException.class, () -> new AccessTokens().verify(access));
        Cookie cookie = response.getCookie(COOKIE);
        assertNotNull(cookie);
        assertTrue(cookie.isHttpOnly());
        assertFalse(cookie.getSecure());
        assertTrue(response.getHeader("Set-Cookie").contains("SameSite=Strict"));
        assertEquals("/api/v1/auth", cookie.getPath());
        assertTrue(cookie.getMaxAge() > 604700 && cookie.getMaxAge() <= 604800);
        assertTrue(jdbc.sql("SELECT token_hash FROM refresh_sessions WHERE user_id = ?")
                .param(user).query(String.class).single().equals(RefreshTokens.hash(cookie.getValue())));
        return cookie;
    }

    @Test
    void rotatesOnceAndKeepsDeadline() throws Exception {
        Cookie initial = start();
        Cookie next = refresh(initial).andExpect(status().isOk()).andReturn().getResponse().getCookie(COOKIE);
        assertNotNull(next);
        assertFalse(initial.getValue().equals(next.getValue()));
        refresh(initial).andExpect(status().isUnauthorized());
        assertEquals(1, jdbc.sql("SELECT count(distinct expires_at) FROM refresh_sessions WHERE user_id = ?")
                .param(user).query(Integer.class).single());
        jdbc.sql("UPDATE refresh_sessions SET expires_at = now() WHERE user_id = ?").param(user).update();
        refresh(next).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutOnlyRevokesPresentedSession() throws Exception {
        Cookie first = start();
        Cookie other = login(email, "test-password").andReturn().getResponse().getCookie(COOKIE);
        mvc.perform(post(ROOT + "logout").cookie(first)).andExpect(status().isForbidden());
        for (int i = 0; i < 2; i++) {
            mvc.perform(post(ROOT + "logout").header("Origin", ORIGIN).cookie(first))
                    .andExpect(status().isNoContent()).andExpect(cookie().maxAge(COOKIE, 0))
                    .andExpect(cookie().path(COOKIE, "/api/v1/auth"));
        }
        refresh(first).andExpect(status().isUnauthorized());
        refresh(other).andExpect(status().isOk());
        mvc.perform(post(ROOT + "logout").header("Origin", ORIGIN)).andExpect(status().isNoContent());
    }

    @Test
    void profileRequiresSignedSubject() throws Exception {
        mvc.perform(get(ROOT + "me")).andExpect(status().isUnauthorized());
        mvc.perform(get(ROOT + "me").header("Authorization", "Bearer broken"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(ROOT + "me").header("Authorization", "Bearer " + new AccessTokens().issue(user)))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(ROOT + "me").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(ROOT + "change-password").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void profileUsesVersionAndIsolatesAccounts() throws Exception {
        String auth = "Bearer " + tokens.issue(user);
        long other = Long.parseLong(registrations.register("Other", "other-" + email, "test-password")
                .getId());
        try {
            mvc.perform(get(ROOT + "me").header("Authorization", auth))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(6))
                    .andExpect(jsonPath("$.id").value(Long.toString(user)))
                    .andExpect(jsonPath("$.email").value(email)).andExpect(jsonPath("$.version").value(0));
            mvc.perform(patch(ROOT + "me").header("Authorization", auth).contentType("application/json")
                    .content("{\"name\":\"a\",\"version\":-1}")).andExpect(status().is(422));
            String body = mapper.writeValueAsString(Map.of("name", "  New Name  ", "version", 0));
            mvc.perform(patch(ROOT + "me").param("id", Long.toString(other)).header("Authorization", auth)
                    .contentType("application/json").content(body)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("New Name")).andExpect(jsonPath("$.version").value(1));
            mvc.perform(patch(ROOT + "me").header("Authorization", auth).contentType("application/json")
                    .content(body)).andExpect(status().isConflict());
            mvc.perform(get(ROOT + "me").header("Authorization", "Bearer " + tokens.issue(other)))
                    .andExpect(jsonPath("$.name").value("Other")).andExpect(jsonPath("$.version").value(0));
        } finally {
            jdbc.sql("DELETE FROM users WHERE id = ?").param(other).update();
        }
    }

    private ResultActions change(String auth, String current, String replacement) throws Exception {
        return mvc.perform(post(ROOT + "change-password").header("Authorization", auth)
                .contentType("application/json").content(mapper.writeValueAsString(
                        Map.of("currentPassword", current, "newPassword", replacement))));
    }

    @Test
    void passwordChangeRevokesAllRefreshSessionsAndLeavesJwtUntilExpiry() throws Exception {
        Cookie first = start();
        String auth = "Bearer " + tokens.issue(user);
        change(auth, "test-password", "é".repeat(37)).andExpect(status().is(422));
        change(auth, "wrong-password", "replacement").andExpect(status().is(422));
        Cookie rotated = refresh(first).andExpect(status().isOk()).andReturn().getResponse().getCookie(COOKIE);
        Cookie second = login(email, "test-password").andReturn().getResponse().getCookie(COOKIE);
        change(auth, "test-password", "replacement").andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(COOKIE, 0));
        refresh(rotated).andExpect(status().isUnauthorized());
        refresh(second).andExpect(status().isUnauthorized());
        mvc.perform(get(ROOT + "me").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        login(email, "test-password").andExpect(status().isUnauthorized());
        login(email, "replacement").andExpect(status().isOk());
    }

    @Test
    void rotationCannotEscapeConcurrentPasswordChange() throws Exception {
        Cookie cookie = start();
        String auth = "Bearer " + tokens.issue(user);
        CyclicBarrier gate = new CyclicBarrier(2);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<MockHttpServletResponse> rotation = pool.submit(() -> {
                gate.await(5, TimeUnit.SECONDS);
                return refresh(cookie).andReturn().getResponse();
            });
            Future<Integer> update = pool.submit(() -> {
                gate.await(5, TimeUnit.SECONDS);
                return change(auth, "test-password", "replacement").andReturn().getResponse().getStatus();
            });
            assertEquals(204, update.get());
            MockHttpServletResponse result = rotation.get();
            if (result.getStatus() == 200) {
                refresh(result.getCookie(COOKIE)).andExpect(status().isUnauthorized());
            } else {
                assertEquals(401, result.getStatus());
            }
            assertEquals(0, jdbc.sql("SELECT count(*) FROM refresh_sessions WHERE user_id = ? AND revoked_at IS NULL")
                    .param(user).query(Integer.class).single());
        }
    }

    @Test
    void concurrentRefreshHasOneWinner() throws Exception {
        Cookie cookie = start();
        CyclicBarrier gate = new CyclicBarrier(2);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Callable<Integer> attempt = () -> {
                gate.await(5, TimeUnit.SECONDS);
                return refresh(cookie).andReturn().getResponse().getStatus();
            };
            Future<Integer> first = pool.submit(attempt);
            Future<Integer> second = pool.submit(attempt);
            assertEquals(List.of(200, 401), java.util.stream.Stream.of(first.get(), second.get()).sorted().toList());
        }
    }

    @Test
    void loginCountsSuccessAndFailuresBeforeIssuingAnotherSession() throws Exception {
        start();
        for (int attempt = 1; attempt < 10; attempt++) {
            login(email, "short").andExpect(status().isUnauthorized());
        }
        MockHttpServletResponse response = login(" " + email.toUpperCase(Locale.ROOT) + " ", "test-password")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("LOGIN_RATE_LIMITED"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.traceId").isNotEmpty()).andReturn().getResponse();
        int seconds = Integer.parseInt(response.getHeader("Retry-After"));
        assertTrue(seconds > 0 && seconds <= 300);
        assertEquals(1, jdbc.sql("SELECT count(*) FROM refresh_sessions WHERE user_id = ?")
                .param(user).query(Integer.class).single());
    }

    @Test
    void googleDisabledDoesNotCreateLoginOrRedirectTheApi(@Autowired FilterChainProxy chain,
                                                          @Autowired WebApplicationContext context) throws Exception {
        MockMvc secured = MockMvcBuilders.webAppContextSetup(context).addFilters(chain).build();
        secured.perform(get(ROOT + "providers")).andExpect(status().isOk())
                .andExpect(jsonPath("$.google").value(false)).andExpect(jsonPath("$.length()").value(1));
        secured.perform(get("/oauth2/authorization/google")).andExpect(status().isNotFound());
        secured.perform(get("/login/oauth2/code/google")).andExpect(status().isNotFound());
        secured.perform(get(ROOT + "me")).andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location")).andExpect(header().string("WWW-Authenticate", "Bearer"));
    }

    @Test
    void deniedOriginsCannotIssueRotateOrRevokeSessions() throws Exception {
        Cookie original = start();
        String body = mapper.writeValueAsString(Map.of("email", email, "password", "test-password"));
        for (String endpoint : List.of("login", "refresh", "logout")) {
            mvc.perform(post(ROOT + endpoint).cookie(original).contentType("application/json").content(body)
                            .header("Origin", ORIGIN, ORIGIN))
                    .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Set-Cookie"));
            mvc.perform(post(ROOT + endpoint).cookie(original).contentType("application/json").content(body)
                            .secure(true).header("Origin", ORIGIN))
                    .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Set-Cookie"));
        }
        refresh(original).andExpect(status().isOk());
    }

    @Test
    void httpsPreservesCookieProtectionsThroughLogout() throws Exception {
        String origin = "https://localhost:5173";
        String body = mapper.writeValueAsString(Map.of("email", email, "password", "test-password"));
        Cookie current = null;
        for (String endpoint : List.of("login", "refresh", "logout")) {
            MockHttpServletRequestBuilder request = post(ROOT + endpoint).secure(true).header("Origin", origin);
            if (current == null) {
                request.contentType("application/json").content(body);
            } else {
                request.cookie(current);
            }
            MockHttpServletResponse response = mvc.perform(request)
                    .andExpect(status().is(endpoint.equals("logout") ? 204 : 200))
                    .andExpect(header().string("Cache-Control", "no-store"))
                    .andExpect(cookie().secure(COOKIE, true)).andExpect(cookie().httpOnly(COOKIE, true))
                    .andExpect(cookie().path(COOKIE, "/api/v1/auth")).andReturn().getResponse();
            assertTrue(response.getHeader("Set-Cookie").contains("SameSite=Strict"));
            current = response.getCookie(COOKIE);
            assertNotNull(current);
            assertTrue(current.getDomain() == null);
            if (endpoint.equals("logout")) {
                assertEquals(0, current.getMaxAge());
                assertTrue(current.getValue().isEmpty());
            } else {
                assertTrue(current.getMaxAge() > 0);
            }
        }
    }

    @Test
    void rejectsInvalidCredentialsAndOrigins() throws Exception {
        for (String address : List.of(email, "unknown-" + email)) {
            login(address, "wrong-password").andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                    .andExpect(header().doesNotExist("Set-Cookie"));
        }
        login(email, "x".repeat(73)).andExpect(status().isUnauthorized());
        mvc.perform(post(ROOT + "refresh")).andExpect(status().isForbidden());
        mvc.perform(post(ROOT + "refresh").header("Origin", ORIGIN)).andExpect(status().isUnauthorized());
        mvc.perform(post(ROOT + "refresh").header("Origin", ORIGIN).with(r -> {
            r.setRemoteAddr("192.0.2.5"); return r;
        })).andExpect(status().isForbidden());
        Cookie cookie = start();
        mvc.perform(post(ROOT + "refresh").header("Origin", "https://example.invalid").cookie(cookie))
                .andExpect(status().isForbidden());
        mvc.perform(post(ROOT + "refresh").secure(true).header("Origin", "https://localhost:5173").cookie(cookie))
                .andExpect(status().isOk()).andExpect(cookie().secure(COOKIE, true));
    }
}
