package com.avdey.bandreply;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** One screen: what is set up, what is not, and a short diary. */
public final class MainActivity extends Activity {
    private LinearLayout page;
    private final Handler tick = new Handler(Looper.getMainLooper());
    private final Runnable again = new Runnable() { @Override public void run() { draw(); tick.postDelayed(this, 2000); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        ScrollView s = new ScrollView(this);
        s.addView(page);
        s.setOnApplyWindowInsetsListener((v, i) -> {
            android.graphics.Insets x = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            page.setPadding(dp(20) + x.left, dp(20) + x.top, dp(20) + x.right, dp(28) + x.bottom);
            return i;
        });
        setContentView(s);
    }
    @Override protected void onResume() { super.onResume(); again.run(); }
    @Override protected void onPause() { tick.removeCallbacks(again); super.onPause(); }

    private String shown = "";

    private void draw() {
        boolean access = getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this, Inbox.class));
        boolean bridge = Bridge.gadgetbridge(this) != null, free = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        long seen = Bridge.prefs(this).getLong("seen", 0);
        String log = Bridge.prefs(this).getString("log", "");
        String state = access + "|" + bridge + "|" + free + "|" + (seen / 1000) + "|" + System.currentTimeMillis() / 60000 + "|" + log;
        if (state.equals(shown)) return;   // nothing changed: keep scroll and focus
        shown = state;
        page.removeAllViews();
        text("BandReply", 30, true, 0);
        text(access && bridge && seen > 0 ? "Всё готово. Открой «Ответ» на браслете." : "Осталось настроить:", 17, false, 4);

        step(access, "Доступ к уведомлениям", "Нужен, чтобы видеть новые СМС и нажимать в них «Ответить». Если переключатель серый: настройки приложения, меню ⋮ вверху, «Разрешить ограниченные настройки».",
            "Открыть", () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(this, Inbox.class).flattenToString())), "Настройки приложения", this::details);
        step(bridge, "Gadgetbridge", "Нужна сборка с двусторонней связью из этого же репозитория.", bridge ? "Открыть" : null, () -> {
            Intent i = getPackageManager().getLaunchIntentForPackage(Bridge.gadgetbridge(this));
            if (i != null) startActivity(i);
        }, null, null);
        step(seen > 0, "Браслет", seen > 0 ? "Последний раз на связи " + DateUtils.getRelativeTimeSpanString(seen) + "."
            : "Открой «Ответ» на браслете. В Gadgetbridge у браслета должно быть включено «Allow 3rd party apps to interact with watch apps».", null, null, null, null);
        step(free, "Работа в фоне", "Поставь батарею «Без ограничений», иначе телефон усыпит приложение.", free ? null : "Открыть", this::details, null, null);

        toggle("all", "Показывать в списке и мессенджеры, где есть кнопка «Ответить»", 20);
        toggle("auto", "Сразу открывать новое сообщение на браслете", 4);

        text("Сообщения с кодами входа на браслет не отправляются.", 14, false, 4);
        if (!log.isEmpty()) { text("Последние события", 18, true, 22); text(log, 14, false, 6); }
    }

    private void step(boolean ok, String title, String why, String go, Runnable act, String more, Runnable act2) {
        TextView t = text((ok ? "✓  " : "○  ") + title, 19, true, 22);
        t.setTextColor(getColor(ok ? R.color.done : R.color.todo));
        text(why, 15, false, 4);
        if (go != null) button(go, act);
        if (more != null && !ok) button(more, act2);
    }

    private void toggle(String key, String what, int top) {
        Switch w = new Switch(this);
        w.setText(what);
        w.setTextSize(16);
        w.setMinHeight(dp(56));
        w.setChecked(Bridge.prefs(this).getBoolean(key, false));
        w.setOnCheckedChangeListener((v, on) -> Bridge.prefs(this).edit().putBoolean(key, on).apply());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        page.addView(w, p);
    }

    private TextView text(String s, int size, boolean bold, int top) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(getColor(R.color.ink));
        if (bold) t.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        t.setLineSpacing(0, 1.15f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        page.addView(t, p);
        return t;
    }
    private void button(String s, Runnable r) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setMinHeight(dp(48));
        b.setOnClickListener((View v) -> { try { r.run(); } catch (RuntimeException e) { details(); } });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.topMargin = dp(6);
        page.addView(b, p);
    }
    private void details() { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
