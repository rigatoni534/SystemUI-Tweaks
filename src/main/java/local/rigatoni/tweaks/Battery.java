package local.rigatoni.tweaks;

import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.WeakHashMap;

/* loaded from: classes.dex */
final class Battery {
    private static final WeakHashMap<Object, PillDrawable> PILLS = new WeakHashMap<>();
    /** Our own "x%" label, added beside the icon: One UI folds its stock percent text into the icon drawable itself, so there is no stock view to reuse. */
    private static final WeakHashMap<View, TextView> PERCENTS = new WeakHashMap<>();
    private static boolean powerSave;
    private static Boolean samsung;
    private static float scale;
    private static boolean showNumber;
    static boolean aura;

    Battery() {
    }

    static void hook(ClassLoader classLoader, float f, boolean z) {
        scale = f;
        showNumber = z;
        Class findClass = XposedHelpers.findClass("com.android.systemui.battery.BatteryMeterView", classLoader);
        XposedBridge.hookAllMethods(findClass, "updateColors", new After() { // from class: local.rigatoni.tweaks.Battery.1
            @Override // local.rigatoni.tweaks.Battery.After
            void run(View view, Object[] objArr) {
                Battery.pill(view).setColor(((Integer) objArr[2]).intValue());
                Battery.restyle(view);
            }
        });
        XposedBridge.hookAllMethods(findClass, "onPowerSaveChanged", new After() { // from class: local.rigatoni.tweaks.Battery.2
            @Override // local.rigatoni.tweaks.Battery.After
            void run(View view, Object[] objArr) {
                Battery.powerSave = ((Boolean) objArr[0]).booleanValue();
                Battery.restyle(view);
            }
        });
        After after = new After() { // from class: local.rigatoni.tweaks.Battery.3
            @Override // local.rigatoni.tweaks.Battery.After
            void run(View view, Object[] objArr) {
                Battery.restyle(view);
            }
        };
        String[] strArr = {"onBatteryLevelChanged", "onBatteryUnknownStateChanged", "updateBatteryStyle", "updateDrawable", "updatePercentView", "updatePercentText", "updateShowPercent", "scaleBatteryMeterViews", "onConfigurationChanged", "updateContentDescription", "onDarkChanged", "scaleBatteryMeterViewsLegacy", "setPercentShowMode"};
        for (int i = 0; i < strArr.length; i++) {
            XposedBridge.hookAllMethods(findClass, strArr[i], after);
        }
    }

    private static abstract class After extends XC_MethodHook {
        abstract void run(View view, Object[] objArr);

        private After() {
        }

        protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
            try {
                run((View) methodHookParam.thisObject, methodHookParam.args);
            } catch (Throwable th) {
                XposedBridge.log(th);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static PillDrawable pill(View view) {
        PillDrawable pillDrawable = PILLS.get(view);
        if (pillDrawable == null) {
            PillDrawable pillDrawable2 = new PillDrawable(view.getResources().getDisplayMetrics().density * scale);
            pillDrawable2.setShowNumber(showNumber);
            PILLS.put(view, pillDrawable2);
            return pillDrawable2;
        }
        return pillDrawable;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void restyle(View view) {
        ImageView imageView = (ImageView) XposedHelpers.getObjectField(view, "mBatteryIconView");
        if (imageView == null) {
            return;
        }
        if (samsung == null) {
            try {
                XposedHelpers.getObjectField(view, "mBatteryState");
                samsung = Boolean.TRUE;
            } catch (Throwable th) {
                samsung = Boolean.FALSE;
            }
        }
        boolean charging;
        boolean powerSaveNow;
        if (samsung.booleanValue()) {
            Object state = XposedHelpers.getObjectField(view, "mBatteryState");
            charging = state != null && XposedHelpers.getBooleanField(state, "pluggedIn");
            powerSaveNow = XposedHelpers.getBooleanField(view, "mPowerSaveEnabled");
        } else {
            if (XposedHelpers.getBooleanField(view, "mBatteryStateUnknown")) {
                return;
            }
            charging = XposedHelpers.getBooleanField(view, "mCharging");
            powerSaveNow = powerSave;
        }
        PillDrawable pill = pill(view);
        pill.setState(XposedHelpers.getIntField(view, "mLevel"), charging, powerSaveNow);
        try {
            int color = XposedHelpers.getIntField(view, "mTextColor");
            if (color != 0) {
                pill.setColor(color);
            }
        } catch (Throwable ignored) {
        }
        ViewGroup.LayoutParams layoutParams = imageView.getLayoutParams();
        boolean z = (layoutParams == null || (layoutParams.width == pill.getIntrinsicWidth() && layoutParams.height == pill.getIntrinsicHeight())) ? false : true;
        if (imageView.getDrawable() != pill || z) {
            imageView.setImageDrawable(null);
            imageView.setImageDrawable(pill);
        }
        if (z) {
            layoutParams.width = pill.getIntrinsicWidth();
            layoutParams.height = pill.getIntrinsicHeight();
            imageView.setLayoutParams(layoutParams);
        }
        if (aura) {
            try {
                Aura.onBattery(view);
            } catch (Throwable th) {
                XposedBridge.log(th);
            }
        }
        try {
            updatePercentLabel(view);
        } catch (Throwable th) {
            XposedBridge.log(th);
        }
    }

    /** Whether One UI's own logic currently wants a "x%" label shown (its global setting, or a mode this context forces, such as Quick Settings and the keyguard). */
    private static boolean wantsPercent(View view) {
        try {
            boolean samsungSetting = XposedHelpers.getBooleanField(view, "mShowPercentSamsungSetting");
            int mode = XposedHelpers.getIntField(view, "mShowPercentMode");
            boolean directPower = XposedHelpers.getBooleanField(view, "mIsDirectPowerMode");
            return ((samsungSetting && mode != 2) || mode == 1 || mode == 3) && !directPower;
        } catch (Throwable th) {
            return false;
        }
    }

    /** Whether this is specifically the Quick Settings/notification shade header's battery icon, not the keyguard's or the collapsed status bar's: One UI itself tags that one instance this way. */
    private static boolean isShadeBattery(View view) {
        try {
            return "ShadeHeaderController".equals(view.getTag());
        } catch (Throwable th) {
            return false;
        }
    }

    private static void updatePercentLabel(View view) {
        // Only in the shade, and only when the pill isn't already drawing its own number inside itself.
        if (showNumber || !isShadeBattery(view) || !wantsPercent(view)) {
            TextView existing = PERCENTS.get(view);
            if (existing != null) existing.setVisibility(View.GONE);
            return;
        }
        int color = 0;
        try {
            color = XposedHelpers.getIntField(view, "mTextColor");
        } catch (Throwable ignored) {
        }
        if (!(view instanceof ViewGroup)) {
            return;
        }
        TextView label = PERCENTS.get(view);
        if (label == null) {
            label = new TextView(view.getContext());
            label.setSingleLine(true);
            label.setIncludeFontPadding(false);
            float density = view.getResources().getDisplayMetrics().density;
            label.setTextSize(TypedValue.COMPLEX_UNIT_PX, density * 13.0f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.CENTER_VERTICAL;
            lp.setMarginStart(Math.round(density * 4.0f));
            ((ViewGroup) view).addView(label, lp);
            PERCENTS.put(view, label);
        }
        Typeface font = Fonts.text != null ? Fonts.text : Typeface.create("sans-serif-medium", Typeface.NORMAL);
        if (label.getTypeface() != font) {
            label.setTypeface(font);
            label.setFontFeatureSettings("tnum");
        }
        if (color != 0) {
            label.setTextColor(color);
        }
        String text = XposedHelpers.getIntField(view, "mLevel") + "%";
        if (!text.contentEquals(label.getText())) {
            label.setText(text);
        }
        if (label.getVisibility() != View.VISIBLE) {
            label.setVisibility(View.VISIBLE);
        }
    }
}
