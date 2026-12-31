#!/usr/bin/env bash
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
# Drives the app in an emulator of its own, with short output. Other running emulators and phones are never touched.
set -euo pipefail
cd "$(dirname "$0")/.."

usage() {
    cat <<'TEXT'
Usage: tools/emu.sh COMMAND
  start            boot the emulator in a visible window (waits until it is ready); RQ_AVD=pq_test37 takes another one
  stop             stop it, only if "start" booted it
  install          build the debug app, install it over the old one and open it
  fresh            the same after removing the app and its data
  open             start the app
  shot [NAME]      screenshot, 540 px wide, to build/shots/NAME.png
  ui               visible texts with the point to tap, one per line; * can be tapped
  tap TEXT | X Y   tap an element by its text or description, or a point
  back             the back button
  log              crashes and errors of the app since the last "log"
  roads            serve ~/.cache/path-quest/de as road data for the debug app (runs until Ctrl+C)
  gps FILE [SPEED] play the points of a GPX file as the position, SPEED times faster (default 1)
  move             pretend that the motion sensor noticed movement (debug build; the emulator has no sensor)
  audio            pretend that a car connects by Bluetooth (debug build)
  verify           have standby check itself now instead of about every half hour (debug build)
  wifi on|off      the Wi-Fi of the emulator
  charge on|off    the charger of the emulator; "charge reset" gives it back to the emulator
  adb ARGS         anything else
TEXT
}

app=io.github.alexschmitz222.pathquest
port=5580
sdk="${ANDROID_HOME:-$HOME/Android/Sdk}"
pidfile=build/emulator.pid
adb() { "$sdk/platform-tools/adb" -s "emulator-$port" "$@"; }

case "${1:-}" in
    install | fresh | open | shot | ui | tap | back | log | gps | move | audio | verify | wifi | charge | adb)
        # Some adb commands would wait for a missing device forever.
        [ "$(adb get-state 2>/dev/null)" = device ] || { echo "no emulator: run tools/emu.sh start" >&2; exit 1; } ;;
esac

case "${1:-}" in
    start)
        mkdir -p build
        if adb get-state >/dev/null 2>&1; then echo "already running"; exit 0; fi
        # With a window, so the owner can watch, and on the real GPU: the software renderer crashed on the rank road.
        # A session of its own keeps it alive when the calling shell ends.
        setsid nohup "$sdk/emulator/emulator" -avd "${RQ_AVD:-pq_test}" -port "$port" -gpu host \
            -no-audio -no-boot-anim -no-snapshot-save >build/emulator.log 2>&1 &
        echo $! >"$pidfile"
        for _ in $(seq 90); do
            [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && { echo ready; exit 0; }
            kill -0 "$(cat "$pidfile")" 2>/dev/null || { tail -5 build/emulator.log >&2; exit 1; }
            sleep 2
        done
        echo "not ready after 3 minutes, see build/emulator.log" >&2; exit 1 ;;
    stop)
        [ -f "$pidfile" ] || { echo "not started from here"; exit 0; }
        # It is killed: files that Android has not written to the disk yet would be empty at the next start.
        timeout 10 "$sdk/platform-tools/adb" -s "emulator-$port" shell sync 2>/dev/null || true
        kill "$(cat "$pidfile")" 2>/dev/null || true
        rm -f "$pidfile" ;;
    install | fresh)
        tools/build.sh debug
        if [ "$1" = fresh ]; then adb uninstall "$app" >/dev/null 2>&1 || true; fi
        adb install -r app/build/outputs/apk/debug/app-debug.apk | tail -1
        "$0" open ;;
    open) adb shell am start -W -n "$app/.AppActivity" | grep -E 'Status|TotalTime|Error' ;;
    shot)
        mkdir -p build/shots
        file="build/shots/${2:-shot}.png"
        adb exec-out screencap -p >"$file"
        python3 - "$file" <<'PY'
import sys
from PIL import Image
image = Image.open(sys.argv[1]).convert("RGB")
image.resize((540, round(image.height * 540 / image.width)), Image.LANCZOS).save(sys.argv[1])
PY
        echo "$file" ;;
    ui | tap)
        if [ "$1" = tap ] && [ $# -eq 3 ]; then adb shell input tap "$2" "$3"; exit 0; fi
        # A file, not /dev/tty: some system images print nothing there.
        # Without the old one: if the dump fails, it must not pass for the new one.
        adb shell 'rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml' >/dev/null
        point=$(adb exec-out cat /sdcard/ui.xml | python3 tools/ui_tree.py "$@")
        if [ "$1" = ui ]; then echo "$point"; else adb shell input tap $point; fi ;;
    back) adb shell input keyevent BACK ;;
    log)
        adb logcat -d -v brief '*:E' | grep -E "AndroidRuntime|$app|PathQuest" | grep -v 'beginning of' | tail -40 || true
        adb logcat -c ;;
    roads) python3 -m http.server 8765 --bind 127.0.0.1 --directory "$HOME/.cache/path-quest/de" ;;
    gps) python3 tools/play_gpx.py "$port" "${2:?GPX file}" "${3:-1}" ;;
    move) adb shell am broadcast -n "$app/.PretendMoveReceiver" | grep -E 'completed|Error' ;;
    verify) adb shell am broadcast -n "$app/.StandbyReceiver" -a verify | grep -E 'completed|Error' ;;
    audio) adb shell am broadcast -n "$app/.PretendAudioReceiver" | grep -E 'completed|Error' ;;
    wifi)
        case "${2:-}" in
            on) adb shell svc wifi enable ;;
            off) adb shell svc wifi disable ;;
            *) usage; exit 2 ;;
        esac ;;
    charge)
        case "${2:-}" in
            on) adb shell dumpsys battery set ac 1 ;;
            off) adb shell dumpsys battery unplug ;;
            reset) adb shell dumpsys battery reset ;;
            *) usage; exit 2 ;;
        esac ;;
    adb) shift; adb "$@" ;;
    *) usage; exit 2 ;;
esac
