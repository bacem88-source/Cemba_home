package com.bacem.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/** Animated equalizer bars for the radio screen: a row of vertical bars
 *  that bounce while the station plays and go flat when paused. Pure
 *  canvas drawing, no assets. */
public class EqView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler handler = new Handler();
    private final int bars = 24;
    private final float[] phase = new float[bars];
    private final float[] speed = new float[bars];
    private boolean running = false;
    private long startMs = 0;
    private int barColor = 0xFFFFD200;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running || getVisibility() != VISIBLE) return;
            invalidate();
            handler.postDelayed(this, 80);
        }
    };

    public EqView(Context c) { super(c); init(); }
    public EqView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        paint.setColor(barColor);
        java.util.Random r = new java.util.Random();
        for (int i = 0; i < bars; i++) {
            phase[i] = r.nextFloat() * 6.28f;
            speed[i] = 0.10f + r.nextFloat() * 0.14f;
        }
    }

    public void setBarColor(int c) { barColor = c; paint.setColor(c); invalidate(); }

    public void start() {
        if (running) return;
        running = true;
        startMs = SystemClock.uptimeMillis();
        if (getVisibility() == VISIBLE) handler.post(tick);
    }

    public void stop() {
        running = false;
        handler.removeCallbacks(tick);
        invalidate();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) {
            if (running) { handler.removeCallbacks(tick); handler.post(tick); }
        } else {
            handler.removeCallbacks(tick);
        }
    }

    @Override protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float gap = 6f;
        float bw = (w - gap * (bars - 1)) / bars;
        if (bw < 2f) bw = 2f;
        long t = SystemClock.uptimeMillis() - startMs;
        for (int i = 0; i < bars; i++) {
            float frac;
            if (running) {
                // Bounce: a sine wave per bar plus a slow swell, so the
                // bars look alive rather than marching in step.
                double s = Math.sin(t * speed[i] + phase[i]);
                double swell = 0.5 + 0.5 * Math.sin(t * 0.002 + i * 0.35);
                frac = (float) (0.25 + 0.75 * Math.abs(s) * (0.5 + 0.5 * swell));
            } else {
                frac = 0.12f;
            }
            float bh = h * frac;
            float x = i * (bw + gap);
            float top = h - bh;
            cv.drawRect(x, top, x + bw, h, paint);
        }
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stop();
    }
}
