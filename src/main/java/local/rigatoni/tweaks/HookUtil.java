package local.rigatoni.tweaks;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.Collection;

final class HookUtil {
    private HookUtil() {
    }

    static boolean attach(ClassLoader classLoader, String className, String methodName, XC_MethodHook hook) {
        try {
            Object hooks = XposedBridge.hookAllMethods(XposedHelpers.findClass(className, classLoader), methodName, hook);
            return hooks instanceof Collection && !((Collection<?>) hooks).isEmpty();
        } catch (Throwable th) {
            XposedBridge.log(th);
            return false;
        }
    }

    static boolean attachMethod(ClassLoader classLoader, String className, String methodName, Class<?> paramType, XC_MethodHook hook) {
        try {
            XposedHelpers.findAndHookMethod(XposedHelpers.findClass(className, classLoader), methodName, paramType, hook);
            return true;
        } catch (Throwable th) {
            XposedBridge.log(th);
            return false;
        }
    }

    static void attachAll(ClassLoader classLoader, String className, String[] methodNames, XC_MethodHook hook) {
        for (String methodName : methodNames) {
            attach(classLoader, className, methodName, hook);
        }
    }
}
