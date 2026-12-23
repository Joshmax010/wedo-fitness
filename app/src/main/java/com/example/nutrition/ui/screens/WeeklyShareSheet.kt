package com.example.nutrition.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nutrition.ui.motion.FluidSegmentedTabs
import com.example.nutrition.ui.motion.fluidPress
import com.example.nutrition.ui.share.DailyShareCardRenderer
import com.example.nutrition.ui.share.DailyShareData
import com.example.nutrition.ui.share.ShareCardStyle
import com.example.nutrition.ui.share.WeeklyShareCardRenderer
import com.example.nutrition.ui.share.WeeklyShareData
import com.example.nutrition.ui.share.WeeklyShareExporter
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.BgMain
import com.example.nutrition.ui.theme.Divider
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextPrimary
import com.example.nutrition.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 周报分享预览弹窗
 */
@Composable
fun WeeklyShareSheet(
    data: WeeklyShareData,
    onDismissRequest: () -> Unit
) {
    ShareImagePreviewSheet(
        title = "周报分享图",
        cacheKey = data,
        fileNameBuilder = { style -> WeeklyShareExporter.buildFileName(data.weekRange, style) },
        renderBitmap = { ctx, style -> WeeklyShareCardRenderer.render(ctx, data, style) },
        onDismissRequest = onDismissRequest
    )
}

/**
 * 首页今日打卡分享预览弹窗
 */
@Composable
fun DailyShareSheet(
    data: DailyShareData,
    onDismissRequest: () -> Unit
) {
    ShareImagePreviewSheet(
        title = "今日打卡分享图",
        cacheKey = data,
        fileNameBuilder = { style -> WeeklyShareExporter.buildDailyFileName(data.dateStr, style) },
        renderBitmap = { ctx, style -> DailyShareCardRenderer.render(ctx, data, style) },
        onDismissRequest = onDismissRequest
    )
}

/**
 * 通用分享图片预览弹窗 —— 支持 3 套样式切换、保存相册、调起系统分享（微信/朋友圈/QQ等）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareImagePreviewSheet(
    title: String,
    cacheKey: Any,
    fileNameBuilder: (ShareCardStyle) -> String,
    renderBitmap: (Context, ShareCardStyle) -> Bitmap,
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = BgMain.luminance() < 0.5f

    var selectedStyle by remember {
        mutableStateOf(if (isDark) ShareCardStyle.DARK_MINIMAL else ShareCardStyle.APPLE_LIGHT)
    }
    var isExporting by remember { mutableStateOf(false) }

    val bitmapCache = remember(cacheKey) { mutableStateMapOf<ShareCardStyle, Bitmap>() }
    DisposableEffect(cacheKey) {
        onDispose {
            bitmapCache.values.forEach { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
            bitmapCache.clear()
        }
    }

    LaunchedEffect(cacheKey, selectedStyle) {
        if (!bitmapCache.containsKey(selectedStyle)) {
            val rendered = withContext(Dispatchers.Default) {
                renderBitmap(context.applicationContext, selectedStyle)
            }
            bitmapCache[selectedStyle] = rendered
        }
    }

    val currentBitmap = bitmapCache[selectedStyle]

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = BgMain,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                IconButton(
                    onClick = onDismissRequest,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            FluidSegmentedTabs(
                items = ShareCardStyle.entries,
                selected = selectedStyle,
                onSelect = { selectedStyle = it },
                label = { it.label },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .heightIn(min = 240.dp, max = 420.dp)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(BgCard)
                    .border(0.8.dp, Divider, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (currentBitmap != null && !currentBitmap.isRecycled) {
                    Image(
                        bitmap = currentBitmap.asImageBitmap(),
                        contentDescription = "$title 预览",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(
                        color = Primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val saveInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    enabled = currentBitmap != null && !isExporting,
                    onClick = {
                        val bmp = currentBitmap ?: return@OutlinedButton
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isExporting = true
                        scope.launch {
                            val fileName = fileNameBuilder(selectedStyle)
                            val result = withContext(Dispatchers.IO) {
                                WeeklyShareExporter.saveImageToGallery(context.applicationContext, bmp, fileName)
                            }
                            isExporting = false
                            val msg = result.fold(
                                onSuccess = { "已保存至相册 Pictures/WeDo" },
                                onFailure = { "保存失败，请重试" }
                            )
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    interactionSource = saveInteraction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .fluidPress(enabled = !isExporting, pressedScale = 0.96f, interactionSource = saveInteraction)
                ) {
                    Text(
                        text = "保存相册",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                val shareInteraction = remember { MutableInteractionSource() }
                Button(
                    enabled = currentBitmap != null && !isExporting,
                    onClick = {
                        val bmp = currentBitmap ?: return@Button
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isExporting = true
                        scope.launch {
                            val uri = withContext(Dispatchers.IO) {
                                WeeklyShareExporter.writeImageToCache(
                                    context = context.applicationContext,
                                    bitmap = bmp,
                                    fileName = fileNameBuilder(selectedStyle)
                                )
                            }
                            isExporting = false
                            if (uri != null) {
                                val launched = WeeklyShareExporter.shareImage(context, uri)
                                if (!launched) {
                                    Toast.makeText(context, "未找到可用的分享应用", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, "生成分享图片失败", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    interactionSource = shareInteraction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary),
                    modifier = Modifier
                        .weight(1.35f)
                        .height(40.dp)
                        .fluidPress(enabled = !isExporting, pressedScale = 0.96f, interactionSource = shareInteraction)
                ) {
                    Text(
                        text = if (isExporting) "准备中..." else "分享给好友",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
