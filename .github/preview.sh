P=com.avdey.bandreply; mkdir -p shots
shot() { sleep 3; adb exec-out screencap -p > shots/$1.png; }
adb install -r phone/app/build/outputs/apk/release/app-release.apk
adb logcat -c
adb shell am start -W -n $P/.MainActivity; shot 1-start
adb shell cmd notification allow_listener $P/$P.Inbox
adb shell dumpsys deviceidle whitelist +$P
adb emu sms send 7045550123 "See you at seven?"; sleep 6
adb emu sms send 7045550199 "Your verification code is 482913"; sleep 6
adb shell am broadcast -a nodomain.freeyourgadget.gadgetbridge.action.WATCH_APP_MESSAGE -n $P/.FromBand --es appId $P --es device AA:BB:CC:DD:EE:FF --es payload "'{\"t\":\"hi\"}'"
adb shell am start -W -n $P/.MainActivity; shot 2-steps
adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity --ez settings true; shot 3-settings
adb shell cmd uimode night yes; shot 4-settings-dark
adb logcat -d | grep -E "AndroidRuntime|FATAL" -A12 | head -60 > shots/crash.txt || true
adb shell cmd role get-role-holders android.app.role.SMS > shots/info.txt; adb shell dumpsys notification --noredact | grep -E "NotificationRecord|actions=|\[[0-9]\] " | head -20 >> shots/info.txt
