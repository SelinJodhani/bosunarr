# Audit: Prowlarr, Bazarr, Seerr, Wizarr vs their web UIs

Branch `plan/quality-and-parity`, read-only. Paths are relative to `android/app/src/main/java/app/bosunarr/`.
API references: Prowlarr API v1 (OpenAPI), Bazarr flask-restx API (`/api/swagger.json`, source `bazarr/api/**`),
Seerr OpenAPI (`seerr-team/seerr` `seerr-api.yml`, the Jellyseerr/Overseerr merge), and Wizarr REST API (`/api/docs`, `docs/API.md`).
Nothing was tested against live services. The findings come from reading the code against the docs.

Value = how much a phone user gains. Effort: S < 1 day, M = 1–3 days, L = more. "Web UI" = admin or setup work that should stay in the web UI.

---

## Prowlarr

**Today** (`feature/services/ProwlarrScreen.kt`, `ProwlarrDownloadClients.kt`, `ProwlarrClientsUi.kt`)
- **Indexers tab:** count/enabled/failing tiles, "Test all" (`POST /indexer/testall`, :275), health list (:217), and a read-only indexer list with failing-since and retry time (:238). Rows can't be tapped.
- **Download clients:** list with category-mapping summary, delete, and an "Add" sheet. The sheet pre-fills host and categories from the Radarr/Sonarr client config, then runs test and save (`ProwlarrClientsUi.kt:129`). This is better than the web UI for a first-time setup.
- **Search tab:** free-text search across all indexers with All/Movies/TV/Other categories (:286) and client-side sorting. Grabbing calls `POST /api/v1/search {guid, indexerId}` (:412), with a "no download client" guard and a category-mapping warning (:389–404).
- **Stats tab:** `/indexerstats` over 7/30/90 days, with per-indexer queries, grabs, RSS, failures and average response time (:463).

| Feature | Service | Value | Effort | API | Notes |
|---|---|---|---|---|---|
| Enable/disable an indexer (switch on row) | Prowlarr | High | S | `GET`+`PUT /api/v1/indexer/{id}` (toggle `enable`) | Most common phone fix when an indexer is down or banned |
| Tap indexer → detail: last error, test this one, priority | Prowlarr | Med | S | `POST /api/v1/indexer/test`, `/indexerstatus` | Today you see "failing" with no reason |
| History (queries/grabs/failed, filter by indexer) | Prowlarr | Med | M | `GET /api/v1/history?page&pageSize&eventType`, `/history/indexer?indexerId` | Web UI's History page; answers "why did nothing grab?" |
| Search: pick indexers, TV/movie search with S/E or IMDb id | Prowlarr | Med | M | `/api/v1/search?indexerIds=&type=tvsearch\|movie&query={ImdbId:…}` | Today it is free text across every indexer, top 100 per indexer |
| Send release to Sonarr/Radarr instead of Prowlarr's client | Prowlarr+arr | Med | M | arr `POST /api/v3/release/push` | Lets the arr import and track it; no Prowlarr client needed |
| Copy/share magnet or download link | Prowlarr | Med | S | `downloadUrl`/`magnetUrl` on release | Hand off to the phone's torrent app or Bosunarr's AddTorrentSheet |
| Sync indexers to apps now; app sync status | Prowlarr | Med | S | `POST /api/v1/command {name:"ApplicationIndexerSync"}`, `GET /api/v1/applications` | One button; useful after fixing an indexer |
| Health: "learn more" link, re-test | Prowlarr | Low | S | `wikiUrl` on `/health` | — |
| Stats: user agents/hosts, grab success % | Prowlarr | Low | S | same `/indexerstats` payload (`userAgents`, `hosts`) | Already fetched, just not shown |
| Edit/disable a download client (not just delete) | Prowlarr | Low | S | `PUT /api/v1/downloadclient/{id}` | A wrong mapping today means delete + re-add |
| Add/edit indexers, proxies, app profiles, tags | Prowlarr | Low | L | `/indexer/schema`, … | **Leave to web UI** |

## Bazarr

**Today** (`feature/services/BazarrScreen.kt`)
- **Wanted tab:** episodes/movies switch with missing-language tags. Shows the first 50 only (:224–237). Each row has a search button that PATCHes `/api/{episodes|movies}/subtitles` once per missing language (:244). "Search all" runs the `wanted_search_missing_subtitles_*` task (:336).
- **History tab:** last 40 per kind, with action, language, provider and score (:351).
- **Status tab:** versions, Sonarr/Radarr SignalR state from `/api/badges`, health, provider status, and "Reset throttled providers" (`POST /api/providers?action=reset`, :511).

| Feature | Service | Value | Effort | API | Notes |
|---|---|---|---|---|---|
| Wanted pagination / "load more" | Bazarr | High | S | `start`/`length` on `/api/{episodes\|movies}/wanted` | Today it shows "Showing 50 of N" and stops there |
| Manual search: list provider results with score, pick one to download | Bazarr | High | M | `GET /api/providers/{episodes\|movies}?episodeid\|radarrid`, `POST` same (provider, subtitle, hi, forced, original_format) | Core web-UI flow when auto-search picks badly or finds nothing |
| Tap wanted/history row → series/movie subtitle view (existing subs, delete, search) | Bazarr | Med | M | `GET /api/episodes?seriesid[]`, `/api/movies?radarrid[]`, `DELETE /api/{…}/subtitles` | Today rows lead nowhere |
| Change language profile per series/movie | Bazarr | Med | S | `POST /api/series` / `/api/movies` (`seriesid`/`radarrid`, `profileid`) | Fixes the classic "no subs wanted because no profile" case |
| Blacklist: view and remove; "blacklist and search again" from history | Bazarr | Med | S | `GET/POST/DELETE /api/{episodes\|movies}/blacklist` | Web UI's Blacklist page plus the history action |
| Per-series "search missing" | Bazarr | Med | S | `PATCH /api/series?seriesid=&action=search-missing` | Between one episode and "search everything" |
| Subtitle tools: sync, translate, fix OCR, adjust timing | Bazarr | Low | M | `PATCH /api/subtitles?action=sync\|translate\|…` | Rare, but sync is useful from bed |
| History paging + stats graph | Bazarr | Low | S | `start/length`, `/api/history/stats` | — |
| Upload a subtitle file from the phone | Bazarr | Low | M | `POST /api/{episodes\|movies}/subtitles` (multipart) | — |
| Task list (last/next run, run now) | Bazarr | Low | S | `GET/POST /api/system/tasks` | — |
| Providers, languages, profiles, scoring settings | Bazarr | Low | L | `/api/system/settings` | **Leave to web UI** |

## Seerr (Jellyseerr / Overseerr)

**Today** (`feature/discover/*`, `feature/services/ServiceScreen.kt:154`)
- **Discover:** five page-1 carousels: trending, popular and upcoming movies/TV (`SeerrApi.kt:299`). Debounced search with infinite scroll (`DiscoverScreen.kt:250`). Pending-count badge.
- **Media detail:** HD and 4K status per copy, ratings (RT/IMDb), seasons, embedded requests with approve/decline, cast row, recommendations/similar, and links out (`MediaScreen.kt`).
- **Request sheet:** pick seasons, 4K switch, advanced server/profile/root folder (`RequestSheet.kt`).
- **Requests list:** filters (pending/approved/processing/available/failed, plus a client-side "declined"), approve, decline, retry and delete with optimistic rollback, infinite paging (`RequestsScreen.kt`).
- **Service screen:** version plus request counts.

| Feature | Service | Value | Effort | API | Notes |
|---|---|---|---|---|---|
| Issues: list/count, view, comment, resolve/reopen; report issue from detail | Seerr | High | M | `GET /issue?filter=open`, `/issue/count`, `GET/POST /issue/{id}/comment`, `POST /issue/{id}/{resolved\|open}`, `POST /issue` | Whole web-UI area missing; ideal for phones (notification → resolve) |
| Approve with edits (server/profile/root/seasons) | Seerr | High | M | `PUT /request/{id}` then `POST /request/{id}/approve` | Approve is one tap today (`SeerrApi.kt:403`); the web modal allows edits |
| Edit a pending request (seasons, 4K, profile) | Seerr | Med | S | `PUT /request/{id}` (409 if not pending) | Reuses RequestSheet |
| Request on behalf of a user / attribution | Seerr | Med | S | `userId` in `POST /request`; `GET /user` | The API key acts as admin, so every app request is the admin's and auto-approved |
| Request list: by user, movie/TV, sort by modified, completed/unavailable filters | Seerr | Med | S | `requestedBy`, `mediaType`, `sort=modified`, `filter=completed\|unavailable` | All documented query params |
| Users: list, request count, quota usage | Seerr | Med | S | `GET /user`, `/user/{id}/requests`, `/user/{id}/quota` | Read-only view. **Editing permissions/quotas: web UI** |
| Person pages (tap cast) and person search results | Seerr | Med | S | `GET /person/{id}`, `/person/{id}/combined_credits` | Search drops `mediaType=person` today (`SeerrApi.kt:265`) |
| Collections: view, request all missing | Seerr | Med | M | `GET /collection/{id}` (movie detail has `collection`) | Not parsed in `SeerrDetail` |
| Browse by genre/network/studio; "see all" per carousel | Seerr | Med | M | `/genres/{movie\|tv}`, `/discover/movies?genre=`, `/discover/tv/network/{id}`, `/discover/movies/studio/{id}` | Carousels stop at page 1 |
| Watchlist: view, add/remove | Seerr | Med | S | `GET /discover/watchlist`, `POST/DELETE /watchlist` | — |
| Media admin: mark available, clear data, remove file | Seerr | Med | S | `POST /media/{id}/available`, `DELETE /media/{id}`, `DELETE /media/{id}/file` | Fixes "stuck processing" items from the phone |
| Trailer and "where to watch" on detail | Seerr | Low | S | `relatedVideos`, `watchProviders` in `/movie/{id}` | — |
| Episode list per season | Seerr | Low | S | `GET /tv/{id}/season/{n}` | — |
| Blocklist (hide from Discover) | Seerr | Low | S | `POST/DELETE /blocklist` | — |
| Service type rename to "Seerr" | Seerr | Med | S | n/a | PRODUCT.md P0; types still `Jellyseerr`/`Overseerr` (`DiscoverComponents.kt:83`) |
| Settings, jobs, notifications, override rules, discover sliders | Seerr | Low | L | `/settings/**` | **Leave to web UI** (maybe "run library scan" job, Low/S) |

## Wizarr

**Today** (`feature/services/WizarrScreen.kt`)
- **Invitations tab:** status tiles, invite cards (status, expiry, uses, access duration, servers/libraries), copy/share/delete (:321).
- **Create sheet:** servers, libraries, expiry (1/7/30 days/never), access days, unlimited uses. Shows a link dialog with copy/share (:478).
- **Users tab:** read-only list with email, join date and access end (:434).

| Feature | Service | Value | Effort | API | Notes |
|---|---|---|---|---|---|
| User actions: extend/set expiry, disable/enable, delete | Wizarr | High | S | `POST /api/users/{id}/extend {days}`, `POST /api/users/{id}/enable\|disable`, `DELETE /api/users/{id}` | The main "someone pinged me" task; users are read-only today |
| Password-reset link for a user (share) | Wizarr | Med | S | `POST /api/users/{id}/reset-password` | Same share flow as invites |
| QR code for an invite | Wizarr | Med | S | client-side | Fits in-person sharing |
| Invite options: allow downloads / live TV / mobile uploads, wizard bundle | Wizarr | Low | S | `allow_downloads`, `allow_live_tv`, `allow_mobile_uploads`, `wizard_bundle_id` on `POST /api/invitations` | — |
| User search/filter, group by server | Wizarr | Low | S | client-side or `?username=&email=` | — |
| Libraries/servers view | Wizarr | Low | S | `/api/libraries`, `/api/servers` (already fetched) | — |
| Activity (watch time per user/title) | Wizarr | Low | M | `/api/activity/*` | Jellystat/Tautulli already cover this |
| Servers, wizard steps, admins, API keys, SSO | Wizarr | Low | L | — | **Leave to web UI** |

---

## Bugs & rough edges

**Prowlarr**
- `ProwlarrScreen.kt:142-143`: if `/health` or `/indexerstatus` fails, the error is swallowed into an empty list, so every indexer shows a green dot and "Failing 0". Report this as partial data, the way Bazarr's `partial` does.
- `ProwlarrScreen.kt:238-272`: indexer rows can't be tapped. "Failing since" shows with no reason, because the reason only appears in the health messages.
- `ProwlarrScreen.kt:294`: the search fetches `offset=0` only and has no indexer filter. With the 90 s timeout, one slow indexer can fail the whole search with no partial results.
- `ProwlarrScreen.kt:399`: the movie/TV check uses `id / 1000 == 2 || 5`. Tracker-specific categories (100000+) are never treated as movie/TV, so the grab note can be wrong.
- `ProwlarrClientsUi.kt:259,261,264,266`: `it.trim()` runs on every keystroke, so category names with spaces (allowed in qBittorrent/SAB) can't be typed.
- `ProwlarrClientsUi.kt:92`: clients can only be deleted. There's no edit or enable toggle.

**Bazarr**
- `BazarrScreen.kt:224-237`: wanted is capped at 50 with no paging. The UI says "Showing 50 of N" and stops there.
- `BazarrScreen.kt:244-256`: languages are searched one after another, each with a 150 s timeout (up to about 7 min for 3 languages). Bazarr answers 204 whether or not it found a subtitle, yet the toast says "Subtitle search finished". Re-read the item afterwards and say "found N / none found".
- `feature/services/ServiceNet.kt:75-81`: `errorDetail` only handles JSON objects/arrays. Bazarr returns errors as a JSON string (e.g. `"Episode file not found. Path mapping issue?"`), so the user sees only "returned HTTP 500" and misses the actionable path-mapping hint.
- `BazarrScreen.kt:169` + `:457`: if `/api/providers` fails, the Providers card says "No providers enabled", which is misleading. Only the About card mentions the failure.
- `BazarrScreen.kt:352-356`: history is capped at 40 with no paging, and LazyColumn keys use the index (`"$kind:$i"`), so rows change identity on every refresh.
- `BazarrScreen.kt:305-321`, `:380`: wanted and history rows have no navigation target (no series or movie view).

**Seerr**
- `MediaScreen.kt:398`: `!m.canManage -> Unit` hides the **Request** buttons for any user without Manage Requests. Requesting needs only `REQUEST` (32). Approve/decline should be gated on manage, but requesting shouldn't. This is latent today because `/auth/me` with the API key is the admin (`SeerrApi.kt:374`).
- Same root cause: every request and approval is made as the API-key admin. Requests are auto-approved and attributed to the admin, with no `userId`/`X-Api-User`. Make this visible in the UI or offer "request as…".
- `SeerrApi.kt:357-358`: a failed `/service/radarr|sonarr` is cached as `emptyList()` for 10 min. One transient error hides the 4K and Advanced options for 10 minutes.
- `RequestsScreen.kt:141`: refresh uses `take = skip.coerceIn(20, 100)`. Past 100 loaded rows, a refresh or write cuts the list back to 100 and the scroll position jumps.
- `RequestsScreen.kt:90-92`: "Declined" pages through `all` 50 at a time and filters on the client. On large instances it stops after 3 empty pages, behind a manual "Load more". This is acceptable but slow. The Seerr API has no declined filter, so keep it, but think about `sort=modified`.
- `RequestSheet.kt:141`: advanced choices are sent only while the Advanced panel is open. Changing the profile and then collapsing the panel silently drops the change.
- `MediaScreen.kt:275`: "Open in Seerr" uses `s.url`, not the reachable base (`altUrl`/`app.client.baseUrl`). Off-LAN it opens an address that can't be reached.
- `MediaScreen.kt:149`: specials (season 0) are always hidden, even when Seerr has `enableSpecialEpisodes` on.
- `SeerrApi.kt:263-266`: search results of type `person` or `collection` are silently dropped. A person search gives "Nothing in sight".

**Wizarr**
- `WizarrScreen.kt:212-213`: a failure of `/api/users` or `/api/invitations` errors the whole screen. Libraries and servers degrade gracefully, but these two don't.
- `WizarrScreen.kt:183-184` + `:241-244`: Wizarr's own `url` is thrown away unless it is a relative path. Its response URL is absolute (built from Wizarr's configured public URL), so without an "invite URL" set in Bosunarr, invites can go out with the LAN address.
- `WizarrScreen.kt:480-481`: server and library choices use `remember`, not saveable. On rotation the sheet stays open (`creating` is saveable) but the selections are lost.
- `WizarrScreen.kt:270-271`: the "New invite" FAB also shows on the Users tab.

---

## Suggested order (value ÷ effort)
1. Bazarr wanted paging + `errorDetail` string fix (S/S): a dead end and a hidden error message today.
2. Prowlarr indexer enable toggle + per-indexer test/detail (S).
3. Wizarr user actions: extend, disable, delete (S).
4. Seerr issues (M), then approve-with-edits / edit request (M).
5. Bazarr manual search + download (M).
6. Seerr person, collection and genre browsing, and request filters by user/type (S–M each).
