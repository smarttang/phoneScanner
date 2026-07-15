package com.phonescanner

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.RequiresApi

data class ComprehensiveReport(
    val packageName: String,
    val appName: String,
    val category: AppCategory,
    val trackers: List<Tracker>,
    val permissionReport: PermissionReport,
    val networkBehavior: NetworkBehavior?,
    val backgroundBehavior: BackgroundBehavior?,
    val privacyScore: Int,
    val riskLevel: RiskLevel,
    val issues: List<PrivacyIssue>,
    val recommendations: List<String>
)

data class PrivacyIssue(
    val title: String,
    val description: String,
    val severity: IssueSeverity,
    val category: IssueCategory
)

enum class IssueSeverity { CRITICAL, HIGH, MEDIUM, LOW }

enum class IssueCategory {
    PERMISSION,          // 权限
    NETWORK,             // 网络
    BACKGROUND,          // 后台
    TRACKER,             // 追踪器
    DATA_COLLECTION,     // 数据收集
    SECURITY_CONFIG,     // 安全配置
    DATA_SHARING,        // 数据共享/跨应用追踪
    SENSOR_ACCESS,       // 传感器/敏感访问
    PERSISTENCE          // 存储/持久化
}

fun IssueCategory.toChinese(): String = when (this) {
    IssueCategory.PERMISSION -> "权限"
    IssueCategory.NETWORK -> "网络"
    IssueCategory.BACKGROUND -> "后台"
    IssueCategory.TRACKER -> "追踪器"
    IssueCategory.DATA_COLLECTION -> "数据收集"
    IssueCategory.SECURITY_CONFIG -> "安全配置"
    IssueCategory.DATA_SHARING -> "数据共享"
    IssueCategory.SENSOR_ACCESS -> "敏感访问"
    IssueCategory.PERSISTENCE -> "存储"
}

@RequiresApi(Build.VERSION_CODES.M)
class ComprehensiveAnalyzer(private val context: Context) {

    private val appAnalyzer = AppAnalyzer(context)
    private val permissionAnalyzer = PermissionAnalyzer(context)
    private val networkAnalyzer = NetworkBehaviorAnalyzer(context)
    private val backgroundAnalyzer = BackgroundBehaviorAnalyzer(context)
    private val manifestAnalyzer = ManifestAnalyzer(context.packageManager)

    fun analyzeApp(packageInfo: PackageInfo): ComprehensiveReport {
        val pm = context.packageManager
        val packageName = packageInfo.packageName
        val appInfo = packageInfo.applicationInfo ?: run {
            return createEmptyReport(packageName, packageName)
        }
        val appName = appInfo.loadLabel(pm).toString()
        val category = AppCategorizer.categorize(packageInfo, appName)

        val basicReport = appAnalyzer.analyzeApp(packageInfo)
        val trackers = basicReport.trackers
        val permissionReport = permissionAnalyzer.analyzePermissions(packageInfo)

        val networkBehavior = try {
            networkAnalyzer.analyzeNetworkBehavior(appInfo.uid, packageName)
        } catch (_: Exception) {
            null
        }

        val backgroundBehavior = backgroundAnalyzer.analyzeBackgroundBehavior(packageName)
        val manifestReport = manifestAnalyzer.analyze(packageInfo)

        val issues = mutableListOf<PrivacyIssue>()
        var privacyScore = 100

        // === SECURITY_CONFIG ===
        if (manifestReport.usesCleartextTraffic) {
            issues.add(PrivacyIssue(
                title = "允许明文HTTP传输",
                description = "应用配置允许不加密的HTTP连接，数据可能在传输中被窃听",
                severity = IssueSeverity.HIGH,
                category = IssueCategory.SECURITY_CONFIG
            ))
            privacyScore -= 12
        }
        if (manifestReport.hasExportedComponents) {
            issues.add(PrivacyIssue(
                title = "存在导出组件",
                description = "应用有未受保护的导出 Activity/Service/Receiver，可能被其他应用调用",
                severity = IssueSeverity.MEDIUM,
                category = IssueCategory.SECURITY_CONFIG
            ))
            privacyScore -= 5
        }

        // === PERSISTENCE ===
        if (manifestReport.manageExternalStorage) {
            issues.add(PrivacyIssue(
                title = "申请全部文件访问权限",
                description = "应用申请了「所有文件访问」权限，可读写设备上任意文件",
                severity = IssueSeverity.CRITICAL,
                category = IssueCategory.PERSISTENCE
            ))
            privacyScore -= 15
        }

        // === BACKGROUND (开机自启) ===
        if (manifestReport.receiveBootCompleted) {
            issues.add(PrivacyIssue(
                title = "支持开机自启动",
                description = "应用可在开机后自动启动，增加后台活跃和隐私风险",
                severity = IssueSeverity.MEDIUM,
                category = IssueCategory.BACKGROUND
            ))
            privacyScore -= 5
        }

        // === PERMISSION (权限组合风险) ===
        val hasLocation = permissionReport.permissions.any { it.isGranted && it.name.contains("LOCATION") }
        val hasContacts = permissionReport.permissions.any { it.isGranted && it.name.contains("CONTACTS") }
        val hasCamera = permissionReport.permissions.any { it.isGranted && it.name.contains("CAMERA") }
        val hasMic = permissionReport.permissions.any { it.isGranted && it.name.contains("RECORD_AUDIO") }
        val comboCount = listOf(hasLocation, hasContacts, hasCamera, hasMic).count { it }
        if (comboCount >= 3) {
            issues.add(PrivacyIssue(
                title = "敏感权限组合过多",
                description = "同时授予了定位、通讯录、相机、麦克风中的 ${comboCount} 项，可构建详细用户画像",
                severity = IssueSeverity.HIGH,
                category = IssueCategory.PERMISSION
            ))
            privacyScore -= 8
        }

        // === DATA_SHARING (跨应用追踪) ===
        val attributionTrackers = trackers.filter { it.category.contains("归因") || it.category.contains("广告") }
        if (attributionTrackers.size >= 2) {
            issues.add(PrivacyIssue(
                title = "存在跨应用追踪能力",
                description = "包含 ${attributionTrackers.size} 个广告/归因SDK（${attributionTrackers.take(3).joinToString("、") { it.name }}），可能跨应用关联用户",
                severity = IssueSeverity.HIGH,
                category = IssueCategory.DATA_SHARING
            ))
            privacyScore -= 10
        }

        if (trackers.size > 5) {
            issues.add(PrivacyIssue(
                title = "包含过多追踪SDK",
                description = "检测到 ${trackers.size} 个追踪/分析SDK，可能在大量收集你的行为数据",
                severity = IssueSeverity.HIGH,
                category = IssueCategory.TRACKER
            ))
            privacyScore -= 15
        } else if (trackers.isNotEmpty()) {
            issues.add(PrivacyIssue(
                title = "包含追踪SDK",
                description = "检测到 ${trackers.size} 个追踪/分析SDK：${trackers.take(3).joinToString("、") { it.name }}",
                severity = if (trackers.size > 2) IssueSeverity.MEDIUM else IssueSeverity.LOW,
                category = IssueCategory.TRACKER
            ))
            privacyScore -= trackers.size * 3
        }

        if (permissionReport.unnecessaryPermissions.isNotEmpty()) {
            issues.add(PrivacyIssue(
                title = "申请了不必要的敏感权限",
                description = "申请了 ${permissionReport.unnecessaryPermissions.take(5).joinToString("、")} 等权限，" +
                        "对于${category.toChinese()}类应用可能并不需要",
                severity = IssueSeverity.CRITICAL,
                category = IssueCategory.PERMISSION
            ))
            privacyScore -= 20
        }

        if (permissionReport.dangerousCount > 5) {
            issues.add(PrivacyIssue(
                title = "授予了多个危险权限",
                description = "已授予 ${permissionReport.dangerousCount} 个危险权限（位置、通讯录、相机等）",
                severity = IssueSeverity.HIGH,
                category = IssueCategory.PERMISSION
            ))
            privacyScore -= 10
        }

        // === SENSOR_ACCESS (高敏感权限) ===
        val hasCallLog = permissionReport.permissions.any { it.isGranted && it.name.contains("CALL_LOG") }
        val hasSms = permissionReport.permissions.any { it.isGranted && it.name.contains("READ_SMS") }
        val needsSensitiveComms = category == AppCategory.SOCIAL || category == AppCategory.FINANCE
        if ((hasCallLog || hasSms) && !needsSensitiveComms) {
            issues.add(PrivacyIssue(
                title = "获取通话或短信权限",
                description = "该${category.toChinese()}类应用可读取通话记录或短信内容，存在过度收集风险",
                severity = IssueSeverity.CRITICAL,
                category = IssueCategory.SENSOR_ACCESS
            ))
            privacyScore -= 12
        }

        networkBehavior?.let { net ->
            if (net.suspiciousRatio && net.uploadBytes > 1024 * 1024) {
                issues.add(PrivacyIssue(
                    title = "上传数据量异常",
                    description = "过去7天上传了 ${formatBytes(net.uploadBytes)}，占总流量的 ${(net.uploadBytes * 100 / maxOf(1, net.totalBytes))}%，可能在大量上传数据",
                    severity = IssueSeverity.HIGH,
                    category = IssueCategory.NETWORK
                ))
                privacyScore -= 15
            }
            if (net.totalBytes > 100 * 1024 * 1024) {
                issues.add(PrivacyIssue(
                    title = "流量消耗较大",
                    description = "过去7天消耗 ${formatBytes(net.totalBytes)} 流量（↑${formatBytes(net.uploadBytes)} ↓${formatBytes(net.downloadBytes)}）",
                    severity = IssueSeverity.MEDIUM,
                    category = IssueCategory.DATA_COLLECTION
                ))
                privacyScore -= 5
            }
        }

        backgroundBehavior?.let { bg ->
            if (bg.isAlwaysActive) {
                issues.add(PrivacyIssue(
                    title = "长期在后台活跃",
                    description = "过去7天后台活跃 ${formatDuration(bg.totalBackgroundTime)}，占总时间 ${(bg.backgroundRatio * 100).toInt()}%",
                    severity = IssueSeverity.HIGH,
                    category = IssueCategory.BACKGROUND
                ))
                privacyScore -= 15
            }
            if (bg.wakeupCount > 100) {
                issues.add(PrivacyIssue(
                    title = "频繁唤醒",
                    description = "过去7天唤醒了 ${bg.wakeupCount} 次，可能影响电池寿命",
                    severity = IssueSeverity.MEDIUM,
                    category = IssueCategory.BACKGROUND
                ))
                privacyScore -= 5
            }
        }

        val recommendations = generateRecommendations(issues)
        val riskLevel = when {
            privacyScore >= 80 -> RiskLevel.SAFE
            privacyScore >= 60 -> RiskLevel.LOW
            privacyScore >= 40 -> RiskLevel.MEDIUM
            else -> RiskLevel.HIGH
        }

        return ComprehensiveReport(
            packageName = packageName,
            appName = appName,
            category = category,
            trackers = trackers,
            permissionReport = permissionReport,
            networkBehavior = networkBehavior,
            backgroundBehavior = backgroundBehavior,
            privacyScore = maxOf(0, privacyScore),
            riskLevel = riskLevel,
            issues = issues.sortedByDescending { when (it.severity) {
                IssueSeverity.CRITICAL -> 4
                IssueSeverity.HIGH -> 3
                IssueSeverity.MEDIUM -> 2
                IssueSeverity.LOW -> 1
            } },
            recommendations = recommendations
        )
    }

    private fun createEmptyReport(packageName: String, appName: String): ComprehensiveReport {
        return ComprehensiveReport(
            packageName = packageName,
            appName = appName,
            category = AppCategory.UNKNOWN,
            trackers = emptyList(),
            permissionReport = PermissionReport(emptyList(), 0, emptyList(), 100),
            networkBehavior = null,
            backgroundBehavior = null,
            privacyScore = 100,
            riskLevel = RiskLevel.SAFE,
            issues = emptyList(),
            recommendations = listOf("无法分析此应用")
        )
    }

    private fun generateRecommendations(issues: List<PrivacyIssue>): List<String> {
        val recs = mutableSetOf<String>()
        issues.forEach { issue ->
            when (issue.category) {
                IssueCategory.PERMISSION -> recs.add("在系统设置中撤销不必要的权限")
                IssueCategory.BACKGROUND -> recs.add("限制此应用的后台活动")
                IssueCategory.NETWORK -> recs.add("使用时注意数据安全，避免输入敏感信息")
                IssueCategory.TRACKER -> recs.add("考虑使用替代应用或开启隐私保护")
                IssueCategory.DATA_COLLECTION -> recs.add("关注应用流量消耗，必要时限制后台网络")
                IssueCategory.SECURITY_CONFIG -> recs.add("注意应用安全配置，避免在不可信网络下使用")
                IssueCategory.DATA_SHARING -> recs.add("该应用可能跨应用追踪，可考虑限制广告ID或使用替代应用")
                IssueCategory.SENSOR_ACCESS -> recs.add("撤销通话记录、短信等敏感权限")
                IssueCategory.PERSISTENCE -> recs.add("谨慎授予全部文件访问权限，定期检查存储访问")
                else -> { }
            }
        }
        if (recs.isEmpty()) recs.add("这个应用的隐私表现不错！")
        return recs.toList()
    }

    private fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024 * 1024 -> "%.2f GB".format(bytes / (1024.0 * 1024 * 1024))
        bytes >= 1024 * 1024 -> "%.2f MB".format(bytes / (1024.0 * 1024))
        bytes >= 1024 -> "%.2f KB".format(bytes / 1024.0)
        else -> "$bytes B"
    }

    private fun formatDuration(millis: Long): String {
        val hours = millis / (1000 * 60 * 60)
        return when {
            hours >= 24 -> "${hours / 24}天${hours % 24}小时"
            hours > 0 -> "${hours}小时"
            else -> "${millis / (1000 * 60)}分钟"
        }
    }
}
