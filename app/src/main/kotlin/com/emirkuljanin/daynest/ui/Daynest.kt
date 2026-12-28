package com.emirkuljanin.daynest.ui

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emirkuljanin.daynest.R
import com.emirkuljanin.daynest.domain.Change
import com.emirkuljanin.daynest.domain.Diary
import com.emirkuljanin.daynest.domain.Slot
import java.time.LocalDate
import kotlinx.coroutines.delay

private enum class Tab(val title: Int, val icon: Int, val heading: Int) {
    TODAY(R.string.today, R.drawable.ic_today, R.string.app_name),
    DIARY(R.string.diary, R.drawable.ic_diary, R.string.food_diary),
    MEALS(R.string.meals, R.drawable.ic_meals, R.string.meal_library),
    GOALS(R.string.goals, R.drawable.ic_goals, R.string.daily_goals),
}

@Composable
internal fun Daynest(model: DiaryViewModel, hinge: Hinge?, openCatalog: (Slot) -> Unit) = DaynestTheme {
    val state by model.state.collectAsStateWithLifecycle()
    val diary = state.diary
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var overlay by model.editor
    val open: (Overlay) -> Unit = { overlay = it; model.editingDate = diary?.date }
    val save: (Change) -> Unit = { change ->
        if (diary != null) model.save(diary.date, change)
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            model.refreshToday()
        }
    }
    val detail: @Composable () -> Unit = {
        if (diary != null) key(tab) {
            Column(
                Modifier.safeDrawingPadding().widthIn(max = 560.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (tab == Tab.TODAY) {
                    Text(stringResource(R.string.food_diary), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    MealGroups(diary, true, open) {}
                } else if (tab == Tab.DIARY) {
                    Text(stringResource(R.string.meal_library), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Library(diary, open, openCatalog) { tab = Tab.TODAY }
                } else {
                    Header(Tab.TODAY, diary.date, state.today, open)
                    Energy(diary) { tab = Tab.GOALS }
                    Hydration(diary, save)
                    if (diary.goals.support) Support(diary, open)
                }
            }
        }
    }
    Surface(color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val rail = maxWidth >= 1000.dp && maxHeight >= 520.dp && hinge == null
            val add = { open(Overlay.Add(defaultSlot())) }
            Row {
                if (rail && diary != null) SideRail(tab, { tab = it }, add)
                AdaptiveWindow(hinge, detail) { split ->
                    Scaffold(
                        bottomBar = {
                            if (!rail && diary != null) BottomBar(tab, { tab = it }, add)
                        },
                    ) { insets ->
                        Box(
                            Modifier.fillMaxSize().padding(insets).imePadding(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            when {
                                diary == null && state.error -> Column(Modifier.align(Alignment.Center)) {
                                    Text(stringResource(R.string.error))
                                    Button(onClick = model::retry) { Text(stringResource(R.string.retry)) }
                                }
                                diary == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                                else -> Destinations(tab, { tab = Tab.TODAY }) { destination ->
                                    DiaryPane(destination, diary, state.today, split, open, save, openCatalog) { tab = it }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (diary != null) {
        overlay?.let { page ->
            Editor(page, diary, state.today, hinge, openCatalog, model::select, { overlay = null }) { change ->
                model.save(model.editingDate ?: diary.date, change)
                overlay = null
            }
        }
        if (state.error) {
            AlertDialog(
                onDismissRequest = model::clearError,
                text = { Text(stringResource(R.string.save_error)) },
                confirmButton = { TextButton(onClick = model::clearError) { Text(stringResource(R.string.close)) } },
            )
        }
    }
}

@Composable
private fun Header(tab: Tab, date: LocalDate, today: LocalDate, open: (Overlay) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (tab == Tab.TODAY) {
            Image(painterResource(R.drawable.logo), null, Modifier.size(34.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            stringResource(tab.heading), Modifier.weight(1f).semantics { heading() },
            fontSize = 23.sp, letterSpacing = (-.7).sp, fontWeight = FontWeight.Bold,
        )
        if (tab != Tab.GOALS) {
            TextButton(onClick = { open(Overlay.Dates) }, contentPadding = PaddingValues(4.dp)) {
                Glyph(R.drawable.ic_calendar, size = 16)
                Spacer(Modifier.width(5.dp))
                Text(dayLabel(date, today), fontSize = 13.sp)
                Glyph(R.drawable.ic_down, size = 14)
            }
        }
        IconButton(onClick = { open(Overlay.Privacy) }) {
            Glyph(R.drawable.ic_shield, stringResource(R.string.privacy))
        }
    }
}

@Composable
private fun BottomBar(selected: Tab, select: (Tab) -> Unit, add: () -> Unit) {
    Surface(shadowElevation = 8.dp) {
        Row(
            Modifier.navigationBarsPadding().fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEach { tab ->
                if (tab == Tab.MEALS) {
                    Box(Modifier.weight(.92f), contentAlignment = Alignment.Center) {
                        FilledIconButton(
                            onClick = add, modifier = Modifier.size(52.dp), shape = RoundedCornerShape(19.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Palette.Lime, contentColor = Palette.Deep),
                        ) { Glyph(R.drawable.ic_plus, stringResource(R.string.log_food), 30) }
                    }
                }
                val active = tab == selected
                val colors = MaterialTheme.colorScheme
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .semantics { this.selected = active }.clickable { select(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.clip(CircleShape).background(if (active) colors.primaryContainer else colors.surface)
                            .padding(horizontal = 17.dp, vertical = 5.dp),
                    ) { Glyph(tab.icon) }
                    Text(
                        stringResource(tab.title), fontSize = 12.sp, lineHeight = 18.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) colors.primary else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiaryPane(
    destination: Tab,
    diary: Diary,
    today: LocalDate,
    split: Boolean,
    open: (Overlay) -> Unit,
    save: (Change) -> Unit,
    openCatalog: (Slot) -> Unit,
    select: (Tab) -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Header(destination, diary.date, today, open)
            when (destination) {
                Tab.TODAY -> {
                    Energy(diary) { select(Tab.GOALS) }
                    if (!split) MealGroups(diary, false, open) { select(Tab.DIARY) }
                    Hydration(diary, save)
                    if (diary.goals.support) Support(diary, open)
                }
                Tab.DIARY -> {
                    Text(
                        stringResource(R.string.logged, stringResource(R.string.kcal, number(diary.totals.kcal))),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    MealGroups(diary, true, open) {}
                }
                Tab.MEALS -> Library(diary, open, openCatalog) { select(Tab.DIARY) }
                Tab.GOALS -> GoalsEditor(diary.goals) {
                    save(Change.SetGoals(it))
                    select(Tab.TODAY)
                }
            }
        }
    }
}

@Composable
private fun Destinations(
    selected: Tab,
    onBack: () -> Unit,
    render: @Composable (Tab) -> Unit,
) {
    // Keep each tab's saveable state independent. Back from a tab root returns to Today.
    val content by rememberUpdatedState(render)
    val tabs = Tab.entries.associateWith { root ->
        rememberDecoratedNavEntries(
            backStack = listOf(root),
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
        ) { route -> NavEntry(route) { content(it) } }
    }
    val start = tabs.getValue(Tab.TODAY)
    NavDisplay(
        entries = if (selected == Tab.TODAY) start else start + tabs.getValue(selected),
        onBack = onBack,
    )
}

@Composable
private fun SideRail(selected: Tab, select: (Tab) -> Unit, add: () -> Unit) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        header = {
            FilledIconButton(
                onClick = add, modifier = Modifier.size(54.dp), shape = RoundedCornerShape(19.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Palette.Lime, contentColor = Palette.Deep),
            ) { Glyph(R.drawable.ic_plus, stringResource(R.string.log_food), 30) }
        },
    ) {
        Tab.entries.forEach { tab ->
            NavigationRailItem(
                selected = selected == tab,
                onClick = { select(tab) },
                icon = { Glyph(tab.icon) },
                label = { Text(stringResource(tab.title)) },
            )
        }
    }
}
