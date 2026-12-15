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
measure_three() { # $1 = label used in the frame names
for RUN in 1 2; do
  adb shell am force-stop $PKG || true
  sleep 3
  adb logcat -c || true
  adb shell dumpsys gfxinfo $PKG reset > /dev/null 2>&1 || true
  echo "--- cold start $RUN"
  adb shell am start -W -n $PKG/.ui.activities.WeatherActivity | grep -E 'TotalTime|WaitTime|LaunchState'
  sleep 12
  MARKS=$(adb logcat -d -s GhaimaPerf:D | grep GhaimaPerf | sed 's/.*GhaimaPerf: //')
  echo "$MARKS"
  # A run where the weather never arrived measured the empty screen, not the app: the provider
  # refuses the shared runner's address often enough that this has to be said out loud rather
  # than producing a table that looks like a result.
  if ! grep -q 'weather-visible' <<<"$MARKS"; then
    echo "::warning::the weather never loaded in run $RUN: these frame numbers describe the empty screen"
    echo "EMPTY-SCREEN RUN $RUN"
  fi
  # Frame drops during the launch window, from the framework's own counters.
  echo "--- jank $RUN"
  adb shell dumpsys gfxinfo $PKG | grep -E 'Total frames rendered|Janky frames|50th percentile|90th percentile|99th percentile|Number Missed Vsync|Number Slow UI thread|Number Slow bitmap uploads|Number Slow issue draw commands|Number Slow frame' | head -12
  echo "--- framestats $RUN"
  adb shell dumpsys gfxinfo $PKG framestats | python3 ci/framestats.py || true
  echo "--- choreographer $RUN"
  adb logcat -d -s Choreographer:I | grep -c 'Skipped' || true
  adb logcat -d -s Choreographer:I | grep 'Skipped' | tail -5
  adb exec-out screencap -p > "shots/perf-$1-$RUN.png"
done
}

# Four phases, two cold starts each, and the column that matters is the UI thread's own traverse time
# from framestats. Frame time mixes UI work, the wait for a buffer and the renderer, so a change in one
# can hide inside the other; this column does not.
adb shell settings put global atmo_no_glass 0 || true
adb shell settings put global atmo_no_sky_body 0 || true
measure_three baseline

adb shell settings put global atmo_no_glass 1 || true
measure_three no-glass

adb shell settings put global atmo_no_glass 0 || true
adb shell settings put global atmo_no_sky_body 1 || true
measure_three no-sky

adb shell settings put global atmo_no_glass 1 || true
measure_three no-glass-no-sky

adb shell settings put global atmo_no_glass 0 || true
adb shell settings put global atmo_no_sky_body 0 || true

# What the frame's own traverse is made of, by name: the section timers the page carries in a debug
# build. Read the biggest measure/draw lines; they are the parts to attack, not a guess about them.
echo "--- sections"
adb shell am force-stop $PKG || true
sleep 3
adb logcat -c || true
adb shell am start -W -n $PKG/.ui.activities.WeatherActivity | grep -E 'TotalTime' || true
sleep 12
adb shell input swipe 540 1600 540 900 300 || true
sleep 12
# Every dump, not the last two: the heavy frames are the first ones after the page gets its data,
# and the later dumps are quiet ones that would hide them.
adb logcat -d -s GhaimaSections:D | grep GhaimaSections | sed 's/.*GhaimaSections: //' | head -80 || echo "no section lines"
