param([string]$ToolchainRoot=(Join-Path (Split-Path $PSScriptRoot -Parent) 'toolchain'))
$ErrorActionPreference='Stop'
function Tool([string]$n,[string]$r){$f=Get-ChildItem -LiteralPath $r -Recurse -File -Filter $n | Select-Object -First 1;if(!$f){throw "Missing $n"};$f.FullName}
$java=Tool java.exe (Join-Path $ToolchainRoot 'jdk')
$javac=Tool javac.exe (Join-Path $ToolchainRoot 'jdk')
$android=Tool android.jar (Join-Path $ToolchainRoot 'platform')
$stage=Join-Path $env:TEMP ('PhoneBoxLiteTests-'+[guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Force "$stage/classes" | Out-Null
Copy-Item -LiteralPath "$PSScriptRoot/src","$PSScriptRoot/tests","$PSScriptRoot/lib" -Destination $stage -Recurse
Copy-Item -LiteralPath $android -Destination "$stage/android.jar"
$jsonJar=Join-Path $ToolchainRoot 'json-test.jar'
$tests=@('GeometryTest','ControlTest','FormatTest','RuntimeTest','AiTest','AdvancedTest','MonitorTest','DiagnosticsTest','ScenesTest','CompatTest','OrientationTest')
$cp="$stage/android.jar;$stage/lib/zxing-core-3.5.3.jar"
$runCp="$stage/classes;$stage/android.jar"
if(!(Test-Path -LiteralPath $jsonJar)){throw "Missing json-test.jar; full regression requires org.json test dependency."}
if(Test-Path -LiteralPath $jsonJar){
    Copy-Item -LiteralPath $jsonJar -Destination "$stage/json-test.jar"
    $tests+=@('LayoutTest','WeatherTest','MediaProgressTest','PomodoroTest','DisplayGuardTest','AirQualityTest','DeskToolsTest','StocksTest','SkyTest','DeckControlsTest','PowerSequenceTest','UpdaterTest','LanDiscoveryTest')
    $cp="$stage/json-test.jar;$cp"
    $runCp="$stage/classes;$stage/json-test.jar;$stage/android.jar"
}
$files=@(Get-ChildItem "$stage/src" -Recurse -Filter '*.java' | ForEach-Object FullName)+@($tests | ForEach-Object {"$stage/tests/$_.java"})
& $javac -encoding UTF-8 -cp $cp -d "$stage/classes" @files
if($LASTEXITCODE -ne 0){throw 'test compile failed'}
foreach($test in $tests){& $java -cp $runCp "cn.duhang.phoneboxlite.$test";if($LASTEXITCODE -ne 0){throw "$test failed"}}
