package com.phonescanner

/**
 * 用于在 MainActivity 和 DetailedReportActivity 之间传递综合分析结果。
 * 因 ComprehensiveReport 结构复杂，使用单例暂存扫描结果。
 */
object ScanResultHolder {
    @Volatile
    var reports: List<ComprehensiveReport> = emptyList()
        private set

    /** 最近一次扫描的日志记录，返回主页时恢复显示 */
    @Volatile
    var lastScanLogs: List<String> = emptyList()
        private set

    fun setReports(newReports: List<ComprehensiveReport>) {
        reports = newReports
    }

    fun setScanLogs(logs: List<String>) {
        lastScanLogs = logs
    }
}
