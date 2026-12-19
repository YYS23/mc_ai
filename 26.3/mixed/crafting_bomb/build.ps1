# 构建脚本：直接用 JDK 编译，再用 jar 打包（26.3 运行时使用官方映射，无需 Gradle/Loom）
# 注意：javac 在 Windows 下无法接收中文路径参数，因此编译与打包都在纯英文临时目录完成，最后把 jar 复制回 dist。
$ErrorActionPreference = "Stop"

$jdk = "C:\Program Files\Java\jdk-25.0.5.0.3\bin"
$javac = Join-Path $jdk "javac.exe"
$jar = Join-Path $jdk "jar.exe"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$src = Join-Path $root "src\main\java"
$res = Join-Path $root "src\main\resources"
$dist = Join-Path $root "dist"

$work = "E:\aiworkspace\mcTable\testbed\build\craftbomb"
if (Test-Path -LiteralPath $work) { Remove-Item -LiteralPath $work -Recurse -Force }
New-Item -ItemType Directory -Path $work -Force | Out-Null
New-Item -ItemType Directory -Path $dist -Force | Out-Null

$workSrc = Join-Path $work "src"
$workRes = Join-Path $work "res"
$classes = Join-Path $work "classes"
$outJar = Join-Path $work "craftbomb.jar"
New-Item -ItemType Directory -Path $classes -Force | Out-Null
New-Item -ItemType Directory -Path $workSrc -Force | Out-Null
New-Item -ItemType Directory -Path $workRes -Force | Out-Null

Copy-Item -Path (Join-Path $src "*") -Destination $workSrc -Recurse -Force
Get-ChildItem -LiteralPath $res -File | ForEach-Object {
    Copy-Item -LiteralPath $_.FullName -Destination $workRes -Force
}

# 依赖：Minecraft 客户端 jar + Fabric 核心库 + 编译期所需的公共库
$lib = "C:\Temp\mcjar"
$cp = (Join-Path $lib "mc.jar") + ";" + (Join-Path $lib "lib\*")

$sources = Get-ChildItem -LiteralPath $workSrc -Recurse -Filter *.java | Select-Object -ExpandProperty FullName
& $javac -encoding UTF-8 -d $classes -cp $cp $sources
if ($LASTEXITCODE -ne 0) { throw "javac 编译失败" }

Get-ChildItem -LiteralPath $workRes -File | ForEach-Object {
    Copy-Item -LiteralPath $_.FullName -Destination $classes -Force
}
& $jar cf $outJar -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar 打包失败" }

$output = Join-Path $dist "工作台炸弹-1.0.2.jar"
Copy-Item -LiteralPath $outJar -Destination $output -Force

Write-Host "构建完成：$output"



