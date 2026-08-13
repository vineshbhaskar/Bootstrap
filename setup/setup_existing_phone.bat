@echo off
title Bootstrap — Device Setup
color 0A
echo.
echo  ╔══════════════════════════════════════════════════════╗
echo  ║          BOOTSTRAP  —  One-Click Device Setup        ║
echo  ╚══════════════════════════════════════════════════════╝
echo.
echo  This script sets up a Samsung device that already has Android
echo  configured (existing phone).
echo.
echo  BEFORE running this script:
echo    1. On the phone: Settings ^> Accounts ^> Remove ALL Google accounts
echo    2. On the phone: Settings ^> Developer options ^> USB debugging ON
echo    3. Plug phone into this PC via USB
echo    4. On the phone: tap "Allow" on the USB debugging popup
echo.
pause

echo.
echo  [1/4] Checking ADB connection...
set ADB=C:\Users\Praveen\AppData\Local\Android\Sdk\platform-tools\adb.exe
"%ADB%" kill-server >nul 2>&1
"%ADB%" start-server >nul 2>&1
timeout /t 2 >nul

"%ADB%" devices | findstr /C:"device" | findstr /V "List" >nul
if errorlevel 1 (
    echo.
    echo  ERROR: No device found. Make sure USB is connected and you tapped
    echo         "Allow" on the phone screen.
    pause
    exit /b 1
)
echo  Device connected.

echo.
echo  [2/4] Installing Bootstrap APK...
"%ADB%" install -r "C:\Users\Praveen\Documents\Vinesh\Transfer files\App lock\Bootstrap app\app\build\outputs\apk\debug\app-debug.apk"
if errorlevel 1 (
    echo  ERROR: Install failed. Make sure the APK is built first.
    pause
    exit /b 1
)
echo  Bootstrap installed.

echo.
echo  [3/4] Setting Bootstrap as Device Owner...
"%ADB%" shell dpm set-device-owner com.beatx.bootstrap/.BootstrapAdminReceiver
if errorlevel 1 (
    echo.
    echo  ERROR: Device Owner setup failed.
    echo  Most likely cause: Google account is still on the phone.
    echo  Go to Settings ^> Accounts and remove all accounts, then run this again.
    pause
    exit /b 1
)
echo  Device Owner set.

echo.
echo  [4/4] Granting secure-settings permission (airplane mode control)...
"%ADB%" shell pm grant com.beatx.bootstrap android.permission.WRITE_SECURE_SETTINGS
echo  Done.

echo.
echo  ╔══════════════════════════════════════════════════════╗
echo  ║  Setup complete!                                     ║
echo  ║                                                      ║
echo  ║  Open Bootstrap on the phone and tap "Enable Kiosk" ║
echo  ║  Default admin PIN is: 1234  (change it!)           ║
echo  ╚══════════════════════════════════════════════════════╝
echo.
pause
