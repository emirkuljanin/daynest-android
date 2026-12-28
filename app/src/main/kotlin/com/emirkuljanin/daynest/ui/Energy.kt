package com.emirkuljanin.daynest.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emirkuljanin.daynest.R
import com.emirkuljanin.daynest.domain.Diary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

@Composable
internal fun Energy(diary: Diary, goals: () -> Unit) {
    val eaten = diary.totals.kcal
    val target = diary.goals.energy
    val remaining = target?.minus(eaten.roundToLong())
    val label = when {
        remaining == null -> R.string.kcal_logged
        remaining < 0 -> R.string.kcal_over
        else -> R.string.kcal_left
    }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { ready = true }
    val progress by animateFloatAsState(
        if (ready && target != null) (eaten / target).toFloat().coerceIn(0f, 1f) else 0f,
        animationSpec = tween(740),
        label = "energy",
    )
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = Palette.Pine,
        contentColor = Palette.White,
    ) {
        Column(
            Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Palette.Pine, Palette.Deep)))
                .drawBehind {
                    repeat(11) {
                        drawCircle(
                            Palette.White.copy(alpha = .035f),
                            size.width * (.32f + it * .048f),
                            Offset(size.width, -size.height * .15f),
                            style = Stroke(1.dp.toPx()),
                        )
                    }
                }.padding(horizontal = 19.dp, vertical = 7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Glyph(R.drawable.ic_flame, size = 19)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.energy), Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = goals, colors = ButtonDefaults.textButtonColors(contentColor = Palette.Lime)) {
                    Text(stringResource(if (target == null) R.string.set_goal else R.string.edit_goal))
                    Glyph(R.drawable.ic_right, size = 16)
                }
            }
            Box(
                Modifier.align(Alignment.CenterHorizontally).widthIn(max = 340.dp)
                    .fillMaxWidth(.93f).heightIn(min = 132.dp).semantics(mergeDescendants = true) {},
                contentAlignment = Alignment.BottomCenter,
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val radius = minOf(size.width / 2 - 14.dp.toPx(), size.height - 20.dp.toPx())
                    val origin = Offset(size.width / 2, size.height - 8.dp.toPx())
                    val topLeft = origin - Offset(radius, radius)
                    val bounds = Size(radius * 2, radius * 2)
                    val stroke = Stroke(width = 13.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(Palette.Track, 180f, 180f, false, topLeft, bounds, style = stroke)
                    fun point(fraction: Float, r: Float): Offset {
                        val angle = PI * fraction
                        return origin - Offset(cos(angle).toFloat() * r, sin(angle).toFloat() * r)
                    }
                    repeat(31) { i ->
                        drawCircle(Palette.White.copy(alpha = .4f), 1.1.dp.toPx(), point(i / 30f, radius - 16.dp.toPx()))
                    }
                    if (progress > 0f) drawArc(
                        Brush.horizontalGradient(listOf(Palette.Mint, Palette.Lime, Palette.Sun)),
                        180f, 180f * progress, false, topLeft, bounds, style = stroke,
                    )
                    val pin = point(progress, radius)
                    drawCircle(Palette.Lime, 10.dp.toPx(), pin)
                    drawCircle(Palette.Pine, 4.dp.toPx(), pin)
                }
                Column(
                    Modifier.padding(top = 36.dp, bottom = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        number(abs(remaining ?: eaten.roundToLong())),
                        fontSize = 44.sp,
                        lineHeight = 48.sp,
                        letterSpacing = (-1.6).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(stringResource(label), fontSize = 14.sp)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Text(stringResource(R.string.eaten, number(eaten)), fontSize = 14.sp)
                Text(target?.let { stringResource(R.string.goal_amount, number(it)) } ?: stringResource(R.string.no_goal), fontSize = 14.sp)
            }
            HorizontalDivider(color = Palette.Track)
            Row(Modifier.padding(vertical = 13.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Macro(R.string.protein, diary.totals.protein, diary.goals.protein, Palette.Mint)
                Macro(R.string.carbs, diary.totals.carbs, diary.goals.carbs, Palette.Lilac)
                Macro(R.string.fat, diary.totals.fat, diary.goals.fat, Palette.Peach)
            }
        }
    }
}

@Composable
private fun RowScope.Macro(title: Int, value: Double?, goal: Int?, tint: Color) {
    val ratio by animateFloatAsState(
        if (goal == null || value == null) 0f else (value / goal).toFloat().coerceIn(0f, 1f),
        tween(500),
        label = "macro",
    )
    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
        Text(stringResource(title), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Box(Modifier.fillMaxWidth().padding(vertical = 7.dp).height(6.dp).clip(RoundedCornerShape(20.dp)).background(Palette.Track)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(ratio).background(tint))
        }
        val amount = if (goal == null) number(value, 1) else stringResource(R.string.with_goal, number(value, 1), number(goal))
        Text(stringResource(R.string.grams, amount), fontSize = 12.sp, lineHeight = 16.sp)
    }
}
