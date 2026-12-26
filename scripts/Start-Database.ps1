param([switch]$Isolated, [switch]$ProvisionProbe)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/Load-Environment.ps1"
if ($Isolated) {
    $container='planova-pgvector-compat'
    $volume='planova_pgvector_compat_data'
    $image='pgvector/pgvector@sha256:feb68f4f15446397d8cac7f4fe48fe4586de83160d1fc48b46283312d1a33966'
    $port='5434'
    $db='planova_test'
    $passwordKey='TEST_DB_PASSWORD'
} else {
    $container='planova-postgres'
    $volume='planova_planova_pgdata'
    $image='pgvector/pgvector:pg17'
    $port='5433'
    $db='planova'
    $passwordKey='LOCAL_DB_PASSWORD'
}
if ($ProvisionProbe) {
    if (!$Isolated) { throw 'Probe requires isolated mode' }
    $container='planova-probe-'+[guid]::NewGuid().ToString('N')
    $port='15434'
    $volume=$null
}
$names = docker ps -a --format '{{.Names}}'
if ($LASTEXITCODE) { throw 'Docker unavailable' }
if ($ProvisionProbe -and $names -contains $container) { throw 'Probe name collision' }
if ($names -cnotcontains $container) {
    $volumes = docker volume ls -q
    if ($LASTEXITCODE -or $volumes -contains $volume) { throw 'Check existing volumes before creating a container' }
    $storage=@('-v',"${volume}:/var/lib/postgresql/data")
    if ($ProvisionProbe) {
        $storage=@('--rm','--mount','type=tmpfs,destination=/var/lib/postgresql/data')
    }
    $required = @($passwordKey)
    if ($ProvisionProbe) { $required = @() }
    Invoke-Planova $required @{} {
        $old = $env:POSTGRES_PASSWORD
        try {
            $env:POSTGRES_PASSWORD=[Environment]::GetEnvironmentVariable($passwordKey)
            if ($ProvisionProbe) { $env:POSTGRES_PASSWORD=[guid]::NewGuid().ToString('N') }
            docker run -d --name $container -p "127.0.0.1:${port}:5432" @storage -e POSTGRES_PASSWORD -e "POSTGRES_USER=$db" -e "POSTGRES_DB=$db" $image
            if ($LASTEXITCODE) { throw 'Database creation failed' }
        } finally { $env:POSTGRES_PASSWORD=$old }
    }
}
try {
    $info = docker inspect $container | ConvertFrom-Json
    $binding = $info.HostConfig.PortBindings.'5432/tcp'
    $mount = @($info.Mounts | Where-Object Destination -eq '/var/lib/postgresql/data')
    if ($LASTEXITCODE -or @($binding).Count -ne 1 -or $binding.HostIp -ne '127.0.0.1' -or
        $binding.HostPort -ne $port -or $mount.Count -ne 1 -or ($ProvisionProbe -and $mount[0].Type -ne 'tmpfs') -or (!$ProvisionProbe -and $mount[0].Name -cne $volume) -or
        $info.Config.Env -cnotcontains "POSTGRES_DB=$db" -or $info.Config.Env -cnotcontains "POSTGRES_USER=$db") {
        throw 'Unexpected database container'
    }
    if ($Isolated) {
        $digest = docker image inspect $info.Image --format '{{json .RepoDigests}}' | ConvertFrom-Json
        if ($LASTEXITCODE -or $digest -cnotcontains $image) { throw 'Unexpected test image' }
    } elseif ($info.Config.Image -ne $image) { throw 'Unexpected local image' }
    if (!$info.State.Running) {
        docker start $container
        if ($LASTEXITCODE) { throw 'Start failed' }
    }
    for ($i=0; $i -lt 30; $i++) {
        docker exec $container pg_isready -h 127.0.0.1 -U $db -d $db -q
        if (!$LASTEXITCODE) {
            $identity = docker exec $container psql -XAt -U $db -d $db -c 'select current_database(),current_user'
            if ($LASTEXITCODE -or $identity -cne "$db|$db") { throw 'Database identity mismatch' }
            Write-Host "$db ready on $port"
            return
        }
        Start-Sleep 1
    }
    throw 'Readiness timeout'
} finally {
    if ($ProvisionProbe) {
        docker stop $container | Out-Null
        if ($LASTEXITCODE) { throw 'Probe shutdown failed' }
    }
}
