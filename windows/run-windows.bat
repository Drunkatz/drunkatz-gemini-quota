@echo off
title Catnip Quota Jar (Windows Floating Cat)
cd /d "%~dp0"
if not exist "node_modules" (
  echo [Catnip Quota] Installing Electron dependencies...
  call npm install
)
echo [Catnip Quota] Launching Floating Catnip Cat on Windows Desktop...
call npm start
