package com.planova.backend.project.service;

import com.planova.backend.auth.security.VerifiedUser;
import com.planova.backend.project.dto.request.ProjectInput;
import com.planova.backend.project.dto.response.ProjectResponse;
import com.planova.backend.workspace.dto.response.MemberResponse;
import com.planova.backend.workspace.dto.response.PageResponse;

public interface ProjectService {
    PageResponse<ProjectResponse> list(VerifiedUser actor, long workspace, String search,
            boolean archived, int page, int size);

    ProjectResponse create(VerifiedUser actor, long workspace, ProjectInput input);

    ProjectResponse get(VerifiedUser actor, long id);

    ProjectResponse edit(VerifiedUser actor, long id, ProjectInput input, long version);

    ProjectResponse archive(VerifiedUser actor, long id, boolean archive, long version);

    PageResponse<MemberResponse> members(VerifiedUser actor, long id, int page, int size);

    void changeRole(VerifiedUser actor, long id, long target, String role, long version);

    void remove(VerifiedUser actor, long id, long target, long version);
}
