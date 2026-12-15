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
  FIRST=$(echo "$LABELS" | cut -d' ' -f1)
  # Walk DOWN from the top, dumping after every swipe: the page is short until the forecast and the
  # radar arrive, so swipes taken while it is still loading do nothing and a walk from the bottom
  # lands anywhere. The layer chips are in the hierarchy only once the map card itself is on screen.
  sleep 12
  i=0
  while [ "$i" -lt 25 ]; do
    dump
    if grep -Fq "$FIRST" /tmp/ui.xml 2>/dev/null; then echo "chips on screen at step $i"; break; fi
    adb shell input swipe 540 1700 540 800 300 || true
    sleep 2
    i=$((i+1))
  done
  dump
  if ! grep -Fq "$FIRST" /tmp/ui.xml; then
    echo "::warning::map card never came on screen in $LANG"
    adb logcat -d -s GhaimaRadar:* GhaimaTile:* 2>/dev/null | tail -40 || true
    shoot "map-${LANG}-missing"
    continue
  fi
  for L in $LABELS; do
    tap_text "$L" || true
    sleep 12
    shoot "map-${LANG}-card-${L}"
    # the expand control sits at the map's top-left corner; the chip row's own bounds give the card
    read -r x1 y1 x2 y2 < /tmp/last_tap || true
    if [ -n "${x1:-}" ]; then
      MX=$(( x1 > 120 ? x1 - 100 : 60 )); MY=$(( y2 + 80 ))
      adb shell input tap $MX $MY || true
      sleep 10
      shoot "map-${LANG}-expanded-${L}"
      adb shell input keyevent KEYCODE_BACK || true
      sleep 4
    fi
  done
  shoot "map-${LANG}-ui"
done
