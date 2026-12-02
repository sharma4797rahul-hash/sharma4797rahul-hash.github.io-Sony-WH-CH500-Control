package com.example.whch500control;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;

/** Stores which action runs for each volume-button gesture, and runs actions. */
public class CommandStore {

    public static final String KEY_UP = "VOL_UP";
    public static final String KEY_DOWN = "VOL_DOWN";

    /** Gesture ids: 1, 2, 3 = number of presses. LONG = hold. */
    public static final int LONG = -1;

    public static final String NONE = "NONE";
    public static final String NEXT = "NEXT";
    public static final String PREVIOUS = "PREVIOUS";
    public static final String PLAY_PAUSE = "PLAY_PAUSE";
    public static final String VOL_UP = "VOL_UP";
    public static final String VOL_DOWN = "VOL_DOWN";
    public static final String MUTE = "MUTE";
    public static final String OPEN_APP = "OPEN_APP";

    public static final String[] ACTIONS = {
            NONE, NEXT, PREVIOUS, PLAY_PAUSE,
            VOL_UP, VOL_DOWN, MUTE, OPEN_APP
    };

    public static final String[] LABELS = {
            "Normal behavior", "Next song", "Previous song",
            "Play / Pause", "Volume up", "Volume down",
            "Mute / Unmute", "Open this app"
    };

    private static final int[] GESTURES = {1, 2, 3, LONG};

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("commands", Context.MODE_PRIVATE);
    }

    private static String ruleKey(String key, int gesture) {
        return key + ":" + gesture;
    }

    public static String get(Context context, String key, int gesture) {
        return prefs(context).getString(ruleKey(key, gesture), NONE);
    }

    public static void set(Context context, String key, int gesture, String action) {
        prefs(context).edit().putString(ruleKey(key, gesture), action).apply();
    }

    public static String label(String action) {
        for (int i = 0; i < ACTIONS.length; i++) {
            if (ACTIONS[i].equals(action)) return LABELS[i];
        }
        return LABELS[0];
    }

    public static boolean isEnabled(Context context) {
        return prefs(context).getBoolean("enabled", true);
    }

    public static void setEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean("enabled", value).apply();
    }

    public static boolean onlyBluetooth(Context context) {
        return prefs(context).getBoolean("only_bluetooth", true);
    }

    public static void setOnlyBluetooth(Context context, boolean value) {
        prefs(context).edit().putBoolean("only_bluetooth", value).apply();
    }

    public static boolean hasAnyRule(Context context, String key) {
        for (int gesture : GESTURES) {
            if (!NONE.equals(get(context, key, gesture))) return true;
        }
        return false;
    }

    /** Highest press count (1-3) that has a rule; at least 1. */
    public static int maxTaps(Context context, String key) {
        int max = 1;
        for (int gesture = 1; gesture <= 3; gesture++) {
            if (!NONE.equals(get(context, key, gesture))) max = gesture;
        }
        return max;
    }

    public static void perform(Context context, String action) {
        if (action == null || NONE.equals(action)) return;

        AudioManager audio = (AudioManager)
                context.getSystemService(Context.AUDIO_SERVICE);

        try {
            switch (action) {
                case NEXT:
                    MusicController.next();
                    break;
                case PREVIOUS:
                    MusicController.previous();
                    break;
                case PLAY_PAUSE:
                    MusicController.playPause();
                    break;
                case VOL_UP:
                    audio.adjustStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            AudioManager.ADJUST_RAISE,
                            AudioManager.FLAG_SHOW_UI);
                    break;
                case VOL_DOWN:
                    audio.adjustStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            AudioManager.ADJUST_LOWER,
                            AudioManager.FLAG_SHOW_UI);
                    break;
                case MUTE:
                    audio.adjustStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            AudioManager.ADJUST_TOGGLE_MUTE,
                            AudioManager.FLAG_SHOW_UI);
                    break;
                case OPEN_APP:
                    Intent launch = context.getPackageManager()
                            .getLaunchIntentForPackage(context.getPackageName());
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(launch);
                    }
                    break;
                default:
                    break;
            }
        } catch (Exception ignored) {
        }
    }
}
