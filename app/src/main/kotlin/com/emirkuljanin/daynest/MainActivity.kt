package com.emirkuljanin.daynest

import android.app.Application
import android.os.Bundle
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
}

class MainActivity : ComponentActivity() {
    private val diary by viewModels<DiaryViewModel> {
        viewModelFactory {
            initializer { DiaryViewModel((application as DaynestApplication).diary) }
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
            Daynest(diary, hinge)
        }
    }

    override fun onResume() {
        super.onResume()
        diary.refreshToday()
    }
}
