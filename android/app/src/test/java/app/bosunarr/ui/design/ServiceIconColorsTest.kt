package app.bosunarr.ui.design

import androidx.compose.ui.graphics.Color
import app.bosunarr.data.ServiceType
import org.junit.Assert.assertEquals
import org.junit.Test

/** The tonal service icon colours must match docs/design/icons.html (Option 1, approved) exactly. */
class ServiceIconColorsTest {
    @Test
    fun lightBrightBrandUsesDarkerGlyph() {
        // Sonarr #35C5F4: average RGB 164.7 > 150, so the glyph is mixed 45 % towards black.
        val c = serviceIconColors(Color(0xFF35C5F4), dark = false)
        assertEquals(Color(0xFFD7F3FD), c.container)
        assertEquals(Color(0xFF1D6C86), c.glyph)
    }

    @Test
    fun lightDarkBrandUsesLighterMix() {
        // Lidarr #159552: average RGB 84, so the glyph is mixed only 15 % towards black.
        assertEquals(Color(0xFF127F46), serviceIconColors(Color(0xFF159552), dark = false).glyph)
    }

    @Test
    fun darkMixesTowardsTheDarkBackgroundAndWhite() {
        val c = serviceIconColors(Color(0xFF35C5F4), dark = true)
        assertEquals(Color(0xFF194653), c.container)
        assertEquals(Color(0xFF7CD9F8), c.glyph)
    }

    @Test
    fun everyServiceHasItsOwnGlyph() {
        // Seerr's two ids share one glyph; every other type has a distinct one.
        val glyphs = ServiceType.entries.filter { it != ServiceType.Overseerr }.map { serviceGlyph(it) }
        assertEquals(glyphs.size, glyphs.toSet().size)
        assertEquals(serviceGlyph(ServiceType.Jellyseerr), serviceGlyph(ServiceType.Overseerr))
    }
}
