package io.github.frutiferos.clock;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.WindowManager;

/** The full screen shown while something rings. Volume down dismisses, volume up snoozes. */
public class RingActivity extends Activity implements RingView.Host {
    static boolean visible;
    private RingView view;
    private long opened;
    private final Handler handler = new Handler();
    private final Runnable check = new Runnable() { @Override public void run() {
        if (ring() == null) finish(); else handler.postDelayed(this, 200);
    } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        view = new RingView(this, MainActivity.font(this, false), MainActivity.font(this, true), this);
        setContentView(view);
    }

    @Override protected void onResume() {
        super.onResume();
        visible = true;
        opened = boot();
        MainActivity.fullScreen(this);
        view.setActive(true);
        handler.post(check);
    }

    @Override protected void onPause() {
        super.onPause();
        visible = false;
        view.setActive(false);
        handler.removeCallbacks(check);
    }

    @Override public void onWindowFocusChanged(boolean has) { if (has) MainActivity.fullScreen(this); }
    @Override public void onBackPressed() {}

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (k != KeyEvent.KEYCODE_VOLUME_DOWN && k != KeyEvent.KEYCODE_VOLUME_UP) return super.dispatchKeyEvent(e);
        // Half a second of grace, in case the volume was being changed as the ringing started.
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && boot() - opened > 500) {
            if (k == KeyEvent.KEYCODE_VOLUME_DOWN) dismiss(ring()); else RingService.volumeUp();
            after();
        }
        return true;
    }

    private void after() { if (ring() == null) finish(); else view.invalidate(); }

    @Override public long now() { return System.currentTimeMillis(); }
    @Override public long boot() { return SystemClock.elapsedRealtime(); }
    @Override public Data data() { return Store.get(this); }
    @Override public RingView.Ring ring() { return RingService.top(); }
    @Override public void dismiss(RingView.Ring r) { RingService.dismiss(r); after(); }
    @Override public void more(RingView.Ring r, int minutes) { RingService.more(r, minutes); after(); }
}
