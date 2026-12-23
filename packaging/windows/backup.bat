@echo off
title StayBase
if not exist "%~dp0app\staybase.ps1" (
  echo Extract the whole ZIP file first, then open this file again.
  pause
  exit /b 1
)
"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoProfile -ExecutionPolicy Bypass -File "%~dp0app\staybase.ps1" backup
if not "%~1"=="/quiet" pause
