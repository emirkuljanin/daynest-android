package com.emirkuljanin.daynest.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature

// Hinge coordinates are window-relative. Split before applying system bar insets.
internal data class Hinge(val vertical: Boolean, val start: Int, val end: Int)

internal fun FoldingFeature.toHinge(): Hinge {
    val vertical = orientation == FoldingFeature.Orientation.VERTICAL
    return if (vertical) Hinge(true, bounds.left, bounds.right) else Hinge(false, bounds.top, bounds.bottom)
}

internal data class Panes(
    val primary: Dp,
    val secondary: Dp,
    val firstAtEnd: Boolean = false,
)

internal fun panes(width: Dp, height: Dp, hinge: Hinge?, density: Float): Panes {
    if (hinge == null) {
        if (width < 720.dp) return Panes(width, 0.dp)
        return Panes(width / 2, width / 2)
    }
    val span = if (hinge.vertical) width else height
    val first = (hinge.start / density).dp.coerceIn(0.dp, span)
    val last = (span - (hinge.end / density).dp).coerceIn(0.dp, span)
    val minimum = if (hinge.vertical) 300.dp else 240.dp
    if (minOf(first, last) < minimum) return Panes(maxOf(first, last), 0.dp, last > first)
    return Panes(first, last)
}

@Composable
internal fun AdaptiveWindow(
    hinge: Hinge?,
    secondary: (@Composable () -> Unit)?,
    primary: @Composable (Boolean) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val space = if (secondary == null && hinge == null) Panes(maxWidth, 0.dp) else
            panes(maxWidth, maxHeight, hinge, LocalDensity.current.density)
        val stacked = hinge?.vertical == false
        val split = secondary != null && space.secondary > 0.dp
        fun Modifier.pane(size: Dp, last: Boolean): Modifier {
            val alignment = if (last) AbsoluteAlignment.BottomRight else AbsoluteAlignment.TopLeft
            val length = if (stacked) height(size) else width(size)
            return length.align(alignment)
        }
        Box(Modifier.pane(space.primary, space.firstAtEnd).fillMaxSize()) {
            primary(split)
        }
        if (split) {
            Box(Modifier.pane(space.secondary, true).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                secondary()
            }
        }
    }
}
