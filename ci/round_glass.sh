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
# 720x1280 at 2x is 360dp across, narrower than the owner's phone (1080x2400 at 420dpi is 411dp). That
# makes it the harder test for the sentence: a line that fits here fits on his screen. Resizing the
# display at runtime to his surface killed the emulator outright, every frame came back empty.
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

# A/B of the card backdrop: each frame is its own launch with the switch already set, because the
# page was coming back as the error screen when the switch was flipped on a live process.
ab_shot() {
  local global="$1" value="$2" out="$3"
  timeout 30 adb shell settings put global "$global" "$value" || true
  timeout 30 adb shell am force-stop $PKG || true
  timeout 60 adb shell am start -n $PKG/.ui.activities.WeatherActivity --es glass_style liquid_glass --es icon_style glass_vector --ez skip_onboarding true --ez demo_snapshot true > /dev/null 2>&1 || true
  sleep 16
  shot "$out"
}
ab_shot atmo_no_glass 0 shots/glass-backdrop-on.png
ab_shot atmo_no_glass 1 shots/glass-backdrop-off.png
timeout 30 adb shell settings put global atmo_no_glass 0 || true
# Isolate the sky body too: if the frame changes when it is off, that drawing is the other suspect.
ab_shot atmo_no_sky_body 1 shots/sky-body-off.png
timeout 30 adb shell settings put global atmo_no_sky_body 0 || true

# The settings screen, because the owner asked for it to be clean and a frame is how that is judged.
timeout 30 adb shell am force-stop $PKG || true
timeout 60 adb shell am start -n $PKG/.ui.activities.SettingsActivity --ez skip_onboarding true > /dev/null 2>&1 || true
sleep 12
shot shots/settings.png
timeout 30 adb shell input swipe 360 900 360 300 400 || true
sleep 2
shot shots/settings-scrolled.png
# The notification switches live below the fold; a run that only shoots the top can never show them.
for n in 1 2 3; do
  timeout 30 adb shell input swipe 360 1000 360 400 400 || true
  sleep 2
done
shot shots/settings-mid.png
for n in 1 2 3; do
  timeout 30 adb shell input swipe 360 1000 360 400 400 || true
  sleep 2
done
shot shots/settings-notifications.png
for n in 1 2 3; do
  timeout 30 adb shell input swipe 360 1000 360 400 400 || true
  sleep 2
done
shot shots/settings-bottom.png
ls -l shots

# The collapse is motion, so it is recorded: rest, part collapsed, fully collapsed, back to rest.
timeout 30 adb shell am force-stop $PKG || true
timeout 60 adb shell am start -n $PKG/.ui.activities.WeatherActivity --es glass_style liquid_glass --es icon_style glass_vector --ez skip_onboarding true --ez demo_snapshot true > /dev/null 2>&1 || true
sleep 16
timeout 30 adb shell rm -f /sdcard/collapse.mp4 || true
( timeout 60 adb shell screenrecord --time-limit 22 --bit-rate 8000000 /sdcard/collapse.mp4 ) &
REC=$!
sleep 4
timeout 30 adb shell input swipe 360 1000 360 760 600 || true
sleep 3
timeout 30 adb shell input swipe 360 1000 360 420 600 || true
sleep 4
timeout 30 adb shell input swipe 360 420 360 1100 600 || true
sleep 4
wait $REC || true
timeout 90 adb pull /sdcard/collapse.mp4 shots/collapse.mp4 || true
ls -l shots/collapse.mp4 || true

# A run that produced empty frames is a failed run, however green it looks.
empty=$(find shots -name '*.png' -size 0 | tr '\n' ' ')
if [ -n "$empty" ]; then
  echo "EMPTY FRAMES: $empty"
  exit 1
fi
echo "frames ok: $(find shots -name '*.png' | wc -l) png, $(du -sh shots | cut -f1) total"
