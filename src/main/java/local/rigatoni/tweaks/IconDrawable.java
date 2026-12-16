package local.rigatoni.tweaks;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/* loaded from: classes.dex */
class IconDrawable extends Drawable {
    static final int AIRPLANE = 7;
    static final int ALARM = 8;
    static final int BLUETOOTH = 5;
    static final int BLUETOOTH_CONNECTED = 6;
    static final int DND = 4;
    static final int HEADSET = 11;
    static final int HEADSET_MIC = 12;
    static final int HOTSPOT = 10;
    static final int SIGNAL = 1;
    static final int SILENT = 3;
    static final int VIBRATE = 2;
    static final int VPN = 9;
    static final int WIFI = 0;
    private final int height;
    private final int kind;
    private boolean warning;
    private final int width;
    private final Paint line = new Paint(SIGNAL);
    private final Paint solid = new Paint(SIGNAL);
    private final Paint clear = new Paint(SIGNAL);
    private int color = -1;
    private int alpha = 255;
    private int strength = DND;

    IconDrawable(int i, int i2, int i3) {
        this.kind = i;
        this.width = i2;
        this.height = i3;
        this.line.setStyle(Paint.Style.STROKE);
        this.line.setStrokeCap(Paint.Cap.ROUND);
        this.line.setStrokeJoin(Paint.Join.ROUND);
        this.clear.setStrokeCap(Paint.Cap.ROUND);
        this.clear.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
    }

    void setStrength(int i, boolean z) {
        this.strength = i;
        this.warning = z;
        invalidateSelf();
    }

    @Override // android.graphics.drawable.Drawable
    public int getIntrinsicWidth() {
        return this.width;
    }

    @Override // android.graphics.drawable.Drawable
    public int getIntrinsicHeight() {
        return this.height;
    }

    @Override // android.graphics.drawable.Drawable
    public void draw(Canvas canvas) {
        float min = Math.min(getBounds().width(), getBounds().height());
        if (min <= 0.0f) {
            return;
        }
        canvas.saveLayerAlpha(getBounds().left, getBounds().top, getBounds().right, getBounds().bottom, this.alpha);
        float f = min / 2.0f;
        canvas.translate(getBounds().exactCenterX() - f, getBounds().exactCenterY() - f);
        float f2 = min / 24.0f;
        canvas.scale(f2, f2);
        this.line.setColor(this.color);
        this.solid.setColor(this.color);
        this.line.setStrokeWidth(2.2f);
        switch (this.kind) {
            case 0:
                wifi(canvas);
                break;
            case SIGNAL /* 1 */:
                signal(canvas);
                break;
            case VIBRATE /* 2 */:
                vibrate(canvas);
                break;
            case SILENT /* 3 */:
                silent(canvas);
                break;
            case DND /* 4 */:
                canvas.drawCircle(12.0f, 12.0f, 8.6f, this.line);
                canvas.drawLine(8.0f, 12.0f, 16.0f, 12.0f, this.line);
                break;
            case BLUETOOTH /* 5 */:
            case BLUETOOTH_CONNECTED /* 6 */:
                bluetooth(canvas);
                break;
            case AIRPLANE /* 7 */:
                airplane(canvas);
                break;
            case ALARM /* 8 */:
                alarm(canvas);
                break;
            case VPN /* 9 */:
                canvas.drawCircle(7.0f, 12.0f, 4.0f, this.line);
                canvas.drawLines(new float[]{11.0f, 12.0f, 21.0f, 12.0f, 21.0f, 12.0f, 21.0f, 15.5f, 17.0f, 12.0f, 17.0f, 15.5f}, this.line);
                break;
            case HOTSPOT /* 10 */:
                canvas.drawCircle(12.0f, 12.0f, 2.2f, this.solid);
                float[] fArr = {5.8f, 9.8f};
                for (int i = 0; i < VIBRATE; i += SIGNAL) {
                    float f3 = fArr[i];
                    float f4 = 12.0f - f3;
                    float f5 = f3 + 12.0f;
                    canvas.drawArc(new RectF(f4, f4, f5, f5), 135.0f, 90.0f, false, this.line);
                    canvas.drawArc(new RectF(f4, f4, f5, f5), -45.0f, 90.0f, false, this.line);
                }
                break;
            default:
                canvas.drawArc(new RectF(4.0f, 4.0f, 20.0f, 20.0f), 180.0f, 180.0f, false, this.line);
                canvas.drawRoundRect(3.0f, 12.0f, 7.8f, 19.0f, 2.0f, 2.0f, this.solid);
                canvas.drawRoundRect(16.2f, 12.0f, 21.0f, 19.0f, 2.0f, 2.0f, this.solid);
                if (this.kind == HEADSET_MIC) {
                    canvas.drawLines(new float[]{20.0f, 18.0f, 20.0f, 21.0f, 20.0f, 21.0f, 13.0f, 21.0f}, this.line);
                    break;
                }
                break;
        }
        canvas.restore();
    }

    private int shade(boolean z) {
        return z ? this.color : (this.color & 16777215) | (((Color.alpha(this.color) * SILENT) / HOTSPOT) << 24);
    }

    private void wifi(Canvas canvas) {
        // The arcs and dot span 4.95 to 20.9, so lift them to sit on the middle line.
        canvas.translate(0.0f, -0.9f);
        this.solid.setColor(shade(this.strength >= SIGNAL));
        Canvas canvas2 = canvas;
        canvas.drawCircle(12.0f, 18.6f, 2.3f, this.solid);
        this.line.setStrokeWidth(2.9f);
        float[] fArr = {6.9f, 12.6f};
        int[] iArr = {VIBRATE, DND};
        int i = 0;
        while (i < VIBRATE) {
            float f = fArr[i];
            this.line.setColor(shade(this.strength >= iArr[i]));
            canvas2.drawArc(new RectF(12.0f - f, 19.0f - f, f + 12.0f, f + 19.0f), 224.0f, 92.0f, false, this.line);
            i += SIGNAL;
            canvas2 = canvas;
        }
        if (this.warning) {
            exclamation(canvas);
        }
    }

    private void signal(Canvas canvas) {
        this.line.setStrokeWidth(3.5f);
        float[] fArr = {15.5f, 12.5f, 9.0f, 5.5f};
        int i = 0;
        while (i < DND) {
            this.line.setColor(shade(this.strength > i));
            float f = (i * 5.85f) + 3.2f;
            canvas.drawLine(f, 18.8f, f, fArr[i], this.line);
            i += SIGNAL;
        }
        if (this.warning) {
            exclamation(canvas);
        }
    }

    private void exclamation(Canvas canvas) {
        canvas.drawCircle(20.5f, 17.5f, 5.0f, this.clear);
        this.solid.setColor(this.color);
        canvas.drawRoundRect(19.4f, 13.8f, 21.6f, 18.4f, 1.1f, 1.1f, this.solid);
        canvas.drawCircle(20.5f, 21.0f, 1.3f, this.solid);
    }

    private void vibrate(Canvas canvas) {
        canvas.drawRoundRect(6.6f, 1.2f, 17.4f, 22.8f, 2.8f, 2.8f, this.solid);
        canvas.drawRect(7.9f, 4.8f, 16.1f, 18.4f, this.clear);
        canvas.drawRoundRect(9.8f, 2.5f, 13.6f, 3.6f, 0.55f, 0.55f, this.clear);
        canvas.drawCircle(15.2f, 3.05f, 0.65f, this.clear);
        canvas.drawRoundRect(10.1f, 19.6f, 13.9f, 21.6f, 1.0f, 1.0f, this.clear);
        canvas.drawCircle(8.6f, 20.6f, 0.5f, this.clear);
        canvas.drawCircle(15.4f, 20.6f, 0.5f, this.clear);
        this.line.setStrokeWidth(1.8f);
        canvas.drawLine(3.8f, 8.0f, 3.8f, 16.0f, this.line);
        canvas.drawLine(20.2f, 8.0f, 20.2f, 16.0f, this.line);
        canvas.drawLine(1.0f, 10.2f, 1.0f, 13.8f, this.line);
        canvas.drawLine(23.0f, 10.2f, 23.0f, 13.8f, this.line);
    }

    private void silent(Canvas canvas) {
        Path path = new Path();
        path.moveTo(6.5f, 16.5f);
        path.lineTo(6.5f, 10.5f);
        path.cubicTo(6.5f, 3.2f, 17.5f, 3.2f, 17.5f, 10.5f);
        path.lineTo(17.5f, 16.5f);
        canvas.drawPath(path, this.line);
        canvas.drawLine(4.5f, 16.8f, 19.5f, 16.8f, this.line);
        canvas.drawLine(10.5f, 20.5f, 13.5f, 20.5f, this.line);
        this.clear.setStrokeWidth(5.6f);
        canvas.drawLine(3.5f, 3.5f, 20.5f, 20.5f, this.clear);
        canvas.drawLine(3.5f, 3.5f, 20.5f, 20.5f, this.line);
    }

    private void bluetooth(Canvas canvas) {
        Path path = new Path();
        path.moveTo(7.0f, 7.5f);
        path.lineTo(16.8f, 16.6f);
        path.lineTo(12.0f, 21.0f);
        path.lineTo(12.0f, 3.0f);
        path.lineTo(16.8f, 7.4f);
        path.lineTo(7.0f, 16.5f);
        canvas.drawPath(path, this.line);
        if (this.kind == BLUETOOTH_CONNECTED) {
            canvas.drawCircle(4.2f, 12.0f, 1.6f, this.solid);
            canvas.drawCircle(19.8f, 12.0f, 1.6f, this.solid);
        }
    }

    private void airplane(Canvas canvas) {
        float[] fArr = {21.5f, 16.0f, 21.5f, 14.0f, 13.5f, 9.0f, 13.5f, 3.5f, 12.0f, 2.0f, 10.5f, 3.5f, 10.5f, 9.0f, 2.5f, 14.0f, 2.5f, 16.0f, 10.5f, 13.5f, 10.5f, 19.0f, 8.5f, 20.5f, 8.5f, 22.0f, 12.0f, 21.0f, 15.5f, 22.0f, 15.5f, 20.5f, 13.5f, 19.0f, 13.5f, 13.5f};
        Path path = new Path();
        path.moveTo(fArr[0], fArr[SIGNAL]);
        for (int i = VIBRATE; i < 36; i += VIBRATE) {
            path.lineTo(fArr[i], fArr[i + SIGNAL]);
        }
        path.close();
        this.line.setStrokeWidth(0.8f);
        canvas.drawPath(path, this.solid);
        canvas.drawPath(path, this.line);
    }

    private void alarm(Canvas canvas) {
        canvas.drawCircle(12.0f, 13.0f, 7.6f, this.line);
        canvas.drawLines(new float[]{12.0f, 9.5f, 12.0f, 13.0f, 12.0f, 13.0f, 14.6f, 14.8f}, this.line);
        canvas.drawLine(3.0f, 6.6f, 6.2f, 3.6f, this.line);
        canvas.drawLine(21.0f, 6.6f, 17.8f, 3.6f, this.line);
    }

    @Override // android.graphics.drawable.Drawable
    public void setTintList(ColorStateList colorStateList) {
        this.color = colorStateList == null ? -1 : colorStateList.getColorForState(getState(), colorStateList.getDefaultColor());
        invalidateSelf();
    }

    @Override // android.graphics.drawable.Drawable
    public void setAlpha(int i) {
        this.alpha = i;
        invalidateSelf();
    }

    @Override // android.graphics.drawable.Drawable
    public void setColorFilter(ColorFilter colorFilter) {
        this.line.setColorFilter(colorFilter);
        this.solid.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override // android.graphics.drawable.Drawable
    public int getOpacity() {
        return -3;
    }
}
