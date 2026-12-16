package local.rigatoni.tweaks;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

/* loaded from: classes.dex */
class PillDrawable extends Drawable {
    private static final float BODY = 22.0f;
    private static final int DARK = -14671580;
    static int chargeColor = -14694071;
    private static final float HEIGHT = 12.0f;
    private static final float RADIUS = 3.8f;
    private static final float NIB_LEFT = 23.0f, NIB_WIDTH = 1.4f;
    private static final int RED = -54764;
    private static final int YELLOW = -14057;
    private boolean charging;
    private final float density;
    private boolean powerSave;
    private final Paint paint = new Paint(1);
    private final Paint text = new Paint(1);
    private final Paint cut = new Paint(1);
    private int color = -1;
    private int level = 0;
    private boolean showNumber = true;

    PillDrawable(float f) {
        this.density = f;
        this.text.setTypeface(Typeface.create("sans-serif-medium", 0));
        this.text.setTextAlign(Paint.Align.CENTER);
        this.text.setTextSize(10.5f);
        if (Fonts.bold != null) {
            this.text.setTypeface(Fonts.bold);
            this.text.setFontFeatureSettings("tnum");
        } else {
            this.text.setFakeBoldText(true);
        }
        this.cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        this.cut.setStyle(Paint.Style.STROKE);
        this.cut.setStrokeWidth(2.0f);
        this.cut.setStrokeJoin(Paint.Join.ROUND);
    }

    void setShowNumber(boolean z) {
        this.showNumber = z;
    }

    void setColor(int i) {
        this.color = i;
        invalidateSelf();
    }

    void setState(int i, boolean z, boolean z2) {
        this.level = Math.max(0, Math.min(100, i));
        this.charging = z;
        this.powerSave = z2;
        invalidateSelf();
    }

    private float width() {
        return (this.charging || this.powerSave) ? 27.0f : 24.5f;
    }

    @Override // android.graphics.drawable.Drawable
    public int getIntrinsicWidth() {
        return Math.round(width() * this.density);
    }

    @Override // android.graphics.drawable.Drawable
    public int getIntrinsicHeight() {
        return Math.round(this.density * HEIGHT);
    }

    @Override // android.graphics.drawable.Drawable
    public void draw(Canvas canvas) {
        canvas.save();
        canvas.translate(getBounds().left, getBounds().top);
        canvas.scale(getBounds().width() / width(), getBounds().height() / HEIGHT);
        canvas.saveLayer(0.0f, 0.0f, width(), HEIGHT, null);
        boolean z = Color.luminance(this.color) > 0.5f;
        int i = z ? DARK : -1;
        int i2 = this.charging ? chargeColor : this.powerSave ? YELLOW : this.level <= 20 ? RED : this.color;
        int track = (z ? -1728053248 : 1493172224) | (this.color & 16777215);
        // The bolt and the plus take the nib's place. Without them the nib is the end of the fill.
        boolean nib = !this.charging && !this.powerSave;
        float fill = this.level * (nib ? BODY + NIB_WIDTH : BODY) / 100.0f;
        Path path = new Path();
        path.addRoundRect(0.0f, 0.0f, BODY, HEIGHT, RADIUS, RADIUS, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(path);
        canvas.drawColor(track);
        this.paint.setColor(i2);
        canvas.drawRect(0.0f, 0.0f, Math.min(fill, BODY), HEIGHT, this.paint);
        canvas.restore();
        this.text.setColor(i);
        if (this.showNumber) {
            canvas.drawText(String.valueOf(this.level), 11.0f, 6.0f - ((this.text.ascent() + this.text.descent()) / 2.0f), this.text);
        }
        this.paint.setColor(this.color | (-16777216));
        if (this.charging) {
            Path path2 = new Path();
            path2.moveTo(24.6f, 1.6f);
            path2.lineTo(20.2f, 6.8f);
            path2.lineTo(22.9f, 6.8f);
            path2.lineTo(21.8f, 10.6f);
            path2.lineTo(26.6f, 5.2f);
            path2.lineTo(23.8f, 5.2f);
            path2.close();
            canvas.drawPath(path2, this.cut);
            canvas.drawPath(path2, this.paint);
        } else if (this.powerSave) {
            Path path3 = new Path();
            path3.addRect(20.8f, 5.2f, 26.8f, 6.8f, Path.Direction.CW);
            path3.addRect(23.0f, 3.0f, 24.6f, 9.0f, Path.Direction.CW);
            canvas.drawPath(path3, this.cut);
            canvas.drawPath(path3, this.paint);
        } else {
            Path path4 = new Path();
            path4.addRoundRect(NIB_LEFT, 3.3f, NIB_LEFT + NIB_WIDTH, 8.7f, new float[]{0.0f, 0.0f, 1.3f, 1.3f, 1.3f, 1.3f, 0.0f, 0.0f}, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(path4);
            canvas.drawColor(track);
            if (fill > BODY) {
                this.paint.setColor(i2);
                canvas.drawRect(NIB_LEFT, 0.0f, NIB_LEFT + fill - BODY, HEIGHT, this.paint);
            }
            canvas.restore();
        }
        canvas.restore();
        canvas.restore();
    }

    @Override // android.graphics.drawable.Drawable
    public void setAlpha(int i) {
    }

    @Override // android.graphics.drawable.Drawable
    public void setColorFilter(ColorFilter colorFilter) {
    }

    @Override // android.graphics.drawable.Drawable
    public int getOpacity() {
        return -3;
    }
}
