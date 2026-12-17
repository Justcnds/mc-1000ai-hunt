param(
    [string]$GameDir = "D:\mc\PCL全版本\.minecraft\versions\1.20.4-Fabric_0.17.2 拍摄建筑服务器",
    [string]$JdkBin = "C:\Program Files\Java\jdk-17.0.1\bin"
)

$ErrorActionPreference = "Stop"
$Root = $PSScriptRoot
$Javac = Join-Path $JdkBin "javac.exe"
$JarTool = Join-Path $JdkBin "jar.exe"

$ShellJar = Join-Path $Root "dist\mc-1000ai-shell-1.0.0.jar"
$CnHubJar = "E:\cursorProject\mc-cn-hub\build\libs\mc-cn-hub-shell.jar"
if (-not (Test-Path $ShellJar)) { throw "Build shell first: $ShellJar missing" }

$McJar = Get-ChildItem -LiteralPath (Join-Path $GameDir ".fabric\remappedJars") -Recurse -Filter "client-intermediary.jar" -ErrorAction SilentlyContinue | Select-Object -Last 1 -ExpandProperty FullName
$FabJars = Get-ChildItem -Path (Join-Path $GameDir ".fabric\processedMods") -Filter "fabric-*.jar" | ForEach-Object { $_.FullName }
$LoaderJar = Get-ChildItem -Path "D:\mc\PCL全版本\.minecraft\libraries\net\fabricmc\fabric-loader" -Recurse -Filter "fabric-loader-*.jar" | Select-Object -First 1 -ExpandProperty FullName
$GuavaJar = "D:\mc\PCL全版本\.minecraft\libraries\com\google\guava\guava\32.1.2-jre\guava-32.1.2-jre.jar"
$GsonJar = "D:\mc\PCL全版本\.minecraft\libraries\com\google\code\gson\gson\2.10.1\gson-2.10.1.jar"
$Slf4jJar = "D:\mc\PCL全版本\.minecraft\libraries\org\slf4j\slf4j-api\2.0.7\slf4j-api-2.0.7.jar"
$JomlJar = "D:\mc\PCL全版本\.minecraft\libraries\org\joml\joml\1.10.5\joml-1.10.5.jar"
$BrigadierJar = "D:\mc\PCL全版本\.minecraft\libraries\com\mojang\brigadier\1.2.9\brigadier-1.2.9.jar"
$DataFixerJar = "D:\mc\PCL全版本\.minecraft\libraries\com\mojang\datafixerupper\6.0.8\datafixerupper-6.0.8.jar"
$AuthlibJar = "D:\mc\PCL全版本\.minecraft\libraries\com\mojang\authlib\6.0.52\authlib-6.0.52.jar"
$LwjglJar = "D:\mc\PCL全版本\.minecraft\libraries\org\lwjgl\lwjgl\3.3.2\lwjgl-3.3.2.jar"
$LwjglGlfwJar = "D:\mc\PCL全版本\.minecraft\libraries\org\lwjgl\lwjgl-glfw\3.3.2\lwjgl-glfw-3.3.2.jar"
$LwjglTinyfdJar = "D:\mc\PCL全版本\.minecraft\libraries\org\lwjgl\lwjgl-tinyfd\3.3.2\lwjgl-tinyfd-3.3.2.jar"
$NettyBufJar = "D:\mc\PCL全版本\.minecraft\libraries\io\netty\netty-buffer\4.1.97.Final\netty-buffer-4.1.97.Final.jar"
$NettyCommonJar = "D:\mc\PCL全版本\.minecraft\libraries\io\netty\netty-common\4.1.97.Final\netty-common-4.1.97.Final.jar"

$CpList = @($CnHubJar, $ShellJar, $McJar, $LoaderJar, $GuavaJar, $GsonJar, $Slf4jJar, $JomlJar, $BrigadierJar, $DataFixerJar, $AuthlibJar, $LwjglJar, $LwjglGlfwJar, $LwjglTinyfdJar, $NettyBufJar, $NettyCommonJar) + $FabJars
$Cp = ($CpList | Where-Object { $_ -and (Test-Path -LiteralPath $_) }) -join ";"

$BuildHot = Join-Path $Root "build\hot"
$DistDir = Join-Path $Root "dist"
Remove-Item -Recurse -Force -ErrorAction SilentlyContinue $BuildHot
New-Item -ItemType Directory -Force -Path $BuildHot, $DistDir | Out-Null

$HotSources = @(Get-ChildItem -Path (Join-Path $Root "src\hot\java") -Recurse -Filter "*.java" | ForEach-Object { $_.FullName })
if ($HotSources.Count -eq 0) { throw "No hot sources found." }

& $Javac -encoding UTF-8 -source 17 -target 17 -proc:none -cp $Cp -d $BuildHot $HotSources
if ($LASTEXITCODE -ne 0) { throw "Hot javac failed." }

$HotJar = Join-Path $DistDir "mc-1000ai-hot.jar"
Push-Location $BuildHot
& $JarTool cf $HotJar .
Pop-Location
if ($LASTEXITCODE -ne 0) { throw "Hot jar failed." }

$CfgDir = Join-Path $GameDir "config\mc-1000ai-hunt"
New-Item -ItemType Directory -Force -Path $CfgDir | Out-Null
$TargetHot = Join-Path $CfgDir "hot.jar"
Copy-Item -Force $HotJar $TargetHot

Write-Host "Built hot JAR -> $HotJar"
Write-Host "Staged hot JAR -> $TargetHot"
