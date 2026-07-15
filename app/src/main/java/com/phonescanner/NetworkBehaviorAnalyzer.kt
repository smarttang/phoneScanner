package com.phonescanner

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import androidx.annotation.RequiresApi
import java.util.Calendar

data class NetworkBehavior(
    val packageName: String,
    val totalBytes: Long,
    val uploadBytes: Long,
    val downloadBytes: Long,
    val suspiciousRatio: Boolean,
    val nightActivity: Boolean
)

/**
 * 注意：Android Q+ 限制了 per-app 网络统计的访问（需要 subscriberId），
 * 普通应用通常无法获取其他应用的流量数据，此分析器可能返回 null。
 */
@RequiresApi(Build.VERSION_CODES.M)
class NetworkBehaviorAnalyzer(private val context: Context) {

    private val networkStatsManager = context.getSystemService(Context.NETWORK_STATS_SERVICE)
        as NetworkStatsManager

    fun analyzeNetworkBehavior(uid: Int, packageName: String, days: Int = 7): NetworkBehavior? {
        return try {
            val calendar = Calendar.getInstance()
            val endTime = calendar.timeInMillis
            calendar.add(Calendar.DAY_OF_YEAR, -days)
            val startTime = calendar.timeInMillis

            var totalRx = 0L
            var totalTx = 0L

            // 尝试获取移动网络流量（subscriberId 在 Android Q+ 难以获取，可能失败）
            try {
                @Suppress("DEPRECATION")
                val mobileStats = networkStatsManager.queryDetailsForUid(
                    ConnectivityManager.TYPE_MOBILE,
                    null,
                    startTime,
                    endTime,
                    uid
                )
                mobileStats?.use { stats ->
                    val bucket = NetworkStats.Bucket()
                    while (stats.hasNextBucket()) {
                        stats.getNextBucket(bucket)
                        totalRx += bucket.rxBytes
                        totalTx += bucket.txBytes
                    }
                }
            } catch (_: Exception) { }

            // 尝试 WiFi
            try {
                @Suppress("DEPRECATION")
                val wifiStats = networkStatsManager.queryDetailsForUid(
                    ConnectivityManager.TYPE_WIFI,
                    null,
                    startTime,
                    endTime,
                    uid
                )
                wifiStats?.use { stats ->
                    val bucket = NetworkStats.Bucket()
                    while (stats.hasNextBucket()) {
                        stats.getNextBucket(bucket)
                        totalRx += bucket.rxBytes
                        totalTx += bucket.txBytes
                    }
                }
            } catch (_: Exception) { }

            if (totalRx == 0L && totalTx == 0L) return null

            val total = totalRx + totalTx
            val uploadRatio = if (totalRx > 0) totalTx.toDouble() / totalRx else 0.0

            NetworkBehavior(
                packageName = packageName,
                totalBytes = total,
                uploadBytes = totalTx,
                downloadBytes = totalRx,
                suspiciousRatio = uploadRatio > 0.3,
                nightActivity = false
            )
        } catch (_: Exception) {
            null
        }
    }
}
