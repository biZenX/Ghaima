#!/usr/bin/env bash
# Captures the states the map round never covered: what the screen shows while it is still loading and
# what it shows when the network is gone. Both are induced, not simulated: the network is turned off
# under the app and the frame is taken from the window.
set -o pipefail
PKG=dev.bizenx.ghaima
APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
echo "app=${APP_APK:-none}"
[ -n "$APP_APK" ] || exit 1
mkdir -p shots
adb install -r -t "$APP_APK" > /dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 || true
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION || true
adb shell setprop persist.sys.timezone Africa/Cairo || true

seed_prefs() {
  cat > /tmp/prefs.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarding_completed" value="true" />
    <string name="weather_location_mode">manual</string>
    <string name="weather_manual_location">30.0444|31.2357|Cairo</string>
    <string name="radar_provider">rainviewer</string>
</map>
XML
  adb shell "run-as $PKG mkdir -p shared_prefs" || true
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/ghaima_prefs.xml'" < /tmp/prefs.xml || true
}
seed_lang() {
  printf "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"language\">%s</string>\n</map>\n" "$1" > /tmp/lang.xml
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/app_language.xml'" < /tmp/lang.xml || true
}
shoot() { adb exec-out screencap -p > "shots/$1.png"; echo "wrote shots/$1.png"; }
launch() {
  adb shell am force-stop $PKG || true
  adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1 || true
}

for LANG in ar en; do
  # Cleared first: with a warm cache the second language drew a full weather screen instead of the
  # error state, which is a frame of the wrong thing.
  adb shell pm clear $PKG > /dev/null 2>&1 || true
  seed_prefs; seed_lang "$LANG"

  # Loading: photographed a moment after the launch, before any forecast can have arrived.
  adb shell svc wifi disable || true
  adb shell svc data disable || true
  sleep 3
  launch
  sleep 2
  shoot "state-splash-$LANG"
  # Past the splash and before any forecast can have arrived: the content's own loading state.
  sleep 5
  shoot "state-loading-$LANG"
  # Error: the same launch, long enough for the fetch to fail and for the screen to say so.
  sleep 25
  shoot "state-error-$LANG"

  # Recovery: the network back, the same screen, to show the state is a state and not a dead end.
  adb shell svc wifi enable || true
  adb shell svc data enable || true
  sleep 6
  launch
  sleep 30
  shoot "state-recovered-$LANG"
done
