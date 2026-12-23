package com.example.nutrition.domain.usecase

import com.example.nutrition.domain.constants.NutrientConstants
import com.example.nutrition.domain.model.BodyRecord
import com.example.nutrition.domain.model.DayRecords
import com.example.nutrition.domain.model.MealRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeeklyInsightsTest {

    private fun day(date: LocalDate, cal: Double, protein: Double = 100.0): Pair<String, DayRecords> {
        val dateStr = DateUtils.formatDate(date)
        return dateStr to DayRecords(
            dateStr = dateStr,
            lunch = listOf(MealRecord(calories = cal, protein = protein))
        )
    }

    @Test
    fun streak_countsConsecutiveDaysEndingToday() {
        val today = LocalDate.of(2026, 12, 23)
        val records = mapOf(
            day(today, 1800.0),
            day(today.minusDays(1), 1900.0),
            day(today.minusDays(2), 1750.0),
            day(today.minusDays(4), 1850.0) // gap at -3
        )
        assertEquals(3, Calculator.calcStreakDays(records, today, today))
    }

    @Test
    fun streak_startsFromYesterdayWhenTodayHasNoRecords() {
        val today = LocalDate.of(2026, 12, 23)
        val records = mapOf(
            day(today.minusDays(1), 1900.0),
            day(today.minusDays(2), 1850.0)
        )
        assertEquals(2, Calculator.calcStreakDays(records, today, today))
    }

    @Test
    fun streak_returnsZeroWhenNoRecords() {
        val today = LocalDate.of(2026, 12, 23)
        assertEquals(0, Calculator.calcStreakDays(emptyMap(), today, today))
    }

    @Test
    fun weeklyInsights_computesComparisonWeightAndBadge() {
        val targets = NutrientConstants.getDefaultTargets().copy(calories = 2000.0, protein = 120.0)
        val monday = LocalDate.of(2026, 12, 14)
        val weekDates = DateUtils.getWeekDates(monday)
        val prevWeekDates = DateUtils.getWeekDates(monday.minusWeeks(1))

        val records = mutableMapOf<String, DayRecords>()
        // 本周 5 天达标且高蛋白
        listOf(1900.0, 2000.0, 1950.0, 2050.0, 1980.0, 1500.0, 1600.0).forEachIndexed { idx, cal ->
            val (k, v) = day(monday.plusDays(idx.toLong()), cal, protein = 125.0)
            records[k] = v
        }
        // 上周 2 天达标
        listOf(1950.0, 2020.0, 1400.0, 1400.0, 1400.0, 1400.0, 1400.0).forEachIndexed { idx, cal ->
            val (k, v) = day(monday.minusWeeks(1).plusDays(idx.toLong()), cal, protein = 90.0)
            records[k] = v
        }

        val weekSummary = Calculator.calcWeekSummary(records, weekDates, targets)
        val prevSummary = Calculator.calcWeekSummary(records, prevWeekDates, targets)
        val bodyRecords = listOf(
            BodyRecord(dateStr = DateUtils.formatDate(monday), weightKg = 69.0),
            BodyRecord(dateStr = DateUtils.formatDate(monday.plusDays(5)), weightKg = 68.4)
        )

        val insights = Calculator.calcWeeklyInsights(
            weekSummary = weekSummary,
            prevWeekSummary = prevSummary,
            allRecords = records,
            weekDates = weekDates,
            bodyRecords = bodyRecords,
            today = monday.plusDays(6)
        )

        assertTrue(insights.prevWeekHasData)
        assertEquals(14, insights.streakDays)
        assertEquals(7, insights.recordedDaysInWeek)
        assertEquals(3, insights.achievementDaysDelta)
        assertEquals(68.4, insights.latestWeightKg!!, 0.01)
        assertEquals(-0.6, insights.weightDeltaKg!!, 0.01)
        assertEquals("控卡稳健 · 蛋白充沛", insights.badgeText)
        assertEquals("较上周多达标 3 天", insights.comparisonText)
    }

    @Test
    fun weeklyInsights_usesPriorWeekWeightBaselineWhenSingleRecordInWeek() {
        val targets = NutrientConstants.getDefaultTargets().copy(calories = 2000.0)
        val monday = LocalDate.of(2026, 12, 14)
        val weekDates = DateUtils.getWeekDates(monday)
        val records = mapOf(day(monday, 2000.0))
        val weekSummary = Calculator.calcWeekSummary(records, weekDates, targets)
        val bodyRecords = listOf(
            BodyRecord(dateStr = DateUtils.formatDate(monday.minusDays(3)), weightKg = 70.2),
            BodyRecord(dateStr = DateUtils.formatDate(monday.plusDays(2)), weightKg = 69.7)
        )

        val insights = Calculator.calcWeeklyInsights(
            weekSummary = weekSummary,
            prevWeekSummary = null,
            allRecords = records,
            weekDates = weekDates,
            bodyRecords = bodyRecords,
            today = monday.plusDays(2)
        )

        assertFalse(insights.prevWeekHasData)
        assertNull(insights.achievementDaysDelta)
        assertNull(insights.comparisonText)
        assertEquals(69.7, insights.latestWeightKg!!, 0.01)
        assertEquals(-0.5, insights.weightDeltaKg!!, 0.01)
    }

    @Test
    fun weeklyInsights_calorieDeltaUsedWhenAchievementDaysEqual() {
        val targets = NutrientConstants.getDefaultTargets().copy(calories = 2000.0)
        val monday = LocalDate.of(2026, 12, 14)
        val weekDates = DateUtils.getWeekDates(monday)
        val prevWeekDates = DateUtils.getWeekDates(monday.minusWeeks(1))
        val records = mapOf(
            day(monday, 1050.0),
            day(monday.minusWeeks(1), 1750.0)
        )

        val weekSummary = Calculator.calcWeekSummary(records, weekDates, targets)
        val prevSummary = Calculator.calcWeekSummary(records, prevWeekDates, targets)
        val insights = Calculator.calcWeeklyInsights(
            weekSummary = weekSummary,
            prevWeekSummary = prevSummary,
            allRecords = records,
            weekDates = weekDates,
            bodyRecords = emptyList(),
            today = monday
        )

        assertEquals(0, insights.achievementDaysDelta)
        assertEquals(-100, insights.avgCaloriesDelta)
        assertEquals("日均热量较上周 −100 kcal", insights.comparisonText)
    }
}
