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

/** Two tabs. "Главная" shows the state and only the next step to do, "Настройки" holds the switches in groups. */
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
        home = tab(tabs, "Главная", R.drawable.ic_home, false);
        tune = tab(tabs, "Настройки", R.drawable.ic_tune, true);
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
            int c = getColor(on ? R.color.done : R.color.soft);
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
            new Step(access, "Доступ к уведомлениям", "Чтобы видеть новые сообщения и нажимать в них «Ответить». Если переключатель серый, открой настройки приложения, меню ⋮ вверху, «Разрешить ограниченные настройки».",
                "Дать доступ", () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(this, Inbox.class).flattenToString())), "Настройки приложения", this::details),
            new Step(free, "Работа в фоне", "Выбери для батареи «Без ограничений», иначе телефон усыпит приложение и ответы не дойдут.", "Открыть настройки", this::details, null, null),
            new Step(bridge, "Gadgetbridge", "Он связывает телефон с браслетом. Нужна сборка из репозитория BandReply.", null, null, null, null),
            new Step(seen > 0, "Браслет", "В Gadgetbridge включи у браслета «Allow 3rd party apps to interact with watch apps», потом открой «Ответ» на браслете.",
                bridge ? "Открыть Gadgetbridge" : null, this::openBridge, null, null)
        }, seen, log);
    }

    private void drawHome(Step[] steps, long seen, String log) {
        title("BandReply");
        int left = 0;
        Step next = null;
        for (Step s : steps) if (!s.ok) { left++; if (next == null) next = s; }
        LinearLayout card = card(0);
        if (next == null) {
            text(card, "Всё готово", 24, true, R.color.ink, 0);
            text(card, "Браслет был на связи " + ago(seen) + ".", 16, false, R.color.soft, 4);
            button(card, "Открыть «Ответ» на браслете", true, () -> {
                Bridge.launch(this);
                Bridge.note(this, "Проверка: прошу браслет открыть «Ответ»");
                draw();
            });
        } else {
            // One thing to do at a time, the rest is only a list.
            text(card, left == 1 ? "Остался один шаг" : "Осталось шагов: " + left, 15, true, R.color.done, 0);
            text(card, next.title, 24, true, R.color.ink, 4);
            text(card, next.why, 16, false, R.color.soft, 6);
            if (next.go != null) button(card, next.go, true, next.act);
            if (next.more != null) button(card, next.more, false, next.act2);
            LinearLayout list = group("Настройка");
            for (Step s : steps) text(list, (s.ok ? "✓   " : "○   ") + s.title, 16, s == next, s.ok ? R.color.done : s == next ? R.color.ink : R.color.soft, s == steps[0] ? 0 : 12);
        }
        if (!log.isEmpty()) {
            String[] lines = log.split("\n");
            LinearLayout last = group("Последние события");
            for (int i = 0; i < Math.min(4, lines.length); i++) text(last, lines[i], 15, false, R.color.soft, i == 0 ? 0 : 8);
        }
    }

    private void drawSettings() {
        title("Настройки");
        toggle(group("Какие сообщения"), "all", "Мессенджеры", "Кроме СМС показывать на браслете WhatsApp, Telegram и другие чаты, где есть кнопка «Ответить»");
        toggle(group("На браслете"), "auto", "Открывать сразу", "Новое сообщение само появляется на экране браслета");
        LinearLayout safe = group("Защита");
        text(safe, "Коды входа не уходят на браслет", 17, false, R.color.ink, 0);
        text(safe, "Сообщения с одноразовыми кодами остаются только на телефоне. Это включено всегда.", 14, false, R.color.soft, 4);
        LinearLayout phone = group("Телефон");
        button(phone, "Доступ к уведомлениям", false, () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        button(phone, "Батарея и разрешения", false, this::details);
    }

    private static String ago(long at) {
        long m = (System.currentTimeMillis() - at) / 60000;
        return m < 1 ? "только что" : m < 60 ? m + " мин назад" : m < 1440 ? m / 60 + " ч назад" : m / 1440 + " дн назад";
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
        w.setChecked(Bridge.prefs(this).getBoolean(key, false));
        w.setOnCheckedChangeListener((v, on) -> { Bridge.prefs(this).edit().putBoolean(key, on).apply(); Inbox.reload(); });
        into.addView(w, new LinearLayout.LayoutParams(-1, -2));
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
        TextView b = text(into, s, 17, true, main ? R.color.on_done : R.color.done, into.getChildCount() == 0 ? 0 : main ? 16 : 8);
        Drawable base = main ? shape(R.color.done, 26) : shape(R.color.paper, 26);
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

    private void openBridge() {
        String p = Bridge.gadgetbridge(this);
        Intent i = p == null ? null : getPackageManager().getLaunchIntentForPackage(p);
        if (i != null) startActivity(i);
    }
    private void details() { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
