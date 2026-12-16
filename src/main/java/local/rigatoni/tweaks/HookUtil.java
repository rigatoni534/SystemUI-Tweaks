package local.rigatoni.tweaks;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.Collection;

final class HookUtil {
    private HookUtil() {
    }

    static Class<?> find(ClassLoader classLoader, String className) {
        try {
            return Class.forName(className, false, classLoader);
        } catch (Throwable ignored) {
            return null;
        }
    }

    static boolean attach(ClassLoader classLoader, String className, String methodName, XC_MethodHook hook) {
        Class<?> type = find(classLoader, className);
        if (type == null) return false;
        try {
            Object hooks = XposedBridge.hookAllMethods(type, methodName, hook);
            return hooks instanceof Collection && !((Collection<?>) hooks).isEmpty();
        } catch (Throwable th) {
            XposedBridge.log(th);
            return false;
        }
    }

    static boolean attachMethod(ClassLoader classLoader, String className, String methodName, Class<?> paramType, XC_MethodHook hook) {
        Class<?> type = find(classLoader, className);
        if (type == null) return false;
        try {
            XposedHelpers.findAndHookMethod(type, methodName, paramType, hook);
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
