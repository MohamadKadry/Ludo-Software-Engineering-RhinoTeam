@echo off
setlocal
cd /d "%~dp0"
if not exist "Rhino-iteration3.jar" goto missing
for %%L in (sqlite-jdbc-3.46.1.0 slf4j-api-1.7.36 slf4j-nop-1.7.36) do if not exist "tools\lib\%%L.jar" goto missing
if exist "%JAVA_HOME%\bin\java.exe" (
  "%JAVA_HOME%\bin\java.exe" -jar "Rhino-iteration3.jar"
) else (
  java -jar "Rhino-iteration3.jar"
)
if not errorlevel 1 exit /b 0
echo Rhino Ludo could not start. Check the error above and use Java 19 or newer.
pause
exit /b 1
:missing
echo Game files missing. Extract the entire ZIP and keep tools\lib next to the JAR.
pause
exit /b 1
