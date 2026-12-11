package com.brainwise.app.data

import android.content.Context
import android.content.Intent
import android.telecom.TelecomManager
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.ds by preferencesDataStore("brainwise_settings")

/**
 * theme = palette id: 0 Cream & Black (bright), 1 White & Dark Pink (bright), 2 Forest Green (dark), 3 Black & Beige (dark).
 * bubbleHidden = the user double-tapped the bubble away; it stays hidden until restored from the notification or Settings.
 */
data class AppSettings(
    val theme: Int = 0,
    val dailyLimit: Int = 50,
    val blockMode: Boolean = false,
    val overlay: Boolean = true,
    val haptics: Boolean = true,
    val reminders: Boolean = true,
    val focusSessions: Int = 0,
    val bubble: Boolean = false,
    val bubbleHidden: Boolean = false,
    val focusEnd: Long = 0L,
    val focusMin: Int = 25,
    val blocked: Set<String> = Distractions.preset,
)

object Distractions {
    val preset = setOf(
        "com.instagram.android", "com.facebook.katana", "com.facebook.lite", "com.snapchat.android",
        "com.google.android.youtube", "com.pubg.imobile", "com.dts.freefireth", "com.dts.freefiremax",
        "com.zhiliaoapp.musically", "com.twitter.android", "com.reddit.frontpage", "com.netflix.mediaclient",
    )

    /** Apps that are never blocked: this app, phone/emergency, system UI, settings and the home launcher. */
    fun essential(ctx: Context): Set<String> {
        val s = mutableSetOf(
            ctx.packageName, "com.android.dialer", "com.google.android.dialer", "com.samsung.android.dialer",
            "com.android.phone", "com.android.emergency", "com.android.systemui", "com.android.settings",
            "com.android.server.telecom",
        )
        try { ctx.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let { s += it } } catch (_: Exception) { }
        try {
            ctx.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                ?.activityInfo?.packageName?.let { s += it }
        } catch (_: Exception) { }
        return s
    }
}

class SettingsStore(private val ctx: Context) {
    private object K {
        val theme = intPreferencesKey("theme_id")
        val limit = intPreferencesKey("limit")
        val block = booleanPreferencesKey("block")
        val overlay = booleanPreferencesKey("overlay")
        val haptics = booleanPreferencesKey("haptics")
        val reminders = booleanPreferencesKey("reminders")
        val focus = intPreferencesKey("focus")
        val bubble = booleanPreferencesKey("bubble")
        val bubbleHidden = booleanPreferencesKey("bubble_hidden")
        val focusEnd = longPreferencesKey("focus_end")
        val focusMin = intPreferencesKey("focus_min")
        val blocked = stringSetPreferencesKey("blocked")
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
                bubble = p[K.bubble] ?: false,
                bubbleHidden = p[K.bubbleHidden] ?: false,
                focusEnd = p[K.focusEnd] ?: 0L,
                focusMin = p[K.focusMin] ?: 25,
                blocked = p[K.blocked] ?: Distractions.preset,
            )
        }

    suspend fun setTheme(v: Int) { ctx.ds.edit { it[K.theme] = v } }
    suspend fun setLimit(v: Int) { ctx.ds.edit { it[K.limit] = v } }
    suspend fun setBlock(v: Boolean) { ctx.ds.edit { it[K.block] = v } }
    suspend fun setOverlay(v: Boolean) { ctx.ds.edit { it[K.overlay] = v } }
    suspend fun setHaptics(v: Boolean) { ctx.ds.edit { it[K.haptics] = v } }
    suspend fun setReminders(v: Boolean) { ctx.ds.edit { it[K.reminders] = v } }
    suspend fun addFocusSession() { ctx.ds.edit { it[K.focus] = (it[K.focus] ?: 0) + 1 } }
    suspend fun setBubble(v: Boolean) { ctx.ds.edit { it[K.bubble] = v } }
    suspend fun setBubbleHidden(v: Boolean) { ctx.ds.edit { it[K.bubbleHidden] = v } }
    suspend fun setBlocked(v: Set<String>) { ctx.ds.edit { it[K.blocked] = v } }
    suspend fun startFocus(minutes: Int) {
        ctx.ds.edit { it[K.focusMin] = minutes; it[K.focusEnd] = System.currentTimeMillis() + minutes * 60_000L }
    }
    suspend fun endFocus(completed: Boolean) {
        ctx.ds.edit {
            it[K.focusEnd] = 0L
            if (completed) it[K.focus] = (it[K.focus] ?: 0) + 1
        }
    }
}
