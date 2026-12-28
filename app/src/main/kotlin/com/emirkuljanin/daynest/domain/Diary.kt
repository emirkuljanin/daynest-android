package com.emirkuljanin.daynest.domain

import java.time.LocalDate

enum class Slot { BREAKFAST, LUNCH, DINNER, SNACKS }
enum class Appetite { LOW, USUAL, HIGH }

data class Goals(
    val energy: Int? = null,
    val protein: Int? = null,
    val carbs: Int? = null,
    val fat: Int? = null,
    val water: Int? = null,
    val support: Boolean = false,
)

data class Nutrition(
    val kcal: Double,
    val protein: Double? = null,
    val carbs: Double? = null,
    val fat: Double? = null,
) {
    operator fun times(quantity: Double) =
        Nutrition(kcal * quantity, protein?.times(quantity), carbs?.times(quantity), fat?.times(quantity))

    operator fun plus(other: Nutrition) = Nutrition(
        kcal + other.kcal,
        protein.combine(other.protein),
        carbs.combine(other.carbs),
        fat.combine(other.fat),
    )

    private fun Double?.combine(second: Double?) = if (this == null || second == null) null else this + second
}

data class Portion(val name: String, val perServing: Nutrition, val quantity: Double = 1.0) {
    init {
        require(name.isNotBlank() && quantity.isFinite() && quantity > 0)
    }

    val totals get() = perServing * quantity
}

fun List<Portion>.total() = fold(Nutrition(0.0, 0.0, 0.0, 0.0)) { sum, portion -> sum + portion.totals }

data class Entry(val id: Long, val slot: Slot, val portion: Portion)

data class Meal(val id: Long, val name: String, val ingredients: List<Portion>, val yield: Int) {
    init {
        require(yield > 0 && ingredients.isNotEmpty())
    }

    fun portions(servings: Double) = ingredients.map { it.copy(quantity = it.quantity * servings / yield) }
}

data class Diary(
    val date: LocalDate,
    val goals: Goals = Goals(),
    val entries: List<Entry> = emptyList(),
    val meals: List<Meal> = emptyList(),
    val water: Int = 0,
    val appetite: Appetite? = null,
    val recent: List<Portion> = emptyList(),
) {
    val totals = entries.map { it.portion }.total()
    fun entriesFor(slot: Slot) = entries.filter { it.slot == slot }
}

sealed interface Change {
    data class Log(val slot: Slot, val portions: List<Portion>) : Change
    data class Replace(val entry: Entry) : Change
    data class Remove(val id: Long) : Change
    data class Keep(val meal: Meal) : Change
    data class Forget(val id: Long) : Change
    data class SetGoals(val values: Goals) : Change
    data class Water(val delta: Int) : Change
    data class CheckIn(val appetite: Appetite?) : Change
}

class StorageFailure(cause: Throwable) : RuntimeException(cause)

interface DiaryRepository {
    suspend fun load(date: LocalDate, change: Change? = null): Diary
}
