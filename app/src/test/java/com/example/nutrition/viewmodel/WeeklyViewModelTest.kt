package com.example.nutrition.viewmodel

import androidx.lifecycle.ViewModelStore
import com.example.nutrition.domain.model.BodyRecord
import com.example.nutrition.domain.model.DayRecords
import com.example.nutrition.domain.model.MealRecord
import com.example.nutrition.domain.repository.LocalStorageRepository
import com.example.nutrition.domain.usecase.BackupManagerTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

@OptIn(ExperimentalCoroutinesApi::class)
class WeeklyViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val store = ViewModelStore()
    @After fun cleanUp() { store.clear() }

    @Test
    fun report_observesRecordEdits_andUsesSelectedWeek() = runTest {
        val records = MutableStateFlow<Map<String, DayRecords>>(emptyMap())
        val bodyRecords = MutableStateFlow<List<BodyRecord>>(emptyList())
        val repository = object : LocalStorageRepository by BackupManagerTest.FakeRepository() {
            override fun getAllRecords() = records
            override fun getRecordsByDateRange(startDate: String, endDate: String) =
                records.map { it.filterKeys { k -> k in startDate..endDate } }
            override fun getAllBodyRecords() = bodyRecords
        }
        val viewModel = WeeklyViewModel(repository)
        store.put("weekly", viewModel)
        viewModel.loadData()
        runCurrent()
        assertFalse(viewModel.uiState.value.hasData)
        assertFalse(viewModel.uiState.value.canGoNext)
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        records.value = mapOf(monday.toString() to DayRecords(dateStr = monday.toString(), breakfast = listOf(MealRecord(calories = 500.0))))
        bodyRecords.value = listOf(BodyRecord(dateStr = monday.toString(), weightKg = 68.5))
        runCurrent()
        assertTrue(viewModel.uiState.value.hasData)
        assertFalse(viewModel.uiState.value.canGoNext)
        assertEquals(500, viewModel.uiState.value.caloriePoints.first().calories)
        assertEquals(68.5, viewModel.uiState.value.insights.latestWeightKg!!, 0.01)
        assertEquals(1, viewModel.uiState.value.insights.recordedDaysInWeek)
        assertTrue(viewModel.uiState.value.weekOfYear > 0)
        viewModel.prevWeek()
        runCurrent()
        assertTrue(viewModel.uiState.value.canGoNext)
        assertFalse(viewModel.uiState.value.hasData)
        val previous = monday.minusWeeks(1)
        records.value = records.value + (previous.toString() to DayRecords(dateStr = previous.toString(), breakfast = listOf(MealRecord(calories = 200.0))))
        runCurrent()
        assertEquals(200, viewModel.uiState.value.caloriePoints.first().calories)
        assertEquals(previous.toString().substring(5), viewModel.uiState.value.caloriePoints.first().label)
    }

    @Test
    fun monthCalendar_supportsNavigationAndDateSelection() = runTest {
        val records = MutableStateFlow<Map<String, DayRecords>>(emptyMap())
        val repository = object : LocalStorageRepository by BackupManagerTest.FakeRepository() {
            override fun getAllRecords() = records
            override fun getRecordsByDateRange(startDate: String, endDate: String) =
                records.map { it.filterKeys { k -> k in startDate..endDate } }
        }
        val viewModel = WeeklyViewModel(repository)
        store.put("weeklyMonth", viewModel)
        viewModel.loadData()
        runCurrent()

        val today = LocalDate.now()
        assertNotNull(viewModel.uiState.value.monthCalendar)
        assertFalse(viewModel.uiState.value.canGoNextMonth)
        assertEquals(today.toString(), viewModel.uiState.value.selectedCalendarDate)

        viewModel.prevMonth()
        runCurrent()
        assertTrue(viewModel.uiState.value.canGoNextMonth)
        val prevYm = java.time.YearMonth.from(today).minusMonths(1)
        assertEquals(prevYm.year, viewModel.uiState.value.monthYear)
        assertEquals(prevYm.monthValue, viewModel.uiState.value.monthNumber)

        val customDate = prevYm.atDay(10).toString()
        viewModel.selectCalendarDate(customDate)
        runCurrent()
        assertEquals(customDate, viewModel.uiState.value.selectedCalendarDate)
    }
}
