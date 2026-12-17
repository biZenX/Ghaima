#!/usr/bin/env bash
# The idle page, measured: how often the page's own measure runs while nothing is happening, and
# what the UI thread spends per frame. Same device, same build type, same instrument both times.
#
# Every run also leaves the proof of what was measured: the focused window and a screenshot taken
# inside the window. An empty measurement and an idle page look identical in numbers alone.
set -o pipefail
PKG=dev.bizenx.ghaima
APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
echo "app=${APP_APK:-none}"
[ -n "$APP_APK" ] || exit 1
mkdir -p shots

# A sleeping screen draws nothing.
timeout 30 adb shell svc power stayon true || true
timeout 30 adb shell input keyevent KEYCODE_WAKEUP || true
timeout 30 adb shell wm dismiss-keyguard || true
timeout 30 adb shell am force-stop $PKG || true
timeout 120 adb install -r -t "$APP_APK" > /dev/null 2>&1 || true
timeout 30 adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
timeout 30 adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION || true

echo "--- launch"
timeout 60 adb shell am start -n $PKG/.ui.activities.WeatherActivity --es glass_style liquid_glass \
  --es icon_style glass_vector --ez skip_onboarding true --ez demo_snapshot true 2>&1 | tail -3
sleep 25
echo "--- focus: $(timeout 30 adb shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus)"

# Nothing is touched from here on: this is the idle cost of the animations alone.
timeout 30 adb logcat -c || true
timeout 30 adb shell dumpsys gfxinfo $PKG reset > /dev/null 2>&1 || true
echo "--- idle window: 15 s, no input"
sleep 15
timeout 60 adb exec-out screencap -p > shots/perf-idle-screen.png || true
timeout 60 adb shell dumpsys gfxinfo $PKG framestats > shots/perf-idle-framestats.txt || true
timeout 60 adb logcat -d > shots/perf-idle-logcat.txt || true

echo "--- section timers"
grep -h 'GhaimaSections' shots/perf-idle-logcat.txt | sed 's/.*GhaimaSections: //' | tail -20
if ! grep -q 'GhaimaSections' shots/perf-idle-logcat.txt; then
  echo "NO SECTION TIMERS: the page never drew fifteen frames in the window"
fi
python3 ci/framestats.py < shots/perf-idle-framestats.txt | tee shots/perf-idle.txt
