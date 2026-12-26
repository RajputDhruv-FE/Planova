package com.planova.backend.auth.controller;

import com.planova.backend.auth.dto.request.GoogleLoginRequest;
import com.planova.backend.auth.dto.response.AuthenticationResponse;
import com.planova.backend.auth.dto.response.GoogleChallengeResponse;
import com.planova.backend.auth.security.GoogleChallengeStore;
import com.planova.backend.auth.security.GoogleChallengeStore.Challenge;
import com.planova.backend.auth.security.GoogleTokenVerifier;
import com.planova.backend.auth.security.LoginRateLimiter;
import com.planova.backend.auth.security.OriginPolicy;
import com.planova.backend.auth.security.VerifiedIdentity;
import com.planova.backend.auth.service.ExternalIdentityService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth/google")
@ConditionalOnProperty(name = "google.auth.enabled", havingValue = "true")
public class GoogleAuthController {
    private final OriginPolicy origins;
    private final LoginRateLimiter limiter;
    private final GoogleChallengeStore challenges;
    private final GoogleTokenVerifier verifier;
    private final ExternalIdentityService identities;

    @Autowired
    public GoogleAuthController(OriginPolicy origins, LoginRateLimiter limiter, GoogleChallengeStore challenges,
                                GoogleTokenVerifier verifier, ExternalIdentityService identities) {
        this.origins = origins;
        this.limiter = limiter;
        this.challenges = challenges;
        this.verifier = verifier;
        this.identities = identities;
    }

    @PostMapping("/challenge")
    public ResponseEntity<GoogleChallengeResponse> challenge(HttpServletRequest request) {
        origins.requireAllowed(request);
        limiter.checkChallenge(request.getRemoteAddr());
        Challenge challenge = challenges.create();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, binding(request, challenge.id(), challenge.binding(),
                        GoogleChallengeStore.TTL_SECONDS))
                .body(new GoogleChallengeResponse(challenge.id(), challenge.nonce(), GoogleChallengeStore.TTL_SECONDS));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AuthenticationResponse> login(@RequestBody GoogleLoginRequest body,
                                                        HttpServletRequest request, HttpServletResponse response) {
        origins.requireAllowed(request);
        limiter.checkGooglePeer(request.getRemoteAddr());
        String id = RequestFields.text(body.getChallengeId());
        String nonce = challenges.consume(id, readBinding(request, id));
        response.addHeader(HttpHeaders.SET_COOKIE, binding(request, id, "", 0));
        VerifiedIdentity verified = verifier.verify(RequestFields.text(body.getIdToken()), nonce);
        return SessionController.respond(identities.authenticate(verified), request);
    }

    // Independent browser cookies avoid overwriting a challenge in a second tab.
    private String binding(HttpServletRequest request, String id, String value, int seconds) {
        return ResponseCookie.from("planova_g_" + id, value).httpOnly(true).secure(request.isSecure())
                .sameSite("Strict").path("/api/v1/auth/google").maxAge(seconds).build().toString();
    }

    private String readBinding(HttpServletRequest request, String id) {
        String value = null;
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (cookie.getName().equals("planova_g_" + id)) {
                    if (value != null) {
                        return null;
                    }
                    value = cookie.getValue();
                }
            }
        }
        return value;
    }
}
