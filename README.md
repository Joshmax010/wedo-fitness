<p align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_brand_logo_full.png" width="168" alt="WeDo健康 Logo">
</p>

<h1 align="center">WeDo健康</h1>

<p align="center">
  <strong>Android 本地优先 · 高颜值极简饮食记录与身体数据管理工具</strong>
</p>

<p align="center">
  <a href="https://github.com/Joshmax010/wedo-fitness/releases/latest"><img src="https://img.shields.io/github/v/release/Joshmax010/wedo-fitness?style=for-the-badge&color=3D7A45&label=Release" alt="Release"></a>
  <a href="https://developer.android.com"><img src="https://img.shields.io/badge/Android-8.0+-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android"></a>
  <a href="https://kotlinlang.org"><img src="https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin"></a>
  <a href="https://developer.android.com/compose"><img src="https://img.shields.io/badge/Jetpack_Compose-M3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose"></a>
  <a href="https://github.com/Joshmax010/wedo-fitness/actions/workflows/cloud-tests.yml"><img src="https://img.shields.io/github/actions/workflow/status/Joshmax010/wedo-fitness/cloud-tests.yml?style=for-the-badge&label=CI" alt="CI"></a>
  <a href="./LICENSE"><img src="https://img.shields.io/badge/License-PolyForm_Noncommercial_1.0.0-d14d41?style=for-the-badge" alt="License"></a>
</p>

<p align="center">
  <a href="https://github.com/Joshmax010/wedo-fitness/releases/download/v0.3.1/wedo-fitness-v0.3.1.apk"><strong>📦 下载最新安装包 v0.3.1（2.25 MB）</strong></a>
  &nbsp;·&nbsp;
  <a href="./CHANGELOG.md">更新日志</a>
  &nbsp;·&nbsp;
  <a href="#faq">常见问题</a>
  &nbsp;·&nbsp;
  <a href="#english">English</a>
</p>

---

## 📖 产品介绍

**WeDo健康** 是一款专为 Android 平台打造的**本地优先、零广告、零账号绑定**的饮食热量记录与身体数据管理工具。

在这个充满开屏广告、社交绑架与订阅弹窗的时代，WeDo健康 坚持回归记录本身——**轻快、克制、顺手，数据完全属于你自己**。核心功能在完全断网环境下同样流畅运行：按餐次速记每一餐的热量与三大营养素，实时对照每日目标，追踪长期热量与体重曲线，还能一键生成精致海报分享给朋友或保存相册。

---

## 🖼️ 界面赏析（v0.3.1）

<table align="center">
  <tr>
    <td align="center" width="33%"><b>总览仪表盘（浅色）</b></td>
    <td align="center" width="33%"><b>总览仪表盘（深色）</b></td>
    <td align="center" width="33%"><b>紧凑记餐与编辑态</b></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/home.png" alt="首页总览浅色模式"></td>
    <td><img src="docs/screenshots/home_dark.png" alt="首页总览深色模式"></td>
    <td><img src="docs/screenshots/record.png" alt="记餐与编辑态"></td>
  </tr>
  <tr>
    <td align="center" width="33%"><b>趋势周报与平滑曲线</b></td>
    <td align="center" width="33%"><b>月度达标绿点日历</b></td>
    <td align="center" width="33%"><b>身体记录与体重曲线</b></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/trend.png" alt="趋势周报与平滑曲线"></td>
    <td><img src="docs/screenshots/month_calendar.png" alt="月度达标绿点日历"></td>
    <td><img src="docs/screenshots/bodystats.png" alt="身体记录与体重曲线"></td>
  </tr>
  <tr>
    <td align="center" width="33%"><b>今日打卡分享图</b></td>
    <td align="center" width="33%"><b>周报分享海报</b></td>
    <td align="center" width="33%"><b>苹果分组设置与凹槽开关</b></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/daily_share.png" alt="今日打卡分享图"></td>
    <td><img src="docs/screenshots/weekly_share.png" alt="周报分享海报"></td>
    <td><img src="docs/screenshots/settings.png" alt="设置页与凹槽开关"></td>
  </tr>
</table>

---

## ✨ 核心特性

- 🍏 **100% 本地优先，坚守隐私底线**  
  无账号体系、零云端遥测、绝不上传任何个人健康数据。所有饮食记录、身体数据与自定义食物模板均保存在手机本地 SQLite（Room）数据库中，随时可导出明文 JSON / CSV 备份。
- 👆 **1:1 跟手拖拽交互与物理动效**  
  悬浮胶囊底部导航栏（Floating Pill Dock）与全端分段滑块（四餐 / 周报月历 / 分享样式 / 设置页外观三态）均支持 **1:1 零延迟横向跟手拖动**、速度形变、边缘橡皮筋回弹、跨格轻触觉震动与弹簧落位；外观切换联动仿 Telegram 圆形波纹扩散/收拢换肤动画。
- 🎨 **克制统一的苹果级视觉语言**  
  浅色画布采用清爽 `#F2F3F7` 衬托 `0.dp` 极细描边纯白卡片，统一全局同心圆角 Token 与圆角淡彩矢量图标徽章（首页四餐、设置、数据管理、关于全端同源）；重做物理内嵌凹槽 `FluidSwitch`，深浅双主题层次均细腻立体。
- 📈 **平滑单调曲线、月度日历与双端分享海报**  
  热量折线图与体重趋势图采用 **Fritsch-Carlson 单调三次贝塞尔平滑曲线**（严格保单调、零过冲），支持 1:1 拖拽查数；内置月度达标绿点日历、连续打卡天数、环比分析及 Mifflin-St Jeor 代谢计算器；**今日打卡**与**周报**均提供 **极简白卡 / 森林海报 / 暗夜极简** 3 套 `1080×1920` 分享海报。
- ⚡ **极速流畅记餐，即点即存**  
  内置 **「最近常吃」单品胶囊**、**「一键复用昨日同餐」** 与 **「一键组合餐 / 套餐」**，支持 kcal / kJ 双向实时换算、克重自动折算及 200+ 常见食材库智能联想。
- 📦 **文件备份、CSV 导出、小组件与静默更新**  
  支持通过系统文件选择器（SAF）导出/导入标准 JSON 备份及 **UTF-8 BOM CSV 表格**（Excel 打开中文不乱码）；内置 **4×2 自适应桌面小组件**、默认关闭的防断签/周报本地提醒，以及带进度条与 `SHA-256` 校验的应用内更新下载器。

---

## 📱 模块功能概览

| 模块 | 核心功能 |
| :--- | :--- |
| **总览仪表盘** | 热量达成圆环、圆点状态胶囊（`已达标 / 连续记录`）、三大宏量营养素进度条、统一矢量图标四餐分布、按需展开微量营养素及一键生成 3 样式 **今日打卡分享图** |
| **饮食录入** | 支持拖拽切换的四餐滑块、「最近常吃」快捷胶囊、空餐次「一键复用昨日同餐」、「存为套餐」整餐录入、克重/kJ 联动换算；历史记录左滑删除、编辑态高亮标注 |
| **趋势（周报 / 月历）** | **周报 / 月历**双视图拖拽切换：单调平滑热量曲线（支持拖拽查数、目标虚线右上角独立显示）、宏量柱状图、连续打卡与体重联动、3 套高清分享图；月度绿点日历直达补录 |
| **食物模板库** | 悬浮搜索栏与轻胶囊 `+ 新建` / 筛选标签，内置 200+ 常见食材数据，支持自定义模板、多标签筛选与模糊搜索 |
| **身体记录与目标** | 追踪体重、体脂率与肌肉量并绘制平滑体重趋势曲线；支持 Mifflin-St Jeor 公式推算 BMR 与 TDEE 并一键应用营养目标 |
| **设置与偏好** | 苹果分组卡片布局、内联三态外观滑块（支持拖动与波纹换肤）、物理凹槽 `FluidSwitch`、微量营养素显隐、通知提醒与独立「关于」页 |
| **数据管理** | 分组式界面支持 SAF 导出/导入标准 JSON、导出 UTF-8 BOM CSV 表格、剪贴板快捷备份、导入前全量数据预览校验与一键清空 |
| **小组件与更新** | 深浅色自适应 **4×2 桌面极简小组件**；支持应用内流式下载 APK、实时速率与 `SHA-256` 校验、覆盖安装 |

---

## 📦 下载安装

### 最新版本信息

- **当前版本**：`0.3.1`（versionCode `18`）
- **安装包大小**：`2.25 MB`（`2,354,216` bytes）
- **系统要求**：Android 8.0（API 26）及以上
- **下载地址**：[wedo-fitness-v0.3.1.apk](https://github.com/Joshmax010/wedo-fitness/releases/download/v0.3.1/wedo-fitness-v0.3.1.apk)
- **SHA-256 校验码**：`6cf8f9ae4e0cc312a90e65fef9227af99c6afc3f06cd3d33e407fd3504d95e40`

### 安装与升级说明

1. 从 [GitHub Releases](https://github.com/Joshmax010/wedo-fitness/releases/latest) 下载 `wedo-fitness-v0.3.1.apk`。
2. 在手机上打开安装包，按提示允许安装未知来源应用即可完成安装。
3. **正式版无缝升级**：所有正式版本均使用同一官方发布密钥签名，可直接**覆盖安装升级**，本地饮食记录、身体数据与目标设置完整保留。
4. **备份建议**：更换设备或重置手机前，建议先在「设置 → 数据管理 → 导出 JSON 文件」保存一份完整备份。

---

## 🔒 数据与隐私承诺

1. **绝对本地化**：全部业务数据均持久化在设备本地 SQLite 数据库中，偏好设置仅存储在系统 SharedPreferences。
2. **零数据遥测**：无任何第三方统计 SDK、追踪埋点、广告组件或账号上传逻辑。
3. **极简且可控的网络权限**：仅声明 `android.permission.INTERNET` 用于按需检查 GitHub 上的静态 `version.json`（2.5 秒超时静默兜底）。在「设置 → 关于」中关闭「自动检测版本更新」后，应用将彻底断开一切网络请求。
4. **完整的数据自主权**：支持随时导出全部明文 JSON / CSV 数据，也支持一键清空本地饮食记录。

---

## 🛠️ 技术架构

```text
app/src/main/java/com/example/nutrition/
├── data/          # 数据层：Room Database、DAO、Entity、本地存储仓库与套餐存储
├── domain/        # 领域层：纯业务模型、UseCase（备份/计算/校验/换算）、常量定义
├── viewmodel/     # 表示层：MVI 风格 ViewModel（单一 UiState + Channel 一次性事件）
├── ui/            # 界面层：Jetpack Compose 页面、Navigation 路由与组件
│   ├── charts/    # 图表引擎：单调三次贝塞尔曲线、分组柱状图与 1:1 拖拽查数
│   ├── components/# 公共组件：拖拽悬浮底栏、徽章与状态胶囊、餐次行、输入控件
│   ├── motion/    # 动效系统：MotionTokens、可拖拽分段滑块、物理凹槽 FluidSwitch
│   ├── share/     # 分享渲染：今日打卡 / 周报 1080×1920 离屏海报生成与导出
│   └── theme/     # 主题系统：Color、AppShapes、波纹换肤遮罩、深浅色偏好
├── reminder/      # 提醒模块：纯本地防断签与周报定时通知
├── updater/       # 更新模块：轻量版本探测、应用内流式下载与 SHA-256 校验
└── widget/        # 桌面组件：4×2 深浅色自适应今日热量小组件
```

| 层级 | 技术选型 | 说明 |
| :--- | :--- | :--- |
| **编程语言** | Kotlin 2.2.10 | 100% 现代 Kotlin，0 编译警告 |
| **UI 框架** | Jetpack Compose + Material 3 | 声明式响应式 UI，深度定制视觉与微交互 |
| **架构模式** | MVI-style MVVM | 不可变 `UiState`（`StateFlow`）+ `Channel` 事件流 + 纯函数 UseCase |
| **路由导航** | Navigation Compose 2.8.2 | 类型安全路由（`@Serializable`） |
| **持久化存储** | Room 2.8.4（SQLite） | KSP 生成，Flow 异步反序列化驱动 UI |
| **序列化** | kotlinx.serialization 1.6.3 | 无反射高速 JSON 序列化 |
| **质量保障** | JUnit 4 + Coroutines Test + Lint | **26 套 / 207 项单元测试全通过**，0 Lint 错误，GitHub Actions CI 自动回归 |

---

## 💻 从源码构建

### 环境要求

- **JDK**：21（推荐 Temurin 或 JetBrains JDK 21）
- **Android SDK**：API 34（Android 14）
- **Gradle**：9.4.1（由 `./gradlew` 自动拉取）

### 编译与测试

```bash
git clone https://github.com/Joshmax010/wedo-fitness.git
cd wedo-fitness

# Linux / macOS
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

```powershell
# Windows PowerShell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

未配置本地签名文件 `keystore.properties` 时，Release 构建会自动退化为 unsigned 模式，方便任意开发者克隆编译。

---

<a name="faq"></a>
## ❓ 常见问题

**Q：覆盖安装新版本会丢失数据吗？**  
A：不会。所有官方 Release APK 使用同一发布密钥签名，直接覆盖安装即可完整保留全部本地记录与设置。

**Q：我可以完全离线使用、不做任何联网请求吗？**  
A：可以。前往「设置 → 关于」关闭「自动检测版本更新 (联网)」开关即可完全断网运行。

**Q：导出的 CSV 表格用 Excel 打开会中文乱码吗？**  
A：不会。导出文件内置 `UTF-8 BOM` 文件头，Windows Excel 与 WPS 双击即可正确显示中文。

**Q：如何反馈 Bug 或提出新功能建议？**  
A：欢迎使用仓库内置的 [问题反馈模板](https://github.com/Joshmax010/wedo-fitness/issues/new?template=bug_report.md) 或 [功能建议模板](https://github.com/Joshmax010/wedo-fitness/issues/new?template=feature_request.md) 提交 Issue。

---

## 📄 协议

本项目依据 [PolyForm Noncommercial License 1.0.0](./LICENSE) 发布：个人使用、学习、研究等非商用目的免费；**商用须事先联系作者取得授权**。欢迎 Star、Fork、提交 Issue 或 Pull Request 共同完善！

Copyright © 2026 [Joshmax010](https://github.com/Joshmax010)

---

<a name="english"></a>
## 🌐 English

<details>
<summary><strong>Click to expand English documentation</strong></summary>

### Overview

**WeDo健康 (WeDo)** is a local-first, privacy-respecting, ad-free nutrition and body metrics tracker for Android 8.0+ (API 26+).

No account registration, no telemetry, no subscription popups. Core features run smoothly completely offline, storing all records locally in SQLite (Room).

### Highlights (v0.3.1)

- **100% Local-First & Zero Telemetry**: All diet records, body composition logs, and food templates stay strictly on your device.
- **1:1 Draggable Dock & Segmented Sliders**: Smooth horizontal finger tracking, velocity-driven squash/stretch, edge rubber-banding, detent haptic ticks, and velocity-preserving spring settle across the Floating Pill Dock, meal tabs, weekly/monthly tabs, share styles, and inline appearance selector (with morphing width and Telegram-style circular reveal theme transition).
- **Monotone Cubic Bezier Charts**: Smooth, overshoot-free Fritsch-Carlson curves for both daily calories and body weight trends, with scrub gestures, subtle interior grid lines, vertical fade fills, and non-overlapping target labels.
- **Cohesive Visual System**: Crisp `#F2F3F7` light canvas with hairline-bordered `0.dp` white cards, recessed dual-theme `FluidSwitch` grooves, unified rounded tinted vector badges (replacing home meal emojis and unifying Settings, Data Management, and About sub-pages), `StatusDotPill` indicators, and light-capsule action pills.
- **Frictionless Logging & Posters**: Recent frequent food chips, one-tap copy yesterday's meal, meal combos, 200+ preloaded foods, monthly attainment calendar, and 3-style `1080×1920` share posters (Minimal Light / Forest Poster / Dark Minimal).
- **Backup, Widget & In-App Updater**: SAF JSON export/import, UTF-8 BOM CSV export, adaptive 4×2 home screen widget, opt-in local reminders, and built-in APK updater with progress and `SHA-256` verification.

### Download

- **Latest Release**: [wedo-fitness-v0.3.1.apk](https://github.com/Joshmax010/wedo-fitness/releases/download/v0.3.1/wedo-fitness-v0.3.1.apk) (`2.25 MB`, `versionCode 18`)
- **SHA-256**: `6cf8f9ae4e0cc312a90e65fef9227af99c6afc3f06cd3d33e407fd3504d95e40`

### Build from Source

```bash
git clone https://github.com/Joshmax010/wedo-fitness.git
cd wedo-fitness
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

### Verification

- **26 unit test suites / 207 tests passed** (0 failures, 0 errors)
- **0 Kotlin warnings**, **0 Lint errors**

### License

Source-available under the [PolyForm Noncommercial License 1.0.0](./LICENSE). Free for noncommercial use; commercial use requires prior authorization from the author.

</details>
