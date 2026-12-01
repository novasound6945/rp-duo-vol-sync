@echo off
setlocal EnableExtensions EnableDelayedExpansion
rem Duo Vol Sync - double-click installer for Windows (not tested on real Windows).
cd /d "%~dp0"

set "PT_URL=https://dl.google.com/android/repository/platform-tools-latest-windows.zip"
set "PT_PAGE=https://developer.android.com/tools/releases/platform-tools"
set "PKG=org.duo.volsync"

rem 1) APK
set "APK="
if exist "duo-vol-sync.apk" set "APK=duo-vol-sync.apk"
if not defined APK if exist "out\duo-vol-sync.apk" set "APK=out\duo-vol-sync.apk"
if not defined APK goto :noapk
echo APK: %APK%

rem 2) adb: a platform-tools folder next to this script wins, then PATH.
rem    The folder is put on PATH so every call below is plain "adb"
rem    (quoted full paths inside for /f break on folder names like "name (1)").
if exist "platform-tools\adb.exe" set "PATH=%~dp0platform-tools;%PATH%"
where adb >nul 2>&1
if not errorlevel 1 goto :haveadb
echo adb was not found.
set "ANS=Y"
set /p "ANS=Download Google's official platform-tools into this folder? [Y/n] "
set "ANS=!ANS:~0,1!"
if /i "!ANS!"=="n" goto :noadb
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -UseBasicParsing -Uri '%PT_URL%' -OutFile 'platform-tools.zip'; Expand-Archive -Force -Path 'platform-tools.zip' -DestinationPath '.'"
if exist "platform-tools.zip" del "platform-tools.zip"
if not exist "platform-tools\adb.exe" goto :dlfail
set "PATH=%~dp0platform-tools;%PATH%"
:haveadb
echo adb found.

rem 3) wait for one authorized device (2 s x 30). adb get-state honors ANDROID_SERIAL
rem    and fails when several devices are connected without it.
adb start-server >nul 2>&1
set "SAID=0"
set /a TRY=0
:waitloop
set /a TRY+=1
set "STATE="
for /f "delims=" %%S in ('adb get-state 2^>nul') do set "STATE=%%S"
if "!STATE!"=="device" goto :gotdev
if "!SAID!"=="0" echo Waiting for the device. Turn on USB debugging, connect it, and tap Allow on the device.
if "!SAID!"=="0" echo If more than one Android device is connected, disconnect the others.
set "SAID=1"
if !TRY! GEQ 30 goto :nodev
ping -n 3 127.0.0.1 >nul
goto :waitloop

:gotdev
echo Device ready.

rem 4) model check
set "MODEL="
for /f "delims=" %%M in ('adb shell getprop ro.product.model') do set "MODEL=%%M"
echo Model: !MODEL!
echo !MODEL!| find "Retroid" >nul
if not errorlevel 1 goto :modelok
set "ANS=N"
set /p "ANS=This is made for Retroid dual-screen devices. Continue anyway? [y/N] "
set "ANS=!ANS:~0,1!"
if /i not "!ANS!"=="y" goto :cancel
:modelok

rem 5) install
echo Installing...
adb install -r --bypass-low-target-sdk-block "%APK%"
if errorlevel 1 goto :installfail

rem 6) skip the permission review screen, then open the app
adb shell pm clear-permission-flags %PKG% android.permission.POST_NOTIFICATIONS review-required >nul 2>&1
adb shell am start -n %PKG%/.MainActivity >nul 2>&1

rem 7) next steps
echo.
echo Done. On the device: tap OK on the 'built for an older version' notice, then turn the switch on.
echo.
pause
exit /b 0

:noapk
echo duo-vol-sync.apk not found next to this script (or in out\).
goto :fail
:noadb
echo Download platform-tools yourself from: %PT_PAGE%
echo Unzip it as a folder named platform-tools next to this script, then run again.
goto :fail
:dlfail
echo Download failed. Get platform-tools manually: %PT_PAGE%
goto :fail
:nodev
echo No usable device after 60 seconds. Giving up.
goto :fail
:cancel
echo Cancelled.
goto :fail
:installfail
echo Install failed (see adb output above).
goto :fail
:fail
echo.
pause
exit /b 1
