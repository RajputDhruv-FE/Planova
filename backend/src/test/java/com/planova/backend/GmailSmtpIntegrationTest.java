package com.planova.backend;

import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;

import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "RUN_SMTP_TESTS", matches = "true")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class GmailSmtpIntegrationTest {
    @Autowired JavaMailSender mailSender;
    private JavaMailSenderImpl sender() {
        return assertInstanceOf(JavaMailSenderImpl.class, mailSender);
    }
    private Properties properties() { return sender().getJavaMailProperties(); }
    private String recipient() {
        String value = System.getenv("SMTP_TEST_RECIPIENT");
        assertTrue(value != null && !value.isBlank(), "SMTP_TEST_RECIPIENT is required");
        return value;
    }
    @BeforeEach void verifyCredentialsPresent() {
        assertTrue(sender().getUsername() != null && !sender().getUsername().isBlank(), "SMTP username missing");
        assertTrue(sender().getPassword() != null && !sender().getPassword().isBlank(), "SMTP password missing");
        recipient();
    }
    @Test @Order(1) void mailBean() { assertNotNull(sender()); }
    @Test @Order(2) void endpoint() {
        assertEquals("smtp.gmail.com", sender().getHost());
        assertEquals(587, sender().getPort());
    }
    @Test @Order(3) void authentication() { assertEquals("true", properties().getProperty("mail.smtp.auth")); }
    @Test @Order(4) void mandatoryStartTls() {
        assertEquals("true", properties().getProperty("mail.smtp.starttls.enable"));
        assertEquals("true", properties().getProperty("mail.smtp.starttls.required"));
    }
    @Test @Order(5) void serverIdentity() { assertEquals("true", properties().getProperty("mail.smtp.ssl.checkserveridentity")); }
    @Test @Order(6) void timeouts() {
        for (String key : new String[]{"connectiontimeout", "timeout", "writetimeout"}) {
            assertEquals("10000", properties().getProperty("mail.smtp." + key));
        }
    }
    @Test @Order(7) void liveAuthentication() throws Exception { sender().testConnection(); }
    @Test @Order(8) void plainTextDelivery() {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(sender().getUsername());
        message.setTo(recipient());
        message.setSubject("Planova SMTP plain-text verification " + UUID.randomUUID());
        message.setText("Planova local SMTP verification. No action is required.");
        mailSender.send(message);
    }
    @Test @Order(9) void htmlDelivery() throws Exception {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
        helper.setFrom(sender().getUsername(), "Planova");
        helper.setTo(recipient());
        helper.setSubject("Planova SMTP HTML verification " + UUID.randomUUID());
        helper.setText("<html><body><h1>Planova</h1><p>HTML email verification.</p></body></html>", true);
        mailSender.send(message);
    }
    @Test @Order(10) void utf8Content() throws Exception {
        assertEquals("UTF-8", sender().getDefaultEncoding());
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
        helper.setFrom(sender().getUsername(), "Planova");
        helper.setTo(recipient());
        String subject = "Planova UTF-8 verification — " + UUID.randomUUID();
        String body = "Unicode verification: नमस्ते, નમસ્તે, café.";
        helper.setSubject(subject);
        helper.setText(body);
        message.saveChanges();
        assertEquals(subject, message.getSubject());
        assertEquals(body, message.getContent());
        mailSender.send(message);
    }
}
