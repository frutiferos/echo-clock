package io.github.frutiferos.clock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

/** Woken by Android when an alarm or timer is due, after a restart, and when the clock is changed. */
public class Receiver extends BroadcastReceiver {
    static final String DISMISS = "io.github.frutiferos.clock.DISMISS", SNOOZE = "io.github.frutiferos.clock.SNOOZE";

    @Override public void onReceive(Context c, Intent i) {
        String action = String.valueOf(i.getAction());
        long now = System.currentTimeMillis(), boot = SystemClock.elapsedRealtime();
        Data d = Store.get(c);
        if (action.equals(Store.FIRE) && i.getData() != null) {
            String[] key = i.getData().getSchemeSpecificPart().split("/");
            int id = Integer.parseInt(key[1]);
            RingView.Ring r = new RingView.Ring();
            r.id = id;
            r.since = boot;
            if (key[0].equals("alarm")) {
                Data.Alarm a = d.alarm(id);
                if (a == null || !Data.fire(a, now)) { Store.schedule(c); return; }
                r.alarm = true;
                r.name = a.name;
                r.snooze = a.snooze;
                r.limit = Data.ringFor(a);
            } else {
                Data.Timer t = d.timer(id);
                if (t == null || t.left >= 0 || t.end > boot + 100) { Store.schedule(c); return; }
                r.total = t.total;
                r.since = Math.min(boot, t.end);
                r.limit = Data.LONG_RING;
            }
            RingService.start(c, r);
            Store.save(c);
        } else if (action.equals(DISMISS)) {
            RingService.dismiss(RingService.top());
        } else if (action.equals(SNOOZE)) {
            RingService.volumeUp();
        } else {
            d.repair(now, action.equals(Intent.ACTION_TIMEZONE_CHANGED));
            Store.save(c);
        }
    }
}
