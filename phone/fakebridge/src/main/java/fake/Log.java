package fake;

public class Log extends android.content.BroadcastReceiver {
    @Override public void onReceive(android.content.Context c, android.content.Intent i) {
        if ("fake.PRESS".equals(i.getAction())) {   // the same call as in gadgetbridge/reply-button.patch
            c.getApplicationContext().sendOrderedBroadcast(new android.content.Intent("com.avdey.bandreply.OPEN_NOTIFICATION").setPackage("com.avdey.bandreply")
                .addFlags(android.content.Intent.FLAG_RECEIVER_FOREGROUND | android.content.Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                .putExtra("device", "AA:BB:CC:DD:EE:FF").putExtra("app", i.getStringExtra("app")).putExtra("allowed", true).putExtra("key", i.getStringExtra("key")),
                null, new android.content.BroadcastReceiver() {
                    @Override public void onReceive(android.content.Context x, android.content.Intent r) { android.util.Log.i("FAKEBRIDGE", "PRESS " + (getResultCode() == -1 ? "band" : "phone")); }
                }, null, 0, null, null);
            return;
        }
        if ("fake.DISMISS".equals(i.getAction())) { Listener.live.cancelNotification(i.getStringExtra("key")); return; }   // "Dismiss" on the band
        android.util.Log.i("FAKEBRIDGE", i.getAction().replaceAll(".*\\.", "") + " " + i.getStringExtra("payload"));
    }
}
