package com.emirkuljanin.daynest.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.emirkuljanin.daynest.R
import com.emirkuljanin.daynest.domain.Appetite
import com.emirkuljanin.daynest.domain.Slot
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal object Palette {
    val Pine = Color(0xFF103E32)
    val Mint = Color(0xFF78DAAB)
    val Lime = Color(0xFFD4F982)
    val Lilac = Color(0xFFC7B2FF)
    val Peach = Color(0xFFFFBA82)
    val Sun = Color(0xFFFCE587)
    val Deep = Color(0xFF092F28)
    val White = Color.White
    val Track = Color.White.copy(alpha = 0.16f)
    val SlotColors = listOf(Color(0xFFFFE7B9), Color(0xFFDDF3CE), Color(0xFFE3E0FC), Color(0xFFFFDED2))
}

private val light = lightColorScheme(
    primary = Color(0xFF104B38), onPrimary = Color.White,
    primaryContainer = Color(0xFFE1F3D8), onPrimaryContainer = Palette.Pine,
    secondaryContainer = Color(0xFFE1F3D8), onSecondaryContainer = Palette.Pine,
    background = Color(0xFFF7F8F4), onBackground = Color(0xFF172C25),
    surface = Color.White, onSurface = Color(0xFF172C25),
    surfaceVariant = Color(0xFFEDF3EC), onSurfaceVariant = Color(0xFF556861),
    outlineVariant = Color(0xFFE4EAE3),
)

private val dark = darkColorScheme(
    primary = Color(0xFFA4E8BB), onPrimary = Palette.Deep,
    primaryContainer = Color(0xFF284E3A), onPrimaryContainer = Color(0xFFDFFACE),
    secondaryContainer = Color(0xFF284E3A), onSecondaryContainer = Color(0xFFDFFACE),
    background = Color(0xFF0F1C17), onBackground = Color(0xFFE4F4EB),
    surface = Color(0xFF192B24), onSurface = Color(0xFFE4F4EB),
    surfaceVariant = Color(0xFF253D33), onSurfaceVariant = Color(0xFFB8CEC1),
    outlineVariant = Color(0xFF31473F),
)

@Composable
internal fun DaynestTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light, content = content)
}

@Composable
internal fun Glyph(id: Int, label: String? = null, size: Int = 22) {
    Icon(painterResource(id), label, Modifier.size(size.dp))
}

@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), content = content)
    }
}

@Composable
internal fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.today)
    today.minusDays(1) -> stringResource(R.string.yesterday)
    else -> date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}

internal fun number(value: Number?, digits: Int = 0): String = if (value == null) "—" else
    NumberFormat.getNumberInstance().apply { maximumFractionDigits = digits }.format(value)

internal val Slot.title get() = when (this) {
    Slot.BREAKFAST -> R.string.breakfast
    Slot.LUNCH -> R.string.lunch
    Slot.DINNER -> R.string.dinner
    Slot.SNACKS -> R.string.snacks
}

internal val Appetite.title get() = when (this) {
    Appetite.LOW -> R.string.low
    Appetite.USUAL -> R.string.usual
    Appetite.HIGH -> R.string.high
}
