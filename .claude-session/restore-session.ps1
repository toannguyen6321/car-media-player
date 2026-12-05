# Copy sessions + memory from the repo into ~/.claude on this machine (run after git pull, before starting `claude`).
$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$key = ($repo -replace '[^A-Za-z0-9]', '-')
$dst = Join-Path $env:USERPROFILE ".claude\projects\$key"
New-Item -ItemType Directory -Force $dst, (Join-Path $dst 'memory') | Out-Null

Copy-Item (Join-Path $PSScriptRoot 'sessions\*.jsonl') $dst -Force
$mem = Join-Path $PSScriptRoot 'memory'
if (Test-Path $mem) { Copy-Item (Join-Path $mem '*') (Join-Path $dst 'memory') -Recurse -Force }
Write-Host "Restored into $dst. Start Claude Code in $repo and use /resume (or: claude --continue)."
