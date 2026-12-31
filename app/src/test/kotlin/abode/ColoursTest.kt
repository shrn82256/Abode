// Palette selection, contrast across accents and themes, and status colouring.
package abode

import abode.home.*
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.*
import org.junit.Test

class ColoursTest {
    private val accents =
        listOf(
                null,
                0xFFD81B60,
                0xFFFFFF00,
                0xFF000000,
                0xFFFFFFFF,
                0xFF0000FF,
                0xFF00FF00,
                0xFF808080,
                0xFFFF9800,
            )
            .map { it?.let(::Color) }

    private fun palettes() =
        listOf(false to false, true to false, true to true).flatMap { (dark, amoled) ->
            accents.map { abodePalette(dark, amoled, custom = it) } +
                abodePalette(dark, amoled, if (dark) darkColorScheme() else lightColorScheme())
        }

    private fun reads(name: String, ink: Color, on: Color, ratio: Float = 4.5f) =
        assertTrue("$name ${contrast(ink, on)}", contrast(ink, on) >= ratio)

    @Test
    fun everyAccentKeepsTextReadable() =
        palettes().forEach { p ->
            for (on in listOf(p.bg, p.surface, p.raised)) {
                reads("Ink", p.ink, on)
                reads("Dim", p.dim, on)
                reads("Accent on neutral", p.accent, on)
            }
            reads("Accent on selected", p.accent, p.badge)
            reads("On active", p.onActive, p.active)
            reads("Active fill", p.active, p.surface, 3f)
            reads("Hero text", Color.White, p.heroEnd)
            reads("Hero detail", p.heroDim, p.heroEnd)
            reads("Hero button", p.heroStart, p.bright)
            reads("Chart bars", p.bar, p.heroEnd, 3f)
        }

    @Test
    fun categoryAndStatusColoursReadOnCardsAndIgnoreTheAccent() {
        palettes().forEach { p ->
            Tone.entries.forEach { reads(it.name, p.tone(it), p.surface) }
        }
        Tone.entries.forEach {
            assertEquals(abodePalette(true).tone(it), abodePalette(true, custom = Color.Red).tone(it))
        }
    }

    @Test
    fun amoledStaysBlackWithEveryAccent() {
        assertEquals(Color.Black, abodePalette(true, true, darkColorScheme()).bg)
        accents.forEach { assertEquals(Color.Black, abodePalette(true, true, custom = it).bg) }
        assertNotEquals(Color.Black, abodePalette(false, true).bg)
    }

    @Test
    fun systemColoursAreTheDefaultButNeverReplaceAChoice() {
        assertTrue(usesSystemColours(emptyMap(), 36))
        assertTrue(usesSystemColours(mapOf("theme" to "AMOLED"), 36))
        assertTrue(usesSystemColours(mapOf("dynamic" to "true"), 31))
        assertFalse(usesSystemColours(mapOf("dynamic" to "false"), 36))
        assertFalse(usesSystemColours(mapOf("accent" to "#D81B60"), 36))
        assertFalse(usesSystemColours(mapOf("dynamic" to "true"), 30))
    }

    @Test
    fun tealTokensMatchTheReference() {
        assertEquals(Color(0xFF85E9CB), abodePalette(true).active)
        assertEquals(Color(0xFF007E6E), abodePalette(false).active)
    }

    @Test
    fun statusColouringKeepsTheWords() {
        val p = abodePalette(true)
        val line = p.status("Off · Conflicting power report · 1.36 kWh")
        assertEquals("Off · Conflicting power report · 1.36 kWh", line.text)
        val span = line.spanStyles.single()
        assertEquals("Conflicting power report", line.text.substring(span.start, span.end))
        assertEquals(p.tone(Tone.ERROR), span.item.color)
        assertEquals(2, p.status("Offline · unknown").spanStyles.size)
        assertEquals(1, p.status("2 of 3 on · 1 unknown").spanStyles.size)
        assertTrue(p.status("Off · 0 unknown · Offline Right").spanStyles.isEmpty())
    }
}
