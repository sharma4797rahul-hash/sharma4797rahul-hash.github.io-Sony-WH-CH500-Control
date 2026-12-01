
package com.example.whch500control;

import android.Manifest;
import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.provider.Settings;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.audiofx.Equalizer;
import android.view.View;
import android.widget.*;

import java.util.Locale;

public class MainActivity extends Activity {

    private LinearLayout root;

    private TextView connectionText;
    private TextView batteryText;
    private TextView equalizerStatus;

    private TextView musicTitle;
    private TextView musicArtist;
    private TextView musicApp;
    private TextView musicStatus;
    private TextView musicWave;

    private Equalizer equalizer;
    private BluetoothAdapter bluetoothAdapter;

    private short bandCount = 0;
    private short minLevel = -1500;
    private short maxLevel = 1500;

    private boolean receiverRegistered = false;
    private boolean musicReceiverRegistered = false;

    private final String BATTERY_EXTRA =
            "android.bluetooth.device.extra.BATTERY_LEVEL";

    private final BroadcastReceiver batteryReceiver =
            new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {

            int level = intent.getIntExtra(BATTERY_EXTRA, -1);

            if (level >= 0 && level <= 100) {
                batteryText.setText("Battery: " + level + "%");
            }
        }
    };

    private final BroadcastReceiver musicReceiver =
            new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateMusicDisplay();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(Color.rgb(12, 12, 16));
        getWindow().setNavigationBarColor(Color.rgb(12, 12, 16));

        BluetoothManager manager =
                (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);

        bluetoothAdapter = manager != null
                ? manager.getAdapter()
                : null;

        buildInterface();
        initializeEqualizer();
        registerBatteryReceiver();
        checkBluetoothPermission();
        updateConnection();
        updateMusicDisplay();
    }

    @Override
    protected void onStart() {
        super.onStart();

        IntentFilter filter = new IntentFilter(
                MusicNotificationListener.ACTION_MUSIC_UPDATE
        );

        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(
                        musicReceiver,
                        filter,
                        Context.RECEIVER_NOT_EXPORTED
                );
            } else {
                registerReceiver(musicReceiver, filter);
            }

            musicReceiverRegistered = true;

        } catch (Exception ignored) {
        }

        updateMusicDisplay();
    }

    @Override
    protected void onStop() {
        super.onStop();

        if (musicReceiverRegistered) {
            try {
                unregisterReceiver(musicReceiver);
            } catch (Exception ignored) {
            }

            musicReceiverRegistered = false;
        }
    }

    private int dp(float value) {
        return (int) (
                value * getResources().getDisplayMetrics().density
        );
    }

    private GradientDrawable background(int color, int radius) {

        GradientDrawable drawable = new GradientDrawable();

        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));

        return drawable;
    }

    private TextView text(String value, int size, int color) {

        TextView view = new TextView(this);

        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);

        return view;
    }

    private LinearLayout card() {

        LinearLayout layout = new LinearLayout(this);

        layout.setOrientation(LinearLayout.VERTICAL);

        layout.setPadding(
                dp(16), dp(16), dp(16), dp(16)
        );

        layout.setBackground(
                background(Color.rgb(28, 28, 36), 18)
        );

        return layout;
    }

    private void addSpace(int height) {

        View space = new View(this);

        root.addView(
                space,
                new LinearLayout.LayoutParams(1, dp(height))
        );
    }

    private void addSpaceTo(LinearLayout layout, int height) {

        View space = new View(this);

        layout.addView(
                space,
                new LinearLayout.LayoutParams(1, dp(height))
        );
    }

    private void addHeading(String name) {

        TextView heading = text(
                name,
                15,
                Color.rgb(255, 85, 85)
        );

        heading.setTypeface(null, Typeface.BOLD);

        root.addView(heading);
        addSpace(8);
    }

    private Button button(String label) {

        Button button = new Button(this);

        button.setText(label);
        button.setTextColor(Color.WHITE);

        button.setBackground(
                background(Color.rgb(45, 45, 56), 12)
        );

        return button;
    }

    private void buildInterface() {

        ScrollView scroll = new ScrollView(this);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        root.setPadding(
                dp(20), dp(25), dp(20), dp(35)
        );

        root.setBackgroundColor(Color.rgb(12, 12, 16));

        scroll.addView(root);
        setContentView(scroll);

        TextView brand = text(
                "SONY AUDIO",
                13,
                Color.rgb(255, 75, 75)
        );

        brand.setTypeface(null, Typeface.BOLD);
        root.addView(brand);

        TextView title = text(
                "WH-CH500",
                30,
                Color.WHITE
        );

        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        root.addView(text(
                "PERSONAL AUDIO CONTROL CENTER",
                11,
                Color.LTGRAY
        ));

        addSpace(25);

        // Bluetooth status

        LinearLayout statusCard = card();

        connectionText = text(
                "Checking Bluetooth...",
                17,
                Color.WHITE
        );

        batteryText = text(
                "Battery: Not reported",
                15,
                Color.LTGRAY
        );

        statusCard.addView(connectionText);
        addSpaceTo(statusCard, 8);
        statusCard.addView(batteryText);

        root.addView(statusCard);

        addSpace(25);

        // Now playing section

        addHeading("NOW PLAYING");

        LinearLayout musicCard = card();

        musicApp = text(
                "Music app: Not detected",
                12,
                Color.rgb(255, 100, 100)
        );

        musicTitle = text(
                "Nothing playing",
                20,
                Color.WHITE
        );

        musicTitle.setTypeface(null, Typeface.BOLD);

        musicArtist = text(
                "Play music on your phone",
                14,
                Color.LTGRAY
        );

        musicStatus = text(
                "● NOT PLAYING",
                12,
                Color.LTGRAY
        );

        musicWave = text(
                "▁▁▁▁▁▁▁▁",
                23,
                Color.rgb(255, 85, 85)
        );

        musicWave.setGravity(Gravity.CENTER);

        musicCard.addView(musicApp);
        addSpaceTo(musicCard, 12);
        musicCard.addView(musicTitle);
        addSpaceTo(musicCard, 5);
        musicCard.addView(musicArtist);
        addSpaceTo(musicCard, 12);
        musicCard.addView(musicStatus);
        addSpaceTo(musicCard, 8);
        musicCard.addView(musicWave);

        root.addView(musicCard);

        addSpace(12);

        Button notificationButton = button(
                "ENABLE MUSIC DETECTION"
        );

        notificationButton.setOnClickListener(v ->
                openNotificationSettings()
        );

        root.addView(notificationButton);

        addSpace(8);

        Button refreshMusic = button(
                "REFRESH MUSIC INFORMATION"
        );

        refreshMusic.setOnClickListener(v -> {
            updateMusicDisplay();
            MusicWidgetProvider.updateAllWidgets(this);
        });

        root.addView(refreshMusic);

        addSpace(25);

        // Equalizer

        addHeading("SOUND EQUALIZER");

        equalizerStatus = text(
                "Initializing audio effects...",
                12,
                Color.LTGRAY
        );

        root.addView(equalizerStatus);

        addSpace(12);

        String[] names = {
                "Bass",
                "Low Mid",
                "Mid",
                "High Mid",
                "Treble"
        };

        for (int i = 0; i < 5; i++) {
            createEqualizerControl(names[i], i);
        }

        addSpace(20);

        addHeading("SOUND PROFILES");

        addPresetButton("BALANCED", 0);
        addPresetButton("BASS BOOST", 1);
        addPresetButton("VOCAL", 2);
        addPresetButton("TREBLE", 3);
        addPresetButton("CINEMA", 4);

        addSpace(20);

        addHeading("BLUETOOTH");

        Button refresh = button("REFRESH CONNECTION");

        refresh.setOnClickListener(v -> updateConnection());

        root.addView(refresh);

        addSpace(15);

        TextView note = text(
                "Equalizer functionality depends on Android " +
                "audio-effect support. Headphone battery " +
                "reporting depends on Bluetooth data provided " +
                "by your headphones.",
                12,
                Color.LTGRAY
        );

        root.addView(note);
    }

    private void updateMusicDisplay() {

        if (musicTitle == null) return;

        android.content.SharedPreferences data =
                getSharedPreferences("music_data", MODE_PRIVATE);

        String title = data.getString(
                "title", "Nothing playing"
        );

        String artist = data.getString(
                "artist", "Play music on your phone"
        );

        String app = data.getString(
                "app", "Not detected"
        );

        boolean playing = data.getBoolean(
                "playing", false
        );

        musicTitle.setText(title);
        musicArtist.setText(artist);
        musicApp.setText("Music app: " + app);

        if (playing) {

            musicStatus.setText("● PLAYING");
            musicStatus.setTextColor(
                    Color.rgb(100, 230, 140)
            );

            musicWave.setText("▂▄▆█▆▄▂");

        } else {

            musicStatus.setText("● PAUSED / STOPPED");
            musicStatus.setTextColor(Color.LTGRAY);

            musicWave.setText("▁▁▁▁▁▁▁▁");
        }
    }

    private void openNotificationSettings() {

        try {

            Intent intent = new Intent(
                    Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            );

            startActivity(intent);

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Open Android Settings and find Notification Access",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void createEqualizerControl(
            String name,
            int controlIndex
    ) {

        LinearLayout item = new LinearLayout(this);

        item.setOrientation(LinearLayout.VERTICAL);

        item.setPadding(0, dp(8), 0, dp(8));

        TextView label = text(
                name + "   0 dB",
                14,
                Color.WHITE
        );

        SeekBar seek = new SeekBar(this);

        seek.setMax(3000);
        seek.setProgress(1500);

        seek.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onProgressChanged(
                    SeekBar bar,
                    int progress,
                    boolean fromUser
            ) {

                if (!fromUser ||
                    equalizer == null ||
                    bandCount == 0) {
                    return;
                }

                try {

                    short band = getMappedBand(controlIndex);

                    short level = (short) (
                            minLevel +
                            (progress * (maxLevel - minLevel) / 3000)
                    );

                    equalizer.setBandLevel(band, level);

                    label.setText(
                            name + "   " +
                            String.format(
                                    Locale.US,
                                    "%.1f dB",
                                    level / 100f
                            )
                    );

                } catch (Exception ignored) {
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });

        item.addView(label);
        item.addView(seek);

        root.addView(item);
    }

    private short getMappedBand(int index) {

        if (bandCount <= 1) return 0;

        int mapped = Math.round(
                index * (bandCount - 1) / 4f
        );

        return (short) mapped;
    }

    private void initializeEqualizer() {

        try {

            equalizer = new Equalizer(0, 0);
            equalizer.setEnabled(true);

            bandCount = equalizer.getNumberOfBands();

            short[] range = equalizer.getBandLevelRange();

            minLevel = range[0];
            maxLevel = range[1];

            equalizerStatus.setText(
                    "Equalizer ready: " +
                    bandCount +
                    " available bands"
            );

        } catch (Exception e) {

            equalizer = null;

            equalizerStatus.setText(
                    "Equalizer unavailable on this device"
            );
        }
    }

    private void applyPreset(int preset) {

        if (equalizer == null || bandCount == 0) {

            Toast.makeText(
                    this,
                    "Equalizer unavailable",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        int[][] profiles = {
                {0, 0, 0, 0, 0},
                {700, 500, 0, 100, 300},
                {-200, 100, 500, 600, 200},
                {-200, 0, 100, 500, 800},
                {500, 200, -100, 300, 500}
        };

        String[] profileNames = {
                "Balanced",
                "Bass Boost",
                "Vocal",
                "Treble",
                "Cinema"
        };

        try {

            for (short i = 0; i < bandCount; i++) {

                int profileIndex = Math.round(
                        i * 4f / Math.max(1, bandCount - 1)
                );

                int value =
                        profiles[preset][profileIndex] * 100;

                value = Math.max(
                        minLevel,
                        Math.min(maxLevel, value)
                );

                equalizer.setBandLevel(i, (short) value);
            }

            Toast.makeText(
                    this,
                    "Applied: " + profileNames[preset],
                    Toast.LENGTH_SHORT
            ).show();

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Could not apply profile",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void addPresetButton(String name, int preset) {

        Button b = button(name);

        b.setOnClickListener(v -> applyPreset(preset));

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, dp(48));

        params.bottomMargin = dp(8);

        root.addView(b, params);
    }

    private void checkBluetoothPermission() {

        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(
                    Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                    new String[]{
                            Manifest.permission.BLUETOOTH_CONNECT
                    },
                    100
            );
        }
    }

    private void updateConnection() {

        if (bluetoothAdapter == null) {

            connectionText.setText("Bluetooth unavailable");
            return;
        }

        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(
                    Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED) {

            connectionText.setText(
                    "Bluetooth permission required"
            );

            return;
        }

        try {

            int state = bluetoothAdapter.getProfileConnectionState(
                    BluetoothProfile.A2DP
            );

            if (state == BluetoothProfile.STATE_CONNECTED) {

                connectionText.setText(
                        "Bluetooth audio connected"
                );

            } else {

                connectionText.setText(
                        "Bluetooth audio not connected"
                );
            }

        } catch (SecurityException e) {

            connectionText.setText(
                    "Bluetooth permission required"
            );
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {

        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults
        );

        if (requestCode == 100) {
            updateConnection();
        }
    }

    private void registerBatteryReceiver() {

        IntentFilter filter = new IntentFilter(
                "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        );

        try {

            if (Build.VERSION.SDK_INT >= 33) {

                registerReceiver(
                        batteryReceiver,
                        filter,
                        Context.RECEIVER_EXPORTED
                );

            } else {

                registerReceiver(batteryReceiver, filter);
            }

            receiverRegistered = true;

        } catch (Exception e) {

            batteryText.setText("Battery: Not available");
        }
    }

    @Override
    protected void onDestroy() {

        super.onDestroy();

        if (receiverRegistered) {

            try {
                unregisterReceiver(batteryReceiver);
            } catch (Exception ignored) {
            }
        }

        if (equalizer != null) {

            try {
                equalizer.release();
            } catch (Exception ignored) {
            }

            equalizer = null;
        }
    }
}
