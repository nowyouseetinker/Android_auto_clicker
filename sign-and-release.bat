@echo off
title AutoClicker - Build Signed Release APK
echo ============================================
echo    AutoClicker v1.0 - Release APK Builder
echo ============================================
echo.

REM ---- Check Java ----
where java >nul 2>&1
if %ERRORLEVEL% neq 0 (
    echo [FAIL] Java not found. Install JDK 17+ first.
    echo        https://adoptium.net/
    pause
    exit /b 1
)

REM ---- Check Android SDK ----
if "%ANDROID_HOME%"=="" (
    if "%ANDROID_SDK_ROOT%"=="" (
        echo [FAIL] ANDROID_HOME is not set.
        echo        Open project in Android Studio once to set it.
        pause
        exit /b 1
    ) else (
        set ANDROID_HOME=%ANDROID_SDK_ROOT%
    )
)
echo [OK] Java ready
echo [OK] Android SDK: %ANDROID_HOME%
echo.

REM ---- Generate keystore if missing ----
set KEYSTORE_FILE=%CD%\autoclicker.keystore
set KEYSTORE_PASSWORD=autoclicker123
set KEY_ALIAS=autoclicker
set KEY_PASSWORD=autoclicker123

if not exist "%KEYSTORE_FILE%" (
    echo [*] First run: generating signing keystore...
    keytool -genkey -v -keystore "%KEYSTORE_FILE%" ^
        -alias %KEY_ALIAS% -keyalg RSA -keysize 2048 -validity 10000 ^
        -storepass %KEYSTORE_PASSWORD% -keypass %KEY_PASSWORD% ^
        -dname "CN=AutoClicker, OU=Dev, O=AutoClicker, L=NA, ST=NA, C=CN"
    if %ERRORLEVEL% neq 0 (
        echo [FAIL] Keystore generation failed.
        pause
        exit /b 1
    )
    echo [OK] Keystore created: %KEYSTORE_FILE%
) else (
    echo [OK] Keystore exists: %KEYSTORE_FILE%
)
echo.

REM ---- Set env vars for Gradle signing config ----
set KEYSTORE_FILE=%KEYSTORE_FILE%
set KEYSTORE_PASSWORD=%KEYSTORE_PASSWORD%
set KEY_ALIAS=%KEY_ALIAS%
set KEY_PASSWORD=%KEY_PASSWORD%

REM ---- Download gradle-wrapper.jar if missing ----
if not exist "gradle\wrapper\gradle-wrapper.jar" (
    echo [*] Downloading gradle-wrapper.jar...
    powershell -Command "$wc = New-Object System.Net.WebClient; $wc.DownloadFile('https://raw.githubusercontent.com/gradle/gradle/v8.9.0/gradle/wrapper/gradle-wrapper.jar', 'gradle\wrapper\gradle-wrapper.jar')"
    if not exist "gradle\wrapper\gradle-wrapper.jar" (
        echo [FAIL] Download failed. Try opening project in Android Studio once.
        pause
        exit /b 1
    )
    echo [OK] gradle-wrapper.jar downloaded
)
echo.

REM ---- Clean + build release APK ----
echo [*] Building signed release APK (minify + sign)...
echo.
call gradlew clean assembleRelease --no-daemon

if %ERRORLEVEL% equ 0 (
    echo.
    echo ============================================
    echo   [OK] v1.0 release APK is ready!
    echo.
    echo   Output:
    echo   app\build\outputs\apk\release\app-release.apk
    echo.
    echo   Keystore: %KEYSTORE_FILE%
    echo   Alias:    %KEY_ALIAS%
    echo.
    echo   IMPORTANT: Keep autoclicker.keystore safe.
    echo   Without it you CANNOT update the published app.
    echo ============================================
) else (
    echo.
    echo [FAIL] Build failed. Check errors above.
)

pause
