package com.avdey.bandreply;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.provider.Telephony;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Keeps the latest messages that can be answered, in memory only. */
public final class Inbox extends NotificationListenerService {
    static final int MAX = 6, TEXT = 240, NAME = 30;
    private static final long DAY = 24 * 60 * 60 * 1000L, OPEN = 5 * 60 * 1000L, FRESH = 20 * 1000L;

    /** [id] is random and only ever sent to the band, so knowing it proves that a reply comes from there. */
    private static final class Item {
        String id, key, who, text; long at; Notification.Action reply;
        /** Its notification is gone, so it is no longer listed. It is still kept here: an answer to it may be half typed on the band. */
        boolean gone;
        /** The person cleared it, so it stays gone even if the messaging app shows the same message again. */
        boolean cleared;
    }

    private static final Pattern READ = Pattern.compile("mark (as )?read|прочитан|прочитат", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static volatile Inbox live;
    private static final List<Item> ITEMS = new ArrayList<>();
    /** What was last answered from the band in each chat: the message's time and text, and the answer itself. */
    private static final class Answered {
        final long at; final String text, reply;
        Answered(long at, String text, String reply) { this.at = at; this.text = text; this.reply = reply; }
        /** Text messages carry whole seconds, so two of them may share one time. */
        boolean newer(long when, CharSequence what) { return when > at || (when == at && what != null && !text.isEmpty() && !cut(what.toString(), TEXT).equals(text)); }
    }
    private static final Map<String, Answered> ANSWERED = new HashMap<>();
    private static final List<String> DONE = new ArrayList<>();
    private static final SecureRandom RANDOM = new SecureRandom();
    /** When the band app last spoke: new messages are pushed only while it is likely open. */
    static volatile long bandAt;
    /** The message whose button was pressed: the band app starts typing an answer to it as soon as it asks for the list. */
    private static String openId;
    private static long openAt;

    static boolean running() { return live != null; }
    static void wake(Context c) { requestRebind(new ComponentName(c, Inbox.class)); }

    @Override public void onListenerConnected() {
        live = this;
        StatusBarNotification[] now = getActiveNotifications();
        if (now != null) for (StatusBarNotification s : now) take(s, false);
    }
    /** A switch was changed: apply it to what is on the phone now, not only to the next message. */
    static void reload() {
        Inbox me = live;
        if (me == null) return;
        synchronized (ITEMS) { ITEMS.clear(); }
        me.onListenerConnected();
    }
    @Override public void onListenerDisconnected() { live = null; }
    @Override public void onDestroy() { live = null; super.onDestroy(); }

    @Override public void onNotificationPosted(StatusBarNotification s) {
        Item i = take(s, false);
        if (i == null) return;
        long quiet = System.currentTimeMillis() - bandAt;
        // The band app never opens by itself: the notification already announces the message, and two of them look like a double.
        if (quiet > OPEN) return;
        try { Bridge.send(this, new JSONObject().put("t", "new").put("item", json(i))); } catch (JSONException e) { /* cannot happen with these types */ }
    }

    private static void show(Context c, String id) {
        synchronized (ITEMS) { openId = id; openAt = System.currentTimeMillis(); }
        Bridge.launch(c);
    }

    /**
     * The button of a notification was pressed on the band. True if the band takes over, false if the phone should open it as usual.
     * A chat never falls back to the phone: if its message cannot be found, the band shows the list instead.
     */
    static boolean open(Context c, String key, String app) {
        Inbox me = live;
        StatusBarNotification found = null;
        if (me != null && key != null) {
            // The button was pressed for this very notification, so it counts even if messengers are off in the settings.
            StatusBarNotification[] one = me.getActiveNotifications(new String[] {key});
            if (one != null) for (StatusBarNotification s : one) { found = s; me.take(s, true); }
        }
        String id = null;
        synchronized (ITEMS) { for (Item i : ITEMS) if (i.key.equals(key)) id = i.id; }
        if (id == null) {
            boolean sms = app != null && (app.equals(Telephony.Sms.getDefaultSmsPackage(c)) || app.equals(c.getPackageName()));
            Bridge.note(c, "Button: " + (me == null ? "notification access is not connected" : key == null ? "Gadgetbridge no longer knows this notification"
                : found == null ? "the notification is gone from the phone" : replyOf(found.getNotification()) == null ? "this notification has no Reply" : "this message is not sent to the band")
                + (sms ? ", showing the list" : ", opening on the phone"));
            if (!sms) return false;
            synchronized (ITEMS) { openId = null; }
            Bridge.launch(c);
            return true;
        }
        Bridge.note(c, "Button: opening the keyboard on the band");
        show(c, id);
        // If the app was already open on the band it will not ask again, so tell it.
        if (System.currentTimeMillis() - bandAt < OPEN) try { Bridge.send(c, list()); } catch (JSONException e) { /* cannot happen with these types */ }
        return true;
    }

    private Item take(StatusBarNotification s, boolean any) {
        Notification n = s.getNotification();
        if (n == null || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return null;
        if (!any && !s.getPackageName().equals(getPackageName()) && !s.getPackageName().equals(Telephony.Sms.getDefaultSmsPackage(this)) && !Bridge.prefs(this).getBoolean("all", false)) return null;
        Notification.Action reply = replyOf(n);
        if (reply == null) return null;

        CharSequence who = n.extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE), text = n.extras.getCharSequence(Notification.EXTRA_TEXT);
        if (who == null || who.length() == 0) who = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        Parcelable[] past = n.extras.getParcelableArray(Notification.EXTRA_MESSAGES);
        long at = s.getPostTime();
        if (past != null && past.length > 0) {
            List<Notification.MessagingStyle.Message> all = Notification.MessagingStyle.Message.getMessagesFromBundleArray(past);
            if (!all.isEmpty()) {
                Notification.MessagingStyle.Message last = all.get(all.size() - 1);
                if (last.getSenderPerson() == null) {   // our own reply, shown back by the messaging app
                    last = crossed(s.getKey(), all);
                    if (last == null) return null;
                }
                if (last.getText() != null) text = last.getText();
                at = last.getTimestamp();
            }
        }
        if (who == null || who.toString().trim().isEmpty() || text == null || Codes.secret(text.toString())) return null;

        Item i = new Item();
        byte[] b = new byte[12];
        RANDOM.nextBytes(b);
        StringBuilder id = new StringBuilder();
        for (byte x : b) id.append(String.format("%02x", x));
        i.id = id.toString(); i.key = s.getKey(); i.who = cut(who.toString(), NAME); i.text = cut(text.toString(), TEXT); i.at = at; i.reply = reply;
        synchronized (ITEMS) {
            for (Item o : ITEMS) if (o.key.equals(i.key) && o.text.equals(i.text) && o.at == i.at) {   // same message, notification redrawn
                o.reply = reply;
                if (any || !o.cleared) o.gone = o.cleared = false;
                return null;
            }
            // One line per conversation. The id stays while the sender is the same: a second message may arrive during typing.
            for (Item o : ITEMS) if (o.key.equals(i.key) && o.who.equals(i.who)) i.id = o.id;
            ITEMS.removeIf(o -> o.key.equals(i.key));
            ITEMS.add(0, i);
            while (ITEMS.size() > 4 * MAX) ITEMS.remove(ITEMS.size() - 1);
        }
        return i;
    }

    /** A message that crossed with an answer from the band is sorted before that answer. It is new all the same. Null if there is none. */
    private static Notification.MessagingStyle.Message crossed(String key, List<Notification.MessagingStyle.Message> all) {
        Answered a;
        synchronized (ITEMS) { a = ANSWERED.get(key); }
        if (a == null) return null;
        for (int i = all.size() - 1; i >= 0; i--) {
            Notification.MessagingStyle.Message m = all.get(i);
            if (m.getSenderPerson() != null) return a.newer(m.getTimestamp(), m.getText()) ? m : null;
            if (!a.reply.contentEquals(String.valueOf(m.getText()).trim())) return null;   // answered on the phone since
        }
        return null;
    }

    private static Notification.Action replyOf(Notification n) {
        if (n.actions == null) return null;
        for (Notification.Action a : n.actions) {
            if (a.getRemoteInputs() == null || a.actionIntent == null) continue;
            for (RemoteInput r : a.getRemoteInputs()) if (r.getAllowFreeFormInput()) return a;
        }
        return null;
    }

    private static String cut(String s, int max) {
        s = s.replaceAll("\\s+", " ").trim();
        return s.codePointCount(0, s.length()) <= max ? s : s.substring(0, s.offsetByCodePoints(0, max - 1)) + "…";
    }

    private static JSONObject json(Item i) throws JSONException {
        return new JSONObject().put("id", i.id).put("who", i.who).put("text", i.text).put("at", i.at);
    }

    static JSONObject list() throws JSONException {
        JSONArray a = new JSONArray();
        synchronized (ITEMS) {
            ITEMS.removeIf(i -> System.currentTimeMillis() - i.at > DAY);
            ITEMS.sort((x, y) -> Long.compare(y.at, x.at));
            // The one whose button was just pressed goes along even if pressing it cleared the notification.
            for (Item i : ITEMS) if (a.length() < MAX && (!i.gone || (i.id.equals(openId) && System.currentTimeMillis() - openAt < FRESH))) a.put(json(i));
        }
        JSONObject l = new JSONObject().put("t", "list").put("on", running()).put("items", a);
        synchronized (ITEMS) {
            if (openId != null && System.currentTimeMillis() - openAt < FRESH) l.put("open", openId).put("write", true);
        }
        return l;
    }

    /** Swiped away on the band: forget it and clear its notification. The chat stays unread. */
    static void drop(Context c, String id) {
        Item item = null;
        synchronized (ITEMS) { for (Item i : ITEMS) if (i.id.equals(id)) item = i; if (item != null) ITEMS.remove(item); }
        if (item == null) return;
        StatusBarNotification s = seen(item.key, new Answered(item.at, item.text, ""));
        Inbox me = live;
        if (s != null && me != null) me.cancelNotification(s.getKey());
        Bridge.note(c, "Removed on the band");
    }

    /** A message is listed for as long as its notification is there: answered, read or cleared, on the phone or on the band, it goes everywhere. */
    @Override public void onNotificationRemoved(StatusBarNotification s, RankingMap ranking, int reason) {
        boolean app = reason == REASON_APP_CANCEL || reason == REASON_APP_CANCEL_ALL, any = false;
        synchronized (ITEMS) {
            for (Item i : ITEMS) if (i.key.equals(s.getKey()) && !i.gone) { i.gone = any = true; i.cleared = !app; }
        }
        // If the app is open on the band, the message leaves its list at once.
        if (any && System.currentTimeMillis() - bandAt < OPEN) try {
            JSONObject l = list();
            l.remove("open"); l.remove("write");
            Bridge.send(this, l);
        } catch (JSONException e) { /* cannot happen with these types */ }
    }

    /**
     * An answered chat is done: mark it as read with its own button, then clear it from the phone, and so from the band.
     * Not if something newer has come in since: that has not been seen yet. "Mark as read" covers the whole chat, with a message
     * that is only just arriving too, so it is pressed at once, and not at all where answering already marks the chat (Google Messages).
     */
    private static void finish(String key, Answered answered) {
        Handler h = new Handler(Looper.getMainLooper());
        h.postDelayed(() -> {
            StatusBarNotification s = seen(key, answered);
            if (s == null || s.getNotification().actions == null || s.getPackageName().equals("com.google.android.apps.messaging")) return;
            for (Notification.Action a : s.getNotification().actions) {
                if (a.actionIntent == null || a.getRemoteInputs() != null) continue;
                if (a.getSemanticAction() != Notification.Action.SEMANTIC_ACTION_MARK_AS_READ && !READ.matcher(String.valueOf(a.title)).find()) continue;
                try { a.actionIntent.send(); } catch (PendingIntent.CanceledException e) { /* already gone */ }
                return;
            }
        }, 250);
        // The messaging app first redraws the notification with the answer in it, so give it a moment.
        h.postDelayed(() -> {
            StatusBarNotification s = seen(key, answered);
            Inbox me = live;
            if (s != null && me != null) me.cancelNotification(s.getKey());
        }, 3000);
    }

    /** The chat's notification, if it is still there and holds nothing newer than the answered message. */
    private static StatusBarNotification seen(String key, Answered answered) {
        Inbox me = live;
        StatusBarNotification[] one = me == null ? null : me.getActiveNotifications(new String[] {key});
        if (one == null || one.length == 0) return null;
        Bundle x = one[0].getNotification().extras;
        Parcelable[] past = x.getParcelableArray(Notification.EXTRA_MESSAGES);
        if (past == null) {   // no history to look at: it may only go if it still shows the answered message, or the answer
            CharSequence text = x.getCharSequence(Notification.EXTRA_TEXT);
            String now = text == null ? "" : cut(text.toString(), TEXT);
            return now.equals(answered.text) || (!answered.reply.isEmpty() && now.endsWith(cut(answered.reply, TEXT))) ? one[0] : null;
        }
        for (Notification.MessagingStyle.Message m : Notification.MessagingStyle.Message.getMessagesFromBundleArray(past))
            if (m.getSenderPerson() != null && answered.newer(m.getTimestamp(), m.getText())) return null;
        return one[0];
    }

    /** Types the text into the message's own Reply button. Returns null, or the reason it did not work. */
    static String reply(Context c, String id, String nonce, String text, long at) {
        Item item = null;
        synchronized (ITEMS) {
            if (DONE.contains(nonce)) return null;   // the band repeated a request that already went through
            for (Item i : ITEMS) if (i.id.equals(id)) item = i;
            if (item == null) return "old";
            DONE.add(nonce);
            if (DONE.size() > 20) DONE.remove(0);
        }
        Bundle answer = new Bundle();
        for (RemoteInput r : item.reply.getRemoteInputs()) if (r.getAllowFreeFormInput()) answer.putCharSequence(r.getResultKey(), text);
        Intent fill = new Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
        RemoteInput.addResultsToIntent(item.reply.getRemoteInputs(), fill, answer);
        RemoteInput.setResultsSource(fill, RemoteInput.SOURCE_FREE_FORM_INPUT);
        long answered = at > 0 ? at : item.at;   // what was on the band while typing, not what may have come in since
        Answered mark = new Answered(answered, answered == item.at ? item.text : "", text);
        synchronized (ITEMS) { ANSWERED.put(item.key, mark); }
        try {
            item.reply.actionIntent.send(c, 0, fill);
            synchronized (ITEMS) { ITEMS.removeIf(i -> i.id.equals(id) && i.at <= answered); }
            if (Bridge.prefs(c).getBoolean("done", true)) finish(item.key, mark);
            return null;
        } catch (PendingIntent.CanceledException e) {
            synchronized (ITEMS) { DONE.remove(nonce); }
            return "closed";
        }
    }
}
