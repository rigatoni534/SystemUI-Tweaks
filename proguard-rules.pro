# Xposed loads these by name inside SystemUI and Settings.
-keep class local.rigatoni.tweaks.* { *; }
-dontwarn de.robv.android.xposed.**
-dontobfuscate
