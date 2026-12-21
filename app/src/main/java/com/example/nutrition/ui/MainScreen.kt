package com.example.nutrition.ui

import com.example.nutrition.ui.components.FeedbackOverlay
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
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
fun MainScreen() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val context = LocalContext.current
    val updateManager = remember(context) { com.example.nutrition.updater.UpdateManager.getInstance(context) }
    var showBrandSheet by remember { mutableStateOf(false) }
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
        bottom = if (rootPage != null && !keyboardOpen) 68.dp else 12.dp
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
                        val opacity = if (rootPage == null) 0.94f else 1f
                        drawRect(topBarColor.copy(alpha = opacity))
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
                                    updateAvailable = updateManager.updateAvailable,
                                    onClick = { showBrandSheet = true }
                                )
                            }
                        }
                }
                // 紧凑型 56dp 底部导航栏（自定义 selectableGroup Row 避免 M3 NavigationBarItem 裁切）
                if (rootPage != null && !keyboardOpen) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationY = (1f - bottomBarVisibility) * size.height
                                alpha = bottomBarVisibility
                            }
                            .background(BgMain.copy(alpha = 0.95f))
                    ) {
                        HorizontalDivider(thickness = 0.5.dp, color = Divider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .selectableGroup(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NavigationItem.entries.forEach { item ->
                                val selected = rootPage == item
                                val iconScale by animateFloatAsState(
                                    targetValue = if (selected && !reducedMotion) 1.12f else 1f,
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
                                            .size(21.dp)
                                            .graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                    )
                                    Text(
                                        text = item.displayName,
                                        fontSize = 11.sp,
                                        lineHeight = 13.sp,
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

        if (showBrandSheet) {
            com.example.nutrition.ui.components.BrandBottomSheet(
                onDismissRequest = { showBrandSheet = false }
            )
        }
    }
}
