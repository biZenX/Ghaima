#!/usr/bin/env bash
# Photographs the three card looks and one icon pack, so the review is a picture and not a compile log.
set -o pipefail
PKG=dev.bizenx.ghaima
APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
echo "app=${APP_APK:-none}"
[ -n "$APP_APK" ] || exit 1
mkdir -p shots
adb install -r -t "$APP_APK" > /dev/null 2>&1 || true
adb shell settings put global animator_duration_scale 1 || true
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
adb shell am force-stop $PKG || true
adb shell am start -n $PKG/.ui.activities.WeatherActivity --ez glass_gallery true > /dev/null 2>&1 || true
sleep 12
adb logcat -d -s AndroidRuntime:E GhaimaGlassRain:V | tail -20 > shots/glass-logcat.txt || true
adb exec-out screencap -p > shots/glass-gallery.png
# A still cannot show rain, so the card is recorded too: eight seconds of the page with RAIN_GLASS
# on screen, pulled beside the frames.
adb shell rm -f /sdcard/glass-rain.mp4 || true
adb shell screenrecord --time-limit 8 --bit-rate 8000000 /sdcard/glass-rain.mp4 || true
adb pull /sdcard/glass-rain.mp4 shots/glass-rain.mp4 || true
adb shell input swipe 540 1800 540 700 400 || true
sleep 3
adb exec-out screencap -p > shots/glass-gallery-scrolled.png
# The icon packs sit further down the gallery than one swipe reaches.
adb shell input swipe 540 1800 540 700 400 || true
sleep 2
adb shell input swipe 540 1800 540 700 400 || true
sleep 3
adb exec-out screencap -p > shots/glass-gallery-icons.png
ls -l shots
