package com.emirkuljanin.daynest

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotSelected
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS-w390dp-h850dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun awaitText(label: String) {
        compose.waitUntil(timeoutMillis = 12_000) {
            compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun editGoalThenNavigateToDiaryAndLibrary() {
        awaitText("Set goal")
        compose.onNodeWithText("Set goal").performClick()
        compose.onNodeWithText("Calories (kcal)").performTextInput("1950")
        compose.onNodeWithText("Save goals").performScrollTo().performClick()
        awaitText("kcal left")
        compose.onNodeWithText("kcal left").assertIsDisplayed()
        compose.onNodeWithText("View diary").performScrollTo().performClick()
        compose.onNodeWithText("Food diary").assertIsDisplayed()
        compose.onNodeWithText("Meals").performClick()
        compose.onNodeWithText("Meal library").assertIsDisplayed()
        compose.onNodeWithText("Go to diary").performScrollTo().performClick()
        compose.onNodeWithText("Food diary").assertIsDisplayed()
    }

    @Test fun returningFromScannerKeepsManualEntryAvailable() {
        awaitText("Set goal")
        compose.onNode(hasText("Meals") and hasClickAction()).performClick()
        compose.onNodeWithText("Barcode catalog").performClick()
        awaitText("Start with a barcode")
        compose.onNodeWithText("Scan barcode").performClick()
        compose.onNodeWithText("Use camera").assertIsDisplayed()
        compose.onNodeWithText("Return to manual entry").performClick()
        compose.onNodeWithText("New product").performClick()
        compose.onNodeWithText("Food name").performTextInput("Demo")
        compose.onNodeWithText("Scan nutrition label").performScrollTo().performClick()
        compose.onNodeWithText("Return to manual entry").performClick()
        compose.onNodeWithText("Demo").performScrollTo().assertIsDisplayed()
    }

    @Test fun saveBarcodeAndLogHalfOfOneHundredGrams() {
        awaitText("Set goal")
        compose.onNode(hasText("Meals") and hasClickAction()).performClick()
        compose.onNodeWithText("Barcode catalog").performClick()
        awaitText("Start with a barcode")
        compose.onNodeWithText("New product").performClick()
        compose.onNodeWithText("Barcode").performTextInput("00000071")
        compose.onNodeWithText("Food name").performTextInput("Test flakes")
        compose.onNodeWithText("Per 100 g").performClick()
        compose.onNodeWithText("Calories (kcal)").performTextInput("310")
        compose.onNodeWithText("Save product").performScrollTo().performClick()
        awaitText("Test flakes")
        compose.onNodeWithText("Test flakes").performClick()
        compose.onNodeWithText("Amount (g)").performTextReplacement("50")
        compose.onNodeWithText("Add to diary").performScrollTo().performClick()
        compose.onNode(hasText("Today") and isNotSelected()).performClick()
        awaitText("155")
        compose.onNodeWithText("155").assertIsDisplayed()
    }
}
