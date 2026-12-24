package com.upscayl.android.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.upscayl.android.data.ImageRepository
import com.upscayl.android.data.SettingsRepository
import com.upscayl.android.engine.HybridUpscaleEngine
import com.upscayl.android.model.BatchItem
import com.upscayl.android.model.BatchStatus
import com.upscayl.android.model.OutputFormat
import com.upscayl.android.model.UpscaleSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class SingleUpscaleUiState(
    val selectedUri: Uri? = null,
    val fileName: String = "",
    val originalBitmap: Bitmap? = null,
    val upscaledBitmap: Bitmap? = null,
    val isProcessing: Boolean = false,
    val progress: Float = 0f,
    val savedUri: Uri? = null,
    val statusMessage: String? = null
)

data class BatchUpscaleUiState(
    val items: List<BatchItem> = emptyList(),
    val isRunning: Boolean = false,
    val currentIndex: Int = 0,
    val statusMessage: String? = null
)

class UpscaylViewModel(application: Application) : AndroidViewModel(application) {

    private val imageRepo = ImageRepository(application)
    private val settingsRepo = SettingsRepository(application)
    private val engine = HybridUpscaleEngine()

    val engineName: String get() = engine.engineName

    val settings: StateFlow<UpscaleSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UpscaleSettings()
    )

    private val _singleState = MutableStateFlow(SingleUpscaleUiState())
    val singleState: StateFlow<SingleUpscaleUiState> = _singleState.asStateFlow()

    private val _batchState = MutableStateFlow(BatchUpscaleUiState())
    val batchState: StateFlow<BatchUpscaleUiState> = _batchState.asStateFlow()

    private var singleJob: Job? = null
    private var batchJob: Job? = null

    init {
        viewModelScope.launch {
            imageRepo.ensureBundledModelsCopied()
        }
    }

    fun selectSingleImage(uri: Uri) {
        singleJob?.cancel()
        viewModelScope.launch {
            val name = imageRepo.getFileName(uri)
            val bmp = imageRepo.loadBitmap(uri)
            _singleState.update {
                SingleUpscaleUiState(
                    selectedUri = uri,
                    fileName = name,
                    originalBitmap = bmp,
                    statusMessage = if (bmp == null) "Could not decode selected image." else null
                )
            }
        }
    }

    fun startSingleUpscale() {
        val current = _singleState.value
        val input = current.originalBitmap ?: return
        singleJob?.cancel()
        singleJob = viewModelScope.launch {
            _singleState.update {
                it.copy(
                    isProcessing = true,
                    progress = 0f,
                    upscaledBitmap = null,
                    savedUri = null,
                    statusMessage = "Upscaling with ${engine.engineName}..."
                )
            }
            try {
                val result = engine.upscale(
                    context = getApplication(),
                    input = input,
                    settings = settings.value,
                    onProgress = { p ->
                        _singleState.update { it.copy(progress = p) }
                    }
                )
                _singleState.update {
                    it.copy(
                        isProcessing = false,
                        progress = 1f,
                        upscaledBitmap = result,
                        statusMessage = "Done! ${result.width}×${result.height}px"
                    )
                }
            } catch (_: CancellationException) {
                _singleState.update {
                    it.copy(isProcessing = false, progress = 0f, statusMessage = "Upscaling cancelled.")
                }
            } catch (e: Exception) {
                _singleState.update {
                    it.copy(isProcessing = false, progress = 0f, statusMessage = "Error: ${e.message}")
                }
            }
        }
    }

    fun cancelSingleUpscale() {
        singleJob?.cancel()
    }

    fun saveSingleUpscaled() {
        val current = _singleState.value
        val bmp = current.upscaledBitmap ?: return
        val cfg = settings.value
        viewModelScope.launch {
            try {
                val uri = imageRepo.saveBitmapToGallery(
                    bitmap = bmp,
                    baseName = current.fileName.ifBlank { "upscayl_image" },
                    format = cfg.outputFormat,
                    quality = cfg.compressionQuality
                )
                _singleState.update {
                    it.copy(
                        savedUri = uri,
                        statusMessage = if (uri != null) {
                            "Saved to Pictures/Upscayl (${cfg.outputFormat.extension.uppercase()})"
                        } else {
                            "Failed to save image."
                        }
                    )
                }
            } catch (e: Exception) {
                _singleState.update { it.copy(statusMessage = "Save error: ${e.message}") }
            }
        }
    }

    fun addBatchImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val newItems = uris.map { uri ->
                val name = imageRepo.getFileName(uri)
                BatchItem(
                    id = UUID.randomUUID().toString(),
                    uri = uri,
                    fileName = name
                )
            }
            _batchState.update { state ->
                state.copy(
                    items = state.items + newItems,
                    statusMessage = "${newItems.size} image(s) added to queue."
                )
            }
        }
    }

    fun removeBatchItem(id: String) {
        if (_batchState.value.isRunning) return
        _batchState.update { state ->
            state.copy(items = state.items.filterNot { it.id == id })
        }
    }

    fun clearBatchQueue() {
        if (_batchState.value.isRunning) return
        _batchState.update { BatchUpscaleUiState() }
    }

    fun startBatchUpscale() {
        val currentItems = _batchState.value.items
        if (currentItems.isEmpty() || _batchState.value.isRunning) return
        val cfg = settings.value

        batchJob?.cancel()
        batchJob = viewModelScope.launch {
            _batchState.update { it.copy(isRunning = true, statusMessage = "Starting batch upscale...") }

            for (index in currentItems.indices) {
                val item = _batchState.value.items.getOrNull(index) ?: continue
                if (item.status == BatchStatus.COMPLETED) continue

                updateBatchItem(item.id) {
                    it.copy(status = BatchStatus.PROCESSING, progress = 0.05f, errorMessage = null)
                }
                _batchState.update { it.copy(currentIndex = index) }

                try {
                    val bmp = imageRepo.loadBitmap(item.uri)
                        ?: throw IllegalStateException("Unable to decode image")
                    updateBatchItem(item.id) {
                        it.copy(originalWidth = bmp.width, originalHeight = bmp.height)
                    }

                    val upscaled = engine.upscale(
                        context = getApplication(),
                        input = bmp,
                        settings = cfg,
                        onProgress = { p ->
                            updateBatchItem(item.id) { it.copy(progress = p) }
                        }
                    )
                    bmp.recycle()

                    val savedUri = imageRepo.saveBitmapToGallery(
                        bitmap = upscaled,
                        baseName = item.fileName,
                        format = cfg.outputFormat,
                        quality = cfg.compressionQuality
                    )
                    val outW = upscaled.width
                    val outH = upscaled.height
                    upscaled.recycle()

                    updateBatchItem(item.id) {
                        it.copy(
                            status = BatchStatus.COMPLETED,
                            progress = 1f,
                            upscaledWidth = outW,
                            upscaledHeight = outH,
                            outputUri = savedUri
                        )
                    }
                } catch (e: CancellationException) {
                    updateBatchItem(item.id) {
                        it.copy(status = BatchStatus.PENDING, progress = 0f)
                    }
                    throw e
                } catch (e: Exception) {
                    updateBatchItem(item.id) {
                        it.copy(
                            status = BatchStatus.FAILED,
                            progress = 0f,
                            errorMessage = e.message ?: "Unknown error"
                        )
                    }
                }
            }

            _batchState.update {
                it.copy(
                    isRunning = false,
                    statusMessage = "Batch complete! Saved to Pictures/Upscayl."
                )
            }
        }
    }

    fun cancelBatchUpscale() {
        batchJob?.cancel()
        _batchState.update {
            it.copy(isRunning = false, statusMessage = "Batch cancelled.")
        }
    }

    private fun updateBatchItem(id: String, transform: (BatchItem) -> BatchItem) {
        _batchState.update { state ->
            state.copy(items = state.items.map { if (it.id == id) transform(it) else it })
        }
    }

    fun selectModel(modelId: String) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(selectedModelId = modelId) }
        }
    }

    fun setScaleFactor(scale: Int) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(scaleFactor = scale.coerceIn(2, 4)) }
        }
    }

    fun setDoubleUpscale(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(doubleUpscale = enabled) }
        }
    }

    fun setOutputFormat(format: OutputFormat) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(outputFormat = format) }
        }
    }

    fun setCompressionQuality(quality: Int) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(compressionQuality = quality.coerceIn(10, 100)) }
        }
    }

    fun setCustomWidth(width: Int?) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(customWidth = width) }
        }
    }

    fun setTileSize(tileSize: Int) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(tileSize = tileSize) }
        }
    }

    fun setTtaMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(ttaMode = enabled) }
        }
    }
}
