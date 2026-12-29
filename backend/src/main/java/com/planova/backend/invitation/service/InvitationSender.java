package com.planova.backend.invitation.service;

import com.planova.backend.email.EmailMessage;

@FunctionalInterface
public interface InvitationSender {
    void send(EmailMessage message);
}
