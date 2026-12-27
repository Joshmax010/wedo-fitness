package com.example.nutrition.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nutrition.ui.theme.AppShapes
import com.example.nutrition.ui.theme.BgMain

/**
 * 柔和的卡片描边：配合 0.dp 海拔与浅灰背景，去除厚重的 Android 阴影硬边。
 */
@Composable
fun softCardBorder(): BorderStroke {
    val isDark = BgMain.luminance() < 0.5f
    return BorderStroke(
        width = 0.5.dp,
        color = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.045f)
    )
}

/**
 * 统一圆角矩形图标徽章（浅色/深色自适应半透底色）。
 */
@Composable
fun TintedIconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    iconSize: Dp = 16.dp
) {
    val isDark = BgMain.luminance() < 0.5f
    Box(
        modifier = modifier
            .size(size)
            .clip(AppShapes.Tag)
            .background(tint.copy(alpha = if (isDark) 0.16f else 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * 带圆点指示器的微型状态胶囊。
 */
@Composable
fun StatusDotPill(
    text: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    textColor: Color = dotColor
) {
    val isDark = BgMain.luminance() < 0.5f
    Row(
        modifier = modifier
            .clip(AppShapes.Pill)
            .background(dotColor.copy(alpha = if (isDark) 0.16f else 0.11f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}
