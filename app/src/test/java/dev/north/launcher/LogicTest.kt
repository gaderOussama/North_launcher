package dev.north.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class LogicTest {

    // AC-4 / AC-5: alphabet letters come from app labels
    @Test fun letterOf_usesFirstLetterUppercased() {
        assertEquals("W", letterOf("whatsApp"))
        assertEquals("E", letterOf("Écran"))          // accent stripped
        assertEquals("#", letterOf("1Password"))
        assertEquals("#", letterOf("  "))
        assertEquals("ق", letterOf("قرآن"))            // non-Latin letters kept
    }

    @Test fun lettersFor_isSortedAndDistinct() {
        assertEquals(listOf("C", "M", "W", "#"), lettersFor(listOf("WhatsApp", "chrome", "Claude", "Maps", "9gag")))
    }

    // Review finding 3: sort order must keep each letter's apps together, or the drawer gets
    // duplicate header keys and LazyColumn crashes.
    @Test fun labelOrder_keepsEachLetterContiguous() {
        val labels = listOf("Amazon", "Æther", "Adobe", "ﬁle", "Files", "Zed", "ʻOkina", "9gag", "éclair", "Echo")
        val letters = labels.sortedWith(labelOrder).map(::letterOf)
        val runs = letters.fold(mutableListOf<String>()) { acc, l -> if (acc.lastOrNull() != l) acc.add(l); acc }
        assertEquals("letters repeat after a gap: $letters", runs.distinct(), runs)
        assertEquals("#", letters.last())
    }

    // AC-2: weather line text
    @Test fun weatherText_mapsWmoCodes() {
        assertEquals("Clear", weatherText(0))
        assertEquals("Partly cloudy", weatherText(2))
        assertEquals("Cloudy", weatherText(3))
        assertEquals("Fog", weatherText(48))
        assertEquals("Drizzle", weatherText(53))
        assertEquals("Rain", weatherText(63))
        assertEquals("Snow", weatherText(75))
        assertEquals("Showers", weatherText(81))
        assertEquals("Storm", weatherText(95))
        assertEquals("—", weatherText(-1))
    }

    // Favourites reorder from the long-press menu
    // Review round 2: reordering must not drop favourites that are temporarily not installed.
    @Test fun moveAmong_skipsHiddenAndKeepsThem() {
        val visible = setOf("a", "c", "d")
        assertEquals(listOf("c", "x", "a", "d"), listOf("a", "x", "c", "d").moveAmong("a", +1, visible))
        assertEquals(listOf("c", "x", "a", "d"), listOf("a", "x", "c", "d").moveAmong("c", -1, visible))
        assertEquals(listOf("a", "x", "c", "d"), listOf("a", "x", "c", "d").moveAmong("d", +1, visible))
    }

    @Test fun move_swapsWithinBounds() {
        assertEquals(listOf("b", "a", "c"), listOf("a", "b", "c").move("a", +1))
        assertEquals(listOf("a", "c", "b"), listOf("a", "b", "c").move("c", -1))
        assertEquals(listOf("a", "b", "c"), listOf("a", "b", "c").move("a", -1))
        assertEquals(listOf("a", "b", "c"), listOf("a", "b", "c").move("c", +1))
        assertEquals(listOf("a", "b", "c"), listOf("a", "b", "c").move("zz", +1))
    }

    // Settings survive a save/load round trip, incl. favourite order and hidden set
    @Test fun config_roundTrips() {
        val c = Config(
            clockFont = "jetbrains", uiFont = "geist", use24h = false, tint = 0.6f,
            favourites = listOf("com.whatsapp/x.Main", "md.obsidian/y.Main"),
            hidden = setOf("com.kick.mobile/z.Main"), city = "Sousse", lat = 35.8, lon = 10.6,
        )
        assertEquals(c, Config.decode(c.encode()))
    }

    @Test fun config_decodeGarbageGivesDefaults() {
        assertEquals(Config(), Config.decode("not json"))
        assertEquals(Config(), Config.decode(""))
    }
}
