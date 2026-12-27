package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.CodeFormat
import com.example.model.ScanHistoryItem
import com.example.model.ThemeMode
import com.example.util.Constants
import kotlinx.coroutines.flow.Flow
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
}

class DataStoreLocalStorageService(
    private val context: Context,
) : LocalStorageService {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("felscan_theme_mode")
        val HISTORY_JSON = stringPreferencesKey("felscan_history_items")
        val DEFAULT_PNG_RES = intPreferencesKey("felscan_default_png_res")
        val DEFAULT_QR_COLOR = intPreferencesKey("felscan_default_qr_color")
        val DEFAULT_BARCODE_COLOR = intPreferencesKey("felscan_default_barcode_color")
        val AUTO_FLASHLIGHT = booleanPreferencesKey("felscan_auto_flashlight")
        val VIBRATE_ON_SCAN = booleanPreferencesKey("felscan_vibrate_on_scan")
    }

    override val appSettingsFlow: Flow<AppSettings> = context.felScanDataStore.data.map { prefs ->
        val theme = when (prefs[Keys.THEME_MODE]) {
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.LIGHT
        }
        AppSettings(
            themeMode = theme,
            languageName = "Bahasa Indonesia",
            defaultPngResolution = prefs[Keys.DEFAULT_PNG_RES] ?: 1024,
            defaultQrColorArgb = prefs[Keys.DEFAULT_QR_COLOR] ?: 0xFF0F172A.toInt(),
            defaultBarcodeColorArgb = prefs[Keys.DEFAULT_BARCODE_COLOR] ?: 0xFF0F172A.toInt(),
            autoFlashlight = prefs[Keys.AUTO_FLASHLIGHT] ?: false,
            vibrateOnScan = prefs[Keys.VIBRATE_ON_SCAN] ?: true,
        )
    }

    override val themeModeFlow: Flow<ThemeMode> = appSettingsFlow.map { it.themeMode }

    override val historyItemsFlow: Flow<List<ScanHistoryItem>> = context.felScanDataStore.data.map { prefs ->
        val raw = prefs[Keys.HISTORY_JSON].orEmpty()
        decodeHistoryJson(raw).take(Constants.MAX_HISTORY_ITEMS)
    }

    override suspend fun saveThemeMode(mode: ThemeMode) {
        context.felScanDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    override suspend fun saveAppSettings(settings: AppSettings) {
        context.felScanDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.DEFAULT_PNG_RES] = settings.defaultPngResolution
            prefs[Keys.DEFAULT_QR_COLOR] = settings.defaultQrColorArgb
            prefs[Keys.DEFAULT_BARCODE_COLOR] = settings.defaultBarcodeColorArgb
            prefs[Keys.AUTO_FLASHLIGHT] = settings.autoFlashlight
            prefs[Keys.VIBRATE_ON_SCAN] = settings.vibrateOnScan
        }
    }

    override suspend fun saveHistoryItems(items: List<ScanHistoryItem>) {
        val capped = items.take(Constants.MAX_HISTORY_ITEMS)
        context.felScanDataStore.edit { prefs ->
            prefs[Keys.HISTORY_JSON] = encodeHistoryJson(capped)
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
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
