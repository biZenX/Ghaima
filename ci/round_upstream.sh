#!/usr/bin/env bash
# Captures the same map card from upstream Overcast on the same emulator, so our frames can be put
# beside the app the user compares us with. Upstream's release build has no capture hooks, so its card
# is reached the way a person reaches it: scroll until the layer chips are on screen, then tap a chip.
set -o pipefail
UP=com.sameerasw.overcast
mkdir -p shots
curl -sL -o /tmp/upstream.apk "https://github.com/sameerasw/Overcast/releases/download/v2.1/app-github-release.apk"
ls -l /tmp/upstream.apk
# Not pre-granted on purpose. Upstream asks for location itself, and if the permission is already
# granted its request can never show a dialog: it treats that as "blocked" and sends the user to the
# system settings page instead, which is a dead end for a capture. Fresh install, let it ask, answer.
adb uninstall $UP > /dev/null 2>&1 || true
adb install -r -t /tmp/upstream.apk > /dev/null 2>&1 || adb install -r /tmp/upstream.apk
adb emu geo fix 31.2357 30.0444 || true
adb shell settings put global hide_error_dialogs 1 || true
adb shell setprop persist.sys.timezone Africa/Cairo || true

shoot() { adb exec-out screencap -p > "shots/$1.png"; echo "wrote shots/$1.png"; }
dump() { adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true; adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || true; }
bounds_of() {
  tr '>' '\n' < /tmp/ui.xml | grep -F "text=\"$1\"" | head -1 \
    | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p'
}

# The runtime permission dialog belongs to the system and appears a second or two after the app's own
# Allow button is tapped, so it is looked for on its own, repeatedly, before the walk moves on.
answer_system_dialog() {
  for attempt in 1 2 3 4; do
    dump
    for T in "While using the app" "Only this time" "Allow all the time" "Allow" "OK" "السماح"; do
      if tap_text "$T"; then echo "answered system dialog: $T"; sleep 2; return 0; fi
    done
    sleep 2
  done
  return 1
}

tap_text() {
  local b; b=$(bounds_of "$1"); [ -n "$b" ] || return 1
  set -- $b
  echo "tap $3"
  adb shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )) || true
  sleep 3
}

adb shell am force-stop $UP
adb shell monkey -p $UP -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
sleep 25
# Upstream's first run is a welcome flow. Its buttons change wording between steps, so the loop taps
# the bottom-most clickable node with a label, which is where the primary button sits on every one of
# those screens, and stops as soon as the map's layer chips are reachable.
tap_bottom_button() {
  tr '>' '\n' < /tmp/ui.xml \
    | sed -n 's/.*text="\([^"]*\)".*clickable="true".*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\3 \2 \1/p' \
    | awk 'NF { if ($1+0 > best) { best = $1+0; line = $0 } } END { if (line != "") print line }'
}
for i in 1 2 3 4 5 6 7 8 9 10; do
  dump
  if [ -n "$(bounds_of Satellite)" ] || [ -n "$(bounds_of الأقمار)" ]; then echo "map reachable before step $i"; break; fi
  # The welcome flow hands over to the system's own permission page. Answer it there and come back,
  # otherwise the walk sits on that page tapping nothing for the rest of its steps.
  if grep -q 'Allow only while using the app' /tmp/ui.xml 2>/dev/null; then
    echo "system permission page: allowing"
    tap_text "Allow only while using the app" || true
    sleep 2
    adb shell input keyevent KEYCODE_BACK || true
    sleep 3
    continue
  fi
  if grep -q 'See all' /tmp/ui.xml 2>/dev/null; then
    echo "settings page: backing out"
    adb shell input keyevent KEYCODE_BACK || true
    sleep 3
    continue
  fi
  hit=0
  for T in "Let's begin" "Let’s begin" "While using the app" "Only this time" "Allow all the time" Allow Finish Done Continue "Get started" Next Skip "Got it" متابعة التالي السماح تخطي حسناً إنهاء; do
    if tap_text "$T"; then hit=1; break; fi
  done
  if [ "$hit" = 1 ]; then answer_system_dialog || true; fi
  if [ "$hit" = 0 ]; then
    shoot "upstream-step-$i"
    LINE=$(tap_bottom_button)
    if [ -n "$LINE" ]; then
      Y=$(echo "$LINE" | cut -d' ' -f1)
      echo "tap bottom button at y=$Y ($(echo "$LINE" | cut -d' ' -f3-))"
      adb shell input tap 540 "$Y" || true
      sleep 3
    else
      echo "nothing to tap at step $i"
    fi
  fi
  sleep 2
done
shoot upstream-home
# The layer chips are on screen exactly when the map card is, so they are the signal to stop scrolling.
FOUND=0
for i in 0 1 2 3 4 5 6 7 8; do
  dump
  if [ -n "$(bounds_of Satellite)" ] || [ -n "$(bounds_of الأقمار)" ]; then echo "chips on screen at step $i"; FOUND=1; break; fi
  echo "step $i: no chips, scrolling"
  adb shell input swipe 540 1600 540 1000 300 || true
  sleep 3
done
if [ "$FOUND" = 0 ]; then
  shoot upstream-no-map
  echo "::warning::the map card never came on screen in upstream"
  exit 0
fi
for L in Satellite Rain Clouds Temperature Wind الأقمار الأمطار السحب الحرارة الرياح; do
  tap_text "$L" || true
  sleep 9
  shoot "upstream-card-${L}"
done
