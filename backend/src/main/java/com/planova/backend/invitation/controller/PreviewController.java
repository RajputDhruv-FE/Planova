package com.planova.backend.invitation.controller;

import com.planova.backend.invitation.dto.request.LinkInput;
import com.planova.backend.invitation.dto.response.Preview;
import com.planova.backend.invitation.security.PreviewLimiter;
import com.planova.backend.invitation.service.InvitationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
public class PreviewController {
    private final InvitationService service;
    private final PreviewLimiter limiter;

    @Autowired
    public PreviewController(InvitationService service, PreviewLimiter limiter) {
        this.service = service;
        this.limiter = limiter;
    }

    @ModelAttribute
    public void throttle(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        limiter.check(request.getRemoteAddr());
    }

    @PostMapping("/api/v1/invites/preview")
    public Preview preview(@RequestBody LinkInput input) {
        JsonNode value = input.getToken();
        return service.preview(value != null && value.isString() ? value.stringValue() : null);
    }
}
