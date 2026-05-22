# 安卓屏幕自动连点器 — 开发 Prompt

## 项目概述

开发一款轻量级的安卓屏幕连点器应用。应用启动后显示悬浮控制窗，用户可通过区域选择器设定点击位置，点击「开始」后自动每隔 5 秒模拟点击该位置，直到点击「停止」。

## 目标环境

- 目标系统：Android 16（API 36）
- 目标设备：小米手机（HyperOS/MIUI）
- 最低兼容：Android 8.0（API 26）
- 开发语言：Kotlin
- 构建系统：Gradle (AGP 8.7 + Kotlin 2.0.21)

## 核心功能需求

1. **悬浮窗控制台**：在其他应用界面之上显示半透明控制面板，包含「开始/停止」按钮和「选择区域」入口。面板可拖拽移动。
2. **区域选择器**：全屏半透明覆盖层 + 绿色选框，支持 8 个拖拽手柄（四角 + 四边中点）自由调整大小，选框内拖拽整体移动。显示坐标和尺寸。确认后记录选框区域。
3. **循环点击逻辑**：以选框中心为点击目标，通过 `AccessibilityService.dispatchGesture()` 模拟手指点击。默认间隔 5 秒，无限循环直到用户停止。每次点击后更新 UI 上的计数。

## 关键技术方案

### 权限需求

| 权限 | 用途 | 获取方式 |
|------|------|---------|
| `SYSTEM_ALERT_WINDOW` | 显示悬浮窗 | `Settings.ACTION_MANAGE_OVERLAY_PERMISSION` 引导 |
| Accessibility Service | 跨应用模拟点击 | `Settings.ACTION_ACCESSIBILITY_SETTINGS` 引导 |
| `FOREGROUND_SERVICE` | 前台服务保活 | Manifest 声明 |
| `POST_NOTIFICATIONS` | 前台服务通知 (Android 13+) | 运行时请求 |

### Android 16「受限制的设置」

由于 Android 16 安全策略限制，侧载应用可能无法直接在「设置 → 无障碍」中开启服务。需在 UI 中提供 ADB 命令提示：

```
adb shell settings put secure enabled_accessibility_services com.autoclicker/.service.AutoClickAccessibilityService
```

### MIUI / HyperOS 额外设置

小米手机需要额外引导用户开启三项设置，否则服务可能被系统杀死：

1. **显示悬浮窗**：设置 → 应用管理 → 自动连点器 → 显示悬浮窗 → 允许
2. **自启动**：设置 → 应用管理 → 自动连点器 → 自启动 → 允许
3. **省电策略 → 无限制**：设置 → 省电与电池 → 应用省电 → 自动连点器 → 无限制

## 架构设计

### 组件清单

```
com.autoclicker/
├── MainActivity.kt                    # 入口 Activity：权限检查 + 引导 + 启动服务
├── PermissionsGuideActivity.kt        # 权限引导详情页（含 ADB 命令说明）
├── manager/
│   └── ClickManager.kt                # 点击循环控制：坐标管理 + 定时器 + 计数
├── service/
│   ├── FloatingWindowService.kt       # 悬浮窗前台服务：管理悬浮窗 + 区域选择器生命周期
│   └── AutoClickAccessibilityService.kt # 无障碍服务：dispatchGesture 点击执行
└── ui/
    ├── ControlPanelView.kt            # 悬浮控制面板自定义 View（Canvas 绘制）
    └── AreaSelectorView.kt            # 区域选择器自定义 View（全屏 + 选框）
```

### 交互流程

```
MainActivity
  ├─ 检查权限 → 不完整 → 引导设置
  ├─ 权限完整 → 启动 FloatingWindowService（前台服务）
  │     ├─ 创建 ControlPanelView（WindowManager 添加）
  │     │    ├─ 拖拽移动（标题栏）
  │     │    ├─ ▶ 开始 → ClickManager.start(x, y, 5000ms)
  │     │    │            └─ handler.postDelayed → dispatchGesture → 循环
  │     │    ├─ ■ 停止 → ClickManager.stop()
  │     │    └─ ⚙ 选择区域 → 创建 AreaSelectorView
  │     │
  │     └─ 用户确认区域 → 记录 Rect → 关闭选择器
  │
  └─ AutoClickAccessibilityService（独立绑定）
       └─ dispatchGesture(Tap) → GestureResultCallback
```

### 点击实现细节

```kotlin
// AutoClickAccessibilityService.performClick(x, y)
val clickPath = Path().apply {
    moveTo(x.toFloat(), y.toFloat())
    lineTo(x.toFloat(), y.toFloat())
}
val clickGesture = GestureDescription.Builder()
    .addStroke(GestureDescription.StrokeDescription(clickPath, 0, 50L))
    .build()
dispatchGesture(clickGesture, callback, null)
```

### 区域选择器交互

- 8 个拖拽手柄：四角（自由缩放）+ 四边中点（单向缩放）
- 选框内部拖拽：整体移动
- 边界约束：不能超出屏幕
- 最小尺寸：60×60dp
- 十字准线标注选框中心
- 底部信息浮层显示坐标和尺寸

## 构建方式

### 方式一：Android Studio

1. 打开 `AutoClicker/` 目录
2. 等待 Gradle 同步完成
3. 连接设备或启动模拟器
4. 点击 Run

### 方式二：命令行

确保已安装 JDK 17+ 和 Android SDK：

```bash
# 设置 Android SDK 路径（如果未设置 ANDROID_HOME）
export ANDROID_HOME=$HOME/Android/Sdk

# 生成 Gradle Wrapper（如果 gradlew 不可用）
cd AutoClicker
gradle wrapper --gradle-version 8.9

# 构建 Debug APK
./gradlew assembleDebug

# APK 位置：app/build/outputs/apk/debug/app-debug.apk
```

### 方式三：手动 Gradle Wrapper

如果 `gradlew` 脚本不可执行：

```bash
cd AutoClicker
chmod +x gradlew
./gradlew assembleDebug
```

## 项目文件索引

```
AutoClicker/
├── build.gradle.kts                      # AGP 8.7 + Kotlin 2.0.21
├── settings.gradle.kts                   # 模块配置
├── gradle.properties
├── gradlew / gradlew.bat                 # Wrapper 脚本
├── gradle/wrapper/gradle-wrapper.properties # Gradle 8.9
└── app/
    ├── build.gradle.kts                  # compileSdk=35, minSdk=26, targetSdk=35
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/autoclicker/
        │   ├── MainActivity.kt
        │   ├── PermissionsGuideActivity.kt
        │   ├── manager/ClickManager.kt
        │   ├── service/FloatingWindowService.kt
        │   ├── service/AutoClickAccessibilityService.kt
        │   ├── ui/ControlPanelView.kt
        │   └── ui/AreaSelectorView.kt
        └── res/
            ├── drawable/ic_launcher_*.xml, ic_auto_clicker.xml
            ├── layout/activity_main.xml, activity_permissions_guide.xml
            ├── mipmap-anydpi-v26/ic_launcher.xml
            ├── values/strings.xml, colors.xml, themes.xml
            └── xml/accessibility_service_config.xml
```

## Vibe Coding 工作流状态

- [x] **Step 1**: 需求解析与架构设计 ✅ 已自检
- [x] **Step 2**: 核心代码骨架编写 ✅ 已自检
- [ ] **Step 3**: 预览版方案审核 ⏳ 等待用户确认
- [ ] **Step 4**: 完整代码实现与构建打包

## 已知问题 / 待完善

- [ ] 区域选择器坐标在不同屏幕密度下的精度验证
- [ ] 点击间隔自定义（目前硬编码 5s）
- [ ] 持续点击次数限制（目前无限循环）
- [ ] 悬浮窗在横竖屏切换时的位置适配
- [ ] 防止系统省电策略杀死前台服务的保活策略增强
- [ ] AccessibilityService 在多指手势场景下的兼容性
