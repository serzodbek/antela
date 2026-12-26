# Emulyatorda ilovani ochib ko‘radi: yiqilmasa, sinov o‘tadi.
set -e
adb install -r ANTELA.apk
adb logcat -c
S="$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1)"; W=${S%x*}; H=${S#*x}; echo "ekran $W $H"
tap() { adb shell input tap $((W * $1 / 1000)) $((H * $2 / 1000)); sleep "${3:-2}"; }
shot() { adb exec-out screencap -p > "$1.png"; }
adb shell am start -W -n uz.antela.app/.MainActivity
sleep 15; shot 1-ochilish
adb shell input keyevent BACK; sleep 3; shot 2-orqaga
adb shell am start -n uz.antela.app/.MainActivity; sleep 4; shot 3-qayta
adb shell dumpsys package com.google.android.webview | grep -m1 versionName || true
adb logcat -d | grep -iE "chromium|AndroidRuntime|antela" > logcat.txt || true
if grep -q "FATAL EXCEPTION" logcat.txt; then grep -A 20 "FATAL EXCEPTION" logcat.txt; exit 1; fi
adb shell pidof uz.antela.app
