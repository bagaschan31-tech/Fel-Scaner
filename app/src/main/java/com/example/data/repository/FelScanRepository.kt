package com.example.data.repository

import com.example.data.local.LocalStorageService
import com.example.model.AppSettings
import com.example.model.ScanHistoryItem
import com.example.model.ThemeMode
import com.example.util.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class FelScanRepository(
    private val localStorage: LocalStorageService,
) {
    val themeMode: Flow<ThemeMode> = localStorage.themeModeFlow
    val appSettings: Flow<AppSettings> = localStorage.appSettingsFlow
    val historyItems: Flow<List<ScanHistoryItem>> = localStorage.historyItemsFlow

    suspend fun setThemeMode(mode: ThemeMode) {
        localStorage.saveThemeMode(mode)
    }

    suspend fun toggleThemeMode(current: ThemeMode): ThemeMode {
        val next = if (current == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
        localStorage.saveThemeMode(next)
        return next
    }

    suspend fun updateAppSettings(settings: AppSettings) {
        localStorage.saveAppSettings(settings)
    }

    suspend fun addHistoryRecord(item: ScanHistoryItem) {
        val existing = localStorage.historyItemsFlow.first()
        val updated = (listOf(item) + existing.filterNot { it.id == item.id })
            .take(Constants.MAX_HISTORY_ITEMS)
        localStorage.saveHistoryItems(updated)
    }

    suspend fun deleteHistoryRecord(id: String) {
        val existing = localStorage.historyItemsFlow.first()
        localStorage.saveHistoryItems(existing.filterNot { it.id == id })
    }

    suspend fun clearHistory() {
        localStorage.saveHistoryItems(emptyList())
    }

    suspend fun resetLocalPreferences() {
        localStorage.clearAll()
    }
}
