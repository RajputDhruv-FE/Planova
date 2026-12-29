package com.planova.backend.invitation.service;

import com.planova.backend.auth.security.VerifiedUser;
import com.planova.backend.workspace.dto.response.PageResponse;
import com.planova.backend.invitation.dto.response.PendingInvitation;
import com.planova.backend.invitation.dto.response.Accepted;
import com.planova.backend.invitation.dto.response.Preview;

public interface InvitationService {
    PendingInvitation create(VerifiedUser actor, long workspaceId, String email, String role);

    PendingInvitation resend(VerifiedUser actor, long workspaceId, long id, long version);

    PageResponse<PendingInvitation> list(VerifiedUser actor, long workspaceId, int page, int size);

    void revoke(VerifiedUser actor, long workspaceId, long id, long version);

    Preview preview(String token);

    Accepted accept(VerifiedUser actor, String token);
}
