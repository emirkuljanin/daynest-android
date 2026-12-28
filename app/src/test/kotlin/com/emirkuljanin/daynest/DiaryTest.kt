package com.emirkuljanin.daynest

import androidx.compose.ui.unit.dp
import com.emirkuljanin.daynest.domain.Meal
import com.emirkuljanin.daynest.domain.Nutrition
import com.emirkuljanin.daynest.domain.Portion
import com.emirkuljanin.daynest.domain.total
import com.emirkuljanin.daynest.ui.Hinge
import com.emirkuljanin.daynest.ui.Panes
import com.emirkuljanin.daynest.ui.amount
import com.emirkuljanin.daynest.ui.panes
import org.junit.Assert.*
import org.junit.Test

class DiaryTest {
    @Test fun fractionalServingsKeepPrecisionAndUnknownNutrients() {
        val foods = listOf(
            Portion("Oats", Nutrition(150.0, 5.0), 1.0),
            Portion("Yogurt", Nutrition(100.0, 17.0, 6.0, 0.0), 1.0),
        )
        val recipe = Meal(1, "Breakfast", foods, 2)
        val half = recipe.portions(0.5).total()
        assertEquals(62.5, half.kcal, 0.0)
        assertEquals(5.5, half.protein)
        assertNull(half.fat)
        assertNull(half.carbs)
        assertEquals(250.0, foods.total().kcal, 0.0)
    }

    @Test fun entryAcceptsCommaAndRejectsInvalidValues() {
        assertEquals(1.25, "1,25".amount())
        assertEquals(0.0, "0".amount())
        listOf("NaN", "1.2,3", "-1", "1E5", "1/2", "", "Infinity").forEach { assertNull(it.amount()) }
    }

    @Test fun onePaneOnPhonesAndTwoOnTablets() {
        assertEquals(Panes(360.dp, 0.dp), panes(360.dp, 760.dp, null, 3f))
        assertEquals(Panes(600.dp, 600.dp), panes(1200.dp, 800.dp, null, 2f))
    }

    @Test fun splitAtActualHingeAndExcludeOccludedPixels() {
        assertEquals(Panes(370.dp, 410.dp), panes(800.dp, 900.dp, Hinge(true, 740, 780), 2f))
        assertEquals(Panes(320.dp, 360.dp), panes(600.dp, 700.dp, Hinge(false, 960, 1020), 3f))
        assertEquals(Panes(440.dp, 0.dp, true), panes(640.dp, 720.dp, Hinge(true, 380, 400), 2f))
    }
}
