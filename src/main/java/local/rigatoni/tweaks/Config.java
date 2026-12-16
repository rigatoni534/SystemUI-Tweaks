package local.rigatoni.tweaks;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

/** Every option the module has. The app edits these and sends them to SystemUI, which keeps its own copy. */
public final class Config {
    public static final String ACTION = "local.rigatoni.tweaks.APPLY";
    public static final String PERMISSION = "local.rigatoni.tweaks.APPLY";
    public static final String PREFS = "rigatoni_tweaks";
    static final String SETTING_HIDE_SUGGESTIONS = "rigatoni_hide_suggestions";
    static final String SETTING_HIDE_SEARCH = "rigatoni_hide_search";
    static final String SETTING_FONT = "rigatoni_settings_font";
    static final String SETTING_TITLE = "rigatoni_settings_title";
    static final String SETTING_CARRIER = "rigatoni_carrier";
    static final String DEFAULT_CARRIER = "WaffleMobile";

    public static final String[] NUMBER_KEYS = {
            "height", "scale", "gap", "clock", "padding", "edge",
            "keyguardClockSize", "tileRadius", "brightnessHeight", "qsColumns", "animSpeed", "headsUpTime",
            "notifRadius", "shadeOpacity"
    };
    /** Minimum, maximum, default. */
    public static final int[][] NUMBER_RANGES = {
            {24, 40, 32}, {100, 150, 125}, {0, 10, 4}, {12, 20, 17}, {0, 24, 10}, {0, 30, 6},
            {70, 150, 100}, {0, 32, 28}, {40, 100, 100}, {2, 5, 2}, {50, 200, 100}, {2, 10, 5},
            {0, 48, 28}, {20, 100, 100}
    };

    public static final String[] SWITCH_KEYS = {
            "pill", "number", "icons", "font", "seconds", "hideAlarm", "hideBluetooth", "hideVpn", "rightPullQs",
            "hideLockIcon", "hideShortcuts", "hideKeyguardStatusBar", "hideSmartspace",
            "hideTileLabels", "hideBrightness", "hideQsDate", "noTileAnim", "hidePill", "hideSuggestions",
            "powerTorch", "aura",
            "hideClock", "clockDate", "hideNotifIcons", "doubleTapSleep", "hideQsFooter",
            "lockClockFont", "settingsFont", "hideSearch"
    };
    public static final boolean[] SWITCH_DEFAULTS = {
            true, true, true, true, false, false, false, false, true,
            false, false, false, false,
            false, false, false, false, false, false,
            true, true,
            false, false, false, false, false,
            false, false, false
    };

    /** Options that are one of a short list. The value is the position in the list, 0 is the default. */
    public static final String[] CHOICE_KEYS = {"auraStyle", "chargeColor", "tileColor", "lockClockColor"};
    public static final String[] TEXT_KEYS = {"carrierName", "lockMessage", "settingsTitle"};

    public static final int[] ACCENTS = {
            0, 0xFFD0BCFF, 0xFFA8C7FA, 0xFFA6E3B0, 0xFFFFB0CD, 0xFFFFC078, 0xFFFFA8A0
    };
    public static final int[] CHARGE_COLORS = {
            0xFF1FC949, 0xFF2979FF, 0xFF8E5BFF, 0xFFF0459B, 0xFFFF8A1F
    };
    public static final int[][] AURAS = {
            {0xFF1FC94A, 0xFF35F2D0, 0xFF5B8CFF, 0xFFB45CFF, 0xFF35F2D0, 0xFF1FC94A},
            {0xFF0B8F31, 0xFF3DFF77, 0xFFC6FF4D, 0xFF3DFF77, 0xFF0B8F31},
            {0xFF5B21D9, 0xFFB45CFF, 0xFFF0A6FF, 0xFFB45CFF, 0xFF5B21D9},
            {0xFFD81B60, 0xFFFF5FA2, 0xFFFFC1DC, 0xFFFF5FA2, 0xFFD81B60},
            {0xFFFF8F00, 0xFFFFC400, 0xFFFFF3A0, 0xFFFFC400, 0xFFFF8F00},
            {0xFF1565C0, 0xFF4FC3F7, 0xFFE1F5FE, 0xFF4FC3F7, 0xFF1565C0},
    };

    private Config() {
    }

    public static int number(SharedPreferences prefs, String key) {
        for (int i = 0; i < NUMBER_KEYS.length; i++) {
            if (NUMBER_KEYS[i].equals(key)) {
                return Math.max(NUMBER_RANGES[i][0], Math.min(NUMBER_RANGES[i][1], prefs.getInt(key, NUMBER_RANGES[i][2])));
            }
        }
        throw new IllegalArgumentException(key);
    }

    public static boolean on(SharedPreferences prefs, String key) {
        for (int i = 0; i < SWITCH_KEYS.length; i++) {
            if (SWITCH_KEYS[i].equals(key)) {
                return prefs.getBoolean(key, SWITCH_DEFAULTS[i]);
            }
        }
        throw new IllegalArgumentException(key);
    }

    public static int choice(SharedPreferences prefs, String key) {
        int size = key.equals("auraStyle") ? AURAS.length : key.equals("chargeColor") ? CHARGE_COLORS.length : ACCENTS.length;
        int value = prefs.getInt(key, 0);
        return value < 0 || value >= size ? 0 : value;
    }

    public static String text(SharedPreferences prefs, String key) {
        return prefs.getString(key, "").trim();
    }

    /** Android 15+ rejects dimension resources in fabricated overlays. */
    public static boolean supportsSizeOverlays() {
        return Build.VERSION.SDK_INT < 35;
    }

    public static void putExtras(Intent intent, SharedPreferences prefs) {
        for (String key : NUMBER_KEYS) intent.putExtra(key, number(prefs, key));
        for (String key : SWITCH_KEYS) intent.putExtra(key, on(prefs, key));
        for (String key : CHOICE_KEYS) intent.putExtra(key, choice(prefs, key));
        for (String key : TEXT_KEYS) intent.putExtra(key, text(prefs, key));
    }

    static void save(Intent intent, SharedPreferences prefs) {
        SharedPreferences.Editor edit = prefs.edit();
        for (String key : NUMBER_KEYS) edit.putInt(key, intent.getIntExtra(key, number(prefs, key)));
        for (String key : SWITCH_KEYS) edit.putBoolean(key, intent.getBooleanExtra(key, on(prefs, key)));
        for (String key : CHOICE_KEYS) edit.putInt(key, intent.getIntExtra(key, choice(prefs, key)));
        for (String key : TEXT_KEYS) {
            String value = intent.getStringExtra(key);
            if (value != null) edit.putString(key, value);
        }
        edit.commit();
    }
}
