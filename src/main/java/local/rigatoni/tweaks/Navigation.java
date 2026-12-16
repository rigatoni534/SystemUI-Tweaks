package local.rigatoni.tweaks;

import android.content.SharedPreferences;
import de.robv.android.xposed.XC_MethodHook;

final class Navigation {
    private Navigation() {
    }

    static void hook(ClassLoader classLoader, SharedPreferences prefs) {
        if (!Config.on(prefs, "hidePill")) {
            return;
        }
        XC_MethodHook skip = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                param.setResult(null);
            }
        };
        HookUtil.attach(classLoader, "com.android.systemui.navigationbar.gestural.NavigationHandle", "onDraw", skip);
        HookUtil.attach(classLoader, "com.android.systemui.navigationbar.gestural.QuickswitchOrientedNavHandle", "onDraw", skip);
    }
}
