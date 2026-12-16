package dev.north.launcher.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.north.launcher.AppEntry
import dev.north.launcher.Config
import dev.north.launcher.NotifStore
import dev.north.launcher.Place
import dev.north.launcher.north
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(all: List<AppEntry>, config: Config, close: () -> Unit) {
    val ctx = LocalContext.current
    val store = ctx.north.config
    val weather = ctx.north.weather
    fun set(change: (Config) -> Config) = store.update(change)

    var notifAccess by remember { mutableStateOf(NotifStore.hasAccess(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { notifAccess = NotifStore.hasAccess(ctx) }

    LazyColumn(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.82f)).windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.ime)),
        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 24.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Settings", fontFamily = LocalLook.current.clock, fontWeight = FontWeight.Light, fontSize = 34.sp, modifier = Modifier.weight(1f))
                Text("Done", fontSize = 15.sp, color = Ink.dim, modifier = Modifier.clickable(onClick = close).padding(8.dp))
            }
        }

        section("Clock font")
        fontChoices.forEach { f ->
            item(key = "clock-${f.id}") {
                Choice(selected = config.clockFont == f.id, onClick = { set { it.copy(clockFont = f.id) } }) {
                    Text("21:47", fontFamily = f.family, fontWeight = FontWeight.Light, fontSize = 26.sp, modifier = Modifier.width(110.dp))
                    Text(f.name, fontSize = 14.sp, color = Ink.dim)
                }
            }
        }

        section("Text font")
        fontChoices.forEach { f ->
            item(key = "ui-${f.id}") {
                Choice(selected = config.uiFont == f.id, onClick = { set { it.copy(uiFont = f.id) } }) {
                    Text("WhatsApp", fontFamily = f.family, fontSize = 18.sp, modifier = Modifier.width(140.dp))
                    Text(f.name, fontSize = 14.sp, color = Ink.dim)
                }
            }
        }

        section("Home")
        item { Toggle("Weather", config.showWeather) { v -> set { it.copy(showWeather = v) }; if (v) weather.refresh(config.lat, config.lon, force = true) } }
        item { Toggle("Battery", config.showBattery) { v -> set { it.copy(showBattery = v) } } }
        item { Toggle("24-hour clock", config.use24h) { v -> set { it.copy(use24h = v) } } }
        item { Toggle("Notification previews under apps", config.notifPreviews) { v -> set { it.copy(notifPreviews = v) } } }
        if (config.notifPreviews && !notifAccess) item {
            Action("Allow notification access", "Needed for previews. Text stays on this phone.") {
                ctx.startSafely(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }

        section("Weather city")
        item { CityPicker(config, onPick = { p ->
            set { it.copy(city = p.name, lat = p.lat, lon = p.lon) }
            weather.clear() // don't show the old city's weather while the new one loads
            weather.refresh(p.lat, p.lon, force = true)
        }) }

        section("Background")
        item { Choice(config.wallpaper, { set { it.copy(wallpaper = true) } }) { Text("Your wallpaper", fontSize = 16.sp) } }
        item { Choice(!config.wallpaper, { set { it.copy(wallpaper = false) } }) { Text("Starfield", fontSize = 16.sp) } }
        if (config.wallpaper) item {
            Column(Modifier.padding(vertical = 6.dp)) {
                Text("Darken wallpaper  ${(config.tint * 100).toInt()}%", fontSize = 14.sp, color = Ink.dim)
                Slider(
                    value = config.tint, onValueChange = { v -> set { it.copy(tint = v) } }, valueRange = 0f..0.9f,
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Ink.line),
                )
            }
        }

        section("Icons")
        listOf("mono" to "Grayscale", "color" to "Colour", "none" to "No icons").forEach { (id, name) ->
            item(key = "icon-$id") { Choice(config.iconStyle == id, { set { it.copy(iconStyle = id) } }) { Text(name, fontSize = 16.sp) } }
        }

        val hidden = all.filter { it.key in config.hidden }
        if (hidden.isNotEmpty()) {
            section("Hidden apps")
            hidden.forEach { app ->
                item(key = "hidden-${app.key}") {
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(app.label, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text("Show", fontSize = 14.sp, color = Ink.dim, modifier = Modifier.clickable { set { it.copy(hidden = it.hidden - app.key) } }.padding(8.dp))
                    }
                }
            }
        }

        section("System")
        item { Action("Set as default home app", "Choose North in the list that opens.") { ctx.startSafely(Intent(Settings.ACTION_HOME_SETTINGS)) } }
        item { Action("Wallpaper", "Pick the image behind North.") { ctx.startSafely(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")) } }
        item { Spacer(Modifier.height(40.dp)) }
    }
}

private fun LazyListScope.section(title: String) = item(key = "section-$title") {
    Column(Modifier.padding(top = 28.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontFamily = LocalLook.current.clock, fontSize = 13.sp, color = Ink.dim)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f).height(1.dp).background(Ink.line))
        }
    }
}

@Composable
private fun Choice(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(14.dp).border(1.dp, if (selected) Color.White else Ink.faint, CircleShape).padding(3.dp)
                .background(if (selected) Color.White else Color.Transparent, CircleShape),
        )
        Spacer(Modifier.width(16.dp))
        content()
    }
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = value, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black, checkedTrackColor = Color.White,
                uncheckedThumbColor = Ink.dim, uncheckedTrackColor = Color(0xFF1A1A1A), uncheckedBorderColor = Ink.line,
            ),
        )
    }
}

@Composable
private fun Action(label: String, hint: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Text("$label  →", fontSize = 16.sp)
        Text(hint, fontSize = 13.sp, color = Ink.faint)
    }
}

@Composable
private fun CityPicker(config: Config, onPick: (Place) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun search() {
        if (text.isBlank() || busy) return
        busy = true
        scope.launch { results = ctx.north.weather.searchCity(text); busy = false }
    }
    Column {
        Text("Now: ${config.city}", fontSize = 14.sp, color = Ink.dim)
        Spacer(Modifier.height(8.dp))
        BasicTextField(
            value = text, onValueChange = { text = it; results = null }, singleLine = true,
            textStyle = TextStyle(color = Ink.text, fontSize = 15.sp, fontFamily = LocalLook.current.ui),
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { search() }),
            modifier = Modifier.fillMaxWidth().height(42.dp)
                .background(Color(0xFF0E0E0E), RoundedCornerShape(10.dp)).border(1.dp, Ink.line, RoundedCornerShape(10.dp)),
            decorationBox = { inner ->
                Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        if (text.isEmpty()) Text("Type a city, then search", color = Ink.faint, fontSize = 15.sp)
                        inner()
                    }
                    Text(if (busy) "…" else "Search", fontSize = 14.sp, color = Ink.dim, modifier = Modifier.clickable { search() })
                }
            },
        )
        results?.let { list ->
            if (list.isEmpty()) Text("No city found. Check the spelling or your connection.", fontSize = 13.sp, color = Ink.faint, modifier = Modifier.padding(top = 8.dp))
            list.forEach { p ->
                Text(
                    "${p.name}, ${p.country}", fontSize = 15.sp,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(p); results = null; text = "" }.padding(vertical = 10.dp),
                )
            }
        }
    }
}

