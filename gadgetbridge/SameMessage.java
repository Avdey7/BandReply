package nodomain.freeyourgadget.gadgetbridge.externalevents;

import android.app.Notification;

import androidx.core.app.NotificationCompat;
import androidx.core.app.Person;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Messaging apps post a chat's notification again after a reply, a read receipt or a "sent" mark.
 * The newest message in it is then the user's own, or one that the watch has already shown. Neither is news.
 */
public final class SameMessage {
    private static final int CHATS = 64;
    private static final Map<String, String> SHOWN = new LinkedHashMap<String, String>() {
        @Override
        protected boolean removeEldestEntry(final Map.Entry<String, String> eldest) {
            return size() > CHATS;
        }
    };

    private static final Map<String, Integer> IDS = new LinkedHashMap<String, Integer>() {
        @Override
        protected boolean removeEldestEntry(final Map.Entry<String, Integer> eldest) {
            return size() > CHATS;
        }
    };

    private SameMessage() {
    }

    /** The id under which the watch knows this chat's notification, so that dismissing there still finds it here. */
    public static synchronized void remember(final String key, final int id) {
        IDS.remove(key);
        IDS.put(key, id);
    }

    public static synchronized Integer idOf(final String key) {
        return IDS.get(key);
    }

    /** Null if the notification brings something new, and it then counts as shown. Otherwise the reason to skip it. */
    public static synchronized String reasonToSkip(final String key, final Notification notification, final boolean hasPicture) {
        final NotificationCompat.MessagingStyle style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification);
        if (style == null) return null;
        final List<NotificationCompat.MessagingStyle.Message> messages = style.getMessages();
        if (messages.isEmpty()) return null;
        final NotificationCompat.MessagingStyle.Message last = messages.get(messages.size() - 1);

        final Person from = last.getPerson();
        if (from == null || (from.getKey() != null && from.getKey().equals(style.getUser().getKey()))) return "own message";

        final String now = last.getTimestamp() + "|" + hasPicture + "|" + last.getText();
        if (now.equals(SHOWN.get(key))) return "already shown";
        SHOWN.remove(key);
        SHOWN.put(key, now);
        return null;
    }
}
