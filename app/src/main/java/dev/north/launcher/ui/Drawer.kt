package dev.north.launcher.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.north.launcher.AppEntry
import dev.north.launcher.Config
import dev.north.launcher.NotifStore
import dev.north.launcher.north
import kotlinx.coroutines.launch

private sealed interface Line {
    val key: String
    data class Header(val letter: String) : Line { override val key = "h:$letter" }
    data class App(val app: AppEntry) : Line { override val key = "a:${app.key}" }
}

@Composable
fun Drawer(apps: List<AppEntry>, config: Config, close: () -> Unit) {
    val ctx = LocalContext.current
    val repo = ctx.north.apps
    val store = ctx.north.config
    val look = LocalLook.current
    val keyboard = LocalSoftwareKeyboardController.current
    val notifs by NotifStore.latest.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var bigLetter by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val shown = remember(apps, query) {
        val q = query.trim()
        if (q.isEmpty()) apps else apps.filter { it.label.contains(q, ignoreCase = true) }
    }
    val lines = remember(shown) {
        buildList {
            var last: String? = null
            shown.forEach { a ->
                if (a.letter != last) { add(Line.Header(a.letter)); last = a.letter }
                add(Line.App(a))
            }
        }
    }
    val headerIndex = remember(lines) { lines.withIndex().filter { it.value is Line.Header }.associate { (it.value as Line.Header).letter to it.index } }

    fun open(app: AppEntry) { keyboard?.hide(); repo.launch(app); query = ""; close() }

    // Pulling down past the top of the list closes it.
    val pullToClose = remember {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    pulled += available.y
                    if (pulled > 220f) { pulled = 0f; keyboard?.hide(); close() }
                } else pulled = 0f
                return Offset.Zero
            }
        }
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.ime))) {
        Spacer(Modifier.height(16.dp))
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(color = Ink.text, fontFamily = look.ui, fontSize = 15.sp),
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { shown.firstOrNull()?.let(::open) }),
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .height(44.dp)
                .background(Color(0xFF0E0E0E), RoundedCornerShape(999.dp))
                .border(1.dp, Ink.line, RoundedCornerShape(999.dp)),
            decorationBox = { inner ->
                Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("Search ${apps.size} apps", color = Ink.faint, fontSize = 15.sp)
                        inner()
                    }
                }
            },
        )
        Spacer(Modifier.height(8.dp))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 28.dp, end = 56.dp, bottom = 24.dp),
                modifier = Modifier.fillMaxSize().nestedScroll(pullToClose),
            ) {
                items(lines, key = { it.key }) { line ->
                    when (line) {
                        is Line.Header -> Row(Modifier.padding(top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(line.letter, fontFamily = look.clock, fontSize = 13.sp, color = Ink.dim)
                            Spacer(Modifier.width(10.dp))
                            Box(Modifier.weight(1f).height(1.dp).background(Ink.line))
                        }
                        is Line.App -> {
                            val app = line.app
                            val pinned = app.key in config.favourites
                            AppRow(
                                app = app,
                                preview = if (config.notifPreviews) notifs[app.pkg] else null,
                                actions = listOfNotNull(
                                    if (pinned) MenuAction("Unpin from home") { store.update { it.copy(favourites = it.favourites - app.key) } }
                                    else if (config.favourites.count { k -> apps.any { it.key == k } } < MAX_FAVOURITES) MenuAction("Pin to home") { store.update { it.copy(favourites = it.favourites + app.key) } }
                                    else MenuAction("Pin to home (full)") {
                                        Toast.makeText(ctx, "Home holds $MAX_FAVOURITES apps. Unpin one first.", Toast.LENGTH_SHORT).show()
                                    },
                                    MenuAction("Hide") { store.update { it.copy(hidden = it.hidden + app.key, favourites = it.favourites - app.key) } },
                                    MenuAction("App info") { repo.appInfo(app) },
                                    if (repo.canUninstall(app)) MenuAction("Uninstall") { repo.uninstall(app) } else null,
                                ),
                                onOpen = { open(app) },
                            )
                        }
                    }
                }
            }

            WaveAlphabet(
                letters = headerIndex.keys.toList(),
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp),
                onLetter = { l ->
                    bigLetter = l
                    headerIndex[l]?.let { scope.launch { listState.scrollToItem(it) } }
                },
                onRelease = { bigLetter = null },
            )

            bigLetter?.let {
                Text(
                    it, fontFamily = look.clock, fontWeight = FontWeight.Light, fontSize = 88.sp, color = Color.White,
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 96.dp),
                )
            }
        }
    }
}
