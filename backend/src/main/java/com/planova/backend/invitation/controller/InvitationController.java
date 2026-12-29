package com.planova.backend.invitation.controller;

import com.planova.backend.auth.security.BearerAuthentication;
import com.planova.backend.auth.security.VerifiedUser;
import com.planova.backend.invitation.service.InvitationService;
import com.planova.backend.invitation.dto.request.CreateInvitation;
import com.planova.backend.invitation.dto.request.InvitationVersion;
import com.planova.backend.invitation.dto.request.LinkInput;
import com.planova.backend.invitation.dto.response.Accepted;
import com.planova.backend.invitation.dto.response.PendingInvitation;
import com.planova.backend.workspace.dto.response.PageResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ModelAttribute;

@RestController
@RequestMapping("/api/v1")
public class InvitationController {
    private static final String SUBJECT = "invitationSubject";
    private final BearerAuthentication authentication;
    private final InvitationService service;

    @Autowired
    public InvitationController(BearerAuthentication authentication, InvitationService service) {
        this.authentication = authentication;
        this.service = service;
    }

    @ModelAttribute
    public void authenticate(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        request.setAttribute(SUBJECT, authentication.authenticate(request));
    }

    @PostMapping("/workspaces/{w}/invites")
    @ResponseStatus(HttpStatus.CREATED)
    public PendingInvitation create(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long w,
            @RequestBody CreateInvitation body) {
        return service.create(actor, w, text(body.getEmail()), text(body.getRole()));
    }

    @GetMapping("/workspaces/{w}/invites")
    public PageResponse<PendingInvitation> list(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long w,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.list(actor, w, page, size);
    }

    @PostMapping("/workspaces/{w}/invites/{id}/resend")
    public PendingInvitation resend(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long w,
            @PathVariable long id, @RequestBody InvitationVersion body) {
        JsonNode version = body.getVersion();
        long value = version != null && version.isIntegralNumber() && version.canConvertToLong()
                ? version.longValue() : -1;
        return service.resend(actor, w, id, value);
    }

    @DeleteMapping("/workspaces/{w}/invites/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long w, @PathVariable long id,
            @RequestParam long version) {
        service.revoke(actor, w, id, version);
    }

    @PostMapping("/invites/accept")
    public Accepted accept(@RequestAttribute(SUBJECT) VerifiedUser actor, @RequestBody LinkInput input) {
        return service.accept(actor, text(input.getToken()));
    }

    private String text(JsonNode value) {
        return value != null && value.isString() ? value.stringValue() : null;
    }
}
