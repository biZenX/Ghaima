#!/usr/bin/env bash
# Screenshots of the real app: a small phone, a tablet, and Arabic.
#
# Runs inside the emulator action, which executes the script one line at a time
# in separate shells, so everything lives here and runs as one shell.
set -euo pipefail

PKG=dev.bizenx.ghaima
APP_APK=$(find app/build/outputs/apk -name '*debug.apk' ! -name '*androidTest*' | head -1)
echo "app=${APP_APK:-none}"
test -n "$APP_APK"

adb install -r -t "$APP_APK"
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION || true
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true

# Skip the welcome flow so the capture is the weather screen, not onboarding.
cat > /tmp/prefs.xml <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarding_completed" value="true" />
</map>
XML
adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs'"
adb shell "run-as $PKG sh -c 'cat > shared_prefs/overcast_prefs.xml'" < /tmp/prefs.xml

mkdir -p shots

shoot() { # name, width, height, density
  adb shell wm size "${2}x${3}"
  adb shell wm density "$4"
  adb shell am force-stop $PKG
  adb shell am start -W -n $PKG/.ui.activities.WeatherActivity > /dev/null
  sleep 14
  adb exec-out screencap -p > "shots/$1.png"
  echo "wrote shots/$1.png"
}

shoot phone 720 1280 320
shoot tablet 1600 2560 320

adb shell cmd locale set-app-locales $PKG --locales ar-EG || true
shoot arabic 1080 2400 420

adb shell wm size reset || true
adb shell wm density reset || true
ls -l shots
