param(
    [switch]$Restart,
    [switch]$Background
)

$ErrorActionPreference = 'Stop'
$BackendDir = $PSScriptRoot
$Port = 8080
$HealthUrl = "http://localhost:$Port/api/v1/health"
$PreferredMvn = 'C:\Users\prabh\Downloads\apache-maven-3.10.2-bin\apache-maven-3.10.2\bin\mvn.cmd'
$MavenCmd = if (Test-Path $PreferredMvn) { $PreferredMvn } else { 'mvn' }

function Get-Port8080Listeners {
    $conns = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
    if (-not $conns) { return @() }
    $pids = $conns | Select-Object -ExpandProperty OwningProcess -Unique
    $results = @()
    foreach ($procId in $pids) {
        $proc = Get-Process -Id $procId -ErrorAction SilentlyContinue
        $results += [PSCustomObject]@{
            PID         = $procId
            ProcessName = if ($proc) { $proc.ProcessName } else { 'unknown' }
            Path        = if ($proc -and $proc.Path) { $proc.Path } else { '' }
        }
    }
    return $results
}

function Test-TalentPulseHealth {
    try {
        $res = Invoke-RestMethod -Uri $HealthUrl -TimeoutSec 2 -ErrorAction Stop
        if ($res -and $res.data -and $res.data.status -eq 'UP' -and $res.data.application -eq 'Smart Recruitment ATS') {
            return $res
        }
    } catch {
        return $null
    }
    return $null
}

$health = Test-TalentPulseHealth
$listeners = @(Get-Port8080Listeners)

if ($health) {
    if (-not $Restart) {
        Write-Host "TalentPulse is already running (MySQL: $($health.data.databaseStatus))."
        exit 0
    }

    Write-Host "Stopping existing TalentPulse instance for intentional restart..."
    foreach ($listener in $listeners) {
        Write-Host "Stopping $($listener.ProcessName) (PID $($listener.PID))..."
        Stop-Process -Id $listener.PID -ErrorAction SilentlyContinue
    }

    $deadline = (Get-Date).AddSeconds(15)
    while ((Get-Port8080Listeners).Count -gt 0 -and (Get-Date) -lt $deadline) {
        Start-Sleep -Milliseconds 300
    }

    if ((Get-Port8080Listeners).Count -gt 0) {
        Write-Error "Port $Port did not become free within 15 seconds. Aborting restart."
        exit 1
    }
} elseif ($listeners.Count -gt 0) {
    Write-Warning "Port $Port is already in use, but TalentPulse did not respond at $HealthUrl."
    foreach ($listener in $listeners) {
        Write-Host "Occupying process: $($listener.ProcessName) (PID $($listener.PID)) $($listener.Path)"
    }
    Write-Host "Decide whether to stop that PID manually (Stop-Process -Id <PID>) before starting TalentPulse."
    exit 1
}

Set-Location $BackendDir
if ($Background) {
    Write-Host "Starting TalentPulse ATS backend in background via $MavenCmd..."
    Start-Process -FilePath $MavenCmd -ArgumentList 'spring-boot:run' -WorkingDirectory $BackendDir -WindowStyle Hidden | Out-Null
    $deadline = (Get-Date).AddSeconds(60)
    while ((Get-Date) -lt $deadline) {
        $started = Test-TalentPulseHealth
        if ($started) {
            Write-Host "TalentPulse ATS is UP on port $Port (MySQL: $($started.data.databaseStatus))."
            exit 0
        }
        Start-Sleep -Seconds 1
    }
    Write-Error "Backend did not become healthy at $HealthUrl within 60 seconds."
    exit 1
}

Write-Host "Starting TalentPulse ATS backend via $MavenCmd..."
& $MavenCmd spring-boot:run
exit $LASTEXITCODE
