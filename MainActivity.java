package uz.jarvis;

import android.app.*;
import android.app.usage.*;
import android.content.Intent;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import java.util.Calendar;

public class MainActivity extends Activity {
    private TextView text;
    private Button access;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (24 * getResources().getDisplayMetrics().density);
        box.setPadding(p, p * 2, p, p);
        text = new TextView(this);
        text.setTextSize(20);
        text.setLineSpacing(0, 1.3f);
        access = new Button(this);
        access.setText("Ruxsat berish");
        access.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        Button refresh = new Button(this);
        refresh.setText("Yangilash");
        refresh.setOnClickListener(v -> show());
        box.addView(text);
        box.addView(access);
        box.addView(refresh);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1);
        SleepReceiver.schedule(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    private boolean hasAccess() {
        AppOpsManager ops = getSystemService(AppOpsManager.class);
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName())
                == AppOpsManager.MODE_ALLOWED;
    }

    private static String fmt(long ms) {
        long m = ms / 60000;
        return (m / 60) + " soat " + (m % 60) + " daqiqa";
    }

    private void show() {
        if (!hasAccess()) {
            access.setVisibility(android.view.View.VISIBLE);
            text.setText("Salom! Men Jarvisman.\n\nTelefondan foydalanish vaqtini ko'rishim uchun ruxsat bering.");
            return;
        }
        access.setVisibility(android.view.View.GONE);
        Calendar c = Calendar.getInstance();
        int hour = c.get(Calendar.HOUR_OF_DAY);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long midnight = c.getTimeInMillis(), now = System.currentTimeMillis();

        // Yarim tundan oldingi voqealar ham o'qiladi, hisob esa yarim tundan boshlanadi
        UsageEvents events = getSystemService(UsageStatsManager.class).queryEvents(midnight - 12 * 3600000L, now);
        UsageEvents.Event e = new UsageEvents.Event();
        long screen = 0, insta = 0, longest = 0;
        long onAt = -1, offAt = -1, instaAt = -1;
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            long t = e.getTimeStamp();
            int type = e.getEventType();
            boolean isInsta = "com.instagram.android".equals(e.getPackageName());
            if (type == UsageEvents.Event.SCREEN_INTERACTIVE) {
                if (offAt >= 0 && t > midnight) longest = Math.max(longest, t - Math.max(offAt, midnight));
                onAt = t;
                offAt = -1;
            } else if (type == UsageEvents.Event.SCREEN_NON_INTERACTIVE) {
                if (onAt >= 0 && t > midnight) screen += t - Math.max(onAt, midnight);
                if (instaAt >= 0 && t > midnight) insta += t - Math.max(instaAt, midnight);
                onAt = -1;
                instaAt = -1;
                offAt = t;
            } else if (isInsta && type == UsageEvents.Event.ACTIVITY_RESUMED) {
                if (instaAt < 0) instaAt = t;
            } else if (isInsta && type == UsageEvents.Event.ACTIVITY_PAUSED) {
                if (instaAt >= 0 && t > midnight) insta += t - Math.max(instaAt, midnight);
                instaAt = -1;
            }
        }
        if (onAt >= 0) screen += now - Math.max(onAt, midnight);

        String tip;
        if (hour >= 22 || hour < 5) tip = "Kech bo'ldi. Telefonni qo'ying va uxlang.";
        else if (insta > 3600000L) tip = "Instagramda 1 soatdan ko'p o'tirdingiz. Biroz tanaffus qiling.";
        else if (screen > 4 * 3600000L) tip = "Bugun ekran vaqti ko'p. Tashqarida aylanib keling.";
        else tip = "Yaxshi ketyapsiz, shunday davom eting.";

        text.setText("📱 Bugun telefonda:\n" + fmt(screen)
                + "\n\n📸 Instagramda:\n" + fmt(insta)
                + "\n\n😴 Eng uzun tanaffus:\n" + fmt(longest)
                + "\n\n💡 " + tip);
    }
}
