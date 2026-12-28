package io.github.frutiferos.clock;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Plays the sound, keeps the ringing screen in front, and stops by itself when nobody answers. */
public class RingService extends Service {
    private static final List<RingView.Ring> rings = new ArrayList<RingView.Ring>();
    private static PowerManager.WakeLock wake;
    private static RingService self;

    private final Handler handler = new Handler();
    private MediaPlayer player;
    private RingView.Ring playing;
    private long playStart, lastShown;

    // ---- used by the rest of the app, always on the main thread

    static RingView.Ring top() { return rings.isEmpty() ? null : rings.get(rings.size() - 1); }

    static boolean isRinging(boolean alarm, int id) {
        for (RingView.Ring r : rings) if (r.alarm == alarm && r.id == id) return true;
        return false;
    }

    static void start(Context c, RingView.Ring r) {
        for (int i = rings.size() - 1; i >= 0; i--) if (rings.get(i).alarm == r.alarm && rings.get(i).id == r.id) rings.remove(i);
        rings.add(r);
        if (wake == null) {
            wake = ((PowerManager) c.getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "clock:ring");
            wake.setReferenceCounted(false);
        }
        wake.acquire(Data.LONG_RING + 30000);
        c.startService(new Intent(c, RingService.class));
    }

    static void dismiss(RingView.Ring r) {
        if (self == null || r == null) return;
        Data d = Store.get(self);
        if (r.alarm) {
            Data.Alarm a = d.alarm(r.id);
            if (a != null) Data.dismiss(a);
        } else d.timers.remove(d.timer(r.id));
        self.done(r);
    }

    /** Snoozes an alarm, or gives a timer more time. */
    static void more(RingView.Ring r, int minutes) {
        if (self == null || r == null) return;
        Data d = Store.get(self);
        long now = System.currentTimeMillis();
        if (r.alarm) {
            Data.Alarm a = d.alarm(r.id);
            if (a != null) Data.snooze(a, minutes, now);
        } else {
            Data.Timer t = d.timer(r.id);
            if (t != null) Data.add(t, minutes, now, SystemClock.elapsedRealtime());
        }
        self.done(r);
    }

    static void volumeUp() {
        RingView.Ring r = top();
        if (r != null) more(r, r.alarm ? r.snooze : 5);
    }

    // ---- the service

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        self = this;
        if (rings.isEmpty()) { stopSelf(); return START_NOT_STICKY; }
        update();
        show();
        return START_NOT_STICKY;
    }

    private void done(RingView.Ring r) {
        rings.remove(r);
        Store.save(this);
        if (rings.isEmpty()) stopSelf(); else update();
    }

    private void update() {
        RingView.Ring r = top();
        startForeground(1, notification(r));
        if (r != playing) play(r);
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    private PendingIntent press(String action) {
        return PendingIntent.getBroadcast(this, 0, new Intent(this, Receiver.class).setAction(action), PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification notification(RingView.Ring r) {
        PendingIntent open = PendingIntent.getActivity(this, 0, screen(), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder n = new Notification.Builder(this).setSmallIcon(R.drawable.bell).setOngoing(true)
                .setContentTitle(r.alarm ? (r.name.isEmpty() ? "Alarm" : r.name) : Ui.length(r.total) + " timer")
                .setCategory(Notification.CATEGORY_ALARM).setPriority(Notification.PRIORITY_LOW)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(open)
                .addAction(0, "Dismiss", press(Receiver.DISMISS))
                .addAction(0, r.alarm ? "Snooze " + r.snooze + " min" : "+5 min", press(Receiver.SNOOZE));
        // Without permission to cover other apps, a notification at the top is the next best thing.
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) n.setPriority(Notification.PRIORITY_MAX).setFullScreenIntent(open, true);
        return n.build();
    }

    private Intent screen() {
        return new Intent(this, RingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
    }

    private void show() {
        lastShown = SystemClock.elapsedRealtime();
        startActivity(screen());
    }

    private final Runnable tick = new Runnable() { @Override public void run() {
        long boot = SystemClock.elapsedRealtime();
        for (RingView.Ring r : new ArrayList<RingView.Ring>(rings)) if (boot - r.since >= r.limit) {
            if (r.alarm) {
                Data.Alarm a = Store.get(RingService.this).alarm(r.id);
                if (a != null) Data.noAnswer(a, System.currentTimeMillis());
                done(r);
            } else dismiss(r);
        }
        if (rings.isEmpty()) return;
        // The alarm gets louder over 10 seconds.
        if (player != null && playing != null && playing.alarm) {
            float f = Math.min(1, (boot - playStart) / 10000f), v = .03f + .97f * f * f;
            player.setVolume(v, v);
        }
        // Another app, such as a kiosk, may have come to the front.
        if (RingActivity.visible) lastShown = boot;
        else if (boot - lastShown > 2000) show();
        handler.removeCallbacks(this);
        handler.postDelayed(this, 100);
    } };

    private void play(RingView.Ring r) {
        stopSound();
        playing = r;
        playStart = SystemClock.elapsedRealtime();
        ((AudioManager) getSystemService(AUDIO_SERVICE)).requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
        MediaPlayer m = new MediaPlayer();
        try {
            m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            AssetFileDescriptor f = getResources().openRawResourceFd(r.alarm ? R.raw.alarm : R.raw.timer);
            m.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength());
            f.close();
            m.setLooping(true);
            m.prepare();
            if (r.alarm) m.setVolume(.03f, .03f);
            m.start();
            player = m;
        } catch (IOException e) {
            m.release();
        }
    }

    private void stopSound() {
        if (player != null) player.release();
        player = null;
        playing = null;
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(tick);
        stopSound();
        ((AudioManager) getSystemService(AUDIO_SERVICE)).abandonAudioFocus(null);
        if (wake != null) wake.release();
        self = null;
    }
}
