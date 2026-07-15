package com.phonescanner

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.github.mikephil.charting.animation.Easing
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.PercentFormatter
import com.google.android.material.appbar.MaterialToolbar

class DetailedReportActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detailed_report)

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener { finish() }
        findViewById<com.google.android.material.button.MaterialButton>(R.id.backButton).setOnClickListener { finish() }

        val reports = ScanResultHolder.reports
        if (reports.isEmpty()) {
            return
        }

        setupCharts(reports)
        setupStats(reports)
        setupAppList(reports)
        setupRecommendations(reports)
    }

    private fun setupCharts(reports: List<ComprehensiveReport>) {
        val avgScore = reports.map { it.privacyScore }.average().toInt()
        val grade = when {
            avgScore >= 90 -> "A+"
            avgScore >= 80 -> "A"
            avgScore >= 70 -> "B"
            avgScore >= 60 -> "C"
            avgScore >= 50 -> "D"
            else -> "F"
        }

        findViewById<TextView>(R.id.scoreText).text = "$avgScore"
        findViewById<TextView>(R.id.gradeText).text = "等级 $grade"

        // 评分环形图
        val scoreChart = findViewById<PieChart>(R.id.scoreChart)
        val scoreEntries = listOf(
            PieEntry(avgScore.toFloat(), "得分"),
            PieEntry((100 - avgScore).toFloat(), "")
        )
        val scoreSet = PieDataSet(scoreEntries, "").apply {
            colors = listOf(Color.parseColor("#0066B3"), Color.parseColor("#243447"))
            sliceSpace = 0f
            valueTextSize = 0f
        }
        scoreChart.apply {
            data = PieData(scoreSet)
            setDrawHoleEnabled(true)
            holeRadius = 55f
            transparentCircleRadius = 0f
            setHoleColor(Color.TRANSPARENT)
            animateY(800, Easing.EaseInOutQuad)
            description.isEnabled = false
            legend.isEnabled = false
            setTouchEnabled(false)
            invalidate()
        }

        // 风险分布饼图
        val high = reports.count { it.riskLevel == RiskLevel.HIGH }
        val medium = reports.count { it.riskLevel == RiskLevel.MEDIUM }
        val low = reports.count { it.riskLevel == RiskLevel.LOW }
        val safe = reports.count { it.riskLevel == RiskLevel.SAFE }

        val riskChart = findViewById<PieChart>(R.id.riskChart)
        val riskEntries = mutableListOf<PieEntry>()
        if (high > 0) riskEntries.add(PieEntry(high.toFloat(), "高风险 $high"))
        if (medium > 0) riskEntries.add(PieEntry(medium.toFloat(), "中风险 $medium"))
        if (low > 0) riskEntries.add(PieEntry(low.toFloat(), "低风险 $low"))
        if (safe > 0) riskEntries.add(PieEntry(safe.toFloat(), "安全 $safe"))

        if (riskEntries.isNotEmpty()) {
            val riskColors = listOf(
                Color.parseColor("#E53935"),
                Color.parseColor("#FB8C00"),
                Color.parseColor("#43A047"),
                Color.parseColor("#1E88E5")
            )
            val riskSet = PieDataSet(riskEntries, "").apply {
                colors = riskColors.take(riskEntries.size)
                valueTextSize = 11f
                valueTextColor = Color.WHITE
                valueFormatter = PercentFormatter(riskChart)
            }
            riskChart.apply {
                data = PieData(riskSet)
                setUsePercentValues(true)
                setDrawHoleEnabled(true)
                holeRadius = 50f
                setHoleColor(Color.TRANSPARENT)
                animateY(800, Easing.EaseInOutQuad)
                description.isEnabled = false
                legend.isEnabled = false
                setTouchEnabled(true)
                invalidate()
            }
        }
    }

    private fun setupStats(reports: List<ComprehensiveReport>) {
        findViewById<TextView>(R.id.statTrackers).text = reports.sumOf { it.trackers.size }.toString()
        findViewById<TextView>(R.id.statIssues).text = reports.sumOf { it.issues.size }.toString()
        findViewById<TextView>(R.id.statPermissions).text =
            reports.sumOf { it.permissionReport.dangerousCount }.toString()
    }

    private fun setupAppList(reports: List<ComprehensiveReport>) {
        val container = findViewById<LinearLayout>(R.id.appListContainer)
        val topApps = reports
            .filter { it.riskLevel == RiskLevel.HIGH || it.issues.isNotEmpty() }
            .sortedBy { it.privacyScore }
            .take(8)

        topApps.forEach { report ->
            val item = LayoutInflater.from(this).inflate(R.layout.item_app_report, container, false)
            item.findViewById<TextView>(R.id.appName).text = report.appName
            item.findViewById<TextView>(R.id.appCategory).text = "${report.category.toChinese()} · 评分 ${report.privacyScore}/100"
            item.findViewById<TextView>(R.id.appScore).text = when (report.riskLevel) {
                RiskLevel.HIGH -> "高风险"
                RiskLevel.MEDIUM -> "中风险"
                RiskLevel.LOW -> "低风险"
                RiskLevel.SAFE -> "安全"
            }
            item.findViewById<TextView>(R.id.appIssues).text = if (report.issues.isNotEmpty()) {
                report.issues.joinToString("\n\n") { issue ->
                    val icon = when (issue.severity) {
                        IssueSeverity.CRITICAL -> "●"
                        IssueSeverity.HIGH -> "◆"
                        IssueSeverity.MEDIUM -> "◇"
                        IssueSeverity.LOW -> "○"
                    }
                    "$icon [${issue.category.toChinese()}] ${issue.title}\n  ${issue.description}"
                }
            } else "未发现明显问题"
            val trackersTv = item.findViewById<TextView>(R.id.appTrackers)
            if (report.trackers.isNotEmpty()) {
                trackersTv.visibility = View.VISIBLE
                trackersTv.text = "追踪SDK: ${report.trackers.take(8).joinToString("、") { it.name }}" +
                    if (report.trackers.size > 8) " 等${report.trackers.size}个" else ""
            }
            val extraTv = item.findViewById<TextView>(R.id.appExtra)
            val extraParts = mutableListOf<String>()
            report.networkBehavior?.let { net ->
                if (net.totalBytes > 0) extraParts.add("流量 ${formatBytes(net.totalBytes)}")
            }
            report.backgroundBehavior?.let { bg ->
                if (bg.totalBackgroundTime > 0) extraParts.add("后台 ${formatDuration(bg.totalBackgroundTime)}")
            }
            if (extraParts.isNotEmpty()) {
                extraTv.visibility = View.VISIBLE
                extraTv.text = extraParts.joinToString(" · ")
            }
            val recTv = item.findViewById<TextView>(R.id.appRecommend)
            if (report.recommendations.isNotEmpty()) {
                recTv.visibility = View.VISIBLE
                recTv.text = "建议: ${report.recommendations.first()}"
            }
            container.addView(item)
        }
    }

    private fun setupRecommendations(reports: List<ComprehensiveReport>) {
        val avgScore = reports.map { it.privacyScore }.average().toInt()
        val recommendText = findViewById<TextView>(R.id.recommendText)
        findViewById<View>(R.id.recommendCard).visibility = View.VISIBLE

        recommendText.text = when {
            avgScore >= 80 -> "您的设备隐私状况良好，建议定期扫描以保持最佳状态。"
            avgScore >= 60 -> "建议在系统设置中检查并撤销不必要的应用权限，限制高风险应用的后台活动。"
            else -> "1. 在设置中撤销不必要的敏感权限\n" +
                    "2. 限制高风险应用的后台活动\n" +
                    "3. 考虑卸载或替换隐私表现较差的应用\n" +
                    "4. 定期进行隐私扫描"
        }
    }

    private fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024 * 1024 -> "%.1fGB".format(bytes / (1024.0 * 1024 * 1024))
        bytes >= 1024 * 1024 -> "%.1fMB".format(bytes / (1024.0 * 1024))
        bytes >= 1024 -> "%.1fKB".format(bytes / 1024.0)
        else -> "${bytes}B"
    }

    private fun formatDuration(millis: Long): String {
        val hours = millis / (1000 * 60 * 60)
        return when {
            hours >= 24 -> "${hours / 24}天"
            hours > 0 -> "${hours}小时"
            else -> "${millis / (1000 * 60)}分钟"
        }
    }
}
