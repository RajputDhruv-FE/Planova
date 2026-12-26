package com.planova.backend.auth.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;

final class MockGoogle implements AutoCloseable {
    static final String CALLBACK = "http://localhost:8080/login/oauth2/code/google";
    static final String START = "http://localhost:8080/oauth2/authorization/google";
    private final HttpServer server;
    private final RSAKey key;
    private final Map<String, Grant> grants = new ConcurrentHashMap<>();
    final AtomicInteger exchanges = new AtomicInteger();

    private record Grant(String challenge, String token) {
        @Override
        public String toString() {
            return "Grant[redacted]";
        }
    }

    MockGoogle() throws Exception {
        key = new RSAKeyGenerator(2048).keyID("offline").generate();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/keys", exchange -> reply(exchange, 200, "{\"keys\":[" + key.toPublicJWK() + "]}"));
        server.createContext("/token", this::exchange);
        server.start();
    }

    ClientRegistration registration() {
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        return ClientRegistration.withRegistrationId("google").clientId("offline").clientSecret("fixture")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .clientSettings(ClientRegistration.ClientSettings.builder().requireProofKey(true).build())
                .scope("openid", "profile", "email").redirectUri(CALLBACK)
                .authorizationUri(base + "/authorize").tokenUri(base + "/token")
                .issuerUri("https://accounts.google.com").jwkSetUri(base + "/keys")
                .userNameAttributeName("sub").clientName("Google").build();
    }

    static Map<String, String> parameters(String query) {
        Map<String, String> result = new HashMap<>();
        for (String pair : query.split("&")) {
            String[] parts = pair.split("=", 2);
            result.put(parts[0], URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
        }
        return result;
    }

    String grant(Map<String, String> request, String subject, String email, String claim, Object value) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder().subject(subject).issuer("https://accounts.google.com")
                .audience("offline").issueTime(new Date()).expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .claim("nonce", request.get("nonce")).claim("email", email).claim("email_verified", true)
                .claim("name", "Ada").claim(claim, value).build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("offline").build(), claims);
        jwt.sign(new RSASSASigner(key));
        String code = UUID.randomUUID().toString();
        grants.put(code, new Grant(request.get("code_challenge"), "bad_signature".equals(claim)
                ? jwt.serialize() + "AA" : jwt.serialize()));
        return code;
    }

    private void exchange(HttpExchange exchange) throws IOException {
        exchanges.incrementAndGet();
        Map<String, String> body = parameters(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        if ("timeout".equals(body.get("code"))) {
            try {
                Thread.sleep(5500);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
            return;
        }
        Grant grant = grants.remove(body.get("code"));
        String verifier = body.getOrDefault("code_verifier", "");
        String challenge;
        try {
            challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(
                    MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new AssertionError(exception);
        }
        if (grant == null || verifier.length() < 43 || !challenge.equals(grant.challenge())
                || !"POST".equals(exchange.getRequestMethod()) || !"offline".equals(body.get("client_id"))
                || !"fixture".equals(body.get("client_secret")) || !CALLBACK.equals(body.get("redirect_uri"))
                || !"authorization_code".equals(body.get("grant_type"))) {
            reply(exchange, 400, "{\"error\":\"invalid_grant\"}");
            return;
        }
        reply(exchange, 200, """
                {"access_token":"temporary","refresh_token":"discard","token_type":"Bearer",
                 "expires_in":300,"id_token":"%s"}
                """.formatted(grant.token()));
    }

    private void reply(HttpExchange exchange, int status, String body) throws IOException {
        try (exchange) {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
