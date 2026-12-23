package com.example.nutrition.data.local

import android.content.Context
import androidx.core.content.edit
import com.example.nutrition.domain.model.MealCombo
import com.example.nutrition.domain.model.MealRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.util.UUID

interface MealComboRepository {
    val combos: StateFlow<List<MealCombo>>
    fun saveCombo(name: String, items: List<MealRecord>): MealCombo
    fun deleteCombo(id: String)
}

object MealComboCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(combos: List<MealCombo>): String = json.encodeToString(combos)

    fun decode(raw: String?): List<MealCombo> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString<List<MealCombo>>(raw)
                .filter { it.name.isNotBlank() && it.items.isNotEmpty() }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

class SharedPrefsMealComboStore(context: Context) : MealComboRepository {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _combos = MutableStateFlow(MealComboCodec.decode(prefs.getString(KEY_COMBOS, null)))
    override val combos: StateFlow<List<MealCombo>> = _combos.asStateFlow()

    override fun saveCombo(name: String, items: List<MealRecord>): MealCombo {
        val cleanName = name.trim()
        val combo = MealCombo(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            items = items,
            createdAt = Instant.now().toString()
        )
        val updated = listOf(combo) + _combos.value.filterNot { it.name.equals(cleanName, ignoreCase = true) }
        prefs.edit { putString(KEY_COMBOS, MealComboCodec.encode(updated)) }
        _combos.value = updated
        return combo
    }

    override fun deleteCombo(id: String) {
        val updated = _combos.value.filterNot { it.id == id }
        prefs.edit { putString(KEY_COMBOS, MealComboCodec.encode(updated)) }
        _combos.value = updated
    }

    companion object {
        private const val PREFS_NAME = "meal_combos"
        private const val KEY_COMBOS = "combo_list_json"
    }
}

class InMemoryMealComboStore(initial: List<MealCombo> = emptyList()) : MealComboRepository {
    private val _combos = MutableStateFlow(initial)
    override val combos: StateFlow<List<MealCombo>> = _combos.asStateFlow()

    override fun saveCombo(name: String, items: List<MealRecord>): MealCombo {
        val cleanName = name.trim()
        val combo = MealCombo(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            items = items,
            createdAt = Instant.now().toString()
        )
        _combos.value = listOf(combo) + _combos.value.filterNot { it.name.equals(cleanName, ignoreCase = true) }
        return combo
    }

    override fun deleteCombo(id: String) {
        _combos.value = _combos.value.filterNot { it.id == id }
    }
}
