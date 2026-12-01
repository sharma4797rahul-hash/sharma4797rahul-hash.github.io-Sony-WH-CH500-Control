
package com.example.whch500control;

import android.media.session.MediaController;
import android.media.session.PlaybackState;

public class MusicController {

    private static MediaController activeController;

    public static void setController(MediaController controller) {
        activeController = controller;
    }

    public static MediaController getController() {
        return activeController;
    }

    public static void playPause() {
        if (activeController == null) return;

        PlaybackState state = activeController.getPlaybackState();

        if (state != null &&
            state.getState() == PlaybackState.STATE_PLAYING) {
            activeController.getTransportControls().pause();
        } else {
            activeController.getTransportControls().play();
        }
    }

    public static void next() {
        if (activeController != null) {
            activeController.getTransportControls().skipToNext();
        }
    }

    public static void previous() {
        if (activeController != null) {
            activeController.getTransportControls().skipToPrevious();
        }
    }
}
