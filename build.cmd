@echo off
rem Builds the debug APK and copies it to out\. Usage: build.cmd [--install] [--test]
setlocal
cd /d "%~dp0"
if not defined JAVA_HOME if exist C:\workenv\jdk\bin\java.exe set "JAVA_HOME=C:\workenv\jdk"
if not defined JAVA_HOME (
  echo JAVA_HOME is not set. Point it at a JDK 17-23.
  exit /b 1
)
if not exist local.properties if not defined ANDROID_HOME if exist C:\workenv\AndroidStudio (
  echo sdk.dir=C:/workenv/AndroidStudio> local.properties
)
set TASKS=assembleDebug
for %%a in (%*) do if "%%a"=="--test" set TASKS=testDebugUnitTest assembleDebug
call gradlew.bat %TASKS% || exit /b 1
if not exist out mkdir out
copy /y app\build\outputs\apk\debug\app-debug.apk out\purity-seal-printer-debug.apk >nul
echo APK: out\purity-seal-printer-debug.apk
for %%a in (%*) do if "%%a"=="--install" (
  if exist C:\workenv\platform-tools\adb.exe (
    C:\workenv\platform-tools\adb.exe install -r out\purity-seal-printer-debug.apk
  ) else (
    adb install -r out\purity-seal-printer-debug.apk
  )
)
