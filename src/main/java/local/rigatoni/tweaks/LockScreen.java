package local.rigatoni.tweaks;

import android.content.SharedPreferences;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.WeakHashMap;

final class LockScreen {
    private static final WeakHashMap<TextView, Float> CLOCK_BASE = new WeakHashMap<>();

    private LockScreen() {
    }

    static void hook(ClassLoader classLoader, SharedPreferences prefs) {
        if (Config.on(prefs, "hideLockIcon")) {
            hookHideIcon(classLoader);
        }
        if (Config.on(prefs, "hideShortcuts")) {
            hookHideShortcuts(classLoader);
        }
        if (Config.on(prefs, "hideKeyguardStatusBar")) {
            hookHideStatusBar(classLoader);
        }
        if (Config.on(prefs, "hideSmartspace")) {
            hookHideSmartspace(classLoader);
        }
        int clockSize = Config.number(prefs, "keyguardClockSize");
        if (clockSize != 100) {
            hookClockSize(classLoader, clockSize / 100.0f);
        }
    }

    private static void hookHideIcon(ClassLoader classLoader) {
        XC_MethodHook hide = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    hideLockIconChildren(param.thisObject);
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        };
        HookUtil.attach(classLoader, "com.android.keyguard.LockIconView", "onFinishInflate", hide);
        HookUtil.attach(classLoader, "com.android.keyguard.LockIconView", "updateIcon", hide);
        HookUtil.attach(classLoader, "com.android.keyguard.LockIconView", "setImageDrawable", hide);
        HookUtil.attach(classLoader, "com.android.keyguard.LockIconView", "updateColorAndBackgroundVisibility", hide);
    }

    private static void hideLockIconChildren(Object lockIconView) {
        String[] fields = {"mLockIcon", "mBgView"};
        for (String field : fields) {
            try {
                Object value = XposedHelpers.getObjectField(lockIconView, field);
                if (value instanceof View) {
                    View view = (View) value;
                    if (view.getVisibility() != View.GONE) {
                        view.setVisibility(View.GONE);
                    }
                }
            } catch (Throwable th) {
                // Field can be missing on other SystemUI versions.
            }
        }
        try {
            ((View) lockIconView).setContentDescription(null);
        } catch (Throwable th) {
            // Ignore.
        }
    }

    private static void hookHideShortcuts(ClassLoader classLoader) {
        XC_MethodHook hide = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                hideShortcutViews(param.thisObject);
            }
        };
        HookUtil.attachAll(classLoader, "com.android.systemui.statusbar.phone.KeyguardBottomAreaView",
                new String[]{"onAttachedToWindow", "onFinishInflate", "onStateChanged", "updateLeftAffordance",
                        "updateCameraVisibility", "updateRightAffordanceIcon", "onKeyguardShowingChanged", "updateLeftAffordanceIcon"}, hide);
    }

    private static void hideShortcutViews(Object area) {
        String[] getters = {"getLeftView", "getRightView", "getLeftPreview", "getRightPreview"};
        for (String getter : getters) {
            try {
                Object result = XposedHelpers.callMethod(area, getter, new Object[0]);
                if (result instanceof View) {
                    View view = (View) result;
                    if (view.getVisibility() != View.GONE) {
                        view.setVisibility(View.GONE);
                    }
                }
            } catch (Throwable th) {
                // Previews are optional and can be missing on some devices.
            }
        }
    }

    private static void hookHideStatusBar(ClassLoader classLoader) {
        HookUtil.attachMethod(classLoader, "com.android.systemui.statusbar.phone.KeyguardStatusBarView", "setVisibility", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                param.args[0] = Integer.valueOf(View.GONE);
            }
        });
    }

    private static void hookHideSmartspace(ClassLoader classLoader) {
        XC_MethodHook hide = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    View view = (View) param.thisObject;
                    if (view.getVisibility() != View.GONE) {
                        view.setVisibility(View.GONE);
                    }
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        };
        HookUtil.attach(classLoader, "com.android.keyguard.KeyguardSliceView", "onFinishInflate", hide);
        HookUtil.attach(classLoader, "com.android.keyguard.KeyguardSliceView", "onVisibilityAggregated", hide);
    }

    private static void hookClockSize(ClassLoader classLoader, final float factor) {
        HookUtil.attach(classLoader, "com.android.keyguard.AnimatableClockView", "refreshFormat", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    TextView view = (TextView) param.thisObject;
                    synchronized (CLOCK_BASE) {
                        Float base = CLOCK_BASE.get(view);
                        if (base == null) {
                            base = Float.valueOf(view.getTextSize());
                            CLOCK_BASE.put(view, base);
                        }
                        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, base.floatValue() * factor);
                    }
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        });
    }
}
