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

adb shell am instrument -w -r \
  -e class dev.bizenx.ghaima.HeaderIsolationRenderTest,dev.bizenx.ghaima.IconPackRenderTest,dev.bizenx.ghaima.ArabicFontRenderTest,dev.bizenx.ghaima.HourStripLabelRenderTest \
  dev.bizenx.ghaima.test/androidx.test.runner.AndroidJUnitRunner

mkdir -p render-out
adb shell run-as dev.bizenx.ghaima ls -l files
for f in hero_reading_semantics.png hero_degree_on.png hero_degree_off.png iconDark.png iconLight.png arabic_plex.png arabic_fallback.png latin_google_sans.png latin_fallback.png hour_label_ar.png; do
  adb exec-out run-as dev.bizenx.ghaima cat "files/$f" > "render-out/$f"
done
ls -l render-out
test -s render-out/hero_degree_on.png
test -s render-out/hero_degree_off.png
