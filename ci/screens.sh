#!/usr/bin/env bash
# Screenshots of the real app: a small phone, a tablet, and Arabic.
#
# The emulator action runs this file in one shell, which matters because the
# variables and the helper functions have to survive between steps.
set -uo pipefail

PKG=dev.bizenx.ghaima
APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
echo "app=${APP_APK:-none}"
if [ -z "$APP_APK" ]; then echo "no debug apk"; exit 1; fi

adb install -r -t "$APP_APK" || exit 1
# The emulator's own launcher throws "isn't responding" dialogs that land on top of the app and dim
# the whole frame; they are the emulator's problem, not the app's, so they are suppressed.
adb shell settings put global hide_error_dialogs 1 || true
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION || true
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true

# The app's own settings file: skip the welcome flow, and pin a place instead of
# waiting on a device fix, which a fresh emulator does not have.
seed() {
  cat > /tmp/prefs.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarding_completed" value="true" />
    <string name="weather_location_mode">manual</string>
    <string name="weather_manual_location">30.0444|31.2357|$1</string>
    <!-- The radar card only renders when a provider is chosen; the app default is off, so the map
         was never on screen in any capture. The owner's own phone has it on. -->
    <string name="radar_provider">rainviewer</string>
</map>
XML
  adb shell "run-as $PKG mkdir -p shared_prefs" || true
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/ghaima_prefs.xml'" < /tmp/prefs.xml || true
  adb shell "run-as $PKG cat shared_prefs/ghaima_prefs.xml" || true
}

# The app keeps its own language choice, so the Android per-app locale is not what it reads.
seed_language() { # ar|en
  printf "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"language\">%s</string>\n</map>\n" "$1" > /tmp/lang.xml
  adb shell "run-as $PKG mkdir -p shared_prefs" || true
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/app_language.xml'" < /tmp/lang.xml || true
  adb shell am force-stop $PKG
}

# The device fix the app resolves by itself, with no place pinned: this is the path the owner's
# phone takes, and the pill has to end up with a real name out of it.
seed_device_location() {
  cat > /tmp/prefs-device.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarding_completed" value="true" />
    <string name="weather_location_mode">device</string>
</map>
XML
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/ghaima_prefs.xml'" < /tmp/prefs-device.xml || true
  adb shell am force-stop $PKG
}

seed "Cairo"

mkdir -p shots

# The emulator's launcher throws "isn't responding" dialogs over the app, and one of them ended up
# in a capture with the whole screen dimmed behind it. Tap Wait and let the app come back.
dismiss_anr() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || true
  if grep -qi "isn.t responding" /tmp/ui.xml 2>/dev/null; then
    echo "anr dialog on screen"
    local b x1 y1 x2 y2
    b=$(tr '>' '\n' < /tmp/ui.xml | grep -F 'text="Wait"' | head -1 \
      | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p')
    if [ -n "$b" ]; then
      x1=$(echo "$b" | cut -d' ' -f1); y1=$(echo "$b" | cut -d' ' -f2)
      x2=$(echo "$b" | cut -d' ' -f3); y2=$(echo "$b" | cut -d' ' -f4)
      adb shell input tap $(( (x1 + x2) / 2 )) $(( (y1 + y2) / 2 )) || true
      sleep 3
    fi
  fi
}

launch() {
  # A fresh emulator has no fix at all, so the app asks for a place and shows its
  # empty state. Give it Cairo and let it fetch.
  adb shell settings put secure location_mode 3 || true
  # The emulator boots in UTC; the captures should look like the phone of someone in Cairo.
  adb root > /dev/null 2>&1 || true
  adb shell setprop persist.sys.timezone Africa/Cairo || true
  # Print the clock the device actually runs on, so a capture whose status bar disagrees with the
  # app's own labels can be read for what it is instead of looking like a defect.
  echo "device zone: $(adb shell getprop persist.sys.timezone 2>/dev/null | tr -d '\r')"
  echo "device date: $(adb shell date 2>/dev/null | tr -d '\r')"
  echo "place zone: Africa/Cairo"
  adb emu geo fix 31.2357 30.0444 || true
  adb shell am force-stop $PKG
  adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 > /tmp/launch.txt 2>&1
  tail -3 /tmp/launch.txt
  sleep 22
  # The emulator's launcher sometimes throws an ANR dialog over the app. Dismiss it
  # only when Ghaima is not the resumed activity, and bring the app back if the
  # dismissal took it away, so the capture is always the app itself.
  for _ in 1 2 3; do
    resumed=$(adb shell dumpsys activity activities | grep -m1 mResumedActivity || true)
    echo "resumed: $resumed"
    case "$resumed" in
      *$PKG*) break ;;
      *)
        adb shell input keyevent KEYCODE_BACK || true
        sleep 2
        adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1 || true
        sleep 8
        ;;
    esac
  done
  dismiss_anr
}

shoot() { # name
  adb exec-out screencap -p > "shots/$1.png"
  echo "wrote shots/$1.png"
}

# The About card sits at the bottom of Settings, so scroll until its own text is on screen instead
# of guessing a number of swipes.
scroll_down() { # count
  local i=0 n="${1:-4}"
  while [ "$i" -lt "$n" ]; do adb shell input swipe 540 1700 540 700 300 || true; sleep 1; i=$((i + 1)); done
}

scroll_until_text() { # text, max swipes
  local want="$1" max="${2:-10}" i=0
  while [ "$i" -lt "$max" ]; do
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || true
    if grep -Fq "$want" /tmp/ui.xml 2>/dev/null; then echo "found: $want"; return 0; fi
    adb shell input swipe 540 1700 540 700 300 || true
    sleep 2
    i=$((i + 1))
  done
  echo "not found: $want"
  return 1
}

# Tap a settings row by its label, read from the view hierarchy, so the capture does not
# depend on where a swipe happened to leave it.
tap_text() {
  local want="$1"
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || true
  local b x1 y1 x2 y2
  b=$(tr '>' '\n' < /tmp/ui.xml | grep -F "text=\"$want\"" | head -1 \
    | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p')
  if [ -z "$b" ]; then echo "no node: $want"; return 1; fi
  x1=$(echo "$b" | cut -d' ' -f1); y1=$(echo "$b" | cut -d' ' -f2)
  x2=$(echo "$b" | cut -d' ' -f3); y2=$(echo "$b" | cut -d' ' -f4)
  echo "tap $want at $(( (x1 + x2) / 2 )),$(( (y1 + y2) / 2 ))"
  adb shell input tap $(( (x1 + x2) / 2 )) $(( (y1 + y2) / 2 )) || true
  sleep 3
}

open_settings() {
  adb shell am force-stop $PKG
  adb shell am start -n $PKG/dev.bizenx.ghaima.ui.activities.SettingsActivity > /dev/null 2>&1 || true
  sleep 8
  dismiss_anr
}

shoot_with() { # name, wm args...
  local name=$1; shift
  adb shell "$@" || true
  sleep 3
  launch
  shoot "$name"
}

launch
shoot phone

shoot_with tablet wm size 1600x2560
adb shell wm density 320 || true
# The tablet capture only reaches the chart; scroll so the daily rows and the
# detail grid are actually in the picture.
adb shell input swipe 540 1500 540 500 400 || true
sleep 4
shoot tablet-scrolled

# Back to the size the phone capture used before switching language. Two captures at different
# sizes cannot be compared column for column, which is how a one-column "shift" was read into a
# pair that had none.
# The language the owner now picks in Settings, and the place the app names by itself.
seed_device_location
adb emu geo fix 31.2357 30.0444 || true
dismiss_anr
seed_language ar
adb shell am start -n $PKG/dev.bizenx.ghaima.ui.activities.WeatherActivity > /dev/null 2>&1 || true
sleep 12
dismiss_anr
shoot home-ar-device
# A small scroll, so the header is part way through its collapse: the frost band should be growing
# with the header and still confined to it.
adb shell input swipe 540 1400 540 1100 400 || true
sleep 2
shoot home-ar-partial
adb shell input swipe 540 1400 540 800 300 || true
sleep 2
shoot home-ar-scrolled
adb shell input swipe 540 1400 540 800 300 || true
sleep 2
shoot home-ar-glow
open_settings
sleep 2
shoot settings-ar
adb shell input keyevent KEYCODE_BACK || true
sleep 2

seed_language en
adb shell am start -n $PKG/dev.bizenx.ghaima.ui.activities.WeatherActivity > /dev/null 2>&1 || true
sleep 10
dismiss_anr
shoot home-en-device
# Scrolled so a card sits over the sun's glow: that is where the backdrop blur can actually be seen.
adb shell input swipe 540 1400 540 800 300 || true
sleep 2
shoot home-en-scrolled
# One more swipe puts the hourly strip under the sun's glow, which is the only place the backdrop
# blur can actually be seen.
adb shell input swipe 540 1400 540 800 300 || true
sleep 2
shoot home-en-glow
open_settings
sleep 2
shoot settings-en
adb shell input keyevent KEYCODE_BACK || true
sleep 1

# The sky events list in Arabic: the owner called the first version machine Arabic, so the finished
# list is captured and read before it goes back to him.
seed_language ar
open_settings
adb shell input keyevent KEYCODE_BACK || true
sleep 1
adb shell am force-stop $PKG || true
seed "القاهرة"
launch
scroll_until_text "أحداث السما" 14 || true
adb shell input swipe 540 1500 540 1150 300 || true
sleep 2
shoot sky-events-ar

# The map card: the owner reported seams and brightness blocks in the satellite layer and the wind
# row sitting on top of the image. Both are captured before they go back to him.
# The map card is found by walking the page one screen at a time and dumping the view hierarchy at
# each step: anchoring on a label above it kept overshooting, and a frame nobody asserts on is not
# evidence. Every step is captured, so the card is in one of the scan frames even if the tap misses.
# The page is already at its bottom here (the sky-events block scrolled it there), so the card is
# found by walking back up, one screen at a time.
i=0
while [ "$i" -lt 10 ]; do
  adb shell input swipe 540 700 540 1600 300 || true
  sleep 2
  shoot "radar-scan-$i"
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || true
  if grep -Fq "الأقمار" /tmp/ui.xml 2>/dev/null; then
    echo "map card at scan step $i"
    shoot radar-wind-ar
    tap_text "الأقمار" || true
    sleep 10
    shoot radar-satellite-ar
    # The carousel can swallow the first tap. If the layer did not change, tap again and keep both.
    if cmp -s "shots/radar-wind-ar.png" "shots/radar-satellite-ar.png"; then
      tap_text "الأقمار" || true
      sleep 12
      shoot radar-satellite-ar
    fi
    tap_text "الأمطار" || true
    sleep 8
    shoot radar-rain-ar
    break
  fi
  i=$((i + 1))
done

# The map card in English, on the same APK. His two reference screenshots are the same app in two
# languages: one with strips across the satellite layer, one clean. If the layout direction is what
# breaks the tile placement, the two frames differ and the cause is RTL rather than the tiles.
seed_language en
seed "Cairo"
launch
i=0
while [ "$i" -lt 14 ]; do
  adb shell input swipe 540 1700 540 700 300 || true
  sleep 1
  i=$((i + 1))
done
i=0
while [ "$i" -lt 12 ]; do
  adb shell input swipe 540 700 540 1600 300 || true
  sleep 2
  shoot "radar-scan-en-$i"
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || true
  if grep -Fq "Satellite" /tmp/ui.xml 2>/dev/null; then
    echo "map card in English at scan step $i"
    shoot radar-wind-en
    tap_text "Satellite" || true
    sleep 12
    shoot radar-satellite-en
    break
  fi
  i=$((i + 1))
done
seed_language ar

# The owner's phone is short: his screenshot is 727x1600, about 360x800 dp, and the hour strip's
# labels were clipped there. Captured at that size, and again at a larger system font scale, because
# a scale the card cannot hold clips the label at the top first.
adb shell wm size 720x1600 || true
adb shell wm density 320 || true
seed_language ar
seed "القاهرة"
launch
shoot home-ar-short
adb shell settings put system font_scale 1.3 || true
adb shell am force-stop $PKG || true
launch
shoot home-ar-short-large-font
adb shell settings put system font_scale 1.0 || true
# Frame timing on the screen the owner is looking at: the platform's own numbers while the page
# scrolls with the cards and the glass on. Percentiles and jank, not an average, and the display's
# own mode list so a capped refresh rate would show up.
adb shell wm size reset || true
adb shell wm density reset || true
sleep 2
seed_language ar
seed "القاهرة"
launch
sleep 8
adb shell dumpsys gfxinfo $PKG reset > /dev/null 2>&1 || true
for i in 1 2 3 4 5 6; do
  adb shell input swipe 540 1500 540 700 200 || true
  adb shell input swipe 540 700 540 1500 200 || true
done
adb shell dumpsys gfxinfo $PKG > shots/framestats.txt 2>/dev/null || true
adb shell dumpsys display > shots/display.txt 2>/dev/null || true
python3 ci/frame_stats.py shots/framestats.txt || true
sleep 2

# The launcher label, which is the first thing the owner looks at.
adb shell input keyevent KEYCODE_HOME || true
sleep 3
shoot launcher-en
seed_language ar
sleep 2
shoot launcher-ar

adb shell wm size reset || true
adb shell wm density reset || true
sleep 2

seed_language ar
seed "القاهرة"
launch
shoot arabic

# The About card in Arabic: his two complaints were there, so it is captured in both languages.
# The About card is at the very bottom of a long page, and six swipes did not reach it, so the
# capture is taken only once the credit line itself is on screen.
open_settings
scroll_until_text "بكل" 16 || true
# The card is the last thing on the page, so the list is driven to its end before the capture: one
# small nudge left the credit line under the navigation bar.
adb shell input swipe 540 1700 540 1100 300 || true
sleep 1
adb shell input swipe 540 1700 540 1100 300 || true
sleep 2
shoot settings-about-ar

# Every unit row on "System" with the region set to Egypt: the resolved set must be metric. This
# is the path his phone takes once the rows are not overridden.
seed_system_units() {
  cat > /tmp/prefs.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarding_completed" value="true" />
    <string name="weather_location_mode">manual</string>
    <string name="weather_manual_location">30.0444|31.2357|Cairo</string>
    <string name="weather_units">system</string>
    <string name="weather_wind_unit">system</string>
    <string name="weather_pressure_unit">system</string>
    <string name="weather_distance_unit">system</string>
    <string name="weather_precipitation_unit">system</string>
</map>
XML
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/ghaima_prefs.xml'" < /tmp/prefs.xml || true
}
seed_system_units
open_settings
# The units row is opened by its own label. Two blind taps by position opened the row above it
# instead, so the position is read from the view hierarchy like every other row.
scroll_until_text "الوحدات" 12 || true
# The row is found at the bottom edge of the page, where a tap lands under the navigation bar, so
# the list is nudged up before the row is tapped.
adb shell input swipe 540 1500 540 1050 300 || true
sleep 1
tap_text "الوحدات" || true
sleep 2
shoot settings-units-ar-system
scroll_down 1
shoot settings-units-ar-system-2

# Settings with the decimal-places control set to two, so the picker is seen holding a value.
seed_decimals() {
  cat > /tmp/prefs.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarding_completed" value="true" />
    <string name="weather_location_mode">manual</string>
    <string name="weather_manual_location">30.0444|31.2357|Cairo</string>
    <int name="temperature_decimals" value="2" />
</map>
XML
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/ghaima_prefs.xml'" < /tmp/prefs.xml || true
}

seed_language en
seed_decimals
adb shell am force-stop $PKG
adb shell am start -n $PKG/dev.bizenx.ghaima.ui.activities.SettingsActivity > /dev/null 2>&1 || true

sleep 8
shoot settings-1
adb shell input swipe 540 1800 540 900 300 || true
sleep 3
shoot settings-2
tap_text "Units" || true
shoot settings-units
adb shell input swipe 540 1600 540 1000 300 || true
sleep 3
shoot settings-units-2

open_settings
scroll_until_text "Developed by" 16 || true
# The card is the last thing on the page, so the list is driven to its end before the capture: one
# small nudge left the credit line under the navigation bar.
adb shell input swipe 540 1700 540 1100 300 || true
sleep 1
adb shell input swipe 540 1700 540 1100 300 || true
sleep 2
shoot settings-about-en

# Blur detector: the same frame with the backdrop switched off and on. The switch is read live, so
# the two captures are the same moment on the same page and the only difference is the glass.
seed_language en
seed "Cairo"
adb shell settings put global atmo_no_glass 0 || true
launch
adb shell input swipe 540 1400 540 800 300 || true
sleep 4
shoot glass-on
adb shell settings put global atmo_no_glass 1 || true
sleep 3
shoot glass-off
adb shell settings put global atmo_no_glass 0 || true
sleep 2
# The reboot below clears logcat, so the backdrop log is taken here, right after the pair.
adb logcat -d -s AtmoGlass > shots/glass.txt 2>/dev/null || true
adb logcat -d -s AtmoHours > shots/hour-labels.txt 2>/dev/null || true
# The map tiles the app actually asked for: the satellite layer shows the same coast repeated once
# per column, which is what a tile level that does not match the grid would look like.
adb logcat -d -s GhaimaRadar > shots/radar-tiles.txt 2>/dev/null || true
# Every tile the map draws, with its grid position and its on-screen rect.
adb logcat -d -s GhaimaTile > shots/tiles.txt 2>/dev/null || true

# The recording is 4:04 in the afternoon, so the palette can only be compared like for like with the
# clock in the same place.
adb root > /dev/null 2>&1 || true
adb shell date 121316042026.00 || true
# The snapshot already on the device was fetched at the real time, so its hour list starts at the
# real hour and the strip looks like it skips two hours once the clock is moved back. Wiping the app
# and seeding it again makes it fetch at 16:04, which is the only way this capture is comparable.
adb shell pm clear $PKG || true
seed "Cairo"
seed_language en
sleep 2
launch
shoot home-en-1604
adb shell input swipe 540 1400 540 800 300 || true
sleep 3
shoot home-en-1604-scrolled

# The units follow the country the phone is in, and the resolver prefers the SIM and the network over
# the locale, so an emulator that reports a US network resolves imperial no matter what the locale
# says. Both are set here so the Egyptian path is the one being exercised.
adb shell settings put system system_locales ar-EG || true
adb shell setprop gsm.sim.operator.iso-country eg || true
adb shell setprop gsm.operator.iso-country eg || true
adb shell setprop persist.sys.locale ar-EG || true
adb reboot || true
adb wait-for-device || true
sleep 75
adb shell settings put global hide_error_dialogs 1 || true
# The reboot also loses the app's own language choice, so the Arabic page has to be seeded again
# before the units capture, or the card is read in English and proves nothing.
seed_language ar
seed_system_units
open_settings
scroll_until_text "الوحدات" 16 || true
adb shell input swipe 540 1500 540 1050 300 || true
sleep 1
tap_text "الوحدات" || true
sleep 2
shoot settings-units-ar-eg
adb logcat -d -s AtmoUnits > shots/units-country.txt 2>/dev/null || true

adb shell wm size reset || true
adb shell wm density reset || true
adb logcat -d -b crash > shots/crash.txt 2>/dev/null || true
adb logcat -d | grep -A 40 "FATAL EXCEPTION" > shots/fatal.txt 2>/dev/null || true
tail -40 shots/crash.txt || true
ls -l shots
