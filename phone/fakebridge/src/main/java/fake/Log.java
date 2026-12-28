package fake;

public class Log extends android.content.BroadcastReceiver {
    @Override public void onReceive(android.content.Context c, android.content.Intent i) {
        android.util.Log.i("FAKEBRIDGE", i.getAction().replaceAll(".*\\.", "") + " " + i.getStringExtra("payload"));
    }
}
