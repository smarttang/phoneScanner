package com.phonescanner

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo

enum class AppCategory {
    SOCIAL, SHOPPING, VIDEO, GAME, TOOL, FINANCE, NEWS, TRAVEL, PHOTO, SYSTEM, UNKNOWN
}

object AppCategorizer {

    private val categoryKeywords = mapOf(
        AppCategory.SOCIAL to listOf("微信", "qq", "微博", "钉钉", "telegram", "whatsapp", "wechat"),
        AppCategory.SHOPPING to listOf("淘宝", "京东", "拼多多", "美团", "饿了么", "shopee", "amazon"),
        AppCategory.VIDEO to listOf("抖音", "快手", "bilibili", "爱奇艺", "腾讯视频", "youtube", "tiktok"),
        AppCategory.GAME to listOf("王者", "和平精英", "原神", "game"),
        AppCategory.TOOL to listOf("输入法", "天气", "手电筒", "清理", "杀毒", "浏览器", "vpn"),
        AppCategory.FINANCE to listOf("银行", "支付宝", "微信支付", "财付通", "理财", "股票"),
        AppCategory.NEWS to listOf("今日头条", "新闻", "资讯"),
        AppCategory.TRAVEL to listOf("地图", "导航", "滴滴", "uber", "高德"),
        AppCategory.PHOTO to listOf("相机", "camera", "美图", "图库", "gallery")
    )

    fun categorize(packageInfo: PackageInfo, appName: String): AppCategory {
        val lowerName = appName.lowercase()
        categoryKeywords.forEach { (category, keywords) ->
            if (keywords.any { lowerName.contains(it) }) {
                return category
            }
        }
        val appInfo = packageInfo.applicationInfo ?: return AppCategory.UNKNOWN
        val packageName = appInfo.packageName.lowercase()
        return when {
            packageName.contains("tencent") || packageName.contains("wechat") -> AppCategory.SOCIAL
            packageName.contains("alibaba") || packageName.contains("taobao") -> AppCategory.SHOPPING
            packageName.contains("bytedance") || packageName.contains("douyin") -> AppCategory.VIDEO
            packageName.contains("game") -> AppCategory.GAME
            else -> AppCategory.UNKNOWN
        }
    }
}

fun AppCategory.toChinese(): String = when (this) {
    AppCategory.SOCIAL -> "社交"
    AppCategory.SHOPPING -> "购物"
    AppCategory.VIDEO -> "视频"
    AppCategory.GAME -> "游戏"
    AppCategory.TOOL -> "工具"
    AppCategory.FINANCE -> "金融"
    AppCategory.NEWS -> "新闻"
    AppCategory.TRAVEL -> "出行"
    AppCategory.PHOTO -> "摄影"
    AppCategory.SYSTEM -> "系统"
    AppCategory.UNKNOWN -> "未知"
}
