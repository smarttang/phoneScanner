package com.phonescanner

import android.app.AppOpsManager
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.TextView
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var scanButton: MaterialButton
    private lateinit var scanLogs: Array<TextView>
    private val scanLogQueue = ArrayDeque<String>(5)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        scanButton = findViewById(R.id.scanButton)
        scanLogs = arrayOf(
            findViewById(R.id.scanLog1),
            findViewById(R.id.scanLog2),
            findViewById(R.id.scanLog3),
            findViewById(R.id.scanLog4),
            findViewById(R.id.scanLog5)
        )

        // 启动时直接检查并请求权限
        if (!hasUsageStatsPermission()) {
            showPermissionDialog()
        }

        scanButton.setOnClickListener {
            if (hasUsageStatsPermission()) {
                startComprehensiveScan()
            } else {
                showPermissionDialog()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!hasUsageStatsPermission()) {
            findViewById<TextView>(R.id.titleText).postDelayed({
                if (!hasUsageStatsPermission()) {
                    findViewById<TextView>(R.id.subtitleText)?.text = "请先授予使用情况访问权限"
                }
            }, 300)
        }
        // 从报告页返回时恢复显示扫描记录
        restoreScanLogs()
    }

    private fun restoreScanLogs() {
        val logs = ScanResultHolder.lastScanLogs
        if (logs.isNotEmpty()) {
            scanLogQueue.clear()
            scanLogQueue.addAll(logs.takeLast(5))
            val list = scanLogQueue.toList()
            scanLogs.forEachIndexed { i, tv ->
                if (i < list.size) {
                    tv.text = "• ${list[i]}"
                    tv.visibility = TextView.VISIBLE
                    tv.setTextColor(
                        if (i == list.size - 1) getColor(R.color.primary)
                        else getColor(R.color.on_surface_variant)
                    )
                } else {
                    tv.visibility = TextView.GONE
                }
            }
        }
    }

    private fun showPermissionDialog() {
        AlertDialog.Builder(this)
            .setTitle("权限说明")
            .setMessage("隐私洞察需要「使用情况访问」权限才能进行深度扫描（分析应用后台行为、流量等）。\n\n点击确认将跳转到设置页面，请找到本应用并开启权限。")
            .setPositiveButton("确认") { _, _ ->
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun hasUsageStatsPermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun appendScanLog(msg: String) {
        runOnUiThread {
            if (scanLogQueue.size >= 5) scanLogQueue.removeFirst()
            scanLogQueue.addLast(msg)
            val list = scanLogQueue.toList()
            scanLogs.forEachIndexed { i, tv ->
                if (i < list.size) {
                    tv.text = "• ${list[i]}"
                    tv.visibility = TextView.VISIBLE
                    tv.setTextColor(
                        if (i == list.size - 1) getColor(R.color.primary)
                        else getColor(R.color.on_surface_variant)
                    )
                } else {
                    tv.visibility = TextView.GONE
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.M)
    private fun startComprehensiveScan() {
        scanButton.isEnabled = false
        scanButton.text = "扫描中"
        scanLogs.forEach { it.visibility = TextView.GONE }
        scanLogQueue.clear()
        appendScanLog("正在初始化...")

        lifecycleScope.launch {
            val reports = withContext(Dispatchers.IO) {
                val pm = packageManager
                val packages = pm.getInstalledPackages(
                    PackageManager.GET_META_DATA or PackageManager.GET_PERMISSIONS
                ).filter { pkg ->
                    pkg.applicationInfo != null && pkg.packageName != packageName
                }

                appendScanLog("发现 ${packages.size} 个应用")
                val analyzer = ComprehensiveAnalyzer(this@MainActivity)

                packages.mapIndexed { index, pkg ->
                    val appName = pkg.applicationInfo?.loadLabel(pm)?.toString() ?: pkg.packageName
                    appendScanLog("分析中: $appName")
                    analyzer.analyzeApp(pkg)
                }.sortedBy { it.privacyScore }
            }

            appendScanLog("扫描完成，共 ${reports.size} 个应用")
            scanButton.isEnabled = true
            scanButton.text = "启动扫描"

            ScanResultHolder.setScanLogs(scanLogQueue.toList())
            ScanResultHolder.setReports(reports)
            startActivity(Intent(this@MainActivity, DetailedReportActivity::class.java))
        }
    }
}

data class ReportData(
    val packageName: String,
    val appName: String,
    val trackerCount: Int,
    val riskLevel: String,
    val issues: ArrayList<String>,
    val trackerNames: ArrayList<String>
) : java.io.Serializable
