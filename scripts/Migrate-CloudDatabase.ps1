param([switch]$Apply)
. "$PSScriptRoot/Load-Environment.ps1"
$ErrorActionPreference='Stop'
Push-Location "$PSScriptRoot/../backend"
try {
    if ($Apply) {
        $state = git status --porcelain
        if ($LASTEXITCODE -or $state -or (git branch --show-current) -ne 'develop') { throw 'Clean develop required' }
    }
    .\mvnw.cmd -DskipTests package
    if ($LASTEXITCODE) { throw 'Package failed' }
} finally { Pop-Location }
Invoke-Planova $cloudKeys @{} {
    $mode = if ($Apply) { 'apply' } else { 'inspect' }
    & "$env:JAVA_HOME/bin/java.exe" '-Duser.timezone=UTC' '-Dloader.main=com.planova.backend.CloudMigration' -cp target/planova-backend-0.0.1-SNAPSHOT.jar org.springframework.boot.loader.launch.PropertiesLauncher $mode
    if ($LASTEXITCODE) { throw 'Cloud check failed' }
}
