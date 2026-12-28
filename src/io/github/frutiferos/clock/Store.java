package io.github.frutiferos.clock;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import java.util.HashSet;
import java.util.Set;

/** Loads and saves the data, and tells Android when to wake the app for alarms and timers. */
final class Store {
    static final String FIRE = "io.github.frutiferos.clock.FIRE";
    private static Data data;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("clock", 0); }

    static Data get(Context c) {
        if (data == null) {
            data = Data.load(prefs(c).getString("data", null));
            data.afterBoot(Settings.Global.getInt(c.getContentResolver(), "boot_count", 0),
                    System.currentTimeMillis(), SystemClock.elapsedRealtime());
        }
        return data;
    }

    static void save(Context c) {
        prefs(c).edit().putString("data", get(c).save()).apply();
        schedule(c);
    }

    private static PendingIntent fire(Context c, String key) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, Receiver.class).setAction(FIRE).setData(Uri.parse("clock:" + key)),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void schedule(Context c) {
        AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent show = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Set<String> set = new HashSet<String>();
        for (Data.Alarm a : get(c).alarms) {
            if (a.due() == 0) continue;
            set.add("alarm/" + a.id);
            m.setAlarmClock(new AlarmManager.AlarmClockInfo(a.due(), show), fire(c, "alarm/" + a.id));
        }
        for (Data.Timer t : get(c).timers) {
            if (t.left >= 0 || RingService.isRinging(false, t.id)) continue;
            set.add("timer/" + t.id);
            if (Build.VERSION.SDK_INT >= 23) m.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, t.end, fire(c, "timer/" + t.id));
            else m.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, t.end, fire(c, "timer/" + t.id));
        }
        for (String old : prefs(c).getStringSet("set", new HashSet<String>())) if (!set.contains(old)) m.cancel(fire(c, old));
        prefs(c).edit().putStringSet("set", set).apply();
    }

    private Store() {}
}
