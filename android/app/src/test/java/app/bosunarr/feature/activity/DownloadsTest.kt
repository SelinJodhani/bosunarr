package app.bosunarr.feature.activity

import app.bosunarr.data.ServiceType
import app.bosunarr.feature.activity.qbit.Torrent
import app.bosunarr.feature.activity.queue.QueueEntry
import app.bosunarr.feature.activity.queue.QueueHealth
import app.bosunarr.feature.usenet.NzbItem
import app.bosunarr.feature.usenet.NzbPriority
import app.bosunarr.feature.usenet.NzbState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadsTest {
    private fun t(
        hash: String,
        state: String = "downloading",
        progress: Double = 0.5,
        service: String = "qb",
        dl: Long = 0,
        up: Long = 0,
        completedOn: Long = 0,
        name: String = "Release.$hash",
    ) = Torrent(
        serviceId = service, serviceName = service.uppercase(), hash = hash, name = name, progress = progress, dlspeed = dl,
        upspeed = up, eta = 120, state = state, size = 1_000_000, downloaded = 0, uploaded = 0, ratio = 0.0, category = "",
        tags = emptyList(), addedOn = 0, completedOn = completedOn, seeds = 0, peers = 0, seedsTotal = 0, peersTotal = 0,
        savePath = "", amountLeft = 0, tracker = "", magnetUri = "", timeActive = 0, seedingTime = 0, availability = 0.0,
    )

    private fun n(id: String, state: NzbState = NzbState.Downloading, altIds: List<String> = emptyList(), labels: List<String> = emptyList(), service: String = "sab") = NzbItem(
        serviceId = service, serviceName = service.uppercase(), type = ServiceType.Sabnzbd, id = id, name = "Job $id", category = "",
        priority = NzbPriority.Normal, state = state, stateLabel = state.name, size = 1_000_000, left = 500_000, progress = 0.5f,
        eta = 60, index = 0, labels = labels, altIds = altIds,
    )

    private fun q(
        id: Int,
        downloadId: String?,
        service: String = "sonarr",
        protocol: String? = "torrent",
        title: String = "Show",
        subtitle: String? = "S01E0$id · Pilot",
        episode: Boolean = true,
        state: String = "downloading",
        health: QueueHealth = QueueHealth.Ok,
        messages: List<String> = emptyList(),
        client: String? = null,
    ) = QueueEntry(
        serviceId = service, serviceName = service, queueId = id, isEpisode = episode, title = title, subtitle = subtitle,
        progress = 0.25f, size = 100, sizeLeft = 75, state = state, health = health, messages = messages, timeLeft = null,
        protocol = protocol, client = client, quality = null, poster = "/p.jpg", libraryId = 1, downloadId = downloadId,
    )

    @Test
    fun arrRecordMatchesTorrentHashInAnyCase() {
        val torrent = t("abcdef0123")
        val merged = mergeDownloads(listOf(torrent), emptyList(), listOf(q(1, "ABCDEF0123")))
        assertEquals(1, merged.size)
        val row = merged.single()
        assertEquals(torrent, row.torrent)
        assertEquals(1, row.arr.size)
        assertEquals(DownloadKind.Torrent, row.kind)
        // The arr's title, the client's live numbers.
        assertEquals("Show · S01E01", downloadTitle(row))
        assertEquals(0.5f, downloadProgress(row))
    }

    @Test
    fun recordsWithoutDownloadIdStayArrOnly() {
        val merged = mergeDownloads(listOf(t("aa")), emptyList(), listOf(q(1, null), q(2, "  ")))
        assertEquals(3, merged.size)
        val arrOnly = merged.filter { it.kind == DownloadKind.Arr }
        assertEquals(2, arrOnly.size)
        assertEquals(2, arrOnly.map { it.key }.distinct().size)
        assertTrue(merged.first { it.torrent != null }.arr.isEmpty())
    }

    @Test
    fun usenetMatchesNzoIdAndNzbgetDroneParameter() {
        val sab = n("SABnzbd_nzo_X1")
        val nzbget = n("17", altIds = listOf("c0ffee-guid"), service = "nzbget")
        val merged = mergeDownloads(
            emptyList(), listOf(sab, nzbget),
            listOf(q(1, "sabnzbd_nzo_x1", protocol = "usenet"), q(2, "C0FFEE-GUID", protocol = "usenet"), q(3, "17", protocol = "usenet", service = "radarr")),
        )
        assertEquals(2, merged.size)
        assertEquals(listOf(1), merged.first { it.nzb == sab }.arr.map { it.queueId })
        // Both the drone parameter and the plain NZBID lead to the NZBGet job.
        assertEquals(setOf(2, 3), merged.first { it.nzb == nzbget }.arr.map { it.queueId }.toSet())
    }

    @Test
    fun protocolKeepsTorrentAndUsenetIdsApart() {
        // A Usenet record can't claim a torrent with the same id, and vice versa.
        val merged = mergeDownloads(listOf(t("42")), listOf(n("42")), listOf(q(1, "42", protocol = "usenet"), q(2, "42", protocol = "torrent")))
        assertEquals(listOf(2), merged.first { it.torrent != null }.arr.map { it.queueId })
        assertEquals(listOf(1), merged.first { it.nzb != null }.arr.map { it.queueId })
    }

    @Test
    fun severalArrsPointingAtOneTorrentMakeOneRow() {
        val merged = mergeDownloads(
            listOf(t("ff")),
            emptyList(),
            listOf(q(1, "FF", service = "sonarr"), q(9, "ff", service = "sonarr-4k"), q(5, "Ff", service = "radarr", episode = false, title = "Film (2020)", subtitle = null)),
        )
        assertEquals(1, merged.size)
        assertEquals(listOf("radarr", "sonarr", "sonarr-4k"), merged.single().arr.map { it.serviceId })
    }

    @Test
    fun seasonPackReadsAsOneShowRow() {
        val pack = (1..3).map { q(it, "AB") }
        val merged = mergeDownloads(listOf(t("ab")), emptyList(), pack)
        assertEquals("Show · S01 · 3 episodes", downloadTitle(merged.single()))
    }

    @Test
    fun arrOnlyRecordsSharingADownloadIdFold() {
        // Client not configured in Bosunarr: still shown, once.
        val merged = mergeDownloads(emptyList(), emptyList(), listOf(q(1, "x"), q(2, "X"), q(3, "y")))
        assertEquals(2, merged.size)
        assertTrue(merged.all { it.kind == DownloadKind.Arr })
        assertEquals(listOf(1, 2), merged.first { it.arr.size == 2 }.arr.map { it.queueId })
    }

    @Test
    fun clientOnlyItemsKeepTheClientName() {
        val merged = mergeDownloads(listOf(t("aa", name = "Some.Linux.iso")), listOf(n("1")), emptyList())
        assertEquals(listOf("Some.Linux.iso", "Job 1"), merged.map { downloadTitle(it) })
        assertTrue(merged.all { it.arr.isEmpty() })
    }

    @Test
    fun duplicateHashOnTwoClientsPrefersTheClientTheArrNames() {
        val a = t("dd", service = "qb1")
        val b = t("dd", service = "qb2")
        val merged = mergeDownloads(listOf(a, b), emptyList(), listOf(q(1, "DD", client = "qb2")))
        assertTrue(merged.first { it.torrent == a }.arr.isEmpty())
        assertEquals(1, merged.first { it.torrent == b }.arr.size)
    }

    @Test
    fun sections() {
        fun sec(d: DownloadItem, struck: Set<String> = emptySet()) = downloadSection(d, struck)
        assertEquals(DownloadSection.Downloading, sec(DownloadItem(torrent = t("a"))))
        assertEquals(DownloadSection.Downloading, sec(DownloadItem(torrent = t("a", state = "pausedDL"))))
        assertEquals(DownloadSection.Downloading, sec(DownloadItem(torrent = t("a", state = "queuedDL"))))
        assertEquals(DownloadSection.Downloading, sec(DownloadItem(torrent = t("a", state = "checkingDL"))))
        assertEquals(DownloadSection.Attention, sec(DownloadItem(torrent = t("a", state = "stalledDL"))))
        assertEquals(DownloadSection.Attention, sec(DownloadItem(torrent = t("a", state = "missingFiles"))))
        assertEquals(DownloadSection.Seeding, sec(DownloadItem(torrent = t("a", state = "uploading", progress = 1.0))))
        assertEquals(DownloadSection.Seeding, sec(DownloadItem(torrent = t("a", state = "stalledUP", progress = 1.0))))
        assertEquals(DownloadSection.Done, sec(DownloadItem(torrent = t("a", state = "stoppedUP", progress = 1.0))))
        // The arr's warning lifts a seeding torrent into Needs attention.
        val warned = DownloadItem(torrent = t("a", state = "uploading", progress = 1.0), arr = listOf(q(1, "a", health = QueueHealth.Warning, state = "importBlocked", messages = listOf("No matching file"))))
        assertEquals(DownloadSection.Attention, sec(warned))
        assertEquals("No matching file", downloadStatus(warned))
        // Finished, being imported: still in flight.
        val importing = DownloadItem(torrent = t("a", state = "uploading", progress = 1.0), arr = listOf(q(1, "a", state = "importing")))
        assertEquals(DownloadSection.Downloading, sec(importing))
        assertTrue(downloadStatus(importing).startsWith("Importing"))
        // Cleanuparr strikes.
        assertEquals(DownloadSection.Attention, sec(DownloadItem(torrent = t("ab")), struck = setOf("ab")))
        // Usenet: flagged jobs need attention, the rest download.
        assertEquals(DownloadSection.Attention, sec(DownloadItem(nzb = n("1", labels = listOf("DUPLICATE")))))
        assertEquals(DownloadSection.Downloading, sec(DownloadItem(nzb = n("1", state = NzbState.Paused))))
        // Arr only.
        assertEquals(DownloadSection.Downloading, sec(DownloadItem(arr = listOf(q(1, null)))))
        assertEquals(DownloadSection.Attention, sec(DownloadItem(arr = listOf(q(1, null, state = "failedPending")))))
    }

    @Test
    fun newDownloadsGetTimeBeforeTheyCountAsStalled() {
        val fresh = DownloadItem(torrent = t("a", state = "metaDL", progress = 0.0).copy(size = 0, eta = 8_640_000, timeActive = 20))
        assertEquals(DownloadSection.Downloading, downloadSection(fresh))
        assertEquals("Fetching metadata", downloadStatus(fresh)) // no "0 B of —"
        assertEquals(TorrentSection.Downloading, torrentSection(fresh.torrent!!))
        val finding = DownloadItem(torrent = t("a", state = "stalledDL", progress = 0.0).copy(timeActive = 20))
        assertEquals(DownloadSection.Downloading, downloadSection(finding))
        assertTrue(downloadStatus(finding).startsWith("Finding peers"))
        // No running time reported: go by when it was added.
        val justAdded = t("a", state = "metaDL", progress = 0.0).copy(addedOn = System.currentTimeMillis() / 1000)
        assertEquals(DownloadSection.Downloading, downloadSection(DownloadItem(torrent = justAdded)))
        // Still stuck after the grace period, or struck by Cleanuparr: a real problem.
        val stuck = DownloadItem(torrent = t("a", state = "metaDL", progress = 0.0).copy(timeActive = 3_600))
        assertEquals(DownloadSection.Attention, downloadSection(stuck))
        assertEquals(DownloadSection.Attention, downloadSection(fresh, setOf("a")))
    }

    @Test
    fun pausedRowsSayPaused() {
        assertTrue(downloadStatus(DownloadItem(torrent = t("a", state = "pausedDL"))).startsWith("Paused"))
        assertTrue(downloadStatus(DownloadItem(nzb = n("1", state = NzbState.Paused))).startsWith("Paused"))
    }

    @Test
    fun sectionsAreOrderedAndEmptyOnesLeftOut() {
        val items = mergeDownloads(
            listOf(t("s1", state = "uploading", progress = 1.0, completedOn = 10), t("s2", state = "uploading", progress = 1.0, completedOn = 20), t("d", dl = 5)),
            emptyList(),
            emptyList(),
        )
        val sections = downloadSections(items)
        assertEquals(listOf(DownloadSection.Downloading, DownloadSection.Seeding), sections.map { it.first })
        // Most recently finished first.
        assertEquals(listOf("s2", "s1"), sections[1].second.map { it.torrent?.hash })
    }

    @Test
    fun seedingCollapsesToFive() {
        val rows = (1..8).toList()
        assertEquals(5, collapsedRows(DownloadSection.Seeding, rows, showAll = false).size)
        assertEquals(8, collapsedRows(DownloadSection.Seeding, rows, showAll = true).size)
        assertEquals(8, collapsedRows(DownloadSection.Downloading, rows, showAll = false).size)
        assertEquals(3, collapsedRows(DownloadSection.Done, rows.take(3), showAll = false).size)
    }

    @Test
    fun mixedSelectionOnlyOffersWhatApplies() {
        val torrent = DownloadItem(torrent = t("a"))
        val paused = DownloadItem(torrent = t("b", state = "pausedDL"))
        val job = DownloadItem(nzb = n("1"))
        val arrOnly = DownloadItem(arr = listOf(q(1, null)))

        val mixed = selectionActions(listOf(torrent, paused, job, arrOnly))
        assertNull(mixed.deleteKind)
        assertFalse(mixed.torrentsOnly)
        assertFalse(mixed.oneClient)
        assertTrue(mixed.canPause)
        assertTrue(mixed.canResume)
        assertEquals(listOf("a"), mixed.pauseTorrents.map { it.hash })
        assertEquals(listOf("1"), mixed.pauseNzbs.map { it.id })

        val torrents = selectionActions(listOf(torrent, paused))
        assertEquals(DownloadKind.Torrent, torrents.deleteKind)
        assertTrue(torrents.torrentsOnly)
        assertTrue(torrents.oneClient)

        val arrs = selectionActions(listOf(arrOnly))
        assertEquals(DownloadKind.Arr, arrs.deleteKind)
        assertFalse(arrs.canPause)
        assertFalse(arrs.oneClient)
    }

    @Test
    fun joinsLikePeopleWrite() {
        assertEquals("", joinAnd(emptyList()))
        assertEquals("a", joinAnd(listOf("a")))
        assertEquals("a and b", joinAnd(listOf("a", "b")))
        assertEquals("a, b and c", joinAnd(listOf("a", "b", "c")))
    }

    @Test
    fun statsShowOnlyWhenSomethingMoves() {
        assertFalse(showActivityStats(active = 0, down = 0, up = 0))
        assertTrue(showActivityStats(active = 0, down = 0, up = 10))
        assertTrue(showActivityStats(active = 1, down = 0, up = 0))
    }
}
