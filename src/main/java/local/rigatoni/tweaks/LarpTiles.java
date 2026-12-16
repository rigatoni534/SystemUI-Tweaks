package local.rigatoni.tweaks;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The Quick Settings side of Larp Data: a Mobile data tile that works, an Internet tile that says
 * Wi-Fi is off while mobile data is on, and a carrier name where "Emergency calls only" would be.
 */
final class LarpTiles {
    /** Set in the app. Empty means: WaffleMobile while mobile data is on, stock otherwise. */
    static String customName = "";
    private static final Set<Object> TILES = Collections.newSetFromMap(new WeakHashMap<Object, Boolean>());
    private static final Set<Object> CARRIER_TEXTS = Collections.newSetFromMap(new WeakHashMap<Object, Boolean>());

    private static Context context;
    private static ClassLoader loader;
    private static volatile boolean connecting;
    // Every tap gets a number, so a connection attempt can tell that a later tap replaced it.
    private static int attempt;

    private static Object signalIcon, wifiOffIcon;

    static void hook(Context systemUi, ClassLoader classLoader) {
        context = systemUi;
        loader = classLoader;

        Class<?> cellular = XposedHelpers.findClass("com.android.systemui.qs.tiles.CellularTile", loader);
        XposedBridge.hookAllMethods(cellular, "handleUpdateState", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    remember(param.thisObject);
                    if (configured()) paintCellular(param.args[0]);
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        });
        XC_MethodHook tap = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    if (!configured()) return;
                    param.setResult(null);
                    if (Larp.active || connecting) turnOff();
                    else turnOn();
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        };
        XposedBridge.hookAllMethods(cellular, "handleClick", tap);
        XposedBridge.hookAllMethods(cellular, "handleSecondaryClick", tap);

        Class<?> internet = XposedHelpers.findClass("com.android.systemui.qs.tiles.InternetTile", loader);
        XposedBridge.hookAllMethods(internet, "handleUpdateState", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    remember(param.thisObject);
                    if ((Larp.active || connecting) && !Larp.both) paintWifiOff(param.args[0]);
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        });
        XposedBridge.hookAllMethods(internet, "handleClick", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    if (Larp.both || (!Larp.active && !connecting)) return;
                    // Wi-Fi looks off, so tapping it means "use Wi-Fi": same connection, no larp.
                    param.setResult(null);
                    cancel();
                    Settings.Global.putInt(context.getContentResolver(), Larp.ON, 0);
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        });

        Class<?> carrier = XposedHelpers.findClass("com.android.keyguard.CarrierTextManager", loader);
        XposedBridge.hookAllMethods(carrier, "postToCallback", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    synchronized (CARRIER_TEXTS) {
                        CARRIER_TEXTS.add(param.thisObject);
                    }
                    if ((Larp.active || !customName.isEmpty()) && !XposedHelpers.getBooleanField(param.args[0], "airplaneMode")) {
                        XposedHelpers.setObjectField(param.args[0], "carrierText", customName.isEmpty() ? Config.DEFAULT_CARRIER : customName);
                    }
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        });
    }

    /** Redraws the tiles and the carrier name. Called whenever the larp state may have changed. */
    static void refresh() {
        List<Object> tiles, texts;
        synchronized (TILES) {
            tiles = new ArrayList<>(TILES);
        }
        synchronized (CARRIER_TEXTS) {
            texts = new ArrayList<>(CARRIER_TEXTS);
        }
        for (Object tile : tiles) {
            if (tile != null) XposedHelpers.callMethod(tile, "refreshState");
        }
        for (Object text : texts) {
            if (text != null) XposedHelpers.callMethod(text, "updateCarrierText");
        }
    }

    private static void remember(Object tile) {
        synchronized (TILES) {
            TILES.add(tile);
        }
    }

    private static String ssid() {
        return Settings.Global.getString(context.getContentResolver(), Larp.SSID);
    }

    /** Until a network has been picked in Larp Data, the tiles stay stock. */
    private static boolean configured() {
        String ssid = ssid();
        return ssid != null && !ssid.isEmpty();
    }

    private static void paintCellular(Object state) {
        boolean on = Larp.active || connecting;
        set(state, on ? 2 : 1, on, connecting && !Larp.active ? "Connecting..." : on ? Larp.label : "Off");
        if (signalIcon == null) {
            int size = Math.round(24 * context.getResources().getDisplayMetrics().density);
            signalIcon = XposedHelpers.newInstance(
                    XposedHelpers.findClass("com.android.systemui.qs.tileimpl.QSTileImpl$DrawableIcon", loader),
                    new TileIcon(size));
        }
        XposedHelpers.setObjectField(state, "icon", signalIcon);
        XposedHelpers.setObjectField(state, "iconSupplier", null);
    }

    private static void paintWifiOff(Object state) {
        set(state, 1, false, "Wi-Fi off");
        int id = context.getResources().getIdentifier("ic_qs_wifi_disconnected", "drawable", "com.android.systemui");
        if (id == 0) return;
        if (wifiOffIcon == null) {
            wifiOffIcon = XposedHelpers.callStaticMethod(
                    XposedHelpers.findClass("com.android.systemui.qs.tileimpl.QSTileImpl$ResourceIcon", loader), "get", id);
        }
        XposedHelpers.setObjectField(state, "icon", wifiOffIcon);
        XposedHelpers.setObjectField(state, "iconSupplier", null);
    }

    private static void set(Object state, int tileState, boolean value, String subtitle) {
        XposedHelpers.setIntField(state, "state", tileState);
        XposedHelpers.setBooleanField(state, "value", value);
        XposedHelpers.setObjectField(state, "secondaryLabel", subtitle);
        XposedHelpers.setObjectField(state, "stateDescription", subtitle);
    }

    private static synchronized int cancel() {
        connecting = false;
        return ++attempt;
    }

    private static synchronized boolean current(int number) {
        return number == attempt;
    }

    /** Mobile data off means no internet, so the radio really does go off. */
    private static void turnOff() {
        cancel();
        Settings.Global.putInt(context.getContentResolver(), Larp.ON, 0);
        if (!Larp.both) context.getSystemService(WifiManager.class).setWifiEnabled(false);
        refresh();
    }

    private static void turnOn() {
        final int number = cancel();
        final String target = ssid();
        final ContentResolver resolver = context.getContentResolver();
        connecting = true;
        Settings.Global.putInt(resolver, Larp.ON, 1);
        refresh();
        new Thread(() -> {
            boolean connected = false;
            try {
                WifiManager wifi = context.getSystemService(WifiManager.class);
                wifi.setWifiEnabled(true);
                String quoted = "\"" + target + "\"";
                for (int second = 0; second < 30 && current(number) && !connected; second++) {
                    WifiInfo info = wifi.getConnectionInfo();
                    if (info != null && (Larp.both || quoted.equals(info.getSSID())) && info.getNetworkId() != -1) {
                        connected = true;
                        break;
                    }
                    if (wifi.isWifiEnabled() && second % 8 == 2) {
                        for (WifiConfiguration saved : wifi.getConfiguredNetworks()) {
                            if (quoted.equals(saved.SSID)) {
                                wifi.enableNetwork(saved.networkId, true);
                                break;
                            }
                        }
                    }
                    Thread.sleep(1000);
                }
            } catch (Throwable t) {
                XposedBridge.log(t);
            }
            synchronized (LarpTiles.class) {
                if (number != attempt) return;
                connecting = false;
            }
            if (!connected) {
                Settings.Global.putInt(resolver, Larp.ON, 0);
                new Handler(Looper.getMainLooper()).post(() ->
                        Toast.makeText(context, "No signal from " + target, Toast.LENGTH_SHORT).show());
            }
            new Handler(Looper.getMainLooper()).post(() -> Larp.update(context));
        }).start();
    }

    /** The status bar's signal bars, in a form Quick Settings will accept as a tile icon. */
    private static final class TileIcon extends IconDrawable {
        private final int size;

        TileIcon(int size) {
            super(IconDrawable.SIGNAL, size, size);
            this.size = size;
        }

        @Override
        public Drawable.ConstantState getConstantState() {
            return new Drawable.ConstantState() {
                @Override
                public Drawable newDrawable() {
                    return new TileIcon(size);
                }

                @Override
                public int getChangingConfigurations() {
                    return 0;
                }
            };
        }
    }
}
