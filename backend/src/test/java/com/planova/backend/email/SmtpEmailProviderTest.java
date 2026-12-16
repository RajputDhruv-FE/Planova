package com.planova.backend.email;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import java.util.Properties;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import jakarta.mail.MessagingException;
class SmtpEmailProviderTest {
    private final JavaMailSender sender = mock(JavaMailSender.class);
    private final MimeMessage mime = new MimeMessage(Session.getInstance(new Properties()));
    private final EmailProvider provider = new SmtpEmailProvider(sender, "sender@example.com");
    private EmailMessage message(String html) { return new EmailMessage("recipient@example.com", "Planova — test", "નમસ્તે", html); }
    @Test void invalidRecipients() {
        for (String address : new String[]{null,"","bad","a@example.com,b@example.com","a@example.com\r\nBcc: x@example.com"})
            assertThrows(IllegalArgumentException.class, () -> new EmailMessage(address,"subject","text",null));
    }
    @Test void invalidSubjects() {
        for (String subject : new String[]{null," ","a\r\nb"})
            assertThrows(IllegalArgumentException.class, () -> new EmailMessage("a@example.com",subject,"text",null));
    }
    @Test void invalidContent() {
        assertThrows(IllegalArgumentException.class, () -> new EmailMessage("a@example.com","s"," ",null));
        assertThrows(IllegalArgumentException.class, () -> message(" "));
    }
    @Test void nullMessage() { assertThrows(NullPointerException.class, () -> provider.send(null)); verifyNoInteractions(sender); }
    @Test void plainText() throws Exception {
        when(sender.createMimeMessage()).thenReturn(mime);
        provider.send(message(null)); mime.saveChanges();
        assertEquals("નમસ્તે", mime.getContent());
        assertEquals("Planova — test", mime.getSubject());
        verify(sender).send(mime);
    }
    @Test void multipart() throws Exception {
        when(sender.createMimeMessage()).thenReturn(mime);
        provider.send(message("<p>Hello</p>")); mime.saveChanges();
        var out = new java.io.ByteArrayOutputStream(); mime.writeTo(out);
        String raw = out.toString(java.nio.charset.StandardCharsets.US_ASCII);
        assertTrue(raw.contains("multipart/alternative"));
        assertTrue(raw.contains("text/plain")); assertTrue(raw.contains("text/html"));
        verify(sender).send(mime);
    }
    @Test void authenticationFailure() {
        when(sender.createMimeMessage()).thenReturn(mime);
        doThrow(new MailAuthenticationException("secret")).when(sender).send(mime);
        var e = assertThrows(EmailDeliveryException.class, () -> provider.send(message(null)));
        assertEquals(EmailDeliveryException.Reason.AUTHENTICATION,e.reason());
        assertFalse(e.toString().contains("secret")); assertNull(e.getCause()); verify(sender,times(1)).send(mime);
    }
    @Test void uncertainDelivery() {
        when(sender.createMimeMessage()).thenReturn(mime);
        doThrow(new MailSendException("timeout or rejection")).when(sender).send(mime);
        var e = assertThrows(EmailDeliveryException.class, () -> provider.send(message(null)));
        assertEquals(EmailDeliveryException.Reason.DELIVERY_UNCONFIRMED,e.reason()); verify(sender,times(1)).send(mime);
    }
    @Test
    void constructionFailure() throws Exception {
        MimeMessage brokenMime = mock(MimeMessage.class);

        when(sender.createMimeMessage())
                .thenReturn(brokenMime);

        doThrow(new MessagingException(
                "Simulated MIME construction failure"))
                .when(brokenMime)
                .setFrom(any(jakarta.mail.Address.class));

        var e = assertThrows(
                EmailDeliveryException.class,
                () -> provider.send(message(null))
        );

        assertEquals(
                EmailDeliveryException.Reason.MESSAGE_CONSTRUCTION,
                e.reason()
        );

        assertNull(e.getCause());

        verify(sender, never())
                .send(any(MimeMessage.class));
    }
    @Test
    void invalidSenderAddresses() {
        for (String address : new String[]{
                null,
                "",
                " ",
                "invalid",
                "a@example.com, b@example.com",
                "a@example.com\r\nBcc: x@example.com"
        }) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> new SmtpEmailProvider(sender, address)
            );
        }

        verifyNoInteractions(sender);
    }
}
