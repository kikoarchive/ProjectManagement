$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot
if (!$env:PM_DB_PASSWORD){ & "$PSScriptRoot/init-local.ps1"; $env:PM_DB_PASSWORD=[IO.File]::ReadAllText("$root/.local/db-password")}
if (!$env:SPRING_PROFILES_ACTIVE){ $env:SPRING_PROFILES_ACTIVE='demo' }
Set-Location "$root/backend"
& .\mvnw.cmd -B -ntp spring-boot:run
exit $LASTEXITCODE
