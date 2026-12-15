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
  -e class dev.bizenx.ghaima.HeaderIsolationRenderTest,dev.bizenx.ghaima.IconPackRenderTest,dev.bizenx.ghaima.ArabicFontRenderTest,dev.bizenx.ghaima.WidgetTextRenderTest,dev.bizenx.ghaima.HourStripLabelRenderTest \
  dev.bizenx.ghaima.test/androidx.test.runner.AndroidJUnitRunner > /tmp/instrument.txt 2>&1 || true
grep -E "Tests run|FAILURES|INSTRUMENTATION_CODE" /tmp/instrument.txt | tail -4 || true
if ! grep -q "OK (" /tmp/instrument.txt; then
  echo "--- last lines of the instrumentation output"
  tail -30 /tmp/instrument.txt || true
fi

# The overlay cost runs on its own, so a crash in it cannot take the render tests with it, and its
# number is printed where it can be read without digging.
adb shell am instrument -w -r -e class dev.bizenx.ghaima.GridImageCostTest \
  dev.bizenx.ghaima.test/androidx.test.runner.AndroidJUnitRunner > /tmp/gridcost.txt 2>&1 || true
grep -E "GhaimaGridCost|ghaima_grid_cost|Tests run|FAILURES" /tmp/gridcost.txt | tail -6 || true
grep -q "GhaimaGridCost" /tmp/gridcost.txt || tail -15 /tmp/gridcost.txt || true
if grep -q "FAILURES!!!" /tmp/instrument.txt; then
  echo "::error::instrumentation reported failures"
  sed -n '/There w/,/FAILURES/p' /tmp/instrument.txt
  exit 1
fi

# The map capture runs once per language, each as its own instrumentation call: the app is
# restarted between them so the language pref is read at startup and the activity launch is a cold
# one. A second launch inside a running app never goes idle, because the map repaints continuously.
mkdir -p render-out
for LANG in ar en; do
  printf "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"language\">%s</string>\n</map>\n" "$LANG" > /tmp/lang.xml
  adb shell "run-as dev.bizenx.ghaima sh -c 'cat > shared_prefs/app_language.xml'" < /tmp/lang.xml || true
  adb shell am force-stop dev.bizenx.ghaima || true
  sleep 3
  if [ "$LANG" = ar ]; then CLS=dev.bizenx.ghaima.MapCaptureTest#arabicFrames; else CLS=dev.bizenx.ghaima.MapCaptureTest#englishFrames; fi
  adb shell am instrument -w -r -e class "$CLS" \
    dev.bizenx.ghaima.test/androidx.test.runner.AndroidJUnitRunner > "/tmp/map-$LANG.txt" 2>&1 || true
  grep -E "Tests run|FAILURES|INSTRUMENTATION_CODE" "/tmp/map-$LANG.txt" | tail -3
  # The widget is drawn through a real AppWidgetHost: the launcher's own gesture handling could not be
  # driven, but the RemoteViews path is what decides whether Arabic reaches the widget in Plex.
  adb shell am instrument -w -r -e class dev.bizenx.ghaima.WidgetHostRenderTest \
    dev.bizenx.ghaima.test/androidx.test.runner.AndroidJUnitRunner > "/tmp/widget-$LANG.txt" 2>&1 || true
  grep -E "Tests run|FAILURES|GhaimaWidgetHost" "/tmp/widget-$LANG.txt" | tail -10
  if grep -q "FAILURES!!!" "/tmp/widget-$LANG.txt"; then
    sed -n '/There w/,/FAILURES/p' "/tmp/widget-$LANG.txt" | head -12
  fi
  adb exec-out run-as dev.bizenx.ghaima cat files/capture/widget_host.png > "render-out/widget-host-$LANG.png" 2>/dev/null || true
  if grep -q "FAILURES!!!" "/tmp/map-$LANG.txt"; then
    # A capture that failed and still let the job pass is how a round reports "no differences"
    # without having looked at anything. It is an error here, not a warning.
    echo "::error::map capture reported failures in $LANG"
    sed -n '/There w/,/FAILURES/p' "/tmp/map-$LANG.txt" | head -20
    FAILED=1
  fi
done
for LANG in ar en; do
  test -s "/tmp/map-$LANG.txt" || { echo "::error::no instrumentation output for $LANG"; FAILED=1; }
done
[ "${FAILED:-0}" = 1 ] && exit 1
adb logcat -d -s GhaimaGridRect:D GhaimaTile:D > /tmp/logcat-map.txt 2>/dev/null || true
mkdir -p render-out
cp /tmp/logcat-map.txt render-out/logcat-map.txt || true
adb shell run-as dev.bizenx.ghaima ls -l files
for f in hero_reading_semantics.png hero_degree_on.png hero_degree_off.png iconDark.png iconLight.png arabic_plex.png arabic_fallback.png app_text_arabic.png app_text_single_family.png app_text_device_face.png widget_text_arabic.png widget_text_english.png latin_google_sans.png latin_fallback.png hour_label_ar.png; do
  adb exec-out run-as dev.bizenx.ghaima cat "files/$f" > "render-out/$f"
done
for f in $(adb shell run-as dev.bizenx.ghaima ls files/capture 2>/dev/null | tr -d '\r'); do
  adb exec-out run-as dev.bizenx.ghaima cat "files/capture/$f" > "render-out/$f" || true
done
ls -l render-out/map-*.png 2>/dev/null || echo "::warning::no map frames were written"
# The round's numbered list, in the run's own log, when the runner has the two libraries it needs.
if python3 -c "import numpy, PIL" 2>/dev/null; then
  python3 ci/compare.py render-out || echo "::warning::compare.py reported differences"
else
  echo "compare.py needs numpy and pillow; run it where they are installed"
fi
ls -l render-out
test -s render-out/hero_degree_on.png
test -s render-out/hero_degree_off.png
