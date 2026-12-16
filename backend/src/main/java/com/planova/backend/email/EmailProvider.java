package com.planova.backend.email;
public interface EmailProvider {
    void send(EmailMessage message);
}
