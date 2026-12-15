#!/usr/bin/env bash
# The map card in one language, on the same APK: the RTL test.
# usage: radar_lang.sh ar|en "map layer label"
set -uo pipefail
LANG_CODE=$1
LABEL=$2
PKG=dev.bizenx.ghaima
APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
echo "app=$APP_APK lang=$LANG_CODE"
mkdir -p shots

adb install -r -t "$APP_APK" > /dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 || true
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION || true

cat > /tmp/prefs.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarding_completed" value="true" />
    <string name="weather_location_mode">manual</string>
    <string name="weather_manual_location">30.0444|31.2357|القاهرة</string>
    <string name="radar_provider">rainviewer</string>
</map>
XML
adb shell "run-as $PKG mkdir -p shared_prefs" || true
adb shell "run-as $PKG sh -c 'cat > shared_prefs/ghaima_prefs.xml'" < /tmp/prefs.xml || true
printf "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"language\">%s</string>\n</map>\n" "$LANG_CODE" > /tmp/lang.xml
adb shell "run-as $PKG sh -c 'cat > shared_prefs/app_language.xml'" < /tmp/lang.xml || true

adb root > /dev/null 2>&1 || true
adb shell setprop persist.sys.timezone Africa/Cairo || true
adb emu geo fix 31.2357 30.0444 || true
adb shell am force-stop $PKG
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 > /tmp/launch-$LANG_CODE.txt 2>&1
sleep 24
adb exec-out screencap -p > "shots/rtl-$LANG_CODE-top.png"

# Down to the bottom of the page, then walk up one screen at a time until the map card's layer
# label is in the hierarchy.
i=0
while [ "$i" -lt 14 ]; do adb shell input swipe 540 1700 540 700 300 || true; sleep 1; i=$((i+1)); done
i=0
while [ "$i" -lt 12 ]; do
  adb shell input swipe 540 700 540 1600 300 || true
  sleep 2
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml > /tmp/ui-$LANG_CODE.xml 2>/dev/null || true
  if grep -Fq "$LABEL" /tmp/ui-$LANG_CODE.xml 2>/dev/null; then
    echo "map card at step $i"
    adb exec-out screencap -p > "shots/rtl-$LANG_CODE-wind.png"
    b=$(tr '>' '\n' < /tmp/ui-$LANG_CODE.xml | grep -F "text=\"$LABEL\"" | head -1 \
      | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p')
    if [ -n "$b" ]; then
      x1=$(echo "$b" | cut -d' ' -f1); y1=$(echo "$b" | cut -d' ' -f2)
      x2=$(echo "$b" | cut -d' ' -f3); y2=$(echo "$b" | cut -d' ' -f4)
      adb shell input tap $(( (x1+x2)/2 )) $(( (y1+y2)/2 )) || true
    fi
    sleep 14
    adb exec-out screencap -p > "shots/rtl-$LANG_CODE-satellite.png"
    echo "wrote shots/rtl-$LANG_CODE-satellite.png"
    break
  fi
  i=$((i+1))
done
adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
adb shell cat /sdcard/ui.xml > "shots/rtl-$LANG_CODE-ui.xml" 2>/dev/null || true
