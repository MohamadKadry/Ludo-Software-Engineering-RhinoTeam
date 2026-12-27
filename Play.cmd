@echo off
setlocal
if not exist "%~dp0iteration1_Rhino\run.cmd" (
  echo Extract the entire GitHub ZIP before starting Rhino Ludo.
  pause
  exit /b 1
)
call "%~dp0iteration1_Rhino\run.cmd"
