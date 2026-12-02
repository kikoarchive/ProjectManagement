$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot
$bin=if ($env:PG_BIN){$env:PG_BIN}else{'C:\Program Files\PostgreSQL\18\bin'}
$local=Join-Path $root '.local'
$data=Join-Path $local 'pgdata'
$secret=Join-Path $local 'db-password'
$port=55436
New-Item $local -ItemType Directory -Force | Out-Null
if (!(Test-Path $secret)){[IO.File]::WriteAllText($secret,[Guid]::NewGuid().ToString('N')+[Guid]::NewGuid().ToString('N'))}
if (!(Test-Path "$data/PG_VERSION")){
 & "$bin/initdb.exe" -D $data -U pm_app --auth=scram-sha-256 --encoding=UTF8 --locale=C "--pwfile=$secret"
 if ($LASTEXITCODE){throw 'Помилка створення ізольованого кластера'}
}
& "$bin/pg_ctl.exe" status -D $data | Out-Null
if ($LASTEXITCODE){ & "$bin/pg_ctl.exe" start -D $data -l "$local/postgres.log" -o "-p $port -h 127.0.0.1" -w
 if ($LASTEXITCODE){throw 'Не вдалося запустити PostgreSQL'} }
$previousPgPassword=$env:PGPASSWORD
$env:PGPASSWORD=[IO.File]::ReadAllText($secret)
try {
 foreach ($db in 'project_management','project_management_test'){
  $exists=& "$bin/psql.exe" -X -w -h 127.0.0.1 -p $port -U pm_app -d postgres -Atc "select 1 from pg_database where datname='$db'"
  if ($LASTEXITCODE){throw 'Помилка доступу до кластера'}
  if ($exists -ne '1'){& "$bin/createdb.exe" -w -h 127.0.0.1 -p $port -U pm_app $db
   if ($LASTEXITCODE){throw "Помилка створення $db"}}
 }
} finally {$env:PGPASSWORD=$previousPgPassword}
