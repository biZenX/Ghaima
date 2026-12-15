#!/usr/bin/env bash
# Builds and films the study's probe widget on a real launcher: one 4x3 card, three rows, one
# mechanism each, updatePeriodMillis 0 and no wakes. Whatever moves in the recording moved inside the
# launcher process, which is the question the study is asking.
#
# The recording is only meaningful with animations enabled: battery saver off, animator duration scale
# at 1x, and the accessibility "remove animations" setting off. Otherwise every row freezes and the
# answer is a false negative, so each one is set here and printed with the result.
set -o pipefail
PKG=dev.bizenx.ghaima
APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
echo "app=${APP_APK:-none}"
[ -n "$APP_APK" ] || exit 1
mkdir -p shots

adb install -r -t "$APP_APK" > /dev/null 2>&1 || true
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION || true
adb shell setprop persist.sys.timezone Africa/Cairo || true
adb emu geo fix 31.2357 30.0444 || true
# Animations on, and battery saver out of the way.
adb shell settings put global low_power 0 || true
adb shell dumpsys deviceidle disable || true
adb shell settings put global animator_duration_scale 1 || true
adb shell settings put global transition_animation_scale 1 || true
adb shell settings put global window_animation_scale 1 || true
echo "--- animation settings"
adb shell settings get global animator_duration_scale
adb shell settings get global transition_animation_scale
adb shell settings get global window_animation_scale
adb shell settings get global low_power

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

dump() { adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true; adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || true; }
bounds_of() {
  tr '>' '\n' < /tmp/ui.xml | grep -F "text=\"$1\"" | head -1 \
    | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p'
}
tap_text() {
  local b; b=$(bounds_of "$1"); [ -n "$b" ] || return 1
  set -- $b
  adb shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )) || true
  sleep 3
}

adb shell am force-stop $PKG || true
adb shell input keyevent KEYCODE_HOME || true
sleep 4
adb shell am start -n $PKG/.ui.activities.WeatherActivity --ez pin_probe true > /dev/null 2>&1 || true
sleep 18
dump
adb exec-out screencap -p > shots/probe-pin.png
for T in "ADD TO HOME SCREEN" "Add to Home screen" "Add" "إضافة إلى الشاشة الرئيسية" "إضافة"; do
  tap_text "$T" && break
done
sleep 8
adb shell input keyevent KEYCODE_HOME || true
sleep 6
adb exec-out screencap -p > shots/probe-still.png

# The recording starts with the launcher already on screen so the first frames are the widget, not a
# transition into it.
adb shell rm -f /sdcard/ghaima-probe.mp4 || true
adb shell screenrecord --time-limit 12 --bit-rate 8000000 /sdcard/ghaima-probe.mp4 &
REC=$!
sleep 14
wait $REC || true
adb pull /sdcard/ghaima-probe.mp4 shots/ghaima-probe.mp4 || true

echo "--- sdk: $(adb shell getprop ro.build.version.sdk | tr -d '\r')"
echo "--- focus: $(adb shell dumpsys window | grep -i mCurrentFocus | tr -d '\r')"
echo "--- launcher: $(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1 | tr -d '\r')"
ls -l shots
