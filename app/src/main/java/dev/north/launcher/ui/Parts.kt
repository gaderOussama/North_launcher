@file:OptIn(ExperimentalFoundationApi::class)

package dev.north.launcher.ui

import android.annotation.SuppressLint
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.north.launcher.AppEntry
import dev.north.launcher.Config
import dev.north.launcher.north
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

enum class Screen { Home, Drawer, Settings }

data class Look(val clock: FontFamily, val ui: FontFamily, val iconStyle: String)

val LocalLook = staticCompositionLocalOf { Look(FontFamily.Monospace, FontFamily.Default, "mono") }

@Composable
fun Root(screen: MutableState<Screen>) {
    val app = LocalContext.current.north
    val config by app.config.state.collectAsStateWithLifecycle()
    val all by app.apps.all.collectAsStateWithLifecycle()
    val visible = remember(all, config.hidden) { all.filter { it.key !in config.hidden } }
    val look = Look(fontFor(config.clockFont), fontFor(config.uiFont), config.iconStyle)

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color.White, onPrimary = Color.Black, background = Color.Black,
            surface = Color(0xFF121212), surfaceContainer = Color(0xFF161616), onSurface = Ink.text,
        )
    ) {
        CompositionLocalProvider(
            LocalLook provides look,
            androidx.compose.material3.LocalTextStyle provides TextStyle(color = Ink.text, fontFamily = look.ui),
        ) {
            Box(Modifier.fillMaxSize()) {
                Background(config)
                AnimatedContent(
                    targetState = screen.value,
                    transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                    label = "screen",
                ) { s ->
                    when (s) {
                        Screen.Home -> Home(visible, config, openDrawer = { screen.value = Screen.Drawer }, openSettings = { screen.value = Screen.Settings })
                        Screen.Drawer -> Drawer(visible, config, close = { screen.value = Screen.Home })
                        Screen.Settings -> SettingsScreen(all, config, close = { screen.value = Screen.Home })
                    }
                }
                // Back never leaves the home screen; elsewhere it returns home.
                BackHandler { screen.value = Screen.Home }
            }
        }
    }
}

@Composable
fun Background(config: Config) {
    if (config.wallpaper) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = config.tint)))
    } else {
        Starfield(Modifier.fillMaxSize())
    }
}

@Composable
fun Starfield(modifier: Modifier) {
    val stars = remember {
        val r = Random(7)
        List(140) { Triple(r.nextFloat(), r.nextFloat(), 0.1f + r.nextFloat() * 0.55f) }
    }
    Canvas(modifier.background(Color.Black)) {
        stars.forEach { (x, y, a) ->
            drawCircle(Color.White.copy(alpha = a), radius = if (a > 0.58f) 1.6f else 1f, center = Offset(x * size.width, y * size.height))
        }
        val c = Offset(size.width * 0.82f, size.height * 0.16f)
        val s = 11.dp.toPx(); val k = s * 0.12f
        val p = Path().apply {
            moveTo(c.x, c.y - s)
            quadraticTo(c.x + k, c.y - k, c.x + s, c.y)
            quadraticTo(c.x + k, c.y + k, c.x, c.y + s)
            quadraticTo(c.x - k, c.y + k, c.x - s, c.y)
            quadraticTo(c.x - k, c.y - k, c.x, c.y - s)
            close()
        }
        drawPath(p, Color.White)
    }
}

private val grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
fun AppIcon(app: AppEntry, size: Dp = 34.dp) {
    val style = LocalLook.current.iconStyle
    if (style == "none") return
    val shape = RoundedCornerShape(size * 0.3f)
    Box(
        Modifier.size(size).clip(shape).background(Ink.tile).border(1.dp, Ink.line, shape),
        contentAlignment = Alignment.Center,
    ) {
        Image(app.icon, contentDescription = null, modifier = Modifier.size(size * 0.7f), colorFilter = if (style == "mono") grayscale else null)
    }
}

data class MenuAction(val label: String, val run: () -> Unit)

/** One app line: icon tile, name, optional notification preview, long-press menu. */
@Composable
fun AppRow(app: AppEntry, preview: String?, actions: List<MenuAction>, onOpen: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val look = LocalLook.current
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .combinedClickable(onClick = onOpen, onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); open = true })
                .padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(app)
            if (look.iconStyle != "none") Spacer(Modifier.width(16.dp))
            Column {
                Text(app.label, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (preview != null) {
                    Text(preview, fontSize = 12.sp, color = Ink.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { a ->
                DropdownMenuItem(
                    text = { Text(a.label, color = Ink.text, fontFamily = look.ui) },
                    onClick = { open = false; a.run() },
                )
            }
        }
    }
}

/**
 * Niagara-style alphabet: letters swell and slide left around the finger.
 * [onLetter] fires on every new letter while dragging; [onRelease] when the finger lifts.
 */
@Composable
fun WaveAlphabet(
    letters: List<String>,
    modifier: Modifier = Modifier,
    onLetter: (String) -> Unit,
    onRelease: (String) -> Unit = {},
) {
    if (letters.isEmpty()) return
    val itemH = 20.dp
    val hPx = with(LocalDensity.current) { itemH.toPx() }
    val haptic = LocalHapticFeedback.current
    var fingerY by remember { mutableStateOf<Float?>(null) }
    var current by remember { mutableIntStateOf(-1) }
    val font = LocalLook.current.clock
    val latestOnLetter by rememberUpdatedState(onLetter)
    val latestOnRelease by rememberUpdatedState(onRelease)

    Column(
        modifier
            .width(44.dp)
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    fun at(y: Float) {
                        fingerY = y
                        val i = (y / hPx).toInt().coerceIn(0, letters.lastIndex)
                        if (i != current) {
                            current = i
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnLetter(letters[i])
                        }
                    }
                    down.consume(); at(down.position.y)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        change.consume(); at(change.position.y)
                    }
                    val last = letters.getOrNull(current)
                    fingerY = null; current = -1
                    if (last != null) latestOnRelease(last)
                }
            },
    ) {
        letters.forEachIndexed { i, l ->
            val target = fingerY?.let { max(0f, 1f - abs(i * hPx + hPx / 2 - it) / (hPx * 3.4f)) } ?: 0f
            val k by animateFloatAsState(target, tween(90), label = "wave")
            Box(Modifier.height(itemH).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    l, fontFamily = font, fontSize = 12.sp,
                    color = lerp(Ink.faint, Color.White, k),
                    modifier = Modifier.graphicsLayer {
                        translationX = -k * 34.dp.toPx()
                        scaleX = 1f + k * 0.9f; scaleY = scaleX
                    },
                )
            }
        }
    }
}

/** Sun, moon or cloud, drawn as thin lines so it matches any font. */
@Composable
fun WeatherGlyph(code: Int, isDay: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.size(15.dp)) {
        val w = size.width; val c = center; val stroke = Stroke(1.3.dp.toPx())
        when {
            code <= 1 && isDay -> {
                drawCircle(Color.White, w * 0.2f, c, style = stroke)
                for (a in 0 until 8) {
                    val rad = Math.toRadians(a * 45.0)
                    val d = Offset(kotlin.math.cos(rad).toFloat(), kotlin.math.sin(rad).toFloat())
                    drawLine(Color.White, c + d * (w * 0.32f), c + d * (w * 0.46f), 1.3.dp.toPx())
                }
            }
            code <= 1 -> {
                val moon = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, w * 0.42f)) }
                val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c + Offset(w * 0.24f, -w * 0.16f), w * 0.36f)) }
                drawPath(Path.combine(PathOperation.Difference, moon, bite), Color.White)
            }
            else -> {
                // One outlined cloud: two puffs and a flat base merged into a single shape.
                fun oval(cx: Float, cy: Float, r: Float) = Path().apply {
                    addOval(androidx.compose.ui.geometry.Rect(Offset(w * cx, w * cy), w * r))
                }
                val base = Path().apply {
                    addRoundRect(androidx.compose.ui.geometry.RoundRect(w * 0.08f, w * 0.5f, w * 0.92f, w * 0.82f, w * 0.16f, w * 0.16f))
                }
                val cloud = Path.combine(PathOperation.Union, Path.combine(PathOperation.Union, oval(0.38f, 0.5f, 0.2f), oval(0.62f, 0.44f, 0.24f)), base)
                drawPath(cloud, Color.White, style = stroke)
            }
        }
    }
}

@SuppressLint("WrongConstant")
fun expandNotifications(ctx: Context) {
    runCatching {
        val sb = ctx.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(sb)
    }
}

fun Context.startSafely(intent: android.content.Intent) =
    runCatching { startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
