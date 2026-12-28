package io.github.frutiferos.clock;

import android.content.Context;
import android.graphics.Typeface;
import java.util.Calendar;

/** Fills the screen while an alarm or a timer is ringing. */
class RingView extends Ui {
    /** One thing that is ringing. */
    static final class Ring {
        boolean alarm;
        int id, snooze = 5;
        long since, limit, total;   // since is in time since boot
        String name = "";
    }

    interface Host {
        long now();
        long boot();
        Data data();
        Ring ring();                // null when nothing rings
        void dismiss(Ring r);
        void more(Ring r, int minutes);
    }

    private final Host host;

    RingView(Context x, Typeface mono, Typeface monoBold, Host host) {
        super(x, mono, monoBold);
        this.host = host;
    }

    @Override Data data() { return host.data(); }

    @Override long paint() {
        final Ring r = host.ring();
        if (r == null) return 200;
        float w = W - 212, cx = 28 + w / 2;
        if (r.alarm) {
            Calendar k = Calendar.getInstance();
            k.setTimeInMillis(host.now());
            boolean named = !r.name.isEmpty();
            if (named) text(fit(r.name, 44, sys, w), cx, H / 2 - 146, 44, WHITE, sys, CENTER);
            bigTime(k.get(Calendar.HOUR_OF_DAY), k.get(Calendar.MINUTE), cx, H / 2 + (named ? 28 : 0), w, 230);
        } else {
            String of = length(r.total);
            float a = width(of, 40, num()), b = width(" timer", 40, sys);
            text(of, cx - (a + b) / 2, 62, 40, WHITE, num(), LEFT);
            text(" timer", cx - (a + b) / 2 + a, 62, 40, WHITE, sys, LEFT);
            big("0:00", cx, H / 2 - 4, w, 220);
            text("-" + length(host.boot() - r.since), cx, H - 60, 44, WHITE, num(), CENTER);
        }
        float x = W - 156, dh = (H - 72) / 2;
        button("Dismiss", x, 24, 128, dh, 26, true, new Runnable() { @Override public void run() { host.dismiss(r); } });
        if (r.alarm) {
            boolean two = r.snooze != 20;
            float sh = two ? (H - 72 - dh) / 2 : 102;
            more(r, "Snooze\n" + r.snooze + " min", r.snooze, x, 36 + dh, sh, 22);
            if (two) more(r, "Snooze\n20 min", 20, x, 48 + dh + sh, sh, 22);
        } else {
            more(r, "+5 min", 5, x, 36 + dh, H - 140 - dh, 24);
            more(r, "+1", 1, x, H - 92, 68, 20);
        }
        return 1000 - (host.boot() - r.since) % 1000 + 15;
    }

    private void more(final Ring r, String s, final int minutes, float x, float y, float h, float size) {
        button(s, x, y, 128, h, size, false, new Runnable() { @Override public void run() { host.more(r, minutes); } });
    }
}
