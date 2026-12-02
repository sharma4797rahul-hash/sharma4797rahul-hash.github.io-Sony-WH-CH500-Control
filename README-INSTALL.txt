# Sony WH-CH500 Control — Arctic Cyber patch

This patch is based on the repository's `main` branch inspected on 2 Dec 2026.

## Files to replace
- `src/main/java/com/example/whch500control/MusicNotificationListener.java`
- `src/main/java/com/example/whch500control/MusicWidgetProvider.java`
- `src/main/java/com/example/whch500control/WaveView.java`
- `src/main/res/layout/music_widget_layout.xml`
- `src/main/res/xml/music_widget_info.xml`
- `src/main/res/drawable/wave_0.xml` through `wave_7.xml`
- `src/main/res/drawable/wave_idle.xml`

## File to add
- `src/main/java/com/example/whch500control/AlbumArtStore.java`
- `src/main/res/drawable/widget_scrim.xml`

Keep all other existing files unchanged for this patch.

## Arctic Cyber colours for MainActivity.java
In `MainActivity.java`, replace only the existing colour constant values with:
```java
private static final int BG = 0xFF07101F;
private static final int CARD_TOP = 0xFF14243A;
private static final int CARD_BOTTOM = 0xFF0B1729;
private static final int ACCENT = 0xFF087BFF;
private static final int ACCENT2 = 0xFF00E5FF;
private static final int MUTED = 0xFF9AB8D0;
private static final int CHIP = 0xFF172D49;
```
Also change the album-art fallback line in `buildNowPlaying()` from:
```java
albumArt.setBackground(gradient(0xFF4A2A36, 0xFF22222E, 18));
```
to:
```java
albumArt.setBackground(gradient(0xFF087BFF, 0xFF172D49, 18));
```

## What this patch changes
- Saves the current album art privately so the widget can reuse it after updates.
- Shows a softened album-art background behind the wide widget with a dark readability overlay.
- Replaces the bar visualizer with flowing multi-ribbon Quantum Waves.
- Uses a wide, resizable widget layout with track details, source app, battery (only when reported), and playback controls.
- Keeps the existing notification listener, media session, battery helper, volume-button service, equalizer and playback command architecture.

## Important notes
- The Sony WH-CH500 does not guarantee that Android exposes its battery percentage. The app can display it only when the phone/headset reports a level.
- The widget artwork is a downsampled/upscaled soft background, not a GPU blur effect.
- The Android APK build must be checked after these files are uploaded. This patch has not yet been run through GitHub Actions.
