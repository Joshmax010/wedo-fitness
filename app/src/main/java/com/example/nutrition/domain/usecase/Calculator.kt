package com.example.nutrition.domain.usecase

import com.example.nutrition.domain.model.BodyRecord
import com.example.nutrition.domain.model.DayRecords
import com.example.nutrition.domain.model.MealKey
import com.example.nutrition.domain.model.MealRecord
import com.example.nutrition.domain.model.NutritionTargets
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 营养数据计算 —— 移植自小程序 utils/calc.js
 *
 * 全部纯函数，入参出参为数据类
 * 浮点数规则：热量取整，蛋白质/脂肪/碳水保留 1 位小数
 */
object Calculator {

    // ==================== 结果数据类 ====================

    /** 单餐聚合结果 */
    data class MealAggregate(
        val calories: Int,
        val protein: Double,
        val fat: Double,
        val carbs: Double,
        val count: Int,
        val micronutrients: Map<String, Double>
    )

    /** 全天聚合结果 */
    data class DayAggregate(
        val calories: Int,
        val protein: Double,
        val fat: Double,
        val carbs: Double,
        val micronutrients: Map<String, Double>,
        val meals: Map<MealKey, MealAggregate>
    )

    /** 营养素达标率 */
    data class NutrientRate(
        val name: String,
        val rate: Double
    )

    /** 微量营养素周览表格行 */
    data class MicroTableRow(
        val key: String,
        val name: String,
        val unit: String,
        val dailyAvg: Double,
        val target: Double,
        val rate: Double
    )

    /** 周报摘要 */
    data class WeekSummary(
        val avgCalories: Int,
        val avgProtein: Double,
        val avgFat: Double,
        val avgCarbs: Double,
        val achievementDays: Int,
        val totalGap: Double,
        val nutrientRates: List<NutrientRate>,
        val microTable: List<MicroTableRow>,
        val dailyData: List<DayAggregate>
    )

    /** 周报粘性与趋势洞察（连续记录、环比上周、体重变化、自动成就标签） */
    data class WeeklyInsights(
        val streakDays: Int = 0,
        val recordedDaysInWeek: Int = 0,
        val prevWeekHasData: Boolean = false,
        val achievementDaysDelta: Int? = null,
        val avgCaloriesDelta: Int? = null,
        val latestWeightKg: Double? = null,
        val weightDeltaKg: Double? = null,
        val badgeText: String = "",
        val comparisonText: String? = null
    )

    /** 最近常吃高频食物（快捷填入） */
    data class FrequentFood(
        val name: String,
        val count: Int,
        val sample: MealRecord
    )

    /** 月度日历单日达成状态 */
    enum class DayAttainment { FUTURE, EMPTY, LOGGED_LOW, ACHIEVED, OVER }

    /** 月度日历单日汇总 */
    data class MonthCalendarDay(
        val dateStr: String,
        val dayOfMonth: Int,
        val calories: Int,
        val protein: Double,
        val fat: Double,
        val carbs: Double,
        val mealCount: Int,
        val status: DayAttainment,
        val isToday: Boolean
    )

    /** 月度达标日历汇总 */
    data class MonthCalendarSummary(
        val year: Int,
        val month: Int,
        val leadingEmptyCells: Int,
        val days: List<MonthCalendarDay>,
        val recordedDays: Int,
        val achievedDays: Int,
        val avgRecordedCalories: Int
    )

    // ==================== 计算函数 ====================

    /**
     * 聚合单个餐次的记录，汇总热量与营养素
     * 对应 JS: aggregateMeal(mealRecords)
     */
    fun aggregateMeal(mealRecords: List<MealRecord>): MealAggregate {
        if (mealRecords.isEmpty()) {
            return MealAggregate(0, 0.0, 0.0, 0.0, 0, emptyMap())
        }

        var calories = 0.0
        var protein = 0.0
        var fat = 0.0
        var carbs = 0.0
        val micronutrients = mutableMapOf<String, Double>()

        for (r in mealRecords) {
            if (r.calories.isFinite()) calories += r.calories
            if (r.protein.isFinite()) protein += r.protein
            if (r.fat.isFinite()) fat += r.fat
            if (r.carbs.isFinite()) carbs += r.carbs

            for (mn in r.micronutrients) {
                if (mn.value.isFinite()) {
                    micronutrients[mn.key] = (micronutrients[mn.key] ?: 0.0) + mn.value
                }
            }
        }

        return MealAggregate(
            calories = if (calories.isFinite()) calories.roundToInt() else 0,
            protein = roundOne(protein),
            fat = roundOne(fat),
            carbs = roundOne(carbs),
            count = mealRecords.size,
            micronutrients = micronutrients.mapValues { roundOne(it.value) }
        )
    }

    /**
     * 聚合整天的四餐记录
     * 对应 JS: aggregateDay(dayData)
     */
    fun aggregateDay(dayData: DayRecords): DayAggregate {
        val meals = mutableMapOf<MealKey, MealAggregate>()
        var totalCalories = 0.0
        var totalProtein = 0.0
        var totalFat = 0.0
        var totalCarbs = 0.0
        val totalMicros = mutableMapOf<String, Double>()

        for (mealKey in MealKey.entries) {
            val mealAgg = aggregateMeal(dayData.getMeal(mealKey))
            meals[mealKey] = mealAgg
            totalCalories += mealAgg.calories
            totalProtein += mealAgg.protein
            totalFat += mealAgg.fat
            totalCarbs += mealAgg.carbs

            for ((key, value) in mealAgg.micronutrients) {
                totalMicros[key] = (totalMicros[key] ?: 0.0) + value
            }
        }

        return DayAggregate(
            calories = totalCalories.roundToInt(),
            protein = roundOne(totalProtein),
            fat = roundOne(totalFat),
            carbs = roundOne(totalCarbs),
            micronutrients = totalMicros.mapValues { roundOne(it.value) },
            meals = meals
        )
    }

    /**
     * 计算缺口（正=超量，负=缺口）
     * 对应 JS: calcGap(consumed, target)
     */
    fun calcGap(consumed: Double, target: Double): Double {
        if (!consumed.isFinite() || !target.isFinite()) return 0.0
        return roundOne(consumed - target)
    }

    /**
     * 计算达标率（百分比）
     * 对应 JS: calcAchievementRate(consumed, target)
     */
    fun calcAchievementRate(consumed: Double, target: Double): Double {
        if (!target.isFinite() || target <= 0.0 || !consumed.isFinite()) return 0.0
        return roundOne(consumed / target * 100.0)
    }

    /**
     * 聚合一周数据（7 天）
     * 对应 JS: aggregateWeek(allRecords, weekDates)
     */
    fun aggregateWeek(
        allRecords: Map<String, DayRecords>,
        weekDates: List<String>
    ): List<DayAggregate> {
        return weekDates.map { dateStr ->
            val dayData = allRecords[dateStr]
                ?: DayRecords(dateStr = dateStr)
            val agg = aggregateDay(dayData)
            agg
        }
    }

    /**
     * 生成周报摘要
     * 对应 JS: calcWeekSummary(allRecords, weekDates, targets)
     */
    fun calcWeekSummary(
        allRecords: Map<String, DayRecords>,
        weekDates: List<String>,
        targets: NutritionTargets
    ): WeekSummary {
        val dailyData = aggregateWeek(allRecords, weekDates)

        // 总量
        val totalCalories = dailyData.sumOf { it.calories }
        val totalProtein = dailyData.sumOf { it.protein }
        val totalFat = dailyData.sumOf { it.fat }
        val totalCarbs = dailyData.sumOf { it.carbs }

        // 日均
        val avgCalories = (totalCalories / 7.0).roundToInt()
        val avgProtein = roundOne(totalProtein / 7.0)
        val avgFat = roundOne(totalFat / 7.0)
        val avgCarbs = roundOne(totalCarbs / 7.0)

        // 微量营养素日均
        val totalMicros = mutableMapOf<String, Double>()
        for (day in dailyData) {
            for ((key, value) in day.micronutrients) {
                totalMicros[key] = (totalMicros[key] ?: 0.0) + value
            }
        }

        // 达标天数（热量在目标 ±10% 内算达标）
        var achievementDays = 0
        var totalGap = 0.0
        for (day in dailyData) {
            val rate = calcAchievementRate(day.calories.toDouble(), targets.calories)
            if (rate in 90.0..110.0) {
                achievementDays++
            }
            totalGap += calcGap(day.calories.toDouble(), targets.calories)
        }

        // 各营养素达标率
        val nutrientRates = listOf(
            NutrientRate("热量", calcAchievementRate(avgCalories.toDouble(), targets.calories)),
            NutrientRate("蛋白质", calcAchievementRate(avgProtein, targets.protein)),
            NutrientRate("脂肪", calcAchievementRate(avgFat, targets.fat)),
            NutrientRate("碳水", calcAchievementRate(avgCarbs, targets.carbs))
        )

        // 微量营养素周览表格
        val microTable = targets.micronutrients.map { mn ->
            val avgValue = roundOne((totalMicros[mn.key] ?: 0.0) / 7.0)
            MicroTableRow(
                key = mn.key,
                name = mn.name,
                unit = mn.unit,
                dailyAvg = avgValue,
                target = mn.target,
                rate = calcAchievementRate(avgValue, mn.target)
            )
        }

        return WeekSummary(
            avgCalories = avgCalories,
            avgProtein = avgProtein,
            avgFat = avgFat,
            avgCarbs = avgCarbs,
            achievementDays = achievementDays,
            totalGap = roundOne(totalGap),
            nutrientRates = nutrientRates,
            microTable = microTable,
            dailyData = dailyData
        )
    }

    /**
     * 计算截至 anchorDate（不超过 today）的连续记录天数。
     * 若当天尚无记录但昨天有记录，则从昨天起算，避免当日首餐录入前中断连续感。
     */
    fun calcStreakDays(
        allRecords: Map<String, DayRecords>,
        anchorDate: LocalDate,
        today: LocalDate = LocalDate.now()
    ): Int {
        fun hasCalories(date: LocalDate): Boolean {
            val day = allRecords[DateUtils.formatDate(date)] ?: return false
            return aggregateDay(day).calories > 0
        }

        var cursor = minOf(anchorDate, today)
        if (cursor == today && !hasCalories(cursor)) {
            cursor = cursor.minusDays(1)
        }

        var streak = 0
        while (streak < 366 && hasCalories(cursor)) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /**
     * 计算周报粘性与趋势洞察（纯函数）
     */
    fun calcWeeklyInsights(
        weekSummary: WeekSummary,
        prevWeekSummary: WeekSummary?,
        allRecords: Map<String, DayRecords>,
        weekDates: List<String>,
        bodyRecords: List<BodyRecord>,
        today: LocalDate = LocalDate.now()
    ): WeeklyInsights {
        val recordedDaysInWeek = weekSummary.dailyData.count { it.calories > 0 }
        val weekEnd = weekDates.lastOrNull()?.let { DateUtils.parseDate(it) } ?: today
        val streakDays = calcStreakDays(allRecords, weekEnd, today)

        val prevHasData = prevWeekSummary != null &&
            (prevWeekSummary.avgCalories > 0 || prevWeekSummary.dailyData.any { it.calories > 0 })
        val achievementDaysDelta = if (prevHasData) {
            weekSummary.achievementDays - prevWeekSummary!!.achievementDays
        } else {
            null
        }
        val avgCaloriesDelta = if (prevHasData) {
            weekSummary.avgCalories - prevWeekSummary!!.avgCalories
        } else {
            null
        }

        val sortedBody = bodyRecords.sortedBy { it.dateStr }
        val weekStartStr = weekDates.firstOrNull()
        val weekEndStr = weekDates.lastOrNull()
        val inWeekBody = if (weekStartStr != null && weekEndStr != null) {
            sortedBody.filter { it.dateStr in weekStartStr..weekEndStr }
        } else {
            emptyList()
        }
        val latestInWeek = inWeekBody.lastOrNull()
        val baseline = when {
            inWeekBody.size >= 2 -> inWeekBody.first()
            weekStartStr != null -> sortedBody.lastOrNull { it.dateStr < weekStartStr }
            else -> null
        }
        val latestWeightKg = latestInWeek?.weightKg?.takeIf { it.isFinite() }?.let { roundOne(it) }
        val weightDeltaKg = if (
            latestInWeek != null &&
            baseline != null &&
            latestInWeek.weightKg.isFinite() &&
            baseline.weightKg.isFinite()
        ) {
            roundOne(latestInWeek.weightKg - baseline.weightKg)
        } else {
            null
        }

        val proteinRate = weekSummary.nutrientRates.find { it.name == "蛋白质" }?.rate ?: 0.0
        val badgeText = when {
            weekSummary.achievementDays >= 7 -> "全勤自律 · 7天全达标"
            weekSummary.achievementDays >= 5 && proteinRate >= 95.0 -> "控卡稳健 · 蛋白充沛"
            weekSummary.achievementDays >= 5 -> "节奏稳健 · 高效控卡"
            streakDays >= 14 -> "长期主义 · 连续打卡"
            recordedDaysInWeek >= 7 -> "每日坚持 · 完整记录"
            recordedDaysInWeek >= 4 -> "稳步记录 · 持续进阶"
            else -> "坚持记录 · 每一餐都算数"
        }

        val comparisonText = when {
            achievementDaysDelta != null && achievementDaysDelta > 0 ->
                "较上周多达标 $achievementDaysDelta 天"
            achievementDaysDelta != null && achievementDaysDelta < 0 ->
                "较上周少达标 ${-achievementDaysDelta} 天"
            avgCaloriesDelta != null && avgCaloriesDelta != 0 -> {
                val sign = if (avgCaloriesDelta > 0) "+" else "−"
                "日均热量较上周 $sign${abs(avgCaloriesDelta)} kcal"
            }
            else -> null
        }

        return WeeklyInsights(
            streakDays = streakDays,
            recordedDaysInWeek = recordedDaysInWeek,
            prevWeekHasData = prevHasData,
            achievementDaysDelta = achievementDaysDelta,
            avgCaloriesDelta = avgCaloriesDelta,
            latestWeightKg = latestWeightKg,
            weightDeltaKg = weightDeltaKg,
            badgeText = badgeText,
            comparisonText = comparisonText
        )
    }

    /**
     * 统计近期高频食物（按出现次数降序，次序相同则按最近记录时间降序）
     */
    fun calcFrequentFoods(
        records: Map<String, DayRecords>,
        limit: Int = 5
    ): List<FrequentFood> {
        data class Acc(
            var count: Int,
            val sample: MealRecord,
            val latestDate: String,
            val latestCreatedAt: String
        )

        val buckets = mutableMapOf<String, Acc>()
        for ((dateStr, day) in records.entries.sortedByDescending { it.key }) {
            val allMeals = MealKey.entries.flatMap { day.getMeal(it) }
                .sortedByDescending { it.createdAt }
            for (item in allMeals) {
                val trimmed = item.name.trim()
                if (trimmed.isEmpty() || !item.calories.isFinite() || item.calories <= 0.0) continue
                val key = trimmed.lowercase(Locale.ROOT)
                val existing = buckets[key]
                if (existing == null) {
                    buckets[key] = Acc(
                        count = 1,
                        sample = item.copy(name = trimmed),
                        latestDate = dateStr,
                        latestCreatedAt = item.createdAt
                    )
                } else {
                    existing.count += 1
                }
            }
        }

        return buckets.values
            .sortedWith(
                compareByDescending<Acc> { it.count }
                    .thenByDescending { it.latestDate }
                    .thenByDescending { it.latestCreatedAt }
            )
            .take(limit.coerceAtLeast(0))
            .map { FrequentFood(name = it.sample.name, count = it.count, sample = it.sample) }
    }

    /**
     * 计算指定年月的达标绿点日历（周一为首列）
     */
    fun calcMonthCalendar(
        year: Int,
        month: Int,
        allRecords: Map<String, DayRecords>,
        targets: NutritionTargets,
        today: LocalDate = LocalDate.now()
    ): MonthCalendarSummary {
        val firstDay = LocalDate.of(year, month, 1)
        val leadingEmptyCells = firstDay.dayOfWeek.value - 1
        val daysInMonth = firstDay.lengthOfMonth()

        val days = (1..daysInMonth).map { dayOfMonth ->
            val date = LocalDate.of(year, month, dayOfMonth)
            val dateStr = DateUtils.formatDate(date)
            val isToday = date == today
            if (date.isAfter(today)) {
                MonthCalendarDay(
                    dateStr = dateStr,
                    dayOfMonth = dayOfMonth,
                    calories = 0,
                    protein = 0.0,
                    fat = 0.0,
                    carbs = 0.0,
                    mealCount = 0,
                    status = DayAttainment.FUTURE,
                    isToday = false
                )
            } else {
                val dayData = allRecords[dateStr]
                if (dayData == null) {
                    MonthCalendarDay(
                        dateStr = dateStr,
                        dayOfMonth = dayOfMonth,
                        calories = 0,
                        protein = 0.0,
                        fat = 0.0,
                        carbs = 0.0,
                        mealCount = 0,
                        status = DayAttainment.EMPTY,
                        isToday = isToday
                    )
                } else {
                    val agg = aggregateDay(dayData)
                    val mealCount = MealKey.entries.sumOf { dayData.getMeal(it).size }
                    val status = when {
                        agg.calories <= 0 -> DayAttainment.EMPTY
                        else -> {
                            val rate = calcAchievementRate(agg.calories.toDouble(), targets.calories)
                            when {
                                rate in 90.0..110.0 -> DayAttainment.ACHIEVED
                                rate > 110.0 -> DayAttainment.OVER
                                else -> DayAttainment.LOGGED_LOW
                            }
                        }
                    }
                    MonthCalendarDay(
                        dateStr = dateStr,
                        dayOfMonth = dayOfMonth,
                        calories = agg.calories,
                        protein = agg.protein,
                        fat = agg.fat,
                        carbs = agg.carbs,
                        mealCount = mealCount,
                        status = status,
                        isToday = isToday
                    )
                }
            }
        }

        val recordedDays = days.count { it.calories > 0 }
        val achievedDays = days.count { it.status == DayAttainment.ACHIEVED }
        val avgRecordedCalories = if (recordedDays > 0) {
            (days.sumOf { it.calories }.toDouble() / recordedDays).roundToInt()
        } else {
            0
        }

        return MonthCalendarSummary(
            year = year,
            month = month,
            leadingEmptyCells = leadingEmptyCells,
            days = days,
            recordedDays = recordedDays,
            achievedDays = achievedDays,
            avgRecordedCalories = avgRecordedCalories
        )
    }

    /**
     * 生成周报摘要文本（用于复制到剪贴板）
     * 对应 JS: generateWeekReportText(summary, weekRange)
     */
    fun generateWeekReportText(
        summary: WeekSummary,
        weekRange: String,
        includeMicros: Boolean = true
    ): String {
        val sb = StringBuilder()
        sb.appendLine("【营养周报 $weekRange】")
        sb.appendLine()
        sb.appendLine("本周平均热量：${summary.avgCalories} kcal")
        sb.appendLine("本周平均蛋白质：${summary.avgProtein} g")
        sb.appendLine("本周平均脂肪：${summary.avgFat} g")
        sb.appendLine("本周平均碳水：${summary.avgCarbs} g")
        sb.appendLine("热量达标天数：${summary.achievementDays}/7 天")
        sb.appendLine("热量缺口总量：${summary.totalGap} kcal")
        sb.appendLine()
        sb.appendLine("各营养素达标率：")
        for (nr in summary.nutrientRates) {
            sb.appendLine("  ${nr.name}：${nr.rate}%")
        }
        if (includeMicros && summary.microTable.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("微量营养素日均摄入：")
            for (mt in summary.microTable) {
                sb.appendLine("  ${mt.name}：${mt.dailyAvg}${mt.unit} / 目标 ${mt.target}${mt.unit}（${mt.rate}%）")
            }
        }
        sb.appendLine()
        sb.append("—— 由营养记录生成")
        return sb.toString()
    }

    // ==================== 内部工具 ====================

    /** 四舍五入到 1 位小数 */
    private fun roundOne(value: Double): Double {
        if (!value.isFinite()) return 0.0
        return (value * 10).roundToInt() / 10.0
    }
}
