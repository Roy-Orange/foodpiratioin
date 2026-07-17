package com.royorange.foodpiration.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.app.PendingIntent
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
import com.royorange.foodpiration.MainActivity
import com.royorange.foodpiration.data.FoodItem
import com.royorange.foodpiration.data.ReminderStage
import com.royorange.foodpiration.domain.FoodDates
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

private val Context.reminderDataStore by preferencesDataStore("reminder_settings")

data class ReminderTime(val hour: Int = 9, val minute: Int = 0) {
    init {
        require(hour in 0..23) { "hour must be between 0 and 23" }
        require(minute in 0..59) { "minute must be between 0 and 59" }
    }
}

class ReminderPreferences(private val context: Context) {
    private val hourKey = intPreferencesKey("hour")
    private val minuteKey = intPreferencesKey("minute")
    val time = context.reminderDataStore.data.map {
        val hour = it[hourKey] ?: 9
        val minute = it[minuteKey] ?: 0
        if (hour in 0..23 && minute in 0..59) ReminderTime(hour, minute) else ReminderTime()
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

    suspend fun schedule(context: Context) {
        scheduleAt(context, ReminderPreferences(context).time.first())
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
        if (!notificationsAvailable()) return Result.success()

        val reminders = buildList {
            repository.getActive().forEach { item ->
            if (item.expiryDate.isBefore(today)) return@forEach
            val due = FoodDates.enabledStages(item)
                .filter { !FoodDates.reminderDate(item.expiryDate, it).isAfter(today) }
            val claimed = repository.claimReminderDeliveries(item.id, due)
                if (claimed.isNotEmpty()) add(DueReminder(item, claimed))
            }
        }
        if (reminders.isEmpty()) return Result.success()
        val sent = if (reminders.size == 1) sendSingleNotification(reminders.single().item, today) else sendSummaryNotification(reminders.map { it.item }, today)
        if (!sent) reminders.forEach { repository.releaseReminderDeliveries(it.item.id, it.stages) }
        return Result.success()
    }

    private data class DueReminder(val item: FoodItem, val stages: List<ReminderStage>)

    private fun contentIntent(foodId: Long? = null): PendingIntent {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            foodId?.let { putExtra(MainActivity.EXTRA_FOOD_ID, it) }
        }
        return PendingIntent.getActivity(applicationContext, foodId?.hashCode() ?: SUMMARY_ID, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun ensureChannel() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL_ID,
            "食品到期提醒",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "根据食品到期日发送提醒" })
    }

    private fun notificationsAvailable(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()
    }

    private fun sendSingleNotification(item: FoodItem, today: LocalDate): Boolean {
        if (!notificationsAvailable()) return false
        val days = FoodDates.daysBetween(today, item.expiryDate)
        val message = when (days) {
            0 -> "今天到期，请尽快处理"
            1 -> "明天到期"
            else -> "还有 ${days} 天到期（${item.expiryDate}）"
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(item.name)
            .setContentText(message)
            .setContentIntent(contentIntent(item.id))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(applicationContext).notify(item.id.hashCode(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun sendSummaryNotification(items: List<FoodItem>, today: LocalDate): Boolean {
        if (!notificationsAvailable()) return false
        val lines = items.take(5).map { item ->
            val days = FoodDates.daysBetween(today, item.expiryDate)
            "${item.name} · ${when (days) { 0 -> "今天到期"; 1 -> "明天到期"; else -> "剩 $days 天" }}"
        }
        val style = NotificationCompat.InboxStyle().setBigContentTitle("${items.size} 件食品需要关注")
        lines.forEach(style::addLine)
        if (items.size > lines.size) style.setSummaryText("另有 ${items.size - lines.size} 件")
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("${items.size} 件食品即将到期")
            .setContentText(items.take(3).joinToString("、") { it.name })
            .setStyle(style)
            .setContentIntent(contentIntent())
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setGroup(GROUP_KEY)
            .build()
        return try {
            NotificationManagerCompat.from(applicationContext).notify(SUMMARY_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    companion object {
        const val CHANNEL_ID = "food_expiry"
        private const val GROUP_KEY = "food_expiry_reminders"
        private const val SUMMARY_ID = 90_001
    }
}
