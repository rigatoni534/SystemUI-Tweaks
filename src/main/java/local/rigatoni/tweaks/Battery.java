package local.rigatoni.tweaks;

import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.WeakHashMap;

/* loaded from: classes.dex */
final class Battery {
    private static final WeakHashMap<Object, PillDrawable> PILLS = new WeakHashMap<>();
    private static boolean powerSave;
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
        XposedBridge.hookAllMethods(findClass, "onBatteryLevelChanged", new After() {
            @Override
            void run(View view, Object[] objArr) {
                if (Battery.aura) Aura.onBattery(view);
            }
        });
        After after = new After() { // from class: local.rigatoni.tweaks.Battery.3
            @Override // local.rigatoni.tweaks.Battery.After
            void run(View view, Object[] objArr) {
                Battery.restyle(view);
            }
        };
        String[] strArr = {"onBatteryLevelChanged", "onBatteryUnknownStateChanged", "updateBatteryStyle", "updateDrawable", "updatePercentView", "updatePercentText", "updateShowPercent", "scaleBatteryMeterViews", "onConfigurationChanged"};
        for (int i = 0; i < 9; i++) {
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
        if (imageView == null || XposedHelpers.getBooleanField(view, "mBatteryStateUnknown")) {
            return;
        }
        PillDrawable pill = pill(view);
        pill.setState(XposedHelpers.getIntField(view, "mLevel"), XposedHelpers.getBooleanField(view, "mCharging"), powerSave);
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
        View view2 = (View) XposedHelpers.getObjectField(view, "mBatteryPercentView");
        if (view2 == null || !showNumber) {
            return;
        }
        view2.setVisibility(8);
    }
}
