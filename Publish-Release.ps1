param(
    [string]$ToolchainRoot=(Join-Path (Split-Path $PSScriptRoot -Parent) 'toolchain'),
    [string]$OutputDirectory=(Join-Path $PSScriptRoot 'dist'),
    [switch]$SkipBuild
)
$ErrorActionPreference='Stop'
function Check-Exit($message){if($LASTEXITCODE -ne 0){throw "$message ($LASTEXITCODE)"}}
$manifest=[xml](Get-Content -LiteralPath "$PSScriptRoot/AndroidManifest.xml" -Raw)
$ns='http://schemas.android.com/apk/res/android'
$version=$manifest.DocumentElement.GetAttribute('versionName',$ns)
$code=$manifest.DocumentElement.GetAttribute('versionCode',$ns)
if($version -notmatch '^\d+\.\d+\.\d+$' -or $code -notmatch '^\d+$'){throw 'Invalid manifest version'}
$name="PhoneBox-Lite-$version"
if(!$SkipBuild){
    & "$PSScriptRoot/test-windows.ps1" -ToolchainRoot $ToolchainRoot
    Check-Exit 'Unit tests failed'
    & "$PSScriptRoot/build-windows.ps1" -ToolchainRoot $ToolchainRoot
    Check-Exit 'Build failed'
}
$apk=Join-Path $PSScriptRoot "dist/$name.apk"
if(!(Test-Path -LiteralPath $apk -PathType Leaf)){throw "Missing $apk"}
$aapt=(Get-ChildItem -LiteralPath (Join-Path $ToolchainRoot 'build-tools') -Recurse -Filter aapt.exe -File | Select-Object -First 1).FullName
$java=(Get-ChildItem -LiteralPath (Join-Path $ToolchainRoot 'jdk') -Recurse -Filter java.exe -File | Select-Object -First 1).FullName
if(!$aapt -or !$java){throw 'Toolchain not found'}
# aapt on Windows cannot always read an absolute path containing non-ASCII characters.
$verifyDir=Join-Path $env:TEMP ('PhoneBoxLiteVerify-'+[guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $verifyDir | Out-Null
$verifyApk=Join-Path $verifyDir "$name.apk"
Copy-Item -LiteralPath $apk -Destination $verifyApk
$badging=& $aapt dump badging $verifyApk;Check-Exit 'APK metadata read failed'
$package=$badging | Where-Object {$_ -like 'package:*'} | Select-Object -First 1
if(!$package -or $package -notmatch "name='cn\.duhang\.phoneboxlite'" -or $package -notmatch ("versionCode='"+$code+"'") -or $package -notmatch ("versionName='"+[regex]::Escape($version)+"'")){throw 'APK and manifest versions do not match'}
& $java -jar (Join-Path (Split-Path $aapt) 'lib/apksigner.jar') verify --verbose --min-sdk-version 21 $verifyApk
Check-Exit 'APK signature verification failed'
$hash=(Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash.ToLowerInvariant()
$line="$hash  $name.apk"
$stage=Join-Path $env:TEMP ('PhoneBoxLiteRelease-'+[guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $stage | Out-Null
$required=@('src','res','lib','licenses','tests','AndroidManifest.xml','build-windows.ps1','test-windows.ps1','build.sh','Install-PhoneBox-Lite.cmd','Install-PhoneBox-Lite.ps1','README.md','Publish-Release.ps1','Measure-PhoneBox-Lite.ps1')
foreach($n in $required){if(!(Test-Path -LiteralPath "$PSScriptRoot/$n")){throw "Missing release input $n"};Copy-Item -LiteralPath "$PSScriptRoot/$n" -Destination $stage -Recurse}
foreach($n in @('TEST-REPORT.md','README_CN.md','CHANGELOG.md','LICENSE','SECURITY.md')){if(Test-Path -LiteralPath "$PSScriptRoot/$n"){Copy-Item -LiteralPath "$PSScriptRoot/$n" -Destination $stage}}
Copy-Item -LiteralPath $apk -Destination "$stage/$name.apk"
$line | Set-Content -LiteralPath "$stage/SHA256SUMS.txt" -Encoding ascii
$zip=Join-Path $env:TEMP ("$name-"+[guid]::NewGuid().ToString('N')+'.zip')
Compress-Archive -LiteralPath @(Get-ChildItem -LiteralPath $stage | ForEach-Object FullName) -DestinationPath $zip -CompressionLevel Optimal
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive=[IO.Compression.ZipFile]::OpenRead($zip)
try{
    foreach($e in $archive.Entries){if($e.FullName -match '(?i)(^|[/\\])(signing|dist|\.git)([/\\]|$)|\.(p12|pfx|jks|keystore)$|password\.txt$'){throw 'Private/build material in release ZIP'}}
    $entry=$archive.GetEntry("$name.apk");$sum=$archive.GetEntry('SHA256SUMS.txt')
    if(!$entry -or !$sum){throw 'Missing APK/checksum in ZIP'}
    $stream=$entry.Open();try{$actual=(Get-FileHash -InputStream $stream -Algorithm SHA256).Hash.ToLowerInvariant()}finally{$stream.Dispose()}
    $reader=[IO.StreamReader]::new($sum.Open());try{$check=$reader.ReadToEnd().Trim()}finally{$reader.Dispose()}
    if($actual -ne $hash -or $check -ne $line){throw 'ZIP checksum mismatch'}
}finally{$archive.Dispose()}
New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null
$out=(Resolve-Path -LiteralPath $OutputDirectory).Path
if((Resolve-Path -LiteralPath $apk).Path -ne (Join-Path $out "$name.apk")){Copy-Item -LiteralPath $apk -Destination "$out/$name.apk" -Force}
Copy-Item -LiteralPath $zip -Destination "$out/$name.zip" -Force
$line | Set-Content -LiteralPath "$out/SHA256SUMS-$version.txt" -Encoding ascii
$line | Set-Content -LiteralPath "$PSScriptRoot/dist/SHA256SUMS.txt" -Encoding ascii
if((Join-Path $PSScriptRoot "$name.apk") -ne (Resolve-Path -LiteralPath $apk).Path){Copy-Item -LiteralPath $apk -Destination "$PSScriptRoot/$name.apk" -Force;$line | Set-Content -LiteralPath "$PSScriptRoot/SHA256SUMS.txt" -Encoding ascii}
Write-Host "Release $version (code $code): $out/$name.apk and $out/$name.zip"
Write-Host "SHA256: $hash"
