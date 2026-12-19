package app.bosunarr.feature.dashboard

/*
 * Plain-language copy for the Home screen (docs/DESIGN.md "Copy": never show raw API names). Pure functions,
 * unit-tested in HomeCopyTest.
 */

/** Friendly titles for the *arr health-check sources (Sonarr, Radarr, Lidarr, Prowlarr `/health`). */
private val HEALTH_TITLES = mapOf(
    "UpdateCheck" to "Update available",
    "PackageGlobalMessageCheck" to "Message from the developers",
    "IndexerStatusCheck" to "Indexers unavailable",
    "IndexerLongTermStatusCheck" to "Indexers unavailable",
    "IndexerRssCheck" to "No indexers for RSS",
    "IndexerSearchCheck" to "No indexers for search",
    "IndexerJackettAllCheck" to "Indexer setup",
    "IndexerVIPCheck" to "Indexer VIP expiring",
    "IndexerNoDefinitionCheck" to "Indexer definition missing",
    "IndexerDownloadClientCheck" to "Indexer download client",
    "IndexerProxyStatusCheck" to "Indexer proxies unavailable",
    "ApplicationStatusCheck" to "Apps unavailable",
    "ApplicationLongTermStatusCheck" to "Apps unavailable",
    "DownloadClientCheck" to "Download client unreachable",
    "DownloadClientStatusCheck" to "Download clients unavailable",
    "DownloadClientRootFolderCheck" to "Download folder inside library",
    "DownloadClientSortingCheck" to "Download client sorting",
    "DownloadClientRemovesCompletedDownloadsCheck" to "Download client removes completed",
    "ImportMechanismCheck" to "Completed download handling",
    "RemotePathMappingCheck" to "Remote path mapping",
    "RootFolderCheck" to "Library folder missing",
    "MountCheck" to "Read-only folder",
    "RecyclingBinCheck" to "Recycling bin",
    "ImportListStatusCheck" to "Import lists unavailable",
    "ImportListRootFolderCheck" to "Import list folder missing",
    "NotificationStatusCheck" to "Notifications unavailable",
    "MetadataSourceCheck" to "Metadata source",
    "ProxyCheck" to "Proxy",
    "SystemTimeCheck" to "System clock",
    "ApiKeyValidationCheck" to "API key",
    "AppDataLocationCheck" to "App data location",
    "DatabaseCheck" to "Database",
)

private val CAMEL_BOUNDARY = Regex("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])")

/**
 * A human title for a health-check [source]: a known name ("UpdateCheck" → "Update available"), otherwise the
 * class name in sentence case without "Check" ("VpnStatusCheck" → "Vpn status", "VPNStatusCheck" → "VPN status").
 */
fun healthTitle(source: String?): String {
    val s = source?.trim().orEmpty()
    HEALTH_TITLES[s]?.let { return it }
    val words = s.removeSuffix("Check").split(CAMEL_BOUNDARY).filter { it.isNotBlank() }
    if (words.isEmpty()) return "Health check"
    return words.mapIndexed { i, w ->
        when {
            w.length > 1 && w.all { it.isUpperCase() } -> w // acronyms stay: "VPN", "API"
            i == 0 -> w.replaceFirstChar { it.uppercaseChar() }
            else -> w.lowercase()
        }
    }.joinToString(" ")
}

/**
 * The live one-liner under the Home greeting, e.g. "All 11 services running · 4 downloading".
 * [checked] services have a known status, [offline] of them can't be reached; [downloading] / [queued] are null
 * while unknown (or when there's nothing that downloads).
 */
fun homeSummary(total: Int, checked: Int, offline: Int, downloading: Int?, queued: Int?): String {
    val services = when {
        total == 0 -> null
        offline > 0 && offline == total -> if (total == 1) "Can't reach your service" else "Can't reach your services"
        offline > 0 -> "$offline of $total services can't be reached"
        checked < total -> "Checking your services…"
        total == 1 -> "Your service is running"
        else -> "All $total services running"
    }
    val activity = when {
        downloading != null && downloading > 0 -> "$downloading downloading"
        queued != null && queued > 0 -> if (queued == 1) "1 item queued" else "$queued items queued"
        else -> null
    }
    return listOfNotNull(services, activity).joinToString(" · ")
}

private val DATABASE_NAMES = mapOf("sqlite" to "SQLite", "postgresql" to "PostgreSQL", "postgres" to "PostgreSQL", "mysql" to "MySQL", "mariadb" to "MariaDB")

/** The database an *arr reports ("sqLite", "postgreSQL") as people write it ("SQLite", "PostgreSQL"). */
fun databaseLabel(raw: String?): String? {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty()) return null
    return DATABASE_NAMES[s.lowercase()] ?: s.replaceFirstChar { it.uppercaseChar() }
}
