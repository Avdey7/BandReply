package com.avdey.bandreply;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Messages of the band app, passed on by Gadgetbridge. Another app could forge this broadcast, so:
 * a list is only ever sent to Gadgetbridge, and a reply needs the random id of a message, which only the band was told.
 */
public final class FromBand extends BroadcastReceiver {
    private static final int LONGEST = 600;

    static final String OPEN = "com.avdey.bandreply.OPEN_NOTIFICATION";

    @Override public void onReceive(Context c, Intent in) {
        if (OPEN.equals(in.getAction())) { button(c, in); return; }
        String payload = in.getStringExtra("payload");
        if (payload == null || payload.length() > 8000 || !c.getPackageName().equals(in.getStringExtra("appId"))) return;
        try {
            JSONObject m = new JSONObject(payload);
            Inbox.bandAt = System.currentTimeMillis();
            switch (m.optString("t")) {
                case "hi": {
                    Bridge.remember(c, in.getStringExtra("device"));
                    if (Inbox.running()) { list(c); break; }
                    // The process was just started for this broadcast: give the listener a moment to connect.
                    Inbox.wake(c);
                    PendingResult hold = goAsync();
                    new Handler(Looper.getMainLooper()).postDelayed(() -> { list(c); hold.finish(); }, 2500);
                    break;
                }
                case "send": {
                    String id = m.optString("id"), n = m.optString("n"), text = m.optString("text").trim();
                    String why = text.isEmpty() || text.length() > LONGEST || n.isEmpty() ? "text" : Inbox.reply(c, id, n, text);
                    Bridge.note(c, why == null ? "Ответ отправлен" : "Ответ не ушёл: " + ("text".equals(why) ? "пустой или слишком длинный текст" : "этого сообщения уже нет на телефоне"));
                    JSONObject back = new JSONObject().put("t", why == null ? "ok" : "no").put("n", n);
                    if (why != null) back.put("why", why);
                    Bridge.send(c, back);
                    break;
                }
                default:
            }
        } catch (JSONException e) {
            Bridge.note(c, "Непонятное сообщение с браслета");
        }
    }

    /** Gadgetbridge asks whether we take the notification. Without RESULT_OK it opens on the phone as usual. */
    private void button(Context c, Intent in) {
        String key = in.getStringExtra("key");
        if (key == null) return;
        Bridge.remember(c, in.getStringExtra("device"));
        if (Inbox.running()) { if (Inbox.open(c, key)) setResultCode(Activity.RESULT_OK); return; }
        Inbox.wake(c);
        PendingResult hold = goAsync();
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (Inbox.open(c, key)) hold.setResultCode(Activity.RESULT_OK);
            hold.finish();
        }, 2500);
    }

    private static void list(Context c) {
        try {
            JSONObject l = Inbox.list();
            Bridge.note(c, "Браслет на связи, сообщений: " + l.getJSONArray("items").length());
            Bridge.send(c, l);
        } catch (JSONException e) { /* cannot happen with these types */ }
    }
}
