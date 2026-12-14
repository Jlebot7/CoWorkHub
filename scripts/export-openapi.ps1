param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$OutFile = "docs/openapi.json"
)

$ErrorActionPreference = "Stop"
$dir = Split-Path -Parent $OutFile
if ($dir -and -not (Test-Path $dir)) {
    New-Item -ItemType Directory -Path $dir -Force | Out-Null
}

$json = Invoke-RestMethod -Uri "$BaseUrl/v3/api-docs" -Method Get
$json | ConvertTo-Json -Depth 100 | Set-Content -Path $OutFile -Encoding UTF8
Write-Host "OpenAPI exportado correctamente en $OutFile"
