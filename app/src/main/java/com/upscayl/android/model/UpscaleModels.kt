package com.upscayl.android.model

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build

enum class ModelCategory(val label: String) {
    GENERAL("General"),
    FAST("Fast / Lite"),
    PHOTO("Photo & Detail"),
    ARTWORK("Digital Art"),
    ANIME("Anime & Video")
}

data class UpscaleModel(
    val id: String,
    val displayName: String,
    val description: String,
    val category: ModelCategory,
    val nativeScale: Int,
    val isBundled: Boolean = false
) {
    val paramFileName: String get() = "$id.param"
    val binFileName: String get() = "$id.bin"
}

object UpscaleCatalog {
    val models: List<UpscaleModel> = listOf(
        UpscaleModel(
            id = "upscayl-lite-4x",
            displayName = "Upscayl Lite",
            description = "Fast, lightweight general upscaler ideal for mobile devices.",
            category = ModelCategory.FAST,
            nativeScale = 4,
            isBundled = true
        ),
        UpscaleModel(
            id = "upscayl-standard-4x",
            displayName = "Upscayl Standard",
            description = "Balanced Real-ESRGAN model for everyday photos and graphics.",
            category = ModelCategory.GENERAL,
            nativeScale = 4,
            isBundled = false
        ),
        UpscaleModel(
            id = "high-fidelity-4x",
            displayName = "High Fidelity",
            description = "Preserves fine textures and natural photographic details.",
            category = ModelCategory.PHOTO,
            nativeScale = 4,
            isBundled = false
        ),
        UpscaleModel(
            id = "remacri-4x",
            displayName = "Remacri",
            description = "Crisp, natural sharpness for portraits, architecture, and scenes.",
            category = ModelCategory.PHOTO,
            nativeScale = 4,
            isBundled = false
        ),
        UpscaleModel(
            id = "ultramix-balanced-4x",
            displayName = "Ultramix Balanced",
            description = "Versatile blend for mixed photography and illustrated content.",
            category = ModelCategory.GENERAL,
            nativeScale = 4,
            isBundled = false
        ),
        UpscaleModel(
            id = "ultrasharp-4x",
            displayName = "UltraSharp",
            description = "Maximum edge clarity and micro-contrast enhancement.",
            category = ModelCategory.PHOTO,
            nativeScale = 4,
            isBundled = false
        ),
        UpscaleModel(
            id = "digital-art-4x",
            displayName = "Digital Art",
            description = "Clean lines and smooth gradients for illustrations & concept art.",
            category = ModelCategory.ARTWORK,
            nativeScale = 4,
            isBundled = false
        ),
        UpscaleModel(
            id = "realesr-animevideov3-x2",
            displayName = "Anime Video v3 (2x)",
            description = "Compact 2x model tuned for anime, cel-shaded art, and frames.",
            category = ModelCategory.ANIME,
            nativeScale = 2,
            isBundled = true
        ),
        UpscaleModel(
            id = "realesr-animevideov3-x3",
            displayName = "Anime Video v3 (3x)",
            description = "Compact 3x model tuned for anime, cel-shaded art, and frames.",
            category = ModelCategory.ANIME,
            nativeScale = 3,
            isBundled = true
        ),
        UpscaleModel(
            id = "realesr-animevideov3-x4",
            displayName = "Anime Video v3 (4x)",
            description = "Compact 4x model tuned for anime, cel-shaded art, and frames.",
            category = ModelCategory.ANIME,
            nativeScale = 4,
            isBundled = true
        )
    )

    fun findById(id: String): UpscaleModel =
        models.firstOrNull { it.id == id } ?: models.first()
}

enum class OutputFormat(
    val extension: String,
    val label: String,
    val mimeType: String
) {
    PNG("png", "PNG (Lossless)", "image/png"),
    JPG("jpg", "JPG (Smaller)", "image/jpeg"),
    WEBP("webp", "WEBP (Modern)", "image/webp");

    @Suppress("DEPRECATION")
    fun toCompressFormat(): Bitmap.CompressFormat = when (this) {
        PNG -> Bitmap.CompressFormat.PNG
        JPG -> Bitmap.CompressFormat.JPEG
        WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
    }
}

data class UpscaleSettings(
    val selectedModelId: String = "upscayl-lite-4x",
    val scaleFactor: Int = 4,
    val doubleUpscale: Boolean = false,
    val outputFormat: OutputFormat = OutputFormat.PNG,
    val compressionQuality: Int = 92,
    val customWidth: Int? = null,
    val tileSize: Int = 0, // 0 = Auto
    val ttaMode: Boolean = false
)

enum class BatchStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED
}

data class BatchItem(
    val id: String,
    val uri: Uri,
    val fileName: String,
    val originalWidth: Int = 0,
    val originalHeight: Int = 0,
    val upscaledWidth: Int = 0,
    val upscaledHeight: Int = 0,
    val status: BatchStatus = BatchStatus.PENDING,
    val progress: Float = 0f,
    val outputUri: Uri? = null,
    val errorMessage: String? = null
)
