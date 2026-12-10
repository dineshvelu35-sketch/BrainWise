package com.brainwise.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.ds by preferencesDataStore("brainwise_settings")

/** theme: 0 = system, 1 = light, 2 = dark */
data class AppSettings(
    val theme: Int = 0,
    val dailyLimit: Int = 50,
    val blockMode: Boolean = false,
    val overlay: Boolean = true,
    val haptics: Boolean = true,
    val reminders: Boolean = true,
    val focusSessions: Int = 0,
)

class SettingsStore(private val ctx: Context) {
    private object K {
        val theme = intPreferencesKey("theme")
        val limit = intPreferencesKey("limit")
        val block = booleanPreferencesKey("block")
        val overlay = booleanPreferencesKey("overlay")
        val haptics = booleanPreferencesKey("haptics")
        val reminders = booleanPreferencesKey("reminders")
        val focus = intPreferencesKey("focus")
    }

    val flow: Flow<AppSettings> = ctx.ds.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { p ->
            AppSettings(
                theme = p[K.theme] ?: 0,
                dailyLimit = p[K.limit] ?: 50,
                blockMode = p[K.block] ?: false,
                overlay = p[K.overlay] ?: true,
                haptics = p[K.haptics] ?: true,
                reminders = p[K.reminders] ?: true,
                focusSessions = p[K.focus] ?: 0,
            )
        }

    suspend fun setTheme(v: Int) { ctx.ds.edit { it[K.theme] = v } }
    suspend fun setLimit(v: Int) { ctx.ds.edit { it[K.limit] = v } }
    suspend fun setBlock(v: Boolean) { ctx.ds.edit { it[K.block] = v } }
    suspend fun setOverlay(v: Boolean) { ctx.ds.edit { it[K.overlay] = v } }
    suspend fun setHaptics(v: Boolean) { ctx.ds.edit { it[K.haptics] = v } }
    suspend fun setReminders(v: Boolean) { ctx.ds.edit { it[K.reminders] = v } }
    suspend fun addFocusSession() { ctx.ds.edit { it[K.focus] = (it[K.focus] ?: 0) + 1 } }
}
