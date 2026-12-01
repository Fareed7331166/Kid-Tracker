<#
  Starts the Firebase emulators, seeds one account per role, and runs the web portal.
  Run from the repo root:
    powershell -ExecutionPolicy Bypass -File scripts\start-dev.ps1
    powershell -ExecutionPolicy Bypass -File scripts\start-dev.ps1 -ProjectId aura-kid-track-dev   # when testing the mobile apps
  The project ID must be the same one the apps use (web .env / google-services.json).
#>
param([string]$ProjectId = "demo-aura-kid-track")
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

Push-Location (Join-Path $root "firebase\functions"); npm run build; Pop-Location

Write-Host "Starting emulators for '$ProjectId' in a new window..."
Start-Process powershell -ArgumentList "-NoExit", "-Command",
  "cd '$root\firebase'; firebase emulators:start --project $ProjectId"

Write-Host "Waiting for Firestore emulator on 127.0.0.1:8080..."
$deadline = (Get-Date).AddMinutes(3)
while (-not (Test-NetConnection 127.0.0.1 -Port 8080 -InformationLevel Quiet -WarningAction SilentlyContinue)) {
  if ((Get-Date) -gt $deadline) { throw "Emulators did not start. Check the emulator window for errors." }
  Start-Sleep -Seconds 3
}
Start-Sleep -Seconds 5  # let Auth and Functions finish loading

Write-Host "Seeding test data..."
$env:PROJECT_ID = $ProjectId
Push-Location (Join-Path $root "firebase\scripts"); node seed-emulator.mjs; Pop-Location

$envFile = Join-Path $root "web-admin\.env"
if (Test-Path $envFile) {
  $content = Get-Content $envFile
  if (-not ($content -match "^VITE_FIREBASE_PROJECT_ID=$ProjectId$")) {
    Write-Warning "web-admin\.env VITE_FIREBASE_PROJECT_ID should be '$ProjectId' (empty is fine for demo-aura-kid-track)."
  }
}

Write-Host "`nEmulator UI: http://127.0.0.1:4000"
Write-Host "Web portal:  http://localhost:5173  (password for all test accounts: Test1234!)"
Push-Location (Join-Path $root "web-admin"); npm run dev; Pop-Location
