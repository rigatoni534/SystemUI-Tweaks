package local.rigatoni.tweaks;

import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

final class QuickSettings {
    static final int STOCK_TILE_RADIUS_DP = 28;

    private QuickSettings() {
    }

    static void hook(ClassLoader classLoader, SharedPreferences prefs) {
        int radius = Config.number(prefs, "tileRadius");
        if (radius != STOCK_TILE_RADIUS_DP) {
            hookTileRadius(classLoader, radius);
        }
        if (Config.on(prefs, "hideTileLabels")) {
            hookHideLabels(classLoader);
        }
        if (Config.on(prefs, "hideBrightness")) {
            hookHideBrightness(classLoader);
        }
        int brightnessHeight = Config.number(prefs, "brightnessHeight");
        if (brightnessHeight != 100) {
            hookBrightnessHeight(classLoader, brightnessHeight / 100.0f);
        }
        if (Config.on(prefs, "hideQsDate")) {
            hookQsDate(classLoader);
        }
        if (Config.on(prefs, "noTileAnim")) {
            hookNoTileAnim(classLoader);
        }
    }

    private static void hookTileRadius(ClassLoader classLoader, final int radiusDp) {
        HookUtil.attach(classLoader, "com.android.systemui.qs.tileimpl.QSTileViewImpl", "createTileBackground", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    Object result = param.getResult();
                    if (result instanceof Drawable) {
                        View view = (View) param.thisObject;
                        setCornerRadius((Drawable) result, radiusDp * view.getResources().getDisplayMetrics().density);
                    }
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        });
    }

    private static void setCornerRadius(Drawable drawable, float radiusPx) {
        if (drawable instanceof GradientDrawable) {
            ((GradientDrawable) drawable).setCornerRadius(radiusPx);
        } else if (drawable instanceof LayerDrawable) {
            LayerDrawable layers = (LayerDrawable) drawable;
            for (int i = 0; i < layers.getNumberOfLayers(); i++) {
                setCornerRadius(layers.getDrawable(i), radiusPx);
            }
        }
    }

    private static void hookHideLabels(ClassLoader classLoader) {
        XC_MethodHook hide = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    Object label = XposedHelpers.callMethod(param.thisObject, "getLabelContainer", new Object[0]);
                    if (label instanceof View) {
                        View view = (View) label;
                        if (view.getVisibility() != View.GONE) {
                            view.setVisibility(View.GONE);
                        }
                    }
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        };
        HookUtil.attach(classLoader, "com.android.systemui.qs.tileimpl.QSTileViewImpl", "handleStateChanged", hide);
        HookUtil.attach(classLoader, "com.android.systemui.qs.tileimpl.QSTileViewImpl", "updateResources", hide);
    }

    private static void hookHideBrightness(ClassLoader classLoader) {
        HookUtil.attach(classLoader, "com.android.systemui.qs.QSPanelControllerBase", "getBrightnessView", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    Object result = param.getResult();
                    if (result instanceof View) {
                        View view = (View) result;
                        if (view.getVisibility() != View.GONE) {
                            view.setVisibility(View.GONE);
                        }
                    }
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        });
    }

    private static void hookBrightnessHeight(ClassLoader classLoader, final float factor) {
        HookUtil.attach(classLoader, "com.android.systemui.settings.brightness.BrightnessSliderView", "onLayout", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    Object slider = XposedHelpers.getObjectField(param.thisObject, "mSlider");
                    if (slider instanceof View) {
                        View view = (View) slider;
                        if (view.getScaleY() != factor) {
                            view.setScaleY(factor);
                        }
                    }
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        });
    }

    private static void hookQsDate(ClassLoader classLoader) {
        XC_MethodHook hide = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    View header = (View) param.thisObject;
                    int id = header.getResources().getIdentifier("date_container", "id", "com.android.systemui");
                    if (id == 0) {
                        return;
                    }
                    View date = header.findViewById(id);
                    if (date != null && date.getVisibility() != View.GONE) {
                        date.setVisibility(View.GONE);
                    }
                } catch (Throwable th) {
                    XposedBridge.log(th);
                }
            }
        };
        HookUtil.attach(classLoader, "com.android.systemui.qs.QuickStatusBarHeader", "onFinishInflate", hide);
        HookUtil.attach(classLoader, "com.android.systemui.qs.QuickStatusBarHeader", "onAttachedToWindow", hide);
    }

    private static void hookNoTileAnim(ClassLoader classLoader) {
        HookUtil.attach(classLoader, "com.android.systemui.qs.tileimpl.QSTileViewImpl", "animationsEnabled", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                param.setResult(Boolean.FALSE);
            }
        });
    }
}
