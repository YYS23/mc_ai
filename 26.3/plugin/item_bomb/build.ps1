# 一键编译打包 ItemBomb
$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot          # paper-26.3
$src  = Join-Path $PSScriptRoot "src"
$out  = Join-Path $PSScriptRoot "build\classes"
$lib  = Join-Path $root "libraries"
$plugins = Join-Path $root "plugins"

$jdk = "C:\Program Files\Java\jdk-25.0.5.0.3\bin"
if (-not (Test-Path (Join-Path $jdk "javac.exe"))) {
    throw "找不到 JDK 25：$jdk"
}

# 清理并重建输出目录
if (Test-Path $out) { Remove-Item -LiteralPath $out -Recurse -Force }
New-Item -ItemType Directory -Force -Path $out | Out-Null

# classpath：paper-api + 所有运行库
$cp = (Get-ChildItem -LiteralPath $lib -Recurse -Filter "*.jar" | ForEach-Object FullName) -join ';'

& (Join-Path $jdk "javac.exe") -encoding UTF-8 --release 25 `
    -cp $cp -d $out `
    (Join-Path $src "com\mcitemboom\itembomb\ItemBombPlugin.java")

Copy-Item (Join-Path $src "plugin.yml") $out
Copy-Item (Join-Path $src "config.yml") $out

New-Item -ItemType Directory -Force -Path $plugins | Out-Null
$jarPath = Join-Path $plugins "ItemBomb-1.0.0.jar"
& (Join-Path $jdk "jar.exe") cf $jarPath -C $out .
Write-Output "已生成：$jarPath"
