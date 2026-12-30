package com.avdey.bandreply;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Person;
import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/** A message to oneself: a notification with a Reply button, like the one of a real chat. The answer stays on this phone. */
public final class TestMessage extends BroadcastReceiver {
    private static final String CHANNEL = "test", TEXT = "text", REPLY = "reply";
    private static final int ID = 1;

    static void show(Context c) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel(CHANNEL, "Test message", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent back = PendingIntent.getBroadcast(c, 0, new Intent(c, TestMessage.class).setAction(REPLY), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        Person me = new Person.Builder().setName("Me").build(), test = new Person.Builder().setName("Test").build();
        m.cancel(ID);
        m.notify(ID, new Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_front)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .setStyle(new Notification.MessagingStyle(me).addMessage("Answer me from the band", System.currentTimeMillis(), test))
            .addAction(new Notification.Action.Builder(null, "Reply", back).addRemoteInput(new RemoteInput.Builder(TEXT).setLabel("Reply").build()).build())
            .setAutoCancel(true)
            .build());
        Bridge.note(c, "Test message shown");
    }

    @Override public void onReceive(Context c, Intent in) {
        if (!REPLY.equals(in.getAction())) { show(c); return; }
        Bundle b = RemoteInput.getResultsFromIntent(in);
        CharSequence text = b == null ? null : b.getCharSequence(TEXT);
        Bridge.note(c, text == null ? "Test failed: the reply came without text" : "Test passed, your reply: " + text);
        c.getSystemService(NotificationManager.class).cancel(ID);
    }
}
