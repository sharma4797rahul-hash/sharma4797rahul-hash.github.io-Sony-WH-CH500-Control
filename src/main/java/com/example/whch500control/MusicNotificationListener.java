package com.example.whch500control;

import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.List;

public class MusicNotificationListener
        extends NotificationListenerService {

    public static final String ACTION_MUSIC_UPDATE =
            "com.example.whch500control.MUSIC_UPDATE";

    private MediaSessionManager sessionManager;
    private MediaController activeController;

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

        refreshSessions();
    }

    @Override
    public void onListenerDisconnected() {
        removeControllerCallback();
        activeController = null;

        MusicController.setController(null);

        saveAndBroadcast(
                "Nothing playing", "", "", false
        );

        sessionManager = null;
        super.onListenerDisconnected();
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
            saveAndBroadcast(
                    "Notification access required",
                    "",
                    "",
                    false
            );
        } catch (Exception e) {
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
            }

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
