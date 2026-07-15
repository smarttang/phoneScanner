# 隐私洞察 (PrivaScope)

> 专业级 Android 应用隐私安全扫描器 —— 全方位透视应用隐私行为

---

## 一、产品介绍

**隐私洞察** 是一款面向普通用户的 Android 隐私分析应用。它通过**静态分析**（APK 扫描、Manifest 解析、权限审计）与**运行时行为分析**（网络流量、后台活跃）相结合，全面评估设备上已安装应用的隐私风险，并以直观报告呈现可操作的优化建议。

### 核心定位

- **用户视角**：用非技术语言回答「这个应用到底在收集什么？」
- **可操作性**：不仅指出风险，更提供明确的优化建议
- **全量覆盖**：扫描用户应用 + 已更新的系统应用，不遗漏预装应用

---

## 二、功能清单

### 2.1 扫描流程

| 阶段 | 说明 | 用户可见 |
|------|------|----------|
| 权限校验 | 启动时检查「使用情况访问」权限 | 弹窗引导跳转设置 |
| 应用枚举 | 获取除本应用外的全部已安装应用 | 日志：「发现 N 个应用」 |
| 逐应用分析 | DEX 扫描 + Manifest 解析 + 权限/网络/后台分析 | 日志：「分析中: 应用名」 |
| 结果聚合 | 按隐私评分排序，生成报告 | 日志：「扫描完成，共 N 个应用」 |

### 2.2 报告内容

- **综合隐私评分**：0–100 分 + 等级（A+/A/B/C/D/F）
- **风险分布**：高风险 / 中风险 / 低风险 / 安全 应用数量饼图
- **数据统计**：追踪 SDK 总数、隐私问题总数、危险权限总数
- **重点关注应用**：按评分排序的前 8 个有风险应用，含问题明细与建议
- **优化建议**：按问题类型生成可执行建议
- **免责说明**：底部固定「扫描结果仅供参考」

### 2.3 交互细节

- 扫描中锁定「启动扫描」按钮，按钮文案切换为「扫描中」
- 扫描日志左右各 15% 边距，最多显示 5 行
- 返回主屏后恢复上次扫描日志
- 深色主题 + 蓝色主色，适配全面屏

---

## 三、扫描能力总览

### 3.1 问题类型 (IssueCategory)

共 **9 类** 隐私问题，报告中以 `[类型] 标题` 形式展示：

| 类型 | 中文 | 说明 |
|------|------|------|
| `PERMISSION` | 权限 | 危险权限、不必要权限、权限组合风险 |
| `NETWORK` | 网络 | 上传量异常、流量消耗 |
| `BACKGROUND` | 后台 | 长期活跃、频繁唤醒、开机自启 |
| `TRACKER` | 追踪器 | 追踪/分析 SDK 数量与类型 |
| `DATA_COLLECTION` | 数据收集 | 大流量消耗等数据收集行为 |
| `SECURITY_CONFIG` | 安全配置 | 明文 HTTP、导出组件 |
| `DATA_SHARING` | 数据共享 | 跨应用追踪能力（多广告/归因 SDK） |
| `SENSOR_ACCESS` | 敏感访问 | 非必要场景下获取通话/短信权限 |
| `PERSISTENCE` | 存储 | 全部文件访问权限 (MANAGE_EXTERNAL_STORAGE) |

### 3.2 检测规则集 (Detection Rules)

共 **15 条** 检测规则，触发时生成对应 `PrivacyIssue` 并扣减隐私评分：

| # | 规则 | 条件 | 严重度 | 扣分 |
|---|------|------|--------|------|
| 1 | 明文 HTTP 传输 | `usesCleartextTraffic = true` | HIGH | 12 |
| 2 | 导出组件 | Activity/Service/Receiver 存在 `exported=true` | MEDIUM | 5 |
| 3 | 全部文件访问 | 申请 `MANAGE_EXTERNAL_STORAGE` | CRITICAL | 15 |
| 4 | 开机自启 | 申请 `RECEIVE_BOOT_COMPLETED` | MEDIUM | 5 |
| 5 | 敏感权限组合 | 定位+通讯录+相机+麦克风中 ≥3 项已授予 | HIGH | 8 |
| 6 | 跨应用追踪 | 广告/归因类 SDK ≥ 2 个 | HIGH | 10 |
| 7 | 过多追踪 SDK | 追踪 SDK > 5 | HIGH | 15 |
| 8 | 包含追踪 SDK | 追踪 SDK 1–5 | MEDIUM/LOW | SDK 数×3 |
| 9 | 不必要敏感权限 | 根据应用类别判断权限必要性 | CRITICAL | 20 |
| 10 | 多个危险权限 | 已授予危险权限 > 5 | HIGH | 10 |
| 11 | 通话/短信权限滥用 | 非社交/金融类应用获取 CALL_LOG/READ_SMS | CRITICAL | 12 |
| 12 | 上传量异常 | 上传占比 >30% 且 上传量 >1MB | HIGH | 15 |
| 13 | 流量消耗较大 | 7 天总流量 >100MB | MEDIUM | 5 |
| 14 | 长期在后台活跃 | 后台占比 >60% 且 后台时长 >12h | HIGH | 15 |
| 15 | 频繁唤醒 | 7 天内唤醒次数 >100 | MEDIUM | 5 |

### 3.3 追踪器指纹库 (TrackerDatabase)

**共 135 个** 已知追踪/分析/广告 SDK 指纹，按包名前缀匹配 DEX 类。

#### 按分类统计

| 分类 | 数量 | 代表 SDK |
|------|------|----------|
| 数据分析 | ~35 | 友盟、TalkingData、神策、GrowingIO、Firebase、Amplitude、Mixpanel |
| 广告 | ~35 | AdMob、穿山甲、ironSource、Unity Ads、InMobi、AppLovin、Mintegral |
| 消息推送 | ~15 | 极光、个推、小米/华为/OPPO/Vivo 厂商推送、OneSignal |
| 归因分析 | ~8 | Adjust、AppsFlyer、Branch、Kochava、Singular、Tune |
| 崩溃/性能 | ~12 | Bugly、Crashlytics、Sentry、Bugsnag、New Relic |
| 社交/支付/其他 | ~30 | 支付宝、微信开放平台、ShareSDK、Leancloud、Stripe |

#### 覆盖范围

- **国内**：阿里系、腾讯系、百度、字节、极光、个推、神策、GrowingIO、诸葛 IO 等
- **国际**：Google、Meta、Adobe、Yandex、Amazon 等
- **行业**：参考 Exodus Privacy ETIP 等公开数据库扩展

### 3.4 权限分析 (PermissionAnalyzer)

- **危险权限集**：12 项（READ_CONTACTS、LOCATION、CAMERA、RECORD_AUDIO、READ_SMS、READ_CALL_LOG、READ_PHONE_STATE、GET_ACCOUNTS、READ/WRITE_EXTERNAL_STORAGE、ACCESS_MEDIA_LOCATION）
- **必要性判断**：按应用类别（社交/地图/相机等）推断权限是否合理
- **风险评分**：已授予危险权限中，必要权限扣 5 分/项，不必要扣 15 分/项

### 3.5 应用分类 (AppCategorizer)

- **11 类**：社交、购物、视频、游戏、工具、金融、新闻、出行、摄影、系统、未知
- **识别方式**：应用名关键词 + 包名关键词（tencent/alibaba/bytedance 等）

---

## 四、技术架构

### 4.1 数据流

```
MainActivity (扫描入口)
    ↓
ComprehensiveAnalyzer.analyzeApp(packageInfo)
    ├── AppAnalyzer         → trackers (DEX 扫描)
    ├── PermissionAnalyzer  → permissionReport
    ├── ManifestAnalyzer    → manifestReport
    ├── NetworkBehaviorAnalyzer → networkBehavior (需 UsageStats)
    ├── BackgroundBehaviorAnalyzer → backgroundBehavior (需 UsageStats)
    └── AppCategorizer      → category
    ↓
ComprehensiveReport (issues + recommendations + privacyScore)
    ↓
ScanResultHolder → DetailedReportActivity
```

### 4.2 依赖权限

| 权限 | 用途 |
|------|------|
| `PACKAGE_USAGE_STATS` | 网络流量统计、后台活跃分析 |
| `INTERNET` | 可选，用于后续扩展 |

---

## 五、代码目录

```
PhoneScanner/
├── README.md                          # 本文档
├── build.gradle.kts                   # 根构建配置
├── settings.gradle.kts
├── gradle.properties
│
└── app/
    ├── build.gradle.kts               # 应用构建：compileSdk 35, minSdk 26
    ├── src/main/
    │   ├── AndroidManifest.xml
    │   ├── java/com/phonescanner/
    │   │   ├── MainActivity.kt              # 主屏：扫描按钮、日志、权限引导
    │   │   ├── DetailedReportActivity.kt    # 报告页：图表、统计、应用列表
    │   │   ├── ReportActivity.kt            # 备用报告页（如有）
    │   │   ├── ScanResultHolder.kt          # 单例：存放 reports + lastScanLogs
    │   │   │
    │   │   ├── ComprehensiveAnalyzer.kt     # 核心：综合分析编排 + 15 条规则
    │   │   ├── AppAnalyzer.kt               # DEX 扫描 → Tracker 列表
    │   │   ├── TrackerDatabase.kt           # 135 个 Tracker 指纹
    │   │   ├── PermissionAnalyzer.kt        # 权限审计 + 必要性判断
    │   │   ├── ManifestAnalyzer.kt          # 明文 HTTP、开机自启、全部文件、导出组件
    │   │   ├── NetworkBehaviorAnalyzer.kt   # UsageStats 网络流量（7 天）
    │   │   ├── BackgroundBehaviorAnalyzer.kt# UsageStats 后台活跃与唤醒
    │   │   └── AppCategorizer.kt            # 应用分类
    │   │
    │   └── res/
    │       ├── layout/
    │       │   ├── activity_main.xml
    │       │   ├── activity_detailed_report.xml
    │       │   └── item_app_report.xml
    │       ├── values/
    │       │   ├── colors.xml
    │       │   ├── strings.xml
    │       │   └── themes.xml
    │       └── drawable/
    └── proguard-rules.pro
```

### 核心模块职责

| 模块 | 职责 | 可扩展点 |
|------|------|----------|
| `ComprehensiveAnalyzer` | 编排各分析器，执行 15 条规则，生成 issues 与 recommendations | 新增规则、调整扣分逻辑 |
| `TrackerDatabase` | 追踪器指纹列表 | 新增 `Tracker(name, packagePattern, category, company)` |
| `PermissionAnalyzer` | 危险权限列表、`isPermissionNecessaryForApp` | 新增权限、扩展必要性规则 |
| `ManifestAnalyzer` | Manifest 解析结果 | 新增 manifest 相关检测 |
| `AppCategorizer` | 应用分类 | 新增 `categoryKeywords`、包名规则 |

---

## 六、维护与更新指南

### 6.1 新增追踪器

在 `TrackerDatabase.kt` 的 `knownTrackers` 中添加：

```kotlin
Tracker("显示名", "com.xxx.package_prefix", "分类", "公司"),
```

- `packagePattern`：与 DEX 类名做 `startsWith` 匹配
- 分类建议：数据分析、广告、消息推送、归因分析、崩溃分析等

**参考来源**：Exodus ETIP、Addons Detector 等公开数据库

### 6.2 新增检测规则

在 `ComprehensiveAnalyzer.analyzeApp` 中：

1. 增加条件判断
2. 使用 `issues.add(PrivacyIssue(...))` 添加问题
3. 按严重度扣减 `privacyScore`
4. 在 `generateRecommendations` 中补充对应 `IssueCategory` 的建议文案

若涉及新 `IssueCategory`，需同步：

- `enum class IssueCategory` 新增枚举
- `IssueCategory.toChinese()` 增加映射

### 6.3 扩展权限分析

- 在 `PermissionAnalyzer.dangerousPermissions` 中加入新权限
- 在 `getPermissionDisplayName` / `getPermissionDescription` 中补充展示文案
- 在 `isPermissionNecessaryForApp` 中按应用类别扩展必要性逻辑

### 6.4 扩展应用分类

在 `AppCategorizer` 中：

- 在 `categoryKeywords` 中为对应 `AppCategory` 增加关键词
- 在 `categorize` 的包名分支中增加新包名规则

### 6.5 网络与后台分析说明

- `NetworkBehaviorAnalyzer`：Android Q+ 下 per-app 网络统计受 `subscriberId` 等限制，部分设备可能返回 `null`
- `BackgroundBehaviorAnalyzer`：依赖 `UsageStatsManager`，需用户授予「使用情况访问」权限

### 6.6 构建与发布

```bash
cd PhoneScanner
./gradlew assembleDebug    # Debug 包
./gradlew assembleRelease  # Release 包（需配置签名）
./gradlew installDebug     # 安装到设备
```

---

## 七、版本与环境

- **compileSdk / targetSdk**：35
- **minSdk**：26
- **Kotlin**：1.x（随 AGP 绑定）
- **AGP**：8.x
- **主要依赖**：AndroidX、Material、MPAndroidChart、Kotlin Coroutines

---

## 八、免责声明

扫描结果基于静态分析与系统 API 数据，**仅供参考**。应用实际行为可能受版本、配置、运行环境等影响，本应用不保证检测结果完全准确，亦不承担因使用本应用而产生的任何责任。
