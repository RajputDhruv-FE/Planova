package com.planova.backend.invitation.config;

import com.planova.backend.invitation.service.InvitationSender;
import com.planova.backend.email.EmailProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
public class InvitationConfiguration {
    @Bean
    @Profile({"local", "dev"})
    InvitationSender invitationSender(EmailProvider provider) {
        return provider::send;
    }

    @Bean
    @Profile("test")
    InvitationSender offlineInvitationSender() {
        return message -> {
            throw new IllegalStateException("External delivery disabled in tests");
        };
    }
}
