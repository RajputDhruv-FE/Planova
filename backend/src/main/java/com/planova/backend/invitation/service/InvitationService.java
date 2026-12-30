package com.planova.backend.invitation.service;

import com.planova.backend.auth.security.VerifiedUser;
import com.planova.backend.workspace.dto.response.PageResponse;
import com.planova.backend.invitation.dto.response.PendingInvitation;
import com.planova.backend.invitation.dto.response.Accepted;
import com.planova.backend.invitation.dto.response.Preview;

public interface InvitationService {
    PendingInvitation create(VerifiedUser actor, InvitationScope scope, String email, String role);

    PendingInvitation resend(VerifiedUser actor, InvitationScope scope, long id, long version);

    PageResponse<PendingInvitation> list(VerifiedUser actor, InvitationScope scope, int page, int size);

    void revoke(VerifiedUser actor, InvitationScope scope, long id, long version);

    Preview preview(String token);

    Accepted accept(VerifiedUser actor, String token);
}
