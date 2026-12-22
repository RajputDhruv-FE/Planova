package com.planova.backend.auth;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RegistrationTest {
    private final JdbcClient jdbc;
    private MockMvc mvc;
    private final String email = UUID.randomUUID() + "@example.invalid";

    @Autowired
    RegistrationTest(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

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
        MockHttpServletResponse response = send(body(email.toUpperCase(Locale.ROOT), password))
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
        MockHttpServletResponse response = send(body(email, secret)).andExpect(status().is(422))
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.fieldErrors.password").exists())
                .andExpect(jsonPath("$.traceId").exists()).andReturn().getResponse();
        assertFalse(response.getContentAsString(StandardCharsets.UTF_8).contains(secret));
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
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void competingRegistrationsCreateOneAccount() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Callable<Integer> register = () -> {
                start.await();
                return send(body(email, "12345678")).andReturn().getResponse().getStatus();
            };
            Future<Integer> first = executor.submit(register);
            Future<Integer> second = executor.submit(register);
            start.countDown();
            assertEquals(List.of(201, 409),
                    java.util.stream.Stream.of(first.get(), second.get()).sorted().toList());
            assertEquals(1, jdbc.sql("SELECT count(*) FROM users WHERE email = ?")
                    .param(email).query(Integer.class).single());
        } finally {
            jdbc.sql("DELETE FROM users WHERE email = ?").param(email).update();
        }
    }

    @Test
    void enforcesUnicodeNameBoundariesAndRejectsNonTextCredentials() throws Exception {
        String sample = body(email, "12345678");
        String pair = "😀".repeat(2);
        send(sample.replace(" Ada ", "😀")).andExpect(status().is(422));
        send(sample.replace(" Ada ", "x".repeat(101))).andExpect(status().is(422));
        send(sample.replace(" Ada ", "\\u0000abc")).andExpect(status().is(422));
        send(sample.replace("\"12345678\"", "12345678")).andExpect(status().is(422));
        send(sample.replace(" Ada ", pair.repeat(50))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(pair.repeat(50)));
    }

    @Test
    void malformed() throws Exception {
        send("{").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }
}
