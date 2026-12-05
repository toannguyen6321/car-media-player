# Copy Claude Code sessions + memory of this project from ~/.claude into the repo (run before commit).
$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$key = ($repo -replace '[^A-Za-z0-9]', '-')
$src = Join-Path $env:USERPROFILE ".claude\projects\$key"
if (-not (Test-Path $src)) { throw "Not found: $src" }

$dstSessions = Join-Path $PSScriptRoot 'sessions'
$dstMemory = Join-Path $PSScriptRoot 'memory'
New-Item -ItemType Directory -Force $dstSessions, $dstMemory | Out-Null

Copy-Item (Join-Path $src '*.jsonl') $dstSessions -Force
if (Test-Path (Join-Path $src 'memory')) {
    Copy-Item (Join-Path $src 'memory\*') $dstMemory -Recurse -Force
}
Write-Host "Saved sessions + memory from $src"
