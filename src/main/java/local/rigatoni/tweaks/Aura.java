package local.rigatoni.tweaks;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.drawable.Drawable;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.LinearInterpolator;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.WeakHashMap;

/** A glow around the battery pill for a couple of seconds after the charger goes in. */
final class Aura {
    private static final long DURATION = 2600;
    static int[] colors = Config.AURAS[0];
    private static final WeakHashMap<View, Boolean> PLUGGED = new WeakHashMap<>();
    private static final long STARTED_AT = SystemClock.uptimeMillis();

    static void onBattery(View meter) {
        boolean now;
        try {
            now = XposedHelpers.getBooleanField(meter, "mCharging");
        } catch (Throwable t) {
            Object state = XposedHelpers.getObjectField(meter, "mBatteryState");
            now = state != null && XposedHelpers.getBooleanField(state, "pluggedIn");
        }
        Boolean before = PLUGGED.put(meter, now);
        // Only a real change from unplugged counts, not the first report a new view gets.
        if (!now || before == null || before || SystemClock.uptimeMillis() - STARTED_AT < 10000) return;
        View icon = (View) XposedHelpers.getObjectField(meter, "mBatteryIconView");
        if (icon != null) waitFor(icon, 0);
    }

    /** Plugging in often wakes the screen, so give the icon a few seconds to be visible. */
    private static void waitFor(final View icon, final int tries) {
        icon.postDelayed(() -> {
            try {
                PowerManager power = icon.getContext().getSystemService(PowerManager.class);
                if (icon.isAttachedToWindow() && icon.isShown() && icon.getWidth() > 0 && power.isInteractive()) {
                    play(icon);
                } else if (tries < 25) {
                    waitFor(icon, tries + 1);
                }
            } catch (Throwable t) {
                XposedBridge.log(t);
            }
        }, tries == 0 ? 120 : 200);
    }

    private static void play(final View icon) {
        final View root = icon.getRootView();
        final Glow glow = new Glow(icon, root);
        glow.setBounds(0, 0, root.getWidth(), root.getHeight());
        root.getOverlay().add(glow);
        ValueAnimator animator = ValueAnimator.ofFloat(0, 1);
        animator.setDuration(DURATION);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            float t = (Float) a.getAnimatedValue();
            glow.t = t;
            glow.invalidateSelf();
            root.invalidate();
            // A quick pop in the first third.
            float pop = t < 0.3f ? (float) (Math.sin(t / 0.3f * Math.PI) * 0.16) : 0;
            icon.setScaleX(1 + pop);
            icon.setScaleY(1 + pop);
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                root.getOverlay().remove(glow);
                icon.setScaleX(1);
                icon.setScaleY(1);
            }
        });
        animator.start();
    }

    private static final class Glow extends Drawable {
        private final View icon, root;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix spin = new Matrix();
        private final int[] at = new int[2], origin = new int[2];
        float t;

        Glow(View icon, View root) {
            this.icon = icon;
            this.root = root;
        }

        @Override
        public void draw(Canvas canvas) {
            if (!icon.isShown()) return;
            icon.getLocationInWindow(at);
            root.getLocationInWindow(origin);
            float w = icon.getWidth() * icon.getScaleX(), h = icon.getHeight() * icon.getScaleY();
            float left = at[0] - origin[0], top = at[1] - origin[1];
            // The pill is the left 22 units of the drawable; the bolt takes the rest.
            RectF pill = new RectF(left, top, left + w, top + h);
            float unit = h / 12f, cx = pill.centerX(), cy = pill.centerY();

            float in = Math.min(1, t / 0.12f), out = Math.min(1, (1 - t) / 0.35f);
            float strength = in * out * out * (3 - 2 * out) * (0.8f + 0.2f * (float) Math.sin(t * Math.PI * 6));

            canvas.save();
            Path hole = new Path();
            hole.addRoundRect(pill.left, pill.top, pill.left + w * 22 / 27f, pill.bottom, 3.8f * unit, 3.8f * unit, Path.Direction.CW);
            canvas.clipOutPath(hole);

            SweepGradient sweep = new SweepGradient(cx, cy, Aura.colors, null);
            spin.setRotate(t * 540, cx, cy);
            sweep.setLocalMatrix(spin);
            paint.setShader(sweep);
            paint.setStyle(Paint.Style.STROKE);
            float reach = 7f * unit;
            int layers = 14;
            for (int i = 0; i < layers; i++) {
                float f = i / (float) layers, grow = f * reach;
                paint.setStrokeWidth(reach / layers * 1.6f);
                paint.setAlpha((int) (210 * strength * (1 - f) * (1 - f)));
                RectF ring = new RectF(pill);
                ring.inset(-grow, -grow);
                canvas.drawRoundRect(ring, 3.8f * unit + grow, 3.8f * unit + grow, paint);
            }

            // One shockwave off the pill as the cable goes in.
            float wave = t / 0.42f;
            if (wave < 1) {
                float eased = 1 - (1 - wave) * (1 - wave) * (1 - wave), grow = eased * 11 * unit;
                paint.setStrokeWidth(1.2f * unit * (1 - wave) + 1);
                paint.setAlpha((int) (230 * (1 - wave)));
                RectF ring = new RectF(pill);
                ring.inset(-grow, -grow * 0.55f);
                canvas.drawRoundRect(ring, ring.height() / 2, ring.height() / 2, paint);
            }

            // Sparks drifting away from it.
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 9; i++) {
                float life = (t * 1.35f) - i * 0.035f;
                if (life <= 0 || life >= 1) continue;
                double angle = i * 2.399 + 0.6;
                float far = (10 + 16 * (1 - (1 - life) * (1 - life))) * unit;
                float x = cx + (float) Math.cos(angle) * far, y = cy + (float) Math.sin(angle) * far * 0.5f;
                paint.setAlpha((int) (255 * (float) Math.sin(life * Math.PI)));
                canvas.drawCircle(x, y, (0.55f + 0.35f * (i % 3)) * unit * (1 - life * 0.6f), paint);
            }
            paint.setShader(null);
            canvas.restore();
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
