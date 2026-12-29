$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/Load-Environment.ps1"
$fixture = [IO.Path]::GetTempFileName()
$isolated = {
    if ($env:APP_FRONTEND_URL) { throw 'Unexpected invitation origin in isolated process' }
    if ($env:GOOGLE_CLIENT_ID -or $env:GOOGLE_CLIENT_SECRET -or $env:GOOGLE_AUTH_ENABLED -ne 'false') {
        throw 'Expected disabled provider isolation'
    }
}
try {
    $synthetic = @('GOOGLE_AUTH_ENABLED=true','GOOGLE_CLIENT_ID=offline','GOOGLE_CLIENT_SECRET=fixture')
    $other = 'GROQ_API_KEY','GEMINI_API_KEY','SMTP_HOST','TEST_DB_URL'
    $lines = $synthetic + @('APP_FRONTEND_URL=http://localhost:5173') + @($other | ForEach-Object { "$_=fixture" })
    [IO.File]::WriteAllLines($fixture, $lines)
    Invoke-Planova -GoogleAuth -InvitationOrigin $other @{} {
        if ($env:APP_FRONTEND_URL -ne 'http://localhost:5173') { throw 'Invitation origin not loaded' }
        if ($env:GOOGLE_AUTH_ENABLED -ne 'true' -or $env:GOOGLE_CLIENT_ID -ne 'offline' -or
                $env:GOOGLE_CLIENT_SECRET -ne 'fixture') { throw 'Google settings unavailable' }
        foreach ($key in $other) {
            if ([Environment]::GetEnvironmentVariable($key) -ne 'fixture') { throw 'Unrelated setting changed' }
        }
        Invoke-Planova @() @{GOOGLE_AUTH_ENABLED='false'} $isolated -File $fixture
        if ($env:GOOGLE_CLIENT_SECRET -ne 'fixture') { throw 'Environment restoration failed' }
    } -File $fixture
    foreach ($flag in '', 'false') {
        $line = if ($flag) { "GOOGLE_AUTH_ENABLED=$flag" } else { '# feature absent' }
        [IO.File]::WriteAllText($fixture, $line)
        Invoke-Planova -GoogleAuth @() @{} $isolated -File $fixture
    }
    foreach ($bad in "GOOGLE_AUTH_ENABLED=true", "GOOGLE_AUTH_ENABLED=true`nGOOGLE_CLIENT_ID=offline",
            "GOOGLE_AUTH_ENABLED=typo", "GOOGLE_AUTH_ENABLED=true`nGOOGLE_AUTH_ENABLED=false") {
        [IO.File]::WriteAllText($fixture, $bad)
        try {
            Invoke-Planova -GoogleAuth @() @{} { throw 'Invalid fixture accepted' } -File $fixture
        } catch {
            if ($_.Exception.Message -notmatch '^(Configure |Invalid |Duplicate )GOOGLE_') { throw }
        }
    }
    Write-Output 'Synthetic Google settings checks passed'
} finally {
    Remove-Item -LiteralPath $fixture
}
