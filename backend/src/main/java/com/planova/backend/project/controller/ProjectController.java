package com.planova.backend.project.controller;

import com.planova.backend.auth.security.BearerAuthentication;
import com.planova.backend.auth.security.VerifiedUser;
import com.planova.backend.project.dto.request.ProjectInput;
import com.planova.backend.workspace.dto.request.WorkspaceVersion;
import com.planova.backend.workspace.dto.request.ChangeRole;
import com.planova.backend.project.dto.response.ProjectResponse;
import com.planova.backend.workspace.dto.response.MemberResponse;
import com.planova.backend.workspace.dto.response.PageResponse;
import com.planova.backend.project.service.ProjectService;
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
@RequestMapping("/api/v1")
public class ProjectController {
    private static final String SUBJECT = "projectSubject";
    private final BearerAuthentication authentication;
    private final ProjectService service;

    @Autowired
    public ProjectController(BearerAuthentication authentication, ProjectService service) {
        this.authentication = authentication;
        this.service = service;
    }

    @ModelAttribute
    public void authenticate(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        request.setAttribute(SUBJECT, authentication.authenticate(request));
    }

    @GetMapping("/workspaces/{w}/projects")
    public PageResponse<ProjectResponse> list(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long w,
            @RequestParam(defaultValue = "") String search, @RequestParam(defaultValue = "false") boolean archived,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(actor, w, search, archived, page, size);
    }

    @PostMapping("/workspaces/{w}/projects")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectResponse create(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long w,
            @RequestBody ProjectInput body) {
        return service.create(actor, w, body);
    }

    @GetMapping("/projects/{p}")
    public ProjectResponse get(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long p) {
        return service.get(actor, p);
    }

    @PatchMapping("/projects/{p}")
    public ProjectResponse edit(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long p,
            @RequestBody ProjectInput body) {
        return service.edit(actor, p, body, version(body.getVersion()));
    }

    @PostMapping("/projects/{p}/archive")
    public ProjectResponse archive(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long p,
            @RequestBody WorkspaceVersion body) {
        return service.archive(actor, p, true, version(body.getVersion()));
    }

    @PostMapping("/projects/{p}/restore")
    public ProjectResponse restore(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long p,
            @RequestBody WorkspaceVersion body) {
        return service.archive(actor, p, false, version(body.getVersion()));
    }

    @GetMapping("/projects/{p}/members")
    public PageResponse<MemberResponse> members(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long p,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.members(actor, p, page, size);
    }

    @PatchMapping("/projects/{p}/members/{u}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void role(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long p, @PathVariable long u,
            @RequestBody ChangeRole body) {
        service.changeRole(actor, p, u, text(body.getRole()), version(body.getVersion()));
    }

    @DeleteMapping("/projects/{p}/members/{u}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@RequestAttribute(SUBJECT) VerifiedUser actor, @PathVariable long p, @PathVariable long u,
            @RequestParam long version) {
        service.remove(actor, p, u, version);
    }

    private String text(JsonNode value) {
        return value != null && value.isString() ? value.stringValue() : null;
    }

    private long version(JsonNode value) {
        return value != null && value.isIntegralNumber() && value.canConvertToLong() ? value.longValue() : -1;
    }
}
