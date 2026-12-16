package local.rigatoni.tweaks;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

/** The signal bars, then the network generation in text as tall as the bars. */
final class LarpDrawable extends Drawable {
    private final int size;
    private final IconDrawable bars, wifi;
    private boolean withWifi;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String label = "";

    LarpDrawable(int size) {
        this.size = size;
        bars = new IconDrawable(IconDrawable.SIGNAL, size, size);
        wifi = new IconDrawable(IconDrawable.WIFI, size, size);
        paint.setTypeface(Fonts.text != null ? Fonts.text : Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setFontFeatureSettings("tnum");
        paint.setTextSize(100);
        Rect digit = new Rect();
        paint.getTextBounds("5", 0, 1, digit);
        // The bars run from 3.75 to 20.55 on IconDrawable's 24 unit grid.
        paint.setTextSize(100 * (size * 16.8f / 24) / digit.height());
        paint.setColor(Color.WHITE);
    }

    void set(String text, int strength, boolean noInternet, boolean showWifi) {
        label = text;
        withWifi = showWifi;
        wifi.setStrength(strength, noInternet);
        bars.setStrength(strength, noInternet);
        invalidateSelf();
    }

    /** Just the generation text, leaving strength/warning/wifi as they were: for reacting to the active network changing, independent of whichever bind call last touched this icon. */
    void setLabel(String text) {
        label = text;
        invalidateSelf();
    }

    private float barsLeft() {
        return withWifi ? size * 1.12f : 0;
    }

    @Override
    public int getIntrinsicWidth() {
        // Like a real phone, the generation only shows while mobile data is the main connection.
        if (withWifi) return (int) Math.ceil(barsLeft() + size);
        return (int) Math.ceil(size * 1.07f + paint.measureText(label));
    }

    @Override
    public int getIntrinsicHeight() {
        return size;
    }

    @Override
    public void draw(Canvas canvas) {
        if (getBounds().isEmpty()) return;
        canvas.save();
        canvas.translate(getBounds().left, getBounds().top);
        float scale = Math.min(getBounds().width() / (float) getIntrinsicWidth(), getBounds().height() / (float) size);
        canvas.translate((getBounds().width() - getIntrinsicWidth() * scale) / 2,
                (getBounds().height() - size * scale) / 2);
        canvas.scale(scale, scale);
        if (withWifi) {
            wifi.setBounds(0, 0, size, size);
            wifi.draw(canvas);
        }
        canvas.translate(barsLeft(), 0);
        if (!withWifi) canvas.drawText(label, size * 1.03f, size * 20.55f / 24, paint);
        bars.setBounds(0, 0, size, size);
        bars.draw(canvas);
        canvas.restore();
    }

    @Override
    public void setTintList(ColorStateList list) {
        paint.setColor(list == null ? Color.WHITE : list.getColorForState(getState(), list.getDefaultColor()));
        bars.setTintList(list);
        wifi.setTintList(list);
        invalidateSelf();
    }

    @Override
    public void setAlpha(int value) {
        paint.setAlpha(value);
        bars.setAlpha(value);
        wifi.setAlpha(value);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
        bars.setColorFilter(filter);
        wifi.setColorFilter(filter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
