$ErrorActionPreference = 'Continue'
$root = 'C:\Users\hopeautumn\Documents\Trae-CN\default\pico-lens-inspect'
$log = Join-Path $root 'emu-run.log'
function Log($m) { Add-Content -Path $log -Value "[$(Get-Date -Format 'HH:mm:ss')] $m" }

$env:ANDROID_HOME = 'C:\Users\hopeautumn\.cache\android-sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:JAVA_HOME = 'D:\JDK'
$env:Path = 'C:\Users\hopeautumn\.cache\android-sdk\platform-tools;C:\Users\hopeautumn\.cache\android-sdk\emulator;' + $env:Path
$adb = 'C:\Users\hopeautumn\.cache\android-sdk\platform-tools\adb.exe'

Set-Content -Path $log -Value "[$(Get-Date -Format 'HH:mm:ss')] start"
& $adb start-server | Out-Null
Log 'starting emulator'
& pico-cli emulator start --avd Pico_Emulator_6_2 --yes *>&1 | ForEach-Object { Log $_ }

$ok = $false
for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Seconds 5
    if (((& $adb devices) -join ' ') -match 'emulator-5554\s+device') { $ok = $true; break }
}
if (-not $ok) { Log 'ERROR: device never online'; exit 1 }
Log 'device online'
Start-Sleep -Seconds 10

& $adb -s emulator-5554 install -r (Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk') *>&1 | ForEach-Object { Log $_ }
& $adb -s emulator-5554 shell am force-stop com.example.lensinspect
& $adb -s emulator-5554 shell am start -n com.example.lensinspect/.platform.LaunchActivity *>&1 | ForEach-Object { Log $_ }
Start-Sleep -Seconds 12
& $adb -s emulator-5554 shell "pidof com.example.lensinspect" | ForEach-Object { Log "pid: $_" }

for ($i = 0; $i -lt 600; $i++) { Start-Sleep -Seconds 10 }
