param(
    [string]$GameDir = "D:\mc\PCL全版本\.minecraft\versions\1.20.4-Fabric_0.17.2 拍摄建筑服务器",
    [string]$JdkBin = "C:\Program Files\Java\jdk-17.0.1\bin"
)

$ErrorActionPreference = "Stop"
$Root = $PSScriptRoot
& (Join-Path $Root "build-hot.ps1") -GameDir $GameDir -JdkBin $JdkBin

$JavaExe = Join-Path $JdkBin "java.exe"
$BuildTools = Join-Path $Root "build\tools"
$AgentJar = Join-Path $GameDir "mods\mc-1000ai-shell-1.0.0.jar"

& $JavaExe -cp $BuildTools com.aihunt.tools.HotAttach auto $AgentJar ""
if ($LASTEXITCODE -ne 0) { throw "HotAttach failed." }
