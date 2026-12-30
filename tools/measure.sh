#!/usr/bin/env bash
# Install the debug build on a device, run CONFIG or a cartridge, and print the
# app's frame, latency and sound figures (one line per 5 seconds). Nothing else
# touches the device while it measures: a screenshot alone costs frames.
#
#   tools/measure.sh <adb serial> <out dir> [cartridge] [seconds]
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
serial="$1"; out="$2"; cart="${3:-}"; secs="${4:-40}"
app=online.fujinet.go.studio2
adb="${ADB:-${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb}"
dev() { timeout "${T:-20}" "${adb}" -s "${serial}" "$@"; }
mkdir -p "${out}"

T=60 dev install -r -g app/build/outputs/apk/debug/app-debug.apk >/dev/null
dev shell setprop log.tag.studio2perf VERBOSE
dev shell am force-stop "${app}"
dev shell input keyevent KEYCODE_WAKEUP      # a sleeping device never shows the activity
extra="--ez config true"
if [[ -n "${cart}" ]]; then
  dev push -q "${cart}" /data/local/tmp/fngo-cart.bin
  dev shell "chmod 644 /data/local/tmp/fngo-cart.bin
    run-as ${app} mkdir -p files
    run-as ${app} cp /data/local/tmp/fngo-cart.bin files/test-cart.st2
    rm /data/local/tmp/fngo-cart.bin"
  extra="--es cart test-cart.st2"
fi
sleep 1
dev logcat -c
dev shell am start -W -n "${app}/.MainActivity" ${extra} | sed -n '/TotalTime/p' || true
sleep "${secs}"
dev logcat -d -v time -s studio2perf studio2 AndroidRuntime DEBUG > "${out}/log.txt"
dev exec-out screencap -p > "${out}/screen.png"
cut -d' ' -f2- "${out}/log.txt"
