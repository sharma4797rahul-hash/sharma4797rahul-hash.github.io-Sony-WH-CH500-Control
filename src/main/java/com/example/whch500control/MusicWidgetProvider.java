package com.example.whch500control;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.RemoteViews;

public class MusicWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_PREVIOUS =
            "com.example.whch500control.PREVIOUS";

    public static final String ACTION_PLAY_PAUSE =
            "com.example.whch500control.PLAY_PAUSE";

    public static final String ACTION_NEXT =
            "com.example.whch500control.NEXT";

    @Override
    public void onUpdate(
            Context context,
            AppWidgetManager manager,
            int[] widgetIds) {

        for (int widgetId : widgetIds) {
            updateWidget(context, manager, widgetId);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);

        if (intent == null) return;

        String action = intent.getAction();

        try {
            if (ACTION_PREVIOUS.equals(action)) {
                MusicController.previous();

            } else if (ACTION_PLAY_PAUSE.equals(action)) {
                MusicController.playPause();

            } else if (ACTION_NEXT.equals(action)) {
                MusicController.next();
            }
        } catch (Exception ignored) {
        }

        if (ACTION_PREVIOUS.equals(action)
                || ACTION_PLAY_PAUSE.equals(action)
                || ACTION_NEXT.equals(action)
                || MusicNotificationListener.ACTION_MUSIC_UPDATE
                        .equals(action)) {

            updateAllWidgets(context);
        }
    }

    public static void updateAllWidgets(Context context) {
        AppWidgetManager manager =
                AppWidgetManager.getInstance(context);

        ComponentName component = new ComponentName(
                context,
                MusicWidgetProvider.class
        );

        int[] ids = manager.getAppWidgetIds(component);

        for (int id : ids) {
            updateWidget(context, manager, id);
        }
    }

    private static void updateWidget(
            Context context,
            AppWidgetManager manager,
            int widgetId) {

        SharedPreferences data =
                context.getSharedPreferences(
                        "music_data",
                        Context.MODE_PRIVATE
                );

        String title = data.getString(
                "title", "Nothing playing"
        );

        String artist = data.getString(
                "artist", "Play music to get started"
        );

        String app = data.getString(
                "app", "Sony Audio"
        );

        boolean playing = data.getBoolean(
                "playing", false
        );

        RemoteViews views = new RemoteViews(
                context.getPackageName(),
                R.layout.music_widget_layout
        );

        views.setTextViewText(R.id.widget_title, title);
        views.setTextViewText(R.id.widget_artist, artist);
        views.setTextViewText(R.id.widget_app, app);

        // Animated wave only while music is playing.
        views.setViewVisibility(
                R.id.widget_wave_playing,
                playing ? View.VISIBLE : View.GONE
        );
        views.setViewVisibility(
                R.id.widget_wave_idle,
                playing ? View.GONE : View.VISIBLE
        );

        // Headphone battery, shown only when the headphones report it.
        int battery = BatteryHelper.get(context);
        if (battery >= 0) {
            views.setTextViewText(
                    R.id.widget_battery,
                    "\uD83C\uDFA7 " + battery + "%"
            );
            views.setViewVisibility(R.id.widget_battery, View.VISIBLE);
        } else {
            views.setViewVisibility(R.id.widget_battery, View.GONE);
        }

        views.setTextViewText(
                R.id.widget_play_pause,
                playing ? "Ⅱ" : "▶"
        );

        setButtonIntent(
                context, views,
                R.id.widget_previous,
                ACTION_PREVIOUS, 1
        );

        setButtonIntent(
                context, views,
                R.id.widget_play_pause,
                ACTION_PLAY_PAUSE, 2
        );

        setButtonIntent(
                context, views,
                R.id.widget_next,
                ACTION_NEXT, 3
        );

        manager.updateAppWidget(widgetId, views);
    }

    private static void setButtonIntent(
            Context context,
            RemoteViews views,
            int viewId,
            String action,
            int requestCode) {

        Intent intent = new Intent(
                context,
                MusicWidgetProvider.class
        );

        intent.setAction(action);

        PendingIntent pendingIntent =
                PendingIntent.getBroadcast(
                        context,
                        requestCode,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE
                );

        views.setOnClickPendingIntent(
                viewId,
                pendingIntent
        );
    }
}
