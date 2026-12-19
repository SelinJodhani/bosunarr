# Visual review — emulator UI tour, 19 Dec 2026 (v0.4.1 candidate)

Source: `.github/workflows/ui-tour.yml` screenshots (Pixel 7, API 35, demo mode; light, dark, 130 % font).
Overall: clean, consistent Material You. No crashes or ANRs. Items below are for v0.5 "premium polish".

## Fixed already (v0.4.1)
- Widget/tile/notification links to a tab landed on a screen restored above it (Activity link opened
  Settings). Now pops to the tab root; the UI tour asserts it.

## Polish list
1. **Bottom navigation is icon-only** (`AppRoot.kt` `label = null`). Premium apps label tabs; also an
   a11y issue. Show labels (at least for the selected tab).
2. **FABs cover the last row** — Activity "Add torrent" over the last queue item, qBittorrent "Add torrent"
   over torrent stats, Wizarr "New invite" over the delete icon, Library "Add" over posters. Add bottom
   content padding (FAB height + 16 dp) to those lists, and collapse extended FABs to icon on scroll.
3. **Raw/dev wording leaks**: health source "UpdateCheck" (show a human title or hide the source),
   "Database sqLite", demo URLs `demo-*.bosunarr.invalid` in Settings (show "Sample data" instead).
4. **Truncation at large font** (130 %): stat tiles "Cutoff un…", buttons "Search miss…". Let stat labels
   wrap to 2 lines; let action buttons flow to one per row when they don't fit.
5. **Horizontal chip rows end abruptly** (Home services row, Library filters, qBit categories/status):
   add an edge fade or start padding so it reads as scrollable.
6. **Library placeholder for music**: an artist without art shows a film-clapper icon; use a music
   placeholder per media type (and check why the demo artist poster is missing — related to the open
   Lidarr cover item).
7. **Long release names** (Cleanuparr "Needs your attention") break mid-word over 2 lines; ellipsize at 2
   lines with the full name on tap.
8. **Seerr service screen** is sparse (big empty area below Requests). Add recent requests / quick
   Discover rows, or tighten the layout.
9. **Demo tint in dark mode**: the Demo pill and demo card render light pink on the dark emulator. Check
   dynamic dark `tertiaryContainer` after a runtime `uiMode` change (the activity handles `uiMode`
   itself); may be emulator-only — verify on a device.
10. Calendar music row uses a grey disc placeholder; align with poster placeholders elsewhere.
