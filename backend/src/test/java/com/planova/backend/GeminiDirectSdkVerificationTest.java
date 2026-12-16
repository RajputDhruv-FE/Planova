package com.planova.backend;

import com.google.genai.Client;
import com.planova.backend.ai.embedding.GeminiEmbeddingProvider;
import com.google.genai.errors.ApiException;
import com.google.genai.types.*;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import tools.jackson.databind.ObjectMapper;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class GeminiDirectSdkVerificationTest {
    static final String MODEL = "gemini-embedding-001";
    static final int DIM = 768;
    static final String DOC = "RETRIEVAL_DOCUMENT", QUERY = "RETRIEVAL_QUERY";
    static final String GOOD = "{\"embeddings\":[{\"values\":[" + String.join(",", Collections.nCopies(DIM,"0.1")) + "]}]}";
    final AtomicInteger calls = new AtomicInteger();
    final AtomicReference<String> body = new AtomicReference<>();
    final AtomicReference<String> path = new AtomicReference<>();
    final AtomicReference<String> key = new AtomicReference<>();
    final ObjectMapper mapper = new ObjectMapper();
    HttpServer server;
    volatile int status = 200, failFirst = 0, delayMs = 0;
    volatile String response = GOOD;

    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            int n = calls.incrementAndGet();
            try {
                body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                path.set(exchange.getRequestURI().getPath());
                key.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
                if (delayMs > 0) Thread.sleep(delayMs);
                int code = n <= failFirst ? 503 : status;
                String payload = code == 200 ? response : "{\"error\":{\"code\":" + code + ",\"message\":\"Synthetic failure\",\"status\":\"UNKNOWN\"}}";
                byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(code, bytes.length);
                exchange.getResponseBody().write(bytes);
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            finally { exchange.close(); }
        });
        server.start();
    }
    @AfterEach void stop() { if (server != null) server.stop(0); }

    Client client(String apiKey, String base, int timeout) {
        var http = HttpOptions.builder().apiVersion("v1beta").timeout(timeout)
                .retryOptions(HttpRetryOptions.builder().attempts(1).build());
        if (base != null) http.baseUrl(base);
        return Client.builder().apiKey(apiKey).vertexAI(false).httpOptions(http.build()).build();
    }
    Client mock(int timeout) { return client("mock-key", "http://127.0.0.1:" + server.getAddress().getPort(), timeout); }

    float[] embed(Client c, String text, String task) {
        var provider = new GeminiEmbeddingProvider(c, MODEL, DIM, 0);
        if (DOC.equals(task)) return provider.embedDocument(text);
        if (QUERY.equals(task)) return provider.embedQuery(text);
        throw new IllegalArgumentException("Invalid task");
    }
    static float[] validate(List<Float> values) {
        return GeminiEmbeddingProvider.validate(values, DIM);
    }
    @ParameterizedTest @ValueSource(strings={DOC,QUERY})
    void wireConfiguration(String task) throws Exception {
        try (Client c = mock(5000)) { assertEquals(DIM, embed(c,"Synthetic text",task).length); }
        assertEquals(1,calls.get());
        assertEquals("mock-key",key.get());
        assertTrue(path.get().endsWith("/models/"+MODEL+":batchEmbedContents"),path.get());
        var requests = mapper.readTree(body.get()).path("requests");
        assertEquals(1,requests.size());
        assertEquals(task,requests.get(0).path("taskType").asText());
        assertEquals(DIM,requests.get(0).path("outputDimensionality").asInt());
        assertEquals("Synthetic text",requests.get(0).path("content").path("parts").get(0).path("text").asText());
    }
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings={" ","\t\n"})
    void rejectsBlank(String text) {
        try (Client c=mock(5000)) { assertThrows(IllegalArgumentException.class,()->embed(c,text,DOC)); }
        assertEquals(0,calls.get());
    }
    @ParameterizedTest @ValueSource(ints={400,401,403,404,429,500,502,503,504})
    void statusAndAttemptLimit(int code) {
        status=code;
        try (Client c=mock(5000)) {
            assertEquals(code,assertThrows(ApiException.class,()->embed(c,"test",DOC)).code());
        }
        assertEquals(code>=500?3:1,calls.get());
    }
    @Test void recoversAfterTwoFailures() {
        failFirst=2;
        try (Client c=mock(5000)) { assertEquals(DIM,embed(c,"test",DOC).length); }
        assertEquals(3,calls.get());
    }
    @ParameterizedTest @ValueSource(strings={"{}","{\"embeddings\":[]}","{\"embeddings\":[{}]}","{\"embeddings\":[{\"values\":[1,2]}]}","not json"})
    void rejectsInvalidResponse(String payload) {
        response=payload;
        try (Client c=mock(5000)) { assertThrows(RuntimeException.class,()->embed(c,"test",DOC)); }
        assertEquals(1,calls.get());
    }
    @Test void rejectsZeroVector() {
        response=GOOD.replace("0.1","0.0");
        try (Client c=mock(5000)) { assertThrows(IllegalStateException.class,()->embed(c,"test",DOC)); }
        assertEquals(1,calls.get());
    }
    @Test void rejectsNonFiniteComponents() {
        for(float v:new float[]{Float.NaN,Float.POSITIVE_INFINITY,Float.NEGATIVE_INFINITY}) {
            var values=new ArrayList<>(Collections.nCopies(DIM,0.1f)); values.set(0,v);
            assertThrows(IllegalStateException.class,()->validate(values));
        }
    }
    @Test void timeoutDoesNotRetry() {
        delayMs=3000;
        try (Client c=mock(500)) {
            assertTimeoutPreemptively(Duration.ofSeconds(2),()->assertThrows(RuntimeException.class,()->embed(c,"test",DOC)));
        }
        assertEquals(1,calls.get());
    }
    @Test @EnabledIfEnvironmentVariable(named="RUN_GEMINI_TESTS",matches="true")
    void liveSemanticRetrieval() {
        String apiKey=System.getenv("GEMINI_API_KEY");
        assertTrue(apiKey!=null&&!apiKey.isBlank(),"Missing Gemini key");
        try(Client c=client(apiKey.trim(),null,60000)) {
            float[] a=embed(c,"User authentication requires JWT tokens, password hashing and secure login.",DOC);
            float[] b=embed(c,"Users sign in securely using hashed passwords and JSON Web Tokens.",DOC);
            float[] unrelated=embed(c,"Bananas and mangoes are tropical fruits grown in warm climates.",DOC);
            float[] q=embed(c,"What are the login and authentication security requirements?",QUERY);
            assertTrue(cos(a,q)>cos(unrelated,q)); assertTrue(cos(b,q)>cos(unrelated,q));
            System.out.printf("Cosine: related1=%.6f related2=%.6f unrelated=%.6f%n",cos(a,q),cos(b,q),cos(unrelated,q));
        }
    }
    static double cos(float[] a,float[] b) {
        double dot=0,x=0,y=0;
        for(int i=0;i<DIM;i++){dot+=(double)a[i]*b[i];x+=(double)a[i]*a[i];y+=(double)b[i]*b[i];}
        return dot/Math.sqrt(x*y);
    }
}
