package com.example.nutrition.ui

import com.example.nutrition.ui.components.FeedbackOverlay
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import com.example.nutrition.ui.theme.AppShapes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.example.nutrition.ui.components.handleInstallClick
import com.example.nutrition.updater.DownloadState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.motion.fluidPress
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.nutrition.ui.navigation.*
import com.example.nutrition.ui.theme.*

@Composable
fun MainScreen(
    openUpdateTrigger: Int = 0,
    openTabTrigger: Int = 0,
    targetTab: String? = null
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val context = LocalContext.current
    val updateManager = remember(context) { com.example.nutrition.updater.UpdateManager.getInstance(context) }
    var showBrandSheet by remember { mutableStateOf(false) }
    LaunchedEffect(openUpdateTrigger) {
        if (openUpdateTrigger > 0) showBrandSheet = true
    }
    LaunchedEffect(openTabTrigger) {
        if (openTabTrigger > 0 && !targetTab.isNullOrBlank()) {
            val destRoute: Any? = when (targetTab) {
                com.example.nutrition.widget.DailySummaryWidgetProvider.TAB_RECORD -> RecordRoute()
                com.example.nutrition.widget.DailySummaryWidgetProvider.TAB_WEEKLY -> WeeklyRoute
                else -> null
            }
            if (destRoute != null) {
                navController.navigate(destRoute) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }
    val density = LocalDensity.current
    val chrome = remember(density) { PageChrome(with(density) { 8.dp.toPx() }) }
    val keyboardOpen = WindowInsets.ime.getBottom(density) > 0
    SideEffect { chrome.keyboardOpen = keyboardOpen }
    LaunchedEffect(backStackEntry?.id) { chrome.reset() }

    val rootPage = when {
        destination?.hasRoute<HomeRoute>() == true -> NavigationItem.HOME
        destination?.hasRoute<RecordRoute>() == true -> NavigationItem.RECORD
        destination?.hasRoute<WeeklyRoute>() == true -> NavigationItem.WEEKLY
        destination?.hasRoute<SettingsRoute>() == true -> NavigationItem.SETTINGS
        else -> null
    }
    val title = rootPage?.displayName ?: when {
        destination?.hasRoute<TemplatesRoute>() == true -> "食物模板"
        destination?.hasRoute<BodyStatsRoute>() == true -> "身体记录"
        destination?.hasRoute<NutritionSettingsRoute>() == true -> "档案与目标"
        destination?.hasRoute<DataSettingsRoute>() == true -> "数据管理"
        destination?.hasRoute<AboutRoute>() == true -> "关于"
        else -> "设置"
    }
    var lastBackPressTime by remember { mutableLongStateOf(0L) }
    BackHandler(enabled = destination?.hasRoute<HomeRoute>() == true) {
        val now = System.currentTimeMillis()
        if (now - lastBackPressTime < 2000L) {
            (context as? android.app.Activity)?.finishAffinity()
        } else {
            lastBackPressTime = now
            Toast.makeText(context, "再按一次退出", Toast.LENGTH_SHORT).show()
        }
    }
    val showChrome = chrome.visible || chrome.editing || keyboardOpen || chrome.notice != null
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val bottomBarVisibility by animateFloatAsState(
        targetValue = if (showChrome) 1f else 0f,
        animationSpec = MotionTokens.fluid(reducedMotion), label = "bottomBarVisibility"
    )
    val topBarHeight = maxOf(40.dp, with(density) { MaterialTheme.typography.headlineLarge.lineHeight.toDp() } + 6.dp)
    val topBarColor = BgMain
    val expandedTitleOffset = with(density) { 4.dp.toPx() }
    val pagePadding = PaddingValues(
        top = 4.dp,
        bottom = if (rootPage != null && !keyboardOpen) 76.dp else 12.dp
    )
    CompositionLocalProvider(
        LocalPageChrome provides chrome,
        LocalPageContentPadding provides pagePadding,
        LocalRootPage provides true,
        LocalPageTopBarHeight provides topBarHeight
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize().imePadding().nestedScroll(chrome.scrollConnection),
            containerColor = BgMain,
            contentColor = TextPrimary,
            contentWindowInsets = WindowInsets.safeDrawing
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).clipToBounds()
                .onGloballyPositioned { chrome.topBarBottom = it.positionInRoot().y + with(density) { topBarHeight.toPx() } }) {
                AppNavGraph(navController)
                Box(Modifier.padding(top = topBarHeight)) { FeedbackOverlay(chrome) }
                // Only draw/transform the header; scrolling never resizes the viewport.
                Box(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().drawBehind {
                        drawRect(topBarColor)
                    }
                ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(topBarHeight).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                title,
                                style = MaterialTheme.typography.headlineLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).semantics { heading() }.graphicsLayer {
                                    val fraction = chrome.titleCollapseFraction
                                    val scale = 1f - fraction * (1f - 18f / 24f)
                                    scaleX = scale
                                    scaleY = scale
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                    translationY = expandedTitleOffset * (1f - fraction)
                                }
                            )
                            if (rootPage != null) {
                                com.example.nutrition.ui.components.WeDoBrandBadge(
                                    updateAvailable = updateManager.updateAvailable ||
                                        updateManager.downloadState is DownloadState.Downloading ||
                                        updateManager.downloadState is DownloadState.ReadyToInstall,
                                    onClick = { showBrandSheet = true }
                                )
                            }
                        }
                }
                // 轻量应用内新版本/下载状态横幅（不阻塞操作，可关闭）
                AnimatedVisibility(
                    visible = updateManager.shouldShowUpdateBanner && !showBrandSheet && rootPage != null,
                    enter = slideInVertically(initialOffsetY = { -it / 2 }) + fadeIn(MotionTokens.fade(180)),
                    exit = slideOutVertically(targetOffsetY = { -it / 2 }) + fadeOut(MotionTokens.fade(150)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topBarHeight + 6.dp, start = 12.dp, end = 12.dp)
                ) {
                    val dlState = updateManager.downloadState
                    val latest = updateManager.latestInfo
                    val bannerText = when (dlState) {
                        is DownloadState.Downloading -> {
                            val pct = dlState.progress?.let { "${(it * 100f).toInt()}%" } ?: "连接中"
                            "正在下载 v${dlState.versionName} · $pct"
                        }
                        is DownloadState.ReadyToInstall -> "v${dlState.versionName} 已下载完成 · 点击安装"
                        else -> "发现新版本 v${latest?.versionName.orEmpty()}"
                    }
                    val actionText = when (dlState) {
                        is DownloadState.Downloading -> "查看进度"
                        is DownloadState.ReadyToInstall -> "安装"
                        else -> "下载更新"
                    }
                    Surface(
                        shape = AppShapes.Card,
                        color = BgCard,
                        border = BorderStroke(1.dp, Primary.copy(alpha = 0.45f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (dlState is DownloadState.ReadyToInstall) {
                                    handleInstallClick(context, updateManager)
                                } else {
                                    showBrandSheet = true
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF4CAF50))
                            )
                            Text(
                                text = bannerText,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(AppShapes.Tag)
                                    .background(Primary.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = actionText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Primary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (dlState !is DownloadState.Downloading && dlState !is DownloadState.ReadyToInstall && latest != null) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "关闭更新提示",
                                    tint = TextSecondary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .clickable { updateManager.dismissUpdateBanner(latest.versionName) }
                                )
                            }
                        }
                    }
                }
                // 悬浮胶囊底部导航栏（不透明 Surface + 柔化渐隐底幕 + 物理弹簧滑块指示器）
                if (rootPage != null && !keyboardOpen) {
                    // 底部渐隐遮罩：柔和溶解滚动经过底部的卡片，与系统导航栏自然衔接
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(82.dp)
                            .graphicsLayer { alpha = bottomBarVisibility }
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.55f to BgMain.copy(alpha = 0.90f),
                                    1f to BgMain
                                )
                            )
                    )

                    val selectedIndex = NavigationItem.entries.indexOf(rootPage).coerceAtLeast(0)
                    Surface(
                        shape = AppShapes.Pill,
                        color = BgCard,
                        border = BorderStroke(0.6.dp, Divider.copy(alpha = 0.85f)),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(start = 18.dp, end = 18.dp, bottom = 10.dp)
                            .graphicsLayer {
                                val hideOffset = size.height + with(density) { 20.dp.toPx() }
                                translationY = (1f - bottomBarVisibility) * hideOffset
                                alpha = bottomBarVisibility
                            }
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp)
                                .height(46.dp)
                        ) {
                            val slotWidth = maxWidth / NavigationItem.entries.size
                            val pillOffset by animateDpAsState(
                                targetValue = slotWidth * selectedIndex,
                                animationSpec = MotionTokens.snappyDp(reducedMotion),
                                label = "dockPillOffset"
                            )

                            Box(
                                modifier = Modifier
                                    .offset(x = pillOffset)
                                    .width(slotWidth)
                                    .fillMaxHeight()
                                    .clip(AppShapes.Pill)
                                    .background(Primary.copy(alpha = 0.13f))
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .selectableGroup(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NavigationItem.entries.forEach { item ->
                                    val selected = rootPage == item
                                    val iconScale by animateFloatAsState(
                                        targetValue = if (selected && !reducedMotion) 1.08f else 1f,
                                        animationSpec = MotionTokens.tactile(reducedMotion),
                                        label = "navIconScale"
                                    )
                                    val itemColor by animateColorAsState(
                                        targetValue = if (selected) TabSelected else TabUnselected,
                                        animationSpec = MotionTokens.colorSpec(160),
                                        label = "navItemColor"
                                    )
                                    val interactionSource = remember { MutableInteractionSource() }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .fluidPress(pressedScale = 0.94f, interactionSource = interactionSource)
                                            .clip(AppShapes.Pill)
                                            .selectable(
                                                selected = selected,
                                                interactionSource = interactionSource,
                                                indication = null,
                                                role = Role.Tab,
                                                onClick = {
                                                    if (!selected) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        navController.navigate(item.route) {
                                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                                            launchSingleTop = true
                                                            restoreState = true
                                                        }
                                                    }
                                                    chrome.visible = true
                                                }
                                            ),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.displayName,
                                            tint = itemColor,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                }
                                        )
                                        Text(
                                            text = item.displayName,
                                            fontSize = 10.5.sp,
                                            lineHeight = 12.sp,
                                            color = itemColor,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showBrandSheet) {
            com.example.nutrition.ui.components.BrandBottomSheet(
                onDismissRequest = { showBrandSheet = false }
            )
        }
    }
}
