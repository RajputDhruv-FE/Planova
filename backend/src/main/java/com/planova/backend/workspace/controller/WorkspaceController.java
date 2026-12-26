package com.planova.backend.workspace.controller;

import com.planova.backend.auth.security.BearerAuthentication;
import com.planova.backend.auth.security.VerifiedUser;
import com.planova.backend.workspace.dto.request.CreateWorkspace;
import com.planova.backend.workspace.dto.request.RenameWorkspace;
import com.planova.backend.workspace.dto.request.WorkspaceVersion;
import com.planova.backend.workspace.dto.request.ChangeRole;
import com.planova.backend.workspace.dto.response.WorkspaceResponse;
import com.planova.backend.workspace.dto.response.MemberResponse;
import com.planova.backend.workspace.dto.response.PageResponse;
import com.planova.backend.workspace.service.WorkspaceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;

@RestController
@RequestMapping("/api/v1/workspaces")
public class WorkspaceController {
    private static final String SUBJECT = "workspaceSubject";
    private final BearerAuthentication authentication;
    private final WorkspaceService service;

    @Autowired
    public WorkspaceController(BearerAuthentication authentication, WorkspaceService service) {
        this.authentication = authentication;
        this.service = service;
    }

    @ModelAttribute
    public void authenticate(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        request.setAttribute(SUBJECT, authentication.authenticate(request));
    }

    @GetMapping("")
    public PageResponse<WorkspaceResponse> list(@RequestAttribute(SUBJECT) VerifiedUser actor,
            @RequestParam(defaultValue = "false") boolean archived, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(actor, archived, page, size);
    }

    @PostMapping("")
    @ResponseStatus(HttpStatus.CREATED)
    public WorkspaceResponse create(@RequestAttribute(SUBJECT) VerifiedUser actor, @RequestBody CreateWorkspace body) {
        return service.create(actor, text(body.getName()));
    }

    @GetMapping("/{w}")
    public WorkspaceResponse get(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long w) {
        return service.get(actor, w);
    }

    @PatchMapping("/{w}")
    public WorkspaceResponse rename(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long w,
            @RequestBody RenameWorkspace body) {
        return service.rename(actor, w, text(body.getName()), version(body.getVersion()));
    }

    @PostMapping("/{w}/archive")
    public WorkspaceResponse archive(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long w,
            @RequestBody WorkspaceVersion body) {
        return service.archive(actor, w, true, version(body.getVersion()));
    }

    @PostMapping("/{w}/restore")
    public WorkspaceResponse restore(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long w,
            @RequestBody WorkspaceVersion body) {
        return service.archive(actor, w, false, version(body.getVersion()));
    }

    @GetMapping("/{w}/members")
    public PageResponse<MemberResponse> members(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long w,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.members(actor, w, page, size);
    }

    @PatchMapping("/{w}/members/{u}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void role(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long w, @PathVariable long u,
            @RequestBody ChangeRole body) {
        service.changeRole(actor, w, u, text(body.getRole()), version(body.getVersion()));
    }

    @DeleteMapping("/{w}/members/{u}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long w, @PathVariable long u,
            @RequestParam long version) {
        service.remove(actor, w, u, version);
    }

    private String text(JsonNode value) {
        return value != null && value.isString() ? value.stringValue() : null;
    }

    private long version(JsonNode value) {
        return value != null && value.isIntegralNumber() && value.canConvertToLong() ? value.longValue() : -1;
    }
}
