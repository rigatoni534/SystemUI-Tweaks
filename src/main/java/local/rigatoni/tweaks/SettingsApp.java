package local.rigatoni.tweaks;

import android.content.Context;
import android.provider.Settings;
import android.view.View;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.WeakHashMap;

final class SettingsApp {
    private static final WeakHashMap<View, Integer> ORIGINAL_VISIBILITY = new WeakHashMap<>();

    private SettingsApp() {
    }

    static void hook(ClassLoader classLoader) {
        XC_MethodHook update = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    updateSuggestions(param.thisObject);
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        };
        String activity = "com.android.settings.homepage.SettingsHomepageActivity";
        boolean attached = false;
        attached |= HookUtil.attach(classLoader, activity, "onCreate", update);
        attached |= HookUtil.attach(classLoader, activity, "onStart", update);
        attached |= HookUtil.attach(classLoader, activity, "onResume", update);
        attached |= HookUtil.attach(classLoader, activity, "showHomepageWithSuggestion", update);
        XposedBridge.log(attached ? "RigatoniTweaks: settings hooks ready" : "RigatoniTweaks: settings hooks NOT attached");
    }

    private static void updateSuggestions(Object activity) {
        if (!(activity instanceof Context)) {
            return;
        }
        boolean hide = Settings.System.getInt(((Context) activity).getContentResolver(), Config.SETTING_HIDE_SUGGESTIONS, 0) != 0;
        String[] fields = {"mSuggestionView", "mTwoPaneSuggestionView"};
        for (String field : fields) {
            try {
                Object value = XposedHelpers.getObjectField(activity, field);
                if (!(value instanceof View)) {
                    continue;
                }
                View view = (View) value;
                synchronized (ORIGINAL_VISIBILITY) {
                    if (hide) {
                        if (!ORIGINAL_VISIBILITY.containsKey(view)) {
                            ORIGINAL_VISIBILITY.put(view, Integer.valueOf(view.getVisibility()));
                        }
                        if (view.getVisibility() != View.GONE) {
                            view.setVisibility(View.GONE);
                        }
                    } else {
                        Integer original = ORIGINAL_VISIBILITY.remove(view);
                        if (original != null && view.getVisibility() != original.intValue()) {
                            view.setVisibility(original.intValue());
                        }
                    }
                }
            } catch (Throwable th) {
                // Field is absent on some two-pane layouts.
            }
        }
    }
}
