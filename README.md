# 👆 AutoClicker — 轻量级安卓屏幕自动连点器

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
![API](https://img.shields.io/badge/API-26%2B-brightgreen)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-purple)

通过悬浮控制面板 + 区域选择器，在其他应用界面上模拟手指自动点击，支持自定义点击区域和间隔。

> ⚠️ **免责声明**：本工具仅用于自动化测试、辅助操作等合法场景。请勿用于游戏外挂、刷量等违反服务条款的行为。

---

## ✨ 功能

| 功能 | 说明 |
|------|------|
| 🪟 **悬浮控制面板** | 半透明可拖拽面板，显示在其他 App 之上 |
| 📍 **区域选择器** | 8 手柄拖拽缩放选框，精确设定点击位置 |
| 🔁 **循环点击** | 通过 AccessibilityService 模拟手指点击，默认 5 秒间隔 |
| 📱 **MIUI/HyperOS 适配** | 引导用户设置悬浮窗/自启动/省电策略 |
| 🔒 **无需 Root** | 仅需开启无障碍服务 + 悬浮窗权限 |

---

## 📋 权限说明

| 权限 | 用途 | 是否需要 |
|------|------|---------|
| `SYSTEM_ALERT_WINDOW` | 显示悬浮控制面板 | ✅ 必需 |
| `BIND_ACCESSIBILITY_SERVICE` | 模拟手指点击操作 | ✅ 必需 |
| `FOREGROUND_SERVICE` | 前台服务保活 | ✅ 必需 |
| `POST_NOTIFICATIONS` | 前台服务通知 (Android 13+) | ✅ 必需 |

**隐私承诺**：本应用 **不联网、不收集任何数据、不存储任何用户信息**。所有代码本地运行，零网络请求。

---

## 🚀 快速开始

### 前置要求
- Android Studio Hedgehog (2023.1.1+) 或更高版本
- JDK 17+
- Android SDK 35

### 构建

**方式 1：Android Studio**
```bash
git clone <你的仓库地址>
cd AutoClicker
# 用 Android Studio 打开此目录 → Build → Build APK
```

**方式 2：命令行**
```bash
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

### 安装后设置

1. 打开 App → 开启「悬浮窗权限」
2. 进入「设置 → 无障碍 → 已安装应用」→ 开启「自动连点器」
3. 小米手机额外设置：悬浮窗 / 自启动 / 省电策略（App 内有引导）
4. 点击「启动连点器」→ 选择区域 → 开始

> **Android 16 用户**：如果无障碍列表中看不到此应用，通过 ADB 授权：
> ```bash
> adb shell settings put secure enabled_accessibility_services com.autoclicker/.service.AutoClickAccessibilityService
> ```

---

## 🏗 项目结构

```
AutoClicker/
├── app/
│   ├── build.gradle.kts                 # 应用构建配置
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/autoclicker/
│       │   ├── MainActivity.kt          # 入口 + 权限管理
│       │   ├── PermissionsGuideActivity.kt
│       │   ├── manager/ClickManager.kt  # 点击循环控制
│       │   ├── service/
│       │   │   ├── FloatingWindowService.kt      # 悬浮窗前台服务
│       │   │   └── AutoClickAccessibilityService.kt  # 无障碍点击
│       │   └── ui/
│       │       ├── ControlPanelView.kt  # 悬浮控制面板
│       │       └── AreaSelectorView.kt  # 区域选择器
│       └── res/                         # 资源文件
├── build.gradle.kts                     # 项目级构建
├── preview/index.html                   # 🎮 交互式 UI 预览
└── TESTING.md                           # 测试指南
```

---

## 🧪 测试

详见 [TESTING.md](TESTING.md)，包含 6 个阶段 30+ 测试项的完整测试清单。

---

## 📄 许可证

[MIT License](LICENSE)
