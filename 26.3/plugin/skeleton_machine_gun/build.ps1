$ErrorActionPreference = "Stop"

$jdkBin = "C:\Program Files\Java\jdk-25.0.5.0.3\bin"
$javac = Join-Path $jdkBin "javac.exe"
$jarExe = Join-Path $jdkBin "jar.exe"

$projectDir = $PSScriptRoot
$libJars = (Get-ChildItem -Recurse "E:\aiworkspace\mcSkeleton\paper-26.3\libraries" -Filter "*.jar" | ForEach-Object { $_.FullName }) -join ";"
$outDir = Join-Path $projectDir "build\classes"
$jarOut = "E:\aiworkspace\mcSkeleton\paper-26.3\plugins\MachineGunSkeleton.jar"

if (Test-Path $outDir) {
    Remove-Item -Recurse -Force $outDir
}
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

$javaFiles = Get-ChildItem -Recurse (Join-Path $projectDir "src\main\java") -Filter "*.java" | ForEach-Object { $_.FullName }

& $javac --release 21 -encoding UTF-8 -cp $libJars -d $outDir $javaFiles
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Copy-Item -Recurse -Force (Join-Path $projectDir "src\main\resources\*") $outDir

& $jarExe --create --file $jarOut -C $outDir .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Built $jarOut successfully."
