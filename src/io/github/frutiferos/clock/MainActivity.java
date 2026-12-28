package io.github.frutiferos.clock;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;

public class MainActivity extends Activity implements ClockView.Host {
    private ClockView view;

    static Typeface font(Context c, boolean bold) {
        return Typeface.createFromAsset(c.getAssets(), bold ? "mono_semibold.ttf" : "mono.ttf");
    }

    static void fullScreen(Activity a) {
        a.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        view = new ClockView(this, font(this, false), font(this, true), this);
        setContentView(view);
        data().repair(now(), false);
        Store.save(this);
    }

    @Override protected void onNewIntent(Intent i) { if (i.hasExtra("clock")) view.go(ClockView.CLOCK); }
    @Override protected void onStart() { super.onStart(); view.setActive(true); }
    @Override protected void onStop() { super.onStop(); view.setActive(false); }
    @Override protected void onResume() { super.onResume(); fullScreen(this); view.invalidate(); }
    @Override public void onWindowFocusChanged(boolean has) { if (has) fullScreen(this); }
    @Override public void onBackPressed() { if (!view.back()) super.onBackPressed(); }

    @Override public long now() { return System.currentTimeMillis(); }
    @Override public long boot() { return SystemClock.elapsedRealtime(); }
    @Override public Data data() { return Store.get(this); }

    @Override public void save() {
        Store.save(this);
        ClockWidget.refresh(this);
    }

    @Override public void ask(String title, String old, boolean number, final ClockView.Reply r) {
        final EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setInputType(number ? InputType.TYPE_CLASS_NUMBER : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setText(old);
        e.selectAll();
        AlertDialog d = new AlertDialog.Builder(this).setTitle(title).setView(e).setNegativeButton("Cancel", null)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int which) { r.text(e.getText().toString()); }
                }).create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        d.show();
    }

    @Override public boolean canCover() { return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this); }

    @Override public void allowCover() {
        // Asked once by itself; after that only from the settings screen.
        if (view.screen != ClockView.SETTINGS && Store.prefs(this).getBoolean("asked", false)) return;
        Store.prefs(this).edit().putBoolean("asked", true).apply();
        new AlertDialog.Builder(this).setMessage("To ring over other apps, this app needs permission to show on top of them.")
                .setNegativeButton("Later", null)
                .setPositiveButton("Allow", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int which) {
                        try {
                            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
                        } catch (ActivityNotFoundException e) {
                            // This Android has no such page; the notification still works.
                        }
                    }
                }).show();
    }
}
