# Builds the app and starts it in demo mode at http://localhost:8080. Press Ctrl+C to stop.
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
if (-not (Test-Path frontend/node_modules)) { npm.cmd --prefix frontend ci }
npm.cmd --prefix frontend run build
if ($LASTEXITCODE -ne 0) { throw "Frontend build failed" }
mvn -q package -DskipTests
if ($LASTEXITCODE -ne 0) { throw "Maven build failed" }
$env:DEMO_MODE = "true"
Write-Host "Starting. Open http://localhost:8080 in about 15 seconds."
java -jar target/ai-incident-assistant.jar
