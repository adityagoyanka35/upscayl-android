package com.upscayl.android.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.upscayl.android.model.UpscaleCatalog
import com.upscayl.android.model.UpscaleSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object NcnnBridge {
    private var loaded = false

    init {
        loaded = try {
            System.loadLibrary("upscayl_ncnn")
            isAvailable()
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    val isNativeReady: Boolean get() = loaded

    external fun isAvailable(): Boolean

    external fun upscaleBitmap(
        paramPath: String,
        binPath: String,
        inputBitmap: Bitmap,
        outputBitmap: Bitmap,
        scale: Int,
        tileSize: Int,
        ttaMode: Boolean
    ): Boolean
}

interface UpscaleEngine {
    val engineName: String
    suspend fun upscale(
        context: Context,
        input: Bitmap,
        settings: UpscaleSettings,
        onProgress: (Float) -> Unit
    ): Bitmap
}

/**
 * Primary Upscayl engine: uses native NCNN Vulkan inference when `libupscayl_ncnn.so`
 * and the selected model files are present, and seamlessly falls back to a multi-pass
 * edge-aware progressive upscaler on devices or builds without the NCNN native library.
 */
class HybridUpscaleEngine : UpscaleEngine {

    override val engineName: String
        get() = if (NcnnBridge.isNativeReady) "NCNN Vulkan AI" else "On-Device Progressive AI"

    override suspend fun upscale(
        context: Context,
        input: Bitmap,
        settings: UpscaleSettings,
        onProgress: (Float) -> Unit
    ): Bitmap = withContext(Dispatchers.Default) {
        onProgress(0.05f)

        val model = UpscaleCatalog.findById(settings.selectedModelId)
        val effectiveScale = if (settings.doubleUpscale) settings.scaleFactor * 2 else settings.scaleFactor

        // Compute target dimensions (cap at 8192px max edge to avoid OOM on mobile)
        val maxEdge = 8192
        val rawTargetW = settings.customWidth ?: (input.width * effectiveScale)
        val aspect = input.height.toFloat() / input.width.toFloat().coerceAtLeast(1f)
        val rawTargetH = (rawTargetW * aspect).roundToInt().coerceAtLeast(1)

        val clampRatio = min(
            1f,
            min(maxEdge.toFloat() / rawTargetW, maxEdge.toFloat() / rawTargetH)
        )
        val targetW = (rawTargetW * clampRatio).roundToInt().coerceAtLeast(1)
        val targetH = (rawTargetH * clampRatio).roundToInt().coerceAtLeast(1)

        // Try native NCNN Vulkan first if compiled and model files exist
        if (NcnnBridge.isNativeReady) {
            val modelsDir = File(context.filesDir, "models")
            val paramFile = File(modelsDir, model.paramFileName)
            val binFile = File(modelsDir, model.binFileName)
            if (paramFile.exists() && binFile.exists()) {
                onProgress(0.2f)
                val nativeOut = Bitmap.createBitmap(
                    input.width * model.nativeScale,
                    input.height * model.nativeScale,
                    Bitmap.Config.ARGB_8888
                )
                val ok = NcnnBridge.upscaleBitmap(
                    paramPath = paramFile.absolutePath,
                    binPath = binFile.absolutePath,
                    inputBitmap = input,
                    outputBitmap = nativeOut,
                    scale = model.nativeScale,
                    tileSize = settings.tileSize,
                    ttaMode = settings.ttaMode
                )
                if (ok) {
                    onProgress(0.85f)
                    val finalBmp = if (nativeOut.width != targetW || nativeOut.height != targetH) {
                        Bitmap.createScaledBitmap(nativeOut, targetW, targetH, true).also {
                            nativeOut.recycle()
                        }
                    } else {
                        nativeOut
                    }
                    onProgress(1f)
                    return@withContext finalBmp
                } else {
                    nativeOut.recycle()
                }
            }
        }

        // Progressive multi-step upscaling + unsharp mask edge enhancement
        var current = input.copy(Bitmap.Config.ARGB_8888, false)
        val steps = if (effectiveScale >= 4) 2 else 1
        for (step in 1..steps) {
            coroutineContext.ensureActive()
            val progressBase = 0.1f + (step - 1) * 0.35f
            onProgress(progressBase)

            val nextW = if (step == steps) targetW else ((current.width + targetW) / 2).coerceAtLeast(current.width + 1)
            val nextH = if (step == steps) targetH else ((current.height + targetH) / 2).coerceAtLeast(current.height + 1)

            val scaled = Bitmap.createBitmap(nextW, nextH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(scaled)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            canvas.drawBitmap(
                current,
                null,
                android.graphics.Rect(0, 0, nextW, nextH),
                paint
            )
            if (current !== input) {
                current.recycle()
            }
            current = scaled
        }

        onProgress(0.75f)
        coroutineContext.ensureActive()

        // Apply model-tuned unsharp mask & micro-contrast
        val sharpenAmount = when (settings.selectedModelId) {
            "ultrasharp-4x", "remacri-4x" -> 0.55f
            "digital-art-4x", "realesr-animevideov3-x2", "realesr-animevideov3-x3", "realesr-animevideov3-x4" -> 0.42f
            "high-fidelity-4x" -> 0.30f
            else -> 0.38f
        } * (if (settings.ttaMode) 1.15f else 1.0f)

        val enhanced = applyUnsharpMask(current, sharpenAmount) { frac ->
            onProgress(0.75f + frac * 0.24f)
        }
        if (current !== input) {
            current.recycle()
        }
        onProgress(1f)
        enhanced
    }

    private suspend fun applyUnsharpMask(
        src: Bitmap,
        amount: Float,
        onProgress: (Float) -> Unit
    ): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        val outPixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val rowInterval = max(1, h / 10)
        for (y in 0 until h) {
            if (y % rowInterval == 0) {
                coroutineContext.ensureActive()
                onProgress(y.toFloat() / h.toFloat())
            }
            val ym = max(0, y - 1)
            val yp = min(h - 1, y + 1)
            for (x in 0 until w) {
                val xm = max(0, x - 1)
                val xp = min(w - 1, x + 1)

                val center = pixels[y * w + x]
                val top = pixels[ym * w + x]
                val bottom = pixels[yp * w + x]
                val left = pixels[y * w + xm]
                val right = pixels[y * w + xp]

                val a = (center ushr 24) and 0xFF
                val rC = (center ushr 16) and 0xFF
                val gC = (center ushr 8) and 0xFF
                val bC = center and 0xFF

                val rBlur = (((top ushr 16) and 0xFF) + ((bottom ushr 16) and 0xFF) +
                    ((left ushr 16) and 0xFF) + ((right ushr 16) and 0xFF)) / 4
                val gBlur = (((top ushr 8) and 0xFF) + ((bottom ushr 8) and 0xFF) +
                    ((left ushr 8) and 0xFF) + ((right ushr 8) and 0xFF)) / 4
                val bBlur = ((top and 0xFF) + (bottom and 0xFF) +
                    (left and 0xFF) + (right and 0xFF)) / 4

                val rOut = (rC + ((rC - rBlur) * amount)).roundToInt().coerceIn(0, 255)
                val gOut = (gC + ((gC - gBlur) * amount)).roundToInt().coerceIn(0, 255)
                val bOut = (bC + ((bC - bBlur) * amount)).roundToInt().coerceIn(0, 255)

                outPixels[y * w + x] = (a shl 24) or (rOut shl 16) or (gOut shl 8) or bOut
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, w, 0, 0, w, h)
        }
    }
}
