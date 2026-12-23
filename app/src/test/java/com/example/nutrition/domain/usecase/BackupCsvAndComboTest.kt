package com.example.nutrition.domain.usecase

import com.example.nutrition.data.local.InMemoryMealComboStore
import com.example.nutrition.data.local.MealComboCodec
import com.example.nutrition.domain.model.DayRecords
import com.example.nutrition.domain.model.MealMicro
import com.example.nutrition.domain.model.MealRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCsvAndComboTest {

    @Test
    fun generateCsv_includesUtf8Bom_escapesFields_andOrdersByDateAndMeal() {
        val records = mapOf(
            "2026-12-23" to DayRecords(
                dateStr = "2026-12-23",
                dinner = listOf(MealRecord(name = "煎蛋, \"半熟\"", calories = 160.0, protein = 12.0, fat = 11.0, carbs = 1.0, weightGrams = 100.0))
            ),
            "2026-12-22" to DayRecords(
                dateStr = "2026-12-22",
                breakfast = listOf(
                    MealRecord(
                        name = "牛奶",
                        calories = 54.0,
                        protein = 3.0,
                        fat = 3.2,
                        carbs = 4.7,
                        weightGrams = 100.0,
                        micronutrients = listOf(MealMicro("calcium", 104.0))
                    )
                )
            )
        )

        val csv = BackupManager.generateCsv(records)
        assertTrue(csv.startsWith("\uFEFF日期,餐次,食物名称,克重(g),热量(kcal),蛋白质(g),脂肪(g),碳水(g),微量营养素"))
        val lines = csv.trimEnd().lines()
        assertEquals(3, lines.size)
        assertTrue(lines[1].startsWith("2026-12-22,早餐,牛奶,100,54,3,3.2,4.7,"))
        assertTrue(lines[2].contains("\"煎蛋, \"\"半熟\"\"\""))
    }

    @Test
    fun mealComboCodec_andStore_roundTripProperly() {
        val store = InMemoryMealComboStore()
        val saved = store.saveCombo(
            "  增肌早餐  ",
            listOf(
                MealRecord(name = "燕麦", calories = 190.0),
                MealRecord(name = "牛奶", calories = 120.0)
            )
        )
        assertEquals("增肌早餐", saved.name)
        assertEquals(310, saved.totalCalories)

        val encoded = MealComboCodec.encode(store.combos.value)
        val decoded = MealComboCodec.decode(encoded)
        assertEquals(1, decoded.size)
        assertEquals(310, decoded.single().totalCalories)
        assertEquals(listOf("燕麦", "牛奶"), decoded.single().items.map { it.name })

        // Saving same name replaces previous entry
        store.saveCombo("增肌早餐", listOf(MealRecord(name = "全麦面包", calories = 240.0)))
        assertEquals(1, store.combos.value.size)
        assertEquals(240, store.combos.value.single().totalCalories)

        store.deleteCombo(store.combos.value.single().id)
        assertTrue(store.combos.value.isEmpty())
        assertTrue(MealComboCodec.decode("invalid-json").isEmpty())
    }
}
