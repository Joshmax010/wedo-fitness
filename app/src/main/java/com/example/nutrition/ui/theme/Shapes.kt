package com.example.nutrition.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * WeDo 统一圆角尺度（小而美 · 同心圆层级）
 *
 * - Micro (3dp)：微缩图例色块
 * - Tag (6dp)：徽标、营养标签、快捷胶囊、行内文字按钮、图表浮标
 * - Control (10dp)：表单内按钮、输入框、交互行、月历格、内嵌提示框
 * - Card (16dp)：主卡片、记录列表卡、悬浮横幅/提示、分享图预览框
 * - Sheet (24dp)：底部弹窗顶角与对话框
 * - Pill (50%)：分段切换控制器、独立空状态 CTA、筛选标签、进度条轨道
 */
object AppRadius {
    val Micro = 3.dp
    val Tag = 6.dp
    val Control = 10.dp
    val Card = 16.dp
    val Sheet = 24.dp
}

object AppShapes {
    val Micro = RoundedCornerShape(AppRadius.Micro)
    val Tag = RoundedCornerShape(AppRadius.Tag)
    val Control = RoundedCornerShape(AppRadius.Control)
    val Card = RoundedCornerShape(AppRadius.Card)
    val Sheet = RoundedCornerShape(topStart = AppRadius.Sheet, topEnd = AppRadius.Sheet)
    val Dialog = RoundedCornerShape(AppRadius.Sheet)
    val Pill = RoundedCornerShape(50)
    val AppIcon = RoundedCornerShape(22)
}

val AppMaterialShapes = Shapes(
    extraSmall = AppShapes.Tag,
    small = AppShapes.Control,
    medium = AppShapes.Control,
    large = AppShapes.Card,
    extraLarge = AppShapes.Dialog
)
