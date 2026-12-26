package com.planova.backend.workspace.service;

import com.planova.backend.auth.security.VerifiedUser;
import com.planova.backend.workspace.dto.response.MemberResponse;
import com.planova.backend.workspace.dto.response.PageResponse;
import com.planova.backend.workspace.dto.response.WorkspaceResponse;

public interface WorkspaceService {
    PageResponse<WorkspaceResponse> list(VerifiedUser actor, boolean archived, int page, int size);

    WorkspaceResponse create(VerifiedUser actor, String name);

    WorkspaceResponse get(VerifiedUser actor, long id);

    WorkspaceResponse rename(VerifiedUser actor, long id, String name, long version);

    WorkspaceResponse archive(VerifiedUser actor, long id, boolean archived, long version);

    PageResponse<MemberResponse> members(VerifiedUser actor, long id, int page, int size);

    void changeRole(VerifiedUser actor, long id, long userId, String role, long version);

    void remove(VerifiedUser actor, long id, long userId, long version);
}
