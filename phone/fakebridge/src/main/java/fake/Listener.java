package fake;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import nodomain.freeyourgadget.gadgetbridge.externalevents.SameMessage;

/** Shows what Gadgetbridge would do with each notification of a chat. */
public class Listener extends NotificationListenerService {
    @Override public void onNotificationPosted(StatusBarNotification s) {
        Notification n = s.getNotification();
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0 || !s.getPackageName().contains("messaging")) return;
        String skip = SameMessage.reasonToSkip(s.getKey(), n, false);
        android.util.Log.i("FAKEWATCH", (skip == null ? "SHOW " : "SKIP (" + skip + ") ") + n.extras.getCharSequence("android.title") + ": " + n.extras.getCharSequence("android.text"));
    }
}
