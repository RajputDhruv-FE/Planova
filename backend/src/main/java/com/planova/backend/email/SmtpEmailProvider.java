package com.planova.backend.email;
import jakarta.mail.MessagingException;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import java.util.Objects;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.AddressException;

public final class SmtpEmailProvider implements EmailProvider {
    private final JavaMailSender sender;
    private final String from;
    public SmtpEmailProvider(JavaMailSender sender, String from) {
        this.sender = Objects.requireNonNull(sender);
        this.from = validateSender(from);
    }

    private static String validateSender(String from) {
        if (from == null || from.isBlank()
                || from.contains("\r")
                || from.contains("\n")) {
            throw new IllegalArgumentException(
                    "Invalid sender address");
        }

        try {
            InternetAddress address =
                    new InternetAddress(from, true);

            address.validate();

            if (address.isGroup()
                    || !from.equals(address.getAddress())
                    || !from.contains("@")) {
                throw new AddressException();
            }

            return from;

        } catch (AddressException e) {
            throw new IllegalArgumentException(
                    "Invalid sender address");
        }
    }
    @Override public void send(EmailMessage message) {
        Objects.requireNonNull(message, "Email message required");
        try {
            var mime = sender.createMimeMessage();
            var helper = new MimeMessageHelper(mime, message.html() != null, "UTF-8");
            helper.setFrom(from, "Planova");
            helper.setTo(message.to());
            helper.setSubject(message.subject());
            if (message.html() == null) helper.setText(message.text());
            else helper.setText(message.text(), message.html());
            sender.send(mime);
        } catch (MailAuthenticationException e) {
            throw new EmailDeliveryException(EmailDeliveryException.Reason.AUTHENTICATION);
        } catch (MessagingException | java.io.UnsupportedEncodingException e) {
            throw new EmailDeliveryException(EmailDeliveryException.Reason.MESSAGE_CONSTRUCTION);
        } catch (MailException e) {
            throw new EmailDeliveryException(EmailDeliveryException.Reason.DELIVERY_UNCONFIRMED);
        }
    }
}
