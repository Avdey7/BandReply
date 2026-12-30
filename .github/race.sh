# A new message lands while the previous one is being answered: it must reach the band at any moment.
P=com.avdey.bandreply; M=com.google.android.apps.messaging; mkdir -p shots; R=shots/race.txt
band() { adb shell am broadcast -a nodomain.freeyourgadget.gadgetbridge.action.WATCH_APP_MESSAGE -n $P/.FromBand --es appId $P --es device AA:BB:CC:DD:EE:FF --es payload "'$1'" > /dev/null; }
said() { adb logcat -d -s FAKEBRIDGE:I | grep FAKEBRIDGE: | sed 's/.*FAKEBRIDGE: //'; }
adb install -r phone/app/build/outputs/apk/release/app-release.apk
adb shell settings put global hide_error_dialogs 1
adb shell am start -W -n $P/.MainActivity; adb shell cmd notification allow_listener $P/$P.Inbox
adb shell cmd appops set $P RECEIVE_SENSITIVE_NOTIFICATIONS allow; adb shell dumpsys deviceidle whitelist +$P
adb install -r phone/fakebridge/build/outputs/apk/debug/fakebridge-debug.apk
adb shell am broadcast --include-stopped-packages -a nodomain.freeyourgadget.gadgetbridge.command.LAUNCH_WATCH_APP -n nodomain.freeyourgadget.gadgetbridge/fake.Log
adb shell cmd appops set nodomain.freeyourgadget.gadgetbridge RECEIVE_SENSITIVE_NOTIFICATIONS allow
adb shell cmd notification allow_listener nodomain.freeyourgadget.gadgetbridge/fake.Listener; sleep 2
adb emu sms send 7045550100 "Warm up"; for i in $(seq 40); do adb shell dumpsys notification --noredact | grep -q 'text=Warm up' && break; sleep 3; done
adb root > /dev/null; sleep 5
round() { # number, seconds between the reply and the next message
  local N=70455501$1; adb logcat -c
  adb emu sms send $N "First ${WORDS[$1-10]}" > /dev/null; sleep 5; band '{"t":"hi"}'; sleep 2
  local ID=$(said | tail -1 | grep -o "\"id\":\"[0-9a-f]*\",\"who\":\"[^\"]*\",\"text\":\"First ${WORDS[$1-10]}" | cut -d'"' -f4)
  band "{\"t\":\"send\",\"id\":\"$ID\",\"n\":\"n$1$3\",\"text\":\"Answer\"}"; sleep $2
  adb emu sms send $N "Second ${WORDS[$1-10]}" > /dev/null; sleep 9
  local W=$(adb logcat -d -v time -s FAKEWATCH:I | grep FAKEWATCH | sed 's/^[0-9-]* //; s/I.FAKEWATCH([ 0-9]*)://')
  local SHOWN=LOST; echo "$W" | grep -q "SHOW .*Second ${WORDS[$1-10]}" && SHOWN=shown
  local ON=gone; adb shell dumpsys notification --noredact | sed -n '/Notification List/,/mArchive/p' | grep -q "text=Second ${WORDS[$1-10]}" && ON=there
  band '{"t":"hi"}'; sleep 2; local L=missing; said | tail -1 | grep -q "Second ${WORDS[$1-10]}" && L=listed
  echo "== $3 wait $2: $SHOWN on the band, $ON on the phone, $L in the app" >> $R; echo "$W" >> $R
}
WORDS=(apple bread cheese dinner eggs fish grapes honey icing juice kiwi lemon mango noodles olives pasta)
n=10; for d in 0 0.2 0.4 0.6 0.8 1 1.2 1.4 1.7 2 2.4 2.8 3.2; do round $n $d now; n=$((n+1)); done
# The same without our own "mark as read and clear": what the messaging app does by itself.
adb shell "sed -i 's#</map>#<boolean name=\"done\" value=\"false\" /></map>#' /data/data/$P/shared_prefs/bandreply.xml"; adb shell kill -9 \$\(pidof $P\); sleep 8
for d in 0.4 1.2; do round $n $d plain; n=$((n+1)); done
echo "== texts on the phone" >> $R; adb shell "content query --uri content://sms --projection address:type:read:body" >> $R 2>&1; true
