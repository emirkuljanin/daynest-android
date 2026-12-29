package com.emirkuljanin.daynest.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.camera.core.ImageProxy
import com.emirkuljanin.daynest.domain.LabelDraft
import com.emirkuljanin.daynest.domain.LabelWord
import com.emirkuljanin.daynest.domain.NutritionPanel
import com.emirkuljanin.daynest.domain.RetailCode
import com.googlecode.tesseract.android.TessBaseAPI
import com.googlecode.tesseract.android.TessBaseAPI.PageIteratorLevel.RIL_WORD
import java.io.File
import java.io.IOException
import java.util.concurrent.CancellationException
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import zxingcpp.BarcodeReader
import zxingcpp.BarcodeReader.Format

// All native operations run off the main thread. Never retain an image, text or a code in logs.
internal inline fun <T> recognitionAttempt(block: () -> T): T? = try {
    block()
} catch (cancel: CancellationException) {
    throw cancel
} catch (_: LinkageError) {
    null
} catch (_: IOException) {
    null
} catch (_: RuntimeException) {
    null
}

internal class ProductDecoder {
    private val reader = BarcodeReader(
        BarcodeReader.Options(
            formats = setOf(Format.EAN_8, Format.EAN_13, Format.UPC_A, Format.UPC_E, Format.ITF_14),
            tryRotate = true, tryHarder = true, maxNumberOfSymbols = 2,
        ),
    )

    fun decode(frame: ImageProxy) = result(reader.read(frame))
    fun decode(photo: Bitmap) = result(reader.read(photo))

    private fun result(results: List<BarcodeReader.Result>): RetailCode? {
        val item = results.singleOrNull()?.takeIf { it.error == null } ?: return null
        val code = item.text ?: return null
        if (item.format == Format.UPC_E) {
            val short = item.extra["UPCE"] as? String ?: code
            if (short.length == 8) return RetailCode.parse(short, compressed = true)
        }
        return RetailCode.parse(code)
    }
}

@RequiresApi(28)
internal fun localImage(context: Context, uri: Uri): Bitmap {
    require(uri.scheme == "content")
    return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        val (width, height) = info.size.run { width to height }
        require(width in 24..32768 && height in 24..32768 && width.toLong() * height <= 100_000_000)
        require(maxOf(width, height) <= 16 * minOf(width, height))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val ratio = maxOf(width, height) / 1800f
        if (ratio > 1) decoder.setTargetSize(maxOf(1, (width / ratio).toInt()), maxOf(1, (height / ratio).toInt()))
    }
}

internal fun Bitmap.upright(degrees: Int): Bitmap {
    if (degrees == 0) return this
    val rotation = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(this, 0, 0, width, height, rotation, true)
}

internal suspend fun rotatePhoto(transform: () -> Bitmap): Bitmap? =
    withContext(Dispatchers.Default) { recognitionAttempt(transform) }

// Only one native reader may hold an image. A retry waits for the previous reader to recycle.
internal class RecognitionQueue {
    private val gate = Mutex()

    suspend fun <T> run(block: suspend () -> T): T = withContext(Dispatchers.IO) {
        gate.withLock {
            ensureActive()
            block()
        }
    }
}

// stop() can run from the cancelling thread, but must never race with native cleanup.
internal suspend fun <T> interruptibleRead(stop: () -> Unit, read: () -> T): T =
    suspendCancellableCoroutine { continuation ->
        val lock = Any()
        var running = true
        continuation.invokeOnCancellation {
            synchronized(lock) { if (running) stop() }
        }
        try {
            if (continuation.isActive) continuation.resume(read())
        } finally {
            synchronized(lock) { running = false }
        }
    }

internal object LabelReader {
    private val queue = RecognitionQueue()

    private fun modelDirectory(context: Context): File {
        val root = File(context.noBackupFilesDir, "ocr-87416418")
        val dir = File(root, "tessdata")
        val model = File(dir, "eng.traineddata")
        if (model.length() != 4_113_088L) {
            check(dir.isDirectory || dir.mkdirs())
            val tmp = File(dir, "eng.part")
            context.assets.open("eng.traineddata").use { source ->
                tmp.outputStream().use { source.copyTo(it) }
            }
            check(tmp.length() == 4_113_088L && tmp.renameTo(model))
        }
        return root
    }

    suspend fun read(context: Context, panel: Bitmap): LabelDraft = queue.run {
        val root = modelDirectory(context)
        val engine = TessBaseAPI()
        try {
            check(engine.init(root.absolutePath, "eng"))
            engine.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK)
            engine.setImage(panel)
            // getUTF8Text alone cannot be interrupted. hOCR runs recognition with a cancellation monitor.
            val found = interruptibleRead(engine::stop) { !engine.getHOCRText(0).isNullOrBlank() }
            if (!found) return@run LabelDraft()
            val iterator = engine.resultIterator ?: return@run LabelDraft()
            val words = mutableListOf<LabelWord>()
            try {
                iterator.begin()
                do {
                    val text = iterator.getUTF8Text(RIL_WORD)?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        val box = iterator.getBoundingRect(RIL_WORD)
                        val safe = if (iterator.confidence(RIL_WORD) >= 55f) text else "?"
                        words.add(LabelWord(safe, box.left, box.centerY(), box.height()))
                    }
                } while (iterator.next(RIL_WORD))
            } finally {
                iterator.delete()
            }
            NutritionPanel.read(words)
        } finally {
            engine.recycle()
        }
    }
}
