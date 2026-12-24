<p align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_brand_logo_full.png" width="180" alt="WeDo Logo">
</p>

<p align="center">
  <strong>WeDo健康（WeDo）</strong><br>
  <em>Android 本地优先 · 高颜值饮食记录与身体数据管理工具</em>
</p>

<p align="center">
  <a href="https://github.com/Joshmax010/wedo-fitness/releases/latest"><img src="https://img.shields.io/github/v/release/Joshmax010/wedo-fitness?style=for-the-badge&color=3D7A45&label=Release" alt="Release"></a>
  <a href="https://developer.android.com"><img src="https://img.shields.io/badge/Android-8.0+-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android"></a>
  <a href="https://github.com/Joshmax010/wedo-fitness/actions/workflows/cloud-tests.yml"><img src="https://img.shields.io/github/actions/workflow/status/Joshmax010/wedo-fitness/cloud-tests.yml?style=for-the-badge&label=CI" alt="CI"></a>
  <a href="./LICENSE"><img src="https://img.shields.io/badge/License-PolyForm_Noncommercial_1.0.0-red?style=for-the-badge" alt="License"></a>
</p>

---

## 📖 产品介绍

**WeDo** 是一款专为 Android 平台打造的**本地优先、纯粹无干扰**的营养记录与身体健康管理工具。

在这个充满广告、社交绑定与订阅制的时代，WeDo 坚持回归记账与记录的本质——**轻快、优雅、不打扰、数据完全属于你自己**。无需注册账号，没有开屏广告，核心功能在完全断网的环境下也能流畅运行。你可以轻松按餐次记录每一餐的热量与三大营养素，实时对照每日目标，追踪长期体重与代谢变化趋势。

<p align="center">
  <a href="https://github.com/Joshmax010/wedo-fitness/releases/download/v0.3.0/wedo-fitness-v0.3.0.apk"><strong>📦 下载最新安装包 v0.3.0</strong></a>
  &nbsp;·&nbsp;
  <a href="https://github.com/Joshmax010/wedo-fitness/releases/tag/v0.3.0">版本更新日志</a>
  &nbsp;·&nbsp;
  <a href="#english">English Documentation</a>
</p>

---

## 🖼️ 界面赏析

<table align="center">
  <tr>
    <td align="center" width="33%"><b>总览仪表盘</b></td>
    <td align="center" width="33%"><b>紧凑记餐与编辑态</b></td>
    <td align="center" width="33%"><b>月度达标绿点日历</b></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/home.png" alt="首页总览"></td>
    <td><img src="docs/screenshots/record.png" alt="记餐与编辑态"></td>
    <td><img src="docs/screenshots/month_calendar.png" alt="月度达标日历"></td>
  </tr>
  <tr>
    <td align="center" width="33%"><b>今日打卡分享图</b></td>
    <td align="center" width="33%"><b>周报分享海报</b></td>
    <td align="center" width="33%"><b>WeDo 品牌面板</b></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/daily_share.png" alt="今日打卡分享图"></td>
    <td><img src="docs/screenshots/weekly_share.png" alt="周报分享图"></td>
    <td><img src="docs/screenshots/brand_panel.png" alt="品牌面板"></td>
  </tr>
</table>

---

## ✨ 核心特性

- 🍏 **100% 本地优先，坚守隐私底线**  
  无账号体系、零云端遥测、绝不上传任何个人健康隐私数据。所有饮食与身体记录完全存储在手机本地 SQLite (Room) 数据库中，卸载前可随时导出完整备份。
- ⚡ **极速流畅记餐，即点即存**  
  录入食物无需面对繁琐的确认弹窗；支持 **「最近常吃」单品胶囊**、**「一键复用昨日同餐」** 与 **「一键组合餐 / 套餐」**，内置 kcal / kJ 双向实时换算、克重自动折算与 200 余种常见食材库智能联想。
- 🎨 **苹果级同心圆角与流畅微交互**  
  统一全局圆角层级与全胶囊切换器 / 悬浮胶囊底部导航栏（Floating Pill Dock），内置无边框仿 iOS `FluidSwitch`、设置页内联「外观」切换与仿 Telegram 圆形波纹明暗换肤动画，兼顾轻盈质感与高可读性。
- 📊 **多维趋势、月度热力日历与双端分享海报**  
  7 日营养趋势折线图与分组柱状图、**月度达标绿点日历**、连续打卡天数与环比变化、身体成分追踪及 Mifflin-St Jeor 代谢计算器；**首页今日打卡**与**周报统计**均内置 **极简白卡 / 森林海报 / 暗夜极简** 3 套 `1080×1920` 分享图片，支持一键分享到微信、朋友圈、QQ 或保存相册。
- 📦 **文件备份与 CSV 表格导出**  
  支持通过系统文件选择器（SAF）直接导出/导入标准 JSON 备份文件，同时支持导出 **UTF-8 BOM CSV 表格**（Excel 打开中文不乱码）；保留剪贴板快捷备份，导入前提供完整数据预览与校验。
- 🔄 **应用内可视化下载更新与桌面小组件**  
  发现新版本时支持顶部轻横幅与系统通知提醒，直接在应用内查看下载进度条、速率并完成 `SHA-256` 校验与覆盖安装；内置 **4×2 桌面极简小组件**与默认关闭的**防断签/周报本地温和提醒**。

---

## 📱 模块功能概览

| 模块 | 核心功能 |
| :--- | :--- |
| **总览仪表盘** | 当日热量达成圆环、差值清晰表意、三大宏量营养素进度条、四餐热量分布卡片，支持日期切换、日历跳转及一键生成 3 样式 **今日打卡分享图** |
| **饮食录入** | 四餐独立切换、「最近常吃」一键填充、空餐次「一键复用昨日同餐」、「存为套餐」一键整餐录入、自动补全与克重换算；历史卡片左滑删除、编辑态高亮标注 |
| **食物库与标签** | 内置 200+ 常见食材营养数据，支持自定义食物模板、多标签快捷分类与模糊搜索筛选 |
| **趋势（周报 / 月历）** | **周报 / 月历**双视图切换：自然周折线图与柱状图、连续打卡天数、环比与体重联动、3 套高清分享图；月度达标绿点日历点击查看明细并直达补录 |
| **身体档案与代谢** | 记录体重、体脂率与肌肉量并绘制长期趋势；根据性别、年龄、身高、体重与活动系数科学推算 BMR 与 TDEE |
| **外观与偏好** | 深度适配浅色模式、深色模式与跟随系统；微量营养素默认智能折叠收起，按需一键展开 |
| **数据管理** | 支持 SAF 文件导出/导入标准 JSON、导出 UTF-8 BOM CSV 表格（Excel 友好），并保留剪贴板备份与导入前全量预览 |
| **小组件与提醒** | 内置深浅色自适应的 **4×2 桌面极简小组件**（剩余热量、三大营养素、`+ 记一餐` 直达）；可选「防断签提醒」与「周报生成提醒」（默认关闭） |

---

## 📦 下载安装

### 最新版本信息

- **当前版本**：`0.3.0`（versionCode `17`）
- **安装包大小**：约 `2.21 MB`（无臃肿第三方依赖）
- **系统要求**：Android 8.0（API 26）及以上
- **下载地址**：[wedo-fitness-v0.3.0.apk](https://github.com/Joshmax010/wedo-fitness/releases/download/v0.3.0/wedo-fitness-v0.3.0.apk)
- **SHA-256 校验码**：`9588bb8dfbe6c00e86ec9f676565441981f387611419eef70b9a626e136652c2`

### 安装与升级说明

1. 从 [GitHub Releases](https://github.com/Joshmax010/wedo-fitness/releases/latest) 下载最新 APK。
2. 手机打开安装包并授予安装权限即可完成安装。
3. **正式版升级**：所有正式版本均使用官方正式密钥签名，后续版本可直接**覆盖升级**，本地数据完整保留。
4. **备份建议**：在跨版本重大升级或更换设备前，建议先在「设置 → 数据管理」中将备份 JSON 导出保存至个人备忘录或本地文件中。

---

## 🔒 数据与隐私承诺

WeDo 坚信，用户的健康与饮食数据属于且仅属于用户个人：

1. **绝对本地化**：所有日常数据皆持久化保存在设备本地的 SQLite 数据库中，偏好设置存储于 Android SharedPreferences。
2. **零数据遥测**：应用绝无任何第三方统计 SDK、追踪埋点、广告投放或个人信息上传。
3. **极简网络权限**：仅申请 `android.permission.INTERNET` 用于直连 GitHub 检查静态版本日志（2.5 秒超时静默兜底）。在「设置 → 关于」中可随时关闭联网检测开关，关闭后完全隔绝网络通信。
4. **彻底的数据自主权**：用户可随时导出全部数据的明文 JSON 备份，也可在设置中一键清空本地饮食历史。

---

## 🛠️ 技术架构

WeDo 严格遵循现代 Android 开发最佳实践与架构指南构建：

```
app/src/main/java/com/example/nutrition/
├── data/          # 数据层：Room Database、DAO、Entity、本地存储仓库实现
├── domain/        # 领域层：纯业务模型 (Model)、纯用例函数 (UseCase)、常量定义
├── viewmodel/     # 表示层：MVI 风格 ViewModel (单一 UiState + Channel 事件流)
├── ui/            # 界面层：Jetpack Compose 页面、Navigation 路由、组件、图表与主题
└── updater/       # 更新模块：原生轻量化静默版本探测器
```

| 层级 | 技术选型 | 说明 |
| :--- | :--- | :--- |
| **编程语言** | Kotlin 2.2.10 | 100% 现代 Kotlin 代码，开启严格模式 |
| **UI 框架** | Jetpack Compose + Material 3 | 声明式响应式 UI，深度定制 M3 配色与微交互 |
| **架构模式** | MVI-style MVVM | 单一不可变 `UiState`（StateFlow）+ 一次性事件（Channel）+ UseCase |
| **路由导航** | Navigation Compose 2.8.2 | 类型安全路由（@Serializable route 对象传参） |
| **持久化存储** | Room 2.8.4 (SQLite) | 经 KSP 生成，响应式 Flow 自动驱动 UI 刷新 |
| **序列化** | kotlinx.serialization 1.6.3 | 极速无反射 JSON 序列化，支持路由与备份 |
| **质量保障** | JUnit 4 + Coroutines Test | 单元测试全覆盖，CI 自动化回归流水线 |

---

## 💻 从源码构建

本项目采用标准 Gradle Wrapper 构建，无需安装任何复杂的非标工具链。

### 环境要求

- **JDK**：21（推荐 Temurin 或 JetBrains JDK 21）
- **Android SDK**：API 34（Android 14）
- **Gradle**：9.4.1（由根目录 `./gradlew` 自动按需下载）

### 本地编译与测试

```bash
# 1. 克隆代码仓库
git clone https://github.com/Joshmax010/wedo-fitness.git
cd wedo-fitness

# 2. 编译 Debug APK 并运行全套单元测试与 Lint 检查
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

在 Windows PowerShell 下执行：

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

构建完成后，Debug APK 输出位于：`app/build/outputs/apk/debug/app-debug.apk`。

---

## 📄 协议

本项目依据 [PolyForm Noncommercial License 1.0.0](./LICENSE) 发布：个人使用、学习、研究等非商用目的免费；**商用须事先联系作者取得授权**。欢迎 Star、Fork、提交 Issue 或发起 Pull Request 共同完善！

Copyright © 2026 [Joshmax010](https://github.com/Joshmax010)

---

<a name="english"></a>
## 🌐 English

<details>
<summary><strong>Click to expand English introduction</strong></summary>

### Overview

**WeDo健康 (WeDo)** is a local-first, privacy-respecting, and beautifully crafted nutrition and body metrics tracker for Android 8.0+.

In an era crowded with account paywalls, trackers, and subscription popups, WeDo delivers a distraction-free, pure recording experience. No account registration is required, and all core features function seamlessly offline.

### Key Highlights

- **100% Local-First & Zero Telemetry**: All nutrition records, body composition logs, and templates stay strictly on your local device inside a Room (SQLite) database.
- **Frictionless Quick Logging**: Instant meal recording with **Recent Frequent Foods** chips, **Copy Yesterday's Same Meal**, **One-Tap Meal Combos**, automatic kcal/kJ conversion, weight-based recalculation, and 200+ preloaded foods.
- **Refined Design & Smooth Motion**: Unified concentric corner radius scale, pill segmented switchers, opaque **Floating Pill Dock** with spring-sliding indicator, borderless iOS-style `FluidSwitch`, inline appearance control with Telegram-style circular reveal theme transitions, and off-main-thread Room deserialization.
- **Scientific Insights, Monthly Calendar & Share Posters**: Weekly caloric/macro charts, **monthly attainment heatmap calendar**, streak tracking, week-over-week comparison, body composition tracking, BMR/TDEE via Mifflin-St Jeor, and 3-style `1080×1920` share posters for both **Daily Check-in** and **Weekly Reports** (Minimal Light / Forest Poster / Dark Minimal).
- **File Backup & CSV Export**: Export/import standard JSON backups via Android SAF, export UTF-8 BOM CSV spreadsheets for Excel, plus clipboard quick backup with preview and validation.
- **In-App Visual Updater, Widget & Gentle Reminders**: Built-in APK downloader with live progress, speed, `SHA-256` verification, dismissible banner and notifications; adaptive **4×2 home screen widget**; opt-in local anti-streak & weekly report reminders (off by default).

### Download

- **Latest Release**: [v0.3.0 APK Download](https://github.com/Joshmax010/wedo-fitness/releases/download/v0.3.0/wedo-fitness-v0.3.0.apk) (~2.21 MB)
- **SHA-256**: `9588bb8dfbe6c00e86ec9f676565441981f387611419eef70b9a626e136652c2`

### Tech Stack

- Kotlin 2.2.10
- Jetpack Compose & Material 3
- MVI-style MVVM (StateFlow + Channel UIEvent)
- Type-safe Navigation Compose 2.8.2
- Room 2.8.4 via KSP
- kotlinx.serialization 1.6.3

### Build from Source

```bash
git clone https://github.com/Joshmax010/wedo-fitness.git
cd wedo-fitness
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

### License

Source-available under the [PolyForm Noncommercial License 1.0.0](./LICENSE). Free for personal use, study, research, and other noncommercial purposes; **commercial use requires prior authorization from the author**.

</details>
