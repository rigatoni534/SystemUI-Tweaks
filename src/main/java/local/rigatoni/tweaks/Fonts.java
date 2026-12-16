package local.rigatoni.tweaks;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.fonts.Font;
import android.graphics.fonts.FontFamily;
import android.widget.TextView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.zip.ZipFile;

/** Google Sans Flex, the Android 16 status bar font, loaded out of this module's APK. */
final class Fonts {
    /** Both are null until loaded, and stay null if the font is switched off or fails to load. */
    static Typeface text, bold;

    static void load(Context context) throws Exception {
        ShadeFont.hook(read(context), false);
    }

    /** Loads the font out of the module's APK and hands back its bytes. */
    static ByteBuffer read(Context context) throws Exception {
        String apk = context.getPackageManager().getApplicationInfo("local.rigatoni.tweaks",
                PackageManager.MATCH_DIRECT_BOOT_AWARE | PackageManager.MATCH_DIRECT_BOOT_UNAWARE).sourceDir;
        ByteBuffer data;
        try (ZipFile zip = new ZipFile(apk);
                InputStream in = zip.getInputStream(zip.getEntry("assets/GoogleSansFlex.ttf"))) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] chunk = new byte[65536];
            for (int n; (n = in.read(chunk)) > 0;) bytes.write(chunk, 0, n);
            data = ByteBuffer.allocateDirect(bytes.size());
            data.put(bytes.toByteArray());
            data.rewind();
        }
        Typeface medium = variant(data, 500);
        bold = variant(data, 700);
        text = medium;
        return data;
    }

    private static Typeface variant(ByteBuffer data, int weight) throws Exception {
        Font font = new Font.Builder(data).setWeight(weight)
                .setFontVariationSettings("'wght' " + weight + ", 'opsz' 18, 'ROND' 100").build();
        return new Typeface.CustomFallbackBuilder(new FontFamily.Builder(font).build())
                .setSystemFallback("sans-serif").build();
    }

    /** Puts the font on the text in the status bar and the Quick Settings header. */
    static void hook(ClassLoader loader) {
        XC_MethodHook apply = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    set(param.thisObject);
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        };
        String[][] targets = {
                {"com.android.systemui.statusbar.policy.Clock", "onAttachedToWindow", "updateClock"},
                {"com.android.systemui.statusbar.policy.VariableDateView", "onAttachedToWindow", "setText"},
                {"com.android.keyguard.CarrierText", "onAttachedToWindow"},
                {"com.android.systemui.statusbar.policy.QSClock", "onAttachedToWindow", "notifyTimeChanged"},
                {"com.android.systemui.statusbar.policy.QSClockIndicatorView", "onAttachedToWindow", "notifyTimeChanged", "onConfigurationChanged"},
                {"com.android.systemui.statusbar.policy.QSClockHeaderView", "onAttachedToWindow", "notifyTimeChanged", "onConfigurationChanged"},
        };
        for (String[] target : targets) {
            Class<?> type = HookUtil.find(loader, target[0]);
            if (type == null) {
                XposedBridge.log("RigatoniTweaks: no " + target[0]);
                continue;
            }
            for (int i = 1; i < target.length; i++) XposedBridge.hookAllMethods(type, target[i], apply);
        }
        Class<?> meter = HookUtil.find(loader, "com.android.systemui.battery.BatteryMeterView");
        if (meter == null) return;
        XC_MethodHook percent = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    Object view = null;
                    try {
                        view = XposedHelpers.callMethod(param.thisObject, "getBatteryPercentView");
                    } catch (Throwable ignored) {
                    }
                    if (view == null) {
                        try {
                            view = XposedHelpers.getObjectField(param.thisObject, "mBatteryPercentView");
                        } catch (Throwable ignored) {
                        }
                    }
                    set(view);
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        };
        for (String method : new String[] {"updatePercentView", "updatePercentText"}) {
            XposedBridge.hookAllMethods(meter, method, percent);
        }
    }

    private static void set(Object view) {
        if (text == null || !(view instanceof TextView)) return;
        TextView target = (TextView) view;
        if (target.getTypeface() == text) return;
        target.setTypeface(text);
        target.setFontFeatureSettings("tnum");
    }
}
