package io.github.frutiferos.clock;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

/** Time with the date under it. The two widgets below are the same with one thing left out. */
public class ClockWidget extends AppWidgetProvider {
    public static class TimeOnly extends ClockWidget {}
    public static class Clear extends ClockWidget {}

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c); }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { refresh(c); }

    static void refresh(Context c) {
        draw(c, ClockWidget.class, true, true);
        draw(c, TimeOnly.class, false, true);
        draw(c, Clear.class, true, false);
    }

    private static void draw(Context c, Class<?> type, boolean date, boolean black) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, type));
        if (ids == null || ids.length == 0) return;
        Data d = Store.get(c);
        CharSequence format = "HH:mm";
        if (!d.h24) {
            SpannableString s = new SpannableString("h:mm a");
            s.setSpan(new RelativeSizeSpan(.35f), 4, 6, 0);
            format = s;
        }
        PendingIntent open = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class).putExtra("clock", true),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        boolean land = c.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        for (int id : ids) {
            Bundle o = m.getAppWidgetOptions(id);
            int w = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
            int h = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
            if (w <= 0) w = 110;
            if (h <= 0) h = 50;
            float letters = (d.mono ? 3f : 2.55f) + (d.h24 ? 0 : .75f);
            float big = Math.min(w * .92f / letters, h * (date ? .56f : .74f)), small = Math.min(big * .3f, w * .92f / 7);
            RemoteViews v = new RemoteViews(c.getPackageName(), d.mono ? R.layout.widget_mono : R.layout.widget);
            v.setInt(R.id.root, "setBackgroundColor", black ? Color.BLACK : Color.TRANSPARENT);
            // TextClock keeps itself on time, so the widget needs no alarms of its own.
            v.setCharSequence(R.id.time, "setFormat12Hour", format);
            v.setCharSequence(R.id.time, "setFormat24Hour", format);
            v.setTextViewTextSize(R.id.time, TypedValue.COMPLEX_UNIT_DIP, big);
            v.setTextViewTextSize(R.id.date, TypedValue.COMPLEX_UNIT_DIP, small);
            v.setViewVisibility(R.id.date, date ? View.VISIBLE : View.GONE);
            v.setOnClickPendingIntent(R.id.root, open);
            m.updateAppWidget(id, v);
        }
    }
}
