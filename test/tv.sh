#!/bin/bash
mkdir -p shots
echo "INSTALL: $(adb install -r PakLiveTV.apk 2>&1 | tr "\n" " ")"
adb logcat -G 8M; adb logcat -c
shot() { adb exec-out screencap -p > "shots/$1.png"; }
press() { for k in "$@"; do adb shell input keyevent "KEYCODE_$k"; done; }
adb shell am start -W -n pk.livetv.app/.MainActivity
sleep 50; shot 1-ary-digital
press 1 3; sleep 45; shot 2-geo-news
press 2; sleep 45; shot 3-ary-zindagi
press 4; sleep 50; shot 4-hum-tv
press 2 9; sleep 40; shot 5-channel-29
press DPAD_LEFT; sleep 3; shot 6-list
echo "RUNNING: $(adb shell pidof pk.livetv.app)"
adb logcat -d > shots/log.txt
grep -o "PAK .*" shots/log.txt | cut -c1-200
grep -A12 "FATAL EXCEPTION: main" shots/log.txt | head -30
true
