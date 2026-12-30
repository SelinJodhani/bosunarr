#!/usr/bin/env bash
# UI tour on an emulator: install the debug APK, enter the demo, visit every main screen in light and
# dark mode (plus a large font pass), save screenshots and fail on any crash / ANR in logcat.
# Run from android/ with an emulator attached (see .github/workflows/ui-tour.yml).
set -uo pipefail
PKG=app.bosunarr.debug
ACT=app.bosunarr.MainActivity
OUT=${OUT:-ui-tour}
mkdir -p "$OUT"
APK=$(ls app/build/outputs/apk/debug/*.apk | head -1)

adb install -r -g "$APK"
adb logcat -c
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0

dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml; }

# Tap the first node whose text or content-desc is exactly $1. Returns 1 when not on screen.
tap_text() {
  local xml b
  xml=$(dump)
  b=$(printf '%s' "$xml" | tr '>' '\n' | grep -E "(text|content-desc)=\"$1\"" | head -1 | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+')
  [ -z "$b" ] && return 1
  set -- $b
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

# System "isn't responding" dialogs (slow CI emulators) block the screen: wait them out.
clear_dialogs() {
  local i
  for i in 1 2 3; do
    dump | grep -q "isn.t responding" || return 0
    tap_text "Wait" || adb shell input keyevent KEYCODE_BACK
    sleep 2
  done
}
shot() { sleep "${2:-4}"; clear_dialogs; adb exec-out screencap -p > "$OUT/$1.png"; echo "shot $1"; }
# Bottom navigation slot n (1-5) on a 1080x2400 Pixel 7 (five equal slots; the labels repeat across screens, so
# tap by position rather than by text).
tab() { clear_dialogs; adb shell input tap $(( 100 + ($1 - 1) * 220 )) 2232; }
FAILS=0
# The screen on display must contain $2 (text or content-desc), else the tour fails at the end.
expect() {
  if ! dump | grep -q "$2"; then echo "::error::$1: expected '$2' on screen"; FAILS=$((FAILS + 1)); fi
}
open() { adb shell am start -n "$PKG/$ACT" --es bosunarr.open "$1" -f 0x34000000 >/dev/null; }
# Activity is one merged list: its title plus a section header the demo always has (it always has a download in
# flight, and an import warning).
expect_activity() {
  expect "$1" 'text="Activity"'
  expect "$1 sections" 'text="\(Downloading\|Needs attention\)"'
}

# From Activity: open a running download's details. Its progress line must show the time left.
download_details() {
  tap_text 'Coffee Run[^"]*' || { echo "::error::$1: no Coffee Run download to open"; FAILS=$((FAILS + 1)); return 0; }
  shot "$1" 4; expect "$1" 'text="Reannounce"'; expect "$1 time left" 'text="[^"]*% · [^"]* of [^"]* left"'
  adb shell input keyevent KEYCODE_BACK; sleep 1
}

# Let the freshly booted system settle so the launcher doesn't ANR over the app.
adb shell input keyevent KEYCODE_HOME; sleep 45; clear_dialogs
adb shell am start -n "$PKG/$ACT" >/dev/null
shot 00-welcome 8
# The demo button may sit below the fold on small screens.
for i in 1 2 3 4; do tap_text "Try the demo" && break; adb shell input swipe 540 1800 540 600 300; sleep 1; done
sleep 8
# Android 13+ notification prompt, if the app asks.
tap_text "Allow" || tap_text "Don’t allow" || true
clear_dialogs
if ! dump | grep -qi "demo"; then
  echo "::error::Could not enter the demo"; dump > "$OUT/no-demo.xml"; adb exec-out screencap -p > "$OUT/no-demo.png"; exit 1
fi

tour() {
  local mode=$1
  open dashboard;               shot "$mode-01-home" 6; expect "$mode home streaming" 'text="Streaming now'
  tab 2; shot "$mode-02-library" 5
  # Second tap = back to the top: the second pass reopens the tab where the first one left it.
  tab 3; sleep 3; tab 3; shot "$mode-03-discover" 6
  # The rails further down load as they come into reach.
  tap_text "See all: Trending" || { echo "::error::$mode discover: no See all on Trending"; FAILS=$((FAILS + 1)); }
  shot "$mode-03-discover-all" 4; expect "$mode see all" 'text="Trending"'
  adb shell input keyevent KEYCODE_BACK; sleep 2; expect "$mode back from see all" 'text="Discover"'
  local i seen=0
  for i in 1 2 3 4 5; do
    adb shell input swipe 540 1900 540 700 600; shot "$mode-03-discover-scroll$i" 3
    dump | grep -q 'text="Romcoms"' && seen=1
  done
  [ "$seen" = 1 ] || { echo "::error::$mode discover: the Romcoms rail never showed"; FAILS=$((FAILS + 1)); }
  open calendar;                shot "$mode-04-calendar" 5
  open activity;                shot "$mode-05-activity" 5; expect_activity "$mode activity"
  download_details "$mode-05-activity-details"
  for s in sonarr radarr lidarr prowlarr bazarr jellyseerr qbittorrent jellyfin jellystat wizarr cleanuparr; do
    open "service:demo-$s";     shot "$mode-svc-$s" 5
  done
  open settings;                shot "$mode-09-settings" 4; expect "$mode settings" 'text="Settings"'
  # Regression: a widget/tile link to a tab must land on the tab root, not on Settings restored above it.
  open activity;                shot "$mode-10-activity-again" 4; expect_activity "$mode activity after settings"
  open dashboard;               shot "$mode-11-home-again" 4; expect "$mode home after settings" 'text="Good'
}

adb shell cmd uimode night no;  tour light
adb shell cmd uimode night yes; tour dark
adb shell cmd uimode night no
adb shell settings put system font_scale 1.3
open dashboard; shot font130-home 6
open activity;  shot font130-activity 5; expect_activity "font130 activity"
download_details font130-activity-details
open "service:demo-sonarr"; shot font130-sonarr 5
adb shell settings put system font_scale 1.0

# Tablet-size pass: 1600x2560 at 320 dpi is 800 dp wide (medium), so the app shows the navigation rail instead of
# the bottom bar. Only deep links here, since the tab slots move to the rail.
adb shell wm size 1600x2560
adb shell wm density 320
sleep 5; clear_dialogs
open dashboard;              shot tablet-01-home 6;     expect "tablet home" 'text="Good'
open calendar;               shot tablet-04-calendar 5
open activity;               shot tablet-05-activity 5; expect_activity "tablet activity"
open "service:demo-sonarr";  shot tablet-svc-sonarr 5
open settings;               shot tablet-09-settings 4; expect "tablet settings" 'text="Settings"'
adb shell wm size reset
adb shell wm density reset

adb logcat -d > "$OUT/logcat.txt"
if grep -E "FATAL EXCEPTION|ANR in $PKG" "$OUT/logcat.txt" > "$OUT/crashes.txt"; then
  echo "::error::Crash or ANR during the UI tour"; grep -A25 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -80
  exit 1
fi
if [ "$FAILS" -gt 0 ]; then echo "::error::$FAILS screen check(s) failed"; exit 1; fi
echo "UI tour clean: $(ls "$OUT"/*.png | wc -l) screenshots"
