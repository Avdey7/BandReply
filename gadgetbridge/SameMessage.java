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

    /**
     * Null if the notification brings something new, and it then counts as shown. Otherwise the reason to skip it.
     * A message that crossed with the user's reply is sorted before that reply, so look past the user's own messages.
     */
    public static synchronized String reasonToSkip(final String key, final Notification notification, final boolean hasPicture) {
        final NotificationCompat.MessagingStyle style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification);
        if (style == null || style.getMessages().isEmpty()) return null;
        final int at = newestReceived(style);
        if (at < 0) return "own message";

        final NotificationCompat.MessagingStyle.Message newest = style.getMessages().get(at);
        final String message = newest.getTimestamp() + "|" + newest.getText() + "|";
        final String now = message + hasPicture;
        final String before = SHOWN.get(key);
        if (at < style.getMessages().size() - 1) {
            if (before == null) SHOWN.put(key, now);
            if (before == null || before.startsWith(message)) return "own message";
        }
        if (now.equals(before)) return "already shown";
        SHOWN.remove(key);
        SHOWN.put(key, now);
        return null;
    }

    /** The text to show if the last message of the chat is the user's own, else null. */
    public static CharSequence textBeforeOwn(final Notification notification) {
        final NotificationCompat.MessagingStyle style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification);
        if (style == null) return null;
        final int at = newestReceived(style);
        return at < 0 || at == style.getMessages().size() - 1 ? null : style.getMessages().get(at).getText();
    }

    /** A chat, whose messages are compared one by one here. */
    public static boolean handles(final Notification notification) {
        final NotificationCompat.MessagingStyle style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification);
        return style != null && !style.getMessages().isEmpty();
    }

    private static int newestReceived(final NotificationCompat.MessagingStyle style) {
        final List<NotificationCompat.MessagingStyle.Message> messages = style.getMessages();
        for (int i = messages.size() - 1; i >= 0; i--) {
            final Person from = messages.get(i).getPerson();
            if (from != null && (from.getKey() == null || !from.getKey().equals(style.getUser().getKey()))) return i;
        }
        return -1;
    }
}
