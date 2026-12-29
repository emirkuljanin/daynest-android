package com.emirkuljanin.daynest

import com.emirkuljanin.daynest.domain.*
import org.junit.Assert.*
import org.junit.Test

// ADR 0004. Synthetic labels and test barcodes only.
class ScanTest {
    @Test fun exactFirstWithLimitedRetailEquivalents() {
        assertEquals(listOf("012345678905", "0012345678905", "00012345678905"), RetailCode.parse("012345678905")?.keys)
        assertEquals("012345678905", RetailCode.parse("0012345678905")?.keys?.get(1))
        assertEquals("042100005264", RetailCode.parse("04252614", true)?.keys?.get(1))
        assertEquals("96385074", RetailCode.parse("96385074")?.raw)
        assertNull(RetailCode.parse("012345678901"))
        assertNull(RetailCode.parse("https://invalid.example"))
        assertNull(RetailCode.parse("9876"))
    }

    @Test fun positionsKeepRowsSeparateAndUseKcalInsteadOfKilojoules() {
        val words = listOf(
            LabelWord("47 kcal", 170, 101, 12), LabelWord("196 kJ /", 40, 100, 11),
            LabelWord("Per 100 ml", 30, 50, 12), LabelWord("Protein", 10, 130, 11),
            LabelWord("1,2 g", 145, 129, 12),
        )
        val draft = NutritionPanel.read(words)
        assertEquals(LabelDraft(47.0, 1.2, basis = Basis.ML100), draft)
    }

    @Test fun incompleteColumnsAndUncertainNumbersStayBlank() {
        val ambiguous = listOf("Energy 120 240 kcal", "Fat 4 g 8", "Protein ? 6 g", "Carbs 3 g ?")
        assertTrue(NutritionPanel.parse(ambiguous).empty)
        assertTrue(NutritionPanel.parse(listOf("Calories -10", "Protein 2 mg")).empty)
        assertEquals(122.5, NutritionPanel.parse(listOf("Energy: 513 kJ / 122,5 kcal")).kcal)
    }

    @Test fun doNotInventUnclearOrMissingValues() {
        val labels = listOf("Energy 450 kJ", "Protein 4.2 g 8.4 g", "Fat <1 g", "Carbs 87 mg", "Saturated fat 3 g")
        assertTrue(NutritionPanel.parse(labels).empty)
        assertTrue(NutritionPanel.parse(listOf("Per 100 g    Per serving", "Fat 12 g")).empty)
        assertEquals(LabelDraft(90.0, 3.0, 11.0, 4.0, Basis.SERVING), NutritionPanel.parse(
            listOf("Per serving", "Calories 90", "Protein 3g", "Total carbohydrate 11 g 4%", "Total Fat 4g"),
        ))
        assertNull(NutritionPanel.parse(listOf("Serving size 100 g", "Fat 2g")).basis)
    }
}
