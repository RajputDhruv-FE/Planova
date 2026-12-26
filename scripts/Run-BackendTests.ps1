param([switch]$Serve)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/Load-Environment.ps1"
& "$PSScriptRoot/Start-TestDatabase.ps1"
Invoke-Planova $testKeys @{
    SERVER_PORT='18082'
    SERVER_ADDRESS='127.0.0.1'
    MANAGEMENT_HEALTH_MAIL_ENABLED='false'
    SPRING_PROFILES_ACTIVE='test'
    GROQ_API_KEY='offline'
    SMTP_USERNAME='offline@example.invalid'
    GOOGLE_AUTH_ENABLED='false'
    RUN_GROQ_TESTS='false'
    RUN_GEMINI_TESTS='false'
    RUN_PGVECTOR_TESTS='false'
    RUN_SMTP_TESTS='false'
} {
    if ($Serve) {
        .\mvnw.cmd spring-boot:test-run
    } else {
        .\mvnw.cmd verify
    }
    if ($LASTEXITCODE) { throw 'Verification failed' }
}
