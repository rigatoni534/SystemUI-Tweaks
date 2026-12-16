package local.rigatoni.tweaks;

import android.graphics.Outline;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.Collection;
import java.util.Set;

/* loaded from: classes.dex */
final class Shade {
    private static final float TILE_RADIUS_DP = 28.0f;
    private static final String[] PANELS = {
            "com.android.systemui.shade.NotificationPanelViewController",
            "com.android.systemui.statusbar.phone.NotificationPanelViewController",
            "com.android.systemui.statusbar.phone.PanelViewController"
    };
    private static final String[] TOUCH_HANDLERS = {
            "com.android.systemui.shade.NotificationPanelViewController$TouchHandler",
            "com.android.systemui.statusbar.phone.PanelViewController$TouchHandler"
    };
    /** Rounds the bottom corners of whatever background the QS panel already has, without replacing it. */
    private static final ViewOutlineProvider CLIP = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            int r = Math.round(radiusPx);
            // The top corners land above the view's own top edge, so only the bottom ones show.
            outline.setRoundRect(0, -r, view.getWidth(), view.getHeight(), r);
        }
    };
    private static View behindScrim;
    private static float downX = -1.0f;
    private static View notificationsScrim;
    private static volatile boolean qsOnly;
    private static boolean clipped;
    private static View qsView;
    private static float radiusPx;

    Shade() {
    }

    static void hook(ClassLoader classLoader) {
        boolean touch = false;
        for (String name : TOUCH_HANDLERS) {
            if (attachQuiet(classLoader, name, "onInterceptTouchEvent", new XC_MethodHook() { // from class: local.rigatoni.tweaks.Shade.1
                @Override
                protected void beforeHookedMethod(MethodHookParam methodHookParam) {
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
            })) {
                touch = true;
                break;
            }
        }
        XC_MethodHook xC_MethodHook = new XC_MethodHook() { // from class: local.rigatoni.tweaks.Shade.2
            @Override
            protected void afterHookedMethod(MethodHookParam methodHookParam) {
                try {
                    Shade.onDragStart(methodHookParam.thisObject);
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        };
        boolean started = attachAny(classLoader, PANELS, "onTrackingStarted", xC_MethodHook);
        boolean scrim = attach(classLoader, "com.android.systemui.scrim.ScrimView", "setViewAlpha", new XC_MethodHook() { // from class: local.rigatoni.tweaks.Shade.3
            @Override
            protected void beforeHookedMethod(MethodHookParam methodHookParam) {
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
            @Override
            protected void afterHookedMethod(MethodHookParam methodHookParam) {
                if (Shade.qsOnly) {
                    try {
                        Shade.easeCorners(methodHookParam.thisObject);
                    } catch (Throwable th) {
                        XposedBridge.log(th);
                    }
                }
            }
        };
        boolean expanded = attachAny(classLoader, PANELS, "updateQsExpansion", xC_MethodHook2)
                || attachAny(classLoader, PANELS, "setExpandedHeightInternal", xC_MethodHook2);
        XC_MethodHook xC_MethodHook3 = new XC_MethodHook() { // from class: local.rigatoni.tweaks.Shade.5
            @Override
            protected void afterHookedMethod(MethodHookParam methodHookParam) {
                Shade.restore(methodHookParam.thisObject);
            }
        };
        boolean closed = attachAny(classLoader, PANELS, "onClosingFinished", xC_MethodHook3);
        if (!closed) {
            closed = attachAny(classLoader, PANELS, "onTrackingStopped", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam methodHookParam) {
                    try {
                        if (Boolean.TRUE.equals(XposedHelpers.callMethod(methodHookParam.thisObject, "isFullyCollapsed", new Object[0]))) {
                            Shade.restore(methodHookParam.thisObject);
                        }
                    } catch (Throwable th) {
                        XposedBridge.log(th);
                    }
                }
            });
        }
        if (touch && started && scrim && closed && expanded) {
            XposedBridge.log("RigatoniTweaks: right pull opens the shade without notifications");
        } else {
            XposedBridge.log("RigatoniTweaks: ERROR the shade hook did not attach");
        }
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
        Object qs = null;
        try {
            qs = XposedHelpers.getObjectField(obj, "mQs");
        } catch (Throwable ignored) {
        }
        if (qs == null) {
            Object controller = XposedHelpers.getObjectField(obj, "mQsController");
            qs = XposedHelpers.getObjectField(controller, "mQs");
        }
        if (qs == null || (view = (View) XposedHelpers.callMethod(qs, "getView", new Object[0])) == null) {
            return;
        }
        View findViewById = view.findViewById(view.getResources().getIdentifier("quick_settings_container", "id", "com.android.systemui"));
        if (findViewById != null) {
            view = findViewById;
        }
        radiusPx = view.getResources().getDisplayMetrics().density * TILE_RADIUS_DP;
        qsView = view;
        if (!clipped) {
            view.setOutlineProvider(CLIP);
            view.setClipToOutline(true);
            clipped = true;
        }
        view.invalidateOutline();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void easeCorners(Object obj) {
        if (!clipped) {
            return;
        }
        float min;
        float max;
        float height;
        try {
            min = XposedHelpers.getIntField(obj, "mQsMinExpansionHeight");
            max = XposedHelpers.getIntField(obj, "mQsMaxExpansionHeight");
            height = XposedHelpers.getFloatField(obj, "mQsExpansionHeight");
        } catch (Throwable th) {
            Object controller = XposedHelpers.getObjectField(obj, "mQsController");
            min = XposedHelpers.getIntField(controller, "mMinExpansionHeight");
            max = XposedHelpers.getIntField(controller, "mMaxExpansionHeight");
            height = XposedHelpers.getFloatField(controller, "mExpansionHeight");
        }
        setRadius(radiusPx * (1.0f - Math.max(0.0f, Math.min(1.0f, max > min ? (height - min) / (max - min) : 0.0f))));
    }

    private static void setRadius(float f) {
        if (!clipped || qsView == null) {
            return;
        }
        radiusPx = f;
        qsView.invalidateOutline();
    }

    private static void restoreBacking(Object obj) {
        if (clipped && qsView != null) {
            qsView.setClipToOutline(false);
            qsView.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        }
        clipped = false;
        qsView = null;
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

    private static boolean attachQuiet(ClassLoader classLoader, String str, String str2, XC_MethodHook xC_MethodHook) {
        try {
            Set hookAllMethods = XposedBridge.hookAllMethods(XposedHelpers.findClass(str, classLoader), str2, xC_MethodHook);
            return hookAllMethods instanceof Collection && !((Collection<?>) hookAllMethods).isEmpty();
        } catch (Throwable th) {
            return false;
        }
    }

    private static boolean attachAny(ClassLoader classLoader, String[] classNames, String method, XC_MethodHook hook) {
        for (String className : classNames) {
            if (attachQuiet(classLoader, className, method, hook)) {
                return true;
            }
        }
        return false;
    }
}
