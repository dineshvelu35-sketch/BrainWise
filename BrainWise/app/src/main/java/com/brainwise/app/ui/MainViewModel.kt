package com.brainwise.app.ui

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.brainwise.app.BrainWiseApp
import com.brainwise.app.data.AppSettings
import com.brainwise.app.data.DailyCount
import com.brainwise.app.service.startBubble
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val a = app as BrainWiseApp

    /** False until the saved settings (and theme) have been read, so the splash can wait for them. */
    val ready = MutableStateFlow(false)
    val settings: StateFlow<AppSettings> =
        a.store.flow.onEach { ready.value = true }.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val rows: StateFlow<List<DailyCount>?> =
        a.db.dao().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setTheme(v: Int) = viewModelScope.launch { a.store.setTheme(v) }
    fun setLimit(v: Int) = viewModelScope.launch { a.store.setLimit(v) }
    fun setBlock(v: Boolean) = viewModelScope.launch { a.store.setBlock(v) }
    fun setOverlay(v: Boolean) = viewModelScope.launch { a.store.setOverlay(v) }
    fun setHaptics(v: Boolean) = viewModelScope.launch { a.store.setHaptics(v) }
    fun setReminders(v: Boolean) = viewModelScope.launch { a.store.setReminders(v) }
    fun clearData() = viewModelScope.launch { a.db.dao().clear() }
    fun setBubble(on: Boolean) = viewModelScope.launch {
        a.store.setBubble(on)
        if (on) { a.store.setBubbleHidden(false); startBubble(a) }
    }
    fun showBubbleAgain() = viewModelScope.launch { a.store.setBubbleHidden(false); startBubble(a) }
    fun setBlocked(v: Set<String>) = viewModelScope.launch { a.store.setBlocked(v) }
    fun startFocus(min: Int) = viewModelScope.launch { a.store.startFocus(min) }
    fun finishFocus() = viewModelScope.launch { a.store.endFocus(true) }
    fun endFocusEarly() = viewModelScope.launch { a.store.endFocus(false) }

    // ---- Focus / Pomodoro ----
    val focusMinutes = MutableStateFlow(25)
    val focusLeft = MutableStateFlow(25 * 60)
    val focusRunning = MutableStateFlow(false)
    val focusDone = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var focusJob: Job? = null

    fun pickMinutes(m: Int) {
        if (focusRunning.value) return
        focusMinutes.value = m
        focusLeft.value = m * 60
    }

    fun startFocus() {
        if (focusRunning.value) return
        focusRunning.value = true
        focusJob = viewModelScope.launch {
            while (focusLeft.value > 0) {
                delay(1000)
                focusLeft.value = focusLeft.value - 1
            }
            focusRunning.value = false
            a.store.addFocusSession()
            focusLeft.value = focusMinutes.value * 60
            focusDone.tryEmit(Unit)
        }
    }

    fun pauseFocus() {
        focusJob?.cancel()
        focusRunning.value = false
    }

    fun resetFocus() {
        focusJob?.cancel()
        focusRunning.value = false
        focusLeft.value = focusMinutes.value * 60
    }

    // ---- Export ----
    fun export(uri: Uri, json: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val data = a.db.dao().all()
            val text = if (json) {
                val arr = JSONArray()
                data.forEach { arr.put(JSONObject().put("date", it.date).put("platform", it.platform).put("count", it.count)) }
                arr.toString(2)
            } else {
                "date,platform,count\n" + data.joinToString("\n") { "${it.date},${it.platform},${it.count}" }
            }
            val ok = try {
                a.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                true
            } catch (e: Exception) { false }
            withContext(Dispatchers.Main) {
                Toast.makeText(a, if (ok) "Export saved" else "Export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
