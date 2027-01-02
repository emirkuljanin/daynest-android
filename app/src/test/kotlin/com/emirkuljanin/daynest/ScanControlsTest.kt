package com.emirkuljanin.daynest

import android.graphics.Bitmap
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.emirkuljanin.daynest.capture.rotatePhoto
import com.emirkuljanin.daynest.capture.upright
import com.emirkuljanin.daynest.ui.CropPanel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS-w390dp-h850dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScanControlsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun rotatingALargePhotoLeavesTheUiThread() = runBlocking {
        val ui = Thread.currentThread()
        val source = Bitmap.createBitmap(1800, 1440, Bitmap.Config.ARGB_8888)
        val result = requireNotNull(rotatePhoto {
            assertNotSame(ui, Thread.currentThread())
            source.upright(90)
        })
        assertEquals(1440, result.width)
        assertEquals(1800, result.height)
    }

    @Test fun retryKeepsBothCropRanges() {
        val photo = Bitmap.createBitmap(200, 160, Bitmap.Config.ARGB_8888)
        val working = mutableStateOf(false)
        val starts = mutableListOf<Pair<Float, Float>>()
        compose.setContent {
            androidx.compose.foundation.layout.Column {
                CropPanel(photo, working.value, {}) { x, y ->
                    starts.add(x.start to y.start)
                    working.value = true
                }
            }
        }
        val handles = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress), useUnmergedTree = true)
        handles[0].performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(0.25f)) }
        handles[2].performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(0.5f)) }
        compose.onNodeWithText("Read selected area").performClick()
        compose.onNodeWithText("Reading on this device…").assertExists()
        compose.runOnIdle { working.value = false }
        compose.onNodeWithText("Read selected area").performClick()
        assertEquals(listOf(0.25f to 0.5f, 0.25f to 0.5f), starts)
    }
}
