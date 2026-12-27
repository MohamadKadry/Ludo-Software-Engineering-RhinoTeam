@echo off
setlocal
pushd "%~dp0iteration1_Rhino" || exit /b 1
set "JAVA=java"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java.exe"
"%JAVA%" qa\ReleaseQA.java
set "RESULT=%ERRORLEVEL%"
popd
if not "%RESULT%"=="0" echo QA failed. Check the report and use JDK 19.
if /I not "%~1"=="--ci" pause
exit /b %RESULT%
