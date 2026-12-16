package local.rigatoni.tweaks;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.om.OverlayManager;
import android.provider.Settings;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

final class SystemSettings {
    private static final String OWNER = "com.android.systemui";

    private SystemSettings() {
    }

    static void apply(Context context, SharedPreferences prefs) {
        prefs.edit().putBoolean("stock", false).commit();
        applySizes(context, prefs, true);
        setClockSeconds(context, prefs, Config.on(prefs, "seconds"));
        setHidden(context, prefs, Config.on(prefs, "hideAlarm"), Config.on(prefs, "hideBluetooth"), Config.on(prefs, "hideVpn"), Config.on(prefs, "hideClock"));
        applyTweaks(context, prefs);
    }

    static void restoreStock(Context context, SharedPreferences prefs) {
        applySizes(context, prefs, false);
        setClockSeconds(context, prefs, false);
        setHidden(context, prefs, false, false, false, false);
        prefs.edit().putBoolean("stock", true).putBoolean("pill", false).putBoolean("icons", false).commit();
    }

    static void applyTweaks(Context context, SharedPreferences prefs) {
        put(context, Config.SETTING_HIDE_SUGGESTIONS, Config.on(prefs, "hideSuggestions") ? "1" : "0");
        put(context, Config.SETTING_HIDE_SEARCH, Config.on(prefs, "hideSearch") ? "1" : "0");
        put(context, Config.SETTING_FONT, Config.on(prefs, "settingsFont") ? "1" : "0");
        put(context, Config.SETTING_TITLE, Config.text(prefs, "settingsTitle"));
        put(context, Config.SETTING_CARRIER, Config.text(prefs, "carrierName"));
    }

    private static void put(Context context, String key, String value) {
        try {
            String current = Settings.System.getString(context.getContentResolver(), key);
            if (value.equals(current) || (current == null && (value.isEmpty() || value.equals("0")))) return;
            Settings.System.putString(context.getContentResolver(), key, value);
        } catch (Throwable th) {
            XposedBridge.log(th);
        }
    }

    static boolean isStale(Context context, SharedPreferences prefs) {
        if (!Config.supportsSizeOverlays()) {
            return false;
        }
        try {
            float edge = Config.number(prefs, "edge");
            return differs(context, "status_bar_system_icon_spacing", Config.number(prefs, "gap"))
                    || differs(context, "status_bar_padding_end", edge - Math.min(8.0f, edge));
        } catch (Throwable th) {
            XposedBridge.log(th);
            return false;
        }
    }

    private static boolean differs(Context context, String name, float value) {
        int id = context.getResources().getIdentifier(name, "dimen", OWNER);
        if (id == 0) {
            return false;
        }
        return Math.abs(context.getResources().getDimensionPixelSize(id) - value * context.getResources().getDisplayMetrics().density) > 1.0f;
    }

    static void applySizes(Context context, SharedPreferences prefs, boolean enable) {
        // FabricatedOverlay on Android 15 only accepts dataType 16..31, so it cannot
        // set dimension resources. Skip the whole overlay instead of committing a
        // partial one that could crash SystemUI at boot (RescueParty).
        if (!Config.supportsSizeOverlays()) {
            if (enable) {
                XposedBridge.log("RigatoniTweaks: size overlay skipped on Android 15+");
            }
            return;
        }
        try {
            applySizesLocked(context, prefs, enable);
        } catch (Throwable th) {
            XposedBridge.log(th);
        }
    }

    private static void applySizesLocked(Context context, SharedPreferences prefs, boolean enable) {
        float height = Config.number(prefs, "height");
        float scale = Config.number(prefs, "scale") / 100.0f;
        float padding = Config.number(prefs, "padding");

        Object androidOverlay = builder("rigatoni_android", "android");
        dp(androidOverlay, "android:dimen/status_bar_height_portrait", height);
        dp(androidOverlay, "android:dimen/status_bar_height_default", height);
        dp(androidOverlay, "android:dimen/status_bar_icon_size", 22.0f * scale);
        float systemIcon = 15.0f * scale;
        dp(androidOverlay, "android:dimen/status_bar_system_icon_size", systemIcon);
        dp(androidOverlay, "android:dimen/status_bar_system_icon_intrinsic_size", 17.0f * scale);

        Object systemOverlay = builder("rigatoni_systemui", OWNER);
        dp(systemOverlay, "com.android.systemui:dimen/status_bar_icon_drawing_size", systemIcon);
        dp(systemOverlay, "com.android.systemui:dimen/signal_icon_size", systemIcon);
        float gap = Config.number(prefs, "gap");
        dp(systemOverlay, "com.android.systemui:dimen/status_bar_system_icon_spacing", gap);
        dp(systemOverlay, "com.android.systemui:dimen/signal_cluster_battery_padding", (gap / 2.0f) + 6.0f);
        float edge = Config.number(prefs, "edge");
        float min = Math.min(8.0f, edge);
        dp(systemOverlay, "com.android.systemui:dimen/rounded_corner_content_padding", min);
        dp(systemOverlay, "com.android.systemui:dimen/ongoing_appops_dot_min_padding", 0.0f);
        dp(systemOverlay, "com.android.systemui:dimen/status_bar_padding_start", (padding + 8.0f) - min);
        dp(systemOverlay, "com.android.systemui:dimen/status_bar_padding_end", edge - min);
        dimen(systemOverlay, "com.android.systemui:dimen/status_bar_clock_size", Config.number(prefs, "clock"), 2);
        int headsUpSeconds = Config.number(prefs, "headsUpTime");
        int headsUpMs = headsUpSeconds * 1000;
        integer(systemOverlay, "com.android.systemui:integer/heads_up_notification_decay", headsUpMs);
        integer(systemOverlay, "com.android.systemui:integer/heads_up_notification_minimum_time", Math.min(2000, headsUpMs));
        int notifRadius = Config.number(prefs, "notifRadius");
        if (notifRadius != 28) {
            dp(systemOverlay, "com.android.systemui:dimen/notification_corner_radius", notifRadius);
        }
        int columns = Config.number(prefs, "qsColumns");
        if (columns != 2) {
            integer(systemOverlay, "com.android.systemui:integer/quick_settings_num_columns", columns);
        }

        Object transaction = XposedHelpers.newInstance(XposedHelpers.findClass("android.content.om.OverlayManagerTransaction$Builder", null), new Object[0]);
        Object[] overlays = {androidOverlay, systemOverlay};
        for (int i = 0; i < overlays.length; i++) {
            Object overlay = XposedHelpers.callMethod(overlays[i], "build", new Object[0]);
            XposedHelpers.callMethod(transaction, "registerFabricatedOverlay", new Object[]{overlay});
            XposedHelpers.callMethod(transaction, "setEnabled", new Object[]{
                    XposedHelpers.callMethod(overlay, "getIdentifier", new Object[0]), Boolean.valueOf(enable), 0});
        }
        XposedHelpers.callMethod(context.getSystemService(OverlayManager.class), "commit", new Object[]{
                XposedHelpers.callMethod(transaction, "build", new Object[0])});
    }

    private static Object builder(String name, String targetPackage) {
        return XposedHelpers.newInstance(XposedHelpers.findClass("android.content.om.FabricatedOverlay$Builder", null),
                new Object[]{OWNER, name, targetPackage});
    }

    private static void dp(Object builder, String resource, float value) {
        dimen(builder, resource, value, 1);
    }

    private static void dimen(Object builder, String resource, float value, int unit) {
        int whole = (int) value;
        int encoded = value == ((float) whole) ? (whole << 8) | unit : (Math.round(value * 128.0f) << 8) | 16 | unit;
        XposedHelpers.callMethod(builder, "setResourceValue", new Object[]{resource, 5, Integer.valueOf(encoded)});
    }

    private static void integer(Object builder, String resource, int value) {
        XposedHelpers.callMethod(builder, "setResourceValue", new Object[]{resource, 16, Integer.valueOf(value)});
    }

    private static void setClockSeconds(Context context, SharedPreferences prefs, boolean on) {
        if (on || prefs.getBoolean("touchedSeconds", false)) {
            Settings.Secure.putInt(context.getContentResolver(), "clock_seconds", on ? 1 : 0);
            prefs.edit().putBoolean("touchedSeconds", on).commit();
        }
    }

    private static void setHidden(Context context, SharedPreferences prefs, boolean alarm, boolean bluetooth, boolean vpn, boolean clock) {
        boolean any = alarm || bluetooth || vpn || clock;
        if (!any && !prefs.getBoolean("touchedHidden", false)) {
            return;
        }
        String current = Settings.Secure.getString(context.getContentResolver(), "icon_blacklist");
        LinkedHashSet<String> blacklist = new LinkedHashSet<>();
        if (current != null) {
            blacklist.addAll(Arrays.asList(current.split(",")));
        } else {
            int id = context.getResources().getIdentifier("config_statusBarIconBlackList", "array", OWNER);
            if (id == 0) {
                id = context.getResources().getIdentifier("config_statusBarIconsToExclude", "array", OWNER);
            }
            if (id != 0) {
                blacklist.addAll(Arrays.asList(context.getResources().getStringArray(id)));
            } else {
                // What Android hides when the setting is unset.
                blacklist.addAll(Arrays.asList("rotate", "headset"));
            }
        }
        toggle(blacklist, "alarm_clock", alarm);
        toggle(blacklist, "bluetooth", bluetooth);
        toggle(blacklist, "vpn", vpn);
        toggle(blacklist, "clock", clock);
        blacklist.remove("");
        // With nothing of ours left to hide, hand the setting back to Android.
        Settings.Secure.putString(context.getContentResolver(), "icon_blacklist", any ? String.join(",", blacklist) : null);
        prefs.edit().putBoolean("touchedHidden", any).commit();
    }

    private static void toggle(Set<String> set, String value, boolean on) {
        if (on) {
            set.add(value);
        } else {
            set.remove(value);
        }
    }
}
