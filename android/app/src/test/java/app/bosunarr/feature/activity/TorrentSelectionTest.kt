package app.bosunarr.feature.activity

import app.bosunarr.feature.activity.qbit.Torrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class TorrentSelectionTest {
    private fun t(hash: String) = Torrent(
        serviceId = "s", serviceName = "S", hash = hash, name = hash, progress = 0.5, dlspeed = 0, upspeed = 0, eta = 0,
        state = "downloading", size = 100, downloaded = 50, uploaded = 0, ratio = 0.0, category = "", tags = emptyList(),
        addedOn = 0, completedOn = 0, seeds = 0, peers = 0, seedsTotal = 0, peersTotal = 0, savePath = "", amountLeft = 50,
        tracker = "", magnetUri = "", timeActive = 0, seedingTime = 0, availability = 0.0,
    )

    @Test
    fun hiddenRowsDropOutOfTheSelection() {
        val selection = setOf("s:a", "s:b", "s:c")
        assertEquals(setOf("s:a", "s:c"), prunedSelection(selection, listOf(t("a"), t("c"), t("d"))))
    }

    @Test
    fun emptySelectionIsReturnedAsIs() {
        val empty = emptySet<String>()
        assertSame(empty, prunedSelection(empty, listOf(t("a"))))
    }

    @Test
    fun nothingVisibleClearsTheSelection() {
        assertEquals(emptySet<String>(), prunedSelection(setOf("s:a"), emptyList()))
    }
}
