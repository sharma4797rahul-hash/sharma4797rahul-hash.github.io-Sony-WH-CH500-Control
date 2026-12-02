package com.example.whch500control;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Keeps the headphone battery percentage in one place so the app and the
 * widget show the same value. The value only exists if the headphones
 * report it to Android.
 */
public class BatteryHelper {

    public static final String ACTION_BATTERY =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED";

    public static final String EXTRA_LEVEL =
            "android.bluetooth.device.extra.BATTERY_LEVEL";

    public static final String ACTION_BATTERY_UPDATE =
            "com.example.whch500control.BATTERY_UPDATE";

    private static final String PREFS = "battery_data";

    /** Returns 0-100, or -1 when the headphones do not report a level. */
    public static int get(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt("level", -1);
    }

    public static void save(Context context, int level) {
        int old = get(context);

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putInt("level", level).apply();

        if (old == level) return;

        Intent intent = new Intent(ACTION_BATTERY_UPDATE);
        intent.setPackage(context.getPackageName());
        context.sendBroadcast(intent);

        MusicWidgetProvider.updateAllWidgets(context);
    }

    /** Asks connected Bluetooth audio devices for their battery level. */
    public static void refresh(final Context context) {
        try {
            if (Build.VERSION.SDK_INT >= 31 &&
                    context.checkSelfPermission(
                            Manifest.permission.BLUETOOTH_CONNECT
                    ) != PackageManager.PERMISSION_GRANTED) {
                return;
            }

            BluetoothManager manager = (BluetoothManager)
                    context.getSystemService(Context.BLUETOOTH_SERVICE);
            if (manager == null) return;

            final BluetoothAdapter adapter = manager.getAdapter();
            if (adapter == null || !adapter.isEnabled()) return;

            int[] profiles = {
                    BluetoothProfile.HEADSET,
                    BluetoothProfile.A2DP
            };

            for (int profile : profiles) {
                adapter.getProfileProxy(
                        context.getApplicationContext(),
                        new BluetoothProfile.ServiceListener() {
                            @Override
                            public void onServiceConnected(
                                    int type, BluetoothProfile proxy) {
                                try {
                                    List<BluetoothDevice> devices =
                                            proxy.getConnectedDevices();

                                    for (BluetoothDevice device : devices) {
                                        int level = readLevel(device);
                                        if (level >= 0 && level <= 100) {
                                            save(context, level);
                                            break;
                                        }
                                    }
                                } catch (Throwable ignored) {
                                } finally {
                                    try {
                                        adapter.closeProfileProxy(type, proxy);
                                    } catch (Throwable ignored) {
                                    }
                                }
                            }

                            @Override
                            public void onServiceDisconnected(int type) {
                            }
                        },
                        profile
                );
            }
        } catch (Throwable ignored) {
        }
    }

    private static int readLevel(BluetoothDevice device) {
        try {
            Method method =
                    BluetoothDevice.class.getMethod("getBatteryLevel");
            Object result = method.invoke(device);
            return result instanceof Integer ? (Integer) result : -1;
        } catch (Throwable t) {
            return -1;
        }
    }
}
