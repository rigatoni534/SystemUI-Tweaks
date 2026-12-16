package de.robv.android.xposed;
public final class XposedHelpers {
    public static Class<?> findClass(String name, ClassLoader loader) { return null; }
    public static Object getObjectField(Object o, String name) { return null; }
    public static int getIntField(Object o, String name) { return 0; }
    public static boolean getBooleanField(Object o, String name) { return false; }
    public static void setBooleanField(Object o, String name, boolean value) { }
    public static float getFloatField(Object o, String name) { return 0f; }
    public static Object newInstance(Class<?> c, Object... args) { return null; }
    public static Object callMethod(Object o, String name, Object... args) { return null; }
    public static void setObjectField(Object o, String name, Object value) { }
    public static void setIntField(Object o, String name, int value) { }
    public static Object callStaticMethod(Class<?> c, String name, Object... args) { return null; }
    public static Class<?> findClassIfExists(String name, ClassLoader loader) { return null; }
    public static float getStaticFloatField(Class<?> c, String name) { return 0f; }
    public static void setStaticFloatField(Class<?> c, String name, float value) { }
    public static XC_MethodHook.Unhook findAndHookMethod(Class<?> c, String name, Object... typesAndCallback) { return null; }
}
