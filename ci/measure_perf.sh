#!/usr/bin/env bash
# Numbers for the launch, not an opinion about it. Three cold starts with the app killed each time,
# and the app's own marks (GhaimaPerf) for the steps between process start and the map arriving.
set -o pipefail
PKG=dev.bizenx.ghaima
APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
echo "app=${APP_APK:-none}"
[ -n "$APP_APK" ] || exit 1
adb install -r -t "$APP_APK" > /dev/null 2>&1 || true
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION || true
adb shell setprop persist.sys.timezone Africa/Cairo || true
adb emu geo fix 31.2357 30.0444 || true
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
mkdir -p shots
for RUN in 1 2 3; do
  adb shell am force-stop $PKG || true
  sleep 3
  adb logcat -c || true
  echo "--- cold start $RUN"
  adb shell am start -W -n $PKG/.ui.activities.WeatherActivity | grep -E 'TotalTime|WaitTime|LaunchState'
  sleep 12
  adb logcat -d -s GhaimaPerf:D | grep GhaimaPerf | sed 's/.*GhaimaPerf: //'
  adb exec-out screencap -p > "shots/perf-$RUN.png"
done
