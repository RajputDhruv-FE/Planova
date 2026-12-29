param([ValidateSet('dev','local')][string]$Profile='dev')
. "$PSScriptRoot/Load-Environment.ps1"
$keys = if ($Profile -eq 'dev') { $cloudKeys } else { $localKeys }
$keys += 'GROQ_API_KEY','GROQ_CHAT_MODEL','GEMINI_API_KEY','EMBEDDING_MODEL','EMBEDDING_DIMENSIONS',
         'SMTP_HOST','SMTP_PORT','SMTP_USERNAME','SMTP_PASSWORD'
Invoke-Planova -GoogleAuth -InvitationOrigin $keys @{SPRING_PROFILES_ACTIVE=$Profile.ToLowerInvariant()} {
    .\mvnw.cmd spring-boot:run
    if ($LASTEXITCODE) { throw 'Startup failed' }
}
