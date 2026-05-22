package com.autoclicker

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import com.autoclicker.databinding.ActivityPermissionsGuideBinding

/**
 * 权限引导页 —— 集中展示所有需要用户手动设置的权限和开关
 *
 * 包括：
 * - 悬浮窗权限 (SYSTEM_ALERT_WINDOW)
 * - 无障碍服务 (Accessibility Service)
 * - MIUI 额外权限提示
 * - Android 16 受限设置说明 + ADB 命令提示
 */
class PermissionsGuideActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPermissionsGuideBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPermissionsGuideBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnOpenOverlaySettings.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        binding.btnOpenAccessibilitySettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        binding.btnShowAdbCommand.setOnClickListener {
            showAdbCommandDialog()
        }
    }

    private fun showAdbCommandDialog() {
        val adbCommand = "adb shell settings put secure enabled_accessibility_services " +
                "com.autoclicker/.service.AutoClickAccessibilityService"

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("ADB 授权命令")
            .setMessage(
                """
                Android 16 (以及部分 MIUI/HyperOS 版本) 可能限制了在设置中直接开启侧载应用的无障碍服务。
                
                请通过电脑执行以下 ADB 命令：
                
                $ adb shell settings put secure enabled_accessibility_services com.autoclicker/.service.AutoClickAccessibilityService
                
                然后重启无障碍服务：
                $ adb shell settings put secure accessibility_enabled 1
                
                注意：需要先在电脑上安装 Android SDK Platform Tools。
                """.trimIndent()
            )
            .setPositiveButton("复制命令", null)
            .setNegativeButton("关闭", null)
            .show()
    }
}
