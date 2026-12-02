$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot
$frontend=Join-Path $root 'frontend'
$port=5176
if($env:PM_WEB_PORT){
    if(![int]::TryParse($env:PM_WEB_PORT,[ref]$port) -or $port -lt 1 -or $port -gt 65535){
        throw 'PM_WEB_PORT must be a valid TCP port.'
    }
}
$url="http://127.0.0.1:${port}/"
$listeners=@(Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue |
    Where-Object LocalAddress -In '127.0.0.1','0.0.0.0','::')
foreach($listener in $listeners){
    $process=Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)"
    if($process.Name -eq 'node.exe' -and $process.CommandLine -and
       $process.CommandLine.IndexOf("$frontend\node_modules\",[StringComparison]::OrdinalIgnoreCase) -ge 0 -and
       $process.CommandLine -match '[\\/]vite[\\/]bin[\\/]vite\.js'){
        Write-Host "Frontend already running at $url (PID $($listener.OwningProcess))."
        exit 0
    }
}
if($listeners.Count){throw "Port $port is already occupied. Choose another port with PM_WEB_PORT."}
if (Test-Path "$root/.local/node/node.exe"){$env:Path="$root/.local/node;$env:Path"}
Set-Location $frontend
if (!(Test-Path node_modules)){npm.cmd ci; if ($LASTEXITCODE){exit $LASTEXITCODE}}
npm.cmd run dev
exit $LASTEXITCODE
