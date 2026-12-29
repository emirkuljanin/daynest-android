package com.emirkuljanin.daynest.ui

import android.app.Activity
import android.content.Intent
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
internal fun CatalogButton(onClick: () -> Unit) {
    Surface(
        onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(R.drawable.ic_barcode, size = 28)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.catalog), fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.catalog_hint), style = MaterialTheme.typography.bodySmall)
            }
            Glyph(R.drawable.ic_right)
        }
    }
}

@Composable
internal fun CatalogDialog(
    model: CatalogViewModel,
    hinge: Hinge?,
    log: (LocalDate, Change.Log) -> Unit,
) {
    val date = model.date ?: return
    val screen = model.screen
    val browse = screen == CatalogScreen.Browse
    DaynestTheme {
        Dialog(
            onDismissRequest = model::back,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            AdaptiveWindow(hinge, secondary = null) {
                Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(12.dp), Alignment.Center) {
                    Surface(Modifier.widthIn(max = 560.dp).fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
                        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                            val title = when (screen) {
                                CatalogScreen.Browse -> R.string.catalog
                                is CatalogScreen.Review -> R.string.catalog_review
                                is CatalogScreen.Log -> R.string.log_food
                                is CatalogScreen.Edit -> if (screen.original == null) R.string.catalog_new else R.string.catalog_edit
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                                IconButton(onClick = model::back, enabled = !model.busy) {
                                    Glyph(R.drawable.ic_close, stringResource(if (browse) R.string.close else R.string.catalog_back))
                                }
                            }
                            if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                            if (!browse) model.problem?.let { Problem(it) }
                            key(screen) {
                                Column(
                                    Modifier.verticalScroll(rememberScrollState()).padding(vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    when (screen) {
                                        CatalogScreen.Browse -> BrowseCatalog(model, hinge)
                                        is CatalogScreen.Edit -> ProductEditor(model, screen.original, screen.barcode, hinge)
                                        is CatalogScreen.Review -> ReviewImport(model, screen.summary)
                                        is CatalogScreen.Log -> LogProduct(model, screen.item) {
                                            model.close()
                                            log(date, it)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Problem(problem: CatalogProblem) {
    val label = when (problem) {
        CatalogProblem.INVALID_FILE -> R.string.catalog_malformed
        CatalogProblem.TOO_LARGE -> R.string.catalog_size
        CatalogProblem.STORAGE -> R.string.catalog_failed
        CatalogProblem.DUPLICATE -> R.string.catalog_duplicate
        CatalogProblem.FULL -> R.string.catalog_full
    }
    Text(stringResource(label), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun LocalDocumentButton(
    export: Boolean,
    enabled: Boolean,
    unavailable: () -> Unit,
    selected: (String) -> Unit,
) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.takeIf { it.scheme == "content" }?.let { selected(it.toString()) }
        }
    }
    OutlinedButton(
        onClick = {
            val intent = Intent(if (export) Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            intent.type = if (export) "application/json" else "*/*"
            if (export) intent.putExtra(Intent.EXTRA_TITLE, "daynest-catalog.json")
            try {
                launcher.launch(intent)
            } catch (_: ActivityNotFoundException) {
                unavailable()
            }
        },
        enabled = enabled,
    ) { Text(stringResource(if (export) R.string.catalog_export else R.string.catalog_import)) }
}

@Composable
private fun BrowseCatalog(model: CatalogViewModel, hinge: Hinge?) {
    val page = model.results
    ScanButton(hinge, page != null && !model.busy, onCode = model::scanned)
    OutlinedTextField(
        value = model.query, onValueChange = { model.search(it) }, enabled = !model.busy,
        label = { Text(stringResource(R.string.catalog_search)) }, singleLine = true,
        leadingIcon = { Glyph(R.drawable.ic_barcode) }, modifier = Modifier.fillMaxWidth(),
        trailingIcon = {
            if (model.query.isNotEmpty()) IconButton(onClick = { model.search("") }) {
                Glyph(R.drawable.ic_close, stringResource(R.string.clear))
            }
        },
        shape = RoundedCornerShape(16.dp),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { model.show(CatalogScreen.Edit(null)) }, enabled = page != null && !model.busy) {
            Text(stringResource(R.string.catalog_new))
        }
        LocalDocumentButton(false, page != null && !model.busy, model::pickerUnavailable, model::preview)
        LocalDocumentButton(true, page != null && page.count > 0 && !model.busy, model::pickerUnavailable, model::export)
    }
    model.problem?.let { problem ->
        Problem(problem)
        if (page == null) TextButton(onClick = { model.search(model.query) }) { Text(stringResource(R.string.retry)) }
    }
    model.notice?.let { (event, total) ->
        val message = when (event) {
            CatalogNotice.SAVED -> stringResource(R.string.catalog_saved)
            CatalogNotice.REMOVED -> stringResource(R.string.catalog_removed)
            CatalogNotice.EXPORTED -> stringResource(R.string.catalog_exported, total)
            CatalogNotice.IMPORTED -> stringResource(R.string.catalog_imported, total)
        }
        Text(message, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
    }
    if (page == null) {
        if (model.problem == null) Text(stringResource(R.string.catalog_pending))
        return
    }
    if (page.products.isEmpty() && model.query.isBlank()) {
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Glyph(R.drawable.ic_barcode, size = 36)
                Text(stringResource(R.string.catalog_empty), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.catalog_intro))
            }
        }
    } else if (page.products.isEmpty()) {
        Text(stringResource(R.string.catalog_missing))
    } else {
        Caption(stringResource(R.string.catalog_summary, page.count))
        if (page.products.any { it.origin == Origin.OPEN_FOOD_FACTS }) Caption(stringResource(R.string.catalog_source))
        page.products.forEach { product ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().clickable(enabled = !model.busy) { model.show(CatalogScreen.Log(product)) }
                    .heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) { ProductInfo(product, showSource = product.origin != Origin.OPEN_FOOD_FACTS) }
                Glyph(R.drawable.ic_right)
            }
        }
        Row {
            if (model.offset > 0) TextButton(onClick = { model.search(model.query, (model.offset - CATALOG_PAGE_SIZE).coerceAtLeast(0)) }) {
                Text(stringResource(R.string.catalog_previous))
            }
            if (page.more) TextButton(onClick = { model.search(model.query, model.offset + page.products.size) }) {
                Text(stringResource(R.string.catalog_next))
            }
        }
    }
    Text(stringResource(R.string.catalog_file), style = MaterialTheme.typography.bodySmall)
    Text(stringResource(R.string.catalog_privacy), style = MaterialTheme.typography.bodySmall)
}

private val Basis.label: Int get() = when (this) {
    Basis.SERVING -> R.string.catalog_serving
    Basis.G100 -> R.string.catalog_grams
    Basis.ML100 -> R.string.catalog_ml
    Basis.LABEL100 -> R.string.catalog_label
}

@Composable
private fun ProductInfo(item: Product, showSource: Boolean = true) {
    Text(item.name, fontWeight = FontWeight.SemiBold)
    Caption(listOf(item.brand, item.code).filter { it.isNotEmpty() }.joinToString(" · "))
    Caption(stringResource(R.string.catalog_description, stringResource(R.string.kcal, number(item.nutrition.kcal, 1)), stringResource(item.basis.label)))
    if (showSource) when (item.origin) {
        Origin.OPEN_FOOD_FACTS -> Caption(stringResource(R.string.catalog_source))
        Origin.USDA -> Caption(stringResource(R.string.catalog_usda))
        Origin.PERSONAL -> Caption(stringResource(R.string.catalog_manual))
        Origin.REVIEWED_LABEL -> Caption(stringResource(R.string.catalog_reviewed_label))
    }
}

@Composable
private fun ReviewImport(model: CatalogViewModel, review: ImportReview) {
    Text(stringResource(R.string.catalog_ready, review.products.size), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.catalog_existing, review.duplicates))
    Text(stringResource(R.string.catalog_invalid, review.invalid))
    Text(stringResource(R.string.catalog_unchanged))
    if (review.fromOff) Text(stringResource(R.string.catalog_source))
    if (review.products.isNotEmpty()) {
        Text(stringResource(R.string.catalog_examples), fontWeight = FontWeight.Bold)
        review.products.take(3).forEach { item -> Column { ProductInfo(item, showSource = item.origin != Origin.OPEN_FOOD_FACTS) } }
        Primary(R.string.catalog_accept, !model.busy, model::applyImport)
    }
    TextButton(onClick = model::back, enabled = !model.busy) { Text(stringResource(R.string.cancel)) }
}

@Composable
private fun LogProduct(model: CatalogViewModel, item: Product, save: (Change.Log) -> Unit) {
    var slot by rememberSaveable { mutableStateOf(model.initialSlot) }
    var qty by rememberSaveable { mutableStateOf(if (item.basis == Basis.SERVING) "1" else "100") }
    Column { ProductInfo(item) }
    SelectSlot(slot) { slot = it }
    val label = when (item.basis) {
        Basis.SERVING -> R.string.servings
        Basis.G100 -> R.string.catalog_weight
        Basis.ML100 -> R.string.catalog_volume
        Basis.LABEL100 -> R.string.catalog_quantity
    }
    if (item.basis == Basis.LABEL100) Text(stringResource(R.string.catalog_label_hint))
    Field(label, qty) { qty = it }
    val portion = qty.amount()?.takeIf { it > 0 }?.let(item::portion)
    portion?.let {
        Total(it.totals.kcal)
        val n = it.totals
        listOf(R.string.protein to n.protein, R.string.carbs to n.carbs, R.string.fat to n.fat).forEach { (title, grams) ->
            Text(stringResource(R.string.meal_group, stringResource(title), stringResource(R.string.grams, number(grams, 1))))
        }
    }
    Primary(R.string.add_diary, portion != null) { portion?.let { save(Change.Log(slot, listOf(it))) } }
    OutlinedButton(onClick = { model.show(CatalogScreen.Edit(item)) }, Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.catalog_edit))
    }
    Remove(R.string.catalog_delete, R.string.catalog_confirm) { model.remove(item) }
}

@Composable
private fun ProductEditor(model: CatalogViewModel, item: Product?, barcode: String?, hinge: Hinge?) {
    val base = item?.nutrition
    var code by rememberSaveable { mutableStateOf(item?.code ?: barcode ?: model.query.trim().takeIf(::validBarcode).orEmpty()) }
    var name by rememberSaveable { mutableStateOf(item?.name.orEmpty()) }
    var brand by rememberSaveable { mutableStateOf(item?.brand.orEmpty()) }
    var basis by rememberSaveable { mutableStateOf(item?.basis ?: Basis.SERVING) }
    var kcal by rememberSaveable { mutableStateOf(base?.kcal.editable()) }
    var protein by rememberSaveable { mutableStateOf(base?.protein.editable()) }
    var carbs by rememberSaveable { mutableStateOf(base?.carbs.editable()) }
    var fat by rememberSaveable { mutableStateOf(base?.fat.editable()) }
    var scanned by rememberSaveable { mutableStateOf(false) }
    var labelSource by rememberSaveable { mutableStateOf(false) }
    var suggested by rememberSaveable { mutableStateOf<Basis?>(null) }
    var confirmed by rememberSaveable { mutableStateOf(true) }
    if (barcode != null) Text(stringResource(R.string.scan_miss))
    if (item == null) {
        ScanButton(hinge, !model.busy, onLabel = { draft ->
            if ((kcal.isBlank() && draft.kcal != null) || (protein.isBlank() && draft.protein != null) ||
                (carbs.isBlank() && draft.carbs != null) || (fat.isBlank() && draft.fat != null)
            ) labelSource = true
            if (kcal.isBlank()) kcal = draft.kcal.editable()
            if (protein.isBlank()) protein = draft.protein.editable()
            if (carbs.isBlank()) carbs = draft.carbs.editable()
            if (fat.isBlank()) fat = draft.fat.editable()
            suggested = draft.basis
            scanned = true
            confirmed = false
        })
        if (scanned) Text(stringResource(R.string.scan_verify), color = MaterialTheme.colorScheme.primary)
        Field(R.string.catalog_code, code, KeyboardType.Number, 14) { code = it }
        Caption(stringResource(R.string.catalog_code_hint))
    } else Text(code)
    Field(R.string.name, name, KeyboardType.Text, 120) { name = it }
    Field(R.string.catalog_brand, brand, KeyboardType.Text, 80) { brand = it }
    if (!confirmed) {
        suggested?.let { Caption(stringResource(R.string.scan_suggestion, stringResource(it.label))) }
        Text(stringResource(R.string.scan_basis), fontWeight = FontWeight.Bold)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Basis.entries.filter { it != Basis.LABEL100 || item?.basis == it }.forEach { option ->
            FilterChip(
                selected = confirmed && option == basis, onClick = { basis = option; confirmed = true },
                label = { Text(stringResource(option.label)) },
            )
        }
    }
    Field(R.string.calories, kcal) { kcal = it }
    Field(R.string.protein_g, protein) { protein = it }
    Field(R.string.carbs_g, carbs) { carbs = it }
    Field(R.string.fat_g, fat) { fat = it }
    val valid = confirmed && validBarcode(code) && name.isNotBlank() && (name + brand).none { it.isISOControl() } &&
        kcal.amount() != null && listOf(protein, carbs, fat).all { it.isBlank() || it.amount() != null }
    Primary(R.string.catalog_save, valid && !model.busy) {
        val nutrition = Nutrition(kcal.amount() ?: return@Primary, protein.amount(), carbs.amount(), fat.amount())
        val origin = item?.origin ?: if (labelSource) Origin.REVIEWED_LABEL else Origin.PERSONAL
        model.save(Product(code, name.trim(), brand.trim(), basis, nutrition, origin), item != null)
    }
}
