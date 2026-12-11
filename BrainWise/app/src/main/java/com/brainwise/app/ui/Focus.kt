package com.brainwise.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainwise.app.data.AppSettings
import com.brainwise.app.data.Summary
import kotlinx.coroutines.delay

/** Focus Mode: the session end time lives in DataStore, so it survives leaving the app, screen off and process death. */
@Composable
fun FocusScreen(vm: MainViewModel, s: AppSettings, sum: Summary?, pad: PaddingValues, onNav: (String) -> Unit = {}) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(500) } }
    val expired = s.focusEnd > 0 && now >= s.focusEnd
    LaunchedEffect(expired) { if (expired) vm.finishFocus() }
    val active = s.focusEnd > now
    var chosen by remember(s.focusMin) { mutableIntStateOf(s.focusMin) }
    var confirmEnd by remember { mutableStateOf(false) }
    val serviceOn by rememberServiceEnabled()
    val ex = LocalExtras.current

    val left = ((s.focusEnd - now) / 1000).coerceAtLeast(0)
    val total = (s.focusMin * 60f).coerceAtLeast(1f)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp, pad.calculateTopPadding() + 12.dp, 20.dp, pad.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Text("Focus", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        item {
            BWCard {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (active) {
                        Text("Focus session active", color = ex.successText, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = { 1f - left / total }, modifier = Modifier.size(220.dp), strokeWidth = 12.dp,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant, strokeCap = StrokeCap.Round,
                            )
                            Text("%02d:%02d:%02d".format(left / 3600, (left % 3600) / 60, left % 60), fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("${s.blocked.size} apps are blocked until the timer ends.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(16.dp))
                        OutlinedButton(onClick = { confirmEnd = true }, modifier = Modifier.heightIn(min = 52.dp)) { Text("End session early") }
                    } else {
                        Text("How long do you want to focus?", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(12.dp))
                        // Scrolls sideways on narrow phones so every duration stays tappable.
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 25, 45, 60, 90).forEach { m ->
                                FilterChip(selected = chosen == m, onClick = { chosen = m }, label = { Text("$m") })
                            }
                        }
                        Text("minutes", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                        Spacer(Modifier.height(20.dp))
                        Button(onClick = { vm.startFocus(chosen) }, modifier = Modifier.heightIn(min = 52.dp).fillMaxWidth()) { Text("Start Focus Mode") }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { onNav("apps") }, modifier = Modifier.heightIn(min = 48.dp).fillMaxWidth()) {
                            Text("Blocked apps (${s.blocked.size})")
                        }
                        Text("Completed sessions: ${s.focusSessions}  (+15 XP each)", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                    }
                }
            }
        }
        if (!serviceOn) item {
            BWCard { Text("Turn on the BrainWise accessibility service (Settings > Set up BrainWise) or Focus Mode cannot block anything.", color = ex.warningText, fontWeight = FontWeight.SemiBold) }
        }
        item {
            Text(
                "How strict is it? While a session runs, BrainWise covers any blocked app it can see, including floating windows, split-screen and picture-in-picture. Android does not let a normal app stop you from disabling the service, force-stopping or uninstalling BrainWise, so this is a strong nudge, not a device lock.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (confirmEnd) AlertDialog(
        onDismissRequest = { confirmEnd = false },
        title = { Text("End focus session?") },
        text = { Text("You'll lose this session's progress and XP. Blocked apps become available again.") },
        confirmButton = { TextButton(onClick = { vm.endFocusEarly(); confirmEnd = false }) { Text("End session", color = ex.dangerText) } },
        dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep focusing") } },
    )
}
