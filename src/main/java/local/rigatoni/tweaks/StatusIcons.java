package local.rigatoni.tweaks;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewParent;
import android.widget.ImageView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.ArrayList;
import java.util.Locale;
import java.util.WeakHashMap;

/* loaded from: classes.dex */
final class StatusIcons {
    private static final WeakHashMap<Object, IconDrawable> SIGNALS = new WeakHashMap<>();
    /** The cellular generation ("5G", "LTE", ...), keyed by whichever view One UI groups the mobile icon under (its mobile_group ancestor in the status bar, or the view Quick Settings passes to getShadowDrawable). */
    private static final WeakHashMap<View, String> GENERATION = new WeakHashMap<>();
    /** The combined bars-then-generation drawable (from Larp's mobile icon), one per mobile_signal view. */
    private static final WeakHashMap<ImageView, LarpDrawable> COMBINED = new WeakHashMap<>();
    /** Same, but for Quick Settings' icons, which One UI binds through getShadowDrawable(group, resId) instead of a persistent ImageView. */
    private static final WeakHashMap<View, LarpDrawable> QS_SIGNAL = new WeakHashMap<>();
    private static final WeakHashMap<View, IconDrawable> QS_WIFI = new WeakHashMap<>();
    /** One UI's own generation badge, left fully transparent: the bars already carry the label. Reports
     * a zero intrinsic size (a plain ColorDrawable reports none at all) in case whatever view ends up
     * holding it sizes itself from that, rather than from a fixed layout dimension. */
    private static final Drawable BLANK = new ColorDrawable(0) {
        @Override
        public int getIntrinsicWidth() {
            return 0;
        }

        @Override
        public int getIntrinsicHeight() {
            return 0;
        }
    };
    private static boolean styledLogged;

    StatusIcons() {
    }

    static void hook(final Context context, ClassLoader classLoader) {
        final Resources res = context.getResources();
        final int wifiSignal = res.getIdentifier("wifi_signal", "id", "com.android.systemui");
        final int mobileSignal = res.getIdentifier("mobile_signal", "id", "com.android.systemui");
        final int mobileType = res.getIdentifier("mobile_type", "id", "com.android.systemui");
        final int mobileGroup = res.getIdentifier("mobile_group", "id", "com.android.systemui");

        Class<?> oldWifi = HookUtil.find(classLoader, "com.android.systemui.statusbar.StatusBarWifiView");
        if (oldWifi != null) {
            try {
                XposedBridge.hookAllMethods(oldWifi, "applyWifiState", new XC_MethodHook() { // from class: local.rigatoni.tweaks.StatusIcons.1
                    protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                        try {
                            StatusIcons.wifi(methodHookParam.thisObject);
                        } catch (Throwable th) {
                            XposedBridge.log(th);
                        }
                    }
                });
            } catch (Throwable th) {
                XposedBridge.log(th);
            }
        }
        Class<?> oldMobile = HookUtil.find(classLoader, "com.android.systemui.statusbar.StatusBarMobileView");
        if (oldMobile != null) {
            try {
                XposedBridge.hookAllMethods(oldMobile, "applyMobileState", new XC_MethodHook() { // from class: local.rigatoni.tweaks.StatusIcons.2
                    protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                        try {
                            StatusIcons.mobile(methodHookParam.thisObject);
                        } catch (Throwable th) {
                            XposedBridge.log(th);
                        }
                    }
                });
            } catch (Throwable th) {
                XposedBridge.log(th);
            }
        }

        Class<?> iconView = HookUtil.find(classLoader, "com.android.systemui.statusbar.StatusBarIconView");
        if (iconView != null) {
            try {
                XposedBridge.hookAllMethods(iconView, "getIcon", new XC_MethodHook() { // from class: local.rigatoni.tweaks.StatusIcons.3
                    protected void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
                        try {
                            if (!(param.getResult() instanceof Drawable)) {
                                return;
                            }
                            Context ctx;
                            Object iconArg;
                            if (param.args.length == 3 && param.args[0] instanceof Context) {
                                ctx = (Context) param.args[0];
                                iconArg = param.args[2];
                            } else if (param.args.length == 1 && param.thisObject instanceof View) {
                                ctx = ((View) param.thisObject).getContext();
                                iconArg = param.args[0];
                            } else {
                                return;
                            }
                            Drawable named = StatusIcons.named(ctx, iconArg, (Drawable) param.getResult());
                            if (named != null) {
                                param.setResult(named);
                            }
                        } catch (Throwable th) {
                            XposedBridge.log(th);
                        }
                    }
                });
            } catch (Throwable th) {
                XposedBridge.log(th);
            }
        }

        // One UI 7 binds Wi-Fi, mobile and generation icons as resource icons through IconViewBinder.
        Class<?> iconBinder = HookUtil.find(classLoader, "com.android.systemui.common.ui.binder.IconViewBinder");
        if (iconBinder != null && (wifiSignal != 0 || mobileSignal != 0 || mobileType != 0)) {
            try {
                XposedBridge.hookAllMethods(iconBinder, "bind", new XC_MethodHook() {
                    protected void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
                        try {
                            if (param.args.length < 2 || !(param.args[1] instanceof ImageView)) {
                                return;
                            }
                            ImageView view = (ImageView) param.args[1];
                            int id = view.getId();
                            if (id == 0) {
                                return;
                            }
                            if (id == mobileType) {
                                StatusIcons.generation(view, param.args[0], mobileGroup);
                                return;
                            }
                            int kind;
                            if (id == wifiSignal) {
                                kind = IconDrawable.WIFI;
                            } else if (id == mobileSignal) {
                                kind = IconDrawable.SIGNAL;
                            } else {
                                return;
                            }
                            Object icon = param.args[0];
                            if (icon == null || !icon.getClass().getName().endsWith("$Resource")) {
                                return;
                            }
                            int resId = XposedHelpers.getIntField(icon, "res");
                            if (kind == IconDrawable.SIGNAL) {
                                StatusIcons.signal(view, resId, mobileGroup);
                            } else {
                                StatusIcons.style(view, resId, kind);
                            }
                        } catch (Throwable th) {
                            XposedBridge.log(th);
                        }
                    }
                });
            } catch (Throwable th) {
                XposedBridge.log(th);
            }
        }

        // In Quick Settings and on the keyguard, One UI skins these same icons itself via
        // getShadowDrawable(group, resId) instead of IconViewBinder, so none of the above ever runs there.
        XC_MethodHook shadow = new XC_MethodHook() {
            protected void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
                try {
                    if (param.args.length < 2 || !(param.args[0] instanceof View) || !(param.args[1] instanceof Integer)) {
                        return;
                    }
                    Drawable replacement = StatusIcons.qsDrawable((View) param.args[0], (Integer) param.args[1], (Drawable) param.getResult());
                    if (replacement != null) {
                        param.setResult(replacement);
                    }
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        };
        Class<?> cellular = HookUtil.find(classLoader, "com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.CellularIconViewModel");
        if (cellular != null) {
            try {
                XposedBridge.hookAllMethods(cellular, "getShadowDrawable", shadow);
            } catch (Throwable th) {
                XposedBridge.log(th);
            }
        }
        Class<?> wifiVm = HookUtil.find(classLoader, "com.android.systemui.statusbar.pipeline.wifi.ui.viewmodel.LocationBasedWifiViewModel");
        if (wifiVm != null) {
            try {
                XposedBridge.hookAllMethods(wifiVm, "getShadowDrawable", shadow);
            } catch (Throwable th) {
                XposedBridge.log(th);
            }
        }

        // Neither the status bar nor Quick Settings re-binds the mobile icon just because the active
        // network changed (only a real signal-strength change does that), so without this the cached
        // generation label goes stale the moment Wi-Fi takes over or gives back the primary connection.
        registerConnectivityCallback(context, mobileGroup);
    }

    private static void registerConnectivityCallback(final Context context, final int mobileGroup) {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return;
            final Handler main = new Handler(Looper.getMainLooper());
            cm.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
                private void refresh() {
                    main.post(new Runnable() {
                        public void run() {
                            StatusIcons.refreshGeneration(context, mobileGroup);
                        }
                    });
                }

                @Override
                public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) {
                    refresh();
                }

                @Override
                public void onLost(Network network) {
                    refresh();
                }

                @Override
                public void onAvailable(Network network) {
                    refresh();
                }
            });
        } catch (Throwable th) {
            XposedBridge.log(th);
        }
    }

    /** Re-checks which label (if any) each cached combined icon should carry, now that which network is primary may have changed. */
    private static void refreshGeneration(Context context, int mobileGroup) {
        try {
            boolean primary = isMobilePrimary(context);
            for (ImageView view : new ArrayList<>(COMBINED.keySet())) {
                LarpDrawable drawable = COMBINED.get(view);
                if (drawable == null) continue;
                View group = ancestor(view, mobileGroup);
                String label = (group != null && primary) ? GENERATION.get(group) : null;
                drawable.setLabel(label != null ? label : "");
            }
            for (View group : new ArrayList<>(QS_SIGNAL.keySet())) {
                LarpDrawable drawable = QS_SIGNAL.get(group);
                if (drawable == null) continue;
                String label = primary ? GENERATION.get(group) : null;
                drawable.setLabel(label != null ? label : "");
            }
        } catch (Throwable th) {
            XposedBridge.log(th);
        }
    }

    /** One UI's own "5G"/"LTE" icon: read it as text and remember it for {@link #signal}, but draw nothing — the bars already carry the label, and fighting this view's own visibility just loses a race against One UI's code that un-hides it right after we're called. */
    private static void generation(ImageView view, Object icon, int mobileGroup) {
        String label = "";
        if (icon != null && icon.getClass().getName().endsWith("$Resource")) {
            try {
                int resId = XposedHelpers.getIntField(icon, "res");
                if (resId != 0) label = labelFor(view.getResources().getResourceEntryName(resId));
            } catch (Throwable th) {
                XposedBridge.log(th);
            }
        }
        View group = ancestor(view, mobileGroup);
        if (group != null) {
            GENERATION.put(group, label);
        }
        if (view.getDrawable() != BLANK) {
            view.setImageDrawable(BLANK);
        }
    }

    /** The real signal bars, this time followed by the generation text {@link #generation} stashed for this group — but only while mobile data is actually the connection in use. */
    private static void signal(ImageView view, int resId, int mobileGroup) {
        if (resId == 0) {
            return;
        }
        String name;
        try {
            name = view.getResources().getResourceEntryName(resId);
        } catch (Throwable th) {
            return;
        }
        if (name.isEmpty()) {
            return;
        }
        char last = name.charAt(name.length() - 1);
        if (last < '0' || last > '5') {
            return;
        }
        int strength = Math.min(last - '0', 4);
        boolean warning = name.contains("no_internet");
        // The view's own current height first, like One UI itself sizes against: the stock drawable's
        // intrinsic height can read smaller than that and, once cached, never gets revisited.
        int height = view.getHeight();
        if (height <= 0) {
            Drawable stock = view.getDrawable();
            height = (stock != null) ? stock.getIntrinsicHeight() : 0;
        }
        if (height <= 0) {
            return;
        }
        LarpDrawable drawable = COMBINED.get(view);
        if (drawable == null || drawable.getIntrinsicHeight() != height) {
            drawable = new LarpDrawable(height);
            COMBINED.put(view, drawable);
        }
        View group = ancestor(view, mobileGroup);
        String label = (group != null && isMobilePrimary(view.getContext())) ? GENERATION.get(group) : null;
        drawable.set(label != null ? label : "", strength, warning, false);
        if (view.getDrawable() != drawable) {
            view.setImageDrawable(drawable);
            if (!styledLogged) {
                styledLogged = true;
                XposedBridge.log("RigatoniTweaks: signal icons styled");
            }
        }
    }

    /** Quick Settings' and the keyguard's version of {@link #style}/{@link #signal}/{@link #generation}: there is no view id here, only the resource name, since One UI calls this once per icon with just the group view and a resource id. */
    private static Drawable qsDrawable(View group, int resId, Drawable original) {
        if (resId == 0) {
            return null;
        }
        String name;
        try {
            name = group.getResources().getResourceEntryName(resId);
        } catch (Throwable th) {
            return null;
        }
        if (name.isEmpty()) {
            return null;
        }
        // Match One UI's own sizing exactly (view height first, then the drawable it just built,
        // then a guess): the shadow drawable's own getIntrinsicHeight() is not that view height,
        // so using it directly rendered our icon small and sitting low in its slot.
        int height = group.getHeight() != 0
                ? group.getHeight()
                : (original != null && original.getIntrinsicHeight() > 0)
                        ? original.getIntrinsicHeight()
                        : Math.round(group.getResources().getDisplayMetrics().density * 24.0f);
        char last = name.charAt(name.length() - 1);
        boolean digitSuffixed = last >= '0' && last <= '5';
        boolean warning = name.contains("no_internet");
        if (digitSuffixed && name.contains("wifi")) {
            IconDrawable icon = QS_WIFI.get(group);
            if (icon == null || icon.getIntrinsicHeight() != height) {
                // One UI resizes this icon to the view's current height on every call; stale cached
                // sizes fight that and throw off the row's layout (icons drifting, siblings crowded out).
                icon = new IconDrawable(IconDrawable.WIFI, height, height);
                QS_WIFI.put(group, icon);
            }
            icon.setStrength(Math.min(last - '0', 4), warning || name.contains("show_x"));
            return icon;
        }
        if (digitSuffixed) {
            LarpDrawable drawable = QS_SIGNAL.get(group);
            if (drawable == null || drawable.getIntrinsicHeight() != height) {
                drawable = new LarpDrawable(height);
                QS_SIGNAL.put(group, drawable);
            }
            String label = isMobilePrimary(group.getContext()) ? GENERATION.get(group) : null;
            drawable.set(label != null ? label : "", Math.min(last - '0', 4), warning, false);
            return drawable;
        }
        // A generation badge ("5G"/"LTE"/...): cache the label for the bars above, draw nothing for
        // this one. "group" here is the same shared per-location view the bars call above also gets
        // (not a view specific to this badge), so touching its visibility would hide the bars too,
        // permanently — nothing would ever set it back. BLANK's own zero intrinsic size is the only
        // lever we have on this slot's reserved width, for whatever view actually ends up holding it.
        GENERATION.put(group, labelFor(name));
        return BLANK;
    }

    /** Whether mobile data, rather than Wi-Fi or anything else, is the network actually carrying traffic right now. */
    private static boolean isMobilePrimary(Context context) {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            Network active = cm.getActiveNetwork();
            if (active == null) return true;
            NetworkCapabilities caps = cm.getNetworkCapabilities(active);
            return caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);
        } catch (Throwable th) {
            return true;
        }
    }

    private static View ancestor(View view, int id) {
        if (id == 0) return null;
        ViewParent parent = view.getParent();
        for (int depth = 0; depth < 8 && parent instanceof View; depth++) {
            View v = (View) parent;
            if (v.getId() == id) return v;
            parent = v.getParent();
        }
        return null;
    }

    /** A best effort at the short label One UI's own generation icon would have shown, from its resource name. */
    private static String labelFor(String name) {
        if (name == null) return "";
        String n = name;
        for (String prefix : new String[]{"stat_sys_data_connected_", "stat_sys_data_", "ic_"}) {
            if (n.startsWith(prefix)) {
                n = n.substring(prefix.length());
                break;
            }
        }
        n = n.replaceAll("(_mobiledata|_na|_default|_enlarged|_one_shaped|_available|_connected)+$", "");
        n = n.replaceAll("_(tmo|att|vzw|uscc|kt|chn|ltn|sms|sprint|usc)$", "");
        n = n.replaceAll("(_mobiledata|_na|_default|_enlarged|_one_shaped|_available|_connected)+$", "");
        switch (n) {
            case "5g_uc":
            case "5guc":
                return "5G UC";
            case "5g_plus":
                return "5G+";
            case "5ge":
                return "5GE";
            case "5g":
                return "5G";
            case "4g_lte_plus":
            case "lte_plus":
                return "LTE+";
            case "4g_lte":
            case "lte":
                return "LTE";
            case "4g_plus":
                return "4G+";
            case "4g":
                return "4G";
            case "3g_plus":
                return "3G+";
            case "3g":
                return "3G";
            case "h_plus":
            case "hspap":
                return "H+";
            case "h":
            case "hspa":
                return "H";
            case "1x":
                return "1X";
            case "e":
            case "edge":
                return "E";
            case "g":
            case "gprs":
                return "G";
            default:
                break;
        }
        if (n.isEmpty()) {
            return "";
        }
        return n.toUpperCase(Locale.US).replace('_', ' ').replace("PLUS", "+");
    }

    /** Draws a One UI signal resource with the Android 16 bars, keeping its strength and warning state. */
    private static void style(ImageView view, int resId, int kind) {
        if (resId == 0) {
            return;
        }
        String name;
        try {
            name = view.getResources().getResourceEntryName(resId);
        } catch (Throwable th) {
            return;
        }
        if (name.isEmpty()) {
            return;
        }
        char last = name.charAt(name.length() - 1);
        if (last < '0' || last > '5') {
            return;
        }
        int strength = last - '0';
        if (strength > 4) strength = 4;
        IconDrawable drawable = forView(view, view, kind);
        if (drawable == null) {
            return;
        }
        boolean warning = name.contains("no_internet")
                || (kind == IconDrawable.WIFI && name.contains("show_x"));
        drawable.setStrength(strength, warning);
        if (view.getDrawable() != drawable) {
            view.setImageDrawable(drawable);
            if (!styledLogged) {
                styledLogged = true;
                XposedBridge.log("RigatoniTweaks: signal icons styled");
            }
        }
    }

    private static IconDrawable forView(Object obj, ImageView imageView, int i) {
        IconDrawable iconDrawable = SIGNALS.get(obj);
        if (iconDrawable == null) {
            Drawable drawable = imageView.getDrawable();
            if (drawable == null || drawable.getIntrinsicHeight() <= 0) {
                return null;
            }
            IconDrawable iconDrawable2 = new IconDrawable(i, drawable.getIntrinsicHeight(), drawable.getIntrinsicHeight());
            SIGNALS.put(obj, iconDrawable2);
            return iconDrawable2;
        }
        return iconDrawable;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void wifi(Object obj) {
        if (Larp.owns(obj)) {
            return;
        }
        int intField;
        IconDrawable forView;
        Object objectField = XposedHelpers.getObjectField(obj, "mState");
        ImageView imageView = (ImageView) XposedHelpers.getObjectField(obj, "mWifiIcon");
        if (objectField == null || imageView == null || (intField = XposedHelpers.getIntField(objectField, "resId")) == 0) {
            return;
        }
        String resourceEntryName = imageView.getResources().getResourceEntryName(intField);
        char charAt = resourceEntryName.charAt(resourceEntryName.length() - 1);
        if (!resourceEntryName.contains("wifi") || charAt < '0' || charAt > '4' || (forView = forView(obj, imageView, 0)) == null) {
            return;
        }
        forView.setStrength(charAt - '0', resourceEntryName.contains("no_internet"));
        if (imageView.getDrawable() != forView) {
            imageView.setImageDrawable(forView);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void mobile(Object obj) {
        Object objectField = XposedHelpers.getObjectField(obj, "mState");
        ImageView imageView = (ImageView) XposedHelpers.getObjectField(obj, "mMobile");
        if (objectField == null || imageView == null) {
            return;
        }
        int intField = XposedHelpers.getIntField(objectField, "strengthId");
        int i = intField & 255;
        int i2 = (intField >> 8) & 255;
        IconDrawable forView = forView(obj, imageView, 1);
        if (forView == null) {
            return;
        }
        if (i2 > 1) {
            i = Math.round((i * 4.0f) / (i2 - 1));
        }
        forView.setStrength(i, ((intField >> 16) & 255) == 2);
        if (imageView.getDrawable() != forView) {
            imageView.setImageDrawable(forView);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Drawable named(Context context, Object obj, Drawable drawable) {
        if (context == null || obj == null || drawable == null) {
            return null;
        }
        Icon icon;
        int kindFor;
        try {
            icon = (Icon) XposedHelpers.getObjectField(obj, "icon");
        } catch (Throwable th) {
            return null;
        }
        if (icon == null || icon.getType() != 2) {
            return null;
        }
        String resPackage = icon.getResPackage();
        if (!"android".equals(resPackage) && !"com.android.systemui".equals(resPackage)) {
            return null;
        }
        String entry;
        try {
            Resources resources = "android".equals(resPackage) ? Resources.getSystem() : context.getResources();
            entry = resources.getResourceEntryName(icon.getResId());
        } catch (Throwable th) {
            return null;
        }
        if ((kindFor = kindFor(entry)) < 0) {
            return null;
        }
        int width = drawable.getIntrinsicWidth();
        int height = drawable.getIntrinsicHeight();
        if (width <= 0 || height <= 0) {
            int size = Math.round(24.0f * context.getResources().getDisplayMetrics().density);
            if (width <= 0) width = size;
            if (height <= 0) height = size;
        }
        return new IconDrawable(kindFor, width, height);
    }

    private static int kindFor(String name) {
        if (name.startsWith("stat_sys_data_bluetooth_connected")) {
            return IconDrawable.BLUETOOTH_CONNECTED;
        }
        switch (name) {
            case "stat_sys_data_bluetooth":
            case "stat_sys_tether_bluetooth":
                return IconDrawable.BLUETOOTH;
            case "stat_sys_ringer_vibrate":
                return IconDrawable.VIBRATE;
            case "stat_sys_ringer_silent":
                return IconDrawable.SILENT;
            case "stat_sys_dnd":
                return IconDrawable.DND;
            case "stat_sys_airplane_mode":
                return IconDrawable.AIRPLANE;
            case "stat_sys_alarm":
            case "stat_sys_alarm_dim":
                return IconDrawable.ALARM;
            case "stat_sys_vpn_ic":
            case "stat_sys_branded_vpn":
            case "stat_sys_no_internet_vpn_ic":
            case "stat_sys_no_internet_branded_vpn":
                return IconDrawable.VPN;
            case "stat_sys_hotspot":
                return IconDrawable.HOTSPOT;
            case "stat_sys_headset":
                return IconDrawable.HEADSET;
            case "stat_sys_headset_mic":
                return IconDrawable.HEADSET_MIC;
            default:
                return -1;
        }
    }
}
