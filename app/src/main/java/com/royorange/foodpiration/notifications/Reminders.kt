package com.royorange.foodpiration.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.*
import com.royorange.foodpiration.FoodpirationApplication
import com.royorange.foodpiration.R
import com.royorange.foodpiration.data.ReminderDelivery
import com.royorange.foodpiration.domain.FoodDates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

private val Context.reminderDataStore by preferencesDataStore("reminder_settings")

data class ReminderTime(val hour: Int = 9, val minute: Int = 0)

class ReminderPreferences(private val context: Context) {
    private val hourKey = intPreferencesKey("hour")
    private val minuteKey = intPreferencesKey("minute")
    val time = context.reminderDataStore.data.map {
        ReminderTime(it[hourKey] ?: 9, it[minuteKey] ?: 0)
    }

    suspend fun set(time: ReminderTime) {
        context.reminderDataStore.edit {
            it[hourKey] = time.hour
            it[minuteKey] = time.minute
        }
    }
}

object ReminderScheduler {
    private const val UNIQUE_WORK = "daily-food-reminders"

    fun schedule(context: Context) {
        CoroutineScope(Dispatchers.Default).launch {
            scheduleAt(context, ReminderPreferences(context).time.first())
        }
    }

    fun scheduleAt(context: Context, time: ReminderTime) {
        val now = ZonedDateTime.now()
        var next = now.withHour(time.hour).withMinute(time.minute).withSecond(0).withNano(0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS, 30, TimeUnit.MINUTES)
            .setInitialDelay(Duration.between(now, next))
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }
}

class ReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as FoodpirationApplication
        val repository = app.repository
        val today = LocalDate.now()
        ensureChannel()

        repository.getActive().forEach { item ->
            if (item.expiryDate.isBefore(today)) return@forEach
            val delivered = repository.deliveryDao.forFood(item.id).map { it.stage }.toSet()
            val due = FoodDates.enabledStages(item)
                .filter { it !in delivered && !FoodDates.reminderDate(item.expiryDate, it).isAfter(today) }
            if (due.isNotEmpty()) {
                sendNotification(item.id, item.name, item.expiryDate, today)
                repository.deliveryDao.insertAll(due.map { ReminderDelivery(item.id, it) })
            }
        }
        return Result.success()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(
                CHANNEL_ID,
                "食品到期提醒",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "根据食品到期日发送提醒" })
        }
    }

    private fun sendNotification(id: Long, name: String, expiry: LocalDate, today: LocalDate) {
        if (Build.VERSION.SDK_INT >= 33 &&
            applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val days = FoodDates.daysBetween(today, expiry)
        val message = when (days) {
            0 -> "今天到期，请尽快处理"
            1 -> "明天到期"
            else -> "还有 ${days} 天到期（${expiry}）"
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(name)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(id.hashCode(), notification)
    }

    companion object { const val CHANNEL_ID = "food_expiry" }
}
