package com.planova.backend.auth;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.address=127.0.0.1")
@ActiveProfiles("test")
class PostmanContractTest {
    private static final String ORIGIN = "http://127.0.0.1:18082";
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;

    @Autowired
    PostmanContractTest(JdbcClient jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    // Replay the checked-in request data only. Never execute scripts or use a collection-supplied host.
    @Test
    void replayAgainstLoopback(@LocalServerPort int port) throws Exception {
        Path file = Path.of("docs", "Planova-Auth.postman_collection.json");
        if (!Files.isRegularFile(file)) {
            file = Path.of("..").resolve(file);
        }
        JsonNode collection = mapper.readTree(Files.readString(file));
        String email = UUID.randomUUID() + "@example.invalid";
        String password = UUID.randomUUID().toString();
        String access = "";
        List<Integer> expected = List.of(201, 409, 422, 401, 200, 403, 200, 200, 401, 200,
                200, 409, 422, 204, 401, 401, 200, 204, 401);
        assertEquals(expected.size(), collection.get("item").size());
        try (HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build()) {
            int index = 0;
            for (JsonNode item : collection.get("item")) {
                JsonNode request = item.get("request");
                String url = request.get("url").stringValue();
                assertTrue(url.startsWith("{{baseUrl}}/api/v1/auth/"));
                URI uri = URI.create("http://127.0.0.1:" + port + url.substring("{{baseUrl}}".length()));
                HttpRequest.Builder builder = HttpRequest.newBuilder(uri);
                for (JsonNode header : request.get("header")) {
                    builder.header(header.get("key").stringValue(), header.get("value").stringValue()
                            .replace("{{baseUrl}}", ORIGIN).replace("{{accessToken}}", access));
                }
                String body = request.has("body") ? request.get("body").get("raw").stringValue()
                        .replace("{{email}}", email).replace("{{demoPassword}}", password) : "";
                builder.method(request.get("method").stringValue(), HttpRequest.BodyPublishers.ofString(body));
                HttpResponse<String> result = client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
                assertEquals(expected.get(index++), result.statusCode(), item.get("name").stringValue());
                if (result.statusCode() == 204) {
                    assertTrue(result.body().isEmpty());
                    access = "";
                } else {
                    JsonNode response = mapper.readTree(result.body());
                    if (response.has("accessToken")) {
                        access = response.get("accessToken").stringValue();
                    }
                }
            }
        } finally {
            jdbc.sql("DELETE FROM refresh_sessions WHERE user_id IN (SELECT id FROM users WHERE email = ?)")
                    .param(email).update();
            jdbc.sql("DELETE FROM users WHERE email = ?").param(email).update();
        }
    }
}
