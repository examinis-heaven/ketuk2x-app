$ErrorActionPreference = "Stop"

$Sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "C:\Android\Tools\sdk" }
$BuildTools = Join-Path $Sdk "build-tools\35.0.0"
$AndroidJar = Join-Path $Sdk "platforms\android-35\android.jar"

$Aapt2 = Join-Path $BuildTools "aapt2.exe"
$D8 = Join-Path $BuildTools "d8.bat"
$ZipAlign = Join-Path $BuildTools "zipalign.exe"
$ApkSigner = Join-Path $BuildTools "apksigner.bat"

$Root = $PSScriptRoot
$BuildDir = Join-Path $Root "build"
$ResFlatDir = Join-Path $BuildDir "res_flat"
$GenDir = Join-Path $BuildDir "gen"
$ObjDir = Join-Path $BuildDir "obj"
$DexDir = Join-Path $BuildDir "dex"
$OutDir = Join-Path $Root "dist"

if (Test-Path $BuildDir) { Remove-Item -Recurse -Force $BuildDir }
New-Item -ItemType Directory -Force -Path $ResFlatDir, $GenDir, $ObjDir, $DexDir, $OutDir | Out-Null

$Manifest = Join-Path $Root "app\src\main\AndroidManifest.xml"
$ResDir = Join-Path $Root "app\src\main\res"
$JavaDir = Join-Path $Root "app\src\main\java"

Write-Host "[1/6] Compiling resources with aapt2..."
& $Aapt2 compile --dir $ResDir -o (Join-Path $ResFlatDir "res.zip")
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Host "[2/6] Linking resources & generating R.java..."
$UnsignedApk = Join-Path $BuildDir "unsigned.apk"
& $Aapt2 link `
    -I $AndroidJar `
    --manifest $Manifest `
    --java $GenDir `
    --min-sdk-version 24 `
    --target-sdk-version 35 `
    -o $UnsignedApk `
    (Join-Path $ResFlatDir "res.zip")
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Host "[3/6] Compiling Java sources..."
$JavaFiles = @(
    Get-ChildItem -Path $JavaDir -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
    Get-ChildItem -Path $GenDir -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
)
& javac --release 11 -g:none -classpath $AndroidJar -d $ObjDir $JavaFiles
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Host "[4/6] Shrinking & converting bytecode to DEX with R8 (--release)..."
$ClassFiles = Get-ChildItem -Path $ObjDir -Recurse -Filter "*.class" | ForEach-Object { $_.FullName }
$R8Jar = Join-Path $BuildTools "lib\d8.jar"
$PgConf = Join-Path $Root "proguard-rules.pro"
& java -cp $R8Jar com.android.tools.r8.R8 --release --min-api 24 --lib $AndroidJar --pg-conf $PgConf --output $DexDir $ClassFiles
if ($LASTEXITCODE -ne 0) { throw "R8 failed" }

Write-Host "[5/6] Packaging classes.dex into APK..."
$ClassesDex = Join-Path $DexDir "classes.dex"
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$Zip = [System.IO.Compression.ZipFile]::Open($UnsignedApk, [System.IO.Compression.ZipArchiveMode]::Update)
try {
    [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
        $Zip,
        $ClassesDex,
        "classes.dex",
        [System.IO.Compression.CompressionLevel]::Optimal
    ) | Out-Null
} finally {
    $Zip.Dispose()
}

$AlignedApk = Join-Path $BuildDir "aligned.apk"
& $ZipAlign -f -p 4 $UnsignedApk $AlignedApk
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

Write-Host "[6/6] Signing APK..."
$Keystore = Join-Path $Root "debug.keystore"
if (-not (Test-Path $Keystore)) {
    & keytool -genkeypair -v `
        -keystore $Keystore `
        -storepass android `
        -alias ketuk2x `
        -keypass android `
        -keyalg RSA `
        -keysize 2048 `
        -validity 10000 `
        -dname "CN=Ketuk2x,O=ShortDroid,C=ID"
    if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
}

$FinalApk = Join-Path $OutDir "Ketuk2x-v0.0.4.apk"
& $ApkSigner sign `
    --ks $Keystore `
    --ks-pass pass:android `
    --key-pass pass:android `
    --ks-key-alias ketuk2x `
    --v1-signing-enabled false `
    --v2-signing-enabled true `
    --v3-signing-enabled false `
    --out $FinalApk `
    $AlignedApk
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

$Size = (Get-Item $FinalApk).Length
$SizeKB = [math]::Round($Size / 1024, 2)
Write-Host ""
Write-Host "BUILD SUCCESS: $FinalApk ($Size bytes / $SizeKB KB)"
