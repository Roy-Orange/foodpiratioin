package com.royorange.foodpiration.domain

import com.royorange.foodpiration.notifications.ReminderTime
import com.royorange.foodpiration.notifications.nextReminderTime
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZonedDateTime
import java.time.ZoneId

class ReminderScheduleTest {
    @Test fun `changing morning to evening targets today`() {
        val now = ZonedDateTime.parse("2026-09-10T10:00:00+08:00[Australia/Perth]")
        assertEquals("2026-09-10T20:00+08:00[Australia/Perth]", nextReminderTime(ReminderTime(20), now).toString())
        assertEquals("2026-09-11T09:00+08:00[Australia/Perth]", nextReminderTime(ReminderTime(9), now).toString())
    }

    @Test fun `next reminder follows local time after timezone change`() {
        val instant = ZonedDateTime.parse("2026-09-10T00:00:00Z")
        val perth = nextReminderTime(ReminderTime(9), instant.withZoneSameInstant(ZoneId.of("Australia/Perth")))
        val tokyo = nextReminderTime(ReminderTime(9), instant.withZoneSameInstant(ZoneId.of("Asia/Tokyo")))
        assertEquals("2026-09-10T01:00:00Z", perth.toInstant().toString())
        assertEquals("2026-09-11T00:00:00Z", tokyo.toInstant().toString())
    }

    @Test fun `daily reminder keeps wall clock time across daylight saving`() {
        val now = ZonedDateTime.parse("2026-10-03T10:00:00+10:00[Australia/Sydney]")
        assertEquals("2026-10-04T09:00+11:00[Australia/Sydney]", nextReminderTime(ReminderTime(9), now).toString())
    }
}
