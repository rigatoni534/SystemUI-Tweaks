package local.rigatoni.tweaks;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.PowerManager;
import android.os.SystemClock;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.widget.TextView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.Date;
import java.util.WeakHashMap;

/** The options added in 2.0 for the status bar, the shade and the lock screen. */
final class Extras {
    private static final String BAR = "com.android.systemui.statusbar.phone.";

    static void hook(Context context, ClassLoader loader, SharedPreferences prefs) {
        final boolean seconds = Config.on(prefs, "seconds");
        final boolean clockDate = Config.on(prefs, "clockDate");
        if (seconds) seconds(loader);
        if (clockDate) clockDate(loader);
        if (seconds || clockDate) samsungClock(loader, seconds, clockDate);
        if (Config.on(prefs, "hideNotifIcons")) hideNotificationIcons(loader);
        if (Config.on(prefs, "doubleTapSleep")) doubleTapSleep(loader);
        if (Config.on(prefs, "hideQsFooter")) hideFooter(loader);
        int tile = Config.choice(prefs, "tileColor");
        if (tile != 0) tileColor(loader, Config.ACCENTS[tile]);
        int opacity = Config.number(prefs, "shadeOpacity");
        if (opacity != 100) shadeOpacity(loader, opacity / 100f);
        int clock = Config.choice(prefs, "lockClockColor");
        if (clock != 0) lockClockColor(loader, Config.ACCENTS[clock]);
        if (Config.on(prefs, "lockClockFont")) lockClockFont(context, loader);
        String message = Config.text(prefs, "lockMessage");
        if (!message.isEmpty()) lockMessage(loader, message);
    }

    private static void clockDate(ClassLoader loader) {
        HookUtil.attach(loader, "com.android.systemui.statusbar.policy.Clock", "getSmallTime", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                View clock = (View) param.thisObject;
                for (ViewParent p = clock.getParent(); p != null; p = p.getParent()) {
                    // The shade header already has the date.
                    if (p.getClass().getName().contains(".qs.")) return;
                }
                Object time = param.getResult();
                if (time instanceof CharSequence) {
                    param.setResult(TextUtils.concat((CharSequence) time, "  ", DateFormat.format("EEE d", new Date())));
                }
            }
        });
    }

    /** One UI keeps one clock view for the time and date, and only counts seconds while the panel is open. */
    private static void seconds(ClassLoader loader) {
        Class<?> helper = HookUtil.find(loader, "com.android.systemui.statusbar.policy.QSClockQuickStarHelper");
        if (helper == null) return;
        XposedBridge.hookAllMethods(helper, "shouldShowSecondsClock", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                param.setResult(Boolean.TRUE);
            }
        });
        XposedBridge.hookAllMethods(helper, "init", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    XposedHelpers.callMethod(param.thisObject, "updateSecondsClockHandler");
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        });
    }

    private static void samsungClock(ClassLoader loader, final boolean showSeconds, final boolean showDate) {
        HookUtil.attach(loader, "com.android.systemui.statusbar.policy.QSClockIndicatorView", "notifyTimeChanged", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (param.args.length < 1 || param.args[0] == null) return;
                    Object sound = param.args[0];
                    if (XposedHelpers.getBooleanField(sound, "Demo")) return;
                    boolean withSeconds = showSeconds && XposedHelpers.getBooleanField(sound, "ShowSecondsClock");
                    String time = withSeconds ? (String) XposedHelpers.getObjectField(sound, "TimeTextWithSeconds") : null;
                    if (time == null || time.isEmpty()) {
                        time = (String) XposedHelpers.getObjectField(sound, "TimeText");
                    }
                    if (time == null) return;
                    String text = time;
                    if (showDate) {
                        String date = DateFormat.format("EEE d", new Date()).toString();
                        View view = (View) param.thisObject;
                        String gap = showSeconds ? " " : "  ";
                        text = view.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
                                ? date + gap + time : time + gap + date;
                    }
                    ((TextView) param.thisObject).setText(text);
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        });
    }

    private static void hideNotificationIcons(ClassLoader loader) {
        HookUtil.attach(loader, BAR + "fragment.CollapsedStatusBarFragment", "shouldHideNotificationIcons", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                param.setResult(true);
            }
        });
        HookUtil.attach(loader, BAR + "NotificationIconAreaController", "shouldShowNotificationIcon", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                // The same check feeds the shelf under the notifications, so only empty the status bar's list.
                for (StackTraceElement frame : new Throwable().getStackTrace()) {
                    if (frame.getMethodName().contains("updateStatusBarIcons")) {
                        param.setResult(false);
                        return;
                    }
                }
            }
        });
        HookUtil.attach(loader, BAR + "LegacyNotificationIconAreaControllerImpl", "updateStatusBarIcons", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    View icons = (View) XposedHelpers.getObjectField(param.thisObject, "mNotificationIcons");
                    if (icons != null) icons.setVisibility(View.GONE);
                    View keyguard = (View) XposedHelpers.getObjectField(param.thisObject, "mKeyguardStatusBarIcons");
                    if (keyguard != null) keyguard.setVisibility(View.GONE);
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        });
    }

    private static void doubleTapSleep(ClassLoader loader) {
        final WeakHashMap<View, GestureDetector> detectors = new WeakHashMap<>();
        HookUtil.attach(loader, BAR + "PhoneStatusBarView", "onTouchEvent", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                final View bar = (View) param.thisObject;
                GestureDetector detector = detectors.get(bar);
                if (detector == null) {
                    final Context context = bar.getContext();
                    detector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
                        @Override
                        public boolean onDoubleTap(MotionEvent e) {
                            XposedHelpers.callMethod(context.getSystemService(PowerManager.class), "goToSleep", SystemClock.uptimeMillis());
                            return true;
                        }
                    });
                    detectors.put(bar, detector);
                }
                detector.onTouchEvent((MotionEvent) param.args[0]);
            }
        });
    }

    private static void hideFooter(ClassLoader loader) {
        XC_MethodHook hide = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                final View view = (View) param.thisObject;
                view.getViewTreeObserver().addOnPreDrawListener(() -> {
                    int id = view.getResources().getIdentifier("qs_footer_actions", "id", "com.android.systemui");
                    View actions = view.getId() == id ? view : view.findViewById(id);
                    if (actions != null && actions.getVisibility() != View.GONE) actions.setVisibility(View.GONE);
                    return true;
                });
            }
        };
        HookUtil.attach(loader, "com.android.systemui.qs.FooterActionsView", "onFinishInflate", hide);
    }

    private static void tileColor(ClassLoader loader, final int color) {
        HookUtil.attach(loader, "com.android.systemui.qs.tileimpl.QSTileViewImpl", "getBackgroundColorForState", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (Integer.valueOf(2).equals(param.args[0])) param.setResult(color);
            }
        });
    }

    private static void shadeOpacity(ClassLoader loader, final float factor) {
        HookUtil.attach(loader, BAR + "ScrimController", "updateScrimColor", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object scrim = param.args[0];
                if (scrim == XposedHelpers.getObjectField(param.thisObject, "mScrimBehind")
                        || scrim == XposedHelpers.getObjectField(param.thisObject, "mNotificationsScrim")) {
                    param.args[1] = ((Float) param.args[1]) * factor;
                }
            }
        });
    }

    private static void lockClockColor(ClassLoader loader, final int color) {
        HookUtil.attach(loader, "com.android.keyguard.AnimatableClockView", "setColors", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                param.args[1] = color;
            }
        });
    }

    private static void lockClockFont(Context context, ClassLoader loader) {
        try {
            if (Fonts.text == null) Fonts.read(context);
        } catch (Throwable t) {
            XposedBridge.log(t);
            return;
        }
        final Typeface face = Fonts.text;
        XC_MethodHook apply = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                TextView clock = (TextView) param.thisObject;
                if (clock.getTypeface() != face) clock.setTypeface(face);
            }
        };
        HookUtil.attachAll(loader, "com.android.keyguard.AnimatableClockView", new String[] {"onAttachedToWindow", "refreshFormat"}, apply);
    }

    private static void lockMessage(ClassLoader loader, final String message) {
        String utils = "com.android.internal.widget.LockPatternUtils";
        HookUtil.attach(loader, utils, "getOwnerInfo", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                param.setResult(message);
            }
        });
        HookUtil.attach(loader, utils, "isOwnerInfoEnabled", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                param.setResult(true);
            }
        });
    }
}
