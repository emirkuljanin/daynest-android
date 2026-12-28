package com.emirkuljanin.daynest

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.emirkuljanin.daynest.domain.*
import com.emirkuljanin.daynest.data.CatalogStore
import com.emirkuljanin.daynest.data.DiaryStore
import com.emirkuljanin.daynest.ui.CatalogDialog
import com.emirkuljanin.daynest.ui.CatalogViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.robolectric.RuntimeEnvironment
import com.emirkuljanin.daynest.ui.Daynest
import com.emirkuljanin.daynest.ui.DiaryViewModel
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val PHONE = "en-rUS-w390dp-h850dp-notnight-mdpi"
private const val TABLET = "en-rUS-w1140dp-h820dp-land-notnight-mdpi"

// ADR 0002. Compare synthetic states at a fixed date and locale.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = PHONE)
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val today = LocalDate.of(2026, 6, 8)
    private val oats = Portion("Almond oats", Nutrition(315.0, 11.0, 43.0, 12.0))
    private val content = Diary(
        today, Goals(1950, 125, 210, 65, 2000, true),
        listOf(Entry(1, Slot.BREAKFAST, oats)), listOf(Meal(1, "Slow mornings", listOf(oats), 1)),
        water = 750, recent = listOf(oats),
    )

    private fun show(snapshot: Diary?, scale: Float = 1f) {
        val repository = object : DiaryRepository {
            override suspend fun load(date: LocalDate, change: Change?) =
                snapshot ?: throw StorageFailure(IllegalStateException())
        }
        val model = DiaryViewModel(repository) { today }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                Daynest(model, null) {}
            }
        }
    }

    private fun capture(label: String, dialog: Boolean = false) {
        compose.onNodeWithText(label).assertIsDisplayed()
        val target = if (dialog) compose.onNode(isDialog()) else compose.onRoot()
        target.captureRoboImage(
            roborazziOptions = RoborazziOptions(
                compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.005f),
            ),
        )
    }

    @Test fun emptyPhone() { show(Diary(today)); capture("Set goal") }
    @Test fun phone() { show(content); capture("kcal left") }
    @Test fun error() { show(null); capture("Try again") }
    @Test fun largeText() { show(content, 2f); capture("kcal left") }

    @Test @Config(qualifiers = TABLET)
    fun expanded() { show(content); capture("Food diary") }

    @Test @Config(qualifiers = "en-rUS-w390dp-h850dp-night-mdpi")
    fun darkPhone() { show(content); capture("kcal left") }

    @Test @Config(qualifiers = "en-rUS-w1140dp-h820dp-land-night-mdpi")
    fun darkTabletEmpty() { show(Diary(today)); capture("Food diary") }

    @Test fun meals() {
        show(content)
        compose.onNode(hasText("Meals") and hasClickAction()).performClick()
        capture("Meal library")
    }
    @Test fun diary() {
        show(content)
        compose.onNodeWithText("Diary").performClick()
        capture("Food diary")
    }

    @Test fun goals() {
        show(content)
        compose.onNodeWithText("Goals").performClick()
        capture("Daily goals")
    }

    private fun catalog(populated: Boolean, preview: Boolean = false) {
        val bytes = "code\tproduct_name\tenergy-kcal_100g\n00001343\tRye toast\t243\n"
        DiaryStore(RuntimeEnvironment.getApplication(), Dispatchers.Unconfined).use { db ->
            val store = CatalogStore(db, { bytes.byteInputStream() }, { null }, Dispatchers.Unconfined)
            if (populated) runBlocking {
                store.save(Product("00000042", "Almond oats", "Nest Kitchen", Basis.G100, oats.perServing), false)
            }
            val model = CatalogViewModel(store)
            compose.runOnIdle { model.open(Slot.LUNCH, today) }
            compose.setContent { CatalogDialog(model, null) { _, _ -> } }
            if (preview) compose.runOnIdle { model.preview("fixture") }
            capture(if (preview) "Review import" else "Barcode catalog", dialog = true)
        }
    }

    @Test fun emptyCatalog() = catalog(false)
    @Test fun savedCatalog() = catalog(true)
    @Test fun importPreview() = catalog(true, preview = true)
}
