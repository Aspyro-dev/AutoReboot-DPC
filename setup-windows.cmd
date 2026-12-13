@echo off
setlocal
set "ANDROID_SERIAL="
title AutoReboot - one-time setup
echo.
echo AutoReboot - Device Owner setup
echo Use only on a compatible phone you own and control.
echo Back up first. Device Owner may prevent normal uninstall.
echo Automatic reboot defaults to 10 hours once enabled.
echo This helper never removes accounts or resets a phone.
echo.
set "ADB="
if exist "%~dp0platform-tools\adb.exe" set "ADB=%~dp0platform-tools\adb.exe"
if not defined ADB if exist "%~dp0.autoreboot-tools\platform-tools\adb.exe" set "ADB=%~dp0.autoreboot-tools\platform-tools\adb.exe"
if not defined ADB where adb.exe >nul 2>nul && set "ADB=adb.exe"
if defined ADB goto connect
echo ADB was not found. Download Android Platform-Tools from Google?
set "ANSWER="
set /p "ANSWER=Type YES to download, or press Enter to cancel: "
if /i not "%ANSWER%"=="YES" goto cancelled
set "AR_TOOLS_DIR=%~dp0.autoreboot-tools"
powershell.exe -NoProfile -Command "$ErrorActionPreference='Stop'; $p=$env:AR_TOOLS_DIR; New-Item -ItemType Directory -Force -Path $p ^| Out-Null; $z=Join-Path $p 'platform-tools.zip'; Invoke-WebRequest -UseBasicParsing -Uri 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip' -OutFile $z; Expand-Archive -LiteralPath $z -DestinationPath $p -Force; Remove-Item -LiteralPath $z"
if errorlevel 1 goto toolsfailed
set "ADB=%AR_TOOLS_DIR%\platform-tools\adb.exe"
if not exist "%ADB%" goto toolsfailed

:connect
echo.
echo Unlock the phone, enable USB debugging, connect it with a data cable,
echo and approve the debugging prompt on the phone. Disconnect other Android devices.
"%ADB%" start-server
if errorlevel 1 goto connectionfailed
pause
"%ADB%" -d get-state
if errorlevel 1 goto connectionfailed
echo Connected phone:
"%ADB%" -d shell getprop ro.product.model
if errorlevel 1 goto connectionfailed
"%ADB%" -d shell pm path com.example.autoreboot | findstr /B /C:"package:" >nul
if not errorlevel 1 goto activate
if not exist "%~dp0AutoReboot.apk" goto apkmissing
echo Found AutoReboot.apk next to this helper.
set "ANSWER="
set /p "ANSWER=Type YES to install this trusted APK, or press Enter to cancel: "
if /i not "%ANSWER%"=="YES" goto cancelled
"%ADB%" -d install "%~dp0AutoReboot.apk"
if errorlevel 1 goto installfailed
"%ADB%" -d shell pm path com.example.autoreboot | findstr /B /C:"package:" >nul
if errorlevel 1 goto installfailed

:activate
echo.
echo Android will grant AutoReboot the powerful Device Owner role.
echo No accounts, work profiles or other users may be allowed during enrollment.
echo If AutoReboot already shows Device Owner: Granted, cancel now.
set "ANSWER="
set /p "ANSWER=Type YES to activate AutoReboot on the connected phone: "
if /i not "%ANSWER%"=="YES" goto cancelled
"%ADB%" -d shell dpm set-device-owner com.example.autoreboot/.AutoRebootDeviceAdmin
if errorlevel 1 goto enrollmentfailed
echo.
echo If Android printed Success, reopen AutoReboot and check Device Owner: Granted.
echo If not, follow the troubleshooting section in the README.
echo Set a PIN, pattern or password and verify the app says Ready.
echo Disconnect USB, disable USB debugging, revoke authorizations and restore security settings.
pause
exit /b 0

:toolsfailed
echo Download failed. Get official Platform-Tools manually:
echo https://developer.android.com/tools/releases/platform-tools
echo Extract the platform-tools folder beside this helper and retry.
goto failed
:connectionfailed
echo Could not connect to one authorized USB device. Check cable, debugging prompt,
echo Windows USB driver, and disconnect other Android devices.
goto failed
:apkmissing
echo AutoReboot is not installed. Download the official APK:
echo https://github.com/Aspyro-dev/AutoReboot-DPC/releases/latest
echo Install it on the phone, or save it here as AutoReboot.apk, then retry.
goto failed
:installfailed
echo APK install failed. Check Android's error above and use the correct signing key.
goto failed
:enrollmentfailed
echo Android refused activation. Read its error above.
echo Do not force enrollment or reset without a verified backup.
echo If the app already says Granted, no activation is needed.
echo Troubleshooting: https://github.com/Aspyro-dev/AutoReboot-DPC#troubleshooting
:failed
pause
exit /b 1
:cancelled
echo Cancelled. No Device Owner command was sent.
pause
exit /b 0
