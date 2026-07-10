package com.royorange.foodpiration

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.royorange.foodpiration.ui.FoodpirationApp
import com.royorange.foodpiration.ui.MainViewModel
import com.royorange.foodpiration.ui.theme.FoodpirationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FoodpirationTheme {
                if (Build.VERSION.SDK_INT >= 33) {
                    val launcher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission(),
                    ) { }
                    LaunchedEffect(Unit) {
                        if (ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                FoodpirationApp(viewModel<MainViewModel>())
            }
        }
    }
}
