param([string]$WorkspaceRoot = 'C:\hnvWeb')
$ErrorActionPreference = 'Stop'
$runtime = Join-Path $WorkspaceRoot 'backend\build\free-deployment'
$stateFile = Join-Path $runtime 'state.json'
if (-not (Test-Path -LiteralPath $stateFile)) { throw 'No recorded free deployment state.' }
$state = Get-Content -LiteralPath $stateFile -Raw | ConvertFrom-Json
$tool = Join-Path $env:LOCALAPPDATA 'HnVPractice\cloudflared.exe'
$api = Get-CimInstance Win32_Process -Filter "ProcessId=$($state.apiPid)" -ErrorAction SilentlyContinue
$tunnel = Get-CimInstance Win32_Process -Filter "ProcessId=$($state.tunnelPid)" -ErrorAction SilentlyContinue
if ($api -and ($api.Name -ne 'java.exe' -or $api.CommandLine -notlike '*hnv-0.0.1-SNAPSHOT.jar*' -or $api.CommandLine -notlike '*--server.port=18082*')) { throw 'Recorded API PID belongs to another process; nothing stopped.' }
if ($tunnel -and $tunnel.ExecutablePath -ne $tool) { throw 'Recorded tunnel PID belongs to another process; nothing stopped.' }
if ($tunnel) { Stop-Process -Id $tunnel.ProcessId }
if ($api) { Stop-Process -Id $api.ProcessId }
Write-Output 'Stopped only the external practice API and tunnel. Local preview, MySQL, files and data remain.'
