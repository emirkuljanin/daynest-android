package com.emirkuljanin.daynest

import com.emirkuljanin.daynest.domain.*
import com.emirkuljanin.daynest.capture.RecognitionQueue
import com.emirkuljanin.daynest.capture.interruptibleRead
import com.emirkuljanin.daynest.ui.ScanSession
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

// ADR 0004. Synthetic labels and test barcodes only.
class ScanTest {
    @Test fun exactFirstWithLimitedRetailEquivalents() {
        assertEquals(listOf("012345678905", "0012345678905", "00012345678905"), RetailCode.parse("012345678905")?.keys)
        assertEquals("012345678905", RetailCode.parse("0012345678905")?.keys?.get(1))
        assertEquals("042100005264", RetailCode.parse("04252614", true)?.keys?.get(1))
        assertEquals("96385074", RetailCode.parse("96385074")?.raw)
        // This eight-digit UPC-E representation is also a valid, unrelated EAN-8.
        assertNotNull(RetailCode.parse("04301141"))
        assertFalse("04301141" in requireNotNull(RetailCode.parse("043010000011")).keys)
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

    @Test fun leaveAmbiguousThousandsAndDecimalsForReview() {
        assertTrue(NutritionPanel.parse(listOf("Calories 1,000", "Protein 1.000 g")).empty)
        assertTrue(NutritionPanel.parse(listOf("1.000 kcal")).empty)
        assertEquals(LabelDraft(122.5, 1.2), NutritionPanel.parse(listOf("122,5 kcal", "Protein 1.2 g")))
    }

    @Test fun dismissedAndRepeatedResultsCannotChangeTheDraft() {
        var changes = 0
        val first = ScanSession()
        val pending = { first.accept { changes++ } }
        first.cancel()
        val next = ScanSession()
        pending()
        assertEquals(0, changes)
        next.accept {
            changes++
            next.accept { changes++ }
        }
        next.accept { changes++ }
        assertEquals(1, changes)
    }

    @Test fun cancelledReaderStopsBeforeRetryAndCannotPublish() = runBlocking {
        val queue = RecognitionQueue()
        val started = CompletableDeferred<Unit>()
        val stopped = CountDownLatch(1)
        val release = CountDownLatch(1)
        val order = mutableListOf<String>()
        val first = launch {
            queue.run {
                try {
                    interruptibleRead({ stopped.countDown() }) {
                        started.complete(Unit)
                        check(stopped.await(5, TimeUnit.SECONDS))
                        check(release.await(5, TimeUnit.SECONDS))
                    }
                    order.add("stale")
                } finally {
                    order.add("recycle")
                }
            }
        }
        withTimeout(5_000) { started.await() }
        first.cancel()
        assertEquals(0L, stopped.count)
        val retry = launch(start = CoroutineStart.UNDISPATCHED) { queue.run { order.add("retry") } }
        release.countDown()
        joinAll(first, retry)
        assertEquals(listOf("recycle", "retry"), order)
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
