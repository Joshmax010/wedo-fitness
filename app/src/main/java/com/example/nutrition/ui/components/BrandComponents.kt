package com.example.nutrition.ui.components

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.example.nutrition.BuildConfig
import com.example.nutrition.R
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.motion.fluidPress
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.BgMain
import com.example.nutrition.ui.theme.BgTag
import com.example.nutrition.ui.theme.Error
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextInverse
import com.example.nutrition.ui.theme.TextPlaceholder
import com.example.nutrition.ui.theme.TextPrimary
import com.example.nutrition.ui.theme.TextSecondary
import com.example.nutrition.updater.DownloadState
import com.example.nutrition.updater.InstallLaunchResult
import com.example.nutrition.updater.UpdateDownloadHelper
import com.example.nutrition.updater.UpdateManager
import com.example.nutrition.updater.UpdateResult
import com.example.nutrition.updater.VersionInfo
import kotlinx.coroutines.launch

/**
 * WeDo 品牌标识徽章 —— 顶栏专属
 */
@Composable
fun WeDoBrandBadge(
    updateAvailable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bounceScale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .graphicsLayer {
                scaleX = bounceScale.value
                scaleY = bounceScale.value
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (!reducedMotion) {
                        scope.launch {
                            bounceScale.animateTo(0.88f, animationSpec = MotionTokens.snappy())
                            bounceScale.animateTo(1f, animationSpec = MotionTokens.tactile())
                        }
                    }
                    onClick()
                }
            )
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .semantics { contentDescription = "打开 WeDo 品牌与版本详情" },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Image(
                    painter = painterResource(R.drawable.ic_brand_emblem),
                    contentDescription = null,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = updateAvailable,
                    enter = scaleIn(MotionTokens.tactile(reducedMotion)) + fadeIn(MotionTokens.fade(150)),
                    exit = scaleOut(MotionTokens.snappy(reducedMotion)) + fadeOut(MotionTokens.fade(120))
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF4CAF50))
                            .border(1.dp, BgMain, CircleShape)
                    )
                }
            }
            Text(
                text = "WeDo",
                fontSize = 17.sp,
                color = Primary,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp
            )
        }
    }
}

/**
 * 可复用更新操作面板（品牌弹窗 & 设置-关于页共用）
 * 支持应用内可视化下载进度、速度、取消、断点失败重试、浏览器兜底与授权安装引导。
 */
@Composable
fun UpdateActionPanel(
    updateManager: UpdateManager,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val latest = updateManager.latestInfo
    val downloadState = updateManager.downloadState

    fun openBrowserFallback(info: VersionInfo) {
        val targetUrl = info.downloadUrl.ifBlank {
            info.releaseUrl.ifBlank { "https://github.com/Joshmax010/wedo-fitness/releases" }
        }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, targetUrl.toUri()))
        } catch (_: Exception) {
            Toast.makeText(context, "未找到可用浏览器", Toast.LENGTH_SHORT).show()
        }
    }

    fun handleInstall() {
        handleInstallClick(context, updateManager)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        when {
            downloadState is DownloadState.Downloading -> {
                val pct = downloadState.progress?.let { (it * 100f).toInt().coerceIn(0, 100) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "正在下载 v${downloadState.versionName}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary
                    )
                    Text(
                        text = pct?.let { "$it%" } ?: "连接中...",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Primary,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (downloadState.progress != null) {
                    LinearProgressIndicator(
                        progress = { downloadState.progress ?: 0f },
                        color = Primary,
                        trackColor = BgTag,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                } else {
                    LinearProgressIndicator(
                        color = Primary,
                        trackColor = BgTag,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                val sizeText = if (downloadState.totalBytes > 0L) {
                    "${UpdateDownloadHelper.formatBytes(downloadState.downloadedBytes)} / ${UpdateDownloadHelper.formatBytes(downloadState.totalBytes)}"
                } else {
                    "已下载 ${UpdateDownloadHelper.formatBytes(downloadState.downloadedBytes)}"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sizeText,
                        fontSize = 11.5.sp,
                        color = TextSecondary,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = UpdateDownloadHelper.formatSpeed(downloadState.speedBytesPerSec),
                        fontSize = 11.5.sp,
                        color = TextPlaceholder,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        updateManager.cancelDownload()
                    },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                ) {
                    Text("取消下载", fontSize = 12.5.sp, color = TextSecondary)
                }
            }

            downloadState is DownloadState.ReadyToInstall -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF4CAF50))
                    )
                    Text(
                        text = "v${downloadState.versionName} 已下载完成",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary
                    )
                }
                Text(
                    text = "${UpdateDownloadHelper.formatBytes(downloadState.fileSize)} · 覆盖安装完整保留本地数据",
                    fontSize = 11.5.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (latest != null) {
                        OutlinedButton(
                            onClick = { updateManager.resetDownloadAndRetry(latest) },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        ) {
                            Text("重新下载", fontSize = 12.5.sp, color = TextSecondary, maxLines = 1, softWrap = false)
                        }
                    }
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            handleInstall()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Primary),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(38.dp)
                    ) {
                        Text("立即安装", color = TextInverse, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }
            }

            downloadState is DownloadState.Failed && latest != null -> {
                Text(
                    text = "下载未完成",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Error
                )
                Text(
                    text = downloadState.message,
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 3.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { openBrowserFallback(latest) },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                    ) {
                        Text("浏览器下载", fontSize = 12.5.sp, color = TextSecondary, maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            updateManager.startDownload(latest)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Primary),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(38.dp)
                    ) {
                        Text("重试下载", color = TextInverse, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }
            }

            updateManager.updateAvailable && latest != null -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF4CAF50))
                    )
                    Text(
                        text = "发现新版本 v${latest.versionName}",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary
                    )
                }

                if (latest.changelog.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = latest.changelog,
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 5
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        updateManager.startDownload(latest)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("应用内下载更新", color = TextInverse, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "或使用浏览器下载",
                        fontSize = 11.5.sp,
                        color = TextPlaceholder,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { openBrowserFallback(latest) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            else -> {
                val statusText = when {
                    updateManager.isChecking -> "正在检测更新..."
                    updateManager.lastCheckResult is UpdateResult.UpToDate -> "已是最新版本"
                    updateManager.lastCheckResult is UpdateResult.Error -> "未能获取到更新"
                    else -> "版本检查"
                }
                val hintText = when {
                    updateManager.isChecking -> "正在连接 GitHub 服务节点..."
                    updateManager.lastCheckResult is UpdateResult.UpToDate -> "本地代码已同步至最新稳定发布"
                    updateManager.lastCheckResult is UpdateResult.Error -> "点击右侧按钮重试检测"
                    updateManager.autoCheckEnabled -> "已启用联网自动检查"
                    else -> "自动检查已关闭"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = statusText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary
                        )
                        Text(
                            text = hintText,
                            fontSize = 11.sp,
                            color = TextPlaceholder
                        )
                    }

                    if (updateManager.isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Primary
                        )
                    } else {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    when (val res = updateManager.checkUpdate(force = true)) {
                                        is UpdateResult.NewVersionAvailable -> {
                                            Toast.makeText(context, "发现新版本 v${res.info.versionName}", Toast.LENGTH_SHORT).show()
                                        }
                                        is UpdateResult.UpToDate -> {
                                            Toast.makeText(context, "当前已是最新版本", Toast.LENGTH_SHORT).show()
                                        }
                                        is UpdateResult.Error -> {
                                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                        }
                                        is UpdateResult.Disabled -> {}
                                    }
                                }
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("检查更新", fontSize = 12.sp, color = Primary)
                        }
                    }
                }
            }
        }
    }
}

fun handleInstallClick(context: Context, updateManager: UpdateManager) {
    when (updateManager.installDownloadedApk(context)) {
        InstallLaunchResult.LAUNCHED -> Unit
        InstallLaunchResult.NEEDS_PERMISSION -> {
            Toast.makeText(context, "请先允许「安装未知应用」，授权后返回点击安装", Toast.LENGTH_LONG).show()
        }
        InstallLaunchResult.FILE_MISSING -> {
            Toast.makeText(context, "安装包已失效，请重新下载", Toast.LENGTH_SHORT).show()
        }
        InstallLaunchResult.ERROR -> {
            Toast.makeText(context, "无法唤起安装器，请尝试浏览器下载", Toast.LENGTH_SHORT).show()
        }
    }
}

/**
 * WeDo 品牌弹窗 —— 点击 WeDoBrandBadge 展开
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrandBottomSheet(
    onDismissRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val updateManager = remember { UpdateManager.getInstance(context) }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = BgMain,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            Image(
                painter = painterResource(R.drawable.ic_brand_logo_full),
                contentDescription = "WeDo Brand Logo",
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(18.dp))
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "WeDo",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = "本地优先 · 极简纯净 · 营养与身体管理",
                fontSize = 12.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                fontSize = 11.sp,
                color = TextPlaceholder
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 更新与下载卡片
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = BgCard),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
            ) {
                Box(modifier = Modifier.padding(12.dp)) {
                    UpdateActionPanel(updateManager = updateManager)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // GitHub 社区卡片
            val githubCardInteraction = remember { MutableInteractionSource() }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .fluidPress(pressedScale = 0.98f, interactionSource = githubCardInteraction)
                    .clickable(
                        interactionSource = githubCardInteraction,
                        indication = null
                    ) {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/Joshmax010/wedo-fitness".toUri()))
                        } catch (_: Exception) {
                            Toast.makeText(context, "未找到可用浏览器", Toast.LENGTH_SHORT).show()
                        }
                    },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = BgCard),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "开源主页与社区",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary
                        )
                        Text(
                            text = "github.com/Joshmax010/wedo-fitness",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    Text(
                        text = "访问 →",
                        fontSize = 13.sp,
                        color = Primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            TextButton(
                onClick = onDismissRequest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("关闭", color = TextSecondary, fontSize = 14.sp)
            }
        }
    }
}
