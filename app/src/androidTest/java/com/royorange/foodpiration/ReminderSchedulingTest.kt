package com.royorange.foodpiration

import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import com.royorange.foodpiration.notifications.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class ReminderSchedulingTest {
    @Test fun changingTimeUpdatesExistingWorkAndStartupKeepsIt() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = WorkManager.getInstance(context)
        val now = ZonedDateTime.now()
        val firstTime = now.plusHours(2).let { ReminderTime(it.hour, it.minute) }
        val newTime = now.plusHours(5).let { ReminderTime(it.hour, it.minute) }
        try {
            ReminderScheduler.scheduleAt(context, firstTime)
            val first = manager.getWorkInfosForUniqueWork(ReminderScheduler.UNIQUE_WORK).get(5, TimeUnit.SECONDS).single { !it.state.isFinished }
            ReminderScheduler.scheduleAt(context, newTime)
            val updated = manager.getWorkInfosForUniqueWork(ReminderScheduler.UNIQUE_WORK).get(5, TimeUnit.SECONDS).single { !it.state.isFinished }
            assertEquals(first.id, updated.id)
            assertNotEquals(first.nextScheduleTimeMillis, updated.nextScheduleTimeMillis)
            assertEquals(nextReminderTime(newTime).toInstant().toEpochMilli(), updated.nextScheduleTimeMillis)
            ReminderScheduler.schedule(context)
            val kept = manager.getWorkInfosForUniqueWork(ReminderScheduler.UNIQUE_WORK).get(5, TimeUnit.SECONDS).single { !it.state.isFinished }
            assertEquals(updated.nextScheduleTimeMillis, kept.nextScheduleTimeMillis)
        } finally { ReminderScheduler.schedule(context, reschedule = true) }
    }
}
