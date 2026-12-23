package com.example.nutrition.domain.model

import kotlinx.serialization.Serializable
import java.time.Instant
import java.util.UUID
import kotlin.math.roundToInt

/**
 * 组合餐 / 套餐 —— 一键将多条常见搭配同时录入当前餐次
 */
@Serializable
data class MealCombo(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val items: List<MealRecord>,
    val createdAt: String = Instant.now().toString()
) {
    val totalCalories: Int
        get() = items.sumOf { if (it.calories.isFinite()) it.calories else 0.0 }.roundToInt()
}
