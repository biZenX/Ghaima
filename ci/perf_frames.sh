#!/usr/bin/env bash
# A different instrument, because the cold-start harness kept wedging in its measure step.
#
# This one never runs the launch loop. It boots the app once, then reads the framework's own
# dumpsys gfxinfo framestats while it drives the page with scripted input: a scroll, a pause, a
# navigation into the sheet and back. That produces the per-frame UI-thread and draw columns, which is
# the column the fix is aimed at. The three launch marks are taken separately, with plain am start
# waits, and reported as their own measurement with their own caveat.
set -o pipefail
PKG=dev.bizenx.ghaima
APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
echo "app=${APP_APK:-none}"
[ -n "$APP_APK" ] || exit 1
mkdir -p shots

# The emulator died mid-run twice ("device offline", then every adb call blocked on "waiting for
# device" until the job timed out). Nothing here may wait on a device that is gone: every phase checks
# it first and the run ends with a clear line instead of hanging.
device_alive() {
  timeout 15 adb get-state > /dev/null 2>&1
}
require_device() { # $1 = phase
  if ! device_alive; then
    echo "EMULATOR GONE before $1: the run measured nothing"
    exit 1
  fi
}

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

# Every dump is bounded. `dumpsys gfxinfo framestats` asks the app for its ring buffer and can take
# minutes, or never return, while the page is animating continuously: that is what wedged the measure
# step three times, and it is why this call is wrapped in a timeout with the cheap counters as the
# fallback rather than being trusted to return.
frames() { # $1 = label
  if timeout 60 adb shell dumpsys gfxinfo $PKG framestats > /tmp/fs.txt 2>/dev/null; then
    python3 ci/framestats.py < /tmp/fs.txt || true
  else
    echo "framestats timed out or failed for $1; counters only"
    adb shell dumpsys gfxinfo $PKG | grep -E 'Total frames rendered|Janky frames|50th percentile|90th percentile|Number Slow UI thread' | head -6 || true
  fi
}

require_device "warm-up launch"
# One warm-up launch so the first measured frames are the page and not the splash.
adb shell am force-stop $PKG || true
sleep 2
adb shell am start -n $PKG/.ui.activities.WeatherActivity > /dev/null 2>&1 || true
sleep 14
adb exec-out screencap -p > shots/frames-ready.png
adb shell dumpsys gfxinfo $PKG | grep -E 'Total frames rendered|Janky frames' | head -3

require_device "scroll"
echo "--- scroll, 6 swipes"
adb shell dumpsys gfxinfo $PKG reset > /dev/null 2>&1 || true
for i in 1 2 3 4 5 6; do
  adb shell input swipe 540 1700 540 900 220 || true
  sleep 1
done
frames scroll
adb exec-out screencap -p > shots/frames-scrolled.png

require_device "navigation"
echo "--- open the detail sheet, then close"
adb shell dumpsys gfxinfo $PKG reset > /dev/null 2>&1 || true
adb shell input tap 540 1000 || true
sleep 6
adb shell input keyevent KEYCODE_BACK || true
sleep 4
frames navigation
adb exec-out screencap -p > shots/frames-navigation.png

require_device "idle"
echo "--- idle"
adb shell dumpsys gfxinfo $PKG reset > /dev/null 2>&1 || true
sleep 6
frames idle

# The launch marks, taken separately and labelled as their own measurement.
require_device "launch"
echo "--- launch (separate instrument: am start -W)"
for RUN in 1 2 3; do
  adb shell am force-stop $PKG || true
  sleep 3
  adb logcat -c || true
  timeout 40 adb shell am start -W -n $PKG/.ui.activities.WeatherActivity | grep -E 'TotalTime|WaitTime' || true
  sleep 10
  adb logcat -d -s GhaimaPerf:D | grep GhaimaPerf | sed 's/.*GhaimaPerf: //' || true
done
ls -l shots
