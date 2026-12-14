package com.arnav.standby

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Base64
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import kotlin.math.abs

private val Background = Color(0xFF090B10)
private val Panel = Color(0xFF141923)
private val Accent = Color(0xFFD7E2F2)
private val Muted = Color(0xFF8792A4)

class MainActivity : ComponentActivity() {

    private lateinit var spotify: SpotifyClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        spotify = SpotifyClient(this)
        enableImmersiveMode()
        handleSpotifyIntent(intent)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            StandByApp(
                spotify = spotify,
                onConnectSpotify = {
                    startActivity(spotify.createLoginIntent())
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSpotifyIntent(intent)
    }

    private fun handleSpotifyIntent(intent: Intent?) {
        val uri = intent?.data ?: return

        if (uri.scheme != "standby" || uri.host != "spotify-callback") return

        val code = uri.getQueryParameter("code")
        val state = uri.getQueryParameter("state")
        val error = uri.getQueryParameter("error")

        if (error != null) {
            spotify.updateMessage("Spotify login cancelled or denied.")
            return
        }

        if (code != null && state != null) {
            kotlinx.coroutines.MainScope().launch {
                val success = spotify.exchangeCode(code, state)
                if (success) {
                    spotify.loadLibrary()
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun enableImmersiveMode() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enableImmersiveMode()
    }
}

private data class SpotifyItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val uri: String
)

private class SpotifyClient(context: Context) {

    companion object {
        private const val CLIENT_ID =
            "aa6b1d1ccb9549e9b7db51bd03dfdd18"

        private const val REDIRECT_URI =
            "standby://spotify-callback"

        private const val AUTH_URL =
            "https://accounts.spotify.com/authorize"

        private const val TOKEN_URL =
            "https://accounts.spotify.com/api/token"

        private const val API_URL =
            "https://api.spotify.com/v1"
    }

    private val prefs = context.getSharedPreferences(
        "standby_spotify",
        Context.MODE_PRIVATE
    )

    var connected by mutableStateOf(
        prefs.getString("access_token", null) != null
    )
        private set

    var message by mutableStateOf(
        "Connect Spotify to load your music."
    )
        private set

    var playlists by mutableStateOf<List<SpotifyItem>>(emptyList())
        private set

    var tracks by mutableStateOf<List<SpotifyItem>>(emptyList())
        private set

    var currentTrack by mutableStateOf("Nothing playing")
        private set

    var currentArtist by mutableStateOf("")
        private set

    var currentAlbumArt by mutableStateOf("")
        private set

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8")

    private fun base64Url(bytes: ByteArray): String =
        Base64.encodeToString(
            bytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )

    private fun randomVerifier(): String {
        val bytes = ByteArray(64)
        SecureRandom().nextBytes(bytes)
        return base64Url(bytes)
    }

    private fun challenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(Charsets.UTF_8))

        return base64Url(digest)
    }

    fun updateMessage(value: String) {
        message = value
    }

    fun createLoginIntent(): Intent {
        val verifier = randomVerifier()
        val state = randomVerifier().take(32)

        prefs.edit()
            .putString("pkce_verifier", verifier)
            .putString("oauth_state", state)
            .apply()

        val scopes = listOf(
            "playlist-read-private",
            "playlist-read-collaborative",
            "user-library-read",
            "user-read-playback-state",
            "user-read-currently-playing",
            "user-modify-playback-state"
        ).joinToString(" ")

        val url = "$AUTH_URL" +
            "?client_id=${encode(CLIENT_ID)}" +
            "&response_type=code" +
            "&redirect_uri=${encode(REDIRECT_URI)}" +
            "&state=${encode(state)}" +
            "&scope=${encode(scopes)}" +
            "&code_challenge_method=S256" +
            "&code_challenge=${encode(challenge(verifier))}"

        return Intent(Intent.ACTION_VIEW, Uri.parse(url))
    }

    suspend fun exchangeCode(
        code: String,
        returnedState: String
    ): Boolean {
        val savedState = prefs.getString("oauth_state", null)
        val verifier = prefs.getString("pkce_verifier", null)

        if (savedState == null ||
            savedState != returnedState ||
            verifier == null
        ) {
            message = "Spotify login verification failed. Try again."
            return false
        }

        return try {
            val body = formBody(
                mapOf(
                    "client_id" to CLIENT_ID,
                    "grant_type" to "authorization_code",
                    "code" to code,
                    "redirect_uri" to REDIRECT_URI,
                    "code_verifier" to verifier
                )
            )

            val response = withContext(Dispatchers.IO) {
                tokenRequest(body)
            }

            saveTokens(response)
            connected = true
            message = "Spotify connected."
            true
        } catch (e: Exception) {
            message = "Spotify login failed: ${e.message}"
            false
        }
    }

    private fun saveTokens(json: JSONObject) {
        val access = json.getString("access_token")
        val refresh = json.optString(
            "refresh_token",
            prefs.getString("refresh_token", "")
        )

        val expires = System.currentTimeMillis() +
            json.optLong("expires_in", 3600L) * 1000L

        prefs.edit()
            .putString("access_token", access)
            .putString("refresh_token", refresh)
            .putLong("expires_at", expires)
            .apply()
    }

    private fun formBody(values: Map<String, String>): String {
        return values.entries.joinToString("&") {
            "${encode(it.key)}=${encode(it.value)}"
        }
    }

    private fun tokenRequest(body: String): JSONObject {
        val connection =
            URL(TOKEN_URL).openConnection() as HttpURLConnection

        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.connectTimeout = 15000
        connection.readTimeout = 15000

        connection.setRequestProperty(
            "Content-Type",
            "application/x-www-form-urlencoded"
        )

        connection.outputStream.use {
            it.write(body.toByteArray(Charsets.UTF_8))
        }

        val code = connection.responseCode

        val stream = if (code in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream
        }

        val response = stream?.bufferedReader()?.use {
            it.readText()
        } ?: "{}"

        connection.disconnect()

        if (code !in 200..299) {
            throw Exception("Token request failed ($code): $response")
        }

        return JSONObject(response)
    }

    private suspend fun refreshAccessToken(): Boolean {
        return withContext(Dispatchers.IO) {
            val refresh = prefs.getString("refresh_token", null)
                ?: return@withContext false

            try {
                val body = formBody(
                    mapOf(
                        "client_id" to CLIENT_ID,
                        "grant_type" to "refresh_token",
                        "refresh_token" to refresh
                    )
                )

                val response = tokenRequest(body)
                saveTokens(response)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    private suspend fun api(
        path: String,
        method: String = "GET",
        body: String? = null,
        retry: Boolean = true
    ): String = withContext(Dispatchers.IO) {

        var token = prefs.getString("access_token", null)
            ?: throw Exception("Connect Spotify first.")

        val expires = prefs.getLong("expires_at", 0L)

        if (System.currentTimeMillis() >= expires - 60000L) {
            if (refreshAccessToken()) {
                token = prefs.getString("access_token", token) ?: token
            }
        }

        val connection =
            URL("$API_URL$path").openConnection() as HttpURLConnection

        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 15000

        connection.setRequestProperty(
            "Authorization",
            "Bearer $token"
        )

        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            connection.outputStream.use {
                it.write(body.toByteArray(Charsets.UTF_8))
            }
        }

        val code = connection.responseCode

        if (code == 401 && retry) {
            connection.disconnect()

            if (refreshAccessToken()) {
                return@withContext api(path, method, body, false)
            }

            throw Exception("Spotify session expired. Connect again.")
        }

        if (code == 204) {
            connection.disconnect()
            return@withContext ""
        }

        val stream = if (code in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream
        }

        val response = stream?.bufferedReader()?.use {
            it.readText()
        } ?: ""

        connection.disconnect()

        if (code !in 200..299) {
            throw Exception("Spotify error $code: $response")
        }

        response
    }

    suspend fun loadLibrary() {
        try {
            val playlistJson = JSONObject(
                api("/me/playlists?limit=50")
            )

            val playlistItems = playlistJson.optJSONArray("items")
            val playlistList = mutableListOf<SpotifyItem>()

            if (playlistItems != null) {
                for (i in 0 until playlistItems.length()) {
                    val item = playlistItems.optJSONObject(i)
                        ?: continue

                    playlistList.add(
                        SpotifyItem(
                            id = item.optString("id"),
                            name = item.optString("name", "Playlist"),
                            subtitle = "${item.optJSONObject("tracks")?.optInt("total", 0) ?: 0} tracks",
                            uri = item.optString("uri")
                        )
                    )
                }
            }

            val savedJson = JSONObject(
                api("/me/tracks?limit=50")
            )

            val savedItems = savedJson.optJSONArray("items")
            val savedList = mutableListOf<SpotifyItem>()

            if (savedItems != null) {
                for (i in 0 until savedItems.length()) {
                    val entry = savedItems.optJSONObject(i)
                        ?: continue

                    val track = entry.optJSONObject("track")
                        ?: continue

                    val artists = track.optJSONArray("artists")

                    val artist = if (
                        artists != null && artists.length() > 0
                    ) {
                        artists.optJSONObject(0)
                            ?.optString("name").orEmpty()
                    } else {
                        ""
                    }

                    savedList.add(
                        SpotifyItem(
                            id = track.optString("id"),
                            name = track.optString("name", "Track"),
                            subtitle = artist,
                            uri = track.optString("uri")
                        )
                    )
                }
            }

            playlists = playlistList
            tracks = savedList
            connected = true
            message = "Your Spotify library is ready."

            refreshCurrentlyPlaying()

        } catch (e: Exception) {
            message = e.message ?: "Couldn't load Spotify library."
        }
    }

    suspend fun refreshCurrentlyPlaying() {
        try {
            val response = api("/me/player/currently-playing")

            if (response.isBlank()) {
                currentTrack = "Nothing playing"
                currentArtist = ""
                currentAlbumArt = ""
                return
            }

            val root = JSONObject(response)
            val item = root.optJSONObject("item")

            if (item == null) {
                currentTrack = "Nothing playing"
                currentArtist = ""
                currentAlbumArt = ""
                return
            }

            currentTrack = item.optString("name", "Unknown track")

            val artists = item.optJSONArray("artists")

            currentArtist = if (
                artists != null && artists.length() > 0
            ) {
                artists.optJSONObject(0)
                    ?.optString("name").orEmpty()
            } else {
                ""
            }

            val images = item.optJSONObject("album")
                ?.optJSONArray("images")

            currentAlbumArt = if (
                images != null && images.length() > 0
            ) {
                images.optJSONObject(0)
                    ?.optString("url").orEmpty()
            } else {
                ""
            }

        } catch (e: Exception) {
            message = e.message ?: "Couldn't refresh playback."
        }
    }

    suspend fun play(uri: String) {
        try {
            val payload = if (uri.startsWith("spotify:playlist:")) {
                JSONObject()
                    .put("context_uri", uri)
                    .toString()
            } else {
                JSONObject()
                    .put(
                        "uris",
                        org.json.JSONArray().put(uri)
                    )
                    .toString()
            }

            api("/me/player/play", "PUT", payload)

            message = "Playback command sent."
            refreshCurrentlyPlaying()

        } catch (e: Exception) {
            message = e.message ?: "Couldn't start playback."
        }
    }

    suspend fun playbackCommand(command: String) {
        try {
            when (command) {
                "pause" -> api("/me/player/pause", "PUT")
                "next" -> api("/me/player/next", "POST")
                "previous" -> api("/me/player/previous", "POST")
                "play" -> api("/me/player/play", "PUT", "{}")
                else -> return
            }

            delay(500)
            refreshCurrentlyPlaying()

        } catch (e: Exception) {
            message = e.message ?: "Playback command failed."
        }
    }
}

@Composable
private fun StandByApp(
    spotify: SpotifyClient,
    onConnectSpotify: () -> Unit
) {
    var page by remember { mutableIntStateOf(0) }
    var settingsOpen by remember { mutableStateOf(false) }

    var currentTime by remember {
        mutableLongStateOf(System.currentTimeMillis())
    }

    var stopwatchRunning by remember { mutableStateOf(false) }
    var stopwatchElapsed by remember { mutableLongStateOf(0L) }
    var stopwatchStart by remember { mutableLongStateOf(0L) }

    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = System.currentTimeMillis()
            delay(1000)
        }
    }

    LaunchedEffect(stopwatchRunning) {
        while (stopwatchRunning) {
            stopwatchElapsed =
                SystemClock.elapsedRealtime() - stopwatchStart
            delay(30)
        }
    }

    LaunchedEffect(spotify.connected) {
        if (spotify.connected) {
            spotify.loadLibrary()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = {
                        settingsOpen = true
                    }
                )
            }
            .pointerInput(page) {
                var totalDrag = 0f

                detectDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onDrag = { change, dragAmount ->
                        totalDrag += dragAmount.y
                        change.consume()
                    },
                    onDragEnd = {
                        if (abs(totalDrag) > 55f) {
                            page = if (totalDrag < 0) {
                                (page + 1).coerceAtMost(3)
                            } else {
                                (page - 1).coerceAtLeast(0)
                            }
                        }
                    }
                )
            }
    ) {
        val width = maxWidth
        val height = maxHeight

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 26.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when {
                settingsOpen -> {
                    SettingsScreen {
                        settingsOpen = false
                    }
                }

                page == 0 -> {
                    ClockScreen(currentTime)
                }

                page == 1 -> {
                    StopwatchScreen(
                        elapsed = stopwatchElapsed,
                        running = stopwatchRunning,
                        onStart = {
                            stopwatchStart =
                                SystemClock.elapsedRealtime() -
                                stopwatchElapsed
                            stopwatchRunning = true
                        },
                        onPause = {
                            stopwatchRunning = false
                        },
                        onReset = {
                            stopwatchRunning = false
                            stopwatchElapsed = 0L
                        }
                    )
                }

                page == 2 -> {
                    MusicScreen(
                        spotify = spotify,
                        onPrevious = {
                            scope.launch {
                                spotify.playbackCommand("previous")
                            }
                        },
                        onPlayPause = {
                            scope.launch {
                                spotify.playbackCommand("pause")
                            }
                        },
                        onNext = {
                            scope.launch {
                                spotify.playbackCommand("next")
                            }
                        },
                        onRefresh = {
                            scope.launch {
                                spotify.refreshCurrentlyPlaying()
                            }
                        }
                    )
                }

                page == 3 -> {
                    SpotifyScreen(
                        spotify = spotify,
                        onConnect = onConnectSpotify,
                        onRefresh = {
                            scope.launch {
                                spotify.loadLibrary()
                            }
                        },
                        onPlay = { uri ->
                            scope.launch {
                                spotify.play(uri)
                            }
                        }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(width = width * 0.18f, height = height * 0.12f)
                .clickable {
                    page = (page - 1).coerceAtLeast(0)
                }
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(width = width * 0.18f, height = height * 0.12f)
                .clickable {
                    page = (page + 1).coerceAtMost(3)
                }
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(width = width * 0.18f, height = height * 0.12f)
                .clickable {
                    page = (page - 1).coerceAtLeast(0)
                }
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(width = width * 0.18f, height = height * 0.12f)
                .clickable {
                    page = (page + 1).coerceAtMost(3)
                }
        )
    }
}

@Composable
private fun ClockScreen(time: Long) {
    val date = remember(time) {
        java.text.SimpleDateFormat(
            "EEEE, d MMMM",
            Locale.getDefault()
        ).format(java.util.Date(time))
    }

    val clock = remember(time) {
        java.text.SimpleDateFormat(
            "HH:mm",
            Locale.getDefault()
        ).format(java.util.Date(time))
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = date.uppercase(Locale.getDefault()),
            color = Muted,
            fontSize = 13.sp,
            letterSpacing = 3.sp
        )

        Spacer(Modifier.height(22.dp))

        Text(
            text = clock,
            color = Accent,
            fontSize = 82.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-4).sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(18.dp))

        Text(
            text = "STANDBY",
            color = Muted,
            fontSize = 11.sp,
            letterSpacing = 5.sp
        )
    }
}

@Composable
private fun StopwatchScreen(
    elapsed: Long,
    running: Boolean,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit
) {
    val totalSeconds = elapsed / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val centiseconds = (elapsed % 1000) / 10

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "STOPWATCH",
            color = Muted,
            fontSize = 12.sp,
            letterSpacing = 4.sp
        )

        Spacer(Modifier.height(30.dp))

        Text(
            text = String.format(
                Locale.getDefault(),
                "%02d:%02d.%02d",
                minutes,
                seconds,
                centiseconds
            ),
            color = Accent,
            fontSize = 55.sp,
            fontWeight = FontWeight.Light
        )

        Spacer(Modifier.height(38.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(30.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "RESET",
                color = Muted,
                fontSize = 13.sp,
                modifier = Modifier.clickable {
                    onReset()
                }
            )

            Text(
                text = if (running) "PAUSE" else "START",
                color = Accent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable {
                    if (running) onPause() else onStart()
                }
            )
        }
    }
}

@Composable
private fun MusicScreen(
    spotify: SpotifyClient,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "NOW PLAYING",
            color = Muted,
            fontSize = 12.sp,
            letterSpacing = 4.sp
        )

        Spacer(Modifier.height(35.dp))

        Box(
            modifier = Modifier
                .size(190.dp)
                .background(Panel, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "♫",
                color = Accent,
                fontSize = 76.sp
            )
        }

        Spacer(Modifier.height(30.dp))

        Text(
            text = spotify.currentTrack,
            color = Accent,
            fontSize = 22.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = spotify.currentArtist,
            color = Muted,
            fontSize = 15.sp
        )

        Spacer(Modifier.height(35.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(35.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "PREV",
                color = Accent,
                modifier = Modifier.clickable {
                    onPrevious()
                }
            )

            Text(
                "PLAY / PAUSE",
                color = Accent,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable {
                    onPlayPause()
                }
            )

            Text(
                "NEXT",
                color = Accent,
                modifier = Modifier.clickable {
                    onNext()
                }
            )
        }

        Spacer(Modifier.height(25.dp))

        Text(
            text = "REFRESH",
            color = Muted,
            fontSize = 11.sp,
            letterSpacing = 2.sp,
            modifier = Modifier.clickable {
                onRefresh()
            }
        )
    }
}

@Composable
private fun SpotifyScreen(
    spotify: SpotifyClient,
    onConnect: () -> Unit,
    onRefresh: () -> Unit,
    onPlay: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "SPOTIFY",
            color = Accent,
            fontSize = 23.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = 5.sp
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = spotify.message,
            color = Muted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(18.dp))

        if (!spotify.connected) {
            Text(
                text = "CONNECT SPOTIFY",
                color = Accent,
                fontSize = 14.sp,
                modifier = Modifier.clickable {
                    onConnect()
                }
            )
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(25.dp)
            ) {
                Text(
                    text = "REFRESH",
                    color = Accent,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable {
                        onRefresh()
                    }
                )

                Text(
                    text = "CONNECTED",
                    color = Color(0xFF9CC9A8),
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(20.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 30.dp)
            ) {
                item {
                    Text(
                        text = "YOUR PLAYLISTS",
                        color = Muted,
                        fontSize = 11.sp,
                        letterSpacing = 3.sp,
                        modifier = Modifier.padding(
                            top = 10.dp,
                            bottom = 12.dp
                        )
                    )
                }

                items(spotify.playlists) { playlist ->
                    SpotifyListItem(
                        name = playlist.name,
                        subtitle = playlist.subtitle,
                        onClick = {
                            onPlay(playlist.uri)
                        }
                    )
                }

                item {
                    Spacer(Modifier.height(18.dp))

                    Text(
                        text = "LIKED SONGS",
                        color = Muted,
                        fontSize = 11.sp,
                        letterSpacing = 3.sp,
                        modifier = Modifier.padding(
                            top = 10.dp,
                            bottom = 12.dp
                        )
                    )
                }

                items(spotify.tracks) { track ->
                    SpotifyListItem(
                        name = track.name,
                        subtitle = track.subtitle,
                        onClick = {
                            onPlay(track.uri)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotifyListItem(
    name: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onClick()
            }
            .padding(vertical = 12.dp)
    ) {
        Text(
            text = name,
            color = Accent,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = subtitle,
            color = Muted,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(10.dp))

        HorizontalDivider(
            color = Color(0xFF252C38),
            thickness = 0.7.dp
        )
    }
}

@Composable
private fun SettingsScreen(
    onClose: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "SETTINGS",
            color = Accent,
            fontSize = 22.sp,
            letterSpacing = 5.sp
        )

        Spacer(Modifier.height(35.dp))

        Text(
            text = "STANDBY",
            color = Muted,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(35.dp))

        Text(
            text = "CLOSE",
            color = Accent,
            fontSize = 14.sp,
            modifier = Modifier.clickable {
                onClose()
            }
        )
    }
}
