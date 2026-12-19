# Arr parity audit: Sonarr v4 · Radarr v5 · Lidarr v2 · Whisparr v3

Scope: `android/app/src/main/java/app/bosunarr/` on `plan/quality-and-parity` (read-only audit, Dec 2026).
API shapes checked against upstream sources (Sonarr `v5-develop` `Sonarr.Api.V3`, Radarr `develop`,
Lidarr `develop` `Lidarr.Api.V1`, Whisparr `eros` = v3) and wiki.servarr.com. Paths below are relative to
`feature/` unless noted.

## Today

**Library (all four, merged grid)** — `library/LibraryApi.kt:62-84`, `library/LibraryScreen.kt`
- One grid of series/movies/artists across every instance; search, kind chips (Whisparr only under its own
  "Adult" chip, `LibraryScreen.kt:138-152`), status filter (monitored/missing/downloaded/unmonitored), sort
  (title/added/year/size). Lookups (profiles, root folders) cached 10 min (`LibraryApi.kt:33-50`).

**Series (Sonarr)** — `library/SeriesScreen.kt`, `library/seasonpass/SeasonPassSheet.kt`
- Header/facts/overview/path; monitor series/season/episode (`LibraryApi.kt:132-150`); season pass incl.
  v4 `monitorNewItems` (`LibraryApi.kt:324-342`); search series/season/episode; refresh & scan; delete
  (± files); open in web UI. Episode rows show file quality+size (read-only).

**Movie (Radarr/Whisparr)** — `library/MovieScreen.kt`
- Monitor toggle, search, refresh, delete, file card (quality, mediainfo, languages, release group, path).

**Artist/Album (Lidarr)** — `music/ArtistScreen.kt`, `music/AlbumScreen.kt`, `music/MusicApi.kt`
- Monitor artist/album, search artist/album, refresh artist/album, delete artist, track list with files.

**Add** — `library/LibraryAddScreen.kt`, `music/MusicAddScreen.kt`
- Lookup fanned out to every instance, merged by TVDB/TMDb/MBID; profile, root, monitor mode, series type,
  season folder, min. availability, metadata profile (Lidarr), search on add. Whisparr = movie flow.

**Interactive search** — `library/release/ReleaseApi.kt`, `ReleaseSearchScreen.kt`
- Sonarr episode/season, Radarr/Whisparr movie: list releases (quality, size, age, peers, CF score + names,
  rejections, flags) and grab; kicks `RefreshMonitoredDownloads` and guesses the client. Not for Lidarr.

**Queue** — `activity/queue/ArrQueue.kt`, `activity/QueueList.kt`, `activity/ActivityScreen.kt`
- Merged queue from all four (5 s poll); state/progress/messages; open item; remove (± from client,
  ± blocklist).

**Calendar** — `calendar/CalendarApi.kt` (Sonarr/Radarr/Lidarr; Whisparr excluded on purpose,
`calendar/CalendarScreen.kt:102`). Dashboard has upcoming + recent imports (`dashboard/DashboardData.kt`).

**Service screen** — `services/ArrScreen.kt`
- Overview: status/version/uptime/OS/DB, queue/missing/cutoff counts, actions (RSS sync, refresh all,
  search all missing, backup), running/recent tasks, health list, root folders + disk space. History tab:
  last 30 events with All/Grabbed/Imported/Failed chips (event-type ids verified correct).

**Notifications** — `notify/Poller.kt` polls history/queue/health for grabs, imports, failures.

## Gap table

Value = for someone on a phone, away from the desk. Sorted roughly by value ÷ effort.

| Feature | Service(s) | Value | Effort | API endpoint(s) | Notes |
|---|---|---|---|---|---|
| Show unmatched queue items | S R L W | High | S | `GET /queue?includeUnknownSeriesItems=true` (`…MovieItems`, `…ArtistItems`) | Defaults are `false` upstream, so downloads the arr couldn't match — the ones that need attention — are invisible today. One query param. |
| Manual import for stuck queue items (importBlocked / importPending / unknown) | S R L W | High | M | `GET /manualimport?downloadId=&seriesId=` (movieId/artistId); `POST /command {name:"ManualImport", files:[…], importMode}` | #1 reason people open the web UI from a phone. Phone UI: list files with pre-matched episode/movie, quality, rejections; allow re-pick of series/episode; "Import" button. |
| Wanted → Missing list | S R L W | High | S | `GET /wanted/missing?page&pageSize&includeSeries=true&monitored=true` (Lidarr `includeArtist`); search: `EpisodeSearch {episodeIds}` / `MoviesSearch {movieIds}` / `AlbumSearch {albumIds}` | Counts are already shown (`ArrScreen.kt:345`) but tiles don't open anything. Paged list + multi-select search. |
| Wanted → Cutoff unmet list | S R L W | Med | S | `GET /wanted/cutoff?…`; same search commands | Reuse the Missing screen with a tab. |
| Queue: "Remove & don't search again" / change category | S R W (L partly) | High | S | `DELETE /queue/{id}?blocklist=true&skipRedownload=true&changeCategory=…` | Blocklisting today always triggers an automatic re-search. Add a third checkbox; "change category" is for seed-keepers. |
| Queue: force-grab delayed/pending item | S R L W | Med | S | `POST /queue/grab/{id}` (bulk `/queue/grab/bulk`) | Items in "Delayed" (delay profile) can't be pushed from the app. |
| Queue: multi-select remove | S R L W | Med | S | `DELETE /queue/bulk {ids}` | Season packs show one row per episode; cleaning up is tedious one by one. |
| Edit series/movie/artist (quality profile, monitor, path/root + move files, tags, series type, season folder, min. availability) | S R L W | High | M | `PUT /series/{id}?moveFiles=true`, `PUT /movie/{id}?moveFiles=true`, `PUT /api/v1/artist/{id}?moveFiles=true` | Upgrading a show to the 4K/HDR profile on the go is common. The GET-modify-PUT helper already exists (`LibraryApi.kt:125`). |
| Per-item history (+ mark failed) | S R L W | High | S | `GET /history/series?seriesId=&includeEpisode=true`, `/history/movie?movieId=`, `/api/v1/history/artist?artistId=`; `POST /history/failed/{id}` | "Why did this grab/what replaced it?" Mark-failed blocklists and re-searches a bad import. |
| Delete episode/movie/track file | S R L W | High | S | `DELETE /episodefile/{id}` (`/episodefile/bulk`), `DELETE /moviefile/{id}`, `DELETE /api/v1/trackfile/{id}` | Bad encode / wrong language → delete + search is the usual fix. Files are already loaded. |
| Interactive search for Lidarr albums | L | Med | S | `GET /api/v1/release?albumId=`; `POST /api/v1/release` | `ReleaseSearchScreen` is generic enough; route types exclude Lidarr (`library/LibraryGraph.kt:65`). |
| Series-wide interactive search | S | Low | S | `GET /release?seriesId=` | Only per season/episode today. |
| Blocklist view + remove | S R L W | Med | S | `GET /blocklist?page&pageSize&includeSeries=true` (`includeMovie`), `DELETE /blocklist/{id}`, `DELETE /blocklist/bulk` | Needed to undo an over-eager blocklist from the queue dialog. Paged. |
| Full history with paging + more filters | S R L W | Med | S | `GET /history?page=N&eventType=…` | Tab is capped at 30 rows (`ArrScreen.kt:511,540`). Add infinite scroll; add Deleted/Renamed chips. |
| Delete with "add import-list exclusion" | S R L W | Med | S | `DELETE /series/{id}?addImportListExclusion=true` (`addImportExclusion` Radarr) | Hard-coded `false` (`LibraryApi.kt:156,160`, `MusicApi.kt:147`): items deleted on the phone come back via Trakt/IMDb lists. Add a checkbox. |
| Rename / organize preview + apply | S R L W | Med | S | `GET /rename?seriesId=` (`movieId`, Lidarr `artistId&albumId`); `POST /command {name:"RenameFiles", seriesId, files:[…]}` (Radarr `RenameFiles {movieId,files}`); Lidarr `/retag` + `RetagFiles` | Show old→new names, one "Organize" button. |
| Tags: show, set on add, filter library | S R L W | Med | M | `GET /tag`, `POST /tag`, `/tag/detail`; tags field on add/edit | Add always sends `tags: []` (`LibraryApi.kt:291,306`, `MusicApi.kt:247`) — breaks setups that route by tag (download client, indexers, release profiles, Bazarr). |
| Mass editor (multi-select in Library: monitor, profile, tags, search, delete) | S R L W | Med | M | `PUT /series/editor`, `PUT /movie/editor`, `PUT /api/v1/artist/editor`; `DELETE …/editor`; search commands with id lists | Long-press multi-select in the grid. |
| Change file quality/language (mis-parsed) | S R | Low | S | `PUT /episodefile/editor`, `PUT /moviefile/editor` (or `/bulk`) | Fixes endless upgrade loops; rarely needed on a phone. |
| Grab with override (client / quality) | S R | Low | S | `POST /release {guid, indexerId, downloadClientId, quality, languages, shouldOverride}` | Web UI "Override and grab". |
| Collections | R | Med | M | `GET /collection`, `PUT /collection/{id}` (monitored, qualityProfileId, searchOnAdd); collection's `missingMovies` | Browse a collection and "add missing" — a nice phone flow. Not in Whisparr. |
| Whisparr v3 scenes / performers / studios | W | Med | M | `GET /api/v3/lookup/scene|performer|studio?term=`; `/api/v3/performer`, `/api/v3/studio` (+ `/editor`) | App only uses `movie/lookup?term=` (`LibraryApi.kt:210`), so v3's main content (scenes) can't be added; performer/studio monitoring absent. Keep it behind the Adult chip. |
| Album editions (pick release) | L | Low | M | `PUT /api/v1/album/{id}` (`anyReleaseOk`, `releases[].monitored`) | Fine-grained; web UI is fine. |
| Lidarr: delete album / unmonitor tracks | L | Low | S | `DELETE /api/v1/album/{id}?deleteFiles=` | — |
| Health: links + run check | S R L W | Med | S | health resource `wikiUrl`; `POST /command {name:"CheckHealth"}` | Model drops `wikiUrl` (`ArrScreen.kt:91`); a tap-to-open wiki link makes errors actionable. |
| Tasks: list scheduled tasks + run now | S R L W | Low | S | `GET /system/task`, `POST /command {name: taskName}` | Today only 4 fixed buttons + recent manual commands. |
| Backups: list / download | S R L W | Low | S | `GET /system/backup`, `GET` backup `path` | Restore belongs in the web UI. |
| Logs: recent errors | S R L W | Med | S | `GET /log?page=1&pageSize=50&level=error&sortKey=time&sortDirection=descending` | Read-only "last errors" card is enough; log files stay in the web UI. |
| Updates: show available + install, restart | S R L W | Low | S | `GET /update`, `POST /command {name:"ApplicationUpdate"}`, `POST /system/restart` | Docker users update via image; show "update available" only, plus Restart behind a confirm. |
| Indexer / download client / notification "Test all" | S R L W | Med | S | `POST /indexer/testall`, `/downloadclient/testall`, `/notification/testall` | Good for "is it broken?" triage from the overview. Editing them stays in the web UI. |
| Import lists: sync now + exclusions | S R L W | Low | S | `POST /command {name:"ImportListSync"}`; `GET/DELETE /importlistexclusion` (Radarr `/exclusions`) | Sync button only. |
| Root folders: add/remove | S R L W | Low | S | `POST/DELETE /rootfolder` | Shown read-only; editing is web-UI territory. |
| Custom format scores on files | S R | Low | S | `customFormats`/`customFormatScore` on episodefile/moviefile | Release search already shows them; files don't. |
| Parse a release title | S R L W | Low | S | `GET /parse?title=` | Debug aid; low priority. |

**Deliberately out of scope (leave to the web UI, link out via "Open in …"):** quality-definition sizes,
quality-profile and custom-format *editing*, release/delay profiles, naming/media-management settings,
indexer/download-client/notification/import-list/metadata/connection CRUD, remote path mappings,
auto-tagging, general/UI/security settings, backup restore, log files. These are set-once admin pages
with wide forms; a phone version would be expensive to keep in sync and rarely used.

## Bugs & rough edges

1. **Unmatched downloads hidden** — `activity/queue/ArrQueue.kt:152,157` omit
   `includeUnknown{Series,Movie,Artist}Items=true`; upstream defaults to `false`
   (`QueueController.GetQueue`), so "unknown series/movie" items never appear in Activity, widgets
   (`widget/WidgetData.kt:116`) or notifications (`notify/Poller.kt:194,333`).
2. **Blocklist always re-searches** — `ArrQueue.kt:242-244` / `activity/QueueList.kt:246-258`: no
   `skipRedownload`; and blocklist is pre-ticked for errored items (`QueueList.kt:248`), so a "just clean
   up" removal queues new indexer searches.
3. **Lost updates on rapid toggles** — `library/LibraryApi.kt:125-128` does GET-whole-series → PUT.
   `SeriesScreen.kt:135-155` fires one per season tap with no serialization; two quick taps run two
   overlapping GET/PUTs and the second PUT can revert the first season. Serialize per series (Mutex) or use
   `POST /api/v3/seasonpass` / `PUT /episode/monitor`.
4. **Big libraries vs 20 s read timeout** — `LibraryApi.kt:69,73` pull the full `/series` and `/movie`
   arrays (no paging exists upstream) through the default client with `readTimeout(20s)`
   (`net/ServiceClient.kt:57`). 5–10k-movie Radarr on a NAS can take >20 s and tens of MB → instance shows
   as failed. Use `longCall`-style timeout for these two calls; consider caching to disk and diffing.
5. **History capped at 30** — `services/ArrScreen.kt:511,540` request one page only; no "load more".
6. **Missing / Cutoff tiles are dead ends** — `ArrScreen.kt:345-346` have no `onClick` (In queue does).
7. **Heavy 15 s poll** — `ArrScreen.kt:290` reloads 8 endpoints every 15 s, including two `wanted/*`
   count queries that are slow DB queries on large Sonarr installs. Poll status/queue/commands fast,
   wanted/disk/health slowly.
8. **Whisparr command names assume v3** — `ArrScreen.kt:182-186` maps Whisparr to Radarr command names
   and history uses `includeMovie` (`ArrScreen.kt:504`); `LibraryApi.kt:73` uses `/movie`. Correct for
   v3 (eros), wrong for v2 (Sonarr-based, still shipped). `ServiceClient.kt:405` comments this but nothing
   checks the major version — show "Whisparr v2 not supported" instead of failing actions.
9. **Whisparr inconsistency** — Overview hides "Open in Library" for Whisparr (`ArrScreen.kt:381`) though
   Library supports it under the Adult chip (`LibraryScreen.kt:138-152`).
10. **Copy ignores Lidarr/Whisparr** — empty states say "No Sonarr or Radarr"
    (`activity/ActivityScreen.kt:251-252`, `library/LibraryAddScreen.kt:191`).
11. **Delete re-adds via lists** — `addImportListExclusion=false` hard-coded (`LibraryApi.kt:156,160`,
    `music/MusicApi.kt:147`).
12. **Tags wiped to empty on add** — `LibraryApi.kt:291,306`, `MusicApi.kt:247`; also any default tags
    from the lookup object are dropped.
13. **Silent episode-file failure** — `LibraryApi.kt:100` swallows `/episodefile` errors; rows then show
    "Downloaded" with no quality and no hint anything failed.
14. **Fixed 5 s refresh after Refresh** — `SeriesScreen.kt:247`, `MovieScreen.kt:164` reload after a blind
    `delay(5000)` on `app.scope`; long refreshes show stale data, and the loader may already be gone.
    Poll `GET /command/{id}` instead (the POST returns the id).
15. **Extra call per Sonarr add** — `LibraryApi.kt:280-282` queries `/languageprofile` on every add; v4
    has no language profiles. Cache it or skip when `system/status.version` ≥ 4.
16. **Health has no way forward** — `ArrScreen.kt:91` drops `wikiUrl`; rows aren't tappable.
17. **Interactive search route excludes Lidarr** — `library/LibraryGraph.kt:65` (only movie/Sonarr types),
    though `ReleaseApi` is generic apart from the `/api/v3` prefix (`ReleaseApi.kt:88,110,123`).
18. **Whisparr add only finds "movies"** — `LibraryApi.kt:210` uses `movie/lookup`; v3 scenes need
    `/api/v3/lookup/scene` (verified in `Whisparr.Api.V3/Search/SearchController.cs`).

## Suggested order

1. Queue: unknown items + manual import + skipRedownload + force grab (items 1–2, gap rows 1–5).
2. Wanted Missing/Cutoff screens wired to the existing tiles.
3. Item detail: edit sheet (profile/monitor/tags/path), per-item history + mark failed, delete file.
4. Paged history + blocklist; delete-with-exclusion; tags on add.
5. Lidarr interactive search, Radarr collections, rename preview, health links/log errors/test-all.
6. Whisparr v3 scenes/performers (and a v2 guard) if Whisparr leaves the hidden list (`data/ServiceType.kt:81`).
