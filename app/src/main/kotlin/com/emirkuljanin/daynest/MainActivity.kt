package com.emirkuljanin.daynest

import android.app.Application
import android.os.Bundle
import androidx.core.net.toUri
import com.emirkuljanin.daynest.data.CatalogStore
import com.emirkuljanin.daynest.ui.CatalogViewModel
import com.emirkuljanin.daynest.ui.CatalogDialog
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.emirkuljanin.daynest.ui.toHinge
import kotlinx.coroutines.flow.map
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.emirkuljanin.daynest.data.DiaryStore
import com.emirkuljanin.daynest.ui.Daynest
import com.emirkuljanin.daynest.ui.DiaryViewModel

class DaynestApplication : Application() {
    val diary by lazy { DiaryStore(this) }
    internal val catalog by lazy {
        CatalogStore(
            diary,
            read = { contentResolver.openInputStream(it.toUri()) },
            write = { contentResolver.openOutputStream(it.toUri(), "wt") },
        )
    }
}

class MainActivity : ComponentActivity() {
    private val diary by viewModels<DiaryViewModel> {
        viewModelFactory {
            initializer { DiaryViewModel((application as DaynestApplication).diary) }
        }
    }

    private val catalog by viewModels<CatalogViewModel> {
        viewModelFactory {
            initializer { CatalogViewModel((application as DaynestApplication).catalog) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val folds = WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this).map { info ->
            info.displayFeatures.filterIsInstance<FoldingFeature>()
                .firstOrNull { it.isSeparating || it.occlusionType == FoldingFeature.OcclusionType.FULL }
                ?.toHinge()
        }
        setContent {
            val hinge by folds.collectAsStateWithLifecycle(initialValue = null)
            Daynest(diary, hinge) { slot ->
                diary.state.value.diary?.let { catalog.open(slot, it.date) }
            }
            CatalogDialog(catalog, hinge) { date, change ->
                diary.editor.value = null
                diary.save(date, change)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        diary.refreshToday()
    }
}
