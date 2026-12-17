#!/usr/bin/env bash
# The idle page, measured: how often the page's own measure runs while nothing is happening, and
# what the UI thread spends per frame. Run on the same device and the same build type as the number
# it is compared against, and print the instrument's own names so the two runs are comparable.
set -o pipefail
PKG=dev.bizenx.ghaima
APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
echo "app=${APP_APK:-none}"
[ -n "$APP_APK" ] || exit 1
mkdir -p shots

# The screen must be awake and unlocked: a sleeping device draws nothing, and an empty measurement
# reads as "the page is already idle" when it means "the page was not running".
timeout 30 adb shell svc power stayon true || true
timeout 30 adb shell input keyevent KEYCODE_WAKEUP || true
timeout 30 adb shell wm dismiss-keyguard || true
timeout 30 adb shell am force-stop $PKG || true
timeout 120 adb install -r -t "$APP_APK" > /dev/null 2>&1 || true
timeout 30 adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
timeout 30 adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION || true
# The same seeded page the frames come from, so the measurement is of the real screen with its
# animations running and nothing else to do.
timeout 60 adb shell am start -n $PKG/.ui.activities.WeatherActivity --es glass_style liquid_glass \
  --es icon_style glass_vector --ez skip_onboarding true --ez demo_snapshot true > /dev/null 2>&1 || true
sleep 20
if ! timeout 30 adb logcat -d -s GhaimaPerf:D | grep -q weather-visible; then
  echo "NO WEATHER: the page never showed, so this window measures nothing"
fi

# Nothing is touched from here on: this is the idle cost of the animations alone.
timeout 30 adb logcat -c || true
timeout 30 adb shell dumpsys gfxinfo $PKG reset > /dev/null 2>&1 || true
echo "--- idle window: 15 s, no input"
sleep 15
timeout 30 adb logcat -d -s GhaimaSections:D > shots/perf-idle-sections.txt || true
timeout 60 adb shell dumpsys gfxinfo $PKG framestats > shots/perf-idle-framestats.txt || true

grep -h 'GhaimaSections' shots/perf-idle-sections.txt | sed 's/.*GhaimaSections: //' | tail -20
python3 ci/framestats.py < shots/perf-idle-framestats.txt | tee shots/perf-idle.txt
