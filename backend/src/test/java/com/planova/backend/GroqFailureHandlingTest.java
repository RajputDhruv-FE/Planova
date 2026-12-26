package com.planova.backend;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test")
@Execution(ExecutionMode.SAME_THREAD)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class GroqFailureHandlingTest {
    private static final String MODEL = "openai/gpt-oss-120b";
    private static final String PATH = "/openai/v1/chat/completions";
    private static final String KEY = "mock-api-key";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final BlockingQueue<Reply> replies = new LinkedBlockingQueue<>();
    private static final CopyOnWriteArrayList<Captured> requests = new CopyOnWriteArrayList<>();
    private static final AtomicInteger unexpected = new AtomicInteger();
    private static final ExecutorService workers = Executors.newCachedThreadPool();
    private static final HttpServer server = startServer();

    @Autowired private ChatModel chatModel;

    record Reply(int status, String body, long delayMillis) {}
    record Captured(String method, String path, String authorization, String body) {}
    record Task(String title, String description, int estimatedDurationDays) {}
    record Plan(String projectName, List<Task> tasks) {}

    private static final String SCHEMA = """
        {"type":"object","additionalProperties":false,
         "required":["projectName","tasks"],"properties":{
           "projectName":{"type":"string"},"tasks":{"type":"array","items":{
             "type":"object","additionalProperties":false,
             "required":["title","description","estimatedDurationDays"],
             "properties":{"title":{"type":"string"},"description":{"type":"string"},
               "estimatedDurationDays":{"type":"integer"}}}}}}
        """;
    private static final String VALID_PLAN = """
        {"projectName":"Library","tasks":[
          {"title":"Design","description":"Design schema","estimatedDurationDays":2},
          {"title":"Build","description":"Build API","estimatedDurationDays":3},
          {"title":"Test","description":"Test API","estimatedDurationDays":1}]}
        """;

    private static HttpServer startServer() {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            s.createContext("/", GroqFailureHandlingTest::handle);
            s.setExecutor(workers);
            s.start();
            return s;
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    @DynamicPropertySource
    static void configureMockProvider(DynamicPropertyRegistry registry) {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/openai/v1";
        // Preserve the initialization settings already verified on this installation.
        for (String prefix : List.of("spring.ai.openai", "spring.ai.openai.chat")) {
            registry.add(prefix + ".base-url", () -> url);
            registry.add(prefix + ".api-key", () -> KEY);
        }
        registry.add("spring.ai.openai.chat.options.model", () -> MODEL);
        registry.add("spring.ai.openai.chat.max-retries", () -> 0);
        registry.add("spring.ai.openai.chat.options.max-retries", () -> 0);
        registry.add("spring.ai.openai.chat.timeout", () -> "2s");
        registry.add("spring.ai.openai.chat.options.timeout", () -> "2s");
    }

    @BeforeEach void reset() { replies.clear(); requests.clear(); unexpected.set(0); }
    @AfterEach void verifyMock() {
        assertEquals(0, unexpected.get(), "Unexpected request or exhausted response queue");
        assertTrue(replies.isEmpty(), "Not all scripted responses were consumed");
        for (Captured r : requests) {
            assertEquals("POST", r.method());
            assertEquals(PATH, r.path());
            assertEquals("Bearer " + KEY, r.authorization());
            assertEquals(MODEL, JSON.readTree(r.body()).path("model").asText());
        }
    }
    @AfterAll static void stop() { server.stop(0); workers.shutdownNow(); }

    private static void handle(HttpExchange x) throws IOException {
        try {
            requests.add(new Captured(x.getRequestMethod(), x.getRequestURI().getPath(),
                    x.getRequestHeaders().getFirst("Authorization"),
                    new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            Reply r = replies.poll();
            if (r == null || !PATH.equals(x.getRequestURI().getPath()) || !"POST".equals(x.getRequestMethod())) {
                unexpected.incrementAndGet();
                x.sendResponseHeaders(404, -1);
                return;
            }
            if (r.delayMillis() > 0) {
                try { Thread.sleep(r.delayMillis()); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
            }
            byte[] bytes = r.body().getBytes(StandardCharsets.UTF_8);
            x.getResponseHeaders().set("Content-Type", "application/json");
            if (r.status() == 429) x.getResponseHeaders().set("Retry-After", "1");
            x.sendResponseHeaders(r.status(), bytes.length);
            x.getResponseBody().write(bytes);
        } catch (IOException e) {
            // A timed-out client may close the socket before the delayed reply.
        } finally { x.close(); }
    }

    private static Reply error(int status) {
        return new Reply(status, """
            {"error":{"message":"mock HTTP %d","type":"mock_error","code":"mock_error"}}
            """.formatted(status), 0);
    }
    private static Reply success(String content) {
        String body = """
            {"id":"chatcmpl-test","object":"chat.completion","created":1,
             "model":"%s","choices":[{"index":0,"message":{"role":"assistant","content":%s},
             "finish_reason":"stop"}],"usage":{"prompt_tokens":253,"completion_tokens":544,"total_tokens":797}}
            """.formatted(MODEL, JSON.writeValueAsString(content));
        return new Reply(200, body, 0);
    }
    private Prompt prompt(boolean strict) {
        var builder = OpenAiChatOptions.builder().model(MODEL)
                .maxRetries(0).timeout(Duration.ofSeconds(2));
        if (strict) {
            var format = new OpenAiChatModel.ResponseFormat();
            format.setType(OpenAiChatModel.ResponseFormat.Type.JSON_SCHEMA);
            format.setJsonSchema(SCHEMA);
            format.setStrict(true);
            builder.responseFormat(format);
        }
        return new Prompt("Generate exactly three project tasks.", builder.build());
    }
    private ChatResponse call(boolean strict) { return chatModel.call(prompt(strict)); }
    private String text(ChatResponse response) { return response.getResult().getOutput().getText(); }
    private void count(int n) { assertEquals(n, requests.size(), "HTTP request count"); }
    private static boolean hasStatus(Throwable e, int status) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t.getClass().getName().startsWith("com.openai.errors.") &&
                    t.getMessage() != null && t.getMessage().startsWith(status + ":")) return true;
        }
        return false;
    }
    private void verifyError(int status) {
        replies.add(error(status));
        RuntimeException e = assertThrows(RuntimeException.class, () -> call(false));
        assertTrue(hasStatus(e, status), () -> "Expected SDK HTTP " + status + ", got " + e);
        count(1);
    }

    @Test void http400() { verifyError(400); }
    @Test void http401() { verifyError(401); }
    @Test void http403() { verifyError(403); }
    @Test void http404() { verifyError(404); }
    @Test void http422() { verifyError(422); }
    @Test void http429() { verifyError(429); }
    @Test void http500() { verifyError(500); }
    @Test void http502() { verifyError(502); }
    @Test void http503() { verifyError(503); }
    @Test void http504() { verifyError(504); }

    @Test void successAndUsage() {
        replies.add(success("Mock project description"));
        ChatResponse response = call(false);
        assertEquals("Mock project description", text(response));
        var usage = response.getMetadata().getUsage();
        assertEquals(253, usage.getPromptTokens().intValue());
        assertEquals(544, usage.getCompletionTokens().intValue());
        assertEquals(797, usage.getTotalTokens().intValue());
        count(1);
    }
    @Test void strictSchemaOnWireAndValidPlan() {
        replies.add(success(VALID_PLAN));
        assertEquals(3, validate(text(call(true))).tasks().size());
        count(1);
        var format = JSON.readTree(requests.getFirst().body()).path("response_format");
        assertEquals("json_schema", format.path("type").asText());
        var schema = format.path("json_schema");
        assertTrue(schema.path("strict").asBoolean());
        assertEquals(JSON.readTree(SCHEMA), schema.path("schema"));
    }

    // Reference validation contract, not yet the production Planova validator.
    private static Plan validate(String raw) {
        try {
            var tree = JSON.readTree(raw);
            if (!tree.isObject() || !tree.path("projectName").isTextual() ||
                    tree.path("projectName").asText().isBlank() || !tree.path("tasks").isArray() ||
                    tree.path("tasks").size() != 3) throw new IllegalArgumentException("Invalid plan");
            for (var task : tree.path("tasks")) {
                if (!task.path("title").isTextual() || task.path("title").asText().isBlank() ||
                        !task.path("description").isTextual() || task.path("description").asText().isBlank() ||
                        !task.path("estimatedDurationDays").isIntegralNumber() ||
                        !task.path("estimatedDurationDays").canConvertToInt() ||
                        task.path("estimatedDurationDays").asInt() <= 0)
                    throw new IllegalArgumentException("Invalid task");
            }
            return JSON.readValue(raw, Plan.class);
        } catch (Exception e) { throw new IllegalArgumentException("Invalid AI output", e); }
    }
    private void invalid(String content) {
        replies.add(success(content));
        String raw = text(call(true));
        assertThrows(IllegalArgumentException.class, () -> validate(raw));
        count(1);
    }
    @Test void malformedJson() { invalid("{not-json"); }
    @Test void missingField() { invalid(VALID_PLAN.replace("\"title\":\"Design\",", "")); }
    @Test void negativeDuration() { invalid(VALID_PLAN.replace("Days\":2", "Days\":-2")); }
    @Test void fractionalDuration() { invalid(VALID_PLAN.replace("Days\":2", "Days\":2.5")); }
    @Test void wrongTaskCount() { invalid("{\"projectName\":\"Library\",\"tasks\":[]}"); }

    // Reference retry contract: no sleeping in tests; production backoff is separate.
    private static <T> T retryTransient(Supplier<T> action) {
        for (int attempt = 1; ; attempt++) {
            try { return action.get(); }
            catch (RuntimeException e) {
                if (attempt >= 3 || !(hasStatus(e, 500) || hasStatus(e, 502) ||
                        hasStatus(e, 503) || hasStatus(e, 504))) throw e;
            }
        }
    }
    @Test void retryRecovers() {
        replies.add(error(503)); replies.add(error(500)); replies.add(success("Recovered"));
        assertEquals("Recovered", text(retryTransient(() -> call(false))));
        count(3);
    }
    @Test void retryStopsAtThreeAttempts() {
        for (int i = 0; i < 3; i++) replies.add(error(503));
        var e = assertThrows(RuntimeException.class, () -> retryTransient(() -> call(false)));
        assertTrue(hasStatus(e, 503)); count(3);
    }
    @Test void retryDoesNotRetryRateLimit() {
        replies.add(error(429));
        var e = assertThrows(RuntimeException.class, () -> retryTransient(() -> call(false)));
        assertTrue(hasStatus(e, 429)); count(1);
    }
    @Test void retryDoesNotRetryAuthentication() {
        replies.add(error(401));
        var e = assertThrows(RuntimeException.class, () -> retryTransient(() -> call(false)));
        assertTrue(hasStatus(e, 401)); count(1);
    }
    @Test void requestTimeout() {
        Reply r = success("Too late");
        replies.add(new Reply(r.status(), r.body(), 8000));
        RuntimeException e = assertTimeoutPreemptively(Duration.ofSeconds(6),
                () -> assertThrows(RuntimeException.class, () -> call(false)));
        boolean timeout = false;
        for (Throwable t = e; t != null; t = t.getCause()) {
            String name = t.getClass().getSimpleName().toLowerCase(java.util.Locale.ROOT);
            String message = String.valueOf(t.getMessage()).toLowerCase(java.util.Locale.ROOT);
            if (name.contains("timeout") || message.contains("timed out") || message.contains("timeout")) timeout = true;
        }
        assertTrue(timeout, () -> "Expected timeout, got " + e);
        count(1);
    }
}
