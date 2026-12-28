package com.emirkuljanin.daynest

import com.emirkuljanin.daynest.data.DiaryStore
import com.emirkuljanin.daynest.domain.*
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoreTest {
    private val monday = LocalDate.of(2026, 6, 8)
    private val tuesday = monday.plusDays(1)
    private val oats = Portion("Rolled oats", Nutrition(150.0, 5.0, 27.0, 3.0))

    private fun open() = DiaryStore(RuntimeEnvironment.getApplication(), Dispatchers.Unconfined)

    @Test fun reopenAndReuseNeverRewritesHistory() = runBlocking {
        open().use { db ->
            val diary = db.load(monday, Change.Log(Slot.BREAKFAST, listOf(oats)))
            val ingredients = diary.entries.map { it.portion }
            db.load(monday, Change.Keep(Meal(0, "Breakfast", ingredients, 2)))
        }
        open().use { db ->
            val meal = db.load(tuesday).meals.single()
            val copied = db.load(tuesday, Change.Log(Slot.LUNCH, meal.portions(0.5)))
            assertEquals(37.5, copied.totals.kcal, 0.0)
            val entry = copied.entries.single()
            db.load(tuesday, Change.Replace(entry.copy(slot = Slot.SNACKS)))
            val after = db.load(tuesday, Change.Forget(meal.id))
            assertTrue(after.meals.isEmpty())
            assertEquals(1, after.entriesFor(Slot.SNACKS).size)
            assertTrue(db.load(tuesday, Change.Remove(entry.id)).entries.isEmpty())
            assertEquals(150.0, db.load(monday).totals.kcal, 0.0)
        }
    }

    @Test fun goalsAndCheckInsStayIndependent() = runBlocking {
        open().use { db ->
            val initial = db.load(monday)
            assertNull(initial.goals.energy)
            assertFalse(initial.goals.support)
            val goals = Goals(1950, 125, 210, 65, 2000, true)
            db.load(monday, Change.SetGoals(goals))
            db.load(monday, Change.CheckIn(Appetite.LOW))
            db.load(monday, Change.Water(250))
            db.load(monday, Change.Log(Slot.DINNER, listOf(Portion("Example", Nutrition(1280.0)))))
            val off = db.load(monday, Change.SetGoals(goals.copy(support = false)))
            assertEquals(670.0, requireNotNull(off.goals.energy) - off.totals.kcal, 0.0)
            assertEquals(Appetite.LOW, off.appetite)
            assertEquals(250, off.water)
            val next = db.load(tuesday, Change.Water(-250))
            assertNull(next.appetite)
            assertEquals(0, next.water)
            assertEquals(goals.copy(support = false), next.goals)
        }
    }
}
