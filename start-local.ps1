param(
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$pgBin = "C:\Program Files\PostgreSQL\17\bin"
$pgData = Join-Path $root ".pgdata"

Write-Host "1. Ensuring local PostgreSQL 17 cluster is running on 127.0.0.1:5433..." -ForegroundColor Cyan
$pgStatus = & "$pgBin\pg_ctl.exe" -D $pgData status 2>&1
if ($LASTEXITCODE -ne 0) {
    & "$pgBin\pg_ctl.exe" -D $pgData -l (Join-Path $root "pg.log") start
} else {
    Write-Host "PostgreSQL cluster already running." -ForegroundColor Green
}

if (-not $SkipBuild) {
    Write-Host "2. Building React frontend..." -ForegroundColor Cyan
    Push-Location (Join-Path $root "frontend")
    npm run build
    Pop-Location

    $staticDir = Join-Path $root "backend\src\main\resources\static"
    if (Test-Path $staticDir) { Remove-Item -Recurse -Force $staticDir }
    New-Item -ItemType Directory -Path $staticDir -Force | Out-Null
    Copy-Item -Recurse -Force (Join-Path $root "frontend\dist\*") $staticDir
}

Write-Host "3. Starting Spring Boot backend + React UI on http://localhost:8085 ..." -ForegroundColor Cyan
Push-Location (Join-Path $root "backend")
.\mvnw.cmd spring-boot:run
Pop-Location
