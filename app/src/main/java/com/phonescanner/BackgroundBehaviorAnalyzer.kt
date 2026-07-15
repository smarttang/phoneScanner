package com.phonescanner

import android.app.usage.UsageEvents
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import java.util.Calendar
import java.util.concurrent.TimeUnit

data class BackgroundBehavior(
    val packageName: String,
    val totalBackgroundTime: Long,
    val foregroundTime: Long,
    val backgroundRatio: Double,
    val wakeupCount: Int,
    val isAlwaysActive: Boolean,
    val batteryImpact: BatteryImpact
)

enum class BatteryImpact { HIGH, MEDIUM, LOW, NONE }

class BackgroundBehaviorAnalyzer(private val context: Context) {

    private val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE)
        as UsageStatsManager

    fun analyzeBackgroundBehavior(packageName: String, days: Int = 7): BackgroundBehavior? {
        return try {
            val calendar = Calendar.getInstance()
            val endTime = calendar.timeInMillis
            calendar.add(Calendar.DAY_OF_YEAR, -days)
            val startTime = calendar.timeInMillis

            val statsList = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            ) ?: return null

            val appStats = statsList.find { it.packageName == packageName } ?: return null
            val foregroundTime = appStats.totalTimeInForeground

            var backgroundTime = 0L
            var lastToBackground = 0L
            var wakeupCount = 0

            val usageEvents = usageStatsManager.queryEvents(startTime, endTime)
            val event = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                if (event.packageName != packageName) continue

                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED -> {
                        lastToBackground = event.timeStamp
                    }
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        if (lastToBackground > 0) {
                            backgroundTime += event.timeStamp - lastToBackground
                            wakeupCount++
                        }
                        lastToBackground = 0
                    }
                }
            }
            if (lastToBackground > 0) {
                backgroundTime += System.currentTimeMillis() - lastToBackground
            }

            val totalTime = foregroundTime + backgroundTime
            val backgroundRatio = if (totalTime > 0) backgroundTime.toDouble() / totalTime else 0.0
            val isAlwaysActive = backgroundRatio > 0.6 && backgroundTime > TimeUnit.HOURS.toMillis(12)

            val batteryImpact = when {
                backgroundTime > TimeUnit.HOURS.toMillis(48) -> BatteryImpact.HIGH
                backgroundTime > TimeUnit.HOURS.toMillis(12) -> BatteryImpact.MEDIUM
                backgroundTime > TimeUnit.HOURS.toMillis(1) -> BatteryImpact.LOW
                else -> BatteryImpact.NONE
            }

            BackgroundBehavior(
                packageName = packageName,
                totalBackgroundTime = backgroundTime,
                foregroundTime = foregroundTime,
                backgroundRatio = backgroundRatio,
                wakeupCount = wakeupCount,
                isAlwaysActive = isAlwaysActive,
                batteryImpact = batteryImpact
            )
        } catch (_: Exception) {
            null
        }
    }
}
