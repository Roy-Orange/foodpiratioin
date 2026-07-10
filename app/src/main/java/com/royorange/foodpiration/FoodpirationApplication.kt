package com.royorange.foodpiration

import android.app.Application
import com.royorange.foodpiration.data.AppDatabase
import com.royorange.foodpiration.data.FoodRepository
import com.royorange.foodpiration.notifications.ReminderScheduler

class FoodpirationApplication : Application() {
    val database by lazy { AppDatabase.create(this) }
    val repository by lazy { FoodRepository(database.foodDao(), database.reminderDeliveryDao()) }

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.schedule(this)
    }
}
