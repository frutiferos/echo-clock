package io.github.frutiferos.clock;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Drawing and touch shared by both screens. Sizes are for 960 x 480 and scale to the real screen. */
abstract class Ui extends View {
    static final int WHITE = 0xFFFFFFFF, BLACK = 0xFF000000, GREY = 0xFFA6A6A6, DIM = 0xFF767676,
            LINE = 0xFF333333, EDGE = 0xFF666666;
    static final int LEFT = 0, CENTER = 1, RIGHT = 2;

    interface Drag { void at(float x, float y, boolean done); }

    private static final class Hit { RectF r; Runnable tap; Drag drag; }

    final Typeface sys = Typeface.create("sans-serif", Typeface.NORMAL),
            sysBold = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    final Typeface mono, monoBold;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Hit> hits = new ArrayList<Hit>();
    private Hit down;
    private float downX, downY, lastY, scale = 1;
    private boolean moved;
    Canvas c;
    float W, H;
    // The one scrolling area on screen, if any.
    private RectF area;
    private boolean clip;
    private float areaMax, speed;
    private long lastMove;
    float scroll;

    private final Runnable tick = new Runnable() { @Override public void run() { invalidate(); } };
    boolean active;

    Ui(Context x, Typeface mono, Typeface monoBold) {
        super(x);
        this.mono = mono;
        this.monoBold = monoBold;
    }

    abstract Data data();
    /** Draws the screen; returns milliseconds until it must be drawn again. */
    abstract long paint();
    void touched() {}
    /** True if a swipe up was used. */
    boolean swipeUp() { return false; }

    void setActive(boolean on) {
        active = on;
        removeCallbacks(tick);
        if (on) invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        c = canvas;
        scale = Math.min(getWidth() / 960f, getHeight() / 480f);
        if (scale <= 0) return;
        W = getWidth() / scale;
        H = getHeight() / scale;
        hits.clear();
        area = null;
        c.drawColor(BLACK);
        c.save();
        c.scale(scale, scale);
        long wait = paint();
        if (down != null && down.tap != null && !moved) {
            for (Hit h : hits) if (h.tap != null && h.r.equals(down.r)) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0x40808080);
                if (h.r.width() < W * .9f) c.drawRoundRect(h.r, 8, 8, p);
                break;
            }
        }
        c.restore();
        if (Math.abs(speed) > .02f && down == null) {
            scroll += speed * 16;
            speed *= .93f;
            wait = 16;
        }
        removeCallbacks(tick);
        if (active) postDelayed(tick, Math.max(10, wait));
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX() / scale, y = e.getY() / scale;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touched();
                downX = x; downY = lastY = y;
                moved = false;
                speed = 0;
                lastMove = e.getEventTime();
                down = null;
                for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).r.contains(x, y)) { down = hits.get(i); break; }
                if (down == null) down = new Hit();
                if (down.drag != null) down.drag.at(x, y, false);
                break;
            case MotionEvent.ACTION_MOVE:
                if (down == null) break;
                if (down.drag != null) { down.drag.at(x, y, false); break; }
                if (Math.abs(x - downX) > 14 || Math.abs(y - downY) > 14) moved = true;
                if (moved && area != null && area.contains(downX, downY)) {
                    long dt = Math.max(1, e.getEventTime() - lastMove);
                    speed = (lastY - y) / dt;
                    scroll = Math.max(0, Math.min(areaMax, scroll + lastY - y));
                }
                lastY = y;
                lastMove = e.getEventTime();
                break;
            case MotionEvent.ACTION_UP:
                Hit h = down;
                down = null;
                if (h == null) break;
                if (e.getEventTime() - lastMove > 80) speed = 0;
                if (h.drag != null) h.drag.at(x, y, true);
                else if (downY - y > 60 && downY - y > Math.abs(x - downX) && swipeUp()) speed = 0;
                else if (!moved && h.tap != null && h.r.contains(x, y)) h.tap.run();
                break;
            case MotionEvent.ACTION_CANCEL:
                down = null;
                speed = 0;
                break;
            default:
        }
        invalidate();
        return true;
    }

    // ---- touch areas

    void hit(float x, float y, float w, float h, Runnable tap) { add(x, y, w, h, tap, null); }
    void drag(float x, float y, float w, float h, Drag d) { add(x, y, w, h, null, d); }

    private void add(float x, float y, float w, float h, Runnable tap, Drag d) {
        Hit t = new Hit();
        t.r = new RectF(x, y, x + w, y + h);
        t.tap = tap;
        t.drag = d;
        if (clip && !t.r.intersect(area)) return;
        hits.add(t);
    }

    /** Starts the scrolling area; everything until endScroll() moves with it. Returns the top. */
    float startScroll(float x, float y, float w, float h, float content) {
        area = new RectF(x, y, x + w, y + h);
        clip = true;
        areaMax = Math.max(0, content - h);
        scroll = Math.max(0, Math.min(areaMax, scroll));
        c.save();
        c.clipRect(x, y, x + w, y + h);
        return y - scroll;
    }

    void endScroll() {
        c.restore();
        clip = false;
    }

    // ---- shapes

    void line(float x, float y, float w) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(LINE);
        c.drawRect(x, y, x + w, y + 1, p);
    }

    void box(float x, float y, float w, float h, int fill, int edge, float r) {
        RectF b = new RectF(x + .5f, y + .5f, x + w - .5f, y + h - .5f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(fill);
        c.drawRoundRect(b, r, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1);
        p.setColor(edge);
        c.drawRoundRect(b, r, r, p);
    }

    void button(String s, float x, float y, float w, float h, float size, boolean on, Runnable tap) {
        button(s, x, y, w, h, size, on, sysBold, tap);
    }

    void button(String s, float x, float y, float w, float h, float size, boolean on, Typeface f, Runnable tap) {
        box(x, y, w, h, on ? WHITE : BLACK, on ? WHITE : EDGE, 8);
        String[] l = s.split("\n");
        for (int i = 0; i < l.length; i++)
            text(l[i], x + w / 2, y + h / 2 + (i - (l.length - 1) / 2f) * size * 1.25f, size, on ? BLACK : WHITE, f, CENTER);
        hit(x, y, w, h, tap);
    }

    // ---- text; y is the middle of the letters

    Typeface num() { return data().mono ? mono : sys; }
    Typeface numBold() { return data().mono ? monoBold : sysBold; }

    float width(String s, float size, Typeface f) {
        p.setTypeface(f);
        p.setTextSize(size);
        return p.measureText(s);
    }

    void text(String s, float x, float y, float size, int color, Typeface f, int align) {
        float w = width(s, size, f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawText(s, align == LEFT ? x : align == CENTER ? x - w / 2 : x - w, y + size * .356f, p);
    }

    String fit(String s, float size, Typeface f, float max) {
        if (width(s, size, f) <= max) return s;
        while (s.length() > 1 && width(s + "…", size, f) > max) s = s.substring(0, s.length() - 1);
        return s.trim() + "…";
    }

    /** Biggest size at which the text fits. Digits count as equal width, so the size stays steady. */
    float sizeFor(String s, float w, float h) {
        return Math.min(w / width(s.replaceAll("[0-9]", "0"), 100, numBold()) * 100, h / .72f);
    }

    /** Biggest fit, centered. Returns the size used. */
    float big(String s, float cx, float cy, float w, float h) {
        float size = sizeFor(s, w, h);
        text(s, cx, cy, size, WHITE, numBold(), CENTER);
        return size;
    }

    String time(int h, int m) {
        return data().h24 ? String.format(Locale.US, "%02d:%02d", h, m)
                : String.format(Locale.US, "%d:%02d", h % 12 == 0 ? 12 : h % 12, m);
    }

    String half(int h) { return data().h24 ? "" : h < 12 ? "AM" : "PM"; }

    String clock(long wall) {
        Calendar k = Calendar.getInstance();
        k.setTimeInMillis(wall);
        int h = k.get(Calendar.HOUR_OF_DAY);
        return time(h, k.get(Calendar.MINUTE)) + (data().h24 ? "" : " " + half(h));
    }

    /** Time with a small AM or PM beside it when needed. */
    void bigTime(int h, int m, float cx, float cy, float w, float maxH) {
        String s = time(h, m), a = half(h);
        if (a.isEmpty()) { big(s, cx, cy, w, maxH); return; }
        float unit = width(s.replaceAll("[0-9]", "0"), 100, numBold()) + 5 + width(a, 20, numBold());
        float size = Math.min(w / unit * 100, maxH / .72f);
        float wide = width(s, size, numBold()), total = wide + size * .05f + width(a, size * .2f, numBold());
        text(s, cx - total / 2, cy, size, WHITE, numBold(), LEFT);
        text(a, cx - total / 2 + wide + size * .05f, cy + size * .285f, size * .2f, WHITE, numBold(), LEFT);
    }

    /** 4:32 or 1:02:03 */
    static String length(long ms) {
        long s = ms / 1000;
        return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    void icon(int kind, float cx, float cy, float size, int color) {
        c.save();
        c.translate(cx - size / 2, cy - size / 2);
        c.scale(size / 32, size / 32);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        Path q = new Path();
        switch (kind) {
            case 0: // clock
                c.drawCircle(16, 16, 12, p);
                poly(q, 16, 9, 16, 16, 21, 19);
                break;
            case 1: // bell
                q.moveTo(7, 22); q.lineTo(7, 14);
                q.cubicTo(7, 9, 11, 5, 16, 5); q.cubicTo(21, 5, 25, 9, 25, 14);
                q.lineTo(25, 22); q.lineTo(27, 25); q.lineTo(5, 25); q.close();
                poly(q, 13, 28, 19, 28);
                break;
            case 2: // hourglass
                poly(q, 8, 4, 24, 4); poly(q, 8, 28, 24, 28);
                poly(q, 10, 4, 10, 9, 16, 16, 22, 9, 22, 4);
                poly(q, 10, 28, 10, 23, 16, 16, 22, 23, 22, 28);
                break;
            case 3: // stopwatch
                c.drawCircle(16, 18, 10, p);
                poly(q, 16, 18, 16, 13); poly(q, 13, 3, 19, 3); poly(q, 16, 3, 16, 8); poly(q, 24, 8, 26, 10);
                break;
            case 4: // settings
                poly(q, 4, 9, 17, 9); poly(q, 23, 9, 28, 9); poly(q, 4, 23, 9, 23); poly(q, 15, 23, 28, 23);
                c.drawCircle(20, 9, 3, p); c.drawCircle(12, 23, 3, p);
                break;
            case 5: // delete a digit
                poly(q, 11, 7, 28, 7, 28, 25, 11, 25, 3, 16, 11, 7);
                poly(q, 16, 13, 22, 19); poly(q, 22, 13, 16, 19);
                break;
            default: // plus
                poly(q, 16, 4, 16, 28); poly(q, 4, 16, 28, 16);
        }
        c.drawPath(q, p);
        p.setStrokeCap(Paint.Cap.BUTT);
        c.restore();
    }

    private static void poly(Path q, float... v) {
        q.moveTo(v[0], v[1]);
        for (int i = 2; i < v.length; i += 2) q.lineTo(v[i], v[i + 1]);
    }
}
