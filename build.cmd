@echo off
rem Builds AstraLog Studio's debug APK into dist\ with Gradle and the Android SDK.
rem
rem   build.cmd                  run the core tests and build the APK
rem   build.cmd -AcceptLicenses  accept the Android SDK licences first (needed once per SDK)
rem   build.cmd -CheckOnly       only check that Java and the SDK are in place
rem
rem Needs JDK 17+ and the Android SDK (Android Studio installs it in %LOCALAPPDATA%\Android\Sdk, or set ANDROID_HOME).
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"

set ACCEPT=0
set CHECK=0
:args
if "%~1"=="" goto argsdone
if /I "%~1"=="-AcceptLicenses" (set ACCEPT=1& shift & goto args)
if /I "%~1"=="--accept-licenses" (set ACCEPT=1& shift & goto args)
if /I "%~1"=="-CheckOnly" (set CHECK=1& shift & goto args)
if /I "%~1"=="--check-only" (set CHECK=1& shift & goto args)
echo Unknown option: %~1
exit /b 2
:argsdone

rem Java
if not defined JAVA_HOME (
  if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
)
set "JAVA=java"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java.exe"
"%JAVA%" -version >nul 2>&1 || (echo [x] Java not found. Install JDK 17+ or set JAVA_HOME to Android Studio's jbr folder.& exit /b 1)
set JV=
for /f "tokens=3" %%v in ('""%JAVA%" -version 2^>^&1 ^| findstr /i version"') do set "JV=%%~v"
set JMAJOR=0
for /f "tokens=1 delims=." %%m in ("%JV%") do set "JMAJOR=%%m"
if %JMAJOR% LSS 17 (echo [x] Java %JV% found; the Android Gradle plugin needs 17 or newer.& exit /b 1)
echo [ok] Java %JV%

rem Android SDK
set "SDK=%ANDROID_HOME%"
if "%SDK%"=="" set "SDK=%ANDROID_SDK_ROOT%"
if "%SDK%"=="" if exist local.properties for /f "tokens=1,* delims==" %%a in (local.properties) do if "%%a"=="sdk.dir" set "SDK=%%b"
if "%SDK%"=="" if exist "%LOCALAPPDATA%\Android\Sdk" set "SDK=%LOCALAPPDATA%\Android\Sdk"
if "%SDK%"=="" (echo [x] Android SDK not found. Install Android Studio, or set ANDROID_HOME.& exit /b 1)
set "SDK=%SDK:\\=\%"
if not exist "%SDK%" (echo [x] Android SDK folder "%SDK%" does not exist.& exit /b 1)
echo [ok] Android SDK at %SDK%
findstr /b "sdk.dir=" local.properties >nul 2>&1 || (echo sdk.dir=%SDK:\=\\%>> local.properties)

if "%ACCEPT%"=="1" (
  set "SDKMANAGER=%SDK%\cmdline-tools\latest\bin\sdkmanager.bat"
  if not exist "!SDKMANAGER!" (echo [x] sdkmanager not found: install "Android SDK Command-line Tools" in Android Studio's SDK Manager.& exit /b 1)
  (for /l %%i in (1,1,30) do @echo y) | call "!SDKMANAGER!" --sdk_root="%SDK%" --licenses >nul
  echo [ok] SDK licences accepted
)
if not exist "%SDK%\licenses" echo [!] No accepted SDK licences yet: run build.cmd -AcceptLicenses if Gradle complains.

if "%CHECK%"=="1" (echo [ok] Ready to build.& exit /b 0)

call gradlew.bat --no-daemon :core:test :app:assembleDebug || exit /b 1
if not exist dist mkdir dist
copy /y app\build\outputs\apk\debug\app-debug.apk dist\AstraLog-Studio-0.1.0-debug.apk >nul
echo [ok] APK: dist\AstraLog-Studio-0.1.0-debug.apk