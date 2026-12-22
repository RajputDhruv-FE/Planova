package com.planova.backend.auth;

import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RegistrationTest {
    @Autowired JdbcClient jdbc;
    private MockMvc mvc;
    private final String email = UUID.randomUUID() + "@example.invalid";

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    private ResultActions send(String json) throws Exception {
        return mvc.perform(post("/api/v1/auth/register").contentType("application/json")
                .characterEncoding("UTF-8").content(json));
    }

    private String body(String address, String password) {
        return """
                {"name":" Ada ","email":"%s","password":"%s"}
                """.formatted(address, password);
    }

    @Test
    void storesOnlyHashAndRejectsCaseVariant() throws Exception {
        String password = "é".repeat(36);
        var response = send(body(email.toUpperCase(java.util.Locale.ROOT), password))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.email").value(email)).andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.version").value(0)).andExpect(jsonPath("$.length()").value(4))
                .andExpect(header().doesNotExist("Set-Cookie")).andReturn().getResponse();
        assertFalse(response.getContentAsString().contains(password));
        send(body(email, "12345678")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_EXISTS"));
        String hash = jdbc.sql("SELECT password_hash FROM users WHERE email = ?")
                .param(email).query(String.class).single();
        assertTrue(hash.startsWith("$2a$12$"));
        assertTrue(new BCryptPasswordEncoder().matches(password, hash));
    }

    @Test
    void rejectsOverlongUtf8AndNeverEchoesSecrets() throws Exception {
        String secret = "é".repeat(36) + "x";
        var response = send(body(email, secret)).andExpect(status().is(422))
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.fieldErrors.password").exists())
                .andExpect(jsonPath("$.traceId").exists()).andReturn().getResponse();
        assertFalse(response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8).contains(secret));
        assertEquals(0, jdbc.sql("SELECT count(*) FROM users WHERE email = ?")
                .param(email).query(Integer.class).single());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\":\"a\",\"email\":\"invalid\",\"password\":\"1234567\"}",
            "{\"name\":null,\"email\":true,\"password\":12345678}"})
    void invalidFields(String json) throws Exception {
        send(json).andExpect(status().is(422)).andExpect(jsonPath("$.fieldErrors.length()").value(3));
    }

    @Test
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void competingRegistrationsCreateOneAccount() throws Exception {
        var start = new java.util.concurrent.CountDownLatch(1);
        try (var executor = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<Integer> register = () -> {
                start.await();
                return send(body(email, "12345678")).andReturn().getResponse().getStatus();
            };
            var first = executor.submit(register);
            var second = executor.submit(register);
            start.countDown();
            assertEquals(java.util.List.of(201, 409),
                    java.util.stream.Stream.of(first.get(), second.get()).sorted().toList());
            assertEquals(1, jdbc.sql("SELECT count(*) FROM users WHERE email = ?")
                    .param(email).query(Integer.class).single());
        } finally {
            jdbc.sql("DELETE FROM users WHERE email = ?").param(email).update();
        }
    }

    @Test
    void malformed() throws Exception {
        send("{").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }
}
