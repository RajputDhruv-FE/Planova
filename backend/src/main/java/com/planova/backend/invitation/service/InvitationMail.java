package com.planova.backend.invitation.service;

import com.planova.backend.email.EmailMessage;
import java.net.URI;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

@Component
public final class InvitationMail {
    private final String prefix;

    @Autowired
    public InvitationMail(@Value("${APP_FRONTEND_URL:http://localhost:5173}") String origin) {
        URI uri = URI.create(origin);
        boolean local = "http".equals(uri.getScheme()) && uri.getHost() != null
                && Set.of("localhost", "127.0.0.1").contains(uri.getHost());
        if (uri.getHost() == null || (!local && !"https".equals(uri.getScheme()))
                || uri.getRawUserInfo() != null || uri.getRawFragment() != null || uri.getRawQuery() != null
                || !Set.of("", "/").contains(uri.getPath()) || uri.getPort() > 65535 || uri.getPort() == 0) {
            throw new IllegalArgumentException("Invalid invitation origin");
        }
        prefix = uri.getScheme() + "://" + uri.getRawAuthority() + "/invite#token=";
    }

    public EmailMessage render(String recipient, String workspace, String role, String token) {
        return render(recipient, workspace, role, token, false);
    }

    public EmailMessage render(String recipient, String workspace, String role, String token, boolean project) {
        String link = prefix + token;
        String label = workspace.replaceAll("[\\p{Cntrl}\\p{Zl}\\p{Zp}]", " ");
        String text = "You are invited to join " + label + " as " + role
                + ". This invitation expires in seven days.\n\nReview invitation: " + link;
        String html = "<p>You are invited to join <strong>" + HtmlUtils.htmlEscape(label)
                + "</strong> as " + HtmlUtils.htmlEscape(role) + ". This invitation expires in seven days.</p>"
                + "<a href=\"" + HtmlUtils.htmlEscape(link) + "\">Review invitation</a>";
        return new EmailMessage(recipient, project ? "Planova project invitation" : "Planova workspace invitation", text, html);
    }
}
