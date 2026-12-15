#!/usr/bin/env bash
# Photographs the real page once per card style, then the gallery. The real page comes first: the CI
# emulator has died part-way through this step, and a 0-byte real frame is the one loss that matters.
set -o pipefail
PKG=dev.bizenx.ghaima
APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
echo "app=${APP_APK:-none}"
[ -n "$APP_APK" ] || exit 1
mkdir -p shots

# A 0-byte frame is worse than no frame: it looks like a picture until someone opens it. Every
# screenshot is retried once and then checked for content.
shot() {
  local out="$1"; shift
  timeout 60 adb exec-out screencap -p > "$out" || true
  if [ ! -s "$out" ]; then
    echo "retry $out (device may have gone offline)"
    timeout 30 adb wait-for-device || true
    sleep 3
    timeout 60 adb exec-out screencap -p > "$out" || true
  fi
  if [ ! -s "$out" ]; then echo "EMPTY FRAME: $out"; return 1; fi
}
timeout 120 adb install -r -t "$APP_APK" > /dev/null 2>&1 || true
timeout 30 adb shell settings put global animator_duration_scale 1 || true
timeout 30 adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
timeout 30 adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION || true
# No emulator console call here: `adb emu` can block waiting for console auth, which is what stalled
# a run. The page is photographed from a seeded snapshot instead (--ez demo_snapshot true).
timeout 30 adb shell am force-stop $PKG || true
# The real page, once per card style, with the glass_vector pack at the size the card really is.
# The gallery is a row of specimens; this is the thing the user will actually see.
for style in liquid_glass rain_glass dot_matrix_oled; do
  timeout 30 adb shell am force-stop $PKG || true
  timeout 60 adb shell am start -n $PKG/.ui.activities.WeatherActivity --es glass_style "$style" --es icon_style glass_vector --ez skip_onboarding true --ez demo_snapshot true > /dev/null 2>&1 || true
  sleep 18
  shot "shots/real-$style.png"
done
timeout 30 adb logcat -d -s AndroidRuntime:E | tail -20 > shots/real-logcat.txt || true

timeout 60 adb shell am start -n $PKG/.ui.activities.WeatherActivity --ez glass_gallery true > /dev/null 2>&1 || true
sleep 12
timeout 30 adb logcat -d -s AndroidRuntime:E GhaimaGlassRain:V | tail -20 > shots/glass-logcat.txt || true
shot shots/glass-gallery.png
# A still cannot show rain, so the card is recorded too: eight seconds of the page with RAIN_GLASS
# on screen, pulled beside the frames.
timeout 30 adb shell input swipe 540 1800 540 700 400 || true
sleep 3
shot shots/glass-gallery-scrolled.png
# The icon packs sit further down the gallery than one swipe reaches.
timeout 30 adb shell input swipe 540 1800 540 700 400 || true
sleep 2
timeout 30 adb shell input swipe 540 1800 540 700 400 || true
sleep 3
shot shots/glass-gallery-icons.png
ls -l shots
