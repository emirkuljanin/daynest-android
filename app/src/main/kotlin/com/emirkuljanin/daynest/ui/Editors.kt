package com.emirkuljanin.daynest.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.emirkuljanin.daynest.R
import com.emirkuljanin.daynest.domain.*
import java.time.LocalDate

@Composable
internal fun Editor(
    page: Overlay,
    diary: Diary,
    today: LocalDate,
    hinge: Hinge?,
    openCatalog: (Slot) -> Unit,
    select: (LocalDate) -> Unit,
    close: () -> Unit,
    save: (Change) -> Unit,
) {
    val title = when (page) {
        Overlay.Privacy -> R.string.offline
        Overlay.Dates -> R.string.day
        Overlay.CheckIn -> R.string.appetite
        is Overlay.Add -> if (page.original == null) R.string.log_food else R.string.edit_entry
        is Overlay.SaveMeal -> R.string.save_meal
        is Overlay.Reuse -> R.string.reuse
    }
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        AdaptiveWindow(hinge, secondary = null) {
            Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.Center) {
                Surface(
                    modifier = Modifier.padding(16.dp).widthIn(max = 480.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                            IconButton(onClick = close) { Glyph(R.drawable.ic_close, stringResource(R.string.close)) }
                        }
                        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            when (page) {
                                Overlay.Privacy -> Text(stringResource(R.string.about))
                                Overlay.Dates -> repeat(7) { index ->
                                    val date = today.minusDays(index.toLong())
                                    TextButton(onClick = { select(date); close() }, Modifier.fillMaxWidth()) {
                                        Text(dayLabel(date, today), Modifier.weight(1f))
                                        if (date == diary.date) Glyph(R.drawable.ic_check)
                                    }
                                }
                                Overlay.CheckIn -> {
                                    Appetite.entries.forEach { value ->
                                        OutlinedButton(onClick = { save(Change.CheckIn(value)) }, Modifier.fillMaxWidth()) {
                                            Text(stringResource(value.title))
                                            if (diary.appetite == value) Glyph(R.drawable.ic_check)
                                        }
                                    }
                                    TextButton(onClick = { save(Change.CheckIn(null)) }) { Text(stringResource(R.string.clear)) }
                                }
                                is Overlay.Add -> FoodEditor(page, openCatalog, save)
                                is Overlay.SaveMeal -> SaveMeal(diary.entriesFor(page.slot).map { it.portion }, save)
                                is Overlay.Reuse -> ReuseMeal(page, save)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Field(
    label: Int,
    value: String,
    keyboard: KeyboardType = KeyboardType.Decimal,
    maxLength: Int = if (keyboard == KeyboardType.Text) 60 else 12,
    set: (String) -> Unit,
) {
    OutlinedTextField(
        value, { if (it.length <= maxLength) set(it) },
        label = { Text(stringResource(label)) },
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
    )
}

@Composable
internal fun SelectSlot(selected: Slot, select: (Slot) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.add_to, stringResource(selected.title)))
            Glyph(R.drawable.ic_down, size = 18)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Slot.entries.forEach { slot ->
                DropdownMenuItem(
                    text = { Text(stringResource(slot.title)) },
                    onClick = { expanded = false; select(slot) },
                )
            }
        }
    }
}

internal fun Double?.editable() = this?.toBigDecimal()?.stripTrailingZeros()?.toPlainString().orEmpty()

internal fun String.amount(): Double? {
    val normalized = trim().replace(',', '.')
    if (normalized.isEmpty() || normalized.any { !it.isDigit() && it != '.' }) return null
    return normalized.toDoubleOrNull()?.takeIf { it in 0.0..999999.0 }
}

@Composable
private fun FoodEditor(page: Overlay.Add, openCatalog: (Slot) -> Unit, save: (Change) -> Unit) {
    val original = page.original
    val item = original?.portion ?: page.recent
    val base = item?.perServing
    var slot by rememberSaveable { mutableStateOf(page.slot) }
    var name by rememberSaveable { mutableStateOf(item?.name.orEmpty()) }
    var kcal by rememberSaveable { mutableStateOf(base?.kcal.editable()) }
    var protein by rememberSaveable { mutableStateOf(base?.protein.editable()) }
    var carbs by rememberSaveable { mutableStateOf(base?.carbs.editable()) }
    var fat by rememberSaveable { mutableStateOf(base?.fat.editable()) }
    var qty by rememberSaveable { mutableStateOf(item?.quantity.editable().ifEmpty { "1" }) }
    val servings = qty.amount()?.takeIf { it > 0 }
    val calories = kcal.amount()
    val valid = name.isNotBlank() && calories != null && servings != null &&
        listOf(protein, carbs, fat).all { it.isBlank() || it.amount() != null }
    if (item == null && name.isBlank() && kcal.isEmpty()) CatalogButton { openCatalog(slot) }
    SelectSlot(slot) { slot = it }
    Field(R.string.name, name, KeyboardType.Text) { name = it }
    Text(stringResource(R.string.food_hint), style = MaterialTheme.typography.bodyMedium)
    Field(R.string.servings, qty) { qty = it }
    Text(stringResource(R.string.per_serving), fontWeight = FontWeight.Bold)
    Field(R.string.calories, kcal) { kcal = it }
    Field(R.string.protein_g, protein) { protein = it }
    Field(R.string.carbs_g, carbs) { carbs = it }
    Field(R.string.fat_g, fat) { fat = it }
    if (calories != null && servings != null) {
        Total(calories * servings)
    } else if (kcal.isNotEmpty()) {
        Caption(stringResource(R.string.quick_note))
    }
    Primary(if (original == null) R.string.add_diary else R.string.save_entry, valid) {
        if (calories != null && servings != null) {
            val portion = Portion(name.trim(), Nutrition(calories, protein.amount(), carbs.amount(), fat.amount()), servings)
            save(if (original == null) Change.Log(slot, listOf(portion)) else Change.Replace(Entry(original.id, slot, portion)))
        }
    }
    if (original != null) {
        Remove(R.string.delete_entry, R.string.confirm_remove) { save(Change.Remove(original.id)) }
    }
}

@Composable
private fun SaveMeal(items: List<Portion>, save: (Change) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var count by rememberSaveable { mutableStateOf("1") }
    Field(R.string.meal_name, name, KeyboardType.Text) { name = it }
    Text(stringResource(R.string.meal_hint))
    items.forEach { Text(stringResource(R.string.portion_of, number(it.quantity, 3), it.name)) }
    Field(R.string.yield_count, count, KeyboardType.Number) { count = it }
    val yield = count.toIntOrNull()?.takeIf { it in 1..9999 }
    if (yield != null) {
        Text(stringResource(R.string.per_meal, stringResource(R.string.kcal, number(items.total().kcal / yield))))
    }
    Primary(R.string.new_meal, name.isNotBlank() && yield != null && items.isNotEmpty()) {
        if (yield != null) save(Change.Keep(Meal(0, name.trim(), items, yield)))
    }
}

@Composable
private fun ReuseMeal(page: Overlay.Reuse, save: (Change) -> Unit) {
    var slot by rememberSaveable { mutableStateOf(page.slot) }
    var count by rememberSaveable { mutableStateOf("1") }
    val portions = count.amount()?.takeIf { it > 0 }?.let { page.meal.portions(it) }
    SelectSlot(slot) { slot = it }
    Text(page.meal.name, fontWeight = FontWeight.Bold)
    Field(R.string.servings, count) { count = it }
    if (portions != null) {
        portions.forEach { Text(stringResource(R.string.portion_of, number(it.quantity, 3), it.name)) }
        Total(portions.total().kcal)
    }
    Primary(R.string.add_diary, portions != null) {
        if (portions != null) save(Change.Log(slot, portions))
    }
    Remove(R.string.forget, R.string.confirm_forget) { save(Change.Forget(page.meal.id)) }
}

@Composable
internal fun Total(calories: Double) {
    Text(stringResource(R.string.meal_group, stringResource(R.string.total), stringResource(R.string.kcal, number(calories, 1))))
}

@Composable
internal fun Primary(title: Int, enabled: Boolean, action: () -> Unit) {
    Button(onClick = action, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(stringResource(title))
    }
}

@Composable
internal fun Remove(title: Int, question: Int, confirm: () -> Unit) {
    var ask by remember { mutableStateOf(false) }
    TextButton(onClick = { ask = true }) { Text(stringResource(title), color = MaterialTheme.colorScheme.error) }
    if (ask) AlertDialog(
        onDismissRequest = { ask = false },
        title = { Text(stringResource(question)) },
        confirmButton = { TextButton(onClick = confirm) { Text(stringResource(R.string.remove)) } },
        dismissButton = { TextButton(onClick = { ask = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun GoalsEditor(goals: Goals, save: (Goals) -> Unit) {
    var energy by rememberSaveable { mutableStateOf(goals.energy?.toString().orEmpty()) }
    var protein by rememberSaveable { mutableStateOf(goals.protein?.toString().orEmpty()) }
    var carbs by rememberSaveable { mutableStateOf(goals.carbs?.toString().orEmpty()) }
    var fat by rememberSaveable { mutableStateOf(goals.fat?.toString().orEmpty()) }
    var water by rememberSaveable { mutableStateOf(goals.water?.toString().orEmpty()) }
    var support by rememberSaveable { mutableStateOf(goals.support) }
    val valid = listOf(energy, protein, carbs, fat, water).all { it.isEmpty() || (it.toIntOrNull() ?: 0) in 1..999999 }
    Text(stringResource(R.string.goal_hint), style = MaterialTheme.typography.bodyMedium)
    Panel {
        Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(R.string.calories, energy, KeyboardType.Number) { energy = it }
            Field(R.string.protein_g, protein, KeyboardType.Number) { protein = it }
            Field(R.string.carbs_g, carbs, KeyboardType.Number) { carbs = it }
            Field(R.string.fat_g, fat, KeyboardType.Number) { fat = it }
            Field(R.string.water_ml, water, KeyboardType.Number) { water = it }
        }
    }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Glyph(R.drawable.ic_plant)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.support), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Switch(checked = support, onCheckedChange = { support = it })
        }
        Text(stringResource(R.string.support_hint), Modifier.padding(bottom = 10.dp), style = MaterialTheme.typography.bodyMedium)
    }
    if (!valid) Text(stringResource(R.string.positive), color = MaterialTheme.colorScheme.error)
    Primary(R.string.save_goals, valid) {
        save(Goals(energy.toIntOrNull(), protein.toIntOrNull(), carbs.toIntOrNull(), fat.toIntOrNull(), water.toIntOrNull(), support))
    }
}
