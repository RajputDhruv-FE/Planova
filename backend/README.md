# Planova email provider — Phase 6.5/6.6
Merge src into backend; do not replace existing files. Requires existing Spring Boot Mail and test dependencies (JUnit and Mockito).
Run unit tests with .\mvnw.cmd "-Dtest=SmtpEmailProviderTest" clean test (9 tests).
Then set RUN_SMTP_TESTS=true and run .\mvnw.cmd "-Dtest=EmailProviderLiveTest" test (1 real email). Check inbox and spam.
No automatic retry; delivery failures are conservatively classified as unconfirmed. No invitation logic or production API included. Not compiled or run in the authoring environment.
