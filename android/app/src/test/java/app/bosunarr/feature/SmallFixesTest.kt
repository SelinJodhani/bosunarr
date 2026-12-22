package app.bosunarr.feature

import app.bosunarr.feature.discover.Seerr
import app.bosunarr.feature.plex.plexTerminateNeedsGetFallback
import app.bosunarr.feature.services.episodeCodeOrNull
import app.bosunarr.feature.services.episodeLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SmallFixesTest {
    @Test
    fun discoverRails() {
        // Early in the year there is too little to rank, so "best of" stays on last year until April.
        assertEquals(2026, Seerr.bestYear(LocalDate.of(2027, 3, 31)))
        assertEquals(2027, Seerr.bestYear(LocalDate.of(2027, 4, 1)))
        val rails = Seerr.sections(LocalDate.of(2026, 12, 22))
        // Ids are lazy-list keys: a duplicate would crash the screen.
        assertEquals(rails.size, rails.map { it.id }.toSet().size)
        assertEquals("Best movies of 2026", rails.first { it.id == "best-movies-2026" }.title)
        // Seerr rejects reserved characters in a query value unless they are encoded.
        assertTrue(rails.first { it.id == "romcom" }.path.contains("genre=10749%2C35&"))
    }

    @Test
    fun seerrRequestPermissionIsNotTheSameAsManage() {
        // A plain user with only REQUEST (32) can request but not manage.
        assertTrue(Seerr.canRequest(32L))
        assertFalse(Seerr.canManage(32L))
        // Admin can do both; Manage requests alone doesn't imply REQUEST, but admins always can.
        assertTrue(Seerr.canRequest(2L))
        assertTrue(Seerr.canManage(2L))
        assertTrue(Seerr.canManage(16L))
        // Movie-only / 4K-only requesters.
        assertTrue(Seerr.canRequest(262144L))
        assertTrue(Seerr.canRequest(1024L))
        // No permissions at all (and e.g. VOTE only).
        assertFalse(Seerr.canRequest(0L))
        assertFalse(Seerr.canRequest(64L))
    }

    @Test
    fun plexStopFallsBackToGetOnlyWhenPostIsNotRecognised() {
        assertTrue(plexTerminateNeedsGetFallback(404))
        assertTrue(plexTerminateNeedsGetFallback(405))
        assertTrue(plexTerminateNeedsGetFallback(501))
        assertFalse(plexTerminateNeedsGetFallback(200))
        assertFalse(plexTerminateNeedsGetFallback(401))
        assertFalse(plexTerminateNeedsGetFallback(403))
    }

    @Test
    fun unnumberedEpisodesHaveNoCode() {
        assertNull(episodeCodeOrNull(0, 0))
        assertNull(episodeCodeOrNull(null, 3))
        assertEquals("S00E01", episodeCodeOrNull(0, 1))
        assertEquals("S01E02", episodeCodeOrNull(1, 2))
    }

    @Test
    fun episodeLabelDropsWhatIsMissing() {
        assertEquals("S01E02 · Pilot", episodeLabel(1, 2, "Pilot"))
        assertEquals("S01E02", episodeLabel(1, 2, "TBA"))
        assertEquals("Pilot", episodeLabel(0, 0, "Pilot"))
        assertNull(episodeLabel(0, 0, " "))
        assertNull(episodeLabel(null, null, null))
    }
}
