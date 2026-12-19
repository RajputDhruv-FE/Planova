$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot

& (Join-Path $PSScriptRoot "Load-Environment.ps1")

Push-Location (Join-Path $root "backend")

try {
    .\mvnw.cmd spring-boot:run

    if ($LASTEXITCODE -ne 0) {
        throw "Backend startup failed."
    }
}
finally {
    Pop-Location
}
