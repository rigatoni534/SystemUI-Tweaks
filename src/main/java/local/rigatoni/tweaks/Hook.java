package local.rigatoni.tweaks;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class Hook implements IXposedHookLoadPackage {
    private boolean started;
    private boolean attachHooked;
    private boolean settingsHooked;

    interface Task {
        void run() throws Throwable;
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam loadPackageParam) throws Throwable {
        if ("com.android.systemui".equals(loadPackageParam.packageName)) {
            synchronized (this) {
                if (!attachHooked) {
                    XposedHelpers.findAndHookMethod(Application.class, "attach", Context.class, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            Context context = (Context) param.args[0];
                            if (context == null || !"com.android.systemui".equals(context.getPackageName())) {
                                return;
                            }
                            try {
                                Hook.this.start(context, context.getClassLoader());
                            } catch (Throwable th) {
                                XposedBridge.log(th);
                            }
                        }
                    });
                    attachHooked = true;
                }
            }
        } else if ("com.android.settings".equals(loadPackageParam.packageName)) {
            synchronized (this) {
                if (settingsHooked) {
                    return;
                }
                settingsHooked = true;
            }
            try {
                SettingsApp.hook(loadPackageParam.classLoader);
            } catch (Throwable th) {
                XposedBridge.log(th);
            }
            try {
                SettingsExtras.hook(loadPackageParam.classLoader);
            } catch (Throwable th) {
                XposedBridge.log(th);
            }
            try {
                LarpSettings.hook(loadPackageParam.classLoader);
            } catch (Throwable th) {
                XposedBridge.log(th);
            }
        }
    }

    private synchronized void start(final Context context, final ClassLoader classLoader) {
        if (this.started || !"com.android.systemui".equals(Application.getProcessName())) {
            return;
        }
        this.started = true;
        final SharedPreferences prefs = context.createDeviceProtectedStorageContext().getSharedPreferences(Config.PREFS, 0);
        final float iconScale = Config.number(prefs, "scale") / 100.0f;
        if (Config.on(prefs, "pill")) {
            attempt(new Task() {
                @Override
                public void run() {
                    Battery.aura = Config.on(prefs, "aura");
                    Aura.colors = Config.AURAS[Config.choice(prefs, "auraStyle")];
                    PillDrawable.chargeColor = Config.CHARGE_COLORS[Config.choice(prefs, "chargeColor")];
                    Battery.hook(classLoader, iconScale, Config.on(prefs, "number"));
                }
            });
        }
        if (Config.on(prefs, "icons")) {
            attempt(new Task() {
                @Override
                public void run() {
                    StatusIcons.hook(context, classLoader);
                }
            });
        }
        if (Config.on(prefs, "font")) {
            attempt(new Task() {
                @Override
                public void run() throws Throwable {
                    Fonts.load(context);
                    Fonts.hook(classLoader);
                }
            });
        }
        attempt(new Task() {
            @Override
            public void run() {
                Larp.hook(context, classLoader, Config.on(prefs, "icons"));
            }
        });
        attempt(new Task() {
            @Override
            public void run() {
                LarpTiles.customName = Config.text(prefs, "carrierName");
                LarpTiles.hook(context, classLoader);
            }
        });
        attempt(new Task() {
            @Override
            public void run() {
                Extras.hook(context, classLoader, prefs);
            }
        });
        if (Config.on(prefs, "powerTorch")) {
            attempt(new Task() {
                @Override
                public void run() {
                    Torch.hook(context, classLoader);
                }
            });
        }
        if (Config.on(prefs, "rightPullQs")) {
            attempt(new Task() {
                @Override
                public void run() {
                    Shade.hook(classLoader);
                }
            });
        }
        attempt(new Task() {
            @Override
            public void run() {
                LockScreen.hook(classLoader, prefs);
            }
        });
        attempt(new Task() {
            @Override
            public void run() {
                QuickSettings.hook(classLoader, prefs);
            }
        });
        attempt(new Task() {
            @Override
            public void run() {
                Animations.hook(classLoader, prefs);
            }
        });
        attempt(new Task() {
            @Override
            public void run() {
                Navigation.hook(classLoader, prefs);
            }
        });
        context.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(final Context ctx, final Intent intent) {
                if (isOrderedBroadcast()) {
                    setResultCode(1);
                }
                if (intent.getBooleanExtra("ping", false)) {
                    return;
                }
                attempt(new Task() {
                    @Override
                    public void run() {
                        if (intent.getBooleanExtra("restart", false)) {
                            Hook.restart(500L);
                            return;
                        }
                        if (intent.getBooleanExtra("stock", false)) {
                            SystemSettings.restoreStock(ctx, prefs);
                        } else {
                            Config.save(intent, prefs);
                            SystemSettings.apply(ctx, prefs);
                        }
                        Hook.restart(1500L);
                    }
                });
            }
        }, new IntentFilter(Config.ACTION), Config.PERMISSION, null);
        if (!prefs.getBoolean("stock", false)) {
            attempt(new Task() {
                @Override
                public void run() {
                    Hook.afterStart(context, prefs);
                }
            });
        }
        attempt(new Task() {
            @Override
            public void run() {
                SystemSettings.applyTweaks(context, prefs);
            }
        });
        XposedBridge.log("RigatoniTweaks: started");
    }

    private static void afterStart(Context context, SharedPreferences prefs) {
        boolean stale = SystemSettings.isStale(context, prefs);
        SystemSettings.applySizes(context, prefs, true);
        String key = Config.number(prefs, "gap") + "," + Config.number(prefs, "edge");
        if (stale && !key.equals(prefs.getString("restartedFor", ""))) {
            prefs.edit().putString("restartedFor", key).commit();
            restart(5000L);
        }
    }

    private static void restart(long delay) {
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                Process.killProcess(Process.myPid());
            }
        }, delay);
    }

    private static void attempt(Task task) {
        try {
            task.run();
        } catch (Throwable th) {
            XposedBridge.log(th);
        }
    }
}
