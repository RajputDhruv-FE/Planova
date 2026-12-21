package com.planova.backend.email;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import java.util.UUID;
@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named="RUN_SMTP_TESTS", matches="true")
class EmailProviderLiveTest {
    @Autowired EmailProvider provider;
    @Test void liveMultipartDelivery() {
        provider.send(new EmailMessage(System.getenv("SMTP_TEST_RECIPIENT"), "Planova provider verification " + UUID.randomUUID(), "Planova verification. No action required.", "<html><body><p>Planova verification. No action required.</p></body></html>"));
    }
}
