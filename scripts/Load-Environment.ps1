$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root ".env"

if (!(Test-Path $envFile)) {
    throw "Missing .env file."
}

$required = @(
    "DB_URL",
    "DB_USERNAME",
    "DB_PASSWORD",
    "GROQ_API_KEY",
    "GROQ_CHAT_MODEL",
    "GEMINI_API_KEY",
    "EMBEDDING_MODEL",
    "EMBEDDING_DIMENSIONS",
    "SMTP_HOST",
    "SMTP_PORT",
    "SMTP_USERNAME",
    "SMTP_PASSWORD",
    "SMTP_TEST_RECIPIENT"
)

$values = @{}
$lineNumber = 0

foreach ($line in Get-Content $envFile -Encoding UTF8) {
    $lineNumber++
    $entry = $line.Trim()

    if (!$entry -or $entry.StartsWith("#")) {
        continue
    }

    if ($entry -cnotmatch '^([A-Z_][A-Z0-9_]*)=(.*)$') {
        throw "Invalid syntax at line $lineNumber."
    }

    $name = $Matches[1]
    $value = $Matches[2].Trim()

    if ($required -cnotcontains $name) {
        throw "Unsupported variable: $name"
    }

    if ($values.ContainsKey($name)) {
        throw "Duplicate variable: $name"
    }

    if ($value.StartsWith("'")) {
        if ($value.Length -lt 2 -or !$value.EndsWith("'")) {
            throw "Invalid quotes at line $lineNumber."
        }

        $value = $value.Substring(1, $value.Length - 2)

        if ($value.Contains("'") -or $value.Contains("\")) {
            throw "Unsupported quoted value at line $lineNumber."
        }
    }
    elseif ($value -notmatch '^[A-Za-z0-9_./:@-]+$') {
        throw "Invalid unquoted value at line $lineNumber."
    }

    if (
        [string]::IsNullOrWhiteSpace($value) -or
        $value.StartsWith("YOUR_")
    ) {
        throw "Missing or placeholder value: $name"
    }

    $values[$name] = $value
}

foreach ($name in $required) {
    if (!$values.ContainsKey($name)) {
        throw "Missing variable: $name"
    }
}

foreach ($name in $required) {
    [Environment]::SetEnvironmentVariable(
        $name,
        $values[$name],
        "Process"
    )

    Write-Host "$name : CONFIGURED" -ForegroundColor Green
}

Write-Host "All 13 environment variables loaded." -ForegroundColor Green