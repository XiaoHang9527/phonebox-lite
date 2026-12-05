# Install the independent Lite package on the user's own Android device.
$ErrorActionPreference = 'Stop'
$apk = Join-Path $PSScriptRoot 'PhoneBox-Lite-2.3.0.apk'
if (!(Test-Path -LiteralPath $apk -PathType Leaf)) {
    $apk = Join-Path $PSScriptRoot 'dist\PhoneBox-Lite-2.3.0.apk'
}
if (!(Test-Path -LiteralPath $apk -PathType Leaf)) { throw 'PhoneBox Lite APK not found. Extract the full package first.' }
$hashfile = Join-Path (Split-Path $apk) 'SHA256SUMS.txt'
if (Test-Path -LiteralPath $hashfile) {
    $expected = ((Get-Content -LiteralPath $hashfile -TotalCount 1) -split '\s+')[0]
    if ((Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash -ne $expected) { throw 'APK checksum mismatch.' }
}
$cmd = Get-Command adb.exe -ErrorAction SilentlyContinue
$adb = if ($cmd) { $cmd.Source } elseif (Test-Path 'C:\adb\adb.exe') { 'C:\adb\adb.exe' } else { throw 'ADB not found. Install Android Platform Tools or put adb.exe in C:\adb.' }
function Read-Devices {
    @(& $adb devices -l | ForEach-Object {
        if ($_ -match '^([^\s]+)\s+device\s*(.*)$') {
            [pscustomobject]@{ Serial=$Matches[1]; Info=$Matches[2] }
        }
    })
}
$devices = Read-Devices
if ($devices.Count -eq 0) {
    $endpoint = Read-Host 'No authorized device. Enter phone Wi-Fi ADB endpoint (for example 192.168.1.194:5555) or press Enter to stop'
    if (!$endpoint) { throw 'Connect/authorize the phone first, or transfer the APK and install manually.' }
    if ($endpoint -notmatch '^(\d{1,3}\.){3}\d{1,3}(:\d{1,5})?$') { throw 'Invalid ADB endpoint.' }
    if ($endpoint -notmatch ':') { $endpoint += ':5555' }
    & $adb connect $endpoint
    Start-Sleep -Seconds 1
    $devices = Read-Devices
}
if ($devices.Count -eq 0) { throw 'No authorized device. Check USB or wireless ADB. Manual APK installation also works.' }
if ($devices.Count -gt 1) {
    for ($i=0; $i -lt $devices.Count; $i++) { Write-Host ('{0}. {1} {2}' -f ($i+1),$devices[$i].Serial,$devices[$i].Info) }
    $choice = 0
    if (![int]::TryParse((Read-Host 'Select target device number'),[ref]$choice) -or $choice -lt 1 -or $choice -gt $devices.Count) { throw 'Invalid device selection.' }
    $target = $devices[$choice-1].Serial
} else { $target = $devices[0].Serial }
$model = (& $adb -s $target shell getprop ro.product.model | Out-String).Trim()
$version = (& $adb -s $target shell getprop ro.build.version.release | Out-String).Trim()
Write-Host "Target: $model, Android $version ($target)"
if ((Read-Host 'Install PhoneBox Lite on this device? [Y/N]') -notmatch '^[Yy]$') { Write-Host 'Cancelled.'; exit 0 }
& $adb -s $target install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'Install failed. Check the phone authorization and storage.' }
& $adb -s $target shell am start -n cn.duhang.phoneboxlite/.MainActivity
if ($LASTEXITCODE -ne 0) { throw 'Installed, but could not open app. Open PhoneBox Lite on the phone.' }
Write-Host 'Installed. Open the PhoneBox desktop settings at http://127.0.0.1:8765 and scan the pairing QR using Lite.'
