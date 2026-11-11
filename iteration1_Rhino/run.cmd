@echo off
setlocal
cd /d "%~dp0"
if defined JAVA_HOME (
  "%JAVA_HOME%\bin\java.exe" -jar "%~dp0Rhino-iteration1.jar"
) else (
  if exist "%~dp0..\work\toolchains\jdk-19.0.2+7\bin\java.exe" (
    "%~dp0..\work\toolchains\jdk-19.0.2+7\bin\java.exe" -jar "%~dp0Rhino-iteration1.jar"
  ) else (
    java -jar "%~dp0Rhino-iteration1.jar"
  )
)
if errorlevel 1 (
  echo.
  echo The game could not start. Use Java 19 or newer. For building, use JDK 19.
  pause
)
endlocal
