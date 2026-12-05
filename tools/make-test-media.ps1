# Generates the synthetic T05 / T27 test set (needs ffmpeg on PATH).
# Usage: powershell -ExecutionPolicy Bypass -File tools\make-test-media.ps1 -Out E:\cmp-test
# Copy the folder to the USB stick used for the Phase 00 car test (docs/09-DEVICE-REPORT.md).
param([string]$Out = "test-media")

$ErrorActionPreference = 'Stop'
New-Item -ItemType Directory -Force $Out | Out-Null
$tone = @('-f', 'lavfi', '-i', 'sine=frequency=440:duration=6')
$q = @('-hide_banner', '-loglevel', 'error', '-y')

function Run([string[]]$ffArgs) { & ffmpeg @q @ffArgs; if ($LASTEXITCODE) { throw "ffmpeg failed: $ffArgs" } }

# Required audio set (T05)
Run ($tone + @('-c:a', 'libmp3lame', '-b:a', '192k', "$Out\tone.mp3"))
Run ($tone + @('-c:a', 'aac', "$Out\tone.m4a"))
Run ($tone + @("$Out\tone.flac"))
Run ($tone + @("$Out\tone.wav"))
Run ($tone + @('-c:a', 'libvorbis', "$Out\tone.ogg"))

# Video: H.264/AAC 16:9, 4:3, and a phone-style portrait clip (stored landscape + rotation flag) for PB-20 / T27
$src = { param($size) @('-f', 'lavfi', '-i', "testsrc2=size=${size}:rate=30:duration=6") }
Run ((& $src '1280x720') + $tone + @('-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-shortest', "$Out\landscape_16x9.mp4"))
Run ((& $src '640x480') + $tone + @('-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-shortest', "$Out\video_4x3.mp4"))
Run ((& $src '1920x816') + $tone + @('-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-shortest', "$Out\cinema_21x9.mp4"))
Run (@('-display_rotation:v:0', '90', '-i', "$Out\landscape_16x9.mp4", '-c', 'copy', "$Out\portrait_rot90.mp4"))
# Anamorphic: 720x576 stored, displayed 16:9 via sample aspect ratio
Run ((& $src '720x576') + $tone + @('-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-vf', 'setsar=64/45', '-c:a', 'aac', '-shortest', "$Out\anamorphic_par.mp4"))

Get-ChildItem $Out | Select-Object Name, Length
