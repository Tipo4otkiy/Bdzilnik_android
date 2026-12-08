@echo off
rem Double-click: installs JDK, Android SDK, emulator and builds the app
chcp 65001 >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0setup.ps1" %*
pause
