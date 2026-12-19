param(
    [switch]$Install
)

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$serverDir = Join-Path $root "..\paper-26.3"

$javaHome = "C:\Program Files\Java\jdk-25.0.5.0.3"
if (-not (Test-Path -LiteralPath $javaHome) -and $env:JAVA_HOME) {
    $javaHome = $env:JAVA_HOME
}

$javac = Join-Path $javaHome "bin\javac.exe"
$jarTool = Join-Path $javaHome "bin\jar.exe"

if (-not (Test-Path -LiteralPath $javac)) {
    throw "javac not found at $javac"
}

$paperApi = (Get-ChildItem -LiteralPath (Join-Path $serverDir "libraries\io\papermc\paper\paper-api") -Recurse -Filter "paper-api-*.jar" | Select-Object -First 1).FullName
$paperServer = Join-Path $serverDir "versions\26.3\paper-26.3.jar"
if (-not $paperApi) { throw "paper-api jar not found under $serverDir\libraries" }
if (-not (Test-Path -LiteralPath $paperServer)) { throw "paper server jar not found at $paperServer" }

$libraryJars = (Get-ChildItem -LiteralPath (Join-Path $serverDir "libraries") -Recurse -Filter "*.jar").FullName
$classpath = (@($paperApi, $paperServer) + $libraryJars) -join ";"

$buildDir = Join-Path $root "build"
$classesDir = Join-Path $buildDir "classes"
if (Test-Path -LiteralPath $buildDir) {
    Remove-Item -LiteralPath $buildDir -Recurse -Force
}
New-Item -ItemType Directory -Path $classesDir -Force | Out-Null

Write-Output "Compiling EatRandomEnchant plugin..."
$sources = (Get-ChildItem -LiteralPath (Join-Path $root "src\main\java") -Recurse -Filter "*.java").FullName
& $javac --release 21 -encoding UTF-8 -cp $classpath -d $classesDir $sources
if ($LASTEXITCODE -ne 0) {
    throw "javac failed with exit code $LASTEXITCODE"
}

Get-ChildItem -LiteralPath (Join-Path $root "src\main\resources") -File | ForEach-Object {
    Copy-Item -LiteralPath $_.FullName -Destination $classesDir -Force
}

$outputJar = Join-Path $buildDir "EatRandomEnchant-1.0.0.jar"
& $jarTool --create --file $outputJar -C $classesDir .
if ($LASTEXITCODE -ne 0) {
    throw "jar failed with exit code $LASTEXITCODE"
}

Write-Output "Built: $outputJar"

if ($Install) {
    $pluginsDir = Join-Path $serverDir "plugins"
    New-Item -ItemType Directory -Path $pluginsDir -Force | Out-Null
    $installedJar = Join-Path $pluginsDir "EatRandomEnchant-1.0.0.jar"
    Copy-Item -LiteralPath $outputJar -Destination $installedJar -Force
    Write-Output "Installed: $installedJar"
}
