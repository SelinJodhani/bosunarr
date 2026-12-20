package app.bosunarr.ui.design

import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.net.mediaBrowserUserImagePath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeopleTest {
    @Test
    fun monogramIsTheFirstLetterOrDigit() {
        assertEquals("M", monogram("maya"))
        assertEquals("T", monogram("  Theo"))
        assertEquals("É", monogram("élodie"))
        assertEquals("4", monogram("_42"))
        assertEquals("?", monogram("  "))
        assertEquals("?", monogram(null))
    }

    @Test
    fun avatarColourIsStablePerName() {
        assertEquals(avatarSlot("Maya"), avatarSlot(" maya "))
        assertEquals(avatarSlot("Maya"), avatarSlot("MAYA"))
        listOf("maya", "theo", "nana", "sam", "alex", "", null).forEach {
            val slot = avatarSlot(it)
            assertTrue(slot in 0 until AVATAR_SLOTS)
        }
        assertEquals(0, avatarSlot("anything", slots = 1))
        // Different names do spread over the colours.
        assertTrue(listOf("maya", "theo", "nana", "sam", "alex", "jo", "kim", "lee").map { avatarSlot(it) }.toSet().size > 1)
    }

    @Test
    fun namesMatchIgnoringCase() {
        val users = listOf("Maya", "Theo", null)
        assertEquals("Maya", matchByName("maya", users) { it })
        assertEquals("Theo", matchByName(" THEO ", users) { it })
        assertNull(matchByName("sam", users) { it })
        assertNull(matchByName("", users) { it })
        assertNull(matchByName(null, users) { it })
    }

    @Test
    fun serverLabelsReadLikeTheProduct() {
        assertEquals("Jellyfin", mediaServerLabel("jellyfin", "Living Room"))
        assertEquals("Plex", mediaServerLabel("plex", null))
        assertEquals("Emby", mediaServerLabel("Emby", null))
        assertEquals("Audiobookshelf", mediaServerLabel("audiobookshelf", null))
        assertEquals("Living Room", mediaServerLabel(null, "Living Room"))
        assertNull(mediaServerLabel(" ", ""))
    }

    private fun svc(type: ServiceType, url: String = "http://media:8096") = ServiceConfig(id = type.id, type = type.id, name = type.label, url = url)
    private val id = "0123456789abcdef0123456789abcdef"

    @Test
    fun userPicturesOnlyWhenThereIsOne() {
        assertNull(mediaBrowserUserImagePath(svc(ServiceType.Jellyfin), id, null))
        assertNull(mediaBrowserUserImagePath(svc(ServiceType.Jellyfin), id, ""))
        assertNull(mediaBrowserUserImagePath(svc(ServiceType.Jellyfin), "../etc", "abc"))
    }

    @Test
    fun jellyfinAndEmbyServeUserPicturesAtTheirOwnPaths() {
        assertEquals(
            "/UserImage?userId=$id&tag=abc&maxHeight=96&quality=90",
            mediaBrowserUserImagePath(svc(ServiceType.Jellyfin), id, "abc"),
        )
        assertEquals(
            "/emby/Users/$id/Images/Primary?tag=abc&maxHeight=96&quality=90",
            mediaBrowserUserImagePath(svc(ServiceType.Emby), id, "abc"),
        )
        assertEquals(
            "/Users/$id/Images/Primary?tag=abc&maxHeight=96&quality=90",
            mediaBrowserUserImagePath(svc(ServiceType.Emby, "http://media:8096/emby"), id, "abc"),
        )
    }
}
