#!/bin/bash
mkdir -p shots
adb shell getprop ro.build.version.release
echo "INSTALL: $(adb install -r PakLiveTV.apk 2>&1 | tr "\n" " ")"
adb logcat -c
shot() { adb exec-out screencap -p > "shots/$1.png"; }
adb shell am start -W -n pk.livetv.app/.MainActivity
sleep 45; shot 1-start
adb shell input keyevent KEYCODE_BACK; sleep 2; adb shell input keyevent KEYCODE_BACK; sleep 3; shot 2-home
adb shell input keyevent KEYCODE_1; adb shell input keyevent KEYCODE_3; sleep 40; shot 3-geo-news
adb shell input keyevent KEYCODE_DPAD_LEFT; sleep 3; shot 4-list; adb shell input keyevent KEYCODE_BACK
adb shell input keyevent KEYCODE_2; sleep 40; shot 5-ary-zindagi
adb shell input keyevent KEYCODE_4; sleep 45; shot 6-hum-tv
echo "RUNNING: $(adb shell pidof pk.livetv.app)"
adb shell dumpsys package com.google.android.webview com.android.webview com.android.chrome | grep -m3 versionName
adb logcat -d > shots/log.txt
grep -E "FATAL EXCEPTION|AndroidRuntime|chromium.*CONSOLE" shots/log.txt | head -40
true
