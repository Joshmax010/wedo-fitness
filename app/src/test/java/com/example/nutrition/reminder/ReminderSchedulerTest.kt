package com.example.nutrition.reminder

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderSchedulerTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun dailyTrigger_schedulesSameDayWhenBefore21() {
        val now = ZonedDateTime.of(2026, 12, 23, 18, 30, 0, 0, zone)
        val trigger = Instant.ofEpochMilli(ReminderTimeHelper.computeNextDailyTriggerMillis(now)).atZone(zone)
        assertEquals(2026, trigger.year)
        assertEquals(12, trigger.monthValue)
        assertEquals(23, trigger.dayOfMonth)
        assertEquals(21, trigger.hour)
        assertEquals(0, trigger.minute)
    }

    @Test
    fun dailyTrigger_schedulesNextDayWhenAtOrAfter21() {
        val now = ZonedDateTime.of(2026, 12, 23, 21, 0, 0, 0, zone)
        val trigger = Instant.ofEpochMilli(ReminderTimeHelper.computeNextDailyTriggerMillis(now)).atZone(zone)
        assertEquals(24, trigger.dayOfMonth)
        assertEquals(21, trigger.hour)
    }

    @Test
    fun weeklyTrigger_schedulesUpcomingSundayOrNextWeek() {
        // 2026-12-23 is Wednesday
        val wed = ZonedDateTime.of(2026, 12, 23, 12, 0, 0, 0, zone)
        val nextSun = Instant.ofEpochMilli(ReminderTimeHelper.computeNextWeeklyTriggerMillis(wed)).atZone(zone)
        assertEquals(DayOfWeek.SUNDAY, nextSun.dayOfWeek)
        assertEquals(27, nextSun.dayOfMonth)
        assertEquals(21, nextSun.hour)

        // Already past Sunday 21:00 -> jumps to next Sunday
        val sunLate = ZonedDateTime.of(2026, 12, 27, 21, 30, 0, 0, zone)
        val followingSun = Instant.ofEpochMilli(ReminderTimeHelper.computeNextWeeklyTriggerMillis(sunLate)).atZone(zone)
        assertEquals(DayOfWeek.SUNDAY, followingSun.dayOfWeek)
        assertEquals(2027, followingSun.year)
        assertEquals(1, followingSun.monthValue)
        assertEquals(3, followingSun.dayOfMonth)
    }
}
