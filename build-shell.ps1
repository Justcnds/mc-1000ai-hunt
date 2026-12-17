param(
    [string]$GameDir = "D:\mc\PCL全版本\.minecraft\versions\1.20.4-Fabric_0.17.2 拍摄建筑服务器",
    [string]$JdkBin = "C:\Program Files\Java\jdk-17.0.1\bin"
)

$ErrorActionPreference = "Stop"
$Root = $PSScriptRoot
$Javac = Join-Path $JdkBin "javac.exe"
$JarTool = Join-Path $JdkBin "jar.exe"

$McJar = Get-ChildItem -LiteralPath (Join-Path $GameDir ".fabric\remappedJars") -Recurse -Filter "client-intermediary.jar" -ErrorAction SilentlyContinue | Select-Object -Last 1 -ExpandProperty FullName
$ModsDir = Join-Path $GameDir "mods"
$CfgDir = Join-Path $GameDir "config\mc-1000ai-hunt"
New-Item -ItemType Directory -Force -Path $CfgDir | Out-Null

$FabJars = Get-ChildItem -Path (Join-Path $GameDir ".fabric\processedMods") -Filter "fabric-*.jar" | ForEach-Object { $_.FullName }
$ModMenuJar = Get-ChildItem -LiteralPath $ModsDir -File | Where-Object { $_.Name -like "*modmenu*.jar" } | Select-Object -First 1 -ExpandProperty FullName
$CnHubJar = "E:\cursorProject\mc-cn-hub\build\libs\mc-cn-hub-shell.jar"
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
$MixinJar = "D:\mc\PCL全版本\.minecraft\libraries\net\fabricmc\sponge-mixin\0.16.3+mixin.0.8.7\sponge-mixin-0.16.3+mixin.0.8.7.jar"

$CpList = @($CnHubJar, $ModMenuJar, $McJar, $LoaderJar, $GuavaJar, $GsonJar, $Slf4jJar, $JomlJar, $BrigadierJar, $DataFixerJar, $AuthlibJar, $LwjglJar, $LwjglGlfwJar, $LwjglTinyfdJar, $NettyBufJar, $NettyCommonJar, $MixinJar) + $FabJars
$Cp = ($CpList | Where-Object { $_ -and (Test-Path -LiteralPath $_) }) -join ";"

$BuildShell = Join-Path $Root "build\shell"
$BuildTools = Join-Path $Root "build\tools"
$DistDir = Join-Path $Root "dist"
Remove-Item -Recurse -Force -ErrorAction SilentlyContinue $BuildShell, $BuildTools
New-Item -ItemType Directory -Force -Path $BuildShell, $BuildTools, $DistDir | Out-Null

$ShellSources = @(Get-ChildItem -Path (Join-Path $Root "src\shell\java") -Recurse -Filter "*.java" | ForEach-Object { $_.FullName })
if ($ShellSources.Count -eq 0) { throw "No shell sources found." }

& $Javac -encoding UTF-8 -source 17 -target 17 -proc:none -cp $Cp -d $BuildShell $ShellSources
if ($LASTEXITCODE -ne 0) { throw "Shell javac failed." }

Copy-Item -Recurse -Force (Join-Path $Root "src\shell\resources\*") $BuildShell

$ShellJar = Join-Path $DistDir "mc-1000ai-shell-1.0.0.jar"
$Manifest = Join-Path $BuildShell "META-INF\MANIFEST.MF"
Push-Location $BuildShell
& $JarTool cfm $ShellJar $Manifest .
Pop-Location
if ($LASTEXITCODE -ne 0) { throw "Shell jar failed." }

$ToolsSources = @(Get-ChildItem -Path (Join-Path $Root "src\tools\java") -Recurse -Filter "*.java" | ForEach-Object { $_.FullName })
if ($ToolsSources.Count -gt 0) {
    & $Javac -encoding UTF-8 -source 17 -target 17 -proc:none -d $BuildTools $ToolsSources
    if ($LASTEXITCODE -ne 0) { throw "Tools javac failed." }
}

$ModsTarget = Join-Path $ModsDir "mc-1000ai-shell-1.0.0.jar"
try {
    Copy-Item -Force $ShellJar $ModsTarget
    Write-Host "Installed shell JAR -> $ModsTarget"
} catch {
    Write-Warning "Could not overwrite $ModsTarget (Minecraft may be running): $($_.Exception.Message)"
}

Write-Host "Built shell JAR -> $ShellJar"
