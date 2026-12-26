package com.planova.backend.auth.controller;

import com.planova.backend.auth.dto.request.ChangePasswordRequest;
import com.planova.backend.auth.dto.request.UpdateProfileRequest;
import com.planova.backend.auth.dto.response.UserProfileResponse;
import com.planova.backend.auth.security.BearerAuthentication;
import com.planova.backend.auth.security.VerifiedUser;
import com.planova.backend.auth.service.ProfileService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class ProfileController {
    private static final String SUBJECT = "authenticatedUser";
    private final BearerAuthentication authentication;
    private final ProfileService profiles;

    @Autowired
    public ProfileController(BearerAuthentication authentication, ProfileService profiles) {
        this.authentication = authentication;
        this.profiles = profiles;
    }

    // Keep authentication before body binding, including malformed requests.
    @ModelAttribute
    public void authenticate(HttpServletRequest request) {
        request.setAttribute(SUBJECT, authentication.authenticate(request));
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> me(@RequestAttribute(SUBJECT) VerifiedUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(profiles.find(user));
    }

    @PatchMapping(path = "/me", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UserProfileResponse> rename(@RequestAttribute(SUBJECT) VerifiedUser user,
                                                       @RequestBody UpdateProfileRequest body) {
        UserProfileResponse updated = profiles.rename(user, RequestFields.text(body.getName()),
                RequestFields.version(body.getVersion()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(updated);
    }

    @PostMapping(path = "/change-password", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> change(@RequestAttribute(SUBJECT) VerifiedUser user,
                                       @RequestBody ChangePasswordRequest body, HttpServletRequest request) {
        profiles.changePassword(user, RequestFields.text(body.getCurrentPassword()),
                RequestFields.text(body.getNewPassword()));
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, RefreshCookie.expire(request)).build();
    }
}
