package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.BatchDuplicatePolicy
import com.example.model.CodeFormat
import com.example.model.DetectedBarcodeFormat
import com.example.model.HistorySource
import com.example.model.LiquidGlassThemePreset
import com.example.model.ScanHistoryItem
import com.example.model.ThemeAppearanceMode
import com.example.model.ThemeCustomizationSettings
import com.example.model.ThemeMode
import com.example.util.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.felScanDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "felscan_local_store"
)

interface LocalStorageService {
    val themeModeFlow: Flow<ThemeMode>
    val appSettingsFlow: Flow<AppSettings>
    val historyItemsFlow: Flow<List<ScanHistoryItem>>

    suspend fun saveThemeMode(mode: ThemeMode)
    suspend fun saveAppSettings(settings: AppSettings)
    suspend fun saveHistoryItems(items: List<ScanHistoryItem>)
    suspend fun clearAll()

    suspend fun isLegacyHistoryMigrated(): Boolean = true
    suspend fun markLegacyHistoryMigrated() {}
}

class DataStoreLocalStorageService(
    private val context: Context,
) : LocalStorageService {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("felscan_theme_mode")
        val HISTORY_JSON = stringPreferencesKey("felscan_history_items")
        val LEGACY_HISTORY_MIGRATED = booleanPreferencesKey("felscan_legacy_history_migrated_v2")
        val DEFAULT_PNG_RES = intPreferencesKey("felscan_default_png_res")
        val DEFAULT_QR_COLOR = intPreferencesKey("felscan_default_qr_color")
        val DEFAULT_BARCODE_COLOR = intPreferencesKey("felscan_default_barcode_color")
        val AUTO_FLASHLIGHT = booleanPreferencesKey("felscan_auto_flashlight")
        val VIBRATE_ON_SCAN = booleanPreferencesKey("felscan_vibrate_on_scan")
        val SOUND_ON_SCAN = booleanPreferencesKey("felscan_sound_on_scan")
        val CONTINUOUS_COOLDOWN_MS = longPreferencesKey("felscan_continuous_cooldown_ms")
        val BATCH_DUPLICATE_POLICY = stringPreferencesKey("felscan_batch_duplicate_policy")

        // Phase 4 history retention & capacity
        val HISTORY_MAX_RECORDS = intPreferencesKey("felscan_history_max_records")
        val HISTORY_RETENTION_DAYS = intPreferencesKey("felscan_history_retention_days")
        val HISTORY_AUTO_CLEANUP = booleanPreferencesKey("felscan_history_auto_cleanup")

        // Phase 4 custom Liquid Glass theme engine
        val THEME_PRESET = stringPreferencesKey("felscan_theme_preset")
        val THEME_APPEARANCE = stringPreferencesKey("felscan_theme_appearance")
        val THEME_CUSTOM_PRIMARY = intPreferencesKey("felscan_theme_custom_primary")
        val THEME_CUSTOM_ACCENT = intPreferencesKey("felscan_theme_custom_accent")
        val THEME_CUSTOM_BG = intPreferencesKey("felscan_theme_custom_bg")
        val THEME_GLASS_ALPHA = floatPreferencesKey("felscan_theme_glass_alpha")
        val THEME_BLUR_INTENSITY = floatPreferencesKey("felscan_theme_blur_intensity")
        val THEME_CORNER_RADIUS = floatPreferencesKey("felscan_theme_corner_radius")
        val THEME_TEXT_SCALE = floatPreferencesKey("felscan_theme_text_scale")
        val THEME_ANIMATIONS_ENABLED = booleanPreferencesKey("felscan_theme_animations_enabled")
        val THEME_REDUCED_MOTION = booleanPreferencesKey("felscan_theme_reduced_motion")
    }

    override val appSettingsFlow: Flow<AppSettings> = context.felScanDataStore.data.map { prefs ->
        val legacyThemeMode = when (prefs[Keys.THEME_MODE]) {
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.LIGHT
        }
        val preset = prefs[Keys.THEME_PRESET]?.let { raw ->
            runCatching { LiquidGlassThemePreset.valueOf(raw) }.getOrNull()
        } ?: if (legacyThemeMode == ThemeMode.DARK) {
            LiquidGlassThemePreset.DARK_GLASS
        } else {
            LiquidGlassThemePreset.LIGHT_GLASS
        }
        val appearance = prefs[Keys.THEME_APPEARANCE]?.let { raw ->
            runCatching { ThemeAppearanceMode.valueOf(raw) }.getOrNull()
        } ?: if (legacyThemeMode == ThemeMode.DARK) {
            ThemeAppearanceMode.DARK
        } else {
            ThemeAppearanceMode.LIGHT
        }
        val effectiveThemeMode = if (appearance == ThemeAppearanceMode.DARK) ThemeMode.DARK else ThemeMode.LIGHT

        val batchPolicy = when (prefs[Keys.BATCH_DUPLICATE_POLICY]) {
            BatchDuplicatePolicy.KEEP_ALL.name -> BatchDuplicatePolicy.KEEP_ALL
            else -> BatchDuplicatePolicy.REMOVE_DUPLICATES
        }
        val themeCustomization = ThemeCustomizationSettings(
            preset = preset,
            appearanceMode = appearance,
            customPrimaryColorArgb = prefs[Keys.THEME_CUSTOM_PRIMARY],
            customAccentColorArgb = prefs[Keys.THEME_CUSTOM_ACCENT],
            customBackgroundColorArgb = prefs[Keys.THEME_CUSTOM_BG],
            glassAlpha = (prefs[Keys.THEME_GLASS_ALPHA] ?: 0.78f).coerceIn(0.35f, 0.96f),
            blurIntensity = (prefs[Keys.THEME_BLUR_INTENSITY] ?: 0.55f).coerceIn(0f, 1f),
            cornerRadiusDp = (prefs[Keys.THEME_CORNER_RADIUS] ?: 22f).coerceIn(12f, 32f),
            textScale = (prefs[Keys.THEME_TEXT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.25f),
            animationsEnabled = prefs[Keys.THEME_ANIMATIONS_ENABLED] ?: true,
            reducedMotion = prefs[Keys.THEME_REDUCED_MOTION] ?: false,
        )

        AppSettings(
            themeMode = effectiveThemeMode,
            languageName = "Bahasa Indonesia",
            defaultPngResolution = prefs[Keys.DEFAULT_PNG_RES] ?: 1024,
            defaultQrColorArgb = prefs[Keys.DEFAULT_QR_COLOR] ?: 0xFF0F172A.toInt(),
            defaultBarcodeColorArgb = prefs[Keys.DEFAULT_BARCODE_COLOR] ?: 0xFF0F172A.toInt(),
            autoFlashlight = prefs[Keys.AUTO_FLASHLIGHT] ?: false,
            vibrateOnScan = prefs[Keys.VIBRATE_ON_SCAN] ?: true,
            soundOnScan = prefs[Keys.SOUND_ON_SCAN] ?: false,
            continuousCooldownMs = prefs[Keys.CONTINUOUS_COOLDOWN_MS] ?: Constants.DEFAULT_CONTINUOUS_COOLDOWN_MS,
            batchDuplicatePolicy = batchPolicy,
            historyMaxRecords = (prefs[Keys.HISTORY_MAX_RECORDS] ?: 0).coerceAtLeast(0),
            historyRetentionDays = (prefs[Keys.HISTORY_RETENTION_DAYS] ?: 0).coerceAtLeast(0),
            historyAutoCleanup = prefs[Keys.HISTORY_AUTO_CLEANUP] ?: false,
            themeCustomization = themeCustomization,
        )
    }

    override val themeModeFlow: Flow<ThemeMode> = appSettingsFlow.map { it.themeMode }

    override val historyItemsFlow: Flow<List<ScanHistoryItem>> = context.felScanDataStore.data.map { prefs ->
        val raw = prefs[Keys.HISTORY_JSON].orEmpty()
        decodeHistoryJson(raw)
    }

    override suspend fun saveThemeMode(mode: ThemeMode) {
        context.felScanDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
            val nextAppearance = if (mode == ThemeMode.DARK) ThemeAppearanceMode.DARK else ThemeAppearanceMode.LIGHT
            prefs[Keys.THEME_APPEARANCE] = nextAppearance.name
            val currentPreset = prefs[Keys.THEME_PRESET]?.let { raw ->
                runCatching { LiquidGlassThemePreset.valueOf(raw) }.getOrNull()
            }
            if (currentPreset == null ||
                currentPreset == LiquidGlassThemePreset.LIGHT_GLASS ||
                currentPreset == LiquidGlassThemePreset.DARK_GLASS
            ) {
                prefs[Keys.THEME_PRESET] = if (mode == ThemeMode.DARK) {
                    LiquidGlassThemePreset.DARK_GLASS.name
                } else {
                    LiquidGlassThemePreset.LIGHT_GLASS.name
                }
            }
        }
    }

    override suspend fun saveAppSettings(settings: AppSettings) {
        context.felScanDataStore.edit { prefs ->
            val tc = settings.themeCustomization
            val syncedThemeMode = if (tc.appearanceMode == ThemeAppearanceMode.DARK) {
                ThemeMode.DARK
            } else {
                ThemeMode.LIGHT
            }
            prefs[Keys.THEME_MODE] = syncedThemeMode.name
            prefs[Keys.DEFAULT_PNG_RES] = settings.defaultPngResolution
            prefs[Keys.DEFAULT_QR_COLOR] = settings.defaultQrColorArgb
            prefs[Keys.DEFAULT_BARCODE_COLOR] = settings.defaultBarcodeColorArgb
            prefs[Keys.AUTO_FLASHLIGHT] = settings.autoFlashlight
            prefs[Keys.VIBRATE_ON_SCAN] = settings.vibrateOnScan
            prefs[Keys.SOUND_ON_SCAN] = settings.soundOnScan
            prefs[Keys.CONTINUOUS_COOLDOWN_MS] = settings.continuousCooldownMs
            prefs[Keys.BATCH_DUPLICATE_POLICY] = settings.batchDuplicatePolicy.name

            prefs[Keys.HISTORY_MAX_RECORDS] = settings.historyMaxRecords.coerceAtLeast(0)
            prefs[Keys.HISTORY_RETENTION_DAYS] = settings.historyRetentionDays.coerceAtLeast(0)
            prefs[Keys.HISTORY_AUTO_CLEANUP] = settings.historyAutoCleanup

            prefs[Keys.THEME_PRESET] = tc.preset.name
            prefs[Keys.THEME_APPEARANCE] = tc.appearanceMode.name
            if (tc.customPrimaryColorArgb != null) {
                prefs[Keys.THEME_CUSTOM_PRIMARY] = tc.customPrimaryColorArgb
            } else {
                prefs.remove(Keys.THEME_CUSTOM_PRIMARY)
            }
            if (tc.customAccentColorArgb != null) {
                prefs[Keys.THEME_CUSTOM_ACCENT] = tc.customAccentColorArgb
            } else {
                prefs.remove(Keys.THEME_CUSTOM_ACCENT)
            }
            if (tc.customBackgroundColorArgb != null) {
                prefs[Keys.THEME_CUSTOM_BG] = tc.customBackgroundColorArgb
            } else {
                prefs.remove(Keys.THEME_CUSTOM_BG)
            }
            prefs[Keys.THEME_GLASS_ALPHA] = tc.glassAlpha.coerceIn(0.35f, 0.96f)
            prefs[Keys.THEME_BLUR_INTENSITY] = tc.blurIntensity.coerceIn(0f, 1f)
            prefs[Keys.THEME_CORNER_RADIUS] = tc.cornerRadiusDp.coerceIn(12f, 32f)
            prefs[Keys.THEME_TEXT_SCALE] = tc.textScale.coerceIn(0.85f, 1.25f)
            prefs[Keys.THEME_ANIMATIONS_ENABLED] = tc.animationsEnabled
            prefs[Keys.THEME_REDUCED_MOTION] = tc.reducedMotion
        }
    }

    override suspend fun saveHistoryItems(items: List<ScanHistoryItem>) {
        context.felScanDataStore.edit { prefs ->
            prefs[Keys.HISTORY_JSON] = encodeHistoryJson(items)
        }
    }

    override suspend fun isLegacyHistoryMigrated(): Boolean {
        return context.felScanDataStore.data.first()[Keys.LEGACY_HISTORY_MIGRATED] ?: false
    }

    override suspend fun markLegacyHistoryMigrated() {
        context.felScanDataStore.edit { prefs ->
            prefs[Keys.LEGACY_HISTORY_MIGRATED] = true
        }
    }

    override suspend fun clearAll() {
        context.felScanDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private fun encodeHistoryJson(items: List<ScanHistoryItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("content", item.content)
                put("format", item.format.name)
                put("categoryLabel", item.categoryLabel)
                put("createdAtEpochMs", item.createdAtEpochMs)
                put("formattedTime", item.formattedTime)
                put("fieldCount", item.fieldCount)
                put("parsingSummary", item.parsingSummary)
                put("detailedFormat", item.detailedFormat?.name ?: "")
                put("source", item.source.name)
                put("sessionId", item.sessionId ?: "")
                put("isFavorite", item.isFavorite)
                put("folderId", item.folderId ?: "")
                put("notes", item.notes)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeHistoryJson(raw: String): List<ScanHistoryItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val formatName = obj.optString("format", CodeFormat.QR_CODE.name)
                    val format = runCatching { CodeFormat.valueOf(formatName) }
                        .getOrDefault(CodeFormat.QR_CODE)
                    val detailed = obj.optString("detailedFormat", "").takeIf { it.isNotBlank() }?.let { name ->
                        runCatching { DetectedBarcodeFormat.valueOf(name) }.getOrNull()
                    }
                    val source = obj.optString("source", HistorySource.CAMERA.name).let { name ->
                        runCatching { HistorySource.valueOf(name) }.getOrDefault(HistorySource.CAMERA)
                    }
                    add(
                        ScanHistoryItem(
                            id = obj.optString("id"),
                            content = obj.optString("content"),
                            format = format,
                            categoryLabel = obj.optString("categoryLabel", "Teks"),
                            createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L),
                            formattedTime = obj.optString("formattedTime", "-"),
                            fieldCount = obj.optInt("fieldCount", 0),
                            parsingSummary = obj.optString("parsingSummary", "Raw teks"),
                            detailedFormat = detailed,
                            source = source,
                            sessionId = obj.optString("sessionId", "").takeIf { it.isNotBlank() },
                            isFavorite = obj.optBoolean("isFavorite", false),
                            folderId = obj.optString("folderId", "").takeIf { it.isNotBlank() },
                            notes = obj.optString("notes", ""),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
