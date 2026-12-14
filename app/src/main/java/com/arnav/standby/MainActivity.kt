package com.arnav.standby

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Ink = Color(0xFF050607)
private val Panel = Color(0xFF101316)
private val Panel2 = Color(0xFF171B1F)
private val Silver = Color(0xFFE5E9EC)
private val Muted = Color(0xFF899198)
private val Green = Color(0xFF1ED760)

class MainActivity : ComponentActivity() {
    @Suppress("DEPRECATION")
    private fun immersive() {
        window.decorView.systemUiVisibility =
            (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
             View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
             View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        immersive()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Ink, surface = Panel, primary = Green,
                onBackground = Silver, onSurface = Silver
            )) { StandByApp(onOpenSpotify = { openSpotify() }) }
        }
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }
    private fun openSpotify() {
        val app = packageManager.getLaunchIntentForPackage("com.spotify.music")
        try {
            if (app != null) startActivity(app)
            else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/")))
        } catch (_: Exception) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/")))
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun StandByApp(onOpenSpotify: () -> Unit) {
    var leftPage by rememberSaveable { mutableIntStateOf(0) } // 0 player, 1 Spotify
    var rightPage by rememberSaveable { mutableIntStateOf(0) } // clock, stopwatch, history
    var settings by rememberSaveable { mutableStateOf(false) }
    var use24h by rememberSaveable { mutableStateOf(false) }
    var showSeconds by rememberSaveable { mutableStateOf(true) }
    var clockStyle by rememberSaveable { mutableIntStateOf(0) }
    var running by rememberSaveable { mutableStateOf(false) }
    var elapsedBase by rememberSaveable { mutableLongStateOf(0L) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var tick by remember { mutableLongStateOf(0L) }
    val laps = remember { mutableStateListOf<String>() }
    var now by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            tick = if (running) SystemClock.elapsedRealtime() - startedAt else elapsedBase
            delay(100)
        }
    }
    BackHandler(settings || rightPage != 0 || leftPage != 0) {
        if (settings) settings = false else { leftPage = 0; rightPage = 0 }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(
        Brush.linearGradient(listOf(Color(0xFF15191C), Ink, Color(0xFF080A0B)))
    )) {
        val landscape = maxWidth > maxHeight
        val wide = maxWidth >= 650.dp
        val compact = landscape && !wide
        Column(Modifier.fillMaxSize().padding(if (wide) 22.dp else if (compact) 7.dp else 14.dp)) {
            Row(
                Modifier.fillMaxWidth().combinedClickable(
                    onClick = {},
                    onLongClick = { settings = true }
                ).padding(horizontal = 6.dp, vertical = if (compact) 0.dp else 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("STANDBY", color = Silver, fontSize = if (compact) 9.sp else 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                    if (!compact) Text("A quieter way to stay in the moment", color = Muted, fontSize = 10.sp)
                }
                Text(now.format(DateTimeFormatter.ofPattern("EEE  •  dd MMM", Locale.getDefault())).uppercase(),
                    color = Muted, fontSize = 10.sp, letterSpacing = 1.4.sp)
            }
            Spacer(Modifier.height(if (compact) 4.dp else 14.dp))
            if (wide || compact) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 14.dp)) {
                    MusicPanel(leftPage, { leftPage = (leftPage + 1) % 2 }, onOpenSpotify, Modifier.weight(1f), compact)
                    RightPanel(rightPage, { rightPage = (rightPage + 1) % 3 },
                        now, use24h, showSeconds, clockStyle, { clockStyle = (clockStyle + 1) % 4 },
                        running, tick, {
                            if (running) {
                                elapsedBase = SystemClock.elapsedRealtime() - startedAt
                                running = false
                            } else {
                                startedAt = SystemClock.elapsedRealtime() - elapsedBase
                                running = true
                            }
                        }, { elapsedBase = 0L; running = false; tick = 0L },
                        { laps.add(formatElapsed(tick)) }, laps, Modifier.weight(1f), compact)
                }
            } else {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    RightPanel(rightPage, { rightPage = (rightPage + 1) % 3 },
                        now, use24h, showSeconds, clockStyle, { clockStyle = (clockStyle + 1) % 4 },
                        running, tick, {
                            if (running) { elapsedBase = SystemClock.elapsedRealtime() - startedAt; running = false }
                            else { startedAt = SystemClock.elapsedRealtime() - elapsedBase; running = true }
                        }, { elapsedBase = 0L; running = false; tick = 0L },
                        { laps.add(formatElapsed(tick)) }, laps, Modifier.weight(1.05f))
                    MusicPanel(leftPage, { leftPage = (leftPage + 1) % 2 }, onOpenSpotify, Modifier.weight(0.95f), false)
                }
            }
            if (!compact) Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
                Text("TAP THE CORNER CONTROLS TO SWITCH PAGES  •  LONG-PRESS HEADER FOR SETTINGS",
                    color = Color(0xFF626B70), fontSize = 8.sp, letterSpacing = 1.sp, textAlign = TextAlign.Center)
            }
        }
        if (settings) {
            SettingsDialog(
                use24h, { use24h = it }, showSeconds, { showSeconds = it },
                clockStyle, { clockStyle = it }, onDismiss = { settings = false }
            )
        }
    }
}

@Composable
private fun MusicPanel(page: Int, next: () -> Unit, openSpotify: () -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    Surface(modifier.fillMaxSize(), color = Panel.copy(alpha = .96f), shape = RoundedCornerShape(26.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .07f))) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(if (compact) 8.dp else 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(if (page == 0) "MUSIC SPACE" else "SPOTIFY", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                        Text(if (page == 0) "Now playing" else "Your music library", color = Silver, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                    PagePill("${page + 1} / 2", next)
                }
                Spacer(Modifier.height(if (compact) 3.dp else 12.dp))
                if (compact) {
                    Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly) {
                        Text(if (page == 0) "♫" else "●", color = Green, fontSize = 34.sp)
                        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                            Text(if (page == 0) "Music space" else "Spotify library", color = Silver,
                                fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(if (page == 0) "Your soundtrack, on standby" else "Playlists and liked songs",
                                color = Muted, fontSize = 8.sp, maxLines = 2)
                        }
                        if (page == 1) {
                            TextButton(onClick = openSpotify, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                Text("OPEN", color = Green, fontSize = 9.sp)
                            }
                        } else {
                            TextButton(onClick = next, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                Text("SPOTIFY", color = Green, fontSize = 9.sp)
                            }
                        }
                    }
                } else if (page == 0) {
                    Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(
                        Brush.linearGradient(listOf(Color(0xFF263B34), Color(0xFF101719), Color(0xFF252B2B)))
                    ), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(124.dp).clip(CircleShape).background(
                            Brush.linearGradient(listOf(Color(0xFF3C4D48), Color(0xFF111819)))
                        ), contentAlignment = Alignment.Center) {
                            Text("◉", color = Color(0xFFB8C5C0), fontSize = 66.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Your soundtrack, on standby.", color = Silver, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                    Text("Connect through Spotify to start listening.", color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("‹", color = Muted, fontSize = 28.sp)
                        Box(Modifier.size(48.dp).clip(CircleShape).background(Silver), contentAlignment = Alignment.Center) {
                            Text("▶", color = Ink, fontSize = 18.sp)
                        }
                        Text("›", color = Muted, fontSize = 28.sp)
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Panel2), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("●", color = Green, fontSize = 52.sp)
                            Spacer(Modifier.height(10.dp))
                            Text("Spotify", color = Silver, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            Text("Open Spotify to browse your playlists,\nliked songs, albums and recommendations.",
                                color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center, lineHeight = 17.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = openSpotify, modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color.Black),
                        shape = RoundedCornerShape(14.dp)) { Text("OPEN SPOTIFY", fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
                }
            }
            CornerButton("‹", Modifier.align(Alignment.BottomStart).padding(9.dp), next)
            CornerButton("›", Modifier.align(Alignment.TopEnd).padding(9.dp), next)
        }
    }
}

@Composable
private fun RightPanel(
    page: Int, next: () -> Unit, now: LocalDateTime, use24h: Boolean, seconds: Boolean,
    clockStyle: Int, cycleStyle: () -> Unit, running: Boolean, elapsed: Long,
    toggle: () -> Unit, reset: () -> Unit, lap: () -> Unit, laps: List<String>,
    modifier: Modifier = Modifier, compact: Boolean = false
) {
    Surface(modifier.fillMaxSize(), color = Panel.copy(alpha = .96f), shape = RoundedCornerShape(26.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .07f))) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(if (compact) 8.dp else 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(when(page) { 0 -> "TIME"; 1 -> "CHRONOGRAPH"; else -> "SESSION LOG" },
                            color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                        Text(when(page) { 0 -> "Your clock"; 1 -> "Stopwatch"; else -> "Stopwatch history" },
                            color = Silver, fontSize = if (compact) 11.sp else 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                    PagePill("${page + 1} / 3", next)
                }
                Spacer(Modifier.height(8.dp))
                when (page) {
                    0 -> {
                        Spacer(Modifier.weight(1f))
                        Text(when(clockStyle) {
                            0 -> now.format(DateTimeFormatter.ofPattern(if (use24h) "HH:mm" else "h:mm", Locale.getDefault()))
                            1 -> now.format(DateTimeFormatter.ofPattern("HH  ·  mm", Locale.getDefault()))
                            2 -> now.format(DateTimeFormatter.ofPattern(if (use24h) "HH:mm:ss" else "h:mm:ss a", Locale.getDefault()))
                            else -> now.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())).uppercase()
                        }, color = Silver, fontSize = if (compact) 28.sp else if (clockStyle == 1) 53.sp else 62.sp,
                            fontWeight = FontWeight.Light, letterSpacing = (-2).sp, maxLines = 1)
                        if (!compact) Text(now.format(DateTimeFormatter.ofPattern("EEEE, dd MMMM", Locale.getDefault())).uppercase(),
                            color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                        Spacer(Modifier.height(if (compact) 2.dp else 22.dp))
                        Text(if (seconds) now.format(DateTimeFormatter.ofPattern("ss", Locale.getDefault())) else " ",
                            color = Color(0xFF69747A), fontSize = 15.sp, letterSpacing = 3.sp)
                        Spacer(Modifier.weight(1f))
                        if (!compact) OutlinedButton(onClick = cycleStyle, shape = RoundedCornerShape(12.dp)) {
                            Text("CHANGE CLOCK STYLE", fontSize = 10.sp, letterSpacing = 1.sp)
                        }
                    }
                    1 -> {
                        Spacer(Modifier.weight(1f))
                        Text(formatElapsed(elapsed), color = Silver, fontSize = if (compact) 24.sp else 47.sp, fontWeight = FontWeight.Light,
                            letterSpacing = (-1).sp)
                        Text(if (running) "RUNNING" else "READY", color = if (running) Green else Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                        Spacer(Modifier.height(if (compact) 2.dp else 20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 8.dp)) {
                            Button(onClick = toggle, colors = ButtonDefaults.buttonColors(containerColor = if (running) Color(0xFF31383C) else Green,
                                contentColor = if (running) Silver else Color.Black), shape = RoundedCornerShape(13.dp)) {
                                Text(if (running) "PAUSE" else "START", fontSize = if (compact) 8.sp else 14.sp)
                            }
                            OutlinedButton(onClick = reset, shape = RoundedCornerShape(13.dp), contentPadding = PaddingValues(horizontal = if (compact) 5.dp else 12.dp, vertical = 2.dp)) { Text("RESET", fontSize = if (compact) 8.sp else 14.sp) }
                            OutlinedButton(onClick = lap, enabled = running, shape = RoundedCornerShape(13.dp), contentPadding = PaddingValues(horizontal = if (compact) 5.dp else 12.dp, vertical = 2.dp)) { Text("LAP", fontSize = if (compact) 8.sp else 14.sp) }
                        }
                        Spacer(Modifier.weight(1f))
                    }
                    else -> {
                        if (laps.isEmpty()) {
                            Spacer(Modifier.weight(1f))
                            Text("No sessions yet", color = Silver, fontSize = 20.sp)
                            Text("Start the stopwatch and save a lap.", color = Muted, fontSize = 11.sp)
                            Spacer(Modifier.weight(1f))
                        } else {
                            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                                items(laps.reversed()) { item ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("LAP ${laps.indexOf(item) + 1}", color = Muted, fontSize = 11.sp)
                                        Text(item, color = Silver, fontSize = 15.sp)
                                    }
                                    HorizontalDivider(color = Color.White.copy(alpha = .07f))
                                }
                            }
                        }
                    }
                }
            }
            CornerButton("‹", Modifier.align(Alignment.BottomStart).padding(9.dp), next)
            CornerButton("›", Modifier.align(Alignment.TopEnd).padding(9.dp), next)
        }
    }
}

@Composable
private fun PagePill(text: String, onClick: () -> Unit) {
    Text(text, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = .07f))
        .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        color = Muted, fontSize = 10.sp)
}
@Composable
private fun CornerButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = .055f))
        .clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = Color(0xFF9BA4A9), fontSize = 18.sp)
    }
}
private fun formatElapsed(ms: Long): String {
    val total = ms.coerceAtLeast(0L)
    val h = total / 3600000
    val m = (total / 60000) % 60
    val s = (total / 1000) % 60
    val tenth = (total / 100) % 10
    return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d.%d", h, m, s, tenth)
    else String.format(Locale.US, "%02d:%02d.%d", m, s, tenth)
}
@Composable
private fun SettingsDialog(
    use24h: Boolean, set24h: (Boolean) -> Unit, seconds: Boolean, setSeconds: (Boolean) -> Unit,
    style: Int, setStyle: (Int) -> Unit, onDismiss: () -> Unit
) {
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("StandBy settings", color = Silver) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("24-hour clock", color = Silver); Switch(use24h, set24h)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Show seconds", color = Silver); Switch(seconds, setSeconds)
                }
                Text("Clock face", color = Muted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    (0..3).forEach { i ->
                        FilterChip(selected = style == i, onClick = { setStyle(i) }, label = { Text(listOf("Classic","Editorial","Digital","Compact")[i], fontSize = 10.sp) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("DONE", color = Green) } },
        containerColor = Panel2
    )
}
