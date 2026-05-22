package com.autoclicker

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.autoclicker.databinding.ActivityMainBinding
import com.autoclicker.service.AutoClickAccessibilityService
import com.autoclicker.service.FloatingWindowService

/**
 * 主入口 Activity
 *
 * 职责：
 * 1. 检查并引导用户授予悬浮窗权限 (SYSTEM_ALERT_WINDOW)
 * 2. 检查并引导用户开启无障碍服务 (AccessibilityService)
 * 3. 检查 MIUI 额外权限（显示悬浮窗、自启动、省电策略）
 * 4. 所有权限就绪后启动 FloatingWindowService
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    // 悬浮窗权限结果回调
    private val overlayPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        checkAndProceed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 如果服务已在运行，直接跳转
        if (FloatingWindowService.isRunning) {
            navigateToFloatingWindow()
            return
        }

        binding.btnStartService.setOnClickListener {
            checkAndProceed()
        }

        binding.btnGuideOverlay.setOnClickListener { openOverlaySettings() }
        binding.btnGuideAccessibility.setOnClickListener { openAccessibilitySettings() }
        binding.btnGuideMiui.setOnClickListener { openMiuiGuideDialog() }

        // 初始检查状态
        updatePermissionStatus()
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
    }

    /**
     * 更新界面上各项权限的状态显示
     */
    private fun updatePermissionStatus() {
        val overlayGranted = Settings.canDrawOverlays(this)
        val accessibilityEnabled = isAccessibilityServiceEnabled()
        val allGranted = overlayGranted && accessibilityEnabled

        binding.apply {
            statusOverlay.text = if (overlayGranted) "✅ 已授权" else "❌ 未授权"
            statusAccessibility.text = if (accessibilityEnabled) "✅ 已开启" else "❌ 未开启"

            btnGuideOverlay.isEnabled = !overlayGranted
            btnGuideAccessibility.isEnabled = !accessibilityEnabled

            btnStartService.isEnabled = allGranted
            if (allGranted) {
                btnStartService.text = "🚀 启动连点器"
                btnStartService.alpha = 1.0f
            } else {
                btnStartService.text = "⚠️ 请先完成权限设置"
                btnStartService.alpha = 0.5f
            }
        }
    }

    /**
     * 检查所有权限，不全则引导
     */
    private fun checkAndProceed() {
        if (!Settings.canDrawOverlays(this)) {
            openOverlaySettings()
            return
        }

        if (!isAccessibilityServiceEnabled()) {
            openAccessibilitySettings()
            return
        }

        // 所有权限已就绪，启动服务
        startFloatingWindowService()
    }

    /**
     * 打开悬浮窗权限设置页面
     */
    private fun openOverlaySettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            overlayPermissionLauncher.launch(intent)
        }
    }

    /**
     * 打开无障碍设置页面
     *
     * Android 16 (API 36) 的「受限设置」限制：
     * 侧载应用可能无法直接在此页面开启无障碍服务。
     * 如果用户在设置中找不到此应用，请通过 ADB 命令授权：
     *   adb shell settings put secure enabled_accessibility_services com.autoclicker/.service.AutoClickAccessibilityService
     * 或者将应用打包为 APK 通过应用商店安装。
     */
    private fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)

        // 检查是否是 Android 16+，显示额外提示
        if (Build.VERSION.SDK_INT >= 36) {
            Toast.makeText(
                this,
                "Android 16 受限设置：如在无障碍列表中找不到本应用，请通过 ADB 安装或联系开发者",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    /**
     * MIUI 额外权限引导对话框
     */
    private fun openMiuiGuideDialog() {
        AlertDialog.Builder(this)
            .setTitle("MIUI / HyperOS 额外设置")
            .setMessage(
                """
                小米手机需要额外开启以下权限，否则服务可能被系统杀死：
                
                1️⃣ 显示悬浮窗
                   设置 → 应用管理 → 自动连点器 → 显示悬浮窗 → 允许
                
                2️⃣ 自启动
                   设置 → 应用管理 → 自动连点器 → 自启动 → 允许
                
                3️⃣ 省电策略 → 无限制
                   设置 → 省电与电池 → 应用省电 → 自动连点器 → 无限制
                """.trimIndent()
            )
            .setPositiveButton("去设置") { _, _ ->
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                intent.data = Uri.parse("package:$packageName")
                startActivity(intent)
            }
            .setNegativeButton("知道了", null)
            .show()
    }

    /**
     * 检查无障碍服务是否已开启
     */
    private fun isAccessibilityServiceEnabled(): Boolean {
        val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledServices = am.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_GENERIC
        )
        return enabledServices.any { it.resolveInfo.serviceInfo.packageName == packageName }
    }

    /**
     * 启动前台悬浮窗服务
     */
    private fun startFloatingWindowService() {
        val intent = Intent(this, FloatingWindowService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        navigateToFloatingWindow()
    }

    /**
     * 启动后最小化到悬浮窗
     */
    private fun navigateToFloatingWindow() {
        moveTaskToBack(true)
        Toast.makeText(this, "连点器悬浮窗已启动", Toast.LENGTH_SHORT).show()
        finish()
    }
}
