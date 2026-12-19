package app.bosunarr.feature.activity.queue

import app.bosunarr.data.ServiceConfig
import app.bosunarr.net.AppJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArrQueueUnknownTest {
    private val sonarr = ServiceConfig(id = "s", type = "sonarr", name = "Sonarr", url = "http://nas:8989")
    private val radarr = ServiceConfig(id = "r", type = "radarr", name = "Radarr", url = "http://nas:7878")
    private val lidarr = ServiceConfig(id = "l", type = "lidarr", name = "Lidarr", url = "http://nas:8686")

    private fun record(json: String) = AppJson.decodeFromString(ArrQueueRecord.serializer(), json)

    @Test
    fun unmatchedEpisodeShowsTheReleaseTitle() {
        val e = ArrQueue.entry(sonarr, record("""{"id":4,"title":"Some.Show.S01E01.1080p-GRP","status":"completed","trackedDownloadState":"importBlocked","trackedDownloadStatus":"warning","seriesId":null}"""), true)
        assertEquals("Some.Show.S01E01.1080p-GRP", e.title)
        assertEquals("Not matched to your library", e.subtitle)
        assertNull(e.route)
        assertEquals(QueueHealth.Warning, e.health)
    }

    @Test
    fun unmatchedMovieAndAlbumToo() {
        assertEquals("Movie.2020.2160p", ArrQueue.entry(radarr, record("""{"id":1,"title":"Movie.2020.2160p"}"""), false).title)
        val a = ArrQueue.entry(lidarr, record("""{"id":2,"title":"Artist - Album [FLAC]"}"""), false)
        assertEquals("Artist - Album [FLAC]", a.title)
        assertEquals("Not matched to your library", a.subtitle)
    }

    @Test
    fun blankTitleGetsAGenericName() {
        assertEquals("Unknown download", ArrQueue.entry(radarr, record("""{"id":1}"""), false).title)
    }

    @Test
    fun matchedItemsAreUnchanged() {
        val e = ArrQueue.entry(radarr, record("""{"id":1,"title":"Movie.2020.1080p","movieId":9,"movie":{"title":"Movie","year":2020}}"""), false)
        assertEquals("Movie (2020)", e.title)
        assertEquals("Movie.2020.1080p", e.subtitle)
    }
}
