param([string]$ToolchainRoot=(Join-Path (Split-Path $PSScriptRoot -Parent) 'toolchain'))
$ErrorActionPreference='Stop'
function Require-File([string]$name,[string]$root) {
    $f=Get-ChildItem -LiteralPath $root -Recurse -File -Filter $name | Select-Object -First 1
    if(!$f){throw "Missing $name under $root"}
    return $f.FullName
}
function Run([string]$exe,[string[]]$arguments) {
    & $exe @arguments
    if($LASTEXITCODE -ne 0){throw "Build step failed: $exe ($LASTEXITCODE)"}
}
$jdk=(Get-Item (Require-File 'javac.exe' (Join-Path $ToolchainRoot 'jdk'))).Directory.FullName
$bt=(Get-Item (Require-File 'aapt.exe' (Join-Path $ToolchainRoot 'build-tools'))).Directory.FullName
$platform=Require-File 'android.jar' (Join-Path $ToolchainRoot 'platform')
$stage=Join-Path $env:TEMP ('PhoneBoxLiteBuild-'+[guid]::NewGuid().ToString('N'))
$classes=Join-Path $stage 'classes'; $dex=Join-Path $stage 'dex'
New-Item -ItemType Directory -Force $stage,$classes,$dex | Out-Null
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'src'),(Join-Path $PSScriptRoot 'res'),(Join-Path $PSScriptRoot 'AndroidManifest.xml'),(Join-Path $PSScriptRoot 'lib') -Destination $stage -Recurse
Copy-Item -LiteralPath $platform -Destination (Join-Path $stage 'android.jar')
$jar=Join-Path $stage 'android.jar'
$zxing=Join-Path $stage 'lib\zxing-core-3.5.3.jar'
$signing=Join-Path $PSScriptRoot 'signing'; $dist=Join-Path $PSScriptRoot 'dist'
New-Item -ItemType Directory -Force $signing,$dist | Out-Null
$key=Join-Path $signing 'phonebox-lite.p12';$pass=Join-Path $signing 'password.txt'
if(!(Test-Path -LiteralPath $key)){
    [IO.File]::WriteAllText($pass,([guid]::NewGuid().ToString('N')+[guid]::NewGuid().ToString('N')),[Text.Encoding]::ASCII)
    Run "$jdk\keytool.exe" @('-genkeypair','-keystore',$key,'-storetype','PKCS12','-alias','phonebox-lite','-keyalg','RSA','-keysize','2048','-validity','10000','-dname','CN=PhoneBox Lite, O=Personal Utilities','-storepass:file',$pass,'-keypass:file',$pass)
}
if(!(Test-Path -LiteralPath $pass)){throw 'Signing password file missing. Restore your original private signing backup.'}
$src=@(Get-ChildItem "$stage\src" -Recurse -Filter '*.java' | ForEach-Object FullName)
Run "$jdk\javac.exe" (@('-encoding','UTF-8','-source','7','-target','7','-bootclasspath',$jar,'-cp',$zxing,'-d',$classes)+$src)
$classesJar=Join-Path $stage 'classes.jar'
Run "$jdk\jar.exe" @('cf',$classesJar,'-C',$classes,'.')
Run "$jdk\java.exe" @('-cp',"$bt\lib\d8.jar",'com.android.tools.r8.D8','--release','--min-api','21','--lib',$jar,'--output',$dex,$classesJar,$zxing)
$unsigned=Join-Path $stage 'unsigned.apk';$aligned=Join-Path $stage 'aligned.apk'
Run "$bt\aapt.exe" @('package','-f','-M',"$stage\AndroidManifest.xml",'-S',"$stage\res",'-I',$jar,'-F',$unsigned)
Push-Location $dex
try { Run "$bt\aapt.exe" @('add',$unsigned,'classes.dex') } finally { Pop-Location }
Run "$bt\zipalign.exe" @('-f','4',$unsigned,$aligned)
$manifest=[xml](Get-Content -LiteralPath "$PSScriptRoot/AndroidManifest.xml" -Raw)
$version=$manifest.DocumentElement.GetAttribute('versionName','http://schemas.android.com/apk/res/android')
if($version -notmatch '^\d+\.\d+\.\d+$'){throw 'Invalid manifest version'}
$name="PhoneBox-Lite-$version.apk"
$apk=Join-Path $dist $name
Run "$jdk\java.exe" @('-jar',"$bt\lib\apksigner.jar",'sign','--ks',$key,'--ks-key-alias','phonebox-lite','--ks-pass',"file:$pass",'--min-sdk-version','21','--v1-signing-enabled','true','--v2-signing-enabled','true','--v4-signing-enabled','false','--out',$apk,$aligned)
Run "$jdk\java.exe" @('-jar',"$bt\lib\apksigner.jar",'verify','--verbose','--min-sdk-version','21',$apk)
$hash=(Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash.ToLowerInvariant()
"$hash  $name" | Set-Content -LiteralPath (Join-Path $dist 'SHA256SUMS.txt') -Encoding ascii
Write-Host "APK: $apk"
