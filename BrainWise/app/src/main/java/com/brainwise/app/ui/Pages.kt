package com.brainwise.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.animateItemPlacement
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.brainwise.app.data.AppSettings
import com.brainwise.app.data.BrainLogoDrawable
import com.brainwise.app.data.Distractions
import com.brainwise.app.data.Palette
import com.brainwise.app.data.Palettes
import com.brainwise.app.data.UsageCalc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun BrainLogo(size: Dp = 56.dp, palette: Palette = LocalPalette.current) {
    val d = remember(palette) { BrainLogoDrawable(palette) }
    Canvas(Modifier.size(size)) {
        drawIntoCanvas { c ->
            d.setBounds(0, 0, this.size.width.toInt(), this.size.height.toInt())
            d.draw(c.nativeCanvas)
        }
    }
}

// ------------------------------------------------------------ permissions
fun canOverlay(ctx: Context) = AndroidSettings.canDrawOverlays(ctx)

fun openOverlaySettings(ctx: Context) {
    ctx.startActivity(
        Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

@Composable
fun rememberResumeTick(): State<Int> {
    val state = remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) state.intValue++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return state
}

private class PermRow(val title: String, val why: String, val ok: Boolean, val act: () -> Unit)

/** Plain-language permission list. Hidden on Home once everything is granted. */
@Composable
fun PermissionsCard(always: Boolean = false) {
    val ctx = LocalContext.current
    val tick by rememberResumeTick()
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val rows = remember(tick) {
        listOf(
            PermRow("Accessibility service", "Sees which app is open, to count reels and run Focus Mode.", isServiceEnabled(ctx)) { openAccessibilitySettings(ctx) },
            PermRow("Usage access", "Real per-app time for the bubble and daily total.", UsageCalc.hasAccess(ctx)) {
                ctx.startActivity(Intent(AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            },
            PermRow("Display over other apps", "Needed for the floating usage bubble.", canOverlay(ctx)) { openOverlaySettings(ctx) },
            PermRow(
                "Notifications", "For the evening summary and bubble status.",
                Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
            ) { if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS) },
        )
    }
    if (!always && rows.all { it.ok }) return
    BWCard {
        Text("Quick Setup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "Everything stays on your phone. Used only for what's described below.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        rows.forEach { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.title, fontWeight = FontWeight.SemiBold)
                    Text(r.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(8.dp))
                if (r.ok) Icon(Icons.Filled.CheckCircle, "Granted", tint = LocalExtras.current.successText)
                else Button(onClick = r.act, modifier = Modifier.heightIn(min = 48.dp)) { Text("Enable") }
            }
        }
    }
}

// ------------------------------------------------------------ theme page

@Composable
fun ThemePage(s: AppSettings, onPick: (Int) -> Unit, onBack: () -> Unit, pad: PaddingValues) {
    val haptic = LocalHapticFeedback.current
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp, pad.calculateTopPadding() + 12.dp, 20.dp, pad.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Choose theme", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Text(
                "Looks the same everywhere in the app, whatever your phone's display settings. Your home-screen icon switches to match when you leave BrainWise.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(Palettes.all, key = { it.id }) { p ->
            val sel = p.id == s.theme
            val shape = RoundedCornerShape(24.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).background(Color(p.card))
                    .border(if (sel) 3.dp else 1.dp, if (sel) Color(p.primary) else Color(p.text).copy(alpha = 0.15f), shape)
                    .clickable {
                        if (s.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPick(p.id)
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(72.dp).clip(RoundedCornerShape(20.dp)).background(Color(p.bg)), contentAlignment = Alignment.Center) {
                    BrainLogo(60.dp, p)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.label, color = Color(p.text), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(p.mood, color = Color(p.text).copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(p.bg, p.card, p.primary, p.secondary, p.highlight).forEach {
                            Box(Modifier.size(20.dp).clip(CircleShape).background(Color(it)).border(1.dp, Color(p.text).copy(alpha = 0.2f), CircleShape))
                        }
                    }
                    // Mini preview of a real button in this theme.
                    Box(
                        Modifier.padding(top = 10.dp).clip(RoundedCornerShape(50)).background(Color(p.primary))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text("Start focus", color = Color(p.onPrimary), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
                if (sel) Icon(Icons.Filled.CheckCircle, "Selected", tint = Color(p.primary))
            }
        }
    }
}

// ------------------------------------------------------------ blocked-app picker
private class AppItem(val pkg: String, val label: String, val game: Boolean)

private fun loadApps(ctx: Context): List<AppItem> {
    val pm = ctx.packageManager
    val essential = Distractions.essential(ctx)
    val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(launch, 0).mapNotNull { ri ->
        val ai = ri.activityInfo.applicationInfo
        if (ai.packageName in essential) return@mapNotNull null
        val game = Build.VERSION.SDK_INT >= 26 && ai.category == ApplicationInfo.CATEGORY_GAME
        AppItem(ai.packageName, ri.loadLabel(pm).toString(), game || ai.packageName in setOf("com.pubg.imobile", "com.dts.freefireth", "com.dts.freefiremax"))
    }.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
}

@Composable
fun AppsPage(s: AppSettings, onSet: (Set<String>) -> Unit, onBack: () -> Unit, pad: PaddingValues) {
    val ctx = LocalContext.current
    val apps by produceState(emptyList<AppItem>()) { value = withContext(Dispatchers.IO) { loadApps(ctx) } }
    var query by remember { mutableStateOf("") }
    // Selected apps first (so a tap visibly promotes/demotes the row), alphabetical within each group.
    val shown = remember(apps, s.blocked, query) {
        val q = query.trim().lowercase()
        apps.filter { q.isEmpty() || it.label.lowercase().contains(q) }
            .sortedWith(compareByDescending<AppItem> { it.pkg in s.blocked }.thenBy { it.label.lowercase() })
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp, pad.calculateTopPadding() + 12.dp, 20.dp, pad.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Blocked apps", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("${s.blocked.size} selected", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            Text(
                "Blocked while Focus Mode runs. Phone, emergency calling, Settings and your home launcher are never blocked.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Search apps") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear search") }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onSet(apps.map { it.pkg }.filter { it in Distractions.preset }.toSet()) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Distractions") }
                OutlinedButton(onClick = { onSet(s.blocked + apps.filter { it.game }.map { it.pkg }) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+ Games") }
                OutlinedButton(onClick = { onSet(emptySet()) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Clear") }
            }
        }
        if (apps.isNotEmpty() && shown.isEmpty()) item {
            Text(
                "No apps match \"$query\".", color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        }
        items(shown, key = { it.pkg }) { a ->
            val on = a.pkg in s.blocked
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).animateItemPlacement()
                    .clickable { onSet(if (on) s.blocked - a.pkg else s.blocked + a.pkg) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(a.label, fontWeight = FontWeight.SemiBold)
                    if (a.game) Text("Game", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Checkbox(checked = on, onCheckedChange = null)
            }
        }
    }
}
