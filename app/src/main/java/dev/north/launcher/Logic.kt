package dev.north.launcher

import org.json.JSONArray
import org.json.JSONObject
import java.text.Collator
import java.text.Normalizer

/** Everything the user can change. Stored as one JSON string in SharedPreferences. */
data class Config(
    val clockFont: String = "plex",
    val uiFont: String = "inter",
    val showWeather: Boolean = true,
    val showBattery: Boolean = true,
    val use24h: Boolean = true,
    val wallpaper: Boolean = true,          // false = built-in starfield
    val tint: Float = 0.45f,                // darkening over the wallpaper, 0..0.9
    val iconStyle: String = "mono",         // mono | color | none
    val notifPreviews: Boolean = true,
    val city: String = "Monastir",
    val lat: Double = 35.7643,
    val lon: Double = 10.8113,
    val favourites: List<String> = emptyList(),
    val favouritesSeeded: Boolean = false,
    val hidden: Set<String> = emptySet(),
) {
    fun encode(): String = JSONObject()
        .put("clockFont", clockFont).put("uiFont", uiFont)
        .put("showWeather", showWeather).put("showBattery", showBattery).put("use24h", use24h)
        .put("wallpaper", wallpaper).put("tint", tint.toDouble()).put("iconStyle", iconStyle)
        .put("notifPreviews", notifPreviews)
        .put("city", city).put("lat", lat).put("lon", lon)
        .put("favourites", JSONArray(favourites)).put("favouritesSeeded", favouritesSeeded)
        .put("hidden", JSONArray(hidden.sorted()))
        .toString()

    companion object {
        fun decode(s: String): Config = runCatching {
            val o = JSONObject(s)
            val d = Config()
            fun strings(key: String) = o.optJSONArray(key)?.let { a -> List(a.length()) { a.getString(it) } }
            Config(
                clockFont = o.optString("clockFont", d.clockFont),
                uiFont = o.optString("uiFont", d.uiFont),
                showWeather = o.optBoolean("showWeather", d.showWeather),
                showBattery = o.optBoolean("showBattery", d.showBattery),
                use24h = o.optBoolean("use24h", d.use24h),
                wallpaper = o.optBoolean("wallpaper", d.wallpaper),
                tint = o.optDouble("tint", d.tint.toDouble()).toFloat().coerceIn(0f, 0.9f),
                iconStyle = o.optString("iconStyle", d.iconStyle),
                notifPreviews = o.optBoolean("notifPreviews", d.notifPreviews),
                city = o.optString("city", d.city),
                lat = o.optDouble("lat", d.lat),
                lon = o.optDouble("lon", d.lon),
                favourites = strings("favourites") ?: d.favourites,
                favouritesSeeded = o.optBoolean("favouritesSeeded", d.favouritesSeeded),
                hidden = strings("hidden")?.toSet() ?: d.hidden,
            )
        }.getOrDefault(Config())
    }
}

/** Section letter for an app label: first letter, accents stripped, uppercased; anything else is "#". */
fun letterOf(label: String): String {
    val c = label.trim().firstOrNull() ?: return "#"
    if (!c.isLetter()) return "#"
    val base = Normalizer.normalize(c.toString(), Normalizer.Form.NFD).filter { it.isLetter() }
    return base.ifEmpty { c.toString() }.uppercase()
}

private val collator: Collator = Collator.getInstance().apply { strength = Collator.PRIMARY }

/** Sort by section letter first ("#" last), then by name, so each letter's apps stay together
 *  even where the collator disagrees with [letterOf] (Æ, ligatures, modifier letters). */
val labelOrder: Comparator<String> = Comparator { a, b ->
    val la = letterOf(a); val lb = letterOf(b)
    when {
        la == lb -> collator.compare(a, b)
        la == "#" -> 1
        lb == "#" -> -1
        else -> collator.compare(la, lb).takeIf { it != 0 } ?: la.compareTo(lb)
    }
}

/** Distinct section letters in display order, "#" last. */
fun lettersFor(labels: List<String>): List<String> =
    labels.map(::letterOf).distinct().sortedWith(labelOrder)

/** WMO weather code → short English condition. */
fun weatherText(code: Int): String = when (code) {
    0 -> "Clear"
    1, 2 -> "Partly cloudy"
    3 -> "Cloudy"
    45, 48 -> "Fog"
    in 51..57 -> "Drizzle"
    in 61..67 -> "Rain"
    in 71..77 -> "Snow"
    in 80..86 -> "Showers"
    in 95..99 -> "Storm"
    else -> "—"
}

/** Swap [item] with the nearest entry in direction [delta] that is in [visible], skipping the rest.
 *  Keeps entries that are temporarily absent (paused work profile, unmounted SD card). */
fun <T> List<T>.moveAmong(item: T, delta: Int, visible: Set<T>): List<T> {
    val i = indexOf(item)
    if (i < 0) return this
    var j = i + delta
    while (j in indices && this[j] !in visible) j += delta
    if (j !in indices) return this
    return toMutableList().apply { this[i] = this[j]; this[j] = item }
}

/** Move [item] one step up (-1) or down (+1); no-op at the ends or if absent. */
fun <T> List<T>.move(item: T, delta: Int): List<T> {
    val i = indexOf(item); val j = i + delta
    if (i < 0 || j !in indices) return this
    return toMutableList().apply { this[i] = this[j]; this[j] = item }
}
