# 构建脚本：直接用 JDK 编译再打包（26.3 运行时用官方映射，无需 Gradle/Loom）
$ErrorActionPreference = "Stop"

$jdk = "C:\Program Files\Java\jdk-25.0.5.0.3\bin"
$javac = Join-Path $jdk "javac.exe"
$jar = Join-Path $jdk "jar.exe"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$src = Join-Path $root "src\main\java"
$res = Join-Path $root "src\main\resources"
$dist = Join-Path $root "dist"
$build = Join-Path $root "build"
$classes = Join-Path $build "classes"
$outJar = Join-Path $dist "tntdig-1.0.0.jar"

if (Test-Path -LiteralPath $build) { Remove-Item -LiteralPath $build -Recurse -Force }
New-Item -ItemType Directory -Path $classes -Force | Out-Null
New-Item -ItemType Directory -Path $dist -Force | Out-Null

# 依赖：Minecraft 客户端 jar + Fabric/Mixin/Brigadier/Gson 等编译期库
$lib = "C:\Temp\mcjar"
$cp = (Join-Path $lib "mc.jar") + ";" + (Join-Path $lib "lib\*")

$sources = Get-ChildItem -LiteralPath $src -Recurse -Filter *.java | Select-Object -ExpandProperty FullName
& $javac -encoding UTF-8 -d $classes -cp $cp $sources
if ($LASTEXITCODE -ne 0) { throw "javac 编译失败" }

Copy-Item -Path (Join-Path $res "*") -Destination $classes -Recurse -Force
& $jar cf $outJar -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar 打包失败" }

Write-Host "构建完成：$outJar"
