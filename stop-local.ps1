$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$pgBin = "C:\Program Files\PostgreSQL\17\bin"
$pgData = Join-Path $root ".pgdata"

Write-Host "Stopping local PostgreSQL 17 cluster..." -ForegroundColor Yellow
& "$pgBin\pg_ctl.exe" -D $pgData stop -m fast
