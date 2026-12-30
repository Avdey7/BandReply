package com.avdey.bandreply;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Two tabs. "Home" shows the state and only the next step to do, "Settings" holds the switches in groups. */
public final class MainActivity extends Activity {
    private LinearLayout page;
    private ScrollView scroll;
    private TextView home, tune;
    private boolean settings;
    private String shown = "";
    private final Handler tick = new Handler(Looper.getMainLooper());
    private final Runnable again = new Runnable() { @Override public void run() { draw(); tick.postDelayed(this, 2000); } };

    private static final class Step {
        final boolean ok; final String title, why, go, more; final Runnable act, act2;
        Step(boolean ok, String title, String why, String go, Runnable act, String more, Runnable act2) {
            this.ok = ok; this.title = title; this.why = why; this.go = go; this.act = act; this.more = more; this.act2 = act2;
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        settings = b != null ? b.getBoolean("settings") : getIntent().getBooleanExtra("settings", false);
        page = column();
        scroll = new ScrollView(this);
        scroll.addView(page);
        LinearLayout tabs = new LinearLayout(this), root = column();
        tabs.setBackgroundColor(getColor(R.color.card));
        home = tab(tabs, "Home", R.drawable.ic_home, false);
        tune = tab(tabs, "Settings", R.drawable.ic_tune, true);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(tabs, new LinearLayout.LayoutParams(-1, -2));
        root.setBackgroundColor(getColor(R.color.paper));
        root.setOnApplyWindowInsetsListener((v, i) -> {
            android.graphics.Insets x = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            page.setPadding(dp(16) + x.left, dp(16) + x.top, dp(16) + x.right, dp(24));
            tabs.setPadding(x.left, 0, x.right, x.bottom);
            return i;
        });
        setContentView(root);
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putBoolean("settings", settings); }
    @Override protected void onResume() { super.onResume(); shown = ""; again.run(); }
    @Override protected void onPause() { tick.removeCallbacks(again); super.onPause(); }

    private TextView tab(LinearLayout bar, String name, int icon, boolean which) {
        TextView t = new TextView(this);
        t.setText(name);
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(10), 0, dp(10));
        t.setMinHeight(dp(64));
        t.setCompoundDrawablesWithIntrinsicBounds(0, icon, 0, 0);
        t.setCompoundDrawablePadding(dp(3));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(getColor(R.color.line)), null, new GradientDrawable()));
        t.setOnClickListener(v -> { if (settings != which) { settings = which; shown = ""; draw(); scroll.scrollTo(0, 0); } });
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        return t;
    }

    private void draw() {
        for (TextView t : new TextView[] {home, tune}) {
            boolean on = (t == tune) == settings;
            int c = getColor(on ? R.color.ink : R.color.soft);
            t.setSelected(on);
            t.setTextColor(c);
            t.setCompoundDrawableTintList(ColorStateList.valueOf(c));
            t.setTypeface(Typeface.create(on ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        }
        if (settings) { if (!shown.equals("settings")) { shown = "settings"; page.removeAllViews(); drawSettings(); } return; }

        boolean access = getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this, Inbox.class));
        boolean bridge = Bridge.gadgetbridge(this) != null, free = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        long seen = Bridge.prefs(this).getLong("seen", 0);
        String log = Bridge.prefs(this).getString("log", "");
        String state = access + "|" + bridge + "|" + free + "|" + seen / 1000 + "|" + System.currentTimeMillis() / 60000 + "|" + log;
        if (state.equals(shown)) return;   // nothing changed: keep scroll and focus
        shown = state;
        page.removeAllViews();
        drawHome(new Step[] {
            new Step(access, "Notification access", "Lets the app see new messages and press Reply in them. If the switch is gray: App settings, the ⋮ menu at the top, Allow restricted settings.",
                "Allow access", () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(this, Inbox.class).flattenToString())), "App settings", this::details),
            new Step(free, "Background work", "Set Battery to Unrestricted, or the phone may put the app to sleep and replies will not go out.", "Open settings", this::details, null, null),
            new Step(bridge, "Gadgetbridge", "It connects the phone to the band. You need the build from the BandReply repository.", null, null, null, null),
            new Step(seen > 0, "Band", "In Gadgetbridge open the band's settings, Developer settings, Intent API, and turn on “Allow 3rd party apps to interact with watch apps”. Then open Reply on the band.",
                bridge ? "Open Gadgetbridge" : null, this::openBridge, null, null)
        }, seen, log);
    }

    private void drawHome(Step[] steps, long seen, String log) {
        title("BandReply");
        int left = 0;
        Step next = null;
        for (Step s : steps) if (!s.ok) { left++; if (next == null) next = s; }
        LinearLayout card = card(0);
        if (next == null) {
            text(card, "All set", 24, true, R.color.ink, 0);
            text(card, "The band was last connected " + ago(seen) + ".", 16, false, R.color.soft, 4);
            button(card, "Open Reply on the band", true, () -> {
                Bridge.launch(this);
                Bridge.note(this, "Test: asked the band to open Reply");
                draw();
            });
            button(card, "Send a test message", false, this::test);
        } else {
            // One thing to do at a time, the rest is only a list.
            text(card, left == 1 ? "One step left" : left + " steps left", 15, true, R.color.soft, 0);
            text(card, next.title, 24, true, R.color.ink, 4);
            text(card, next.why, 16, false, R.color.soft, 6);
            if (next.go != null) button(card, next.go, true, next.act);
            if (next.more != null) button(card, next.more, false, next.act2);
            LinearLayout list = group("Setup");
            for (Step s : steps) text(list, (s.ok ? "✓   " : "○   ") + s.title, 16, s == next, s == next || s.ok ? R.color.ink : R.color.soft, s == steps[0] ? 0 : 12);
        }
        if (!log.isEmpty()) {
            String[] lines = log.split("\n");
            LinearLayout last = group("Recent activity");
            for (int i = 0; i < Math.min(6, lines.length); i++) text(last, lines[i], 15, false, R.color.soft, i == 0 ? 0 : 8);
        }
    }

    private void drawSettings() {
        title("Settings");
        toggle(group("Messages"), "all", "Messengers", "Besides texts, show WhatsApp, Telegram and other chats that have a Reply button");
        LinearLayout band = group("On the band");
        toggle(band, "done", "Clear after replying", "Marks the chat as read and removes the notification from the phone and the band");
        toggle(band, "auto", "Open right away", "A new message opens on the band by itself");
        LinearLayout safe = group("Protection");
        text(safe, "Sign-in codes stay off the band", 17, false, R.color.ink, 0);
        text(safe, "Messages with one-time codes stay on the phone. This is always on.", 14, false, R.color.soft, 4);
        LinearLayout phone = group("Phone");
        button(phone, "Notification access", false, () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        button(phone, "Battery and permissions", false, this::details);
    }

    private static String ago(long at) {
        long m = (System.currentTimeMillis() - at) / 60000;
        return m < 1 ? "just now" : m < 60 ? m + " min ago" : m < 1440 ? m / 60 + " h ago" : m / 1440 + " d ago";
    }

    // ---- pieces ----
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }

    private void title(String s) {
        TextView t = text(page, s, 28, true, R.color.ink, 4);
        t.setAccessibilityHeading(true);
        t.setPadding(dp(4), 0, 0, dp(12));
    }

    private LinearLayout group(String name) {
        TextView t = text(page, name, 15, true, R.color.soft, 20);
        t.setAccessibilityHeading(true);
        t.setPadding(dp(4), 0, 0, 0);
        return card(8);
    }

    private LinearLayout card(int top) {
        LinearLayout l = column();
        l.setBackground(shape(R.color.card, 20));
        l.setPadding(dp(18), dp(18), dp(18), dp(18));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        page.addView(l, p);
        return l;
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(getColor(color));
        g.setCornerRadius(dp(radius));
        return g;
    }

    /** The switch takes the whole row, so a tap on its words works too. */
    private void toggle(LinearLayout into, String key, String name, String what) {
        SpannableStringBuilder s = new SpannableStringBuilder(name).append("\n").append(what);
        s.setSpan(new RelativeSizeSpan(0.82f), name.length(), s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new ForegroundColorSpan(getColor(R.color.soft)), name.length(), s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        Switch w = new Switch(this);
        w.setText(s);
        w.setTextSize(17);
        w.setTextColor(getColor(R.color.ink));
        w.setLineSpacing(0, 1.15f);
        w.setMinHeight(dp(56));
        w.setSwitchPadding(dp(16));
        // Like on the band: a white track means on.
        int[][] states = {{android.R.attr.state_checked}, {}};
        w.setSplitTrack(false);   // otherwise the track is cut out around the knob
        w.setTrackDrawable(track());
        w.setThumbDrawable(thumb());
        w.setTrackTintList(new ColorStateList(states, new int[] {getColor(R.color.ink), getColor(R.color.button)}));
        w.setThumbTintList(new ColorStateList(states, new int[] {getColor(R.color.card), getColor(R.color.soft)}));
        w.setChecked(Bridge.prefs(this).getBoolean(key, key.equals("done")));
        w.setOnCheckedChangeListener((v, on) -> { Bridge.prefs(this).edit().putBoolean(key, on).apply(); Inbox.reload(); });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = into.getChildCount() == 0 ? 0 : dp(16);
        into.addView(w, p);
    }

    private Drawable track() {
        GradientDrawable g = shape(R.color.ink, 15);
        g.setSize(dp(52), dp(30));
        return g;
    }
    private Drawable thumb() {
        GradientDrawable g = shape(R.color.ink, 15);
        g.setSize(dp(30), dp(30));
        g.setStroke(dp(6), android.graphics.Color.TRANSPARENT);   // keeps the knob 3 dp inside the track
        return g;
    }

    private TextView text(LinearLayout into, String s, int size, boolean bold, int color, int top) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(getColor(color));
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setLineSpacing(0, 1.15f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        into.addView(t, p);
        return t;
    }

    private void button(LinearLayout into, String s, boolean main, Runnable r) {
        TextView b = text(into, s, 17, true, R.color.ink, into.getChildCount() == 0 ? 0 : main ? 16 : 8);
        Drawable base = shape(main ? R.color.button : R.color.button2, 26);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33888888), base, null));
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(52));
        b.setPadding(dp(16), dp(10), dp(16), dp(10));
        b.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v, android.view.accessibility.AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(v, i);
                i.setClassName("android.widget.Button");
            }
        });
        b.setOnClickListener(v -> { try { r.run(); } catch (RuntimeException e) { details(); } });
    }

    private void test() {
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {android.Manifest.permission.POST_NOTIFICATIONS}, 1);
            return;
        }
        TestMessage.show(this);
        draw();
    }
    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        super.onRequestPermissionsResult(code, names, results);
        if (results.length > 0 && results[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) test();
        else { Bridge.note(this, "Test message: allow notifications for BandReply first"); draw(); }
    }

    private void openBridge() {
        String p = Bridge.gadgetbridge(this);
        Intent i = p == null ? null : getPackageManager().getLaunchIntentForPackage(p);
        if (i != null) startActivity(i);
    }
    private void details() { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
