# 构建纯客户端版：只保留客户端 mixin（隐藏配方书按钮），不含任何服务端逻辑
$ErrorActionPreference = "Stop"

$jdk = "C:\Program Files\Java\jdk-25.0.5.0.3\bin"
$javac = Join-Path $jdk "javac.exe"
$jar = Join-Path $jdk "jar.exe"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$src = Join-Path $root "src\main\java"
$clientMeta = Join-Path $root "src\client"
$baseRes = Join-Path $root "src\main\resources"
$dist = Join-Path $root "dist"

$work = "C:\Temp\craftbomb_client_build"
if (Test-Path -LiteralPath $work) { Remove-Item -LiteralPath $work -Recurse -Force }
$workSrc = Join-Path $work "src"
$workRes = Join-Path $work "res"
$classes = Join-Path $work "classes"
$outJar = Join-Path $work "craftbomb-client.jar"
New-Item -ItemType Directory -Path $workSrc, $workRes, $classes, $dist -Force | Out-Null

$pkg = Join-Path $workSrc "craftbomb"
$mixinPkg = Join-Path $pkg "mixin\client"
New-Item -ItemType Directory -Path $mixinPkg -Force | Out-Null

# 只拷客户端需要的三个源码 + 两个客户端 mixin
Copy-Item -LiteralPath (Join-Path $src "craftbomb\CraftBombMod.java") -Destination $pkg -Force
Copy-Item -LiteralPath (Join-Path $src "craftbomb\CraftBombConfig.java") -Destination $pkg -Force
Copy-Item -Path (Join-Path $src "craftbomb\mixin\client\*.java") -Destination $mixinPkg -Force

Copy-Item -LiteralPath (Join-Path $clientMeta "fabric.mod.json") -Destination $workRes -Force
Copy-Item -LiteralPath (Join-Path $baseRes "craftbomb.client.mixins.json") -Destination $workRes -Force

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

$output = Join-Path $dist "工作台炸弹-client-1.1.0.jar"
Copy-Item -LiteralPath $outJar -Destination $output -Force

Write-Host "构建完成：$output"
