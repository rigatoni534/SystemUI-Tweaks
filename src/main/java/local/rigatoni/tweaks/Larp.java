package local.rigatoni.tweaks;

import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.graphics.drawable.Drawable;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.ArrayList;
import java.util.WeakHashMap;

/**
 * Draws the Wi-Fi icon as mobile data while connected to the network chosen in the Larp Data app.
 * That app only writes the three global settings read here.
 */
final class Larp {
    static final String ON = "larp_data_on", SSID = "larp_data_ssid", LABEL = "larp_data_label", BOTH = "larp_data_both";

    private static final class Entry {
        LarpDrawable drawable;
        int stockWidth;
        int width;
        boolean showing;
    }

    // Keyed by view. Entries hold no reference back, so views can still be freed.
    private static final WeakHashMap<Object, Entry> VIEWS = new WeakHashMap<>();
    /** active: the mobile data icon is showing. both: it shows next to Wi-Fi instead of replacing it. */
    static volatile boolean active, both;
    static volatile String label = "";
    private static boolean iconsOn;

    static void hook(final Context context, ClassLoader loader, boolean replacementIcons) {
        iconsOn = replacementIcons;
        XposedBridge.hookAllMethods(XposedHelpers.findClass("com.android.systemui.statusbar.StatusBarWifiView", loader),
                "applyWifiState", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            if (!VIEWS.containsKey(param.thisObject)) VIEWS.put(param.thisObject, new Entry());
                            refreshState(context);
                            apply(param.thisObject);
                        } catch (Throwable t) {
                            XposedBridge.log(t);
                        }
                    }
                });

        final Handler main = new Handler(Looper.getMainLooper());
        // SystemUI is still starting, so wait until it can talk to the settings provider.
        main.post(() -> {
            try {
                ContentResolver resolver = context.getContentResolver();
                ContentObserver observer = new ContentObserver(main) {
                    @Override
                    public void onChange(boolean selfChange) {
                        update(context);
                    }
                };
                for (String key : new String[] {ON, SSID, LABEL, BOTH}) {
                    resolver.registerContentObserver(Settings.Global.getUriFor(key), false, observer);
                }
                context.registerReceiver(new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context c, Intent intent) {
                        update(context);
                    }
                }, new IntentFilter(WifiManager.NETWORK_STATE_CHANGED_ACTION));
                update(context);
            } catch (Throwable t) {
                XposedBridge.log(t);
            }
        });
    }

    /** True while this view is showing mobile data, so the normal icon code leaves it alone. */
    static boolean owns(Object view) {
        try {
            return active && VIEWS.containsKey(view) && apply(view);
        } catch (Throwable t) {
            XposedBridge.log(t);
            return false;
        }
    }

    private static void refreshState(Context context) {
        ContentResolver resolver = context.getContentResolver();
        boolean now = false;
        both = Settings.Global.getInt(resolver, BOTH, 0) == 1;
        if (Settings.Global.getInt(resolver, ON, 0) == 1) {
            WifiManager wifi = context.getSystemService(WifiManager.class);
            WifiInfo info = wifi == null ? null : wifi.getConnectionInfo();
            String ssid = info == null ? null : info.getSSID();
            // Next to Wi-Fi it is only an icon, so any network will do.
            now = ssid != null && (both ? info.getNetworkId() != -1
                    : ssid.equals("\"" + Settings.Global.getString(resolver, SSID) + "\""));
        }
        active = now;
        String text = Settings.Global.getString(resolver, LABEL);
        label = text == null ? "5G" : text;
    }

    static void update(Context context) {
        refreshState(context);
        for (Object view : new ArrayList<>(VIEWS.keySet())) {
            try {
                if (view != null) apply(view);
            } catch (Throwable t) {
                XposedBridge.log(t);
            }
        }
        try {
            LarpTiles.refresh();
        } catch (Throwable t) {
            XposedBridge.log(t);
        }
    }

    /** Draws or removes the label and bars on one Wi-Fi view. Returns true if it is now mobile data. */
    private static boolean apply(Object view) {
        Entry entry = VIEWS.get(view);
        Object state = XposedHelpers.getObjectField(view, "mState");
        ImageView image = (ImageView) XposedHelpers.getObjectField(view, "mWifiIcon");
        if (entry == null || state == null || image == null) return false;
        int resId = XposedHelpers.getIntField(state, "resId");
        if (resId == 0) return false;
        ViewGroup.LayoutParams size = image.getLayoutParams();

        if (!active) {
            if (entry.showing) {
                entry.showing = false;
                size.width = entry.stockWidth;
                image.setAdjustViewBounds(false);
                image.setLayoutParams(size);
                image.setImageResource(resId);
                if (iconsOn) StatusIcons.wifi(view);
                ((View) view).requestLayout();
            }
            return false;
        }

        if (entry.drawable == null) {
            Drawable stock = image.getDrawable();
            if (stock == null || stock.getIntrinsicHeight() <= 0) return false;
            entry.drawable = new LarpDrawable(stock.getIntrinsicHeight());
        }
        if (!entry.showing) {
            entry.showing = true;
            entry.stockWidth = size.width;
        }
        String name = image.getResources().getResourceEntryName(resId);
        char last = name.charAt(name.length() - 1);
        entry.drawable.set(label, last >= '0' && last <= '4' ? last - '0' : 4, name.contains("no_internet"), both);
        int width = entry.drawable.getIntrinsicWidth();
        if (image.getDrawable() != entry.drawable || entry.width != width) {
            entry.width = width;
            // ImageView remembers a drawable's size, so set it again when the label changes.
            image.setImageDrawable(null);
            image.setImageDrawable(entry.drawable);
            // The view is shorter than the drawable, so let it shrink its width to match.
            // A fixed width would leave empty space between the label and the battery.
            size.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            image.setAdjustViewBounds(true);
            image.setLayoutParams(size);
            ((View) view).requestLayout();
        }
        return true;
    }
}
