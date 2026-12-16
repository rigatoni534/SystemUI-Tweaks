package local.rigatoni.tweaks;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.widget.ImageView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.WeakHashMap;

/* loaded from: classes.dex */
final class StatusIcons {
    private static final WeakHashMap<Object, IconDrawable> SIGNALS = new WeakHashMap<>();

    StatusIcons() {
    }

    static void hook(ClassLoader classLoader) {
        XposedBridge.hookAllMethods(XposedHelpers.findClass("com.android.systemui.statusbar.StatusBarWifiView", classLoader), "applyWifiState", new XC_MethodHook() { // from class: local.rigatoni.tweaks.StatusIcons.1
            protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                try {
                    StatusIcons.wifi(methodHookParam.thisObject);
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        });
        XposedBridge.hookAllMethods(XposedHelpers.findClass("com.android.systemui.statusbar.StatusBarMobileView", classLoader), "applyMobileState", new XC_MethodHook() { // from class: local.rigatoni.tweaks.StatusIcons.2
            protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                try {
                    StatusIcons.mobile(methodHookParam.thisObject);
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        });
        XposedBridge.hookAllMethods(XposedHelpers.findClass("com.android.systemui.statusbar.StatusBarIconView", classLoader), "getIcon", new XC_MethodHook() { // from class: local.rigatoni.tweaks.StatusIcons.3
            protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                if (methodHookParam.args.length != 3) {
                    return;
                }
                try {
                    Drawable named = StatusIcons.named((Context) methodHookParam.args[0], methodHookParam.args[2], (Drawable) methodHookParam.getResult());
                    if (named != null) {
                        methodHookParam.setResult(named);
                    }
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        });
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
        Icon icon;
        int kindFor;
        if (drawable == null || (icon = (Icon) XposedHelpers.getObjectField(obj, "icon")) == null || icon.getType() != 2) {
            return null;
        }
        String resPackage = icon.getResPackage();
        if ((!"android".equals(resPackage) && !"com.android.systemui".equals(resPackage)) || (kindFor = kindFor(context.getResources().getResourceEntryName(icon.getResId()))) < 0) {
            return null;
        }
        return new IconDrawable(kindFor, drawable.getIntrinsicWidth(), drawable.getIntrinsicHeight());
    }

    private static int kindFor(String name) {
        if (name.startsWith("stat_sys_data_bluetooth_connected")) {
            return IconDrawable.BLUETOOTH_CONNECTED;
        }
        switch (name) {
            case "stat_sys_data_bluetooth":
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
