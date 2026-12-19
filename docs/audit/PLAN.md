# Bosunarr — quality & web-parity plan (Dec 2026)

Built from five read-only audits of v0.4.0 (same folder):
`quality-ui.md`, `arrs.md`, `downloads.md`, `indexers-requests-subs.md`, `servers-stats.md`.
Each item there has file:line refs, value and effort. Nothing here has been built or run yet;
items marked *verify* need a check against a live instance.

Principle: **fix what can lose data or lie to you first, then make it feel solid, then bring over the
web-UI features you'd actually reach for on a phone.** Deep admin settings stay in the web UIs.

---

## v0.4.1 — Safety net (small, ~1–2 sessions)

Data loss / wrong results (all confirmed in code):
- Torrents: **"Select all" also selects hidden (filtered-out) torrents** → bulk delete can remove things
  you can't see. Select only visible rows; clear selection when filters change.
- Transmission: setting a category **wipes all other labels**. Replace only the category label.
- Storage: **any** Keystore hiccup wipes every saved service (`SecureStore.kt:37`). Only reset on a real
  invalidated-key error, back up first, and tell the user.
- altUrl fallback **retries POST/DELETE** after a timeout → double request/add/delete. Retry only
  safe reads (GET) or connection-refused.
- Queue never asks for **unknown/unmatched items** (`includeUnknown...=true` missing) → the downloads
  that need attention are invisible in Activity, widgets and alerts.

Crashes & honesty:
- App-wide coroutine scope gets an exception handler; crash reporter moves to `Application` so
  widget/worker/tile crashes are captured.
- Real error messages: TLS/certificate, DNS, timeout and HTTP errors instead of "unreachable".
  Parse Bazarr's plain-string errors.
- Prowlarr shows everything green when the health call fails → show "unknown".
- Jellyfin "update available" uses a dead field → use the current one (+ fix blank OS line).
- Server overview: `df` without timeout can hang the whole tab on a stale mount.
- Small: Usenet page shows "Add torrent"; Seerr request-permission check; Seerr 4K/Advanced options
  hidden 10 min after one failed lookup; Plex stop should be POST; `S00E00` for unnumbered episodes.

Tooling (so it stays fixed):
- CI runs unit tests + Android Lint (+ detekt/ktlint with a baseline) on every push.
- Tests for altUrl fallback, error mapping, selection logic, version compare.

## v0.5 — Polish & speed (medium)

Feel:
- One shared "run action → snackbar (+ Undo where possible)" helper; replace the 3 ad-hoc patterns and
  4 copy-pasted `busyAction`s. Buttons can't be double-tapped; results survive rotation.
- Consistent top bars, corner radii, Material You colours instead of hard-coded status colours.
- Accessibility: switch rows read as one item in TalkBack, poster labels not doubled, nav labels.
- Predictive back actually on (manifest + the half-built card animation).
- Confirm dialogs survive rotation; bottom sheets handle the keyboard the same way everywhere.

Speed & battery:
- Poll only what's on screen (Activity pages, torrent-detail tabs, strike badges in background).
- Lighter polls: NZBGet history, Deluge full list, Jellyfin/Plex per-library counts, Jellystat.
- Faster cold start: crypto off the main thread, baseline profile, cached Library/Dashboard.
- Big libraries: longer timeout + streaming parse for `/series` `/movie`.

Lists that stop early → "load more"/paging: Bazarr wanted (50), arr history (30), Tautulli/Jellystat
history (25), Cleanuparr strikes (100), Maintainerr (100), SABnzbd queue (500), Seerr refresh jump.

## v0.6 — Fix it from your phone (web parity, wave 1: high value, mostly S/M)

- **Sonarr/Radarr:** Missing & Cutoff-unmet screens (tiles already counted) with search;
  queue remove with "don't search again", multi-select, force-grab delayed; edit item (profile,
  monitored, tags, path with move); per-item history + mark failed; delete a single file;
  import-list exclusion on delete; tags on add; fix season-tap race.
- **qBittorrent:** force start, global ↓/↑ limits, tags (filter/add/remove), **folder-tree files
  with bulk priority** (season packs), create category, move location, sequential download.
- **Jellyfin:** stop/message a session, scan one library, restart server, scheduled tasks
  (status/run), activity log (logins, failed auth).
- **Tautulli:** terminate stream. **Prowlarr:** enable/disable/test one indexer.
- **Wizarr:** extend/disable/delete user, use the invite URL Wizarr returns.
- **Usenet:** included in the Pause tile, the downloads widget and "finished/failed" alerts.

## v0.7 — Web parity, wave 2 (bigger pieces)

- **Manual import** for stuck/unmatched queue items (the #1 reason to open the arr web UI on a phone). L
- **Seerr:** Issues (view/comment/resolve/report), approve-with-edits, edit request, filter by user. M–L
- **Bazarr:** manual subtitle search & pick, blacklist, per-item language profile. M
- **Prowlarr:** manual search across indexers → grab/send; History tab. M
- **Server:** one-tap "update stack" (compose pull + up) with live output, no 120 s cut-off;
  image-update check; log search with ANSI colours stripped. M
- **Lidarr:** interactive release search (reuse the generic screen). S–M
- qBit per-torrent speed/ratio limits, queue moves; Usenet reorder, retry all.

## Later / nice to have
Tablet, foldable & landscape layouts (nav rail); qBit RSS & search; Seerr people/collections/
watchlist/users; Autobrr retry & feed controls; Whisparr scenes/performers; Cleanuparr dry-run
banner; health-check wiki links & recent error logs for the arrs; "update available" notices.

## Leave to the web UI (on purpose)
Quality profiles & custom formats, indexer/download-client/notification setup, naming, backups &
restore, RSS rule editing, qBit plugins/torrent creation/most preferences, Jellyfin plugins & user
policy editing, Tdarr flows, Maintainerr rule editing.

## How we'll work
One branch per release, small commits, CI builds the APK; Selin tests on the Pixel before any tag.
No push/release without Selin's OK.
