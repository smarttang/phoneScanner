package com.phonescanner

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class ReportActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_report)

        val reportText = findViewById<TextView>(R.id.reportText)
        findViewById<Button>(R.id.backButton).setOnClickListener {
            finish()
        }

        @Suppress("DEPRECATION")
        val reports = intent.getSerializableExtra("REPORT_DATA") as? ArrayList<ReportData>

        if (reports != null) {
            val reportContent = generateReport(reports)
            reportText.text = reportContent
        } else {
            reportText.text = "报告加载失败"
        }
    }

    private fun generateReport(reports: List<ReportData>): String {
        val sb = StringBuilder()

        sb.appendLine("📱 手机应用隐私扫描报告")
        sb.appendLine("=".repeat(30))
        sb.appendLine()

        val highRisk = reports.count { it.riskLevel == "HIGH" }
        val mediumRisk = reports.count { it.riskLevel == "MEDIUM" }
        val lowRisk = reports.count { it.riskLevel == "LOW" }
        val safe = reports.count { it.riskLevel == "SAFE" }

        sb.appendLine("📊 总体概况")
        sb.appendLine("检测应用: ${reports.size}")
        sb.appendLine("🔴 高风险: $highRisk")
        sb.appendLine("🟡 中风险: $mediumRisk")
        sb.appendLine("🟢 低风险: $lowRisk")
        sb.appendLine("✅ 安全: $safe")
        sb.appendLine()
        sb.appendLine("=".repeat(30))
        sb.appendLine()

        // 高风险应用详情
        if (highRisk > 0) {
            sb.appendLine("🔴 高风险应用 ($highRisk 个)")
            sb.appendLine()
            for (report in reports.filter { it.riskLevel == "HIGH" }) {
                sb.appendLine("📱 ${report.appName}")
                sb.appendLine("   包名: ${report.packageName}")
                sb.appendLine("   追踪SDK数量: ${report.trackerCount}")
                for (issue in report.issues) {
                    sb.appendLine("   • $issue")
                }
                if (report.trackerNames.isNotEmpty()) {
                    sb.appendLine("   检测到的SDK:")
                    for (tracker in report.trackerNames.take(5)) {
                        sb.appendLine("     - $tracker")
                    }
                    if (report.trackerNames.size > 5) {
                        sb.appendLine("     ... 还有 ${report.trackerNames.size - 5} 个")
                    }
                }
                sb.appendLine()
            }
            sb.appendLine("=".repeat(30))
            sb.appendLine()
        }

        // 中风险应用列表
        if (mediumRisk > 0) {
            sb.appendLine("🟡 中风险应用 ($mediumRisk 个)")
            sb.appendLine()
            for (report in reports.filter { it.riskLevel == "MEDIUM" }) {
                sb.appendLine("📱 ${report.appName} - ${report.trackerCount} 个SDK")
            }
            sb.appendLine()
        }

        return sb.toString()
    }
}
