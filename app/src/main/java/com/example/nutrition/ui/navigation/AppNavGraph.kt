package com.example.nutrition.ui.navigation

import androidx.compose.animation.*
import androidx.compose.runtime.Composable
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.nutrition.NutritionApp
import com.example.nutrition.viewmodel.SettingsViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.example.nutrition.domain.model.MealKey
import com.example.nutrition.ui.screens.BodyStatsScreen
import com.example.nutrition.ui.screens.FoodTemplateScreen
import com.example.nutrition.ui.screens.HomeScreen
import com.example.nutrition.ui.screens.RecordScreen
import com.example.nutrition.ui.screens.SettingsScreen
import com.example.nutrition.ui.screens.SettingsSection
import com.example.nutrition.ui.screens.WeeklyScreen

/**
 * 应用路由图 —— 4 个 Tab 对应的 composable 路由（类型安全 API）
 *
 * HomeScreen 通过 RecordRoute(mealKey) 直接携带餐次参数跳转录入页，
 * 替代原来的 AppState.pendingMeal 全局中转
 */
@Composable
fun AppNavGraph(navController: NavHostController) {
    val reducedMotion = LocalReducedMotion.current
    // --- 全局默认动画: 可打断物理弹簧共享轴 (MotionFluid) + 微幅景深缩放 ---
    val defaultEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (reducedMotion) {
            fadeIn(MotionTokens.reducedTween())
        } else {
            slideInHorizontally(
                initialOffsetX = { it / 4 },
                animationSpec = MotionTokens.fluidIntOffset()
            ) + fadeIn(animationSpec = MotionTokens.fade(220))
        }
    }
    val defaultExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (reducedMotion) {
            fadeOut(MotionTokens.reducedTween())
        } else {
            slideOutHorizontally(
                targetOffsetX = { -it / 6 },
                animationSpec = MotionTokens.fluidIntOffset()
            ) + scaleOut(
                targetScale = 0.97f,
                animationSpec = MotionTokens.fluid()
            ) + fadeOut(animationSpec = MotionTokens.fade(180))
        }
    }
    val defaultPopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (reducedMotion) {
            fadeIn(MotionTokens.reducedTween())
        } else {
            slideInHorizontally(
                initialOffsetX = { -it / 6 },
                animationSpec = MotionTokens.fluidIntOffset()
            ) + scaleIn(
                initialScale = 0.97f,
                animationSpec = MotionTokens.fluid()
            ) + fadeIn(animationSpec = MotionTokens.fade(220))
        }
    }
    val defaultPopExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (reducedMotion) {
            fadeOut(MotionTokens.reducedTween())
        } else {
            slideOutHorizontally(
                targetOffsetX = { it / 4 },
                animationSpec = MotionTokens.fluidIntOffset()
            ) + fadeOut(animationSpec = MotionTokens.fade(180))
        }
    }

    // --- Tab 切换使用轻量缩放交叉淡化 ---
    val tabEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (reducedMotion) {
            fadeIn(MotionTokens.reducedTween())
        } else {
            fadeIn(animationSpec = MotionTokens.fade(180)) +
                scaleIn(initialScale = 0.985f, animationSpec = MotionTokens.snappy())
        }
    }
    val tabExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        fadeOut(animationSpec = MotionTokens.fade(150))
    }

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        enterTransition = defaultEnter,
        exitTransition = defaultExit,
        popEnterTransition = defaultPopEnter,
        popExitTransition = defaultPopExit
    ) {
        // ========== 底部 Tab 页面 (淡入淡出) ==========
        composable<HomeRoute>(
            enterTransition = tabEnter,
            exitTransition = tabExit,
            popEnterTransition = tabEnter,
            popExitTransition = tabExit
        ) { entry ->
            HomeScreen(
                onNavigateToRecord = { mealKey, date ->
                    if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) {
                        navController.navigate(RecordRoute(mealKey = mealKey?.key, date = date)) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            // Explicit date arguments must not be replaced by a restored route's arguments.
                            restoreState = false
                        }
                    }
                }
            )
        }
        composable<RecordRoute>(
            enterTransition = tabEnter,
            exitTransition = tabExit,
            popEnterTransition = tabEnter,
            popExitTransition = tabExit
        ) { backStackEntry ->
            val route = backStackEntry.toRoute<RecordRoute>()
            RecordScreen(initialMeal = route.mealKey?.let(MealKey::fromKey), initialDate = route.date)
        }
        composable<WeeklyRoute>(
            enterTransition = tabEnter,
            exitTransition = tabExit,
            popEnterTransition = tabEnter,
            popExitTransition = tabExit
        ) { entry ->
            WeeklyScreen(
                onNavigateToRecord = { date ->
                    if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) {
                        navController.navigate(RecordRoute(mealKey = null, date = date)) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = false
                        }
                    }
                }
            )
        }
        composable<SettingsRoute>(
            enterTransition = tabEnter,
            exitTransition = tabExit,
            popEnterTransition = tabEnter,
            popExitTransition = tabExit
        ) { entry ->
            SettingsScreen(
                onNavigateToTemplates = { navController.navigateSingleSafely(entry, TemplatesRoute) },
                onNavigateToBodyStats = { navController.navigateSingleSafely(entry, BodyStatsRoute) },
                onNavigateToTargets = { navController.navigateSingleSafely(entry, NutritionSettingsRoute) },
                onNavigateToData = { navController.navigateSingleSafely(entry, DataSettingsRoute) },
                onNavigateToAbout = { navController.navigateSingleSafely(entry, AboutRoute) }
            )
        }

        // ========== 二级页面 (使用默认水平滑动+淡入) ==========
        composable<TemplatesRoute> {
            FoodTemplateScreen()
        }
        composable<BodyStatsRoute> {
            BodyStatsScreen()
        }
        composable<NutritionSettingsRoute> { entry ->
            SettingsScreen(section = SettingsSection.TARGETS, viewModel = settingsViewModel(navController, entry))
        }
        composable<DataSettingsRoute> { entry ->
            SettingsScreen(section = SettingsSection.DATA, viewModel = settingsViewModel(navController, entry))
        }
        composable<AboutRoute> { entry ->
            SettingsScreen(section = SettingsSection.ABOUT, viewModel = settingsViewModel(navController, entry))
        }
    }
}

private inline fun <reified T : Any> NavHostController.navigateSingleSafely(
    entry: NavBackStackEntry,
    route: T
) {
    if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) {
        navigate(route) { launchSingleTop = true }
    }
}

/** Subpages share the parent settings draft and its existing save/import logic. */
@Composable
private fun settingsViewModel(navController: NavHostController, entry: NavBackStackEntry): SettingsViewModel {
    val parent = remember(entry) {
        runCatching { navController.getBackStackEntry(SettingsRoute) }.getOrElse { entry }
    }
    return viewModel(viewModelStoreOwner = parent, factory = NutritionApp.appViewModelFactory { repo, backup ->
        SettingsViewModel(repo, backup)
    })
}
