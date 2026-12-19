package app.bosunarr.feature.dashboard

import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveActivityTest {
    @Test
    fun episodesGetTheirCodeAfterTheShow() {
        assertEquals("Sherlock Holmes · S01E02", streamTitle("Sherlock Holmes", "S01E02 · The Red-Headed League"))
        assertEquals("Sherlock Holmes · S01E02", streamTitle("Sherlock Holmes", "S01E02"))
    }

    @Test
    fun moviesAndTracksKeepThePlainTitle() {
        assertEquals("Charade", streamTitle("Charade", "1963"))
        assertEquals("Charade", streamTitle("Charade", null))
        assertEquals("Song", streamTitle("Song", "Artist · Album"))
        // Only a leading code counts.
        assertEquals("Show", streamTitle("Show", "Pilot · S01E01"))
    }

    @Test
    fun deviceIsTheLastNamedPart() {
        assertEquals("Living Room TV", streamDevice("Jellyfin Android TV · Living Room TV"))
        assertEquals("Plex Web", streamDevice("Plex Web"))
        assertEquals("Firefox", streamDevice("Firefox · "))
        assertNull(streamDevice(""))
        assertNull(streamDevice(null))
    }

    @Test
    fun metaLineNamesWhoWhereAndHow() {
        assertEquals("Maya · Living Room TV · Direct play", streamMeta("Maya", "Living Room TV", StreamMethod.DirectPlay))
        assertEquals("Theo · Firefox · Transcoding", streamMeta("Theo", "Firefox", StreamMethod.Transcode))
        assertEquals("Paused · Nana · Direct stream", streamMeta("Nana", " ", StreamMethod.DirectStream, paused = true))
        assertEquals("Sam · iPad", streamMeta("Sam", "iPad", null))
    }

    @Test
    fun methodLabelsFromEveryServer() {
        assertEquals(StreamMethod.Transcode, streamMethodOf("Transcode"))
        assertEquals(StreamMethod.DirectStream, streamMethodOf("Direct stream"))
        assertEquals(StreamMethod.DirectStream, streamMethodOf("DirectStream"))
        assertEquals(StreamMethod.DirectPlay, streamMethodOf("Direct play"))
        assertEquals(StreamMethod.DirectPlay, streamMethodOf("DirectPlay"))
        assertNull(streamMethodOf(null))
        assertNull(streamMethodOf("Something new"))
    }

    @Test
    fun progressNeedsARuntime() {
        assertEquals(0.5f, streamProgress(60.0, 120.0)!!, 0.0001f)
        assertEquals(1f, streamProgress(200.0, 120.0)!!, 0.0001f)
        assertNull(streamProgress(10.0, 0.0))
    }

    @Test
    fun playingStreamsComeBeforePausedOnes() {
        fun item(key: String, title: String, paused: Boolean) = StreamItem(key, "jf", title, "", null, paused, null)
        val sorted = sortStreams(listOf(item("a", "Zulu", false), item("b", "Alpha", true), item("c", "Mike", false), item("c", "Mike", false)))
        assertEquals(listOf("c", "a", "b"), sorted.map { it.key })
    }

    @Test
    fun onlyDownloadingOrQueuedTorrentsCount() {
        assertTrue(torrentDownloading("downloading", 0.4, 1_000))
        assertTrue(torrentDownloading("queuedDL", 0.0, 0))
        assertTrue(torrentDownloading("metaDL", 0.0, 0))
        assertTrue(torrentDownloading("forcedDL", 0.2, 0))
        // Seeding, stopped, stalled and checking don't.
        assertFalse(torrentDownloading("uploading", 1.0, 0))
        assertFalse(torrentDownloading("stalledUP", 1.0, 0))
        assertFalse(torrentDownloading("stoppedDL", 0.3, 0))
        assertFalse(torrentDownloading("pausedDL", 0.3, 0))
        assertFalse(torrentDownloading("stalledDL", 0.3, 0))
        assertFalse(torrentDownloading("checkingDL", 0.3, 0))
        // Whatever the label, incomplete data arriving is downloading.
        assertTrue(torrentDownloading("stalledDL", 0.3, 512))
        assertFalse(torrentDownloading("uploading", 1.0, 512))
    }

    @Test
    fun downloadingCardOnlyWhenSomethingIsMoving() {
        assertFalse(showDownloadingCard(hasClients = true, clientDownloading = 0, arrDownloading = 3))
        assertTrue(showDownloadingCard(hasClients = true, clientDownloading = 1, arrDownloading = 0))
        assertFalse(showDownloadingCard(hasClients = true, clientDownloading = null, arrDownloading = null))
        assertTrue(showDownloadingCard(hasClients = false, clientDownloading = null, arrDownloading = 2))
        assertFalse(showDownloadingCard(hasClients = false, clientDownloading = null, arrDownloading = 0))
        assertFalse(showDownloadingCard(hasClients = false, clientDownloading = null, arrDownloading = null))
    }

    private fun svc(id: String, type: ServiceType) = ServiceConfig(id = id, name = type.label, type = type.id, url = "http://$id")

    @Test
    fun statsServicesOnlyStandInForAMissingServer() {
        val jf = svc("jf", ServiceType.Jellyfin)
        val js = svc("js", ServiceType.Jellystat)
        val tt = svc("tt", ServiceType.Tautulli)
        val plex = svc("plex", ServiceType.Plex)
        val sonarr = svc("so", ServiceType.Sonarr)
        assertEquals(listOf("jf", "tt"), streamSources(listOf(jf, js, tt, sonarr)).map { it.id })
        assertEquals(listOf("js", "plex"), streamSources(listOf(js, tt, plex)).map { it.id })
        assertEquals(emptyList<String>(), streamSources(listOf(sonarr)).map { it.id })
    }
}
