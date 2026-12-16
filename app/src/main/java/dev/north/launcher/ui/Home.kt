package dev.north.launcher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.AlarmClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.north.launcher.AppEntry
import dev.north.launcher.Config
import dev.north.launcher.NotifStore
import dev.north.launcher.lettersFor
import dev.north.launcher.moveAmong
import dev.north.launcher.north
import dev.north.launcher.weatherText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

const val MAX_FAVOURITES = 10

@Composable
fun Home(apps: List<AppEntry>, config: Config, openDrawer: () -> Unit, openSettings: () -> Unit) {
    val ctx = LocalContext.current
    val repo = ctx.north.apps
    val store = ctx.north.config
    val notifs by NotifStore.latest.collectAsStateWithLifecycle()
    val favs = remember(apps, config.favourites) { config.favourites.mapNotNull { k -> apps.firstOrNull { it.key == k } }.take(MAX_FAVOURITES) }
    val letters = remember(apps) { lettersFor(apps.map { it.label }) }
    var letter by remember { mutableStateOf<String?>(null) }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onLongPress = { openSettings() }) }
            .pointerInput(Unit) {
                var dy = 0f
                detectVerticalDragGestures(
                    onDragStart = { dy = 0f },
                    onDragEnd = { if (dy < -120) openDrawer() else if (dy > 120) expandNotifications(ctx) },
                ) { _, d -> dy += d }
            }
            .windowInsetsPadding(WindowInsets.systemBars),
    ) {
        Column(Modifier.fillMaxSize().padding(start = 28.dp, end = 52.dp)) {
            Spacer(Modifier.height(56.dp))
            ClockBlock(config)
            Spacer(Modifier.height(44.dp))
            SectionHeader("Favourites", "All", openDrawer)
            Spacer(Modifier.height(10.dp))
            // ponytail: no scrolling here so swipe-up works anywhere; favourites are capped at MAX_FAVOURITES.
            Column(Modifier.weight(1f)) {
                if (favs.isEmpty() && apps.isNotEmpty()) { // apps load ~2 s after a cold start; no hint until then
                    Text("Long-press an app in the list to pin it here.", fontSize = 13.sp, color = Ink.faint)
                }
                favs.forEach { app ->
                    AppRow(
                        app = app,
                        preview = if (config.notifPreviews) notifs[app.pkg] else null,
                        actions = listOf(
                            MenuAction("Move up") { store.update { it.copy(favourites = it.favourites.moveAmong(app.key, -1, favs.map { f -> f.key }.toSet())) } },
                            MenuAction("Move down") { store.update { it.copy(favourites = it.favourites.moveAmong(app.key, +1, favs.map { f -> f.key }.toSet())) } },
                            MenuAction("Unpin") { store.update { it.copy(favourites = it.favourites - app.key) } },
                            MenuAction("App info") { repo.appInfo(app) },
                        ),
                        onOpen = { repo.launch(app) },
                    )
                }
            }
            Box(
                Modifier.fillMaxWidth().padding(bottom = 14.dp).clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = openDrawer,
                ),
                contentAlignment = Alignment.Center,
            ) { Text("︿", fontSize = 18.sp, color = Ink.dim) }
        }

        WaveAlphabet(
            letters = letters,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp),
            onLetter = { letter = it },
        )

        letter?.let { l ->
            LetterPanel(
                letter = l,
                apps = apps.filter { it.letter == l },
                onOpen = { repo.launch(it); letter = null },
                onDismiss = { letter = null },
            )
        }
    }
}

/** Apps for one letter, shown while/after dragging the alphabet on the home screen. */
@Composable
private fun LetterPanel(letter: String, apps: List<AppEntry>, onOpen: (AppEntry) -> Unit, onDismiss: () -> Unit) {
    val look = LocalLook.current
    Box(
        Modifier.fillMaxSize().clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss,
        ),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Column(
            Modifier
                .padding(end = 64.dp)
                .width(230.dp)
                .heightIn(max = 420.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Ink.panel)
                .border(1.dp, Ink.line, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(letter, fontFamily = look.clock, fontWeight = FontWeight.Light, fontSize = 34.sp, color = Color.White)
            Spacer(Modifier.height(4.dp))
            Column(Modifier.verticalScroll(rememberScrollState())) {
                apps.forEach { app -> AppRow(app, null, emptyList()) { onOpen(app) } }
            }
        }
    }
}

@Composable
fun SectionHeader(title: String, action: String, onAction: () -> Unit) {
    val mono = LocalLook.current.clock
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, fontFamily = mono, fontSize = 13.sp, color = Ink.dim, letterSpacing = 0.5.sp)
        Box(Modifier.weight(1f).height(1.dp).background(Ink.line))
        Text("$action →", fontFamily = mono, fontSize = 12.sp, color = Ink.dim, modifier = Modifier.clickable(onClick = onAction))
    }
}

@Composable
private fun ClockBlock(config: Config) {
    val ctx = LocalContext.current
    val mono = LocalLook.current.clock
    val now = rememberNow()
    val weather by ctx.north.weather.state.collectAsStateWithLifecycle()
    val battery = rememberBattery()
    val date = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(now))
    val time = SimpleDateFormat(if (config.use24h) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(now))

    Row(Modifier.height(IntrinsicSize.Min)) {
        Box(Modifier.width(1.dp).fillMaxHeight().background(Ink.rule))
        Spacer(Modifier.width(18.dp))
        Column {
            Text(
                date, fontFamily = mono, fontSize = 16.sp, color = Ink.text,
                modifier = Modifier.clickable {
                    ctx.startSafely(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))
                },
            )
            Text(
                time, fontFamily = mono, fontWeight = FontWeight.Light, fontSize = 68.sp, lineHeight = 74.sp,
                letterSpacing = (-1).sp, color = Color.White,
                modifier = Modifier.clickable { ctx.startSafely(Intent(AlarmClock.ACTION_SHOW_ALARMS)) },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                val w = weather?.takeIf { now - it.fetchedAt < 3 * 60 * 60_000 } // hide weather older than 3 h
                if (config.showWeather && w != null) {
                    WeatherGlyph(w.code, w.isDay)
                    Spacer(Modifier.width(10.dp))
                    Text("${w.tempC.roundToInt()}°C · ${weatherText(w.code)}", fontFamily = mono, fontSize = 15.sp, color = Ink.text)
                }
                if (config.showBattery && battery != null) {
                    if (config.showWeather && w != null) Text(" · ", fontFamily = mono, fontSize = 15.sp, color = Ink.text)
                    Text(
                        "${battery.first}%" + if (battery.second) " ↑" else "",
                        fontFamily = mono, fontSize = 15.sp, color = if (battery.first <= 15 && !battery.second) Color(0xFFFF8A80) else Ink.text,
                    )
                }
            }
        }
    }
}

/** (percent, charging), updated by the sticky battery broadcast. */
/** Current time, refreshed by the system's minute tick and on wake or clock/time-zone changes.
 *  (A delay() loop pauses in deep sleep and shows a stale time after unlock.) */
@Composable
private fun rememberNow(): Long {
    val ctx = LocalContext.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { now = System.currentTimeMillis() }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK); addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED); addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ctx.registerReceiver(receiver, filter)
        now = System.currentTimeMillis()
        onDispose { ctx.unregisterReceiver(receiver) }
    }
    return now
}

@Composable
private fun rememberBattery(): Pair<Int, Boolean>? {
    val ctx = LocalContext.current
    var state by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                if (level >= 0) state = (level * 100 / scale) to (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL)
            }
        }
        ctx.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { receiver.onReceive(ctx, it) }
        onDispose { ctx.unregisterReceiver(receiver) }
    }
    return state
}
