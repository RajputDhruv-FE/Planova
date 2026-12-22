package com.planova.backend.auth;

import jakarta.servlet.http.Cookie;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.address=127.0.0.1")
@ActiveProfiles("test")
class SessionTest {
    private static final String ROOT = "/api/v1/auth/";
    private static final String ORIGIN = "http://127.0.0.1:18082";
    private static final String COOKIE = "planova_refresh";
    @Autowired JdbcClient jdbc;
    @Autowired RegistrationService registrations;
    @Autowired AccessTokens tokens;
    @Autowired ObjectMapper mapper;
    private MockMvc mvc;
    private final String email = UUID.randomUUID() + "@example.invalid";
    private long user;

    @Test
    void loopbackClientReusesRotatedCookies(@LocalServerPort int port) throws Exception {
        String base = "http://127.0.0.1:" + port + ROOT;
        try (var client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build()) {
            String body = mapper.writeValueAsString(Map.of("email", email, "password", "test-password"));
            var login = HttpRequest.newBuilder(URI.create(base + "login")).header("Origin", ORIGIN)
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
            var rotate = HttpRequest.newBuilder(URI.create(base + "refresh")).header("Origin", ORIGIN)
                    .POST(HttpRequest.BodyPublishers.noBody()).build();
            for (var request : List.of(login, rotate, rotate)) {
                var result = client.send(request, HttpResponse.BodyHandlers.ofString());
                assertEquals(200, result.statusCode());
                String access = mapper.readTree(result.body()).get("accessToken").stringValue();
                var me = HttpRequest.newBuilder(URI.create(base + "me"))
                        .header("Authorization", "Bearer " + access).GET().build();
                var profile = client.send(me, HttpResponse.BodyHandlers.ofString());
                assertEquals(200, profile.statusCode());
                assertEquals(email, mapper.readTree(profile.body()).get("email").stringValue());
            }
        }
    }

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        user = Long.parseLong(registrations.register("Ada", email, "test-password").orElseThrow().id());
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

    private ResultActions refresh(Cookie cookie) throws Exception {
        return mvc.perform(post(ROOT + "refresh").header("Origin", ORIGIN).cookie(cookie));
    }

    private Cookie start() throws Exception {
        var response = login(email.toUpperCase(Locale.ROOT), "test-password")
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.expiresIn").value(900)).andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.length()").value(3)).andReturn().getResponse();
        String access = mapper.readTree(response.getContentAsString()).get("accessToken").stringValue();
        var jwt = tokens.verify(access);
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
                .param(user).query(String.class).single().equals(SessionService.hash(cookie.getValue())));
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
                .orElseThrow().id());
        try {
            mvc.perform(get(ROOT + "me").header("Authorization", auth))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(4))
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
        var gate = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var rotation = pool.submit(() -> {
                gate.await(5, TimeUnit.SECONDS);
                return refresh(cookie).andReturn().getResponse();
            });
            var update = pool.submit(() -> {
                gate.await(5, TimeUnit.SECONDS);
                return change(auth, "test-password", "replacement").andReturn().getResponse().getStatus();
            });
            assertEquals(204, update.get());
            var result = rotation.get();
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
        var gate = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<Integer> attempt = () -> {
                gate.await(5, TimeUnit.SECONDS);
                return refresh(cookie).andReturn().getResponse().getStatus();
            };
            var first = pool.submit(attempt);
            var second = pool.submit(attempt);
            assertEquals(List.of(200, 401), java.util.stream.Stream.of(first.get(), second.get()).sorted().toList());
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
