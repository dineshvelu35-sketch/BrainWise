package com.brainwise.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brainwise.app.data.AppSettings
import com.brainwise.app.data.BrainState
import com.brainwise.app.data.DayTotal
import com.brainwise.app.data.Platform
import com.brainwise.app.data.Summary
import com.brainwise.app.data.brainState

private fun listPad(pad: PaddingValues) = PaddingValues(
    start = 20.dp, end = 20.dp,
    top = pad.calculateTopPadding() + 12.dp,
    bottom = pad.calculateBottomPadding() + 24.dp,
)

@Composable
private fun stateColor(st: BrainState): Color {
    val ex = LocalExtras.current
    return when (st) {
        BrainState.FRESH -> ex.ring
        BrainState.WARM -> ex.ring
        BrainState.TIRED -> ex.warning
        BrainState.OVERLOADED -> ex.over
    }
}

@Composable
private fun Title(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))

@Composable
private fun Muted(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) =
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = align)

// ------------------------------------------------------------------ HOME
@Composable
fun HomeScreen(sum: Summary?, s: AppSettings, serviceOn: Boolean, onEnable: () -> Unit, pad: PaddingValues) {
    val ex = LocalExtras.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPad(pad), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrainLogo(52.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("BrainWise", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Muted("Reclaim your attention")
                }
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        "\uD83D\uDD25 ${sum?.streak ?: 0} day streak",
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        item { PermissionsCard() }
        if (sum == null) {
            item { ShimmerBox(Modifier.fillMaxWidth().height(320.dp)) }
            item { ShimmerBox(Modifier.fillMaxWidth().height(180.dp)) }
        } else {
            item {
                val st = brainState(sum.today, s.dailyLimit)
                val c = stateColor(st)
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(ex.heroA, ex.heroB))).padding(24.dp)
                ) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.Center) {
                            BrainView(sum.today.toFloat() / s.dailyLimit.coerceAtLeast(1), c, ex.onHero.copy(alpha = 0.25f))
                            BrainLogo(112.dp)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("${sum.today} / ${s.dailyLimit}", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = ex.onHero)
                        Text("short videos today", color = ex.onHero.copy(alpha = 0.85f))
                        Spacer(Modifier.height(12.dp))
                        Surface(shape = RoundedCornerShape(50), color = ex.onHero) {
                            Text(st.title, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = ex.heroB, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(st.blurb, color = ex.onHero, textAlign = TextAlign.Center)
                    }
                }
            }
            item {
                BWCard {
                    Title("Today by app")
                    if (sum.today == 0) {
                        Muted(
                            if (serviceOn) "Nothing counted yet. Open Reels, Shorts or Spotlight and your count will appear here."
                            else "Enable tracking to start counting.",
                        )
                    }
                    Platform.entries.forEach { p ->
                        val n = sum.todayBy[p] ?: 0
                        Column(Modifier.padding(vertical = 6.dp)) {
                            Row { Text(p.label, Modifier.weight(1f)); Text("$n", fontWeight = FontWeight.Bold) }
                            LinearProgressIndicator(
                                progress = { if (sum.today == 0) 0f else n.toFloat() / sum.today },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ STATS
@Composable
private fun BarChart(days: List<DayTotal>, limit: Int, bar: Color, over: Color, line: Color) {
    val maxV = maxOf(limit, days.maxOfOrNull { it.total } ?: 0, 1) * 1.15f
    val anim = remember { Animatable(0f) }
    LaunchedEffect(days) { anim.snapTo(0f); anim.animateTo(1f, tween(700)) }
    Canvas(Modifier.fillMaxWidth().height(170.dp)) {
        val slot = size.width / days.size
        val bw = slot * 0.5f
        days.forEachIndexed { i, d ->
            val h = size.height * (d.total / maxV) * anim.value
            drawRoundRect(
                if (d.total > limit) over else bar,
                Offset(i * slot + (slot - bw) / 2, size.height - h), Size(bw, h), CornerRadius(14f, 14f),
            )
        }
        val y = size.height * (1 - limit / maxV)
        drawLine(line, Offset(0f, y), Offset(size.width, y), 3f, StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(16f, 12f)))
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        days.forEach { Text("${it.total}", Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
    }
    Row(Modifier.fillMaxWidth()) {
        days.forEach { Text(it.label, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
fun StatsScreen(sum: Summary?, s: AppSettings, pad: PaddingValues) {
    val ex = LocalExtras.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPad(pad), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("Stats", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        if (sum == null) {
            item { ShimmerBox(Modifier.fillMaxWidth().height(260.dp)) }
        } else if (sum.totalReels == 0) {
            item { BWCard { Title("No data yet"); Muted("Your charts will show up after BrainWise counts your first short videos.") } }
        } else {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf("Today" to sum.today, "7-day avg" to sum.avg7, "30-day total" to sum.total30).forEach { (l, v) ->
                        BWCard(Modifier.weight(1f)) {
                            Text("$v", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                            Muted(l)
                        }
                    }
                }
            }
            item {
                BWCard {
                    Title("Last 7 days")
                    BarChart(sum.last7, s.dailyLimit, MaterialTheme.colorScheme.primary, ex.over, MaterialTheme.colorScheme.onSurfaceVariant)
                    Muted("Dashed line = your limit (${s.dailyLimit}). Highlighted bars went over.", Modifier.padding(top = 8.dp))
                }
            }
            item {
                BWCard {
                    Title("Apps (30 days)")
                    val max = (sum.by30.values.maxOrNull() ?: 0).coerceAtLeast(1)
                    Platform.entries.forEach { p ->
                        val n = sum.by30[p] ?: 0
                        Column(Modifier.padding(vertical = 6.dp)) {
                            Row { Text(p.label, Modifier.weight(1f)); Text("$n", fontWeight = FontWeight.Bold) }
                            LinearProgressIndicator(
                                progress = { n.toFloat() / max },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                                color = MaterialTheme.colorScheme.secondary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ AWARDS
@Composable
fun AwardsScreen(sum: Summary?, pad: PaddingValues) {
    val ex = LocalExtras.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPad(pad), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("Awards", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        if (sum == null) {
            item { ShimmerBox(Modifier.fillMaxWidth().height(200.dp)) }
        } else {
            item {
                BWCard {
                    Text("Level ${sum.level}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Muted("${sum.xp} XP  •  earn XP for days within your limit, streaks and focus sessions", Modifier.padding(vertical = 8.dp))
                    LinearProgressIndicator(
                        progress = { sum.levelProgress },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BWCard(Modifier.weight(1f)) {
                        Text("\uD83D\uDD25 ${sum.streak}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = ex.infoText)
                        Muted("Current streak")
                    }
                    BWCard(Modifier.weight(1f)) {
                        Text("\uD83C\uDFC6 ${sum.bestStreak}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = ex.infoText)
                        Muted("Best streak")
                    }
                }
            }
            item {
                BWCard {
                    Title("Achievements")
                    sum.achievements.forEach { a ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (a.unlocked) Icons.Filled.CheckCircle else Icons.Filled.Lock, null,
                                tint = if (a.unlocked) ex.successText else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(a.title, fontWeight = FontWeight.Bold)
                                Muted(a.desc)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ SETTINGS
@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.SemiBold); Muted(subtitle) }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SettingsScreen(vm: MainViewModel, s: AppSettings, serviceOn: Boolean, onOpenA11y: () -> Unit, pad: PaddingValues, onNav: (String) -> Unit = {}) {
    var lim by remember(s.dailyLimit) { mutableFloatStateOf(s.dailyLimit.toFloat()) }
    var confirm by remember { mutableStateOf(false) }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { u -> if (u != null) vm.export(u, false) }
    val json = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u -> if (u != null) vm.export(u, true) }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> vm.setReminders(ok) }
    val ctx = LocalContext.current
    val ex = LocalExtras.current
    // If the bubble was switched on before "Display over other apps" was allowed,
    // turn it on automatically when the user comes back with the permission granted.
    var wantBubble by remember { mutableStateOf(false) }
    val resumed by rememberResumeTick()
    LaunchedEffect(resumed) { if (wantBubble && canOverlay(ctx)) { wantBubble = false; vm.setBubble(true) } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPad(pad), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        item {
            BWCard {
                Title("Appearance")
                val pal = com.brainwise.app.data.Palettes.get(s.theme)
                Muted("Current theme: ${pal.label}. It never changes with your phone's dark mode.", Modifier.padding(bottom = 12.dp))
                Button(onClick = { onNav("themes") }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Choose theme") }
            }
        }
        item {
            BWCard {
                Title("Floating bubble")
                SwitchRow("Usage bubble", "Live time for the app you're using and today's total, over other apps. Hidden on your home screen. Tap to open BrainWise, double-tap to hide, drag to move, long-press to hide for 10 minutes.", s.bubble) { on ->
                    if (on && !canOverlay(ctx)) { wantBubble = true; openOverlaySettings(ctx) } else vm.setBubble(on)
                }
                if (s.bubble && s.bubbleHidden) {
                    Muted("The bubble is hidden. Screen-time tracking and Focus Mode keep running.", Modifier.padding(vertical = 8.dp))
                    Button(onClick = { vm.showBubbleAgain() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Show bubble again") }
                }
            }
        }
        item {
            BWCard {
                Title("Focus Mode")
                Muted("${s.blocked.size} apps are set to be blocked during a focus session.", Modifier.padding(bottom = 12.dp))
                OutlinedButton(onClick = { onNav("apps") }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Choose blocked apps") }
            }
        }
        item { PermissionsCard(always = true) }
        item {
            BWCard {
                Title("Daily limit")
                Text("${lim.toInt()} short videos per day", fontWeight = FontWeight.SemiBold)
                Slider(
                    value = lim, onValueChange = { lim = it }, onValueChangeFinished = { vm.setLimit(lim.toInt()) },
                    valueRange = 10f..200f, steps = 18,
                )
                SwitchRow("Block when limit is reached", "Sends you to the home screen if you try to keep scrolling. Off = warning only.", s.blockMode) { vm.setBlock(it) }
                SwitchRow("Floating counter", "Small counter shown on top of Reels / Shorts", s.overlay) { vm.setOverlay(it) }
            }
        }
        item {
            BWCard {
                Title("Feedback")
                SwitchRow("Haptics", "Vibrations on navigation, limits and timers", s.haptics) { vm.setHaptics(it) }
                SwitchRow("Evening summary", "One local notification at 9 PM", s.reminders) { on ->
                    if (on && Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.setReminders(on)
                }
            }
        }
        item {
            BWCard {
                Title("Tracking service")
                Text(if (serviceOn) "Running" else "Not enabled", color = if (serviceOn) ex.successText else ex.dangerText, fontWeight = FontWeight.Bold)
                Muted("On Android 13+ you may need App info > menu > \"Allow restricted settings\" before the switch can be turned on.", Modifier.padding(vertical = 8.dp))
                OutlinedButton(onClick = onOpenA11y, modifier = Modifier.heightIn(min = 48.dp)) { Text("Open accessibility settings") }
            }
        }
        item {
            BWCard {
                Title("Your data")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { csv.launch("brainwise.csv") }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Export CSV") }
                    OutlinedButton(onClick = { json.launch("brainwise.json") }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Export JSON") }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { confirm = true }, modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = Color.White),
                ) { Text("Delete all counts") }
            }
        }
        item {
            BWCard {
                Title("About")
                Muted("BrainWise works fully offline. No ads, no account, no analytics. Counts live only in this app on your phone.")
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete all counts?") },
        text = { Text("This removes your history, streaks and stats. This cannot be undone.") },
        confirmButton = { TextButton(onClick = { vm.clearData(); confirm = false }) { Text("Delete", color = ex.dangerText) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
}
