@file:OptIn(ExperimentalTextApi::class)

package dev.north.launcher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import dev.north.launcher.R

object Ink {
    val text = Color(0xFFEDEDED)
    val dim = Color(0xFF9A9A9A)
    val faint = Color(0xFF5E5E5E)
    val line = Color(0xFF262626)
    val tile = Color(0xFF141414)
    val panel = Color(0xFF0E0E0E)
    val rule = Color(0xFF4A4A4A)
}

data class FontChoice(val id: String, val name: String, val family: FontFamily)

private fun variable(res: Int) = FontFamily(
    listOf(300, 400, 500).map { w ->
        Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    }
)

val fontChoices: List<FontChoice> = listOf(
    FontChoice("plex", "IBM Plex Mono", FontFamily(Font(R.font.plex_mono_light, FontWeight.Light), Font(R.font.plex_mono_regular, FontWeight.Normal))),
    FontChoice("jetbrains", "JetBrains Mono", variable(R.font.jetbrains_mono)),
    FontChoice("space", "Space Mono", FontFamily(Font(R.font.space_mono, FontWeight.Normal))),
    FontChoice("geistmono", "Geist Mono", variable(R.font.geist_mono)),
    FontChoice("geist", "Geist", variable(R.font.geist)),
    FontChoice("inter", "Inter", variable(R.font.inter)),
    FontChoice("system", "System", FontFamily.Default),
)

fun fontFor(id: String): FontFamily = (fontChoices.firstOrNull { it.id == id } ?: fontChoices.first()).family
