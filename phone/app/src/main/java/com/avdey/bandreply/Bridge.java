package com.avdey.bandreply;

import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.text.format.DateFormat;

import org.json.JSONObject;

import java.util.Date;

/** The way to the band: Gadgetbridge's intent API. */
final class Bridge {
    static final String[] GADGETBRIDGE = {"nodomain.freeyourgadget.gadgetbridge.nightly", "nodomain.freeyourgadget.gadgetbridge"};
    private static final String COMMAND = "nodomain.freeyourgadget.gadgetbridge.command.";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("bandreply", Context.MODE_PRIVATE); }

    static String gadgetbridge(Context c) {
        for (String p : GADGETBRIDGE) {
            try { c.getPackageManager().getPackageInfo(p, 0); return p; } catch (PackageManager.NameNotFoundException e) { /* next */ }
        }
        return null;
    }

    /** The band's address comes with its first message, so nobody has to type it. */
    static void remember(Context c, String device) {
        if (device != null && BluetoothAdapter.checkBluetoothAddress(device.toUpperCase()))
            prefs(c).edit().putString("device", device).putLong("seen", System.currentTimeMillis()).apply();
    }

    static boolean send(Context c, JSONObject message) { return command(c, "SEND_WATCH_APP_MESSAGE", message.toString()); }
    static boolean launch(Context c) { return command(c, "LAUNCH_WATCH_APP", null); }

    private static boolean command(Context c, String name, String payload) {
        String pkg = gadgetbridge(c), device = prefs(c).getString("device", null);
        if (pkg == null || device == null) return false;
        Intent i = new Intent(COMMAND + name).setPackage(pkg).putExtra("device", device).putExtra("appId", c.getPackageName());
        c.sendBroadcast(payload == null ? i : i.putExtra("payload", payload));
        return true;
    }

    /** A short diary for the main screen. It holds no names and no message text. */
    static synchronized void note(Context c, String what) {
        String line = DateFormat.format("HH:mm:ss", new Date()) + "  " + what, old = prefs(c).getString("log", "");
        String[] all = (line + "\n" + old).split("\n");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(12, all.length); i++) b.append(all[i]).append('\n');
        prefs(c).edit().putString("log", b.toString().trim()).apply();
    }

    private Bridge() {}
}
