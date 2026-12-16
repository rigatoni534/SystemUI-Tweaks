package local.rigatoni.tweaks;

import android.app.Activity;
import android.app.Application;
import android.content.ContentResolver;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/** The options added in 2.0 for the Settings app. SystemUI leaves them in Settings.System. */
final class SettingsExtras {
    static void hook(ClassLoader loader) {
        XposedBridge.hookAllMethods(Application.class, "onCreate", new XC_MethodHook() {
            private boolean done;

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (done) return;
                done = true;
                try {
                    Application app = (Application) param.thisObject;
                    // These are read once, so start over when one changes. Android reopens Settings on demand.
                    ContentObserver restart = new ContentObserver(new Handler(Looper.getMainLooper())) {
                        @Override
                        public void onChange(boolean selfChange) {
                            Process.killProcess(Process.myPid());
                        }
                    };
                    for (String key : new String[] {Config.SETTING_FONT, Config.SETTING_HIDE_SEARCH, Config.SETTING_TITLE}) {
                        app.getContentResolver().registerContentObserver(Settings.System.getUriFor(key), false, restart);
                    }
                    if (Settings.System.getInt(app.getContentResolver(), Config.SETTING_FONT, 0) == 1) {
                        ShadeFont.hook(Fonts.read(app), true);
                    }
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        });
        XC_MethodHook homepage = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    Activity activity = (Activity) param.thisObject;
                    ContentResolver resolver = activity.getContentResolver();
                    if (Settings.System.getInt(resolver, Config.SETTING_HIDE_SEARCH, 0) == 1) {
                        for (String name : new String[] {"search_action_bar", "search_action_bar_two_pane", "search_bar"}) {
                            View search = find(activity, name);
                            if (search != null) search.setVisibility(View.GONE);
                        }
                    }
                    String title = Settings.System.getString(resolver, Config.SETTING_TITLE);
                    View view = find(activity, "homepage_title");
                    if (title != null && !title.isEmpty() && view instanceof TextView) ((TextView) view).setText(title);
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        };
        HookUtil.attachAll(loader, "com.android.settings.homepage.SettingsHomepageActivity",
                new String[] {"onCreate", "onStart", "onResume"}, homepage);
    }

    private static View find(Activity activity, String name) {
        int id = activity.getResources().getIdentifier(name, "id", "com.android.settings");
        return id == 0 ? null : activity.findViewById(id);
    }
}
