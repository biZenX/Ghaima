#!/usr/bin/env bash
# One round of the widget capture: place the app's widgets on the launcher in each language and
# photograph them. Widgets are Glance over RemoteViews, so nothing in the app's own text path applies
# to them; the only honest check is a frame of the widget itself.
set -uo pipefail
PKG=dev.bizenx.ghaima
APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
[ -n "$APP_APK" ] || exit 1
mkdir -p shots
adb install -r -t "$APP_APK" > /dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 || true
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION || true
adb root > /dev/null 2>&1 || true
adb shell setprop persist.sys.timezone Africa/Cairo || true

seed() {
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
}
seed_lang() {
  printf "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"language\">%s</string>\n</map>\n" "$1" > /tmp/lang.xml
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/app_language.xml'" < /tmp/lang.xml || true
  adb shell am force-stop $PKG
}
shoot() { adb exec-out screencap -p > "shots/$1.png"; echo "wrote shots/$1.png"; }
dump() { adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true; adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || true; }
bounds_of() { # text -> "x1 y1 x2 y2"
  tr '>' '\n' < /tmp/ui.xml | grep -F "text=\"$1\"" | head -1 \
    | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p'
}

for LANG in ar en; do
  seed; seed_lang "$LANG"
  adb shell am force-stop $PKG
  adb shell input keyevent KEYCODE_HOME
  sleep 4
  # Long press the home screen, then open the widget list.
  adb shell input swipe 540 1500 540 1500 1200 || true
  sleep 3
  dump
  B=$(bounds_of "Widgets"); [ -n "$B" ] || B=$(bounds_of "الويدجات")
  if [ -n "$B" ]; then
    set -- $B
    adb shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )) || true
    sleep 4
    # Find the app in the widget list and open it.
    APPNAME="jawwi"; [ "$LANG" = ar ] && APPNAME="جوي"
    dump
    A=$(bounds_of "$APPNAME")
    if [ -n "$A" ]; then
      set -- $A
      adb shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )) || true
      sleep 5
      dump
      # The first preview in the grid: the topmost node with a large square bound.
      W=$(tr '>' '\n' < /tmp/ui.xml | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' \
        | sed -n 's/bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]"/\1 \2 \3 \4/p' \
        | awk '$3-$1 > 300 && $4-$2 > 200 {print; exit}')
      if [ -n "$W" ]; then
        set -- $W
        X=$(( ($1+$3)/2 )); Y=$(( ($2+$4)/2 ))
        # Long press the preview and drag it onto the home screen.
        adb shell input swipe $X $Y $X $Y 1200 || true
        sleep 2
        adb shell input swipe $X $Y 540 900 1500 || true
        sleep 6
        shoot "widget-${LANG}"
      fi
    fi
  fi
  adb shell input keyevent KEYCODE_BACK || true
  sleep 2
  adb shell input keyevent KEYCODE_BACK || true
  sleep 2
  adb shell input keyevent KEYCODE_HOME
  sleep 3
  shoot "home-widget-${LANG}"
done
