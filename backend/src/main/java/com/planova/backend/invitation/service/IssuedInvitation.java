package com.planova.backend.invitation.service;

import com.planova.backend.email.EmailMessage;
import com.planova.backend.invitation.dto.response.PendingInvitation;

public record IssuedInvitation(InvitationScope scope, long id, String digest, EmailMessage message,
                               PendingInvitation pending) {
    @Override
    public String toString() {
        return "IssuedInvitation[redacted]";
    }
}
