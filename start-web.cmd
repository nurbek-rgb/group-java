@echo off
cd /d "%~dp0"
if not exist target\taxi-dispatch.jar (
  call mvnw.cmd clean verify
  if errorlevel 1 exit /b 1
)
echo Open http://127.0.0.1:8080/ in your browser.
java -jar target\taxi-dispatch.jar
