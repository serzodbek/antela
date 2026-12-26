# Emulyatorda ilovani ochib ko‘radi: yiqilmasa, sinov o‘tadi.
set -e
adb install -r ANTELA.apk
adb logcat -c
adb shell am start -W -n uz.antela.app/.MainActivity
sleep 12; adb exec-out screencap -p > 1-ochilish.png
adb shell input keyevent BACK; sleep 3; adb exec-out screencap -p > 2-orqaga.png
adb shell am start -n uz.antela.app/.MainActivity; sleep 4; adb exec-out screencap -p > 3-qayta.png
adb logcat -d > logcat.txt
if grep -q "FATAL EXCEPTION" logcat.txt; then grep -A 20 "FATAL EXCEPTION" logcat.txt; exit 1; fi
adb shell pidof uz.antela.app
