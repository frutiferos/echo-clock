package io.github.frutiferos.clock;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Everything the app remembers, and the rules for alarms and timers. No Android code here. */
final class Data {
    static final long MIN = 60000L;
    /** Ringing with nobody answering: 1.5 minutes if it will ring again, otherwise 5 minutes. */
    static final long SHORT_RING = 90000L, LONG_RING = 5 * MIN, AGAIN_AFTER = 25 * MIN;

    static final class Alarm {
        int id, h = 7, m = 0;
        int days;           // bit 0 = Sunday ... bit 6 = Saturday, 0 = once
        int snooze = 5;     // minutes
        int again;          // extra rings if nobody answers: 0, 1 or 2
        int left;           // extra rings still to come
        String name = "";
        boolean on = true;
        long next;          // next normal ring, wall clock
        long back;          // ring again after snooze or no answer, wall clock

        Alarm copy() {
            Alarm a = new Alarm();
            a.id = id; a.h = h; a.m = m; a.days = days; a.snooze = snooze; a.again = again;
            a.left = left; a.name = name; a.on = on; a.next = next; a.back = back;
            return a;
        }

        long due() {
            if (!on) return 0;
            return next == 0 ? back : back == 0 ? next : Math.min(next, back);
        }
    }

    static final class Timer {
        int id;
        long total, end, endWall;   // end is in time since boot
        long left = -1;             // 0 or more = paused

        long remaining(long boot) { return left >= 0 ? left : Math.max(0, end - boot); }
    }

    final List<Alarm> alarms = new ArrayList<Alarm>();
    final List<Timer> timers = new ArrayList<Timer>();
    final List<Long> laps = new ArrayList<Long>();
    boolean h24 = true, mono;
    int lastId, bootCount;
    long lastTimer;                 // last timer length that was started
    boolean swRunning;
    long swStart, swStartWall, swBefore;

    int newId() { return ++lastId; }

    // ---- alarms

    static long next(Alarm a, long now) {
        for (int d = 0; d < 8; d++) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(now);
            c.add(Calendar.DAY_OF_MONTH, d);
            c.set(Calendar.HOUR_OF_DAY, a.h);
            c.set(Calendar.MINUTE, a.m);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            boolean dayOk = a.days == 0 || (a.days >> (c.get(Calendar.DAY_OF_WEEK) - 1) & 1) == 1;
            if (dayOk && c.getTimeInMillis() > now) return c.getTimeInMillis();
        }
        return 0;
    }

    static void turn(Alarm a, boolean on, long now) {
        a.on = on;
        a.back = 0;
        a.left = a.again;
        a.next = on ? next(a, now) : 0;
    }

    /** True if the alarm should ring now. Also works out its next normal ring. */
    static boolean fire(Alarm a, long now) {
        if (!a.on) return false;
        boolean back = a.back > 0 && a.back <= now, normal = a.next > 0 && a.next <= now;
        if (!back && !normal) return false;
        a.back = 0;
        if (normal) {
            a.left = a.again;
            a.next = a.days == 0 ? 0 : next(a, now);
        }
        return true;
    }

    static long ringFor(Alarm a) { return a.left > 0 ? SHORT_RING : LONG_RING; }

    static void dismiss(Alarm a) {
        a.back = 0;
        if (a.days == 0) { a.on = false; a.next = 0; }
    }

    static void snooze(Alarm a, int minutes, long now) {
        a.on = true;
        a.left = a.again;
        a.back = now + minutes * MIN;
    }

    static void noAnswer(Alarm a, long now) {
        if (a.left > 0) {
            a.on = true;
            a.left--;
            a.back = now + AGAIN_AFTER;
        } else dismiss(a);
    }

    /** After a restart or a clock change. Rings missed by more than 10 minutes are skipped. */
    void repair(long now, boolean zoneChanged) {
        for (Alarm a : alarms) {
            if (!a.on) continue;
            if (a.back > 0 && a.back < now - 10 * MIN) a.back = 0;
            boolean justMissed = a.next > now - 10 * MIN && a.next <= now;
            if (a.days != 0) {
                if (!justMissed || zoneChanged) a.next = next(a, now);
            } else if (zoneChanged && a.next > 0) {
                a.next = next(a, now);
            } else if (a.next > 0 && a.next <= now && !justMissed) {
                a.next = 0;
            }
            if (a.next == 0 && a.back == 0) a.on = false;
        }
    }

    void sort() {
        Collections.sort(alarms, new Comparator<Alarm>() {
            @Override public int compare(Alarm a, Alarm b) {
                int d = a.h * 60 + a.m - b.h * 60 - b.m;
                return d != 0 ? d : a.id - b.id;
            }
        });
    }

    Alarm alarm(int id) {
        for (Alarm a : alarms) if (a.id == id) return a;
        return null;
    }

    // ---- timers

    Timer timer(int id) {
        for (Timer t : timers) if (t.id == id) return t;
        return null;
    }

    Timer startTimer(long ms, long now, long boot) {
        Timer t = new Timer();
        t.id = newId();
        t.total = ms;
        lastTimer = ms;
        run(t, ms, now, boot);
        timers.add(0, t);
        return t;
    }

    static void run(Timer t, long ms, long now, long boot) {
        t.left = -1;
        t.end = boot + ms;
        t.endWall = now + ms;
    }

    static void pause(Timer t, long boot) { if (t.left < 0) t.left = t.remaining(boot); }

    static void add(Timer t, int minutes, long now, long boot) {
        long ms = t.remaining(boot) + minutes * MIN;
        t.total += minutes * MIN;
        if (t.left >= 0) t.left = ms; else run(t, ms, now, boot);
    }

    /** Time since boot starts again at zero after a restart, so timers move over by the wall clock. */
    void afterBoot(int count, long now, long boot) {
        if (count == bootCount) return;
        bootCount = count;
        for (int i = timers.size() - 1; i >= 0; i--) {
            Timer t = timers.get(i);
            if (t.left >= 0) continue;
            long rest = Math.min(t.total, t.endWall - now);
            if (rest < -LONG_RING) timers.remove(i); else t.end = boot + rest;
        }
        if (swRunning) swStart = boot - Math.max(0, now - swStartWall);
    }

    // ---- stopwatch

    long sw(long boot) { return swBefore + (swRunning ? boot - swStart : 0); }

    void swGo(long now, long boot) {
        if (swRunning) return;
        swRunning = true;
        swStart = boot;
        swStartWall = now;
    }

    void swPause(long boot) { swBefore = sw(boot); swRunning = false; }

    void swLap(long boot) { if (swRunning) laps.add(sw(boot)); }

    void swRestart() { swRunning = false; swBefore = 0; laps.clear(); }

    // ---- saving

    String save() {
        try {
            JSONObject o = new JSONObject();
            JSONArray as = new JSONArray(), ts = new JSONArray(), ls = new JSONArray();
            for (Alarm a : alarms) as.put(new JSONObject().put("id", a.id).put("h", a.h).put("m", a.m)
                    .put("days", a.days).put("snooze", a.snooze).put("again", a.again).put("left", a.left)
                    .put("name", a.name).put("on", a.on).put("next", a.next).put("back", a.back));
            for (Timer t : timers) ts.put(new JSONObject().put("id", t.id).put("total", t.total)
                    .put("end", t.end).put("endWall", t.endWall).put("left", t.left));
            for (Long l : laps) ls.put(l.longValue());
            return o.put("alarms", as).put("timers", ts).put("laps", ls).put("h24", h24).put("mono", mono)
                    .put("lastId", lastId).put("boot", bootCount).put("lastTimer", lastTimer)
                    .put("swRunning", swRunning).put("swStart", swStart).put("swStartWall", swStartWall)
                    .put("swBefore", swBefore).toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static Data load(String s) {
        Data d = new Data();
        if (s == null) return d;
        try {
            JSONObject o = new JSONObject(s);
            JSONArray as = o.getJSONArray("alarms"), ts = o.getJSONArray("timers"), ls = o.getJSONArray("laps");
            for (int i = 0; i < as.length(); i++) {
                JSONObject j = as.getJSONObject(i);
                Alarm a = new Alarm();
                a.id = j.getInt("id"); a.h = j.getInt("h"); a.m = j.getInt("m"); a.days = j.getInt("days");
                a.snooze = j.getInt("snooze"); a.again = j.getInt("again"); a.left = j.getInt("left");
                a.name = j.getString("name"); a.on = j.getBoolean("on");
                a.next = j.getLong("next"); a.back = j.getLong("back");
                d.alarms.add(a);
            }
            for (int i = 0; i < ts.length(); i++) {
                JSONObject j = ts.getJSONObject(i);
                Timer t = new Timer();
                t.id = j.getInt("id"); t.total = j.getLong("total"); t.end = j.getLong("end");
                t.endWall = j.getLong("endWall"); t.left = j.getLong("left");
                d.timers.add(t);
            }
            for (int i = 0; i < ls.length(); i++) d.laps.add(ls.getLong(i));
            d.h24 = o.getBoolean("h24"); d.mono = o.getBoolean("mono"); d.lastId = o.getInt("lastId");
            d.bootCount = o.getInt("boot"); d.lastTimer = o.getLong("lastTimer");
            d.swRunning = o.getBoolean("swRunning"); d.swStart = o.getLong("swStart");
            d.swStartWall = o.getLong("swStartWall"); d.swBefore = o.getLong("swBefore");
        } catch (JSONException e) {
            return new Data();
        }
        return d;
    }
}
