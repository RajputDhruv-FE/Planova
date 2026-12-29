function Invoke-Planova {
    param([string[]]$Keys, [hashtable]$Extra, [scriptblock]$Action,
          [string]$File = (Join-Path (Split-Path $PSScriptRoot) '.env'), [switch]$GoogleAuth,
          [switch]$InvitationOrigin)
    $ErrorActionPreference = 'Stop'
    $saved = @{}
    $values = @{}
    $googleKeys = 'GOOGLE_AUTH_ENABLED','GOOGLE_CLIENT_ID','GOOGLE_CLIENT_SECRET'
    foreach ($line in [IO.File]::ReadAllLines($File)) {
        if ($line -match '^\s*(#|$)') { continue }
        if ($line.Trim() -cnotmatch '^([A-Z_][A-Z0-9_]*)=(.*)$') { throw 'Invalid environment syntax' }
        $key = $Matches[1]
        $value = $Matches[2].Trim()
        if ($key -match '^DB_') { $key = "LOCAL_$key" }
        if ($Keys -cnotcontains $key -and !($GoogleAuth -and $googleKeys -ccontains $key) -and
            !($InvitationOrigin -and $key -ceq 'APP_FRONTEND_URL')) { continue }
        if ($values.ContainsKey($key)) { throw "Duplicate $key" }
        if ($value -match '^[''"]') {
            if ($value.Length -lt 2 -or $value[-1] -ne $value[0]) { throw "Invalid quotes for $key" }
            $value = $value.Substring(1,$value.Length-2)
        }
        $values[$key] = $value
    }
    if ($GoogleAuth) {
        if (!$values.ContainsKey('GOOGLE_AUTH_ENABLED')) { $values.GOOGLE_AUTH_ENABLED = 'false' }
        if ($values.GOOGLE_AUTH_ENABLED -notin 'true','false') { throw 'Invalid GOOGLE_AUTH_ENABLED' }
        if ($values.GOOGLE_AUTH_ENABLED -eq 'true') {
            $Keys += 'GOOGLE_CLIENT_ID','GOOGLE_CLIENT_SECRET'
        } else {
            $values.Remove('GOOGLE_CLIENT_ID')
            $values.Remove('GOOGLE_CLIENT_SECRET')
        }
    }
    foreach ($key in $Keys) {
        if ([string]::IsNullOrWhiteSpace($values[$key]) -or $values[$key] -like 'YOUR_*') { throw "Configure $key" }
    }
    if ($values.CLOUD_DB_SSL_ROOT_CERT -and !(Test-Path -LiteralPath $values.CLOUD_DB_SSL_ROOT_CERT -PathType Leaf)) {
        throw 'Missing CA file'
    }
    foreach ($key in $Extra.Keys) { $values[$key] = $Extra[$key] }
    # Keep unrelated inherited provider and database settings out of child processes.
    $privateKeys = $cloudKeys + $localKeys + $testKeys + $googleKeys + @(
        'DB_URL','DB_USERNAME','DB_PASSWORD','GROQ_API_KEY','GEMINI_API_KEY',
        'SMTP_USERNAME','SMTP_PASSWORD','SMTP_TEST_RECIPIENT','APP_FRONTEND_URL')
    foreach ($key in $privateKeys) {
        if (!$values.ContainsKey($key)) { $values[$key] = $null }
    }
    Push-Location (Join-Path (Split-Path $PSScriptRoot) backend)
    try {
        foreach ($key in $values.Keys) {
            $saved[$key] = [Environment]::GetEnvironmentVariable($key)
            [Environment]::SetEnvironmentVariable($key,$values[$key])
        }
        & $Action
    } finally {
        foreach ($key in $saved.Keys) { [Environment]::SetEnvironmentVariable($key,$saved[$key]) }
        Pop-Location
    }
}

$cloudKeys = 'CLOUD_DB_URL','CLOUD_DB_USERNAME','CLOUD_DB_PASSWORD','CLOUD_DB_SSL_ROOT_CERT'
$localKeys = 'LOCAL_DB_URL','LOCAL_DB_USERNAME','LOCAL_DB_PASSWORD'
$testKeys = 'TEST_DB_URL','TEST_DB_USERNAME','TEST_DB_PASSWORD'
