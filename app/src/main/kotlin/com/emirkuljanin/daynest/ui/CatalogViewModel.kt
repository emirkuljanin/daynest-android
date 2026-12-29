package com.emirkuljanin.daynest.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emirkuljanin.daynest.domain.*
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal sealed interface CatalogScreen {
    data object Browse : CatalogScreen
    data class Edit(val original: Product?, val barcode: String? = null) : CatalogScreen
    data class Log(val item: Product) : CatalogScreen
    data class Review(val summary: ImportReview) : CatalogScreen
}

internal enum class CatalogNotice { SAVED, REMOVED, EXPORTED, IMPORTED }

internal class CatalogViewModel(private val repository: CatalogRepository) : ViewModel() {
    var date by mutableStateOf<LocalDate?>(null)
        private set
    var initialSlot = Slot.BREAKFAST
        private set
    var screen by mutableStateOf<CatalogScreen>(CatalogScreen.Browse)
        private set
    var query by mutableStateOf("")
        private set
    var offset by mutableIntStateOf(0)
        private set
    var results by mutableStateOf<CatalogPage?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var problem by mutableStateOf<CatalogProblem?>(null)
        private set
    var notice by mutableStateOf<Pair<CatalogNotice, Int>?>(null)
        private set
    private var lookup: Job? = null

    fun open(slot: Slot, day: LocalDate) {
        initialSlot = slot
        date = day
        screen = CatalogScreen.Browse
        search("")
    }

    fun close() {
        if (busy) return
        lookup?.cancel()
        date = null
        screen = CatalogScreen.Browse
        results = null
        query = ""
    }

    fun back() {
        if (busy) return
        if (screen == CatalogScreen.Browse) close() else show(CatalogScreen.Browse)
    }

    fun show(next: CatalogScreen) {
        if (busy) return
        screen = next
        problem = null
        notice = null
    }

    fun search(text: String, start: Int = 0) {
        if (busy || text.length > 120) return
        query = text
        offset = start
        problem = null
        notice = null
        results = null
        lookup?.cancel()
        lookup = viewModelScope.launch {
            if (text.isNotEmpty()) delay(150)
            try {
                results = repository.find(text, start)
            } catch (e: CatalogFailure) {
                problem = e.problem
            }
        }
    }

    private fun runAction(block: suspend () -> Unit) {
        if (busy || date == null) return
        busy = true
        problem = null
        notice = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: CatalogFailure) {
                problem = e.problem
            } finally {
                busy = false
            }
        }
    }

    private suspend fun refresh(result: CatalogNotice, count: Int = 1, filter: String = "") {
        screen = CatalogScreen.Browse
        query = filter
        offset = 0
        results = null
        results = repository.find(query)
        notice = result to count
    }

    fun scanned(code: RetailCode) {
        if (screen != CatalogScreen.Browse || results == null) return
        runAction {
            for (key in code.keys) {
                val existing = repository.find(key).products.firstOrNull { it.code == key }
                if (existing != null) {
                    screen = CatalogScreen.Log(existing)
                    return@runAction
                }
            }
            screen = CatalogScreen.Edit(null, code.raw)
        }
    }

    fun save(item: Product, editing: Boolean) = runAction {
        repository.save(item, editing)
        refresh(CatalogNotice.SAVED, filter = item.code)
    }

    fun remove(item: Product) = runAction {
        repository.remove(item.code)
        refresh(CatalogNotice.REMOVED)
    }

    fun pickerUnavailable() {
        problem = CatalogProblem.STORAGE
    }

    fun preview(document: String) = runAction {
        screen = CatalogScreen.Review(repository.preview(document))
    }

    fun applyImport() = runAction {
        val review = (screen as? CatalogScreen.Review)?.summary ?: return@runAction
        refresh(CatalogNotice.IMPORTED, repository.confirm(review))
    }

    fun export(document: String) = runAction {
        notice = CatalogNotice.EXPORTED to repository.export(document)
    }
}
