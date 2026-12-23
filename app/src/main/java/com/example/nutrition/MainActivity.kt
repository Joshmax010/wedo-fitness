package com.example.nutrition

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.nutrition.ui.MainScreen
import com.example.nutrition.ui.theme.NutritionTheme
import com.example.nutrition.updater.UpdateNotifier
import com.example.nutrition.widget.DailySummaryWidgetProvider

/**
 * 应用唯一 Activity
 *
 * 采用单 Activity + Compose 多 Screen 架构
 */
class MainActivity : ComponentActivity() {

    private var openUpdateTrigger by mutableIntStateOf(0)
    private var openTabTrigger by mutableIntStateOf(0)
    private var pendingTab by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge()
        setContent {
            NutritionTheme {
                MainScreen(
                    openUpdateTrigger = openUpdateTrigger,
                    openTabTrigger = openTabTrigger,
                    targetTab = pendingTab
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(UpdateNotifier.EXTRA_OPEN_UPDATE_SHEET, false) == true) {
            openUpdateTrigger++
            intent.removeExtra(UpdateNotifier.EXTRA_OPEN_UPDATE_SHEET)
        }
        val tab = intent?.getStringExtra(DailySummaryWidgetProvider.EXTRA_OPEN_TAB)
        if (!tab.isNullOrBlank()) {
            pendingTab = tab
            openTabTrigger++
            intent.removeExtra(DailySummaryWidgetProvider.EXTRA_OPEN_TAB)
        }
    }
}
