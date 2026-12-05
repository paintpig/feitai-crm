@echo off
setlocal

set "MAVEN_VERSION=3.9.9"
set "PROJECT_DIR=%~dp0"
set "DISTS_DIR=%PROJECT_DIR%.mvn\wrapper\dists"
set "MAVEN_HOME=%DISTS_DIR%\apache-maven-%MAVEN_VERSION%"
set "MAVEN_CMD=%MAVEN_HOME%\bin\mvn.cmd"

if not exist "%MAVEN_CMD%" (
  echo Downloading Maven %MAVEN_VERSION%...
  powershell -NoProfile -ExecutionPolicy Bypass -Command ^
    "$ErrorActionPreference = 'Stop';" ^
    "$zip = Join-Path '%DISTS_DIR%' 'apache-maven-%MAVEN_VERSION%-bin.zip';" ^
    "New-Item -ItemType Directory -Force -Path '%DISTS_DIR%' | Out-Null;" ^
    "Invoke-WebRequest -Uri 'https://archive.apache.org/dist/maven/maven-3/%MAVEN_VERSION%/binaries/apache-maven-%MAVEN_VERSION%-bin.zip' -OutFile $zip;" ^
    "Expand-Archive -LiteralPath $zip -DestinationPath '%DISTS_DIR%' -Force;" ^
    "Remove-Item -LiteralPath $zip"
  if errorlevel 1 exit /b 1
)

call "%MAVEN_CMD%" %*
exit /b %ERRORLEVEL%

