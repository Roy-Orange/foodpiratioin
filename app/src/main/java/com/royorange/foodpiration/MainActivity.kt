package com.royorange.foodpiration

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.lifecycle.viewmodel.compose.viewModel
import com.royorange.foodpiration.ui.FoodpirationApp
import com.royorange.foodpiration.ui.MainViewModel
import com.royorange.foodpiration.ui.theme.FoodpirationTheme

class MainActivity : ComponentActivity() {
    private val requestedFoodId = mutableLongStateOf(-1L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedFoodId.longValue = intent.getLongExtra(EXTRA_FOOD_ID, -1L)
        setContent {
            val vm = viewModel<MainViewModel>()
            val state by vm.state.collectAsState()
            FoodpirationTheme(state.themeMode) {
                FoodpirationApp(vm, requestedFoodId.longValue.takeIf { it > 0 })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedFoodId.longValue = intent.getLongExtra(EXTRA_FOOD_ID, -1L)
    }

    companion object { const val EXTRA_FOOD_ID = "food_id" }
}
