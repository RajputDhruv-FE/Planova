$ErrorActionPreference='Stop'
. "$PSScriptRoot/Load-Environment.ps1"
$file=[IO.Path]::GetTempFileName()
$before=$env:CLOUD_DB_SSL_ROOT_CERT
try {
    $path=Join-Path $HOME 'Downloads\prod-ca-2021.crt'
    if (!(Test-Path -LiteralPath $path)) { $path=$file }
    $literal='jdbc:fixture?a=b&c=$(throw)'
    [IO.File]::WriteAllLines($file,@("CLOUD_DB_SSL_ROOT_CERT='$path'",('CLOUD_DB_URL="'+$literal+'"')))
    Invoke-Planova @('CLOUD_DB_SSL_ROOT_CERT','CLOUD_DB_URL') @{} {
        if ($env:CLOUD_DB_URL -cne $literal -or $env:CLOUD_DB_SSL_ROOT_CERT -cne $path) { throw 'Parsing failed' }
    } $file
    if ($env:CLOUD_DB_SSL_ROOT_CERT -cne $before) { throw 'Restore failed' }
    foreach ($invalid in @('', 'A=', 'A=YOUR_VALUE', 'A="unfinished', "A=x`nA=y")) {
        [IO.File]::WriteAllText($file,$invalid)
        try { Invoke-Planova @('A') @{} {} $file } catch { continue }
        throw 'Invalid input accepted'
    }
    $prior=$env:CLOUD_DB_PASSWORD
    try {
        $env:CLOUD_DB_PASSWORD='inherited-fixture'
        [IO.File]::WriteAllText($file,'A=fixture')
        $failed=$false
        try {
            Invoke-Planova @('A') @{} {
                if ($env:CLOUD_DB_PASSWORD) { throw 'Inherited credential leaked' }
                throw 'Expected failure'
            } $file
        } catch {
            if ($_.Exception.Message -ne 'Expected failure') { throw }
            $failed=$true
        }
        if (!$failed -or $env:CLOUD_DB_PASSWORD -cne 'inherited-fixture') { throw 'Failure restoration failed' }
    } finally { $env:CLOUD_DB_PASSWORD=$prior }
    Write-Host 'Environment checks passed'
} finally { Remove-Item -LiteralPath $file }
