package com.example.whch500control;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * Watches the volume buttons so double press, triple press and long press
 * can run custom commands. Only keys that have a rule are intercepted.
 */
public class VolumeKeyService extends AccessibilityService {

    private static final int TAP_WINDOW_MS = 320;
    private static final int LONG_PRESS_MS = 600;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private final KeyState up =
            new KeyState(CommandStore.KEY_UP, KeyEvent.KEYCODE_VOLUME_UP);

    private final KeyState down =
            new KeyState(CommandStore.KEY_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN);

    private class KeyState {
        final String key;
        final int keyCode;
        int taps = 0;
        boolean longFired = false;

        final Runnable finishTaps = new Runnable() {
            @Override
            public void run() {
                int count = taps;
                taps = 0;
                fireTaps(KeyState.this, count);
            }
        };

        final Runnable longPress = new Runnable() {
            @Override
            public void run() {
                longFired = true;
                taps = 0;
                fireLong(KeyState.this);
            }
        };

        KeyState(String key, int keyCode) {
            this.key = key;
            this.keyCode = keyCode;
        }
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();

        KeyState state;
        if (code == KeyEvent.KEYCODE_VOLUME_UP) {
            state = up;
        } else if (code == KeyEvent.KEYCODE_VOLUME_DOWN) {
            state = down;
        } else {
            return false;
        }

        if (!CommandStore.isEnabled(this)) return false;
        if (!CommandStore.hasAnyRule(this, state.key)) return false;
        if (CommandStore.onlyBluetooth(this) && !bluetoothAudioConnected()) {
            return false;
        }

        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() > 0) return true;

            state.longFired = false;
            handler.removeCallbacks(state.finishTaps);
            handler.removeCallbacks(state.longPress);
            handler.postDelayed(state.longPress, LONG_PRESS_MS);
            return true;
        }

        if (event.getAction() == KeyEvent.ACTION_UP) {
            handler.removeCallbacks(state.longPress);

            if (state.longFired) {
                state.longFired = false;
                return true;
            }

            state.taps++;

            if (state.taps >= CommandStore.maxTaps(this, state.key)) {
                handler.removeCallbacks(state.finishTaps);
                int count = state.taps;
                state.taps = 0;
                fireTaps(state, count);
            } else {
                handler.removeCallbacks(state.finishTaps);
                handler.postDelayed(state.finishTaps, TAP_WINDOW_MS);
            }
            return true;
        }

        return false;
    }

    private void fireTaps(KeyState state, int count) {
        int gesture = Math.min(count, 3);
        String action = CommandStore.get(this, state.key, gesture);

        if (CommandStore.NONE.equals(action)) {
            for (int i = 0; i < count; i++) {
                defaultVolume(state);
            }
        } else {
            CommandStore.perform(this, action);
        }
    }

    private void fireLong(KeyState state) {
        String action = CommandStore.get(this, state.key, CommandStore.LONG);

        if (CommandStore.NONE.equals(action)) {
            defaultVolume(state);
        } else {
            CommandStore.perform(this, action);
        }
    }

    private void defaultVolume(KeyState state) {
        CommandStore.perform(
                this,
                CommandStore.KEY_UP.equals(state.key)
                        ? CommandStore.VOL_UP
                        : CommandStore.VOL_DOWN
        );
    }

    private boolean bluetoothAudioConnected() {
        if (Build.VERSION.SDK_INT < 23) return true;

        AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (audio == null) return false;

        for (AudioDeviceInfo device :
                audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            int type = device.getType();
            if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                    || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }
}
