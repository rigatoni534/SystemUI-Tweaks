package local.rigatoni.tweaks;

import android.content.SharedPreferences;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

final class Animations {
    private Animations() {
    }

    static void hook(ClassLoader classLoader, SharedPreferences prefs) {
        int speed = Config.number(prefs, "animSpeed");
        if (speed != 100) {
            hookSpeed(classLoader, speed / 100.0f, speed);
        }
    }

    private static void hookSpeed(ClassLoader classLoader, final float factor, int speed) {
        try {
            Class<?> valueAnimator = XposedHelpers.findClass("android.animation.ValueAnimator", classLoader);
            float base = XposedHelpers.getStaticFloatField(valueAnimator, "sDurationScale");
            XposedHelpers.setStaticFloatField(valueAnimator, "sDurationScale", base * factor);
            XposedBridge.log("RigatoniTweaks: animation speed " + speed + "%");
            XposedBridge.hookAllMethods(valueAnimator, "setDurationScale", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (param.args != null && param.args.length == 1 && param.args[0] instanceof Float) {
                            float value = ((Float) param.args[0]).floatValue();
                            param.args[0] = Float.valueOf(value == 0.0f ? 0.0f : value * factor);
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
}
