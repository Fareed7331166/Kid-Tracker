<#
  One-time install of every Node dependency in the repo.
  Run from the repo root:   powershell -ExecutionPolicy Bypass -File scripts\setup.ps1
#>
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

function Need($cmd, $hint) {
  if (-not (Get-Command $cmd -ErrorAction SilentlyContinue)) { throw "Missing '$cmd'. $hint" }
}
Need node  "Install Node.js 20 or 22 LTS from https://nodejs.org"
Need npm   "Comes with Node.js"
Need java  "Install JDK 21 (Android Studio's bundled JBR works) and add it to PATH"
Need git   "Install Git from https://git-scm.com"

Write-Host "node $(node --version) | npm $(npm --version)"
java -version

if (-not (Get-Command firebase -ErrorAction SilentlyContinue)) {
  Write-Host "Installing Firebase CLI..."
  npm install -g firebase-tools
}

foreach ($dir in @("firebase\functions", "firebase\scripts", "firebase\tests", "web-admin")) {
  Write-Host "`n== npm install in $dir"
  Push-Location (Join-Path $root $dir)
  npm install
  Pop-Location
}

Write-Host "`n== Building Cloud Functions"
Push-Location (Join-Path $root "firebase\functions"); npm run build; Pop-Location

$envFile = Join-Path $root "web-admin\.env"
if (-not (Test-Path $envFile)) {
  Copy-Item (Join-Path $root "web-admin\.env.example") $envFile
  (Get-Content $envFile) -replace "VITE_USE_EMULATORS=false", "VITE_USE_EMULATORS=true" | Set-Content $envFile
  Write-Host "Created web-admin\.env (emulator mode). Add VITE_GOOGLE_MAPS_API_KEY for the live map."
}

Write-Host "`nSetup complete. Next: scripts\start-dev.ps1"
