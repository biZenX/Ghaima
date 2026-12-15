#!/usr/bin/env bash
# One round of the comparison loop, map surface only: every layer, in the collapsed card and in the
# expanded map, in both languages, on one APK. The frames are the evidence; a round only closes when
# the comparison against English (and against upstream) comes back empty for every one of them.
set -uo pipefail
PKG=dev.bizenx.ghaima
APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
echo "app=${APP_APK:-none}"
[ -n "$APP_APK" ] || exit 1
mkdir -p shots

adb install -r -t "$APP_APK" > /dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 || true
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION || true
adb root > /dev/null 2>&1 || true
adb shell setprop persist.sys.timezone Africa/Cairo || true

seed_prefs() {
  cat > /tmp/prefs.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarding_completed" value="true" />
    <string name="weather_location_mode">manual</string>
    <string name="weather_manual_location">30.0444|31.2357|Cairo</string>
    <string name="radar_provider">rainviewer</string>
</map>
XML
  adb shell "run-as $PKG mkdir -p shared_prefs" || true
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/ghaima_prefs.xml'" < /tmp/prefs.xml || true
  echo "--- seeded prefs:"; adb shell "run-as $PKG cat shared_prefs/ghaima_prefs.xml" | tr -d '\r' | head -12
}
seed_lang() {
  printf "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"language\">%s</string>\n</map>\n" "$1" > /tmp/lang.xml
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/app_language.xml'" < /tmp/lang.xml || true
  adb shell am force-stop $PKG
}
shoot() { adb exec-out screencap -p > "shots/$1.png"; echo "wrote shots/$1.png"; }
dump() { adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true; adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || true; }
tap_text() {
  dump
  local b x1 y1 x2 y2
  b=$(tr '>' '\n' < /tmp/ui.xml | grep -F "text=\"$1\"" | head -1 \
    | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p')
  [ -n "$b" ] || { echo "no node: $1"; return 1; }
  x1=$(echo "$b" | cut -d' ' -f1); y1=$(echo "$b" | cut -d' ' -f2)
  x2=$(echo "$b" | cut -d' ' -f3); y2=$(echo "$b" | cut -d' ' -f4)
  echo "tap $1 at $(( (x1+x2)/2 )),$(( (y1+y2)/2 ))"
  adb shell input tap $(( (x1+x2)/2 )) $(( (y1+y2)/2 )) || true
  sleep 3
  echo "$x1 $y1 $x2 $y2" > /tmp/last_tap
}
launch() {
  adb emu geo fix 31.2357 30.0444 || true
  adb shell am force-stop $PKG
  adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
  sleep 22
}

for LANG in ar en; do
  if [ "$LANG" = ar ]; then LABELS="الأقمار الأمطار الحرارة السحب الرياح"; else LABELS="Satellite Rain Temperature Clouds Wind"; fi
  seed_prefs; seed_lang "$LANG"; launch
  # Find the map card without reading the view hierarchy: the card is composed only once it is on
  # screen, and its tiles announce themselves in the log. Scroll down a step at a time until the log
  # shows a tile, then stop: the card is in front of us.
  sleep 10
  adb logcat -c || true
  i=0
  while [ "$i" -lt 25 ]; do
    adb shell input swipe 18 1700 18 800 300 || true
    sleep 2
    if adb logcat -d -s GhaimaTile:* 2>/dev/null | grep -q 'url='; then echo "map card composed at step $i"; break; fi
    i=$((i+1))
  done
  sleep 4
  # Find the card by measurement, not by eye: the debug build logs the map's rect in window
  # coordinates. Each step moves the page by the distance the rect is out of frame, in the direction
  # that brings it back, so the loop converges instead of walking past the card.
  FOUND=0
  K=0
  while [ "$K" -lt 30 ]; do
    R=$(adb logcat -d -s GhaimaMapRect:D 2>/dev/null | grep 'GhaimaMapRect' | tail -1)
    TOP=$(echo "$R" | sed -n 's/.*top=\(-\?[0-9]*\).*/\1/p')
    BOT=$(echo "$R" | sed -n 's/.*bottom=\(-\?[0-9]*\).*/\1/p')
    echo "step $K rect top=${TOP:-none} bottom=${BOT:-none}"
    if [ -n "$TOP" ] && [ -n "$BOT" ]; then
      H=$(( BOT - TOP ))
      if [ "$H" -gt 2000 ]; then
        # Taller than the window: as long as its top is on screen the card is in front of us.
        if [ "$TOP" -ge 140 ] && [ "$TOP" -le 700 ]; then FOUND=1; MAP_TOP=$TOP; break; fi
      elif [ "$TOP" -ge 140 ] && [ "$BOT" -le 2280 ]; then
        FOUND=1; MAP_TOP=$TOP; break
      fi
      if [ "$TOP" -lt 140 ]; then
        D=$(( 140 - TOP + 40 )); [ "$D" -gt 600 ] && D=600
        echo "climb: content down $D"
        adb shell input swipe 18 900 $(( 900 + D )) 260 || true
      else
        D=$(( BOT - 2280 + 40 )); [ "$D" -gt 600 ] && D=600
        echo "climb: content up $D"
        adb shell input swipe 18 1600 $(( 1600 - D )) 260 || true
      fi
    else
      # No rect logged yet: nudge the page down once so a composed card reports one.
      adb shell input swipe 18 900 18 1300 260 || true
    fi
    sleep 2
    K=$((K+1))
  done
  echo "--- last map rect lines:"; adb logcat -d -s GhaimaMapRect:D 2>/dev/null | tail -5
  sleep 2
  shoot "map-${LANG}-card-0"
  if [ "$FOUND" = "0" ]; then
    echo "::warning::map card never came on screen in $LANG"
    shoot "map-${LANG}-missing"
    continue
  fi
  # The layer chips sit one row above the map, evenly across the card. The order differs with the
  # language, so the frames are numbered left to right and the layer each one shows is read from the
  # frame itself (the selected chip and the legend).
  for N in 1 2 3 4 5; do
    X=$(( 90 + (N-1) * 225 ))
    Y=${MAP_TOP:-900}
    adb shell input tap $X $(( Y - 58 )) || true
    sleep 12
    shoot "map-${LANG}-card-${N}"
  done
  # The expanded map: the expand control has no content description, and it sits at the top-left of
  # the map area, so it is tapped by position relative to the map the frame shows.
  TOP=${MAP_TOP:-900}
  if [ "$TOP" != "900" ]; then
    adb shell input tap 60 $(( TOP + 40 )) || true
    sleep 10
    shoot "map-${LANG}-expanded"
    adb shell input keyevent KEYCODE_BACK || true
    sleep 4
  fi
  shoot "map-${LANG}-ui"
  adb logcat -d -s GhaimaMapRect:D GhaimaTile:* > "shots/logcat-${LANG}.txt" 2>/dev/null || true
done
