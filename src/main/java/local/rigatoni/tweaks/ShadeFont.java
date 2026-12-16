package local.rigatoni.tweaks;

import android.graphics.Typeface;
import android.graphics.fonts.Font;
import android.graphics.fonts.FontFamily;
import android.graphics.fonts.FontStyle;
import android.view.View;
import android.view.ViewParent;
import android.widget.TextView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Google Sans Flex on all the text in Quick Settings and the notification shade. */
final class ShadeFont {
    private static final Map<Integer, Typeface> CACHE = new HashMap<>();
    private static final Set<Typeface> OURS = Collections.newSetFromMap(new WeakHashMap<Typeface, Boolean>());
    private static ByteBuffer data;
    private static boolean everywhere;

    /** With everywhere set, all text in the process changes. Otherwise only text in the shade. */
    static void hook(ByteBuffer font, boolean all) {
        data = font;
        everywhere = all;
        XposedHelpers.findAndHookMethod(TextView.class, "setTypeface", Typeface.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    Typeface swap = replacement((TextView) param.thisObject, (Typeface) param.args[0]);
                    if (swap != null) param.args[0] = swap;
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        });
        XposedBridge.hookAllMethods(TextView.class, "onAttachedToWindow", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    TextView view = (TextView) param.thisObject;
                    Typeface swap = replacement(view, view.getTypeface());
                    if (swap != null) view.setTypeface(swap);
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        });
    }

    /** The font to use instead, or null to leave this text alone. */
    private static Typeface replacement(TextView view, Typeface current) throws Exception {
        if (!view.isAttachedToWindow() || !(everywhere || inShade(view))) return null;
        if (current != null) {
            if (current == Fonts.text || current == Fonts.bold) return null;
            synchronized (OURS) {
                if (OURS.contains(current)) return null;
            }
            int style = current.getStyle();
            if (current.equals(Typeface.create(Typeface.MONOSPACE, style))
                    || current.equals(Typeface.create(Typeface.SERIF, style))) return null;
        }
        return get(current == null ? 400 : current.getWeight(), current != null && current.isItalic());
    }

    private static boolean inShade(View view) {
        View at = view;
        while (true) {
            String name = at.getClass().getName();
            // The lock screen clock and the PIN pad share the shade's window. They keep their own font.
            if (name.startsWith("com.android.keyguard.")) return false;
            ViewParent parent = at.getParent();
            if (!(parent instanceof View)) return name.endsWith(".NotificationShadeWindowView");
            at = (View) parent;
        }
    }

    private static synchronized Typeface get(int weight, boolean italic) throws Exception {
        int key = weight * 2 + (italic ? 1 : 0);
        Typeface found = CACHE.get(key);
        if (found != null) return found;
        int slant = italic ? FontStyle.FONT_SLANT_ITALIC : FontStyle.FONT_SLANT_UPRIGHT;
        int heavy = Math.min(900, weight + 300);
        FontFamily.Builder family = new FontFamily.Builder(font(weight, slant));
        // A heavier cut in the same family, so bold spans in notifications are really bold.
        if (heavy != weight) family.addFont(font(heavy, slant));
        found = new Typeface.CustomFallbackBuilder(family.build())
                .setStyle(new FontStyle(weight, slant)).setSystemFallback("sans-serif").build();
        CACHE.put(key, found);
        synchronized (OURS) {
            OURS.add(found);
        }
        return found;
    }

    private static Font font(int weight, int slant) throws Exception {
        return new Font.Builder(data).setWeight(weight).setSlant(slant)
                .setFontVariationSettings("'wght' " + weight + ", 'opsz' 18, 'ROND' 100, 'slnt' "
                        + (slant == FontStyle.FONT_SLANT_ITALIC ? -10 : 0)).build();
    }
}
