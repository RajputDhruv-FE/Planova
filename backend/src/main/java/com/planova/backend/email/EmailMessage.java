package com.planova.backend.email;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.AddressException;
public record EmailMessage(String to, String subject, String text, String html) {
    @Override
    public String toString() {
        return "EmailMessage[redacted]";
    }

    public EmailMessage {
        if (to == null || to.isBlank() || to.contains("\r") || to.contains("\n"))
            throw new IllegalArgumentException("Invalid recipient");
        try {
            InternetAddress address = new InternetAddress(to, true);
            address.validate();
            if (address.isGroup() || !to.equals(address.getAddress()) || !to.contains("@"))
                throw new AddressException();
        } catch (AddressException e) { throw new IllegalArgumentException("Invalid recipient"); }
        if (subject == null || subject.isBlank() || subject.contains("\r") || subject.contains("\n"))
            throw new IllegalArgumentException("Invalid subject");
        if (text == null || text.isBlank()) throw new IllegalArgumentException("Plain text is required");
        if (html != null && html.isBlank()) throw new IllegalArgumentException("HTML must not be blank");
    }
}
