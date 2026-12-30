P=com.avdey.bandreply; mkdir -p shots; R=shots/result.txt
shot() { sleep 3; adb exec-out screencap -p > shots/$1.png; }
band() { adb shell am broadcast -a nodomain.freeyourgadget.gadgetbridge.action.WATCH_APP_MESSAGE -n $P/.FromBand --es appId $P --es device AA:BB:CC:DD:EE:FF --es payload "'$1'" > /dev/null; sleep 4; }
said() { adb logcat -d -s FAKEBRIDGE:I | grep FAKEBRIDGE: | sed 's/.*FAKEBRIDGE: //'; }
adb install -r phone/app/build/outputs/apk/release/app-release.apk
adb logcat -c
adb shell am start -W -n $P/.MainActivity; shot 1-start
adb shell cmd notification allow_listener $P/$P.Inbox
adb shell dumpsys deviceidle whitelist +$P
adb install -r phone/fakebridge/build/outputs/apk/debug/fakebridge-debug.apk
# A fresh install stays "stopped" and gets no broadcasts until something addresses it directly.
adb shell am broadcast --include-stopped-packages -a nodomain.freeyourgadget.gadgetbridge.command.LAUNCH_WATCH_APP -n nodomain.freeyourgadget.gadgetbridge/fake.Log
adb emu sms send 7045550123 "See you at seven?"; sleep 6
adb emu sms send 7045550199 "Your verification code is 482913"
# The first notification of a fresh emulator can take half a minute.
for i in $(seq 30); do adb shell dumpsys notification --noredact | grep -q 'text=See you at seven' && break; sleep 3; done; sleep 5
band '{"t":"hi"}'
echo "== list for the band (must hold one message, no code)" >> $R; said >> $R
ID=$(said | grep -o '"id":"[0-9a-f]*"' | head -1 | cut -d'"' -f4)
KEY=$(adb shell dumpsys notification --noredact | grep -o 'key=0|com.google.android.apps.messaging|2|[^:]*:incoming_message:[0-9]*|[0-9]*' | head -9 | tail -1 | cut -c5- )
press() { adb shell am broadcast --include-stopped-packages -a fake.PRESS -n nodomain.freeyourgadget.gadgetbridge/fake.Log --es app "$2" --es key "'$1'" > /dev/null; sleep ${3:-4}; }
M=com.google.android.apps.messaging
echo "== the button: text (band), code (band, list only), lost key (band, list only), another app (phone)" >> $R
adb logcat -c
for K in $(adb shell dumpsys notification --noredact | grep -o 'key=0|com.google.android.apps.messaging|2|[^:]*:incoming_message:[0-9]*|[0-9]*' | cut -c5- | sort -u); do press "$K" $M; done
press "0|gone|1|x|1" $M; press "0|gone|1|x|1" com.other
echo "== the button right after the app was killed" >> $R
K=$(adb shell dumpsys notification --noredact | grep -o 'key=0|com.google.android.apps.messaging|2|[^:]*:incoming_message:[0-9]*|[0-9]*' | cut -c5- | sort -u | head -1)
adb shell am kill $P; adb shell "ps -A | grep bandreply" >> $R; press "$K" $M 9
said >> $R; adb shell run-as $P true 2>/dev/null
band '{"t":"hi"}'
ID=$(said | grep -o '"id":"[0-9a-f]*"' | tail -1 | cut -d'"' -f4)
adb logcat -c
band "{\"t\":\"send\",\"id\":\"$ID\",\"n\":\"one\",\"text\":\"Yes, on my way\"}"
band "{\"t\":\"send\",\"id\":\"$ID\",\"n\":\"one\",\"text\":\"Yes, on my way\"}"
band '{"t":"send","id":"000000","n":"two","text":"To a stranger"}'
echo "== answers to the band" >> $R; said >> $R
sleep 4; echo "== sent texts on the phone (must be exactly one)" >> $R
adb root > /dev/null; sleep 4; adb shell "content query --uri content://sms --projection address:type:body" >> $R 2>&1
adb shell am start -W -n $P/.MainActivity; shot 2-home
adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity --ez settings true; shot 3-settings
adb shell cmd uimode night yes; shot 4-settings-dark
adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity; shot 5-home-dark
adb logcat -d | grep -A9 "FATAL EXCEPTION" | head -40 > shots/crash.txt; true
