@echo off
chcp 65001 >nul
cd /d "%~dp0"
where node >nul 2>nul
if errorlevel 1 (
  echo Node.js not found - opening the page file directly instead.
  start "" "%~dp0qingjian-web.html"
  exit /b 0
)
node "%~dp0serve-qingjian.js"
if errorlevel 1 pause
