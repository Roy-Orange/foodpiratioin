package com.royorange.foodpiration

import android.app.Application
import com.royorange.foodpiration.data.AppDatabase
import com.royorange.foodpiration.data.FoodRepository
import com.royorange.foodpiration.data.PhotoStore
import com.royorange.foodpiration.data.OpenFoodFactsProductLookupService
import com.royorange.foodpiration.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FoodpirationApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val database by lazy { AppDatabase.create(this) }
    val repository by lazy { FoodRepository(database) }
    val photoStore by lazy { PhotoStore(this) }
    val productLookup by lazy {
        OpenFoodFactsProductLookupService(
            packageManager.getPackageInfo(packageName, 0).versionName ?: "unknown",
        )
    }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            ReminderScheduler.schedule(this@FoodpirationApplication)
            val referenced = repository.getAll().mapNotNull { it.photoPath }.toSet()
            photoStore.cleanupOrphans(referenced)
        }
    }
}
