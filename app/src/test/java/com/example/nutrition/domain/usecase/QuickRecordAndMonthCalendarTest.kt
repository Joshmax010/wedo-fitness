package com.example.nutrition.domain.usecase

import com.example.nutrition.domain.constants.NutrientConstants
import com.example.nutrition.domain.model.DayRecords
import com.example.nutrition.domain.model.MealRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class QuickRecordAndMonthCalendarTest {

    @Test
    fun frequentFoods_sortsByFrequencyThenRecency_andRespectsLimit() {
        val records = mapOf(
            "2026-12-20" to DayRecords(
                dateStr = "2026-12-20",
                breakfast = listOf(MealRecord(name = "燕麦牛奶", calories = 300.0, createdAt = "2026-12-20T08:00:00Z")),
                lunch = listOf(MealRecord(name = "鸡胸肉", calories = 200.0, createdAt = "2026-12-20T12:00:00Z"))
            ),
            "2026-12-21" to DayRecords(
                dateStr = "2026-12-21",
                breakfast = listOf(MealRecord(name = "燕麦牛奶", calories = 320.0, createdAt = "2026-12-21T08:00:00Z")),
                snack = listOf(MealRecord(name = "苹果", calories = 80.0, createdAt = "2026-12-21T16:00:00Z"))
            ),
            "2026-12-22" to DayRecords(
                dateStr = "2026-12-22",
                breakfast = listOf(MealRecord(name = "全麦面包", calories = 240.0, createdAt = "2026-12-22T08:00:00Z")),
                dinner = listOf(MealRecord(name = " ", calories = 100.0)) // unnamed ignored
            )
        )

        val result = Calculator.calcFrequentFoods(records, limit = 3)
        assertEquals(3, result.size)
        assertEquals("燕麦牛奶", result[0].name)
        assertEquals(2, result[0].count)
        assertEquals(320.0, result[0].sample.calories, 0.01) // keeps most recent sample
        assertEquals("全麦面包", result[1].name) // tie-break by latest date
        assertEquals("苹果", result[2].name)
    }

    @Test
    fun frequentFoods_emptyRecords_returnsEmptyList() {
        assertTrue(Calculator.calcFrequentFoods(emptyMap()).isEmpty())
    }

    @Test
    fun monthCalendar_classifiesAttainmentStatusesAndTotals() {
        val targets = NutrientConstants.getDefaultTargets().copy(calories = 2000.0)
        val today = LocalDate.of(2026, 12, 23)
        val records = mapOf(
            "2026-12-01" to DayRecords("2026-12-01", lunch = listOf(MealRecord(calories = 1950.0))), // ACHIEVED (97.5%)
            "2026-12-02" to DayRecords("2026-12-02", lunch = listOf(MealRecord(calories = 1200.0))), // LOGGED_LOW (60%)
            "2026-12-03" to DayRecords("2026-12-03", lunch = listOf(MealRecord(calories = 2400.0))), // OVER (120%)
            "2026-12-25" to DayRecords("2026-12-25", lunch = listOf(MealRecord(calories = 1800.0)))  // FUTURE ignored
        )

        val summary = Calculator.calcMonthCalendar(2026, 12, records, targets, today)
        assertEquals(2026, summary.year)
        assertEquals(12, summary.month)
        // 2026-12-01 is Tuesday -> 1 leading empty cell (Monday)
        assertEquals(1, summary.leadingEmptyCells)
        assertEquals(31, summary.days.size)
        assertEquals(Calculator.DayAttainment.ACHIEVED, summary.days[0].status)
        assertEquals(Calculator.DayAttainment.LOGGED_LOW, summary.days[1].status)
        assertEquals(Calculator.DayAttainment.OVER, summary.days[2].status)
        assertEquals(Calculator.DayAttainment.EMPTY, summary.days[3].status)
        assertTrue(summary.days[22].isToday)
        assertEquals(Calculator.DayAttainment.FUTURE, summary.days[24].status)
        assertEquals(3, summary.recordedDays)
        assertEquals(1, summary.achievedDays)
        assertEquals(1850, summary.avgRecordedCalories) // (1950+1200+2400)/3 = 1850
    }
}
