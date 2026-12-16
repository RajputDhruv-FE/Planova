package com.planova.backend.email;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
@Configuration(proxyBeanMethods = false)
public class EmailConfiguration {
    @Bean EmailProvider emailProvider(JavaMailSender sender, @Value("${spring.mail.username:}") String from) {
        return new SmtpEmailProvider(sender, from);
    }
}
