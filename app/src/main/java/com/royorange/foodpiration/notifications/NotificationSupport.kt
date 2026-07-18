package com.royorange.foodpiration.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.royorange.foodpiration.R

enum class NotificationState { ENABLED, PERMISSION_REQUIRED, DISABLED }

object NotificationSupport {
    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(
            ReminderWorker.CHANNEL_ID,
            "食品到期提醒",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "根据食品到期日发送提醒" })
    }

    fun state(context: Context): NotificationState {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return NotificationState.PERMISSION_REQUIRED
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return NotificationState.DISABLED
        val channel = context.getSystemService(NotificationManager::class.java).getNotificationChannel(ReminderWorker.CHANNEL_ID)
        return if (channel?.importance == NotificationManager.IMPORTANCE_NONE) NotificationState.DISABLED else NotificationState.ENABLED
    }

    fun sendTest(context: Context): Boolean {
        ensureChannel(context)
        if (state(context) != NotificationState.ENABLED) return false
        val notification = NotificationCompat.Builder(context, ReminderWorker.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Foodpiration 测试提醒")
            .setContentText("通知设置正常，你会在食品临期时收到提醒。")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(TEST_ID, notification)
            true
        } catch (_: SecurityException) { false }
    }

    private const val TEST_ID = 90_002
}
