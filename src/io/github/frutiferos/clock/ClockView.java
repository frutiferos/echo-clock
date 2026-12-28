package io.github.frutiferos.clock;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** The app itself: clock, alarms, timer, stopwatch and settings. */
class ClockView extends Ui {
    static final int CLOCK = 0, ALARMS = 1, TIMER = 2, STOPWATCH = 3, SETTINGS = 4;

    interface Reply { void text(String s); }

    /** What the screen needs from Android. */
    interface Host {
        long now();
        long boot();
        Data data();
        void save();
        void ask(String title, String old, boolean number, Reply r);
        boolean canCover();
        void allowCover();
    }

    private final Host host;
    int screen = CLOCK;
    private long lastTouch;
    private final float[] scrolls = new float[5];
    // Setting an alarm
    Data.Alarm edit;
    private boolean isNew, minutes;
    private int mode;
    private String typed;           // digits typed so far, null = none
    private boolean pm;
    // Setting a timer
    private String digits;
    private boolean fresh = true;   // the next digit replaces what is there
    int full = -1;                  // timer filling the screen
    private boolean controls;

    ClockView(Context x, Typeface mono, Typeface monoBold, Host host) {
        super(x, mono, monoBold);
        this.host = host;
        lastTouch = host.boot();
    }

    @Override Data data() { return host.data(); }
    @Override void touched() { lastTouch = host.boot(); }
    private boolean resting() { return host.boot() - lastTouch >= 5000; }

    void go(int s) {
        scrolls[screen] = scroll;
        screen = s;
        scroll = scrolls[s];
        edit = null;
        full = -1;
        lastTouch = host.boot();
        invalidate();
    }

    /** Back button. False if there is nowhere to go back to. */
    boolean back() {
        if (edit != null) edit = null;
        else if (full >= 0) full = -1;
        else if (screen != CLOCK) go(CLOCK);
        else return false;
        invalidate();
        return true;
    }

    @Override boolean swipeUp() {
        if (full < 0) return false;
        full = -1;
        return true;
    }

    @Override long paint() {
        if (screen == TIMER && full >= 0 && data().timer(full) == null) full = -1;
        if (screen == TIMER && full >= 0) return paintRunning(data().timer(full));
        if (screen == CLOCK && resting()) return paintClock(true);
        long wait = 60000;
        switch (screen) {
            case CLOCK: wait = paintClock(false); break;
            case ALARMS: if (edit != null) paintEdit(); else paintAlarms(); break;
            case TIMER: wait = paintTimer(); break;
            case STOPWATCH: wait = paintStopwatch(); break;
            default: paintSettings();
        }
        for (int i = 0; i < 5; i++) {
            final int s = i;
            float y = H / 2 + (i - 2) * 88;
            icon(i, W - 42, y, 34, screen == i ? WHITE : 0xFF8C8C8C);
            hit(W - 84, y - 44, 84, 88, new Runnable() { @Override public void run() { go(s); } });
        }
        return wait;
    }

    // ---- clock

    private long paintClock(boolean rest) {
        long now = host.now();
        java.util.Calendar k = java.util.Calendar.getInstance();
        k.setTimeInMillis(now);
        int h = k.get(java.util.Calendar.HOUR_OF_DAY), m = k.get(java.util.Calendar.MINUTE);
        float cx = rest ? W / 2 : 28 + (W - 112) / 2, date = rest ? 48 : 44;
        bigTime(h, m, cx, H / 2 - 40, rest ? W - 32 : W - 132, H - 190);
        text(new SimpleDateFormat("EEE, MMM d", Locale.US).format(new Date(now)), cx, H - 72, date, WHITE, num(), CENTER);
        long minute = 60000 - now % 60000 + 20;
        return rest ? minute : Math.min(minute, Math.max(20, 5000 - (host.boot() - lastTouch) + 20));
    }

    // ---- alarms

    static String days(int d) {
        if (d == 0) return "Once";
        if (d == 127) return "Every day";
        String[] n = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        int count = Integer.bitCount(d);
        if (count > 2) for (int s = 0; s < 7; s++) {
            int run = 0;
            while (run < count && (d >> (s + run) % 7 & 1) == 1) run++;
            if (run == count) return n[s] + " to " + n[(s + count - 1) % 7];
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 7; i++) if ((d >> i & 1) == 1) {
            if (b.length() > 0) b.append(count > 3 ? " " : ", ");
            b.append(count > 3 ? n[i].substring(0, 2) : n[i]);
        }
        return b.toString();
    }

    private void paintAlarms() {
        Data d = data();
        float gx = 28, gw = W - 124, cw = (gw - 32) / 3, ch = (H - 64) / 2;
        int rows = Math.max(2, d.alarms.size() / 3 + 1);
        float top = startScroll(0, 24, W - 90, H - 48, rows * (ch + 16) - 16);
        for (int i = 0; i <= d.alarms.size(); i++) {
            float x = gx + i % 3 * (cw + 16), y = top + i / 3 * (ch + 16);
            if (y > H || y + ch < 0) continue;
            if (i == d.alarms.size()) {
                box(x, y, cw, ch, BLACK, 0xFF444444, 8);
                icon(6, x + cw / 2, y + ch / 2, 52, WHITE);
                hit(x, y, cw, ch, new Runnable() { @Override public void run() { open(null); } });
                continue;
            }
            final Data.Alarm a = d.alarms.get(i);
            int color = a.on ? WHITE : 0xFF8C8C8C;
            box(x, y, cw, ch, BLACK, a.on ? WHITE : 0xFF444444, 8);
            String t = time(a.h, a.m), half = half(a.h);
            float room = cw - 44 - (half.isEmpty() ? 0 : 38), size = Math.min(72, sizeFor(t, room, 60));
            text(t, x + 22, y + 48, size, color, numBold(), LEFT);
            if (!half.isEmpty()) text(half, x + 28 + width(t, size, numBold()), y + 65, 20, color, num(), LEFT);
            float low = y + ch - 32;
            text(fit(a.name, 20, sysBold, cw - 44), x + 22, low - 26, 20, color, sysBold, LEFT);
            String when = a.on && a.back > 0 ? "Again " + clock(a.back) : days(a.days);
            text(fit(when, 20, sys, cw - 88), x + 22, low, 20, color, sys, LEFT);
            text(a.on ? "On" : "Off", x + cw - 22, low, 20, color, sys, RIGHT);
            hit(x, y, cw, ch, new Runnable() { @Override public void run() { open(a); } });
            hit(x + cw - 90, y + ch - 84, 90, 84, new Runnable() { @Override public void run() {
                Data.turn(a, !a.on, host.now());
                host.save();
            } });
        }
        endScroll();
    }

    void open(Data.Alarm a) {
        scrolls[ALARMS] = scroll;
        isNew = a == null;
        edit = isNew ? new Data.Alarm() : a.copy();
        mode = 0;
        minutes = false;
        typed = null;
        pm = edit.h >= 12;
    }

    private void type(String s) {
        String t = typed == null ? "" : typed;
        for (int i = 0; i < s.length(); i++) if (t.length() < 4 && !(t.isEmpty() && s.charAt(i) == '0' && s.length() == 2)) t += s.charAt(i);
        typed = t;
        apply();
    }

    private boolean valid() {
        if (typed == null) return true;
        if (typed.isEmpty()) return false;
        int v = Integer.parseInt(typed), h = v / 100;
        return v % 100 < 60 && (data().h24 ? h < 24 : h >= 1 && h <= 12);
    }

    private void apply() {
        if (typed == null || !valid()) return;
        int v = Integer.parseInt(typed), h = v / 100;
        edit.h = data().h24 ? h : h % 12 + (pm ? 12 : 0);
        edit.m = v % 100;
    }

    private void setMode(int m) {
        typed = null;
        mode = m;
        minutes = false;
    }

    private void paintEdit() {
        final Data.Alarm a = edit;
        float px = W - 444, cx = 28 + (px - 56) / 2;
        String[] tabs = {"Keys", "Dial", "Advanced"};
        float x = cx - 178;
        for (int i = 0; i < 3; i++) {
            final int m = i;
            float w = i == 2 ? 132 : 104;
            button(tabs[i], x, 24, w, 48, 20, mode == i, new Runnable() { @Override public void run() { setMode(m); } });
            x += w + 8;
        }

        // The time
        boolean typing = typed != null;
        String s = typing ? ("0000" + typed).substring(typed.length()) : "";
        String hh = typing ? s.substring(0, 2) : time(a.h, a.m).split(":")[0], mm = typing ? s.substring(2) : time(a.h, a.m).split(":")[1];
        float room = data().h24 ? 412 : 330, size = Math.min(136, sizeFor("00:00", room, 100));
        float all = width(hh + ":" + mm, size, numBold()), tx = cx - all / 2 - (data().h24 ? 0 : 40);
        String whole = hh + ":" + mm;
        int bright = typing ? whole.length() - typed.length() - (typed.length() > 2 ? 1 : 0) : 0;
        float at = tx;
        for (int i = 0; i < whole.length(); i++) {
            String ch = whole.substring(i, i + 1);
            boolean lit = typing ? i >= bright : mode != 1 || (minutes ? i > hh.length() : i < hh.length());
            text(ch, at, 144, size, lit ? WHITE : DIM, numBold(), LEFT);
            at += width(ch, size, numBold());
        }
        if (mode == 1) {
            hit(tx, 90, all / 2, 104, new Runnable() { @Override public void run() { minutes = false; } });
            hit(tx + all / 2, 90, all / 2, 104, new Runnable() { @Override public void run() { minutes = true; } });
        }
        if (!data().h24) button(pm ? "PM" : "AM", tx + all + 14, 114, 72, 60, 24, false, new Runnable() { @Override public void run() {
            pm = !pm;
            a.h = a.h % 12 + (pm ? 12 : 0);
            apply();
        } });

        // Name
        text(a.name.isEmpty() ? "Name" : fit(a.name, 26, sys, 400), cx, 240, 26, a.name.isEmpty() ? 0xFF8C8C8C : WHITE, sys, CENTER);
        p.setColor(EDGE);
        c.drawRect(cx - 206, 268, cx + 206, 269, p);
        hit(cx - 206, 212, 412, 58, new Runnable() { @Override public void run() {
            host.ask("Alarm name", a.name, false, new Reply() { @Override public void text(String t) { a.name = t.trim(); invalidate(); } });
        } });

        // Days
        for (int i = 0; i < 7; i++) {
            final int bit = 1 << i;
            boolean on = (a.days & bit) != 0;
            float dx = cx - 206 + i * 60;
            box(dx, 294, 52, 52, on ? WHITE : BLACK, on ? WHITE : EDGE, 26);
            text("SMTWTFS".substring(i, i + 1), dx + 26, 320, 20, on ? BLACK : WHITE, sysBold, CENTER);
            hit(dx - 4, 284, 60, 72, new Runnable() { @Override public void run() { a.days ^= bit; } });
        }

        button(isNew ? "Cancel" : "Delete", cx - 206, H - 84, 200, 60, 24, false, new Runnable() { @Override public void run() {
            if (!isNew) {
                data().alarms.remove(data().alarm(a.id));
                host.save();
            }
            edit = null;
        } });
        final boolean ok = valid();
        button("Save", cx + 6, H - 84, 200, 60, 24, ok, new Runnable() { @Override public void run() {
            if (!ok) return;
            Data.Alarm old = data().alarm(a.id);
            if (isNew) a.id = data().newId(); else data().alarms.remove(old);
            Data.turn(a, true, host.now());
            data().alarms.add(a);
            data().sort();
            host.save();
            edit = null;
            if (!host.canCover()) host.allowCover();
        } });

        if (mode == 0) pad(px, new Reply() { @Override public void text(String t) {
            if (t == null) { if (typed != null && typed.length() > 0) typed = typed.substring(0, typed.length() - 1); else typed = ""; apply(); }
            else type(t);
        } });
        else if (mode == 1) dial(px + 174, H / 2);
        else advanced(px);
    }

    private void dial(final float cx, final float cy) {
        final boolean h24 = data().h24;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1);
        p.setColor(EDGE);
        c.drawCircle(cx, cy, 173, p);
        boolean inner = !minutes && h24 && (edit.h == 0 || edit.h > 12);
        double angle = Math.toRadians(minutes ? edit.m * 6 : edit.h % 12 * 30);
        float r = inner ? 96 : 146, bx = cx + r * (float) Math.sin(angle), by = cy - r * (float) Math.cos(angle);
        p.setColor(WHITE);
        p.setStrokeWidth(2);
        c.drawLine(cx, cy, bx, by, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, 5, p);
        for (int ring = 0; ring < (minutes || !h24 ? 1 : 2); ring++) for (int i = 0; i < 12; i++) {
            float rr = ring == 0 ? 146 : 96, x = cx + rr * (float) Math.sin(i * Math.PI / 6), y = cy - rr * (float) Math.cos(i * Math.PI / 6);
            int v = minutes ? i * 5 : ring == 0 ? (i == 0 ? 12 : i) : i == 0 ? 0 : i + 12;
            if (ring == 1) { p.setStyle(Paint.Style.FILL); p.setColor(BLACK); c.drawCircle(x, y, 16, p); }
            text(minutes || h24 ? String.format(Locale.US, "%02d", v) : "" + v, x, y, ring == 0 ? 26 : 20, ring == 0 ? WHITE : GREY, numBold(), CENTER);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(WHITE);
        c.drawCircle(bx, by, inner ? 22 : 27, p);
        int v = minutes ? edit.m : h24 ? edit.h : edit.h % 12 == 0 ? 12 : edit.h % 12;
        text(minutes || h24 ? String.format(Locale.US, "%02d", v) : "" + v, bx, by, inner ? 20 : 26, BLACK, numBold(), CENTER);
        drag(cx - 180, cy - 200, 360, 400, new Drag() { @Override public void at(float x, float y, boolean done) {
            typed = null;
            double g = Math.toDegrees(Math.atan2(x - cx, cy - y));
            if (g < 0) g += 360;
            if (minutes) edit.m = (int) Math.round(g / 6) % 60;
            else {
                int i = (int) Math.round(g / 30) % 12;
                boolean in = h24 && Math.hypot(x - cx, y - cy) < 121;
                edit.h = h24 ? (in ? (i == 0 ? 0 : i + 12) : i == 0 ? 12 : i) : i + (pm ? 12 : 0);
                pm = edit.h >= 12;
                if (done) minutes = true;
            }
        } });
    }

    private void advanced(float x) {
        final Data.Alarm a = edit;
        text("Ring again if no answer", x, 118, 26, WHITE, sys, LEFT);
        String[] n = {"Off", "1 time", "2 times"};
        for (int i = 0; i < 3; i++) {
            final int v = i;
            button(n[i], x + i * 120, 150, 108, 80, 24, a.again == i, new Runnable() { @Override public void run() { a.again = v; } });
        }
        text("Snooze time, minutes", x, 300, 26, WHITE, sys, LEFT);
        button("−", x, 332, 108, 80, 36, false, new Runnable() { @Override public void run() { a.snooze = Math.max(1, a.snooze - 1); } });
        button("" + a.snooze, x + 120, 332, 108, 80, 36, false, numBold(), new Runnable() { @Override public void run() {
            host.ask("Snooze time, minutes", "" + a.snooze, true, new Reply() { @Override public void text(String t) {
                try { a.snooze = Math.max(1, Math.min(999, Integer.parseInt(t.trim()))); } catch (NumberFormatException e) { return; }
                invalidate();
            } });
        } });
        button("+", x + 240, 332, 108, 80, 36, false, new Runnable() { @Override public void run() { a.snooze = Math.min(999, a.snooze + 1); } });
    }

    /** Number keys. Sends the digits, or null for delete. */
    private void pad(float x, final Reply r) {
        String[] k = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "00", "0", null};
        float kh = (H - 84) / 4;
        for (int i = 0; i < 12; i++) {
            final String s = k[i];
            float kx = x + i % 3 * 120, ky = 24 + i / 3 * (kh + 12);
            button(s == null ? "" : s, kx, ky, 108, kh, 40, false, numBold(), new Runnable() { @Override public void run() { r.text(s); } });
            if (s == null) icon(5, kx + 54, ky + kh / 2, 38, WHITE);
        }
    }

    // ---- timer

    private long typedLength() {
        String s = ("000000" + digits).substring(digits.length());
        return (Integer.parseInt(s.substring(0, 2)) * 3600L + Integer.parseInt(s.substring(2, 4)) * 60 + Integer.parseInt(s.substring(4))) * 1000;
    }

    private long paintTimer() {
        final Data d = data();
        if (digits == null) {
            long s = d.lastTimer / 1000;
            digits = String.format(Locale.US, "%02d%02d%02d", s / 3600, s / 60 % 60, s % 60).replaceFirst("^0+", "");
        }
        float px = W - 444, cx = 28 + (px - 56) / 2;
        boolean some = !d.timers.isEmpty();
        float ty = some ? 82 : H / 2 - 40, sy = some ? 146 : H / 2 + 34;

        String s = ("000000" + digits).substring(digits.length());
        s = s.substring(0, 2) + ":" + s.substring(2, 4) + ":" + s.substring(4);
        int n = digits.length(), bright = s.length() - n - (n > 4 ? 2 : n > 2 ? 1 : 0);
        float size = Math.min(some ? 92 : 104, sizeFor(s, px - 56, 100)), at = cx - width(s, size, numBold()) / 2;
        for (int i = 0; i < s.length(); i++) {
            String ch = s.substring(i, i + 1);
            text(ch, at, ty, size, i >= bright ? WHITE : DIM, numBold(), LEFT);
            at += width(ch, size, numBold());
        }
        final boolean ok = n > 0 && typedLength() > 0;
        button("Start", cx - 100, sy, 200, 68, 26, ok, new Runnable() { @Override public void run() {
            if (!ok) return;
            full = d.startTimer(typedLength(), host.now(), host.boot()).id;
            controls = false;
            fresh = true;
            scroll = 0;
            host.save();
            if (!host.canCover()) host.allowCover();
        } });
        pad(px, new Reply() { @Override public void text(String t) {
            if (t == null) digits = digits.isEmpty() ? "" : digits.substring(0, digits.length() - 1);
            else {
                if (fresh) digits = "";
                for (int i = 0; i < t.length(); i++) if (digits.length() < 6 && !(digits.isEmpty() && t.charAt(i) == '0')) digits += t.charAt(i);
            }
            fresh = false;
        } });
        if (!some) return 60000;

        float top = startScroll(28, 246, px - 56, H - 256, d.timers.size() * 68);
        long wait = 60000;
        for (int i = 0; i < d.timers.size(); i++) {
            final Data.Timer t = d.timers.get(i);
            float y = top + i * 68;
            long rest = t.remaining(host.boot());
            line(28, y, px - 56);
            text(length(rest + 999), 28, y + 35, 46, WHITE, numBold(), LEFT);
            String of = length(t.total);
            text(of, px - 28, y + 35, 20, GREY, num(), RIGHT);
            text(t.left >= 0 ? "Paused, of " : "of ", px - 28 - width(of, 20, num()), y + 35, 20, GREY, sys, RIGHT);
            hit(28, y, px - 56, 68, new Runnable() { @Override public void run() { full = t.id; controls = false; } });
            if (t.left < 0) wait = Math.min(wait, rest % 1000 + 15);
        }
        endScroll();
        return wait;
    }

    private long paintRunning(final Data.Timer t) {
        long rest = t.remaining(host.boot());
        hit(0, 0, W, H, new Runnable() { @Override public void run() { controls = !controls; } });
        if (!controls) {
            big(length(rest + 999), W / 2, H / 2 - 14, W - 64, H - 150);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF8C8C8C);
            c.drawRoundRect(new android.graphics.RectF(W / 2 - 60, H - 30, W / 2 + 60, H - 25), 3, 3, p);
        } else {
            big(length(rest + 999), 28 + (W - 212) / 2, H / 2, W - 212, H - 150);
            float bh = (H - 84) / 4, x = W - 156;
            button(t.left >= 0 ? "Resume" : "Pause", x, 24, 128, bh, 24, true, new Runnable() { @Override public void run() {
                if (t.left >= 0) Data.run(t, t.left, host.now(), host.boot()); else Data.pause(t, host.boot());
                host.save();
            } });
            for (int i = 0; i < 2; i++) {
                final int m = i == 0 ? 1 : 5;
                button("+" + m + " min", x, 24 + (i + 1) * (bh + 12), 128, bh, 24, false, new Runnable() { @Override public void run() {
                    Data.add(t, m, host.now(), host.boot());
                    host.save();
                } });
            }
            button("Cancel", x, 24 + 3 * (bh + 12), 128, bh, 24, false, new Runnable() { @Override public void run() {
                data().timers.remove(t);
                full = -1;
                host.save();
            } });
        }
        return t.left >= 0 ? 60000 : rest % 1000 + 15;
    }

    // ---- stopwatch

    static String fine(long ms) {
        return length(ms) + String.format(Locale.US, ".%02d", ms / 10 % 100);
    }

    private long paintStopwatch() {
        final Data d = data();
        float w = W - 364, bh = (H - 84) / 4, x = W - 296;
        big(fine(d.sw(host.boot())), 28 + w / 2, 142, w - 10, 106);
        int n = d.laps.size();
        if (n > 0) {
            float top = startScroll(28, 288, w, H - 304, n * 52);
            for (int i = 0; i < n; i++) {
                float y = top + (n - 1 - i) * 52;
                line(28, y, w);
                text("Lap " + (i + 1), 28, y + 27, 26, GREY, sys, LEFT);
                text(fine(d.laps.get(i) - (i == 0 ? 0 : d.laps.get(i - 1))), 28 + w, y + 27, 26, WHITE, num(), RIGHT);
            }
            endScroll();
        }
        String[] b = {"Start", "Pause", "Lap", "Restart"};
        for (int i = 0; i < 4; i++) {
            final int k = i;
            button(b[i], x, 24 + i * (bh + 12), 200, bh, 26, i == (d.swRunning ? 1 : 0), new Runnable() { @Override public void run() {
                if (k == 0) d.swGo(host.now(), host.boot());
                else if (k == 1) d.swPause(host.boot());
                else if (k == 2) { d.swLap(host.boot()); scroll = 0; }
                else d.swRestart();
                host.save();
            } });
        }
        return d.swRunning ? 33 : 60000;
    }

    // ---- settings

    private void paintSettings() {
        final Data d = data();
        boolean cover = !host.canCover();
        float y = H / 2 - (cover ? 168 : 112), x = 28, w = W - 124;
        line(x, y, w);
        text("Time format", x, y + 56, 28, WHITE, sys, LEFT);
        button("24-hour", x + w - 412, y + 24, 200, 64, 22, d.h24, new Runnable() { @Override public void run() { d.h24 = true; host.save(); } });
        button("12-hour", x + w - 200, y + 24, 200, 64, 22, !d.h24, new Runnable() { @Override public void run() { d.h24 = false; host.save(); } });
        y += 112;
        line(x, y, w);
        text("Number font", x, y + 56, 28, WHITE, sys, LEFT);
        button("System", x + w - 412, y + 24, 200, 64, 22, !d.mono, new Runnable() { @Override public void run() { d.mono = false; host.save(); } });
        button("JetBrains Mono", x + w - 200, y + 24, 200, 64, 20, d.mono, mono, new Runnable() { @Override public void run() { d.mono = true; host.save(); } });
        if (!cover) return;
        y += 112;
        line(x, y, w);
        text("Ring over other apps", x, y + 56, 28, WHITE, sys, LEFT);
        button("Allow", x + w - 200, y + 24, 200, 64, 22, false, new Runnable() { @Override public void run() { host.allowCover(); } });
    }
}
