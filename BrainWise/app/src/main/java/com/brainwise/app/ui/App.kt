package com.brainwise.app.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import com.brainwise.app.service.startBubble
import androidx.compose.runtime.LaunchedEffect
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.brainwise.app.data.AppSettings
import com.brainwise.app.data.DailyCount
import com.brainwise.app.data.summarize

fun isServiceEnabled(ctx: Context): Boolean {
    val enabled = AndroidSettings.Secure.getString(ctx.contentResolver, AndroidSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
    return enabled.contains(ctx.packageName) && enabled.contains("ReelAccessibilityService")
}

fun openAccessibilitySettings(ctx: Context) {
    ctx.startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
fun rememberServiceEnabled(): State<Boolean> {
    val ctx = LocalContext.current
    val state = remember { mutableStateOf(isServiceEnabled(ctx)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) state.value = isServiceEnabled(ctx)
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return state
}

@Composable
fun BrainWiseRoot(vm: MainViewModel = viewModel()) {
    val ready by vm.ready.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val rows by vm.rows.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    LaunchedEffect(s.bubble) { if (s.bubble && AndroidSettings.canDrawOverlays(ctx)) startBubble(ctx) }
    // Nothing is drawn until the saved theme is known (the splash covers this moment).
    if (!ready) return
    BrainWiseTheme(s.theme) { AppScaffold(vm, s, rows) }
}

@Composable
private fun AppScaffold(vm: MainViewModel, s: AppSettings, rows: List<DailyCount>?) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var sub by rememberSaveable { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current
    val ctx = LocalContext.current
    val serviceOn by rememberServiceEnabled()
    val sum = remember(rows, s.dailyLimit, s.focusSessions) {
        rows?.let { summarize(it, s.dailyLimit, s.focusSessions) }
    }
    val tabs = listOf(
        "Home" to Icons.Filled.Home,
        "Stats" to Icons.Filled.BarChart,
        "Focus" to Icons.Filled.Timer,
        "Awards" to Icons.Filled.EmojiEvents,
        "Settings" to Icons.Filled.Settings,
    )
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = {
                            if (s.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            sub = null // leave Choose theme / Blocked apps, so every tab works from anywhere
                            tab = i
                        },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { pad ->
        BackHandler(enabled = sub != null) { sub = null }
        BackHandler(enabled = sub == null && tab != 0) { tab = 0 } // Back from any tab goes Home first
        Crossfade(targetState = sub ?: "tab$tab", animationSpec = tween(250), label = "tab") { key ->
            when (key) {
                "themes" -> ThemePage(s, { vm.setTheme(it) }, { sub = null }, pad)
                "apps" -> AppsPage(s, { vm.setBlocked(it) }, { sub = null }, pad)
                "tab0" -> HomeScreen(sum, s, serviceOn, { openAccessibilitySettings(ctx) }, pad)
                "tab1" -> StatsScreen(sum, s, pad)
                "tab2" -> FocusScreen(vm, s, sum, pad) { sub = it }
                "tab3" -> AwardsScreen(sum, pad)
                else -> SettingsScreen(vm, s, serviceOn, { openAccessibilitySettings(ctx) }, pad) { sub = it }
            }
        }
    }
}
