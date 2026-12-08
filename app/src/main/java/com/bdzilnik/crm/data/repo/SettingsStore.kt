package com.bdzilnik.crm.data.repo

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

data class CachedRate(val rate: Double, val date: String)

/** Налаштування застосунку (Jetpack DataStore, ТЗ розд. 3). */
class SettingsStore(private val context: Context) {
    private val darkKey = booleanPreferencesKey("dark_theme")
    private val rateKey = doublePreferencesKey("usd_rate")
    private val rateDateKey = stringPreferencesKey("usd_rate_date")

    /** За замовчуванням — темна тема (вимога ТЗ). */
    val darkTheme: Flow<Boolean> = context.dataStore.data.map { it[darkKey] ?: true }

    suspend fun setDarkTheme(dark: Boolean) {
        context.dataStore.edit { it[darkKey] = dark }
    }

    suspend fun cachedRate(): CachedRate? {
        val p = context.dataStore.data.first()
        val r = p[rateKey] ?: return null
        return CachedRate(r, p[rateDateKey] ?: "")
    }

    suspend fun saveRate(rate: Double, date: String) {
        context.dataStore.edit {
            it[rateKey] = rate
            it[rateDateKey] = date
        }
    }
}
