param(
    [Parameter(Mandatory=$true)][string]$Device,
    [double]$DurationMinutes=60,
    [int]$IntervalSeconds=60,
    [string]$OutputCsv=(Join-Path $PSScriptRoot ('performance-results/phonebox-'+(Get-Date -Format 'yyyyMMdd-HHmmss')+'.csv'))
)
$ErrorActionPreference='Stop'
if($DurationMinutes -le 0 -or $IntervalSeconds -lt 5){throw 'Duration must be positive and interval at least 5 seconds'}
$app='cn.duhang.phoneboxlite'
function DeviceShell([string[]]$argsList){$r=& adb -s $Device shell @argsList 2>$null;if($LASTEXITCODE -ne 0){return @()};return @($r)}
if((& adb -s $Device get-state 2>$null) -ne 'device'){throw 'ADB device not authorized'}
$outDir=Split-Path -Parent $OutputCsv;if($outDir){New-Item -ItemType Directory -Path $outDir -Force | Out-Null}
$end=(Get-Date).AddMinutes($DurationMinutes)
$sample=0
do{
    $mem=DeviceShell @('dumpsys','meminfo',$app)
    $pss=$null;foreach($l in $mem){if($l -match '^\s*TOTAL\s+(\d+)'){ $pss=[long]$Matches[1];break }elseif($l -match '^\s*TOTAL PSS:\s*(\d+)'){$pss=[long]$Matches[1];break}}
    $cpu=$null;foreach($l in (DeviceShell @('dumpsys','cpuinfo'))){if($l -match '^\s*([\d.]+)%\s+\d+/cn\.duhang\.phoneboxlite:'){$cpu=[double]$Matches[1];break}}
    $temp=$null;$battery=$null;foreach($l in (DeviceShell @('dumpsys','battery'))){if($l -match '^\s*temperature:\s*(-?\d+)'){$temp=[int]$Matches[1]/10.0};if($l -match '^\s*level:\s*(\d+)'){$battery=[int]$Matches[1]}}
    $pidValue=$null;foreach($l in (DeviceShell @('ps'))){if($l -match '^\S+\s+(\d+)\s+.*\s+cn\.duhang\.phoneboxlite\s*$'){$pidValue=[int]$Matches[1];break}}
    # Old Android's Dalvik GC messages are PID-scoped; only emit a rolling-buffer count, never raw log content.
    $gc=$null;if($pidValue){$logs=& adb -s $Device logcat -d -v brief -s dalvikvm art 2>$null;if($LASTEXITCODE -eq 0){$gc=@($logs | Where-Object {$_ -match "\(\s*$pidValue\s*\).*\bGC\b"}).Count}}
    $focus='unknown';foreach($l in (DeviceShell @('dumpsys','window','windows'))){if($l -match 'mCurrentFocus='){$focus=if($l -match 'cn\.duhang\.phoneboxlite'){'app'}elseif($l -match 'Keyguard'){'locked'}else{'other'};break}}
    $row=[pscustomobject]@{Time=(Get-Date).ToString('o');AppPid=$pidValue;Foreground=$focus;PssKB=$pss;CpuPercent=$cpu;BatteryTempC=$temp;BatteryPercent=$battery;GcLogBufferCount=$gc}
    if($sample -eq 0){$row | Export-Csv -LiteralPath $OutputCsv -NoTypeInformation -Encoding utf8}else{$row | Export-Csv -LiteralPath $OutputCsv -NoTypeInformation -Encoding utf8 -Append}
    $row | Format-Table -AutoSize;$sample++
    if((Get-Date).AddSeconds($IntervalSeconds) -gt $end){break};Start-Sleep -Seconds $IntervalSeconds
}while((Get-Date) -lt $end)
Write-Host "Collected $sample sample(s): $OutputCsv. GC is a ring-buffer count, not total collections; CPU is a sampled dumpsys value. No app settings changed."
