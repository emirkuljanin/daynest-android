package com.emirkuljanin.daynest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emirkuljanin.daynest.R
import com.emirkuljanin.daynest.domain.*

@Composable
internal fun MealGroups(diary: Diary, expanded: Boolean, open: (Overlay) -> Unit, viewDiary: () -> Unit) {
    if (!expanded) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.meals), Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = viewDiary) {
                Text(stringResource(R.string.view_diary))
                Glyph(R.drawable.ic_right, size = 16)
            }
        }
    }
    Panel {
        Slot.entries.forEach { slot ->
            val title = stringResource(slot.title)
            val entries = diary.entriesFor(slot)
            val portions = entries.map { it.portion }
            val stackTotal = LocalDensity.current.fontScale > 1.35f
            if (slot.ordinal != 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.weight(1f).clickable {
                        if (entries.isEmpty()) open(Overlay.Add(slot)) else if (!expanded) viewDiary() else open(Overlay.SaveMeal(slot))
                    }.padding(vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Emblem(slot)
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, fontWeight = FontWeight.SemiBold)
                        if (stackTotal && entries.isNotEmpty()) Text(stringResource(R.string.kcal, number(portions.total().kcal)))
                        Caption(if (entries.isEmpty()) stringResource(R.string.add_food) else portions.joinToString { it.name })
                    }
                    if (!stackTotal && entries.isNotEmpty()) {
                        Text(stringResource(R.string.kcal, number(portions.total().kcal)), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                IconButton(onClick = { open(Overlay.Add(slot)) }) {
                    Box(Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape).padding(8.dp)) {
                        Glyph(R.drawable.ic_plus, stringResource(R.string.add_to, title), 19)
                    }
                }
            }
            if (expanded && entries.isNotEmpty()) {
                entries.forEach { entry ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { open(Overlay.Add(slot, entry)) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val item = entry.portion
                        Text(stringResource(R.string.portion_of, number(item.quantity, 3), item.name), Modifier.weight(1f))
                        Text(stringResource(R.string.kcal, number(item.totals.kcal)), fontSize = 14.sp)
                        Glyph(R.drawable.ic_right, size = 17)
                    }
                }
                TextButton(onClick = { open(Overlay.SaveMeal(slot)) }) {
                    Glyph(R.drawable.ic_save, size = 18)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.save_meal))
                }
            }
        }
    }
    val n = diary.totals
    if (n.protein == null || n.carbs == null || n.fat == null) Caption(stringResource(R.string.unknown))
}

@Composable
private fun Emblem(slot: Slot) {
    val icon = when (slot) {
        Slot.BREAKFAST -> R.drawable.ic_breakfast
        Slot.LUNCH -> R.drawable.ic_meals
        Slot.DINNER -> R.drawable.ic_dinner
        Slot.SNACKS -> R.drawable.ic_snacks
    }
    Surface(shape = RoundedCornerShape(14.dp), color = Palette.SlotColors[slot.ordinal], contentColor = Palette.Deep) {
        Box(Modifier.padding(9.dp)) { Glyph(icon, size = 23) }
    }
}

@Composable
internal fun Caption(text: String) {
    Text(
        text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
        lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun Hydration(diary: Diary, save: (Change) -> Unit) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Glyph(R.drawable.ic_water)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.water), fontWeight = FontWeight.SemiBold)
                Caption(tracked(diary.water, diary.goals.water, R.string.ml))
            }
            if (diary.water > 0) {
                IconButton(onClick = { save(Change.Water(-250)) }) {
                    Glyph(R.drawable.ic_minus, stringResource(R.string.less_water))
                }
            }
            TextButton(onClick = { save(Change.Water(250)) }) { Text(stringResource(R.string.plus_water)) }
        }
    }
}

@Composable
private fun tracked(value: Number?, target: Int?, units: Int): String {
    val label = if (target == null) number(value, 1) else stringResource(R.string.with_goal, number(value, 1), number(target))
    return stringResource(units, label)
}

@Composable
internal fun Support(diary: Diary, open: (Overlay) -> Unit) {
    Panel {
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.support_title), fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.meal_group, stringResource(R.string.protein), tracked(diary.totals.protein, diary.goals.protein, R.string.grams)))
            Text(stringResource(R.string.meal_group, stringResource(R.string.water), tracked(diary.water, diary.goals.water, R.string.ml)))
            OutlinedButton(onClick = { open(Overlay.CheckIn) }) {
                Text(stringResource(R.string.meal_group, stringResource(R.string.appetite), stringResource(diary.appetite?.title ?: R.string.check_in)))
            }
        }
    }
}

@Composable
internal fun Library(diary: Diary, open: (Overlay) -> Unit, openCatalog: (Slot) -> Unit, toDiary: () -> Unit) {
    CatalogButton { openCatalog(defaultSlot()) }
    var filter by rememberSaveable { mutableStateOf("") }
    val query = filter.trim()
    val meals = diary.meals.filter { m -> m.name.contains(query, true) || m.ingredients.any { it.name.contains(query, true) } }
    val recent = diary.recent.filter { it.name.contains(query, true) }
    if (diary.meals.isNotEmpty() || diary.recent.isNotEmpty()) {
        OutlinedTextField(
            value = filter, onValueChange = { filter = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.search)) }, singleLine = true, shape = RoundedCornerShape(20.dp),
        )
    }
    if (diary.meals.isEmpty()) {
        Panel {
            Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Emblem(Slot.LUNCH)
                Text(stringResource(R.string.empty_meals), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.empty_hint))
                Button(onClick = toDiary) { Text(stringResource(R.string.start)) }
            }
        }
    } else if (meals.isNotEmpty()) {
        Text(stringResource(R.string.saved), fontWeight = FontWeight.Bold)
        meals.forEach { meal ->
            Panel {
                Row(
                    Modifier.fillMaxWidth().clickable { open(Overlay.Reuse(meal, defaultSlot())) }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Emblem(Slot.LUNCH)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(meal.name, fontWeight = FontWeight.Bold)
                        Caption(meal.ingredients.joinToString { it.name })
                        Caption(stringResource(R.string.per_meal, stringResource(R.string.kcal, number(meal.portions(1.0).total().kcal))))
                    }
                    Glyph(R.drawable.ic_plus)
                }
            }
        }
    }
    if (recent.isNotEmpty()) {
        Text(stringResource(R.string.recent), fontWeight = FontWeight.Bold)
        Panel {
            recent.forEach { food ->
                Row(
                    Modifier.fillMaxWidth().clickable { open(Overlay.Add(defaultSlot(), recent = food)) }.padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(food.name, Modifier.weight(1f))
                    Caption(stringResource(R.string.kcal, number(food.perServing.kcal)))
                    Spacer(Modifier.width(8.dp))
                    Glyph(R.drawable.ic_plus, size = 20)
                }
            }
        }
    }
    if (query.isNotEmpty() && meals.isEmpty() && recent.isEmpty()) Text(stringResource(R.string.no_match))
}
