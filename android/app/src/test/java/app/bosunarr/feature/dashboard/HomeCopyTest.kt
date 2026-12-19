package app.bosunarr.feature.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeCopyTest {
    @Test
    fun knownHealthSourcesGetFriendlyTitles() {
        assertEquals("Update available", healthTitle("UpdateCheck"))
        assertEquals("Indexers unavailable", healthTitle("IndexerLongTermStatusCheck"))
        assertEquals("Library folder missing", healthTitle("RootFolderCheck"))
    }

    @Test
    fun unknownHealthSourcesBecomeSentenceCase() {
        assertEquals("Some new thing", healthTitle("SomeNewThingCheck"))
        assertEquals("VPN status", healthTitle("VPNStatusCheck"))
        assertEquals("Disk", healthTitle("Disk"))
    }

    @Test
    fun missingHealthSourceHasAGenericTitle() {
        assertEquals("Health check", healthTitle(null))
        assertEquals("Health check", healthTitle(""))
        assertEquals("Health check", healthTitle("Check"))
    }

    @Test
    fun databaseNamesAreWrittenAsPeopleWriteThem() {
        assertEquals("SQLite", databaseLabel("sqLite"))
        assertEquals("PostgreSQL", databaseLabel("postgreSQL"))
        assertEquals("Something", databaseLabel("something"))
        assertEquals(null, databaseLabel(" "))
    }

    @Test
    fun summaryWhenEverythingIsUp() {
        assertEquals("All 11 services running · 4 downloading", homeSummary(11, 11, 0, 4, 2))
        assertEquals("Your service is running", homeSummary(1, 1, 0, 0, 0))
        assertEquals("All 3 services running · 2 items queued", homeSummary(3, 3, 0, null, 2))
        assertEquals("All 3 services running · 1 item queued", homeSummary(3, 3, 0, 0, 1))
    }

    @Test
    fun summaryWhileCheckingAndWhenOffline() {
        assertEquals("Checking your services…", homeSummary(5, 2, 0, null, null))
        assertEquals("2 of 5 services can't be reached", homeSummary(5, 5, 2, null, null))
        assertEquals("Can't reach your services", homeSummary(5, 5, 5, null, null))
        assertEquals("", homeSummary(0, 0, 0, null, null))
    }
}
