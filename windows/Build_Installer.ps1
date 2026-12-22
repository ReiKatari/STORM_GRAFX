# STORM GRAFX - Automated Production Windows & Installer Build Pipeline (STORM INSTALLER Standard)
$ErrorActionPreference = "Stop"
Remove-Item Env:Platform -ErrorAction SilentlyContinue
[System.Diagnostics.Process]::GetCurrentProcess().PriorityClass = [System.Diagnostics.ProcessPriorityClass]::BelowNormal

$scriptDir = $PSScriptRoot
if (-not $scriptDir) { $scriptDir = "F:\STORM GRAFX\windows" }
$repoRoot = Split-Path -Parent $scriptDir
$desktopProj = Join-Path $scriptDir "src\StormGrafx.Desktop\StormGrafx.Desktop.csproj"
$installerProjDir = Join-Path $scriptDir "installer"
$installerProj = Join-Path $installerProjDir "StormGrafx.Installer.csproj"
$publishDir = Join-Path $scriptDir "src\StormGrafx.Desktop\publish\win-x64"
$nativeBuildDir = Join-Path $repoRoot "core\build_win"
$filesDir = Join-Path $repoRoot "Files"
$releasesDir = Join-Path $repoRoot "releases"

if (-not (Test-Path $filesDir)) { New-Item -ItemType Directory -Path $filesDir -Force | Out-Null }
if (-not (Test-Path $releasesDir)) { New-Item -ItemType Directory -Path $releasesDir -Force | Out-Null }

$appVersion = "1.10.14"
try {
    [xml]$appProjXml = Get-Content $desktopProj
    $verFromProj = ($appProjXml.Project.PropertyGroup | ForEach-Object { $_.Version } | Where-Object { $_ } | Select-Object -First 1)
    if ($verFromProj) { $appVersion = [string]$verFromProj }
} catch { }

Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "   STORM GRAFX $appVersion - STORM INSTALLER PIPELINE" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan

$setupExeName = "STORM_GRAFX_${appVersion}_Setup.exe"
$setupExeReleases = Join-Path $releasesDir $setupExeName
$portableZipReleases = Join-Path $releasesDir "STORM_GRAFX_${appVersion}_Windows.zip"

# Step 0: Close running instances
Write-Host "[0/5] Closing running STORM GRAFX / StormInstaller instances..." -ForegroundColor Yellow
Get-Process "STORM GRAFX", "StormGrafx", "StormInstaller" -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
Start-Sleep -Milliseconds 500

# Step 1: Publish Windows Desktop App (Low-CPU -m:2)
Write-Host "[1/5] Publishing StormGrafx.Desktop (win-x64 self-contained, Low-CPU -m:2)..." -ForegroundColor Yellow
if (Test-Path $publishDir) { Remove-Item $publishDir -Recurse -Force -ErrorAction SilentlyContinue }
dotnet publish $desktopProj -c Release -r win-x64 --self-contained true -o $publishDir -m:2 /nr:false
if ($LASTEXITCODE -ne 0) { throw "dotnet publish StormGrafx.Desktop failed (rc=$LASTEXITCODE)" }

$desktopExe = Join-Path $publishDir "STORM GRAFX.exe"
if (-not (Test-Path $desktopExe)) {
    throw "Error: STORM GRAFX.exe was not created in $publishDir!"
}

# Deploy & verify ALL 5 freshly built Win64 native DLLs
$nativeDlls = @(
    "storm_grafx_core.dll",
    "storm_engine_pce.dll",
    "storm_engine_pcfx.dll",
    "storm_engine_q88.dll",
    "storm_engine_np2.dll"
)
foreach ($dllName in $nativeDlls) {
    $srcDll = Join-Path $nativeBuildDir $dllName
    $dstDll = Join-Path $publishDir $dllName
    if (Test-Path $srcDll) {
        Copy-Item $srcDll $dstDll -Force
    }
    if (-not (Test-Path $dstDll)) {
        throw "CRITICAL ERROR: Required native DLL missing from publish dir: $dstDll"
    }
}

# Include VC++ CRT redistributable DLLs if available for standalone portable execution
$vcRedistDir = Get-ChildItem "C:\Program Files\Microsoft Visual Studio\*\*\VC\Redist\MSVC\*\x64\Microsoft.VC*.CRT" -Directory -ErrorAction SilentlyContinue | Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
if ($vcRedistDir -and (Test-Path $vcRedistDir)) {
    Copy-Item (Join-Path $vcRedistDir "*.dll") $publishDir -Force -ErrorAction SilentlyContinue
}

# Step 2: Locate STORM TEAM Master Certificate & signtool
Write-Host "[2/5] Signing desktop binaries with STORM TEAM Master Certificate..." -ForegroundColor Yellow
$signtool = (Get-ChildItem "C:\Program Files (x86)\Windows Kits\10\bin\*\x64\signtool.exe" -ErrorAction SilentlyContinue | Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName)
if (-not $signtool -or -not (Test-Path $signtool)) {
    $signtool = "C:\Program Files (x86)\Windows Kits\10\bin\10.0.26100.0\x64\signtool.exe"
}

$cert = $null
$trustedThumb = "D996584B7CA0B17D2A348D321D06F1071CA46E58"

foreach ($loc in @('CurrentUser', 'LocalMachine')) {
    if ($cert) { break }
    try {
        $store = [System.Security.Cryptography.X509Certificates.X509Store]::new('My', $loc)
        $store.Open('ReadOnly')
        if ($trustedThumb) {
            $cert = $store.Certificates | Where-Object { $_.HasPrivateKey -and $_.Thumbprint -eq $trustedThumb } | Select-Object -First 1
        }
        if (-not $cert) {
            $cert = $store.Certificates | Where-Object { $_.HasPrivateKey -and $_.Subject -like "*CN=STORM TEAM*" } | Select-Object -First 1
        }
        $store.Close()
    } catch { }
}
$pfxPath = "F:\STORM ALL PROJECTS\.storm-secrets\STORM_TEAM.pfx"
$propsPath = "F:\STORM ALL PROJECTS\.storm-secrets\storm_signing.properties"
$pfxPass = $null
if (-not $cert -and (Test-Path $pfxPath)) {
    if (Test-Path $propsPath) {
        $lines = Get-Content $propsPath
        foreach ($l in $lines) {
            if ($l -match '^STORM_PFX_PASSWORD=(.+)$') { $pfxPass = $matches[1].Trim() }
        }
    }
    if ($pfxPass) {
        $cert = [System.Security.Cryptography.X509Certificates.X509Certificate2]::new($pfxPath, $pfxPass, [System.Security.Cryptography.X509Certificates.X509KeyStorageFlags]::Exportable)
    }
}
if (-not $cert) {
    throw "CRITICAL ERROR: STORM TEAM Master Certificate (CN=STORM TEAM) not found!"
}
$certThumb = $cert.Thumbprint
Write-Host "  -> Master Certificate: $($cert.Subject) [$certThumb]" -ForegroundColor Green

# Export public CER into Files/ (and enforce ONLY STORM_Certificate.cer inside Files/)
Get-ChildItem $filesDir -File -ErrorAction SilentlyContinue | Where-Object { $_.Name -ne "STORM_Certificate.cer" } | Remove-Item -Force -ErrorAction SilentlyContinue
$cerFiles = Join-Path $filesDir "STORM_Certificate.cer"
$cerInstaller = Join-Path $installerProjDir "STORM_Certificate.cer"
[System.IO.File]::WriteAllBytes($cerFiles, $cert.Export([System.Security.Cryptography.X509Certificates.X509ContentType]::Cert))
Copy-Item $cerFiles $cerInstaller -Force
Copy-Item $cerFiles (Join-Path $publishDir "STORM_Certificate.cer") -Force

function Invoke-StormSign([string]$FilePath) {
    $tsUrls = @(
        "http://timestamp.digicert.com",
        "http://timestamp.sectigo.com",
        "http://tsa.starfieldtech.com"
    )
    $signed = $false
    foreach ($ts in $tsUrls) {
        for ($attempt = 1; $attempt -le 2; $attempt++) {
            if (Test-Path $signtool) {
                if ($pfxPass -and (Test-Path $pfxPath)) {
                    & $signtool sign /fd SHA256 /tr $ts /td SHA256 /d "STORM GRAFX" /du "https://github.com/ReiKatari/STORM_GRAFX" /f $pfxPath /p $pfxPass $FilePath
                } else {
                    & $signtool sign /fd SHA256 /tr $ts /td SHA256 /d "STORM GRAFX" /du "https://github.com/ReiKatari/STORM_GRAFX" /sha1 $certThumb $FilePath
                }
                if ($LASTEXITCODE -eq 0) { $signed = $true; break }
            } else {
                $res = Set-AuthenticodeSignature -FilePath $FilePath -Certificate $cert -HashAlgorithm SHA256 -TimestampServer $ts
                if ($res.Status -eq [System.Management.Automation.SignatureStatus]::Valid) { $signed = $true; break }
            }
            Start-Sleep -Milliseconds 500
        }
        if ($signed) { break }
    }
    if (-not $signed) {
        Write-Warning "Timestamp signing failed for $FilePath, signing without timestamp..."
        if (Test-Path $signtool) {
            if ($pfxPass -and (Test-Path $pfxPath)) {
                & $signtool sign /fd SHA256 /d "STORM GRAFX" /du "https://github.com/ReiKatari/STORM_GRAFX" /f $pfxPath /p $pfxPass $FilePath
            } else {
                & $signtool sign /fd SHA256 /d "STORM GRAFX" /du "https://github.com/ReiKatari/STORM_GRAFX" /sha1 $certThumb $FilePath
            }
        } else {
            Set-AuthenticodeSignature -FilePath $FilePath -Certificate $cert -HashAlgorithm SHA256 | Out-Null
        }
    }
}

# Fast-build: freshly published files have no Zone.Identifier
Invoke-StormSign $desktopExe
if (Test-Path (Join-Path $publishDir "STORM GRAFX.dll")) { Invoke-StormSign (Join-Path $publishDir "STORM GRAFX.dll") }
foreach ($dllName in $nativeDlls) {
    Invoke-StormSign (Join-Path $publishDir $dllName)
}

# Step 3: Package Portable ZIP into releases/ ONLY
Write-Host "[3/5] Packaging Portable ZIP into releases/..." -ForegroundColor Yellow
if (Test-Path $portableZipReleases) { Remove-Item $portableZipReleases -Force }
$sevenZip = @("F:\STORM SWITCH BOX\tools\7z.exe", "C:\Program Files\7-Zip\7z.exe") | Where-Object { Test-Path $_ } | Select-Object -First 1
if ($sevenZip) {
    & $sevenZip a -tzip -mx=7 -mmt=2 $portableZipReleases "$publishDir\*"
    if ($LASTEXITCODE -ne 0) { throw "7z packaging failed (rc=$LASTEXITCODE)" }
} else {
    Compress-Archive -Path "$publishDir\*" -DestinationPath $portableZipReleases -Force
}

# Step 4: Publish Single-File WinForms StormInstaller (840x580 UI, 12 languages, 11 themes)
Write-Host "[4/5] Building StormInstaller..." -ForegroundColor Yellow
if (Test-Path (Join-Path $installerProjDir "bin")) { Remove-Item (Join-Path $installerProjDir "bin") -Recurse -Force -ErrorAction SilentlyContinue }
if (Test-Path (Join-Path $installerProjDir "obj")) { Remove-Item (Join-Path $installerProjDir "obj") -Recurse -Force -ErrorAction SilentlyContinue }

$env:STORM_CERT_PATH = $cerFiles
$env:STORM_PAYLOAD_ZIP = $portableZipReleases
dotnet publish $installerProj -c Release -r win-x64 --self-contained true -p:PublishSingleFile=true -p:IncludeNativeLibrariesForSelfExtract=true -p:EnableCompressionInSingleFile=true -m:2 /nr:false
if ($LASTEXITCODE -ne 0) { throw "dotnet publish StormGrafx.Installer failed (rc=$LASTEXITCODE)" }

$publishedInstaller = Join-Path $installerProjDir "bin\Release\net10.0-windows\win-x64\publish\StormInstaller.exe"
if (-not (Test-Path $publishedInstaller)) {
    throw "Error: StormInstaller.exe was not created at $publishedInstaller!"
}
Copy-Item $publishedInstaller $setupExeReleases -Force

# Step 5: Sign Setup.exe & Verify Authenticode Valid + Clean temp CER
Write-Host "[5/5] Signing Setup.exe & verifying Authenticode signature..." -ForegroundColor Yellow
Invoke-StormSign $setupExeReleases
Unblock-File $setupExeReleases -ErrorAction SilentlyContinue
if (Test-Path $cerInstaller) { Remove-Item $cerInstaller -Force -ErrorAction SilentlyContinue }

$sig = Get-AuthenticodeSignature $setupExeReleases
Write-Host "  -> Signature Status: $($sig.Status) | Signer: $($sig.SignerCertificate.Subject)" -ForegroundColor Green
Write-Host "  -> Certificate (Files):  $cerFiles" -ForegroundColor Green
Write-Host "  -> Installer (Releases): $setupExeReleases ($((Get-Item $setupExeReleases).Length) bytes)" -ForegroundColor Green
Write-Host "  -> Portable ZIP:         $portableZipReleases ($((Get-Item $portableZipReleases).Length) bytes)" -ForegroundColor Green
if ($sig.Status -ne [System.Management.Automation.SignatureStatus]::Valid) {
    throw "Signature verification failed: $($sig.Status)"
}
