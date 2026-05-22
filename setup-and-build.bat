@echo off
chcp 65001 >nul
title 自动连点器 - 构建脚本
echo ============================================
echo   自动连点器 AutoClicker - 一键构建脚本
echo ============================================
echo.

REM 检查 Java
where java >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo [❌] 未找到 Java！请先安装 JDK 17+
    echo     下载地址: https://adoptium.net/
    echo.
    pause
    exit /b 1
)

REM 检查 Android SDK 路径
if "%ANDROID_HOME%"=="" (
    if "%ANDROID_SDK_ROOT%"=="" (
        echo [⚠] ANDROID_HOME 或 ANDROID_SDK_ROOT 未设置
        echo     请设置 Android SDK 路径，例如：
        echo     set ANDROID_HOME=C:\Users\你的用户名\AppData\Local\Android\Sdk
        echo.
        set /p ANDROID_HOME="请输入 Android SDK 路径: "
        if "!ANDROID_HOME!"=="" (
            echo [❌] 未提供路径，退出构建
            pause
            exit /b 1
        )
    ) else (
        set ANDROID_HOME=%ANDROID_SDK_ROOT%
    )
)

echo [✓] Java 已安装
echo [✓] Android SDK: %ANDROID_HOME%
echo.

REM 生成 Gradle Wrapper（如果 gradle-wrapper.jar 缺失）
if not exist "gradle\wrapper\gradle-wrapper.jar" (
    echo [*] 正在下载 Gradle Wrapper...
    powershell -Command "
        $url = 'https://raw.githubusercontent.com/gradle/gradle/v8.9.0/gradle/wrapper/gradle-wrapper.jar';
        $dest = 'gradle\wrapper\gradle-wrapper.jar';
        try {
            [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12;
            Invoke-WebRequest -Uri $url -OutFile $dest -UseBasicParsing;
            Write-Host '[✓] gradle-wrapper.jar 下载完成';
        } catch {
            Write-Host '[!] 直接下载失败，尝试备用方案...';
            # 备用：使用已安装的 Gradle 生成
            $null;
        }
    "
    if not exist "gradle\wrapper\gradle-wrapper.jar" (
        echo [*] 尝试使用已安装的 Gradle 生成 Wrapper...
        where gradle >nul 2>&1
        if !ERRORLEVEL! EQU 0 (
            gradle wrapper --gradle-version 8.9
        ) else (
            echo [❌] 无法获取 gradle-wrapper.jar
            echo     请手动下载:
            echo     1. 下载 https://services.gradle.org/distributions/gradle-8.9-bin.zip
            echo     2. 解压后运行: gradle wrapper --gradle-version 8.9
            echo.
            pause
            exit /b 1
        )
    )
)

echo [*] 正在构建 Debug APK...
echo.

call gradlew assembleDebug --no-daemon

if %ERRORLEVEL% EQU 0 (
    echo.
    echo ============================================
    echo   [✓] 构建成功！
    echo   APK 位置:
    echo   app\build\outputs\apk\debug\app-debug.apk
    echo ============================================
) else (
    echo.
    echo [❌] 构建失败，请检查错误信息
)

pause
