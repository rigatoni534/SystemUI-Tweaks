package local.rigatoni.tweaks;

import android.app.Activity;
import android.app.Application;
import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.net.ConnectivityManager;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The Settings app side of Larp Data. While mobile data is on, Settings is told that Wi-Fi is off,
 * and the Network page says mobile data instead of naming the network.
 */
final class LarpSettings {
    private static String carrier() {
        String name = Settings.System.getString(context.getContentResolver(), Config.SETTING_CARRIER);
        return name == null || name.isEmpty() ? Config.DEFAULT_CARRIER : name;
    }
    private static final Set<Activity> ACTIVITIES = Collections.newSetFromMap(new WeakHashMap<Activity, Boolean>());
    // Set while this class reads the real Wi-Fi state, so its own hooks let the call through.
    private static final ThreadLocal<Boolean> REAL = new ThreadLocal<>();

    private static Context context;
    private static volatile boolean active;
    private static volatile String label = "";
    private static volatile long checkedAt;

    private LarpSettings() {
    }

    static void hook(ClassLoader loader) {
        XposedBridge.hookAllMethods(Application.class, "onCreate", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (context == null) start((Application) param.thisObject);
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        });

        fake("getWifiState", WifiManager.WIFI_STATE_DISABLED);
        fake("isWifiEnabled", false);
        fake("getCurrentNetwork", null);
        fake("getScanResults", null);
        fake("getConnectionInfo", null);
        // About phone reads the IP address from here.
        XposedBridge.hookAllMethods(ConnectivityManager.class, "getLinkProperties", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (REAL.get() == null && active()) param.setResult(null);
            }
        });
        XposedBridge.hookAllMethods(WifiManager.class, "setWifiEnabled", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    if (!Boolean.TRUE.equals(param.args[0]) || !active()) return;
                    // Wi-Fi only looks off. Turning it "on" means: same connection, no larp.
                    Settings.Global.putInt(context.getContentResolver(), Larp.ON, 0);
                    checkedAt = 0;
                    param.setResult(true);
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        });

        XC_MethodHook internet = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (!active()) return;
                    Object preference = XposedHelpers.getObjectField(param.thisObject, "mPreference");
                    if (preference != null) {
                        XposedHelpers.callMethod(preference, "setSummary", (CharSequence) (carrier() + " \u00b7 " + label));
                    }
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        };
        String controller = "com.android.settings.network.InternetPreferenceController";
        for (String method : new String[] {"updateState", "onSummaryChanged", "updateCellularSummary", "displayPreference"}) {
            HookUtil.attach(loader, controller, method, internet);
        }
        HookUtil.attach(loader, "com.android.settings.network.NetworkProviderCallsSmsController", "getSummary",
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (active()) param.setResult(carrier());
                    }
                });
    }

    private static void fake(final String method, final Object value) {
        XposedBridge.hookAllMethods(WifiManager.class, method, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    if (REAL.get() != null || !active()) return;
                    if (method.equals("getScanResults")) param.setResult(new ArrayList<>());
                    else if (method.equals("getConnectionInfo")) param.setResult(XposedHelpers.newInstance(WifiInfo.class));
                    else param.setResult(value);
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        });
    }

    private static boolean active() {
        Context c = context;
        if (c == null) return false;
        long now = SystemClock.uptimeMillis();
        if (checkedAt != 0 && now - checkedAt < 500) return active;
        boolean result = false;
        REAL.set(true);
        try {
            ContentResolver resolver = c.getContentResolver();
            if (Settings.Global.getInt(resolver, Larp.ON, 0) == 1 && Settings.Global.getInt(resolver, Larp.BOTH, 0) != 1) {
                WifiManager wifi = c.getSystemService(WifiManager.class);
                WifiInfo info = wifi == null ? null : wifi.getConnectionInfo();
                String ssid = info == null ? null : info.getSSID();
                result = ssid != null && ssid.equals("\"" + Settings.Global.getString(resolver, Larp.SSID) + "\"");
            }
            String text = Settings.Global.getString(resolver, Larp.LABEL);
            label = text == null ? "5G" : text;
        } catch (Throwable t) {
            XposedBridge.log(t);
        } finally {
            REAL.remove();
        }
        active = result;
        checkedAt = now;
        return result;
    }

    private static void start(Application app) {
        context = app;
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            public void onActivityCreated(Activity a, android.os.Bundle b) {
                ACTIVITIES.add(a);
            }
            public void onActivityDestroyed(Activity a) {
                ACTIVITIES.remove(a);
            }
            public void onActivityStarted(Activity a) {}
            public void onActivityResumed(Activity a) {}
            public void onActivityPaused(Activity a) {}
            public void onActivityStopped(Activity a) {}
            public void onActivitySaveInstanceState(Activity a, android.os.Bundle b) {}
        });
        final Handler main = new Handler(Looper.getMainLooper());
        // The screens read Wi-Fi state when they are built, so rebuild them when the larp flips.
        final Runnable rebuild = () -> {
            checkedAt = 0;
            for (Activity a : new ArrayList<>(ACTIVITIES)) a.recreate();
        };
        ContentObserver observer = new ContentObserver(main) {
            @Override
            public void onChange(boolean selfChange) {
                main.removeCallbacks(rebuild);
                main.postDelayed(rebuild, 400);
            }
        };
        ContentResolver resolver = app.getContentResolver();
        for (String key : new String[] {Larp.ON, Larp.LABEL, Larp.BOTH}) {
            resolver.registerContentObserver(Settings.Global.getUriFor(key), false, observer);
        }
    }
}
