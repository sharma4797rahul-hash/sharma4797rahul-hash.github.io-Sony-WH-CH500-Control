package com.example.whch500control;

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.List;

public class MusicNotificationListener
        extends NotificationListenerService {

    public static final String ACTION_MUSIC_UPDATE =
            "com.example.whch500control.MUSIC_UPDATE";

    /** Latest album art of the active track, or null. Read by the app screen. */
    public static volatile Bitmap albumArt = null;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private MediaSessionManager sessionManager;
    private MediaController activeController;
    private boolean bluetoothReceiverRegistered = false;

    private final BroadcastReceiver bluetoothReceiver =
            new BroadcastReceiver() {
        @Override
        public void onReceive(final Context context, Intent intent) {
            String action = intent.getAction();
            if (action == null) return;

            if (BatteryHelper.ACTION_BATTERY.equals(action)) {
                int level = intent.getIntExtra(
                        BatteryHelper.EXTRA_LEVEL, -1);

                if (level >= 0 && level <= 100) {
                    BatteryHelper.save(context, level);
                }

            } else if (BluetoothDevice.ACTION_ACL_CONNECTED
                    .equals(action)) {
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        BatteryHelper.refresh(context);
                    }
                }, 3000);

            } else if (BluetoothDevice.ACTION_ACL_DISCONNECTED
                    .equals(action)) {
                BatteryHelper.save(context, -1);

                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        BatteryHelper.refresh(context);
                    }
                }, 2000);
            }
        }
    };

    private final MediaController.Callback controllerCallback =
            new MediaController.Callback() {

        @Override
        public void onMetadataChanged(MediaMetadata metadata) {
            updateMusicInfo();
        }

        @Override
        public void onPlaybackStateChanged(PlaybackState state) {
            updateMusicInfo();
        }

        @Override
        public void onSessionDestroyed() {
            refreshSessions();
        }
    };

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();

        sessionManager = (MediaSessionManager)
                getSystemService(MEDIA_SESSION_SERVICE);

        registerBluetoothReceiver();
        BatteryHelper.refresh(this);

        refreshSessions();
    }

    @Override
    public void onListenerDisconnected() {
        unregisterBluetoothReceiver();

        removeControllerCallback();
        activeController = null;

        MusicController.setController(null);

        saveAndBroadcast(
                "Nothing playing", "", "", false
        );

        sessionManager = null;
        super.onListenerDisconnected();
    }

    private void registerBluetoothReceiver() {
        if (bluetoothReceiverRegistered) return;

        IntentFilter filter = new IntentFilter();
        filter.addAction(BatteryHelper.ACTION_BATTERY);
        filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);

        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(
                        bluetoothReceiver,
                        filter,
                        Context.RECEIVER_EXPORTED
                );
            } else {
                registerReceiver(bluetoothReceiver, filter);
            }
            bluetoothReceiverRegistered = true;
        } catch (Exception e) {
            bluetoothReceiverRegistered = false;
        }
    }

    private void unregisterBluetoothReceiver() {
        if (!bluetoothReceiverRegistered) return;

        try {
            unregisterReceiver(bluetoothReceiver);
        } catch (Exception ignored) {
        }
        bluetoothReceiverRegistered = false;
    }

    private void refreshSessions() {
        if (sessionManager == null) return;

        try {
            ComponentName component = new ComponentName(
                    this,
                    MusicNotificationListener.class
            );

            List<MediaController> sessions =
                    sessionManager.getActiveSessions(component);

            MediaController selected = null;

            if (sessions != null) {
                // First preference: a session currently playing.
                for (MediaController controller : sessions) {
                    PlaybackState state =
                            controller.getPlaybackState();

                    if (state != null &&
                            state.getState() ==
                                    PlaybackState.STATE_PLAYING) {
                        selected = controller;
                        break;
                    }
                }

                // Second preference: a session with track metadata.
                if (selected == null) {
                    for (MediaController controller : sessions) {
                        if (controller.getMetadata() != null) {
                            selected = controller;
                            break;
                        }
                    }
                }
            }

            if (selected != activeController) {
                removeControllerCallback();

                activeController = selected;

                if (activeController != null) {
                    activeController.registerCallback(
                            controllerCallback
                    );

                    MusicController.setController(
                            activeController
                    );
                } else {
                    MusicController.setController(null);
                }
            }

            updateMusicInfo();

        } catch (SecurityException e) {
            albumArt = null;
            saveAndBroadcast(
                    "Notification access required",
                    "",
                    "",
                    false
            );
        } catch (Exception e) {
            albumArt = null;
            saveAndBroadcast(
                    "Unable to detect music",
                    "",
                    "",
                    false
            );
        }
    }

    private void updateMusicInfo() {
        if (activeController == null) {
            albumArt = null;
            saveAndBroadcast(
                    "Nothing playing", "", "", false
            );
            return;
        }

        try {
            MediaMetadata metadata =
                    activeController.getMetadata();

            PlaybackState state =
                    activeController.getPlaybackState();

            String title = "Unknown track";
            String artist = "Unknown artist";
            Bitmap art = null;

            if (metadata != null) {
                String track = metadata.getString(
                        MediaMetadata.METADATA_KEY_TITLE
                );

                String performer = metadata.getString(
                        MediaMetadata.METADATA_KEY_ARTIST
                );

                if (track != null && !track.isEmpty()) {
                    title = track;
                }

                if (performer != null && !performer.isEmpty()) {
                    artist = performer;
                }

                art = metadata.getBitmap(
                        MediaMetadata.METADATA_KEY_ALBUM_ART
                );
                if (art == null) {
                    art = metadata.getBitmap(
                            MediaMetadata.METADATA_KEY_ART
                    );
                }
                if (art == null) {
                    art = metadata.getBitmap(
                            MediaMetadata.METADATA_KEY_DISPLAY_ICON
                    );
                }
            }

            albumArt = art;

            boolean playing = state != null &&
                    state.getState() ==
                            PlaybackState.STATE_PLAYING;

            String packageName =
                    activeController.getPackageName();

            String appName = packageName;

            try {
                appName = getPackageManager()
                        .getApplicationLabel(
                                getPackageManager()
                                        .getApplicationInfo(
                                                packageName, 0
                                        )
                        ).toString();
            } catch (Exception ignored) {
            }

            saveAndBroadcast(
                    title, artist, appName, playing
            );

        } catch (Exception e) {
            albumArt = null;
            saveAndBroadcast(
                    "Unable to read track",
                    "",
                    "",
                    false
            );
        }
    }

    private void saveAndBroadcast(
            String title,
            String artist,
            String appName,
            boolean playing) {

        SharedPreferences preferences =
                getSharedPreferences(
                        "music_data",
                        MODE_PRIVATE
                );

        preferences.edit()
                .putString("title", title)
                .putString("artist", artist)
                .putString("app", appName)
                .putBoolean("playing", playing)
                .apply();

        Intent intent = new Intent(ACTION_MUSIC_UPDATE);
        intent.setPackage(getPackageName());

        intent.putExtra("title", title);
        intent.putExtra("artist", artist);
        intent.putExtra("app", appName);
        intent.putExtra("playing", playing);

        sendBroadcast(intent);

        MusicWidgetProvider.updateAllWidgets(this);
    }

    private void removeControllerCallback() {
        if (activeController != null) {
            try {
                activeController.unregisterCallback(
                        controllerCallback
                );
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void onNotificationPosted(
            StatusBarNotification notification) {
        refreshSessions();
    }

    @Override
    public void onNotificationRemoved(
            StatusBarNotification notification) {
        refreshSessions();
    }
}
