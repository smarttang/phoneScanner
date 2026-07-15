package com.phonescanner

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.Manifest

data class PermissionReport(
    val permissions: List<PermissionDetail>,
    val dangerousCount: Int,
    val unnecessaryPermissions: List<String>,
    val riskScore: Int
)

data class PermissionDetail(
    val name: String,
    val displayName: String,
    val level: PermissionLevel,
    val description: String,
    val isGranted: Boolean,
    val isNecessary: Boolean
)

enum class PermissionLevel { DANGEROUS, NORMAL }

class PermissionAnalyzer(private val context: Context) {

    private val dangerousPermissions = setOf(
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.READ_SMS,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.GET_ACCOUNTS,
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
        Manifest.permission.ACCESS_MEDIA_LOCATION
    )

    fun analyzePermissions(packageInfo: PackageInfo): PermissionReport {
        val pm = context.packageManager
        val requestedPermissions = packageInfo.requestedPermissions ?: emptyArray()
        val grantedFlags = packageInfo.requestedPermissionsFlags ?: IntArray(0)

        val permissionDetails = requestedPermissions.mapIndexed { index, permName ->
            val isGranted = index < grantedFlags.size &&
                (grantedFlags[index] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            val level = if (dangerousPermissions.contains(permName)) PermissionLevel.DANGEROUS else PermissionLevel.NORMAL
            val displayName = getPermissionDisplayName(permName)
            val description = getPermissionDescription(permName)
            val appName = packageInfo.applicationInfo?.loadLabel(pm)?.toString()?.lowercase() ?: ""
            val isNecessary = isPermissionNecessaryForApp(permName, appName)

            PermissionDetail(
                name = permName,
                displayName = displayName,
                level = level,
                description = description,
                isGranted = isGranted,
                isNecessary = isNecessary
            )
        }

        val dangerousCount = permissionDetails.count { it.level == PermissionLevel.DANGEROUS && it.isGranted }
        val unnecessary = permissionDetails
            .filter { !it.isNecessary && it.level == PermissionLevel.DANGEROUS }
            .map { it.displayName }
        val riskScore = calculatePermissionRiskScore(permissionDetails)

        return PermissionReport(
            permissions = permissionDetails,
            dangerousCount = dangerousCount,
            unnecessaryPermissions = unnecessary,
            riskScore = riskScore
        )
    }

    private fun getPermissionDisplayName(permission: String): String = when (permission) {
        Manifest.permission.READ_CONTACTS -> "读取通讯录"
        Manifest.permission.ACCESS_FINE_LOCATION -> "精确定位"
        Manifest.permission.ACCESS_COARSE_LOCATION -> "粗略定位"
        Manifest.permission.CAMERA -> "相机"
        Manifest.permission.RECORD_AUDIO -> "麦克风"
        Manifest.permission.READ_SMS -> "读取短信"
        Manifest.permission.READ_PHONE_STATE -> "读取手机状态"
        Manifest.permission.READ_CALL_LOG -> "读取通话记录"
        Manifest.permission.GET_ACCOUNTS -> "获取账户信息"
        Manifest.permission.READ_EXTERNAL_STORAGE -> "读取存储"
        Manifest.permission.WRITE_EXTERNAL_STORAGE -> "写入存储"
        Manifest.permission.ACCESS_MEDIA_LOCATION -> "访问媒体位置"
        else -> permission.split(".").lastOrNull() ?: permission
    }

    private fun getPermissionDescription(permission: String): String = when (permission) {
        Manifest.permission.READ_CONTACTS -> "可以读取你的所有联系人信息"
        Manifest.permission.ACCESS_FINE_LOCATION -> "可以精确知道你的位置（误差10米内）"
        Manifest.permission.CAMERA -> "可以随时打开摄像头拍照/录像"
        Manifest.permission.RECORD_AUDIO -> "可以随时打开麦克风录音"
        Manifest.permission.READ_SMS -> "可以读取你的所有短信内容"
        Manifest.permission.READ_PHONE_STATE -> "可以获取你的手机号、IMEI等设备信息"
        else -> "需要此权限"
    }

    private fun isPermissionNecessaryForApp(permission: String, appName: String): Boolean = when (permission) {
        Manifest.permission.CAMERA -> appName.contains("相机") || appName.contains("camera") ||
            appName.contains("抖音") || appName.contains("微信") || appName.contains("拍照")
        Manifest.permission.READ_CONTACTS -> appName.contains("微信") || appName.contains("qq") ||
            appName.contains("电话") || appName.contains("通讯录")
        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION ->
            appName.contains("地图") || appName.contains("导航") || appName.contains("外卖") || appName.contains("打车")
        else -> true
    }

    private fun calculatePermissionRiskScore(permissions: List<PermissionDetail>): Int {
        var score = 0
        permissions.forEach { perm ->
            if (perm.isGranted && perm.level == PermissionLevel.DANGEROUS) {
                score += if (perm.isNecessary) 5 else 15
            }
        }
        return maxOf(0, 100 - score)
    }
}
