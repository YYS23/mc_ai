param(
    [string]$PaperDir = "E:\aiworkspace\26.4paper",
    [string]$Version = "1.0.0"
)

$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
$SrcJava = Join-Path $Root "src\main\java"
$SrcRes = Join-Path $Root "src\main\resources"
$BuildDir = Join-Path $Root "build"
$ClassesDir = Join-Path $BuildDir "classes"
$DistDir = Join-Path $Root "dist"
$OutJar = Join-Path $DistDir "HurtTP-$Version.jar"

$Javac = "C:\Program Files\Java\jdk-25.0.5.0.3\bin\javac.exe"
$Jar = "C:\Program Files\Java\jdk-25.0.5.0.3\bin\jar.exe"
if (-not (Test-Path $Javac)) { $Javac = "javac" }
if (-not (Test-Path $Jar)) { $Jar = "jar" }

$LibDir = Join-Path $PaperDir "libraries"
if (-not (Test-Path $LibDir)) {
    throw "Paper libraries directory not found: $LibDir"
}

$CpJars = Get-ChildItem -Path $LibDir -Recurse -Filter "*.jar" | Select-Object -ExpandProperty FullName
$Classpath = ($CpJars | ForEach-Object { $_ -replace '\\', '/' }) -join ";"

if (Test-Path $BuildDir) { Remove-Item -Recurse -Force $BuildDir }
New-Item -Force -ItemType Directory -Path $ClassesDir | Out-Null
New-Item -Force -ItemType Directory -Path $DistDir | Out-Null

$JavaFiles = Get-ChildItem -Path $SrcJava -Recurse -Filter "*.java" | Select-Object -ExpandProperty FullName
if ($JavaFiles.Count -eq 0) {
    throw "No Java source files found under $SrcJava"
}

$ArgsFile = Join-Path $BuildDir "javac.args"
$ClassesDirFwd = $ClassesDir -replace '\\', '/'
$ArgLines = @(
    "-encoding"
    "UTF-8"
    "--release"
    "25"
    "-cp"
    "`"$Classpath`""
    "-d"
    "`"$ClassesDirFwd`""
) + ($JavaFiles | ForEach-Object { "`"$($_ -replace '\\', '/')`"" })
Set-Content -Path $ArgsFile -Value $ArgLines -Encoding ASCII

Write-Host "Compiling $($JavaFiles.Count) Java files..."
& $Javac "@$ArgsFile"
if ($LASTEXITCODE -ne 0) {
    throw "javac failed with exit code $LASTEXITCODE"
}

Write-Host "Copying resources..."
Copy-Item -Path (Join-Path $SrcRes "*") -Destination $ClassesDir -Recurse -Force

Write-Host "Packaging $OutJar..."
if (Test-Path $OutJar) { Remove-Item -Force $OutJar }
Push-Location $ClassesDir
try {
    & $Jar --create --file $OutJar .
    if ($LASTEXITCODE -ne 0) {
        throw "jar failed with exit code $LASTEXITCODE"
    }
} finally {
    Pop-Location
}

Write-Host "Build succeeded: $OutJar"
