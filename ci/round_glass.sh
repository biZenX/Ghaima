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
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION || true
# A fresh emulator has no fix, and without one the page is the "cannot find location" screen
# instead of the card. Cairo, then give the provider a moment to settle.
adb shell settings put secure location_mode 3 || true
adb emu geo fix 31.2357 30.0444 > /dev/null 2>&1 || true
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

# The real page, once per card style, with the glass_vector pack at the size the card really is.
# The gallery is a row of specimens; this is the thing the user will actually see.
for style in liquid_glass rain_glass dot_matrix_oled; do
  adb shell am force-stop $PKG || true
  adb shell am start -n $PKG/.ui.activities.WeatherActivity --es glass_style "$style" --es icon_style glass_vector --ez skip_onboarding true --ez demo_snapshot true > /dev/null 2>&1 || true
  sleep 18
  adb exec-out screencap -p > "shots/real-$style.png"
done
adb logcat -d -s AndroidRuntime:E | tail -20 > shots/real-logcat.txt || true
ls -l shots
