package com.emirkuljanin.daynest.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.emirkuljanin.daynest.R
import com.emirkuljanin.daynest.capture.*
import com.emirkuljanin.daynest.domain.LabelDraft
import com.emirkuljanin.daynest.domain.RetailCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// All UI callbacks arrive on the main thread. End the session before the dialog leaves composition.
internal class ScanSession {
    private var open = true

    fun cancel() {
        open = false
    }

    fun accept(action: () -> Unit) {
        if (!open) return
        open = false
        action()
    }
}

@Composable
internal fun ScanButton(
    hinge: Hinge?,
    enabled: Boolean,
    onCode: ((RetailCode) -> Unit)? = null,
    onLabel: ((LabelDraft) -> Unit)? = null,
) {
    val label = onLabel != null
    var opened by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(if (label) R.string.scan_label else R.string.scan_code)
    FilledTonalButton(onClick = { opened = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Glyph(if (label) R.drawable.ic_camera else R.drawable.ic_barcode)
        Spacer(Modifier.width(8.dp))
        Text(title)
    }
    if (opened) {
        val session = remember { ScanSession() }
        DisposableEffect(session) { onDispose { session.cancel() } }
        val close = { session.cancel(); opened = false }
        Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            AdaptiveWindow(hinge, secondary = null) {
                Box(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp), Alignment.Center) {
                    Surface(Modifier.widthIn(max = 500.dp).fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                                IconButton(onClick = close) { Glyph(R.drawable.ic_close, stringResource(R.string.close)) }
                            }
                            ScanContent(
                                label, close,
                                code = { session.accept { opened = false; onCode?.invoke(it) } },
                                result = { session.accept { opened = false; onLabel?.invoke(it) } },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanContent(label: Boolean, close: () -> Unit, code: (RetailCode) -> Unit, result: (LabelDraft) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun permitted() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var live by rememberSaveable { mutableStateOf(permitted()) }
    // Keep the crop in memory through a configuration change, never in a saved-state Bundle.
    var photo by retain { mutableStateOf<Bitmap?>(null) }
    var working by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableIntStateOf(0) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        live = granted
        error = if (granted) 0 else R.string.scan_denied
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { response ->
        val uri = response.data?.data
        if (response.resultCode == Activity.RESULT_OK && uri != null && Build.VERSION.SDK_INT >= 28) {
            live = false
            working = true
            scope.launch {
                val bitmap = withContext(Dispatchers.IO) { recognitionAttempt { localImage(context, uri) } }
                if (bitmap == null) error = R.string.scan_bad_image
                else if (label) photo = bitmap
                else {
                    val match = withContext(Dispatchers.Default) { recognitionAttempt { ProductDecoder().decode(bitmap) } }
                    if (match == null) error = R.string.scan_bad_code else code(match)
                }
                working = false
            }
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val image = photo
        if (error != 0) Text(stringResource(error), color = MaterialTheme.colorScheme.error)
        when {
            working && image == null -> ReadingProgress()
            image != null -> {
                CropPanel(image, working, {
                    working = true
                    error = 0
                    scope.launch {
                        val rotated = rotatePhoto { image.upright(90) }
                        if (rotated == null) error = R.string.scan_bad_image else photo = rotated
                        working = false
                    }
                }) { x, y ->
                    working = true
                    error = 0
                    scope.launch {
                        val draft = withContext(Dispatchers.IO) {
                            recognitionAttempt {
                                val crop = Bitmap.createBitmap(
                                    image, (image.width * x.start).toInt(), (image.height * y.start).toInt(),
                                    (image.width * (x.endInclusive - x.start)).toInt(),
                                    (image.height * (y.endInclusive - y.start)).toInt(),
                                )
                                LabelReader.read(context.applicationContext, crop)
                            }
                        }
                        if (draft == null || draft.empty) error = R.string.scan_bad_label else result(draft)
                        working = false
                    }
                }
                if (!working) {
                    TextButton(onClick = { photo = null; live = false; error = 0 }) { Text(stringResource(R.string.scan_again)) }
                }
            }
            else -> {
                if (live && permitted()) {
                    CameraPreview(
                        label,
                        onCode = { if (live) code(it) },
                        onPhoto = { if (live) { live = false; photo = it } },
                        unavailable = {
                            if (live) {
                                live = false
                                error = R.string.camera_unavailable
                            }
                        },
                    )
                } else {
                    Text(stringResource(R.string.scan_private))
                    Primary(R.string.use_camera, true) {
                        error = 0
                        if (permitted()) live = true else permission.launch(Manifest.permission.CAMERA)
                    }
                }
                if (Build.VERSION.SDK_INT >= 28) {
                    OutlinedButton(
                        onClick = {
                            live = false
                            error = 0
                            try {
                                picker.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                    type = "image/*"
                                    addCategory(Intent.CATEGORY_OPENABLE)
                                    putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                                })
                            } catch (_: ActivityNotFoundException) {
                                error = R.string.scan_bad_image
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.scan_local)) }
                }
            }
        }
        TextButton(onClick = close, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.scan_manual)) }
    }
}

@Composable
private fun ReadingProgress() {
    LinearProgressIndicator(Modifier.fillMaxWidth())
    Text(stringResource(R.string.scan_reading))
}

@Composable
internal fun CropPanel(
    photo: Bitmap,
    working: Boolean,
    rotate: () -> Unit,
    read: (ClosedFloatingPointRange<Float>, ClosedFloatingPointRange<Float>) -> Unit,
) {
    val horizontalState = key(photo) { rememberRangeSliderState() }
    val verticalState = key(photo) { rememberRangeSliderState() }
    if (working) {
        ReadingProgress()
        return
    }
    val x = horizontalState.startValue..horizontalState.endValue
    val y = verticalState.startValue..verticalState.endValue
    val ratio = photo.width.toFloat() / photo.height
    Text(stringResource(R.string.label_crop))
    BoxWithConstraints(Modifier.fillMaxWidth(), Alignment.Center) {
        Image(
            photo.asImageBitmap(), stringResource(R.string.scan_label),
            Modifier.width(minOf(maxWidth, 210.dp * ratio)).aspectRatio(ratio).drawWithContent {
                drawContent()
                val shade = Color.Black.copy(alpha = 0.65f)
                val l = size.width * x.start
                val r = size.width * x.endInclusive
                val top = size.height * y.start
                val bottom = size.height * y.endInclusive
                drawRect(shade, size = Size(l, size.height))
                drawRect(shade, Offset(r, 0f), Size(size.width - r, size.height))
                drawRect(shade, Offset(l, 0f), Size(r - l, top))
                drawRect(shade, Offset(l, bottom), Size(r - l, size.height - bottom))
            },
        )
    }
    val horizontal = stringResource(R.string.crop_horizontal)
    val vertical = stringResource(R.string.crop_vertical)
    CropRange(horizontalState, horizontal)
    CropRange(verticalState, vertical)
    TextButton(onClick = rotate) { Text(stringResource(R.string.scan_rotate)) }
    Primary(R.string.read_label, true) { read(x, y) }
}

@Composable
private fun CropRange(state: RangeSliderState, name: String) {
    Caption(name)
    RangeSlider(
        state,
        onValueChange = { range ->
            if (range.endInclusive - range.start > .1f) {
                state.startValue = range.start
                state.endValue = range.endInclusive
            }
        },
        modifier = Modifier.semantics { contentDescription = name },
    )
}
