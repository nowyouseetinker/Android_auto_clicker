# =========================================
# AutoClicker ProGuard / R8 混淆规则
# =========================================

# --- 无障碍服务（系统通过反射绑定）---
-keep class com.autoclicker.service.AutoClickAccessibilityService { *; }

# --- 前台服务（系统通过反射启动）---
-keep class com.autoclicker.service.FloatingWindowService { *; }

# --- ViewBinding 生成类（release 构建需保留）---
-keep class com.autoclicker.databinding.* { *; }

# --- 自定义 View（通过 WindowManager.addView 动态添加）---
-keep class com.autoclicker.ui.** { *; }

# --- 资源 R 类（shrinkResources 可能移除未显式引用的资源）---
-keep class com.autoclicker.R$* { *; }
