#!/usr/bin/env bash
# Runs the header render test on a booted emulator and pulls the screenshot out.
#
# The emulator action executes the script line by line, each in its own shell, so
# variables do not survive from one line to the next. Keeping the whole flow in
# this file means it runs as one shell and the variables hold.
set -euo pipefail

APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
TEST_APK=$(find app/build/outputs/apk -name '*androidTest*.apk' | head -1)
echo "app=${APP_APK:-none} test=${TEST_APK:-none}"
test -n "$APP_APK"
test -n "$TEST_APK"

adb install -r -t "$APP_APK"
adb install -r -t "$TEST_APK"
adb shell pm list packages | grep bizenx

# The map capture launches the app itself, so the screen it needs has to be reachable: prefs are
# seeded the same way the round scripts do it, and the card is only composed once the app has a place.
adb shell "run-as dev.bizenx.ghaima mkdir -p shared_prefs" || true
cat > /tmp/prefs.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarding_completed" value="true" />
    <string name="weather_location_mode">manual</string>
    <string name="weather_manual_location">30.0444|31.2357|Cairo</string>
    <string name="radar_provider">rainviewer</string>
</map>
XML
adb shell "run-as dev.bizenx.ghaima sh -c 'cat > shared_prefs/ghaima_prefs.xml'" < /tmp/prefs.xml || true

# am instrument with -r exits 0 even when tests fail, so the output is what decides: a red run
# that reports success is worse than no run at all.
adb shell am instrument -w -r \
  -e class dev.bizenx.ghaima.HeaderIsolationRenderTest,dev.bizenx.ghaima.IconPackRenderTest,dev.bizenx.ghaima.ArabicFontRenderTest,dev.bizenx.ghaima.WidgetTextRenderTest,dev.bizenx.ghaima.HourStripLabelRenderTest,dev.bizenx.ghaima.MapCaptureTest \
  dev.bizenx.ghaima.test/androidx.test.runner.AndroidJUnitRunner > /tmp/instrument.txt 2>&1 || true
grep -E "Tests run|FAILURES|INSTRUMENTATION_CODE" /tmp/instrument.txt | tail -4
if grep -q "FAILURES!!!" /tmp/instrument.txt; then
  echo "::error::instrumentation reported failures"
  sed -n '/There w/,/FAILURES/p' /tmp/instrument.txt
  exit 1
fi

mkdir -p render-out
adb shell run-as dev.bizenx.ghaima ls -l files
for f in hero_reading_semantics.png hero_degree_on.png hero_degree_off.png iconDark.png iconLight.png arabic_plex.png arabic_fallback.png app_text_arabic.png app_text_single_family.png app_text_device_face.png widget_text_arabic.png widget_text_english.png latin_google_sans.png latin_fallback.png hour_label_ar.png; do
  adb exec-out run-as dev.bizenx.ghaima cat "files/$f" > "render-out/$f"
done
for f in $(adb shell run-as dev.bizenx.ghaima ls files/capture 2>/dev/null | tr -d '\r'); do
  adb exec-out run-as dev.bizenx.ghaima cat "files/capture/$f" > "render-out/$f" || true
done
ls -l render-out/map-*.png 2>/dev/null || echo "::warning::no map frames were written"
ls -l render-out
test -s render-out/hero_degree_on.png
test -s render-out/hero_degree_off.png
