#!/usr/bin/env bash
# Puts the app's widgets on the launcher for real and photographs them. Glance draws through
# RemoteViews, so nothing in the app's own text path is proof for a widget; the only honest check is a
# frame of the widget sitting on the home screen.
#
# The launcher is driven by what its own view hierarchy says, not by remembered coordinates: each step
# dumps the hierarchy, looks for the node it needs, and reports what it found when it does not.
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

seed() {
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
dump() { adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true; adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || true; }
bounds_of() {
  tr '>' '\n' < /tmp/ui.xml | grep -F "text=\"$1\"" | head -1 \
    | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p'
}
tap_text() {
  local b; b=$(bounds_of "$1"); [ -n "$b" ] || return 1
  set -- $b
  echo "tap \"$5\" at $(( ($1+$3)/2 )),$(( ($2+$4)/2 ))"
  adb shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )) || true
  sleep 3
}
# The widget picker lists the app by its label; the label differs with the app language.
tap_app_in_picker() {
  for T in "jawwi" "جوي"; do tap_text "$T" && return 0; done
  # Not on screen: scroll the picker and look again.
  for i in 1 2 3; do
    adb shell input swipe 540 1500 540 800 300 || true
    sleep 2
    dump
    for T in "jawwi" "جوي"; do tap_text "$T" && return 0; done
  done
  return 1
}
# The previews are the largest square-ish nodes in the picker.
# A widget preview is a card, not the window: the full-screen containers have to be excluded or the
# long press lands on the picker's background and nothing is ever dragged onto the home screen.
biggest_preview() {
  tr '>' '\n' < /tmp/ui.xml \
    | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p' \
    | awk '{ w=$3-$1; h=$4-$2
             if (w >= 1070 || h >= 2350) next
             if (w>300 && h>200 && w*h>best) { best=w*h; line=$0 } } END { print line }'
}

for LANG in ar en; do
  seed; seed_lang "$LANG"
  adb shell am force-stop $PKG || true
  adb shell input keyevent KEYCODE_HOME || true
  sleep 5
  placed=0
  # The launcher's own pin API first: the app asks for the widget, the launcher puts up its own
  # confirmation, and that button can be tapped. It is the flow the platform provides for this.
  # Warming the app once first, on purpose: it registers its language with the system at start up,
  # and on a fresh install that registration is a configuration change which restarts the process.
  # Doing it before the pin keeps that restart away from the pin dialog's preview, which otherwise
  # dies with the process and shows up as a blank preview.
  adb shell am force-stop $PKG || true
  adb shell am start -n $PKG/.ui.activities.WeatherActivity > /dev/null 2>&1 || true
  sleep 10
  adb shell am force-stop $PKG || true
  sleep 2
  adb shell am start -n $PKG/.ui.activities.WeatherActivity --ez pin_widget true > /dev/null 2>&1 || true
  # Long enough for the preview to arrive: the app registers its language with the system at start
  # up, which costs a configuration change before the pin dialog's preview is drawn.
  sleep 18
  # Did the app tell the system its language? The launcher reads the widget's label and description
  # from our package in the launcher's own configuration, so this is the record that decides whether
  # those two strings can come out Arabic at all.
  echo "--- probe prefs: $(adb shell "run-as $PKG cat shared_prefs/widget_probe.xml" 2>&1 | tr -d '\r' | tr '\n' ' ')"
  adb logcat -d -s GhaimaWidgetPreview:D | tail -4 || true
  echo "--- app locales for $PKG: $(adb shell cmd locale get-app-locales $PKG 2>&1 | tr -d '\r')"
  adb logcat -d -s AndroidRuntime:E | tail -12 || true
  adb logcat -d | grep -iE 'glance|RemoteViews|AppWidget.*(fail|error)|WidgetPreview' | tail -12 || true
  dump
  shoot "pin-dialog-$LANG"
  sleep 6
  shoot "pin-dialog-late-$LANG"
  # The pin dialog's own wording, in caps as the platform writes it, and its Arabic equivalent; the
  # shorter forms are there because the launcher's wording moves between versions.
  for T in "ADD TO HOME SCREEN" "Add to Home screen" "Add" "إضافة إلى الشاشة الرئيسية" "إضافة"; do
    tap_text "$T" && break
  done
  sleep 6
  adb shell input keyevent KEYCODE_HOME || true
  sleep 4
  shoot "home-pinned-$LANG"
  for attempt in 1 2; do
    echo "--- $LANG attempt $attempt"
    # Long press an empty part of the home screen to open the launcher's menu.
    adb shell input swipe 540 1500 540 1500 1200 || true
    sleep 3
    dump
    shoot "widget-menu-$LANG-$attempt"
    if ! tap_text "Widgets" && ! tap_text "الويدجات"; then
      echo "no widget entry in the launcher menu"
      adb shell input keyevent KEYCODE_BACK || true
      sleep 2
      continue
    fi
    sleep 3
    dump
    if ! tap_app_in_picker; then
      echo "app not found in the widget picker"
      adb shell input keyevent KEYCODE_BACK || true
      sleep 2
      continue
    fi
    sleep 4
    dump
    shoot "widget-picker-$LANG-$attempt"
    LINE=$(biggest_preview)
    if [ -z "$LINE" ]; then
      echo "no widget preview on screen"
      adb shell input keyevent KEYCODE_BACK || true
      sleep 2
      continue
    fi
    set -- $LINE
    X=$(( ($1+$3)/2 )); Y=$(( ($2+$4)/2 ))
    echo "preview at $X,$Y bounds $LINE"
    # One continuous gesture, not a long press followed by a separate swipe: the launcher only drags
    # while the finger stays down from the press through the move to the release. draganddrop does the
    # hold but the launcher ignored it, so the touch stream is written out event by event as well.
    adb shell input draganddrop $X $Y 540 1000 2200 || true
    sleep 4
    shoot "after-draganddrop-$LANG-$attempt"
    adb shell input motionevent DOWN $X $Y || true
    sleep 1
    for STEP in 1 2 3 4 5; do
      adb shell input motionevent MOVE $X $(( Y + (1000 - Y) * STEP / 5 )) || true
      sleep 1
    done
    adb shell input motionevent UP 540 1000 || true
    sleep 6
    # Our widget has a configuration activity, so the drop can land on it before the widget is placed.
    dump
    for T in Done Save Add "Add widget" تم حفظ إضافة; do tap_text "$T" && break; done
    sleep 4
    # The drag either placed something or it did not; the home frame decides, not the script.
    shoot "after-drag-$LANG-$attempt"
    adb shell input keyevent KEYCODE_HOME || true
    sleep 4
    shoot "home-widget-$LANG-$attempt"
    placed=1
    break
  done
  [ "$placed" = 1 ] || echo "::warning::no widget placed in $LANG"
done
