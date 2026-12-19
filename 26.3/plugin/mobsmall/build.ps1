param(
    [string]$ServerDir = "",
    [switch]$Deploy
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
if (-not $ServerDir) {
    $ServerDir = Join-Path (Split-Path -Parent $root) 'paper-26.3'
}

$javacCommand = Get-Command javac -ErrorAction SilentlyContinue
if ($javacCommand) {
    $javac = $javacCommand.Source
} else {
    $fallback = 'C:\Program Files\Java\jdk-25.0.5.0.3\bin\javac.exe'
    if (-not (Test-Path -LiteralPath $fallback)) {
        throw "找不到 javac，请确认 JDK 已安装"
    }
    $javac = $fallback
}

$apiDir = Join-Path $ServerDir 'libraries\io\papermc\paper\paper-api'
if (-not (Test-Path -LiteralPath $apiDir)) {
    throw "找不到 paper-api 目录: $apiDir"
}
$apiJar = Get-ChildItem -LiteralPath $apiDir -Recurse -Filter 'paper-api-*.jar' |
    Select-Object -First 1
if ($null -eq $apiJar) {
    throw "paper-api 目录下没有 paper-api-*.jar: $apiDir"
}
$apiPath = $apiJar.FullName

$libraryDir = Join-Path $ServerDir 'libraries'
$libraryJars = if (Test-Path -LiteralPath $libraryDir) {
    Get-ChildItem -LiteralPath $libraryDir -Recurse -Filter '*.jar' |
        ForEach-Object { $_.FullName }
} else {
    @()
}
$classpath = (@($apiPath) + $libraryJars | Select-Object -Unique) -join ';'

$srcRoot = Join-Path $root 'src\main\java'
$resRoot = Join-Path $root 'src\main\resources'
$buildDir = Join-Path $root 'build'
$classesDir = Join-Path $buildDir 'classes'
$jarPath = Join-Path $buildDir 'McSmall-1.0.0.jar'

if (Test-Path -LiteralPath $classesDir) {
    Remove-Item -LiteralPath $classesDir -Recurse -Force
}
New-Item -ItemType Directory -Force -Path $classesDir | Out-Null

$sources = Get-ChildItem -LiteralPath $srcRoot -Recurse -Filter '*.java' |
    ForEach-Object { $_.FullName }
if ($sources.Count -eq 0) {
    throw "没有找到 Java 源文件: $srcRoot"
}

Write-Host "编译 $($sources.Count) 个源文件..."
& $javac '--release' '25' '-encoding' 'UTF-8' '-cp' $classpath '-d' $classesDir $sources
if ($LASTEXITCODE -ne 0) {
    throw "javac 编译失败（退出码 $LASTEXITCODE）"
}

Copy-Item -Path (Join-Path $resRoot '*') -Destination $classesDir -Force

Add-Type -AssemblyName System.IO.Compression.FileSystem
if (Test-Path -LiteralPath $jarPath) {
    Remove-Item -LiteralPath $jarPath -Force
}
[System.IO.Compression.ZipFile]::CreateFromDirectory($classesDir, $jarPath)
Write-Host "已生成: $jarPath"

if ($Deploy) {
    $pluginsDir = Join-Path $ServerDir 'plugins'
    New-Item -ItemType Directory -Force -Path $pluginsDir | Out-Null
    Copy-Item -LiteralPath $jarPath -Destination $pluginsDir -Force
    Write-Host "已部署到: $pluginsDir"
}
