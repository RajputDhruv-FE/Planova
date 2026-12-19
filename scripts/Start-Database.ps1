$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot

& (Join-Path $PSScriptRoot "Load-Environment.ps1")

Push-Location $root

try {
    docker compose --env-file .env config --quiet

    if ($LASTEXITCODE -ne 0) {
        throw "Docker Compose configuration failed."
    }

    docker compose --env-file .env up -d

    if ($LASTEXITCODE -ne 0) {
        throw "Database startup failed."
    }

    docker compose ps
}
finally {
    Pop-Location
}
