package app.bosunarr.feature.activity

import app.bosunarr.data.ServiceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaCopyTest {
    @Test
    fun namesTheConfiguredArrsInAFixedOrder() {
        assertEquals(
            "Shows, movies and music Sonarr, Radarr and Lidarr are fetching and importing",
            mediaExplainer(listOf(ServiceType.Lidarr, ServiceType.Sonarr, ServiceType.Radarr)),
        )
        assertEquals("Shows and movies Sonarr and Radarr are fetching and importing", mediaExplainer(listOf(ServiceType.Radarr, ServiceType.Sonarr, ServiceType.Sonarr)))
        assertEquals("Movies Radarr is fetching and importing", mediaExplainer(listOf(ServiceType.Radarr)))
    }

    @Test
    fun fallsBackToTheGenericLine() {
        assertEquals(MEDIA_EXPLAINER_GENERIC, mediaExplainer(emptyList()))
        assertEquals(MEDIA_EXPLAINER_GENERIC, mediaExplainer(listOf(null, ServiceType.Prowlarr)))
    }

    @Test
    fun joinsLikePeopleWrite() {
        assertEquals("", joinAnd(emptyList()))
        assertEquals("a", joinAnd(listOf("a")))
        assertEquals("a and b", joinAnd(listOf("a", "b")))
        assertEquals("a, b and c", joinAnd(listOf("a", "b", "c")))
    }

    @Test
    fun statsHideOnlyOnAnEmptyMediaTab() {
        assertFalse(showActivityStats(page = 0, mediaEmpty = true))
        assertTrue(showActivityStats(page = 0, mediaEmpty = false))
        assertTrue(showActivityStats(page = 1, mediaEmpty = true))
    }
}
