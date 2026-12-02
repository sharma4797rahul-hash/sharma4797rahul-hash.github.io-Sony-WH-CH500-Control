package com.example.whch500control;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.audiofx.Equalizer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.*;

import java.util.Locale;

public class MainActivity extends Activity {

    // ARCTIC CYBER COLOR PALETTE
    private static final int BG = 0xFF07101F;
    private static final int CARD_TOP = 0xFF14243A;
    private static final int CARD_BOTTOM = 0xFF0B1729;
    private static final int ACCENT = 0xFF087BFF;
    private static final int ACCENT2 = 0xFF00E5FF;
    private static final int MUTED = 0xFF9AB8D0;
    private static final int CHIP = 0xFF172D49;

    private static final String[] EQ_NAMES =
            {"Bass", "Low Mid", "Mid", "High Mid", "Treble"};

    private static final String[] PRESET_NAMES =
            {"Balanced", "Bass Boost", "Vocal", "Treble", "Cinema"};

    // Band levels in millibels (100 = 1 dB).
    private static final int[][] PROFILES = {
            {0, 0, 0, 0, 0},
            {700, 500, 0, 100, 300},
            {-200, 100, 500, 600, 200},
            {-200, 0, 100, 500, 800},
            {500, 200, -100, 300, 500}
    };

    private final Handler uiHandler =
            new Handler(Looper.getMainLooper());

    private LinearLayout root;

    private TextView connectionText;
    private TextView batteryText;
    private TextView batteryHint;
    private LinearLayout batteryTrack;
    private View batteryFill;
    private View batteryRest;

    private ImageView albumArt;
    private TextView musicTitle;
    private TextView musicArtist;
    private TextView musicApp;
    private TextView musicStatus;
    private TextView playButton;
    private WaveView waveView;

    private TextView equalizerStatus;
    private final SeekBar[] seeks = new SeekBar[5];
    private final TextView[] eqLabels = new TextView[5];
    private final TextView[] chips = new TextView[5];

    private TextView serviceStatus;

    private Equalizer equalizer;
    private BluetoothAdapter bluetoothAdapter;

    private short bandCount;
    private short minLevel = -1500;
    private short maxLevel = 1500;

    private boolean receiversRegistered;

    private final BroadcastReceiver musicReceiver =
            new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateMusicDisplay();
        }
    };

    private final BroadcastReceiver batteryUpdateReceiver =
            new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateBatteryDisplay();
        }
    };

    private final BroadcastReceiver systemBatteryReceiver =
            new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int level = intent.getIntExtra(
                    BatteryHelper.EXTRA_LEVEL, -1);

            if (level >= 0 && level <= 100) {
                BatteryHelper.save(context, level);
            }

            updateBatteryDisplay();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        BluetoothManager manager =
                (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);

        bluetoothAdapter = manager != null
                ? manager.getAdapter() : null;

        buildInterface();
        initializeEqualizer();
        checkBluetoothPermission();
        updateConnection();
        updateMusicDisplay();
        updateBatteryDisplay();
        updateServiceStatus();
    }

    @Override
    protected void onStart() {
        super.onStart();

        try {
            IntentFilter musicFilter = new IntentFilter(
                    MusicNotificationListener.ACTION_MUSIC_UPDATE);

            IntentFilter batteryUpdateFilter = new IntentFilter(
                    BatteryHelper.ACTION_BATTERY_UPDATE);

            IntentFilter systemFilter = new IntentFilter(
                    BatteryHelper.ACTION_BATTERY);

            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(
                        musicReceiver,
                        musicFilter,
                        Context.RECEIVER_NOT_EXPORTED);

                registerReceiver(
                        batteryUpdateReceiver,
                        batteryUpdateFilter,
                        Context.RECEIVER_NOT_EXPORTED);

                registerReceiver(
                        systemBatteryReceiver,
                        systemFilter,
                        Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(musicReceiver, musicFilter);
                registerReceiver(
                        batteryUpdateReceiver, batteryUpdateFilter);
                registerReceiver(systemBatteryReceiver, systemFilter);
            }

            receiversRegistered = true;

        } catch (Exception e) {
            receiversRegistered = false;
        }

        updateMusicDisplay();
        updateBatteryDisplay();
    }

    @Override
    protected void onResume() {
        super.onResume();

        updateConnection();
        updateMusicDisplay();
        updateBatteryDisplay();
        updateServiceStatus();

        BatteryHelper.refresh(this);
    }

    @Override
    protected void onStop() {
        if (receiversRegistered) {

            try {
                unregisterReceiver(musicReceiver);
            } catch (Exception ignored) {
            }

            try {
                unregisterReceiver(batteryUpdateReceiver);
            } catch (Exception ignored) {
            }

            try {
                unregisterReceiver(systemBatteryReceiver);
            } catch (Exception ignored) {
            }

            receiversRegistered = false;
        }

        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (equalizer != null) {
            try {
                equalizer.release();
            } catch (Exception ignored) {
            }

            equalizer = null;
        }

        super.onDestroy();
    }

    // ------------------------------------------------------------
    // UI HELPERS
    // ------------------------------------------------------------

    private int dp(float value) {
        return (int) (value *
                getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(
            int color, float radiusDp) {

        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));

        return drawable;
    }

    private GradientDrawable gradient(
            int c1, int c2, float radiusDp) {

        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{c1, c2});

        drawable.setCornerRadius(dp(radiusDp));

        return drawable;
    }

    private TextView text(
            String value, int size, int color, boolean bold) {

        TextView view = new TextView(this);

        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);

        if (bold) {
            view.setTypeface(null, Typeface.BOLD);
        }

        return view;
    }

    private LinearLayout.LayoutParams params(
            int width, int height) {

        return new LinearLayout.LayoutParams(width, height);
    }

    private void space(
            LinearLayout parent, int heightDp) {

        View view = new View(this);
        parent.addView(view, params(1, dp(heightDp)));
    }

    private LinearLayout card() {

        LinearLayout layout = new LinearLayout(this);

        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(
                dp(18), dp(18), dp(18), dp(18));

        GradientDrawable background = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{CARD_TOP, CARD_BOTTOM});

        background.setCornerRadius(dp(24));
        background.setStroke(dp(1), 0x22FFFFFF);

        layout.setBackground(background);

        LinearLayout.LayoutParams p = params(-1, -2);
        p.bottomMargin = dp(16);

        root.addView(layout, p);

        return layout;
    }

    private void section(String name) {

        TextView heading = text(
                name, 12, ACCENT, true);

        heading.setLetterSpacing(0.15f);

        LinearLayout.LayoutParams p = params(-2, -2);

        p.topMargin = dp(10);
        p.bottomMargin = dp(10);
        p.leftMargin = dp(4);

        root.addView(heading, p);
    }

    private Button pill(String label, boolean primary) {

        Button b = new Button(this);

        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(12);
        b.setTypeface(null, Typeface.BOLD);

        b.setBackground(primary
                ? gradient(ACCENT, ACCENT2, 16)
                : rounded(CHIP, 16));

        return b;
    }

    private TextView circleButton(
            String glyph, int sizeDp, boolean primary) {

        TextView view = text(
                glyph,
                primary ? 24 : 20,
                Color.WHITE,
                true);

        view.setGravity(Gravity.CENTER);

        GradientDrawable shape = primary
                ? new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        new int[]{ACCENT, ACCENT2})
                : new GradientDrawable();

        shape.setShape(GradientDrawable.OVAL);

        if (!primary) {
            shape.setColor(CHIP);
        }

        view.setBackground(shape);
        view.setLayoutParams(params(dp(sizeDp), dp(sizeDp)));
        view.setClickable(true);

        return view;
    }

    // ------------------------------------------------------------
    // MAIN INTERFACE
    // ------------------------------------------------------------

    private void buildInterface() {

        ScrollView scroll = new ScrollView(this);

        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.setBackgroundColor(BG);

        root = new LinearLayout(this);

        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(
                dp(18), dp(20), dp(18), dp(36));
        root.setBackgroundColor(BG);

        scroll.addView(root);
        setContentView(scroll);

        buildHeader();
        buildStatusCard();
        buildNowPlaying();
        buildCommands();
        buildEqualizer();
        buildFooter();
    }

    private void buildHeader() {

        TextView brand = text(
                "SONY AUDIO", 12, ACCENT2, true);

        brand.setLetterSpacing(0.2f);
        root.addView(brand);

        root.addView(text(
                "WH-CH500", 34, Color.WHITE, true));

        TextView sub = text(
                "PERSONAL AUDIO CONTROL CENTER",
                11, MUTED, false);

        sub.setLetterSpacing(0.1f);
        root.addView(sub);

        space(root, 22);
    }

    private void buildStatusCard() {

        LinearLayout card = card();

        LinearLayout row = new LinearLayout(this);

        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);

        connectionText = text(
                "Checking Bluetooth...", 16, Color.WHITE, true);

        batteryHint = text(
                "Headphone battery", 12, MUTED, false);

        left.addView(connectionText);
        left.addView(batteryHint);

        batteryText = text(
                "--", 30, Color.WHITE, true);

        batteryText.setGravity(Gravity.END);

        row.addView(left, params(0, -2));

        ((LinearLayout.LayoutParams)
                left.getLayoutParams()).weight = 1f;

        row.addView(batteryText, params(-2, -2));

        card.addView(row);

        space(card, 14);

        batteryTrack = new LinearLayout(this);

        batteryTrack.setOrientation(LinearLayout.HORIZONTAL);
        batteryTrack.setBackground(rounded(0xFF2A3A50, 6));

        batteryFill = new View(this);
        batteryFill.setBackground(
                gradient(ACCENT, ACCENT2, 6));

        batteryRest = new View(this);

        LinearLayout.LayoutParams fillParams =
                params(0, -1);

        fillParams.weight = 0f;

        LinearLayout.LayoutParams restParams =
                params(0, -1);

        restParams.weight = 100f;

        batteryTrack.addView(batteryFill, fillParams);
        batteryTrack.addView(batteryRest, restParams);

        card.addView(
                batteryTrack, params(-1, dp(8)));
    }

    private void buildNowPlaying() {

        section("NOW PLAYING");

        LinearLayout card = card();

        LinearLayout top = new LinearLayout(this);

        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        albumArt = new ImageView(this);

        albumArt.setScaleType(ImageView.ScaleType.CENTER_CROP);

        // Arctic Cyber fallback artwork background.
        albumArt.setBackground(
                gradient(0xFF087BFF, 0xFF172D49, 18));

        albumArt.setClipToOutline(true);

        albumArt.setOutlineProvider(
                new ViewOutlineProvider() {
            @Override
            public void getOutline(
                    View view, Outline outline) {

                outline.setRoundRect(
                        0,
                        0,
                        view.getWidth(),
                        view.getHeight(),
                        dp(18));
            }
        });

        top.addView(
                albumArt, params(dp(92), dp(92)));

        LinearLayout info = new LinearLayout(this);

        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(16), 0, 0, 0);

        musicApp = text(
                "Music app: Not detected",
                11, ACCENT2, true);

        musicTitle = text(
                "Nothing playing",
                19, Color.WHITE, true);

        musicTitle.setMaxLines(2);
        musicTitle.setEllipsize(
                TextUtils.TruncateAt.END);

        musicArtist = text(
                "Play music on your phone",
                14, MUTED, false);

        musicArtist.setMaxLines(1);
        musicArtist.setEllipsize(
                TextUtils.TruncateAt.END);

        musicStatus = text(
                "NOT PLAYING",
                11, MUTED, true);

        info.addView(musicApp);

        space(info, 4);
        info.addView(musicTitle);

        space(info, 2);
        info.addView(musicArtist);

        space(info, 6);
        info.addView(musicStatus);

        LinearLayout.LayoutParams infoParams =
                params(0, -2);

        infoParams.weight = 1f;

        top.addView(info, infoParams);
        card.addView(top);

        space(card, 16);

        waveView = new WaveView(this);

        card.addView(
                waveView, params(-1, dp(64)));

        space(card, 14);

        LinearLayout controls = new LinearLayout(this);

        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER);

        TextView previous = circleButton(
                "|◀", 52, false);

        playButton = circleButton(
                "▶", 68, true);

        TextView next = circleButton(
                "▶|", 52, false);

        LinearLayout.LayoutParams side =
                params(dp(52), dp(52));

        side.leftMargin = dp(14);
        side.rightMargin = dp(14);

        LinearLayout.LayoutParams center =
                params(dp(68), dp(68));

        previous.setOnClickListener(v -> {
            if (hasController()) {
                MusicController.previous();
            }
        });

        playButton.setOnClickListener(v -> {
            if (hasController()) {
                MusicController.playPause();
            }
        });

        next.setOnClickListener(v -> {
            if (hasController()) {
                MusicController.next();
            }
        });

        controls.addView(previous, side);
        controls.addView(playButton, center);
        controls.addView(
                next, new LinearLayout.LayoutParams(side));

        card.addView(controls);

        space(card, 16);

        Button enable = pill(
                "ENABLE MUSIC DETECTION", false);

        enable.setOnClickListener(
                v -> openNotificationSettings());

        card.addView(
                enable, params(-1, dp(46)));
    }

    // ------------------------------------------------------------
    // VOLUME BUTTON COMMANDS
    // ------------------------------------------------------------

    private void buildCommands() {

        section("BUTTON COMMANDS");

        LinearLayout card = card();

        TextView intro = text(
                "Run actions with your volume buttons: double press, "
                        + "triple press or long press. Works while your "
                        + "headphones are connected.",
                12, MUTED, false);

        card.addView(intro);

        space(card, 10);

        serviceStatus = text(
                "", 13, Color.WHITE, true);

        card.addView(serviceStatus);

        space(card, 8);

        Button enableService = pill(
                "TURN ON BUTTON SERVICE", true);

        enableService.setOnClickListener(v -> {
            try {
                startActivity(new Intent(
                        Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } catch (Exception e) {
                Toast.makeText(
                        this,
                        "Open Settings > Accessibility",
                        Toast.LENGTH_LONG).show();
            }
        });

        card.addView(
                enableService, params(-1, dp(46)));

        space(card, 12);

        Switch enabledSwitch = new Switch(this);

        enabledSwitch.setText(
                "Enable button commands");

        enabledSwitch.setTextColor(Color.WHITE);

        enabledSwitch.setChecked(
                CommandStore.isEnabled(this));

        enabledSwitch.setOnCheckedChangeListener(
                (b, checked) ->
                        CommandStore.setEnabled(this, checked));

        card.addView(enabledSwitch);

        space(card, 8);

        Switch bluetoothSwitch = new Switch(this);

        bluetoothSwitch.setText(
                "Only when Bluetooth audio is connected");

        bluetoothSwitch.setTextColor(Color.WHITE);

        bluetoothSwitch.setChecked(
                CommandStore.onlyBluetooth(this));

        bluetoothSwitch.setOnCheckedChangeListener(
                (b, checked) ->
                        CommandStore.setOnlyBluetooth(this, checked));

        card.addView(bluetoothSwitch);

        space(card, 16);

        addKeyRules(
                card, "VOLUME UP", CommandStore.KEY_UP);

        space(card, 14);

        addKeyRules(
                card, "VOLUME DOWN", CommandStore.KEY_DOWN);
    }

    private void addKeyRules(
            LinearLayout card, String title, String key) {

        card.addView(text(
                title, 12, ACCENT2, true));

        space(card, 6);

        addRuleRow(card, key, 1, "Single press");
        addRuleRow(card, key, 2, "Double press");
        addRuleRow(card, key, 3, "Triple press");
        addRuleRow(card, key,
                CommandStore.LONG, "Long press");
    }

    private void addRuleRow(
            LinearLayout card,
            String key,
            int gesture,
            String name) {

        LinearLayout row = new LinearLayout(this);

        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView label = text(
                name, 14, Color.WHITE, false);

        row.addView(label, params(0, -2));

        ((LinearLayout.LayoutParams)
                label.getLayoutParams()).weight = 1f;

        final TextView value = text(
                CommandStore.label(
                        CommandStore.get(this, key, gesture)),
                13, Color.WHITE, true);

        value.setPadding(
                dp(14), dp(9), dp(14), dp(9));

        value.setBackground(rounded(CHIP, 16));
        value.setClickable(true);

        value.setOnClickListener(
                v -> showActionPicker(key, gesture, value));

        row.addView(value, params(-2, -2));

        LinearLayout.LayoutParams p =
                params(-1, -2);

        p.bottomMargin = dp(8);

        card.addView(row, p);
    }

    private void showActionPicker(
            final String key,
            final int gesture,
            final TextView value) {

        new AlertDialog.Builder(this)
                .setTitle("Choose action")
                .setItems(
                        CommandStore.LABELS,
                        (dialog, which) -> {

                    CommandStore.set(
                            this,
                            key,
                            gesture,
                            CommandStore.ACTIONS[which]);

                    value.setText(
                            CommandStore.LABELS[which]);
                })
                .show();
    }

    private boolean isServiceEnabled() {

        String enabled = Settings.Secure.getString(
                getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);

        return enabled != null
                && enabled.contains(getPackageName())
                && enabled.contains("VolumeKeyService");
    }

    private void updateServiceStatus() {

        if (serviceStatus == null) return;

        if (isServiceEnabled()) {

            serviceStatus.setText(
                    "● Button service is ON");

            serviceStatus.setTextColor(
                    Color.rgb(100, 230, 140));

        } else {

            serviceStatus.setText(
                    "● Button service is OFF");

            serviceStatus.setTextColor(ACCENT);
        }
    }

    // ------------------------------------------------------------
    // EQUALIZER
    // ------------------------------------------------------------

    private void buildEqualizer() {

        section("SOUND EQUALIZER");

        LinearLayout card = card();

        equalizerStatus = text(
                "Initializing audio effects...",
                12, MUTED, false);

        card.addView(equalizerStatus);

        space(card, 8);

        for (int i = 0; i < EQ_NAMES.length; i++) {
            createEqualizerControl(
                    card, EQ_NAMES[i], i);
        }

        space(card, 10);

        card.addView(text(
                "SOUND PROFILES",
                11, ACCENT2, true));

        space(card, 8);

        HorizontalScrollView scroller =
                new HorizontalScrollView(this);

        scroller.setHorizontalScrollBarEnabled(false);

        LinearLayout chipRow = new LinearLayout(this);

        chipRow.setOrientation(
                LinearLayout.HORIZONTAL);

        for (int i = 0; i < PRESET_NAMES.length; i++) {

            final int preset = i;

            TextView chip = text(
                    PRESET_NAMES[i],
                    13, Color.WHITE, true);

            chip.setPadding(
                    dp(16), dp(10), dp(16), dp(10));

            chip.setBackground(rounded(CHIP, 20));
            chip.setClickable(true);

            chip.setOnClickListener(
                    v -> applyPreset(preset));

            LinearLayout.LayoutParams p =
                    params(-2, -2);

            p.rightMargin = dp(8);

            chipRow.addView(chip, p);

            chips[i] = chip;
        }

        scroller.addView(chipRow);
        card.addView(scroller);
    }

    private void createEqualizerControl(
            LinearLayout card,
            final String name,
            final int controlIndex) {

        LinearLayout item = new LinearLayout(this);

        item.setOrientation(
                LinearLayout.VERTICAL);

        item.setPadding(0, dp(6), 0, dp(6));

        final TextView label = text(
                name + "   0 dB",
                14, Color.WHITE, false);

        eqLabels[controlIndex] = label;

        SeekBar seek = new SeekBar(this);

        seek.setMax(3000);
        seek.setProgress(1500);

        seek.setProgressTintList(
                ColorStateList.valueOf(ACCENT));

        seek.setThumbTintList(
                ColorStateList.valueOf(ACCENT2));

        seek.setProgressBackgroundTintList(
                ColorStateList.valueOf(0xFF3A526B));

        seeks[controlIndex] = seek;

        seek.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onProgressChanged(
                    SeekBar bar,
                    int progress,
                    boolean fromUser) {

                if (!fromUser
                        || equalizer == null
                        || bandCount == 0) {
                    return;
                }

                try {
                    short band =
                            getMappedBand(controlIndex);

                    short level = (short) (
                            minLevel +
                            (progress *
                            (maxLevel - minLevel) / 3000));

                    equalizer.setBandLevel(band, level);

                    label.setText(name + "   " +
                            String.format(
                                    Locale.US,
                                    "%.1f dB",
                                    level / 100f));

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

        card.addView(item);
    }

    private void buildFooter() {

        TextView note = text(
                "Equalizer depends on Android audio-effect support. "
                        + "Battery percentage only appears if your "
                        + "headphones report it to the phone.",
                11, MUTED, false);

        root.addView(note);
    }

    // ------------------------------------------------------------
    // MUSIC CONTROLS
    // ------------------------------------------------------------

    private boolean hasController() {

        if (MusicController.getController() == null) {

            Toast.makeText(
                    this,
                    "Turn on music detection and play a song first",
                    Toast.LENGTH_SHORT).show();

            return false;
        }

        return true;
    }

    private void updateMusicDisplay() {

        if (musicTitle == null) return;

        SharedPreferences data =
                getSharedPreferences(
                        "music_data", MODE_PRIVATE);

        String title = data.getString(
                "title", "Nothing playing");

        String artist = data.getString(
                "artist", "Play music on your phone");

        String app = data.getString(
                "app", "Not detected");

        boolean playing = data.getBoolean(
                "playing", false);

        musicTitle.setText(title);
        musicArtist.setText(artist);

        musicApp.setText(
                "Music app: " +
                        (app.isEmpty() ? "Not detected" : app));

        Bitmap art =
                MusicNotificationListener.albumArt;

        albumArt.setImageBitmap(art);

        waveView.setPlaying(playing);

        if (playing) {

            musicStatus.setText("● PLAYING");

            musicStatus.setTextColor(
                    Color.rgb(100, 230, 140));

            playButton.setText("Ⅱ");

        } else {

            musicStatus.setText(
                    "● PAUSED / STOPPED");

            musicStatus.setTextColor(MUTED);

            playButton.setText("▶");
        }
    }

    private void openNotificationSettings() {

        try {

            startActivity(new Intent(
                    Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Open Android Settings and find Notification Access",
                    Toast.LENGTH_LONG).show();
        }
    }

    // ------------------------------------------------------------
    // HEADPHONE BATTERY
    // ------------------------------------------------------------

    private void updateBatteryDisplay() {

        if (batteryText == null) return;

        int level = BatteryHelper.get(this);

        if (level < 0) {

            batteryText.setText("--");

            batteryHint.setText(
                    "Battery not reported by headphones");

            setBatteryBar(0);

        } else {

            batteryText.setText(level + "%");

            batteryHint.setText(
                    "Headphone battery");

            setBatteryBar(level);
        }
    }

    private void setBatteryBar(int percent) {

        LinearLayout.LayoutParams fill =
                (LinearLayout.LayoutParams)
                        batteryFill.getLayoutParams();

        LinearLayout.LayoutParams rest =
                (LinearLayout.LayoutParams)
                        batteryRest.getLayoutParams();

        fill.weight = percent;
        rest.weight = 100 - percent;

        batteryFill.setLayoutParams(fill);
        batteryRest.setLayoutParams(rest);
    }

    // ------------------------------------------------------------
    // EQUALIZER FUNCTIONS
    // ------------------------------------------------------------

    private short getMappedBand(int index) {

        if (bandCount <= 1) return 0;

        int mapped = Math.round(
                index * (bandCount - 1) / 4f);

        return (short) mapped;
    }

    private void initializeEqualizer() {

        try {

            equalizer = new Equalizer(0, 0);
            equalizer.setEnabled(true);

            bandCount = equalizer.getNumberOfBands();

            short[] range =
                    equalizer.getBandLevelRange();

            minLevel = range[0];
            maxLevel = range[1];

            equalizerStatus.setText(
                    "Equalizer ready: " +
                            bandCount +
                            " available bands");

        } catch (Exception e) {

            equalizer = null;

            equalizerStatus.setText(
                    "Equalizer unavailable on this device");
        }
    }

    private void applyPreset(int preset) {

        if (equalizer == null || bandCount == 0) {

            Toast.makeText(
                    this,
                    "Equalizer unavailable",
                    Toast.LENGTH_SHORT).show();

            return;
        }

        try {

            for (short i = 0; i < bandCount; i++) {

                int profileIndex = Math.round(
                        i * 4f /
                                Math.max(1, bandCount - 1));

                int value =
                        PROFILES[preset][profileIndex];

                value = Math.max(
                        minLevel,
                        Math.min(maxLevel, value));

                equalizer.setBandLevel(
                        i, (short) value);
            }

            // Update sliders to match the selected profile.
            for (int c = 0; c < 5; c++) {

                int value = PROFILES[preset][c];

                value = Math.max(
                        minLevel,
                        Math.min(maxLevel, value));

                int range = Math.max(
                        1, maxLevel - minLevel);

                seeks[c].setProgress(
                        (value - minLevel) * 3000 / range);

                eqLabels[c].setText(
                        EQ_NAMES[c] + "   " +
                                String.format(
                                        Locale.US,
                                        "%.1f dB",
                                        value / 100f));
            }

            for (int i = 0; i < chips.length; i++) {

                chips[i].setBackground(
                        i == preset
                                ? gradient(
                                        ACCENT, ACCENT2, 20)
                                : rounded(CHIP, 20));
            }

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Could not apply profile",
                    Toast.LENGTH_SHORT).show();
        }
    }

    // ------------------------------------------------------------
    // BLUETOOTH
    // ------------------------------------------------------------

    private void checkBluetoothPermission() {

        if (Build.VERSION.SDK_INT >= 31
                && checkSelfPermission(
                        Manifest.permission.BLUETOOTH_CONNECT)
                        != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                    new String[]{
                            Manifest.permission.BLUETOOTH_CONNECT
                    },
                    100);
        }
    }

    private void updateConnection() {

        if (connectionText == null) return;

        if (bluetoothAdapter == null) {

            connectionText.setText(
                    "Bluetooth unavailable");

            return;
        }

        if (Build.VERSION.SDK_INT >= 31
                && checkSelfPermission(
                        Manifest.permission.BLUETOOTH_CONNECT)
                        != PackageManager.PERMISSION_GRANTED) {

            connectionText.setText(
                    "Bluetooth permission required");

            return;
        }

        try {

            int state =
                    bluetoothAdapter.getProfileConnectionState(
                            BluetoothProfile.A2DP);

            connectionText.setText(
                    state == BluetoothProfile.STATE_CONNECTED
                            ? "Bluetooth audio connected"
                            : "Bluetooth audio not connected");

        } catch (SecurityException e) {

            connectionText.setText(
                    "Bluetooth permission required");
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults) {

        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults);

        if (requestCode == 100) {

            updateConnection();
            BatteryHelper.refresh(this);
        }
    }
}
