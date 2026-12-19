# 构建 Paper 插件：javac 直接对 paper-api 编译，无需 Gradle
# javac 处理中文路径有问题，所以编译在英文临时目录完成
param(
    [string]$PaperDir = "E:\aiworkspace\mcjump\paper-26.3"
)
$ErrorActionPreference = "Stop"

$jdk = "C:\Program Files\Java\jdk-25.0.5.0.3\bin"
$javac = Join-Path $jdk "javac.exe"
$jar = Join-Path $jdk "jar.exe"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$src = Join-Path $root "src\main\java"
$res = Join-Path $root "src\main\resources"
$dist = Join-Path (Split-Path -Parent $root) "dist"

$api = Get-ChildItem -LiteralPath (Join-Path $PaperDir "libraries") -Recurse -File -Filter "paper-api-*.jar" |
    Select-Object -First 1
if (-not $api) { throw "找不到 paper-api jar，检查 -PaperDir 是否指向 Paper 服务端目录" }
Write-Host "使用 API：$($api.FullName)"

# 编译期还需要 Adventure 等库（JavaPlugin 的签名引用了它们）
$libJars = Get-ChildItem -LiteralPath (Join-Path $PaperDir "libraries") -Recurse -File -Filter "*.jar" |
    Select-Object -ExpandProperty FullName
$cp = $api.FullName + ";" + ($libJars -join ";")

$work = "C:\Temp\craftbomb_paper_build"
if (Test-Path -LiteralPath $work) { Remove-Item -LiteralPath $work -Recurse -Force }
$workSrc = Join-Path $work "src"
$workRes = Join-Path $work "res"
$classes = Join-Path $work "classes"
$outJar = Join-Path $work "CraftBombPaper.jar"
New-Item -ItemType Directory -Path $workSrc, $workRes, $classes, $dist -Force | Out-Null

Copy-Item -Path (Join-Path $src "*") -Destination $workSrc -Recurse -Force
Get-ChildItem -LiteralPath $res -File | ForEach-Object {
    Copy-Item -LiteralPath $_.FullName -Destination $workRes -Force
}

$sources = Get-ChildItem -LiteralPath $workSrc -Recurse -Filter *.java | Select-Object -ExpandProperty FullName
& $javac -encoding UTF-8 -d $classes -cp $cp $sources
if ($LASTEXITCODE -ne 0) { throw "javac 编译失败" }

Get-ChildItem -LiteralPath $workRes -File | ForEach-Object {
    Copy-Item -LiteralPath $_.FullName -Destination $classes -Force
}

& $jar cf $outJar -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar 打包失败" }

$output = Join-Path $dist "CraftBombPaper-1.1.0.jar"
Copy-Item -LiteralPath $outJar -Destination $output -Force

Write-Host "构建完成：$output"
