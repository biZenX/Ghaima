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

CONDITION="${1:-clear}"
echo "--- launch, demo_condition=$CONDITION"
timeout 60 adb shell am start -n $PKG/.ui.activities.WeatherActivity --es glass_style liquid_glass \
  --es icon_style glass_vector --ez skip_onboarding true --ez demo_snapshot true \
  --es demo_condition "$CONDITION" 2>&1 | tail -3
sleep 25
echo "--- focus: $(timeout 30 adb shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus)"

# The measurement window scrolls, because that is the case the owner reported and because the
# particles only run while the page is moving. A still page on this emulator lets the effect quality
# downgrade itself to nothing, and an idle window then measures a page that is not animating at all.
timeout 30 adb logcat -c || true
timeout 30 adb shell dumpsys gfxinfo $PKG reset > /dev/null 2>&1 || true
echo "--- scroll window: 15 s of continuous dragging"
(
  for i in $(seq 1 12); do
    timeout 30 adb shell input swipe 360 1000 360 450 450 > /dev/null 2>&1 || true
    timeout 30 adb shell input swipe 360 450 360 1000 450 > /dev/null 2>&1 || true
  done
) &
SCROLL=$!
sleep 15
kill $SCROLL 2>/dev/null || true
timeout 60 adb exec-out screencap -p > shots/perf-$CONDITION-screen.png || true
timeout 60 adb shell dumpsys gfxinfo $PKG framestats > shots/perf-$CONDITION-framestats.txt || true
timeout 60 adb logcat -d > shots/perf-$CONDITION-logcat.txt || true

echo "--- section timers"
grep -h 'GhaimaSections' shots/perf-$CONDITION-logcat.txt | sed 's/.*GhaimaSections: //' | tail -20
if ! grep -q 'GhaimaSections' shots/perf-$CONDITION-logcat.txt; then
  echo "NO SECTION TIMERS: the page never drew fifteen frames in the window"
fi
python3 ci/framestats.py < shots/perf-$CONDITION-framestats.txt | tee shots/perf-$CONDITION.txt
