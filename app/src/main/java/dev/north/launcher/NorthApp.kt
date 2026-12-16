package dev.north.launcher

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Telephony
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class NorthApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var config: ConfigStore; private set
    lateinit var apps: AppRepo; private set
    lateinit var weather: WeatherRepo; private set

    override fun onCreate() {
        super.onCreate()
        config = ConfigStore(this)
        apps = AppRepo(this, scope)
        weather = WeatherRepo(this, scope)
        apps.reload()
    }
}

val Context.north get() = applicationContext as NorthApp

class ConfigStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("north", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(Config.decode(sp.getString("config", "") ?: ""))
    val state: StateFlow<Config> = _state

    @Synchronized fun update(change: (Config) -> Config) {
        val next = change(_state.value)
        if (next == _state.value) return
        _state.value = next
        sp.edit().putString("config", next.encode()).apply()
    }
}

/** One launchable activity. [key] = "package/activity", stable across restarts. */
data class AppEntry(
    val key: String,
    val label: String,
    val pkg: String,
    val component: ComponentName,
    val user: UserHandle,
    val icon: ImageBitmap,
) {
    val letter: String = letterOf(label)
}

class AppRepo(private val ctx: Context, private val scope: CoroutineScope) {
    private val la = ctx.getSystemService(LauncherApps::class.java)
    private val _all = MutableStateFlow<List<AppEntry>>(emptyList())
    val all: StateFlow<List<AppEntry>> = _all

    private var job: Job? = null
    private var generation = 0

    init {
        la.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(p: String, u: UserHandle) = reload()
            override fun onPackageAdded(p: String, u: UserHandle) = reload()
            override fun onPackageChanged(p: String, u: UserHandle) = reload()
            override fun onPackagesAvailable(p: Array<out String>, u: UserHandle, r: Boolean) = reload()
            override fun onPackagesUnavailable(p: Array<out String>, u: UserHandle, r: Boolean) = reload()
        })
    }

    /** Reload the app list. Bursts of package events collapse into one load; only the newest
     *  load may publish, so a slow older load can't bring back an app that was just removed. */
    @Synchronized fun reload() {
        job?.cancel()
        val gen = ++generation
        job = scope.launch {
            if (gen > 1) delay(250) // debounce package-event bursts, but not the first load
            val list = runCatching { load() }.getOrNull() ?: return@launch
            synchronized(this@AppRepo) { if (gen != generation) return@launch; _all.value = list }
            runCatching { seedFavourites(list) }
        }
    }

    private fun load(): List<AppEntry> {
            val iconPx = (40 * ctx.resources.displayMetrics.density).toInt()
            val users = ctx.getSystemService(UserManager::class.java).userProfiles
            return users.flatMap { user ->
                // A profile being removed (or MIUI Dual Apps) can throw: skip it, keep the rest.
                runCatching { la.getActivityList(null, user) }.getOrDefault(emptyList()).mapNotNull { info ->
                    val cn = info.componentName
                    if (cn.packageName == ctx.packageName) return@mapNotNull null
                    runCatching {
                        AppEntry(
                            key = "${cn.packageName}/${cn.className}" + if (user == Process.myUserHandle()) "" else "@${user.hashCode()}",
                            label = info.label.toString().trim(),
                            pkg = cn.packageName,
                            component = cn,
                            user = user,
                            icon = info.getIcon(0).toBitmap(iconPx, iconPx, Bitmap.Config.ARGB_8888).asImageBitmap(),
                        )
                    }.getOrNull()
                }
            }.sortedWith(compareBy(labelOrder) { it.label })
    }

    /** First run only: pick sensible favourites from what is installed. */
    private fun seedFavourites(list: List<AppEntry>) {
        val store = (ctx.applicationContext as NorthApp).config
        if (store.state.value.favouritesSeeded || list.isEmpty()) return
        val pm = ctx.packageManager
        val dialer = pm.resolveActivity(Intent(Intent.ACTION_DIAL), 0)?.activityInfo?.packageName
        val sms = Telephony.Sms.getDefaultSmsPackage(ctx)
        val camera = pm.resolveActivity(Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), 0)?.activityInfo?.packageName
        val wanted = listOfNotNull(dialer, sms, "com.whatsapp", "com.anthropic.claude", "md.obsidian", "com.android.chrome", camera, "com.kanout.mawaqit")
        val keys = wanted.mapNotNull { p -> list.firstOrNull { it.pkg == p }?.key }.distinct()
        store.update { it.copy(favourites = keys, favouritesSeeded = true) }
    }

    fun launch(app: AppEntry) = runCatching { la.startMainActivity(app.component, app.user, null, null) }
    fun appInfo(app: AppEntry) = runCatching { la.startAppDetailsActivity(app.component, app.user, null, null) }
    /** ACTION_DELETE always targets the personal profile, so work-profile apps use App info instead. */
    fun canUninstall(app: AppEntry) = app.user == Process.myUserHandle()
    fun uninstall(app: AppEntry) = runCatching {
        ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

data class Weather(val tempC: Double, val code: Int, val isDay: Boolean, val fetchedAt: Long)
data class Place(val name: String, val country: String, val lat: Double, val lon: Double)

class WeatherRepo(ctx: Context, private val scope: CoroutineScope) {
    private val sp = ctx.getSharedPreferences("weather", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(cached())
    val state: StateFlow<Weather?> = _state
    @Volatile private var wanted: Pair<Double, Double>? = null

    private fun cached(): Weather? = if (!sp.contains("at")) null else Weather(
        sp.getFloat("t", 0f).toDouble(), sp.getInt("c", -1), sp.getBoolean("d", true), sp.getLong("at", 0)
    )

    /** Refresh if older than 30 min (or [force]). Failures keep the last value. */
    fun refresh(lat: Double, lon: Double, force: Boolean = false) {
        val last = _state.value
        if (!force && last != null && System.currentTimeMillis() - last.fetchedAt < 30 * 60_000) return
        synchronized(this) { wanted = lat to lon }
        scope.launch(Dispatchers.IO) {
            val o = getJson("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day")
                ?.optJSONObject("current") ?: return@launch
            val w = Weather(o.optDouble("temperature_2m"), o.optInt("weather_code", -1), o.optInt("is_day", 1) == 1, System.currentTimeMillis())
            if (w.tempC.isNaN()) return@launch
            synchronized(this@WeatherRepo) {
                if (wanted != (lat to lon)) return@launch // the user picked another city meanwhile
                sp.edit().putFloat("t", w.tempC.toFloat()).putInt("c", w.code).putBoolean("d", w.isDay).putLong("at", w.fetchedAt).apply()
                _state.value = w
            }
        }
    }

    fun clear() { sp.edit().clear().apply(); _state.value = null }

    /** City search, called only from settings when the user types a city. */
    suspend fun searchCity(name: String): List<Place> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(name.trim(), "UTF-8")
        val a = getJson("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=6&language=en&format=json")
            ?.optJSONArray("results") ?: return@withContext emptyList()
        runCatching {
            List(a.length()) { a.getJSONObject(it) }
                .map { Place(it.optString("name"), it.optString("country"), it.optDouble("latitude"), it.optDouble("longitude")) }
                .filter { !it.lat.isNaN() && !it.lon.isNaN() && it.name.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun getJson(url: String): JSONObject? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8_000; c.readTimeout = 8_000
        try {
            if (c.responseCode != 200) null else JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally { c.disconnect() }
    }.getOrNull()
}
