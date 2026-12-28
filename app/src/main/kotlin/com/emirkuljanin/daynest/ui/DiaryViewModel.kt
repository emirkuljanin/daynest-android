package com.emirkuljanin.daynest.ui

import com.emirkuljanin.daynest.domain.StorageFailure
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emirkuljanin.daynest.domain.Change
import com.emirkuljanin.daynest.domain.Diary
import com.emirkuljanin.daynest.domain.DiaryRepository
import com.emirkuljanin.daynest.domain.Entry
import com.emirkuljanin.daynest.domain.Meal
import com.emirkuljanin.daynest.domain.Portion
import com.emirkuljanin.daynest.domain.Slot
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal sealed interface Overlay {
    data object Privacy : Overlay
    data object Dates : Overlay
    data object CheckIn : Overlay
    data class Add(val slot: Slot, val original: Entry? = null, val recent: Portion? = null) : Overlay
    data class SaveMeal(val slot: Slot) : Overlay
    data class Reuse(val meal: Meal, val slot: Slot) : Overlay
}

internal data class ScreenState(
    val today: LocalDate,
    val diary: Diary? = null,
    val error: Boolean = false,
    val busy: Boolean = true,
)

internal class DiaryViewModel(
    private val repository: DiaryRepository,
    private val currentDate: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {
    val editor = mutableStateOf<Overlay?>(null)
    var editingDate: LocalDate? = null
    private val mutable = MutableStateFlow(ScreenState(currentDate()))
    val state = mutable.asStateFlow()
    private val mutex = Mutex()
    private var failedDate: LocalDate? = null

    init { select(mutable.value.today) }

    fun refreshToday() {
        val previous = mutable.value
        val now = currentDate()
        if (previous.today != now) {
            mutable.value = previous.copy(today = now)
            if (previous.diary?.date == previous.today) select(now)
        }
    }

    fun select(date: LocalDate) = load(date, null)

    fun save(date: LocalDate, change: Change) = load(date, change)

    fun retry() = select(failedDate ?: mutable.value.today)

    fun clearError() {
        mutable.value = mutable.value.copy(error = false)
    }

    private fun load(date: LocalDate, change: Change?) {
        viewModelScope.launch {
            mutex.withLock {
                mutable.value = mutable.value.copy(busy = true, error = false)
                try {
                    val diary = repository.load(date, change)
                    mutable.value = ScreenState(currentDate(), diary, busy = false)
                } catch (_: StorageFailure) {
                    failedDate = date
                    mutable.value = mutable.value.copy(busy = false, error = true)
                }
            }
        }
    }
}

internal fun defaultSlot(hour: Int = LocalTime.now().hour) = when (hour) {
    in 5..10 -> Slot.BREAKFAST
    in 11..14 -> Slot.LUNCH
    in 17..21 -> Slot.DINNER
    else -> Slot.SNACKS
}
