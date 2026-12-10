@echo off
setlocal
cd /d "%~dp0"
if not defined MAVEN_USER_HOME set "MAVEN_USER_HOME=%USERPROFILE%\.m2"
set "DIST=%MAVEN_USER_HOME%\wrapper\dists\hold-desk"
set "MVN=%DIST%\apache-maven-3.9.9\bin\mvn.cmd"
if not exist "%MVN%" (
  powershell -NoProfile -Command "$ErrorActionPreference='Stop'; $url=(Get-Content '.mvn/wrapper/maven-wrapper.properties' | Where-Object { $_ -like 'distributionUrl=*' }).Substring(16); New-Item -ItemType Directory -Force -Path $env:DIST | Out-Null; $zip=Join-Path $env:DIST 'maven.zip'; Invoke-WebRequest -UseBasicParsing $url -OutFile $zip; Expand-Archive -Force $zip $env:DIST; Remove-Item $zip"
  if errorlevel 1 exit /b 1
)
call "%MVN%" %*
exit /b %errorlevel%
