package com.upscayl.android.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.upscayl.android.model.OutputFormat
import com.upscayl.android.model.UpscaleSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "upscayl_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val MODEL_ID = stringPreferencesKey("model_id")
        val SCALE_FACTOR = intPreferencesKey("scale_factor")
        val DOUBLE_UPSCALE = booleanPreferencesKey("double_upscale")
        val OUTPUT_FORMAT = stringPreferencesKey("output_format")
        val COMPRESSION_QUALITY = intPreferencesKey("compression_quality")
        val CUSTOM_WIDTH = intPreferencesKey("custom_width")
        val TILE_SIZE = intPreferencesKey("tile_size")
        val TTA_MODE = booleanPreferencesKey("tta_mode")
    }

    val settingsFlow: Flow<UpscaleSettings> = context.dataStore.data.map { prefs ->
        val formatName = prefs[Keys.OUTPUT_FORMAT] ?: OutputFormat.PNG.name
        val format = OutputFormat.entries.firstOrNull { it.name == formatName } ?: OutputFormat.PNG
        val customW = prefs[Keys.CUSTOM_WIDTH]?.takeIf { it > 0 }

        UpscaleSettings(
            selectedModelId = prefs[Keys.MODEL_ID] ?: "upscayl-lite-4x",
            scaleFactor = prefs[Keys.SCALE_FACTOR] ?: 4,
            doubleUpscale = prefs[Keys.DOUBLE_UPSCALE] ?: false,
            outputFormat = format,
            compressionQuality = prefs[Keys.COMPRESSION_QUALITY] ?: 92,
            customWidth = customW,
            tileSize = prefs[Keys.TILE_SIZE] ?: 0,
            ttaMode = prefs[Keys.TTA_MODE] ?: false
        )
    }

    suspend fun updateSettings(transform: (UpscaleSettings) -> UpscaleSettings) {
        context.dataStore.edit { prefs ->
            val currentFormat = prefs[Keys.OUTPUT_FORMAT]?.let { name ->
                OutputFormat.entries.firstOrNull { it.name == name }
            } ?: OutputFormat.PNG

            val current = UpscaleSettings(
                selectedModelId = prefs[Keys.MODEL_ID] ?: "upscayl-lite-4x",
                scaleFactor = prefs[Keys.SCALE_FACTOR] ?: 4,
                doubleUpscale = prefs[Keys.DOUBLE_UPSCALE] ?: false,
                outputFormat = currentFormat,
                compressionQuality = prefs[Keys.COMPRESSION_QUALITY] ?: 92,
                customWidth = prefs[Keys.CUSTOM_WIDTH]?.takeIf { it > 0 },
                tileSize = prefs[Keys.TILE_SIZE] ?: 0,
                ttaMode = prefs[Keys.TTA_MODE] ?: false
            )

            val updated = transform(current)
            prefs[Keys.MODEL_ID] = updated.selectedModelId
            prefs[Keys.SCALE_FACTOR] = updated.scaleFactor
            prefs[Keys.DOUBLE_UPSCALE] = updated.doubleUpscale
            prefs[Keys.OUTPUT_FORMAT] = updated.outputFormat.name
            prefs[Keys.COMPRESSION_QUALITY] = updated.compressionQuality
            if (updated.customWidth != null && updated.customWidth > 0) {
                prefs[Keys.CUSTOM_WIDTH] = updated.customWidth
            } else {
                prefs.remove(Keys.CUSTOM_WIDTH)
            }
            prefs[Keys.TILE_SIZE] = updated.tileSize
            prefs[Keys.TTA_MODE] = updated.ttaMode
        }
    }
}
