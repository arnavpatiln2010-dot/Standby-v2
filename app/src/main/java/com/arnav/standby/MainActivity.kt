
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
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Ink = Color(0xFF07090A)
private val Panel = Color(0xFF111619)
private val Silver = Color(0xFFE8ECEE)
private val Muted = Color(0xFF899398)
private val Green = Color(0xFF1ED760)

class MainActivity : ComponentActivity() {

    @Suppress("DEPRECATION")
    private fun immersive() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        immersive()

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Ink,
                    surface = Panel,
                    primary = Green,
                    onBackground = Silver,
                    onSurface = Silver
                )
            ) {
                StandByApp(onOpenSpotify = { openSpotify() })
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    private fun openSpotify() {
        try {
            val intent = packageManager.getLaunchIntentForPackage("com.spotify.music")
            if (intent != null) {
                startActivity(intent)
            } else {
                startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/"))
                )
            }
        } catch (_: Exception) {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/"))
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StandByApp(onOpenSpotify: () -> Unit) {

    var leftPage by rememberSaveable { mutableIntStateOf(0) }
    var rightPage by rememberSaveable { mutableIntStateOf(0) }

    var settings by rememberSaveable { mutableStateOf(false) }
    var use24h by rememberSaveable { mutableStateOf(false) }
    var showSeconds by rememberSaveable { mutableStateOf(true) }

    var running by rememberSaveable { mutableStateOf(false) }
    var elapsedBase by rememberSaveable { mutableLongStateOf(0L) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableLongStateOf(0L) }

    val laps = remember { mutableStateListOf<String>() }
    var now by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            elapsed = if (running) {
                elapsedBase + SystemClock.elapsedRealtime() - startedAt
            } else {
                elapsedBase
            }
            delay(50)
        }
    }

    BackHandler(settings || leftPage != 0 || rightPage != 0) {
        if (settings) {
            settings = false
        } else {
            leftPage = 0
            rightPage = 0
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF182022),
                        Ink,
                        Color(0xFF080A0B)
                    )
                )
            )
    ) {
        val landscape = maxWidth > maxHeight
        val wide = maxWidth >= 650.dp

        val horizontal = landscape || wide

        if (horizontal) {
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MusicPanel(
                    page = leftPage,
                    onPageChange = { leftPage = it },
                    onOpenSpotify = onOpenSpotify,
                    modifier = Modifier.weight(1f)
                )

                TimePanel(
                    page = rightPage,
                    onPageChange = { rightPage = it },
                    now = now,
                    use24h = use24h,
                    showSeconds = showSeconds,
                    running = running,
                    elapsed = elapsed,
                    laps = laps,
                    onToggle = {
                        if (running) {
                            elapsedBase = elapsed
                            running = false
                        } else {
                            startedAt = SystemClock.elapsedRealtime()
                            running = true
                        }
                    },
                    onReset = {
                        running = false
                        elapsedBase = 0L
                        elapsed = 0L
                        laps.clear()
                    },
                    onLap = {
                        laps.add(formatElapsed(elapsed))
                    },
                    onLongPress = { settings = true },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TimePanel(
                    page = rightPage,
                    onPageChange = { rightPage = it },
                    now = now,
                    use24h = use24h,
                    showSeconds = showSeconds,
                    running = running,
                    elapsed = elapsed,
                    laps = laps,
                    onToggle = {
                        if (running) {
                            elapsedBase = elapsed
                            running = false
                        } else {
                            startedAt = SystemClock.elapsedRealtime()
                            running = true
                        }
                    },
                    onReset = {
                        running = false
                        elapsedBase = 0L
                        elapsed = 0L
                        laps.clear()
                    },
                    onLap = {
                        laps.add(formatElapsed(elapsed))
                    },
                    onLongPress = { settings = true },
                    modifier = Modifier.weight(1.1f)
                )

                MusicPanel(
                    page = leftPage,
                    onPageChange = { leftPage = it },
                    onOpenSpotify = onOpenSpotify,
                    modifier = Modifier.weight(0.9f)
                )
            }
        }

        // Invisible navigation zones at the actual display corners.
        Row(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clickable { leftPage = (leftPage + 1) % 2 }
            )
            Box(
                Modifier
                    .size(48.dp)
                    .clickable { rightPage = (rightPage + 1) % 3 }
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clickable { leftPage = (leftPage + 1) % 2 }
            )
            Box(
                Modifier
                    .size(48.dp)
                    .clickable { rightPage = (rightPage + 1) % 3 }
            )
        }

        if (settings) {
            SettingsDialog(
                use24h = use24h,
                on24hChange = { use24h = it },
                showSeconds = showSeconds,
                onSecondsChange = { showSeconds = it },
                onDismiss = { settings = false }
            )
        }
    }
}

@Composable
private fun VerticalPage(
    page: Int,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit
) {
    var dragAmount by remember { mutableFloatStateOf(0f) }

    Box(
        modifier.pointerInput(page) {
            detectVerticalDragGestures(
                onVerticalDrag = { _, amount ->
                    dragAmount += amount
                },
                onDragEnd = {
                    if (dragAmount < -45f) {
                        contentChange(page, 1)
                    } else if (dragAmount > 45f) {
                        contentChange(page, -1)
                    }
                    dragAmount = 0f
                },
                onDragCancel = { dragAmount = 0f }
            )
        }
    ) {
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val direction = if (targetState > initialState) -1 else 1
                slideInVertically(
                    animationSpec = tween(260),
                    initialOffsetY = { it * direction }
                ).togetherWith(
                    slideOutVertically(
                        animationSpec = tween(260),
                        targetOffsetY = { -it * direction }
                    )
                ).using(SizeTransform(clip = true))
            },
            label = "vertical-page"
        ) { target ->
            content(target)
        }
    }
}

// Keeps the gesture handling separate from the animated content.
private var pageChangeCallback: ((Int) -> Unit)? = null

private fun contentChange(current: Int, direction: Int) {
    pageChangeCallback?.invoke(direction)
}

@Composable
private fun MusicPanel(
    page: Int,
    onPageChange: (Int) -> Unit,
    onOpenSpotify: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = Panel,
        shape = RoundedCornerShape(28.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            Color.White.copy(alpha = 0.06f)
        )
    ) {
        Box(Modifier.fillMaxSize()) {
            VerticalPage(
                page = page,
                modifier = Modifier.fillMaxSize()
            ) { current ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (current == 0) {
                        Text(
                            "♫",
                            color = Green,
                            fontSize = 76.sp
                        )
                        Spacer(Modifier.height(22.dp))
                        Text(
                            "Music space",
                            color = Silver,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Light
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Your soundtrack, on standby.",
                            color = Muted,
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(28.dp))
                        TextButton(onClick = { onPageChange(1) }) {
                            Text(
                                "EXPLORE SPOTIFY",
                                color = Green,
                                letterSpacing = 2.sp
                            )
                        }
                    } else {
                        Text(
                            "●",
                            color = Green,
                            fontSize = 65.sp
                        )
                        Spacer(Modifier.height(18.dp))
                        Text(
                            "Spotify",
                            color = Silver,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Your playlists and music library",
                            color = Muted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(30.dp))
                        Button(
                            onClick = onOpenSpotify,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Green,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                "OPEN SPOTIFY",
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimePanel(
    page: Int,
    onPageChange: (Int) -> Unit,
    now: LocalDateTime,
    use24h: Boolean,
    showSeconds: Boolean,
    running: Boolean,
    elapsed: Long,
    laps: List<String>,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onLap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = Panel,
        shape = RoundedCornerShape(28.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            Color.White.copy(alpha = 0.06f)
        )
    ) {
        Box(Modifier.fillMaxSize()) {
            VerticalPage(
                page = page,
                modifier = Modifier.fillMaxSize()
            ) { current ->
                when (current) {
                    0 -> {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = onLongPress
                                )
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                now.format(
                                    DateTimeFormatter.ofPattern(
                                        "EEEE, dd MMMM",
                                        Locale.getDefault()
                                    )
                                ).uppercase(),
                                color = Muted,
                                fontSize = 11.sp,
                                letterSpacing = 2.sp
                            )

                            Spacer(Modifier.height(24.dp))

                            Text(
                                now.format(
                                    DateTimeFormatter.ofPattern(
                                        if (use24h) "HH:mm" else "h:mm",
                                        Locale.getDefault()
                                    )
                                ),
                                color = Silver,
                                fontSize = 65.sp,
                                fontWeight = FontWeight.ExtraLight,
                                letterSpacing = (-3).sp,
                                maxLines = 1
                            )

                            if (!use24h) {
                                Text(
                                    now.format(
                                        DateTimeFormatter.ofPattern("a")
                                    ).uppercase(),
                                    color = Muted,
                                    fontSize = 13.sp,
                                    letterSpacing = 4.sp
                                )
                            }

                            if (showSeconds) {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    now.format(
                                        DateTimeFormatter.ofPattern("ss")
                                    ),
                                    color = Green,
                                    fontSize = 17.sp,
                                    letterSpacing = 5.sp
                                )
                            }

                            Spacer(Modifier.height(25.dp))
                            Text(
                                "LONG PRESS FOR SETTINGS",
                                color = Color(0xFF596367),
                                fontSize = 8.sp,
                                letterSpacing = 1.5.sp
                            )
                        }
                    }

                    1 -> {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                "STOPWATCH",
                                color = Muted,
                                fontSize = 11.sp,
                                letterSpacing = 3.sp
                            )

                            Spacer(Modifier.height(24.dp))

                            Text(
                                formatElapsed(elapsed),
                                color = Silver,
                                fontSize = 43.sp,
                                fontWeight = FontWeight.Light,
                                maxLines = 1
                            )

                            Spacer(Modifier.height(12.dp))

                            Text(
                                if (running) "RUNNING" else "READY",
                                color = if (running) Green else Muted,
                                fontSize = 10.sp,
                                letterSpacing = 3.sp
                            )

                            Spacer(Modifier.height(30.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircleControl(
                                    text = if (running) "Ⅱ" else "▶",
                                    onClick = onToggle,
                                    active = true
                                )
                                CircleControl(
                                    text = "↺",
                                    onClick = onReset
                                )
                                CircleControl(
                                    text = "＋",
                                    onClick = onLap,
                                    enabled = running
                                )
                            }
                        }
                    }

                    else -> {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .padding(22.dp)
                        ) {
                            Text(
                                "SESSION HISTORY",
                                color = Muted,
                                fontSize = 11.sp,
                                letterSpacing = 2.sp
                            )

                            Spacer(Modifier.height(20.dp))

                            if (laps.isEmpty()) {
                                Box(
                                    Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "No saved laps",
                                        color = Muted,
                                        fontSize = 16.sp
                                    )
                                }
                            } else {
                                laps.reversed().forEachIndexed { index, item ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "LAP ${laps.size - index}",
                                            color = Muted,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            item,
                                            color = Silver,
                                            fontSize = 15.sp
                                        )
                                    }
                                    HorizontalDivider(
                                        color = Color.White.copy(alpha = 0.07f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CircleControl(
    text: String,
    onClick: () -> Unit,
    active: Boolean = false,
    enabled: Boolean = true
) {
    Box(
        Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(
                if (active) Green else Color.White.copy(alpha = 0.07f)
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (active) Color.Black else Silver,
            fontSize = 20.sp
        )
    }
}

private fun formatElapsed(ms: Long): String {
    val total = ms.coerceAtLeast(0L)
    val minutes = (total / 60000) % 60
    val seconds = (total / 1000) % 60
    val tenth = (total / 100) % 10
    val hours = total / 3600000

    return if (hours > 0) {
        String.format(
            Locale.US,
            "%02d:%02d:%02d.%d",
            hours,
            minutes,
            seconds,
            tenth
        )
    } else {
        String.format(
            Locale.US,
            "%02d:%02d.%d",
            minutes,
            seconds,
            tenth
        )
    }
}

@Composable
private fun SettingsDialog(
    use24h: Boolean,
    on24hChange: (Boolean) -> Unit,
    showSeconds: Boolean,
    onSecondsChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A2023),
        title = {
            Text("Settings", color = Silver)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("24-hour clock", color = Silver)
                    Switch(use24h, on24hChange)
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Show seconds", color = Silver)
                    Switch(showSeconds, onSecondsChange)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("DONE", color = Green)
            }
        }
    )
}
