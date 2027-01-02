package com.emirkuljanin.daynest.ui

import android.graphics.Bitmap
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.emirkuljanin.daynest.R
import com.emirkuljanin.daynest.capture.ProductDecoder
import com.emirkuljanin.daynest.capture.recognitionAttempt
import com.emirkuljanin.daynest.capture.upright
import com.emirkuljanin.daynest.domain.RetailCode
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay

@Composable
internal fun CameraPreview(
    label: Boolean,
    onCode: (RetailCode) -> Unit,
    onPhoto: (Bitmap) -> Unit,
    unavailable: () -> Unit,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }
    val shutter = remember { AtomicBoolean() }
    var ready by remember { mutableStateOf(false) }
    var unreadable by remember { mutableStateOf(false) }
    val latestCode by rememberUpdatedState(onCode)
    val latestPhoto by rememberUpdatedState(onPhoto)
    val latestError by rememberUpdatedState(unavailable)
    AndroidView(
        factory = { view },
        modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(16.dp)),
    )
    if (!ready) LinearProgressIndicator(Modifier.fillMaxWidth())
    Text(stringResource(when {
        label -> R.string.camera_panel
        unreadable -> R.string.camera_focus
        else -> R.string.camera_hint
    }))
    if (label) Primary(R.string.capture_label, ready) { shutter.set(true) }

    LaunchedEffect(ready) {
        delay(10000)
        if (ready) unreadable = true
        else if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) latestError()
    }

    DisposableEffect(owner, view, label) {
        val active = AtomicBoolean(true)
        val done = AtomicBoolean(false)
        val worker = Executors.newSingleThreadExecutor()
        val main = androidx.core.content.ContextCompat.getMainExecutor(context)
        val cameraFuture = ProcessCameraProvider.getInstance(context)
        val preview = Preview.Builder().build()
        val strategy = ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(strategy).build())
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        var provider: ProcessCameraProvider? = null
        val reader by lazy { ProductDecoder() }
        fun deliver(action: () -> Unit) {
            if (!done.compareAndSet(false, true)) return
            main.execute {
                if (active.get() && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    action()
                } else done.set(false)
            }
        }
        val frameSeen = AtomicBoolean()
        analysis.setAnalyzer(worker) { frame: ImageProxy ->
            try {
                if (!active.get() || done.get()) return@setAnalyzer
                if (frameSeen.compareAndSet(false, true)) main.execute { if (active.get()) ready = true }
                val success = recognitionAttempt {
                    if (label) {
                        if (shutter.compareAndSet(true, false)) {
                            val photo = frame.toBitmap().upright(frame.imageInfo.rotationDegrees)
                            deliver { latestPhoto(photo) }
                        }
                    } else {
                        reader.decode(frame)?.let { code -> deliver { latestCode(code) } }
                    }
                    true
                }
                if (success == null) deliver { latestError() }
            } finally {
                frame.close()
            }
        }
        cameraFuture.addListener({
            if (!active.get()) return@addListener
            try {
                val camera = cameraFuture.get()
                provider = camera
                preview.setSurfaceProvider(view.surfaceProvider)
                camera.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            } catch (_: Exception) {
                if (active.get()) latestError()
            }
        }, main)
        onDispose {
            active.set(false)
            analysis.clearAnalyzer()
            provider?.unbind(preview, analysis)
            worker.shutdown()
        }
    }
}
