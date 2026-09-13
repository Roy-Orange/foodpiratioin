package com.royorange.foodpiration

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.core.content.IntentCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.royorange.foodpiration.ui.FoodpirationApp
import com.royorange.foodpiration.ui.MainViewModel
import com.royorange.foodpiration.ui.theme.FoodpirationTheme

class MainActivity : ComponentActivity() {
    private val requestedFoodId = mutableLongStateOf(-1L)
    private val incomingBackupUri = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedFoodId.longValue = intent.getLongExtra(EXTRA_FOOD_ID, -1L)
        incomingBackupUri.value = backupUriFrom(intent)
        setContent {
            val vm = viewModel<MainViewModel>()
            val state by vm.state.collectAsStateWithLifecycle()
            val dark = when (state.themeMode) {
                com.royorange.foodpiration.ui.theme.AppThemeMode.SYSTEM ->
                    (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
                com.royorange.foodpiration.ui.theme.AppThemeMode.DARK -> true
                com.royorange.foodpiration.ui.theme.AppThemeMode.LIGHT -> false
            }
            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
                )
            }
            FoodpirationTheme(state.themeMode) {
                FoodpirationApp(vm, state, requestedFoodId.longValue.takeIf { it > 0 }, incomingBackupUri.value) { incomingBackupUri.value = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedFoodId.longValue = intent.getLongExtra(EXTRA_FOOD_ID, -1L)
        incomingBackupUri.value = backupUriFrom(intent)
    }

    companion object { const val EXTRA_FOOD_ID = "food_id" }
}

internal fun backupUriFrom(intent: Intent): Uri? = when (intent.action) {
    Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) ?: intent.data
    Intent.ACTION_VIEW -> intent.data
    else -> null
}
