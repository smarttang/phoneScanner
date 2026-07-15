package com.phonescanner

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import dalvik.system.DexFile

data class AppReport(
    val packageName: String,
    val appName: String,
    val icon: android.graphics.drawable.Drawable?,
    val trackers: List<Tracker>,
    val riskLevel: RiskLevel,
    val issues: List<String>
)

enum class RiskLevel {
    HIGH, MEDIUM, LOW, SAFE
}

class AppAnalyzer(private val context: Context) {

    fun analyzeInstalledApps(): List<AppReport> {
        val pm = context.packageManager
        val packages = pm.getInstalledPackages(PackageManager.GET_META_DATA)

        return packages
            .filter { it.applicationInfo != null && it.packageName != context.packageName }
            .map { analyzeApp(it) }
            .sortedByDescending { it.trackers.size }
    }

    fun analyzeApp(packageInfo: PackageInfo): AppReport = analyzeAppInternal(packageInfo)

    private fun analyzeAppInternal(packageInfo: PackageInfo): AppReport {
        val pm = context.packageManager
        val packageName = packageInfo.packageName
        val appInfo = packageInfo.applicationInfo
        val appName = appInfo?.loadLabel(pm)?.toString() ?: packageName
        val icon = try {
            appInfo?.loadIcon(pm)
        } catch (e: Exception) {
            null
        }

        // 扫描追踪SDK
        val trackers = scanForTrackers(packageInfo)

        // 评估风险等级
        val riskLevel = calculateRiskLevel(trackers)

        // 生成问题列表
        val issues = generateIssues(trackers)

        return AppReport(
            packageName = packageName,
            appName = appName,
            icon = icon,
            trackers = trackers,
            riskLevel = riskLevel,
            issues = issues
        )
    }

    private fun scanForTrackers(packageInfo: PackageInfo): List<Tracker> {
        val foundTrackers = mutableListOf<Tracker>()

        try {
            val sourceDir = packageInfo.applicationInfo?.sourceDir ?: return foundTrackers
            val dexFile = DexFile(sourceDir)
            val entries = dexFile.entries()

            val classList = mutableListOf<String>()
            while (entries.hasMoreElements()) {
                classList.add(entries.nextElement())
            }

            // 匹配已知追踪SDK
            TrackerDatabase.knownTrackers.forEach { tracker ->
                if (classList.any { it.startsWith(tracker.packagePattern) }) {
                    foundTrackers.add(tracker)
                }
            }

            dexFile.close()
        } catch (e: Exception) {
            // 某些系统应用可能无法读取，忽略
        }

        return foundTrackers
    }

    private fun calculateRiskLevel(trackers: List<Tracker>): RiskLevel {
        return when {
            trackers.isEmpty() -> RiskLevel.SAFE
            trackers.size <= 2 -> RiskLevel.LOW
            trackers.size <= 5 -> RiskLevel.MEDIUM
            else -> RiskLevel.HIGH
        }
    }

    private fun generateIssues(trackers: List<Tracker>): List<String> {
        val issues = mutableListOf<String>()

        if (trackers.isEmpty()) {
            issues.add("未检测到追踪SDK")
        } else {
            issues.add("包含 ${trackers.size} 个追踪/分析 SDK")

            val adTrackers = trackers.filter { it.category.contains("广告") }
            if (adTrackers.isNotEmpty()) {
                issues.add("包含 ${adTrackers.size} 个广告SDK")
            }

            val analyticsTrackers = trackers.filter { it.category.contains("分析") }
            if (analyticsTrackers.isNotEmpty()) {
                issues.add("包含 ${analyticsTrackers.size} 个数据分析SDK")
            }
        }

        return issues
    }
}
