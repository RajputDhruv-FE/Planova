# Phase 6 — Local email integration (v2.4)

Completed 2026-12-16 based on developer-reported local results. This is a technical foundation milestone, not invitation feature completion.

## P02-06 workspace email

Start-Backend.ps1 optionally loads APP_FRONTEND_URL through the scoped loader. The default is http://localhost:5173. Use an origin only, with HTTPS required outside localhost and 127.0.0.1. Never derive the link from a request header. Backend creates the /invite fragment link in memory and sends escaped HTML and plain text through EmailProvider in the local and dev profiles. The test profile disables external delivery. API tests substitute a fake sender.

Creating or resending an invitation from a configured development instance can send real mail. Use fake delivery for automated testing. Manual delivery requires separate permission. A failed or interrupted attempt leaves a pending record for authorized manual resend. No automatic retry or fallback. The recipient page still requires frontend implementation.

## Configuration
Java 21, Spring Boot 4.1.3, managed spring-boot-starter-mail 4.1.3; Angus Mail 2.0.5 and Angus Activation 2.0.3 runtime reported. Gmail SMTP port 587, authenticated App Password, mandatory STARTTLS, server identity checking, UTF-8, 10-second connect/read/write timeouts. No startup connection test. The verified YAML mail section is nested under `spring`:

```yaml
mail:
  host: ${SMTP_HOST:smtp.gmail.com}
  port: ${SMTP_PORT:587}
  username: ${SMTP_USERNAME:}
  password: ${SMTP_PASSWORD:}
  default-encoding: UTF-8
  test-connection: false
  properties:
    mail:
      smtp:
        auth: true
        starttls:
          enable: true
          required: true
        ssl:
          checkserveridentity: true
        connectiontimeout: 10000
        timeout: 10000
        writetimeout: 10000
```

Set SMTP_USERNAME to the Gmail account that generated the App Password; SMTP_PASSWORD to its 16-character App Password without spaces. Use private environment variables in PowerShell or IntelliJ; never commit credentials. SMTP_TEST_RECIPIENT is for opt-in tests only. The corrected provider fails fast on missing/invalid sender even when live tests are disabled. Keep credentials configured for Spring context tests. Do not enable mail debug logging with secrets or invitation tokens.

## Implemented provider contract
Package `com.planova.backend.email`: EmailProvider (`void send(EmailMessage message)`), EmailMessage (record: to, subject, text, html), SmtpEmailProvider, EmailConfiguration, EmailDeliveryException. Spring configuration injects JavaMailSender and spring.mail.username; sender display name Planova. Required single valid recipient, nonblank subject and plain text, optional nonblank HTML. Reject CR/LF in addresses and subject. Corrected constructor validates single sender address. UTF-8 MIME, plain text or multipart plain-text/HTML alternatives. Successful return means SMTP submission accepted, not inbox placement. No automatic retry or fallback. Sanitized exceptions omit underlying cause: AUTHENTICATION, MESSAGE_CONSTRUCTION, DELIVERY_UNCONFIRMED (other MailException including transport/rejection). Invalid inputs fail before send; null message rejected. Do not log message record contents (may contain invitation tokens).

## Verification evidence
- Port 587 TCP check succeeded; dependency tree and clean test-compile passed. Initial GmailSmtpIntegrationTest: 10 tests, 4 authentication errors (535 5.7.8). Fresh credentials resolved issue; precise original cause unknown. Isolated liveAuthentication: 1/1, 22.219s. Full suite: 10/10, zero failures/errors/skips, 42.870s. Three messages received; HTML-only message classified as spam. HTML rendering not explicitly confirmed.
- Initial SmtpEmailProviderTest: 9 tests, 1 failure (constructionFailure assumed multiple sender addresses would throw). Corrected test mocks MessagingException from MimeMessage.setFrom(Address); added invalid sender validation test and constructor validation. Corrected suite: 10/10, zero failures/errors/skips, 17.317s. Coverage includes validation, Unicode, multipart, authentication, uncertain delivery/no retry and MIME failure. 
- EmailProviderLiveTest: multipart verification email received; individual Maven summary not supplied. Developer subsequently confirmed all builds passed and health good. Full regression counts/skips and exact final health JSON not supplied; do not infer every opt-in test ran. Packaging and startup accepted by developer report.

## Reproduction

Follow [Testing](Testing.md) and [Development](Development.md). The standard runner exercises local SMTP unit tests without delivery. Only explicitly authorized live runs may use real mail credentials. Verify the single test recipient privately, use the isolated test profile, enable only the selected suite and restore the environment. SMTP submission does not establish receipt. See [verification](TechnicalVerification.md) for the scoped commands. Preserve the corrected provider source.

## Remaining work
Invitation schema, endpoints, authorization, token hashing/rotation, templates, post-commit delivery, persistent status/idempotency and UI are pending; follow Invitations.md. No blind retry after ambiguous SMTP outcome. Production HTTPS API provider selection, quotas, sender verification and deployment tests deferred. Production must not silently use local SMTP; current wiring is local only and production profile isolation is not yet implemented. SPF/DKIM/DMARC and multipart alternatives can improve deliverability, not guarantee inbox placement. No domain purchase or paid service approved.
