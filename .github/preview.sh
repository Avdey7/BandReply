P=com.avdey.bandreply; mkdir -p shots; R=shots/result.txt
shot() { sleep 3; adb exec-out screencap -p > shots/$1.png; }
band() { adb shell am broadcast -a nodomain.freeyourgadget.gadgetbridge.action.WATCH_APP_MESSAGE -n $P/.FromBand --es appId $P --es device AA:BB:CC:DD:EE:FF --es payload "'$1'" > /dev/null; sleep 4; }
said() { adb logcat -d -s FAKEBRIDGE:I | grep FAKEBRIDGE: | sed 's/.*FAKEBRIDGE: //'; }
adb install -r phone/app/build/outputs/apk/release/app-release.apk
adb shell settings put global hide_error_dialogs 1; adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null
adb logcat -c
adb shell am start -W -n $P/.MainActivity; shot 1-start
adb shell cmd notification allow_listener $P/$P.Inbox
# Android 15 hides the text of some notifications from apps like these; the band's owner sees them, so let the test see them too.
adb shell cmd appops set $P RECEIVE_SENSITIVE_NOTIFICATIONS allow
adb shell dumpsys deviceidle whitelist +$P
adb install -r phone/fakebridge/build/outputs/apk/debug/fakebridge-debug.apk
# A fresh install stays "stopped" and gets no broadcasts until something addresses it directly.
adb shell am broadcast --include-stopped-packages -a nodomain.freeyourgadget.gadgetbridge.command.LAUNCH_WATCH_APP -n nodomain.freeyourgadget.gadgetbridge/fake.Log
adb shell cmd appops set nodomain.freeyourgadget.gadgetbridge RECEIVE_SENSITIVE_NOTIFICATIONS allow
adb shell cmd notification allow_listener nodomain.freeyourgadget.gadgetbridge/fake.Listener; sleep 2
adb emu sms send 7045550123 "See you at seven?"; sleep 6
adb emu sms send 7045550199 "Your verification code is 482913"
# The first notification of a fresh emulator can take half a minute.
for i in $(seq 30); do adb shell dumpsys notification --noredact | grep -q 'text=See you at seven' && break; sleep 3; done; sleep 5
band '{"t":"hi"}'
echo "== list for the band (must hold one message, no code)" >> $R; said >> $R
ID=$(said | grep -o '"id":"[0-9a-f]*"' | head -1 | cut -d'"' -f4)
KEY=$(adb shell dumpsys notification --noredact | grep -o 'key=0|com.google.android.apps.messaging|2|[^:]*:incoming_message:[0-9]*|[0-9]*' | head -9 | tail -1 | cut -c5- )
press() { adb shell am broadcast --include-stopped-packages -a fake.PRESS -n nodomain.freeyourgadget.gadgetbridge/fake.Log --es app "$2" --es key "'$1'" > /dev/null; sleep ${3:-4}; }
diary() { adb shell cat /data/data/$P/shared_prefs/bandreply.xml | sed 's/&#10;/\n/g' | grep -E '[0-9]:[0-9]' ; }
M=com.google.android.apps.messaging
adb root > /dev/null; sleep 5
echo "== test message, pressed as Gadgetbridge does: must say band" >> $R
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb logcat -b main -c; adb shell am broadcast -n $P/.TestMessage > /dev/null; sleep 3
K=$(adb shell dumpsys notification --noredact | grep -o "key=0|$P|1|[^|]*|[0-9]*" | cut -c5- | sort -u | head -1); echo "$K" >> $R
press "$K" $P; band '{"t":"hi"}'; said >> $R
T=$(said | grep -o '"id":"[0-9a-f]*","who":"Test"' | tail -1 | cut -d'"' -f4)
band "{\"t\":\"send\",\"id\":\"$T\",\"n\":\"zero\",\"text\":\"It works\"}"
echo "== lost key (band), another app (phone)" >> $R; adb logcat -c
press "0|gone|1|x|1" $M; press "0|gone|1|x|1" com.other; said >> $R
echo "== pressed right after the app was killed: must say band" >> $R; adb logcat -c
adb shell am broadcast -n $P/.TestMessage > /dev/null; sleep 3; adb shell am kill $P; adb shell kill -9 \$\(pidof $P\); sleep 1; press "$K" $P 9; said >> $R
echo "== diary" >> $R; diary >> $R; adb shell am start -W -n $P/.MainActivity; shot 6-diary
band '{"t":"hi"}'
ID=$(said | grep -o '"id":"[0-9a-f]*","who":"(704)' | tail -1 | cut -d'"' -f4)
adb logcat -c
band "{\"t\":\"send\",\"id\":\"$ID\",\"n\":\"one\",\"text\":\"Yes, on my way\"}"
band "{\"t\":\"send\",\"id\":\"$ID\",\"n\":\"one\",\"text\":\"Yes, on my way\"}"
band '{"t":"send","id":"000000","n":"two","text":"To a stranger"}'
echo "== answers to the band" >> $R; said >> $R
sleep 4; W() { adb logcat -d -s FAKEWATCH:I | grep FAKEWATCH: | sed 's/.*FAKEWATCH: //'; }; echo "== the band during the reply (nothing may be SHOWn)" >> $R; W >> $R; adb logcat -c; band '{"t":"hi"}'; echo "== list after the reply (no See you at seven)" >> $R; said >> $R
echo "== after the reply: notifications of that chat (only the code message and the test may be left)" >> $R; adb shell dumpsys notification --noredact | sed -n '/Notification List/,/mArchive/p' | grep -E 'NotificationRecord|text=' | cut -c1-150 >> $R
adb emu sms send 7045550123 "See you at seven?"; sleep 6; adb emu sms send 7045550123 "Bring the cable"; sleep 6
diary >> $R; echo "== what the band would show: the text, then after the reply only the two new ones" >> $R; adb logcat -b main -d -s FAKEWATCH:I | grep FAKEWATCH: | sed 's/.*FAKEWATCH: //' >> $R
sleep 0; band '{"t":"hi"}'; DID=$(said | tail -1 | grep -o '"id":"[0-9a-f]*","who":"(704)' | head -1 | cut -d'"' -f4); band "{\"t\":\"drop\",\"id\":\"$DID\"}"; adb logcat -c; band '{"t":"hi"}'; echo "== list after swiping that chat away (no Bring the cable), and what is left on the phone" >> $R; said >> $R; adb shell dumpsys notification --noredact | sed -n '/Notification List/,/mArchive/p' | grep -E 'NotificationRecord|text=' | cut -c1-150 >> $R
# Dismissed on the band: gone from the list at once, but an answer that is already being typed still goes out.
key_of() { adb shell dumpsys notification --noredact | awk -v t="$1" '/NotificationRecord\(/{r=$0} index($0,"text=" t){print r; exit}' | grep -o '0|[^ ]*|[0-9]*' | head -1; }
adb emu sms send 7045550142 "Dismiss me"; sleep 7; adb emu sms send 7045550143 "Keep me"; sleep 7
adb logcat -c; band '{"t":"hi"}'; echo "== dismiss: before (both)" >> $R; said >> $R
DK=$(key_of "Dismiss me"); GID=$(said | tail -1 | grep -o '"id":"[0-9a-f]*","who":"[^"]*","text":"Dismiss me' | cut -d'"' -f4); echo "$DK $GID" >> $R
adb logcat -c; adb shell am broadcast -a fake.DISMISS -n nodomain.freeyourgadget.gadgetbridge/fake.Log --es key "'$DK'" > /dev/null; sleep 4; echo "== dismiss: told to the open band app (only Keep me, no open)" >> $R; said >> $R
adb shell dumpsys notification --noredact | sed -n '/Notification List/,/mArchive/p' | grep -E 'text=' | cut -c1-80 >> $R
adb logcat -c; adb emu sms send 7045550143 "Keep me too"; sleep 7; band '{"t":"hi"}'; echo "== after another message (still no Dismiss me)" >> $R; said >> $R
adb logcat -c; band "{\"t\":\"send\",\"id\":\"$GID\",\"n\":\"late\",\"text\":\"Still answered\"}"; echo "== answer to the dismissed one (ok)" >> $R; said >> $R
adb emu sms send 7045550142 "New one"; sleep 7; adb logcat -c; band '{"t":"hi"}'; echo "== the same chat writes again (New one is listed)" >> $R; said >> $R
KK=$(key_of "Keep me too"); adb logcat -c; adb shell am broadcast -a fake.DISMISS -n nodomain.freeyourgadget.gadgetbridge/fake.Log --es key "'$KK'" > /dev/null; sleep 2; press "$KK" $M; band '{"t":"hi"}'; echo "== button pressed as the notification went away (band, and Keep me too with open)" >> $R; said >> $R
echo "== sent texts on the phone (must be two: Yes, on my way and Still answered)" >> $R
adb root > /dev/null; sleep 4; adb shell "content query --uri content://sms --projection address:type:read:body" >> $R 2>&1
adb shell am start -W -n $P/.MainActivity; shot 2-home
adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity --ez settings true; shot 3-settings
shot 4-settings2
adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity; shot 5-home-dark
adb logcat -d | grep -A9 "FATAL EXCEPTION" | head -40 > shots/crash.txt; true
