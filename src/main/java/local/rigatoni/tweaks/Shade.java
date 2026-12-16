package local.rigatoni.tweaks;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.View;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.Collection;
import java.util.Set;

/* loaded from: classes.dex */
final class Shade {
    private static final float TILE_RADIUS_DP = 28.0f;
    private static GradientDrawable backing;
    private static View behindScrim;
    private static float downX = -1.0f;
    private static View notificationsScrim;
    private static Drawable qsBackground;
    private static volatile boolean qsOnly;
    private static boolean qsPainted;
    private static View qsView;
    private static float radiusPx;

    Shade() {
    }

    static void hook(ClassLoader classLoader) {
        String str;
        attach(classLoader, "com.android.systemui.statusbar.phone.PanelViewController$TouchHandler", "onInterceptTouchEvent", new XC_MethodHook() { // from class: local.rigatoni.tweaks.Shade.1
            protected void beforeHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                if (methodHookParam.args.length == 0 || !(methodHookParam.args[0] instanceof MotionEvent)) {
                    return;
                }
                MotionEvent motionEvent = (MotionEvent) methodHookParam.args[0];
                int actionMasked = motionEvent.getActionMasked();
                if (actionMasked == 0) {
                    Shade.downX = motionEvent.getX();
                } else if (actionMasked == 1 || actionMasked == 3) {
                    Shade.downX = -1.0f;
                }
            }
        });
        XC_MethodHook xC_MethodHook = new XC_MethodHook() { // from class: local.rigatoni.tweaks.Shade.2
            protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                try {
                    Shade.onDragStart(methodHookParam.thisObject);
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        };
        boolean z = attach(classLoader, "com.android.systemui.statusbar.phone.NotificationPanelViewController", "onTrackingStarted", xC_MethodHook) || attach(classLoader, "com.android.systemui.statusbar.phone.PanelViewController", "onTrackingStarted", xC_MethodHook);
        boolean attach = attach(classLoader, "com.android.systemui.scrim.ScrimView", "setViewAlpha", new XC_MethodHook() { // from class: local.rigatoni.tweaks.Shade.3
            protected void beforeHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                if (Shade.qsOnly) {
                    if (methodHookParam.args.length != 1) {
                        return;
                    }
                    if (!((Shade.behindScrim == null || Shade.notificationsScrim == null) ? false : true) || methodHookParam.thisObject == Shade.behindScrim || methodHookParam.thisObject == Shade.notificationsScrim) {
                        methodHookParam.args[0] = Float.valueOf(0.0f);
                    }
                }
            }
        });
        XC_MethodHook xC_MethodHook2 = new XC_MethodHook() { // from class: local.rigatoni.tweaks.Shade.4
            protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                if (Shade.qsOnly) {
                    try {
                        Shade.easeCorners(methodHookParam.thisObject);
                    } catch (Throwable th) {
                        XposedBridge.log(th);
                    }
                }
            }
        };
        boolean z2 = attach(classLoader, "com.android.systemui.statusbar.phone.NotificationPanelViewController", "updateQsExpansion", xC_MethodHook2) || attach(classLoader, "com.android.systemui.statusbar.phone.PanelViewController", "updateQsExpansion", xC_MethodHook2) || attach(classLoader, "com.android.systemui.statusbar.phone.PanelViewController", "setExpandedHeightInternal", xC_MethodHook2);
        XC_MethodHook xC_MethodHook3 = new XC_MethodHook() { // from class: local.rigatoni.tweaks.Shade.5
            protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                Shade.restore(methodHookParam.thisObject);
            }
        };
        boolean z3 = attach(classLoader, "com.android.systemui.statusbar.phone.NotificationPanelViewController", "onClosingFinished", xC_MethodHook3) || attach(classLoader, "com.android.systemui.statusbar.phone.PanelViewController", "onClosingFinished", xC_MethodHook3);
        attach(classLoader, "com.android.systemui.statusbar.phone.PanelViewController", "isFullyCollapsed", new XC_MethodHook() { // from class: local.rigatoni.tweaks.Shade.6
            protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                if (Boolean.TRUE.equals(methodHookParam.getResult())) {
                    Shade.restore(methodHookParam.thisObject);
                }
            }
        });
        if (z && attach && z3 && z2) {
            str = "RigatoniTweaks: right pull opens the shade without notifications";
        } else {
            str = "RigatoniTweaks: ERROR the shade hook did not attach";
        }
        XposedBridge.log(str);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void onDragStart(Object obj) {
        if (downX >= 0.0f && ((Boolean) XposedHelpers.callMethod(obj, "isFullyCollapsed", new Object[0])).booleanValue()) {
            if (downX <= ((View) XposedHelpers.getObjectField(obj, "mView")).getWidth() * 0.55f) {
                restore(obj);
                return;
            }
            qsOnly = true;
            setStackVisibility(obj, 8);
            paintBacking(obj);
            rememberScrims(obj);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void restore(Object obj) {
        qsOnly = false;
        behindScrim = null;
        notificationsScrim = null;
        try {
            setStackVisibility(obj, 0);
            restoreBacking(obj);
        } catch (Throwable th) {
            XposedBridge.log(th);
        }
    }

    private static void rememberScrims(Object obj) {
        Object objectField = XposedHelpers.getObjectField(obj, "mScrimController");
        behindScrim = (View) XposedHelpers.getObjectField(objectField, "mScrimBehind");
        notificationsScrim = (View) XposedHelpers.getObjectField(objectField, "mNotificationsScrim");
    }

    private static void setStackVisibility(Object obj, int i) {
        ((View) XposedHelpers.getObjectField(XposedHelpers.getObjectField(obj, "mNotificationStackScrollLayoutController"), "mView")).setVisibility(i);
    }

    private static void paintBacking(Object obj) {
        View view;
        Object objectField = XposedHelpers.getObjectField(obj, "mQs");
        if (objectField == null || (view = (View) XposedHelpers.callMethod(objectField, "getView", new Object[0])) == null) {
            return;
        }
        View findViewById = view.findViewById(view.getResources().getIdentifier("quick_settings_container", "id", "com.android.systemui"));
        if (findViewById != null) {
            view = findViewById;
        }
        if (backing == null) {
            boolean z = (view.getResources().getConfiguration().uiMode & 48) == 32;
            backing = new GradientDrawable();
            backing.setShape(0);
            backing.setColor(z ? -15987698 : -855308);
        }
        radiusPx = view.getResources().getDisplayMetrics().density * TILE_RADIUS_DP;
        qsView = view;
        setRadius(radiusPx);
        if (view.getBackground() != backing) {
            if (!qsPainted) {
                qsBackground = view.getBackground();
                qsPainted = true;
            }
            view.setBackground(backing);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void easeCorners(Object obj) {
        if (backing == null) {
            return;
        }
        float intField = XposedHelpers.getIntField(obj, "mQsMinExpansionHeight");
        float intField2 = XposedHelpers.getIntField(obj, "mQsMaxExpansionHeight");
        setRadius(radiusPx * (1.0f - Math.max(0.0f, Math.min(1.0f, intField2 > intField ? (XposedHelpers.getFloatField(obj, "mQsExpansionHeight") - intField) / (intField2 - intField) : 0.0f))));
    }

    private static void setRadius(float f) {
        if (backing == null) {
            return;
        }
        backing.setCornerRadii(new float[]{0.0f, 0.0f, 0.0f, 0.0f, f, f, f, f});
    }

    /* JADX WARN: Multi-variable type inference failed */
    private static void restoreBacking(Object obj) {
        if (qsPainted) {
            try {
                if (qsView != null) {
                    qsView.setBackground(qsBackground);
                }
            } finally {
                qsBackground = null;
                backing = null;
                qsPainted = false;
                qsView = null;
            }
        }
    }

    private static boolean attach(ClassLoader classLoader, String str, String str2, XC_MethodHook xC_MethodHook) {
        try {
            Set hookAllMethods = XposedBridge.hookAllMethods(XposedHelpers.findClass(str, classLoader), str2, xC_MethodHook);
            if (hookAllMethods instanceof Collection) {
                return !hookAllMethods.isEmpty();
            }
            return false;
        } catch (Throwable th) {
            XposedBridge.log(th);
            return false;
        }
    }
}
