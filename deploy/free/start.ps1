param([string]$WorkspaceRoot = 'C:\hnvWeb')
$ErrorActionPreference = 'Stop'
$backendRoot = Join-Path $WorkspaceRoot 'backend'
$jar = Join-Path $backendRoot 'build\libs\hnv-0.0.1-SNAPSHOT.jar'
$tool = Join-Path $env:LOCALAPPDATA 'HnVPractice\cloudflared.exe'
$java = 'C:\Program Files\Java\jdk-21.0.12\bin\java.exe'
foreach ($required in @($jar, $tool, $java, (Join-Path $WorkspaceRoot '.env'))) {
  if (-not (Test-Path -LiteralPath $required)) { throw "Required local file is missing: $required" }
}
$runtime = Join-Path $backendRoot 'build\free-deployment'
New-Item -ItemType Directory -Path $runtime -Force | Out-Null
$stateFile = Join-Path $runtime 'state.json'
if (Test-Path -LiteralPath $stateFile) {
  $state = Get-Content -LiteralPath $stateFile -Raw | ConvertFrom-Json
  $api = Get-CimInstance Win32_Process -Filter "ProcessId=$($state.apiPid)" -ErrorAction SilentlyContinue
  $tunnel = Get-CimInstance Win32_Process -Filter "ProcessId=$($state.tunnelPid)" -ErrorAction SilentlyContinue
  if ($api.CommandLine -like '*--server.port=18082*' -and $tunnel.ExecutablePath -eq $tool) {
    Write-Output "Already running: $($state.tunnelUrl)"
    return
  }
  if ($api -or $tunnel) { throw 'Only part of the recorded deployment is running. Inspect it before starting another tunnel.' }
}
if (Get-NetTCPConnection -State Listen -LocalPort 18082 -ErrorAction SilentlyContinue) {
  throw 'Port 18082 is already in use; no existing process was stopped.'
}
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$tunnelLog = Join-Path $runtime "tunnel-$stamp.log"
$tunnel = Start-Process -FilePath $tool -ArgumentList 'tunnel','--url','http://127.0.0.1:18082','--no-autoupdate','--loglevel','info' -WindowStyle Hidden -RedirectStandardOutput (Join-Path $runtime "tunnel-$stamp.stdout.log") -RedirectStandardError $tunnelLog -PassThru
$deadline = (Get-Date).AddSeconds(45)
$publicUrl = ''
while ((Get-Date) -lt $deadline) {
  if ($tunnel.HasExited) { throw "Tunnel stopped; inspect $tunnelLog" }
  if (Test-Path -LiteralPath $tunnelLog) {
    $publicUrl = [regex]::Match((Get-Content -LiteralPath $tunnelLog -Raw), 'https://[a-z0-9-]+\.trycloudflare\.com').Value
    if ($publicUrl) { break }
  }
  Start-Sleep -Milliseconds 500
}
if (-not $publicUrl) { throw "Tunnel address not ready; inspect PID $($tunnel.Id) and $tunnelLog before retrying." }
$api = Start-Process -FilePath $java -ArgumentList '-Xmx1g','-jar','build/libs/hnv-0.0.1-SNAPSHOT.jar','--spring.profiles.active=local','--server.port=18082','--server.servlet.session.cookie.name=__Host-HNVSESSION','--server.servlet.session.cookie.secure=true',"--hnv.storage.public-url=$publicUrl/media" -WorkingDirectory $backendRoot -WindowStyle Hidden -RedirectStandardOutput (Join-Path $runtime "api-$stamp.log") -RedirectStandardError (Join-Path $runtime "api-$stamp.error.log") -PassThru
$state = @{ tunnelUrl = $publicUrl; apiPid = $api.Id; tunnelPid = $tunnel.Id; created = (Get-Date).ToString('o') }
[IO.File]::WriteAllText($stateFile, ($state | ConvertTo-Json), (New-Object Text.UTF8Encoding($false)))
$ready = $false
for ($attempt = 0; $attempt -lt 40; $attempt++) {
  try {
    $response = Invoke-WebRequest -Uri 'http://127.0.0.1:18082/api/v1/public/home' -UseBasicParsing -TimeoutSec 2
    if ($response.StatusCode -eq 200) { $ready = $true; break }
  } catch { }
  Start-Sleep -Milliseconds 500
}
if (-not $ready) { throw 'API did not become ready; inspect the recorded processes and logs before retrying.' }
Write-Output "API tunnel: $publicUrl"
Write-Output 'If the address changed, update the Vercel production BACKEND_URL and redeploy.'
Write-Output "State and logs: $runtime"
