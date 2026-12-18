@echo off
setlocal
set "JAVA_HOME=D:/android-tools/jdk-21"
set "GRADLE_USER_HOME=D:/android-tools/gradle-home"
set "ANDROID_HOME=D:/android-tools/sdk"
set "ANDROID_SDK_ROOT=D:/android-tools/sdk"
set "PATH=%JAVA_HOME%\bin;%PATH%"
cd /d "%~dp0fatloss-android"
call "D:/android-tools/gradle-9.9.4/bin/gradle.bat" :app:assembleDebug --console=plain
if errorlevel 1 (
  echo.
  echo BUILD FAILED - copy the lines above and send them to Jarvis.
  pause
  exit /b 1
)
copy /y "app\build\outputs\apk\debug\app-debug.apk" "%~dp0QingJian-0.1.2-debug.apk" >nul
echo.
echo DONE: %~dp0QingJian-0.1.2-debug.apk
pause
