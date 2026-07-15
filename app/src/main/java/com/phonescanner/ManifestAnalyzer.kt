package com.phonescanner

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build

/**
 * 分析应用 Manifest 配置，检测安全与隐私相关设置
 */
class ManifestAnalyzer(private val packageManager: PackageManager) {

    data class ManifestReport(
        val usesCleartextTraffic: Boolean,
        val receiveBootCompleted: Boolean,
        val manageExternalStorage: Boolean,
        val hasExportedComponents: Boolean
    )

    fun analyze(packageInfo: PackageInfo): ManifestReport {
        val appInfo = packageInfo.applicationInfo ?: return ManifestReport(
            usesCleartextTraffic = false,
            receiveBootCompleted = false,
            manageExternalStorage = false,
            hasExportedComponents = false
        )

        val usesCleartext = checkCleartextTraffic(appInfo)
        val bootCompleted = packageInfo.requestedPermissions?.any {
            it == "android.permission.RECEIVE_BOOT_COMPLETED"
        } ?: false
        val manageStorage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            packageInfo.requestedPermissions?.any {
                it == "android.permission.MANAGE_EXTERNAL_STORAGE"
            } ?: false
        } else false
        val exported = try {
            val fullInfo = packageManager.getPackageInfo(
                packageInfo.packageName,
                PackageManager.GET_ACTIVITIES or PackageManager.GET_RECEIVERS or PackageManager.GET_SERVICES
            )
            checkExportedComponents(fullInfo)
        } catch (_: Exception) {
            false
        }

        return ManifestReport(
            usesCleartextTraffic = usesCleartext,
            receiveBootCompleted = bootCompleted,
            manageExternalStorage = manageStorage,
            hasExportedComponents = exported
        )
    }

    private fun checkCleartextTraffic(appInfo: ApplicationInfo): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return (appInfo.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC) != 0
    }

    private fun checkExportedComponents(packageInfo: PackageInfo): Boolean {
        val activities = packageInfo.activities?.any { it.exported } ?: false
        val receivers = packageInfo.receivers?.any { it.exported } ?: false
        val services = packageInfo.services?.any { it.exported } ?: false
        return activities || receivers || services
    }
}
