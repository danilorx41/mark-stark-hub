package com.danilo.starkgamehub;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/**
 * Animated M.A.R.K splash screen.
 *
 * Two diagonal graphite panels, split by a slanted seam with a
 * small arc reactor in the center, slide apart like a door opening
 * and reveal the Superior Iron Man in black and white, with a slow
 * zoom, "STARK HUB" coming in at the top and "M.A.R.K" below.
 * Lasts ~3s and runs on every app launch; a tap fades it out
 * gradually (the caller does the fade; a second tap finishes it).
 * Drawn natively on Canvas, no external library.
 */
public class SplashView extends View {

    /** Total choreography time until the final fade (caller's job). */
    static final long TOTAL_MS = 3050L;

    // Timeline (ms since the start).
    private static final long SEAM_GLOW_END = 500L;    // seam lights up
    private static final long DOORS_START = 420L;      // doors start
    private static final long DOORS_END = 1750L;       // doors open
    private static final long TITLE_START = 1250L;     // STARK HUB comes in
    private static final long TITLE_END = 2150L;
    private static final long MARK_START = 1700L;      // M.A.R.K comes in
    private static final long MARK_END = 2350L;

    private final Bitmap art;
    private final Runnable onSkip;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(
            Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();

    private long startAt = -1L;
    private boolean finished = false;

    public SplashView(Context context, Bitmap art, Runnable onSkip) {
        super(context);
        this.art = art;
        this.onSkip = onSkip;
        setClickable(true);
        setFocusable(true);
        setContentDescription("Abertura Stark Hub");
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startAt = SystemClock.uptimeMillis();
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        finished = true;
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN && onSkip != null) {
            onSkip.run();
            return true;
        }
        return super.onTouchEvent(event);
    }

    // ------------------------------------------------------------ time

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private static float segment(long t, long start, long end) {
        if (end <= start) return t >= end ? 1f : 0f;
        return clamp01((t - start) / (float) (end - start));
    }

    private static float easeInOutCubic(float v) {
        return v < 0.5f ? 4f * v * v * v
                : 1f - (float) Math.pow(-2f * v + 2f, 3) / 2f;
    }

    private static float easeOutCubic(float v) {
        return 1f - (float) Math.pow(1f - v, 3);
    }

    // ------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        long now = SystemClock.uptimeMillis();
        if (startAt < 0L) startAt = now;
        long t = now - startAt;

        canvas.drawColor(Color.BLACK);
        drawArt(canvas, w, h, t);
        drawTitle(canvas, w, h, t);
        drawDoors(canvas, w, h, t);

        if (!finished && t < TOTAL_MS + 600L) {
            postInvalidateOnAnimation();
        }
    }

    /**
     * B&W art: enlarged, darkened background filling the screen (ambience)
     * and the full artwork on top, without cropping the face, slow zoom.
     */
    private void drawArt(Canvas canvas, int w, int h, long t) {
        if (art == null || art.isRecycled()) return;
        float reveal = easeOutCubic(segment(t, DOORS_START, TOTAL_MS));
        float zoom = 1.07f - 0.05f * reveal; // Light Ken Burns: moves in and settles

        // Ambient background: artwork covering the screen, heavily darkened.
        drawBitmapCover(canvas, w, h, 1.15f);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(Color.argb(148, 0, 0, 0));
        canvas.drawRect(0, 0, w, h, paint);

        // Full main artwork (fit), centered slightly above the middle.
        float artRatio = art.getWidth() / (float) art.getHeight();
        float boxW = w;
        float boxH = h * 0.86f;
        float drawW = boxW;
        float drawH = drawW / artRatio;
        if (drawH > boxH) {
            drawH = boxH;
            drawW = drawH * artRatio;
        }
        float cx = w / 2f;
        float cy = h * 0.50f;
        float dw = drawW * zoom;
        float dh = drawH * zoom;
        dstRect.set(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f);

        // Soft halo behind the artwork, to fill the empty bands.
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, cy, Math.max(dw, dh) * 0.72f,
                Color.argb(52, 200, 225, 255), Color.TRANSPARENT,
                Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, Math.max(dw, dh) * 0.72f, paint);
        paint.setShader(null);

        // Soft shadow behind the artwork.
        paint.setColor(Color.argb(160, 0, 0, 0));
        float shadow = Math.min(w, h) * 0.012f;
        canvas.drawRect(dstRect.left + shadow, dstRect.top + shadow * 1.6f,
                dstRect.right + shadow, dstRect.bottom + shadow * 1.6f, paint);

        srcRect.set(0, 0, art.getWidth(), art.getHeight());
        bitmapPaint.setAlpha(255);
        canvas.drawBitmap(art, srcRect, dstRect, bitmapPaint);

        // Thin frame over the artwork.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, w * 0.0016f));
        paint.setColor(Color.argb(90, 255, 255, 255));
        canvas.drawRect(dstRect, paint);
        float tick = Math.min(w, h) * 0.045f;
        paint.setStrokeWidth(Math.max(2f, w * 0.004f));
        paint.setColor(Color.argb(170, 255, 255, 255));
        canvas.drawLine(dstRect.left, dstRect.top + tick, dstRect.left, dstRect.top, paint);
        canvas.drawLine(dstRect.left, dstRect.top, dstRect.left + tick, dstRect.top, paint);
        canvas.drawLine(dstRect.right - tick, dstRect.top, dstRect.right, dstRect.top, paint);
        canvas.drawLine(dstRect.right, dstRect.top, dstRect.right, dstRect.top + tick, paint);
        canvas.drawLine(dstRect.left, dstRect.bottom - tick, dstRect.left, dstRect.bottom, paint);
        canvas.drawLine(dstRect.left, dstRect.bottom, dstRect.left + tick, dstRect.bottom, paint);
        canvas.drawLine(dstRect.right - tick, dstRect.bottom, dstRect.right, dstRect.bottom, paint);
        canvas.drawLine(dstRect.right, dstRect.bottom - tick, dstRect.right, dstRect.bottom, paint);
        paint.setStyle(Paint.Style.FILL);

        // Gradients so the title and M.A.R.K read well.
        float topH = h * 0.30f;
        paint.setShader(new LinearGradient(0, 0, 0, topH,
                Color.argb(215, 0, 0, 0), Color.TRANSPARENT,
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, topH, paint);
        float botH = h * 0.24f;
        paint.setShader(new LinearGradient(0, h - botH, 0, h,
                Color.TRANSPARENT, Color.argb(225, 0, 0, 0),
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, h - botH, w, h, paint);
        paint.setShader(null);
    }

    private void drawBitmapCover(Canvas canvas, int w, int h, float extra) {
        float scale = Math.max(w / (float) art.getWidth(),
                h / (float) art.getHeight()) * extra;
        float dw = art.getWidth() * scale;
        float dh = art.getHeight() * scale;
        dstRect.set((w - dw) / 2f, (h - dh) / 2f,
                (w + dw) / 2f, (h + dh) / 2f);
        srcRect.set(0, 0, art.getWidth(), art.getHeight());
        bitmapPaint.setAlpha(255);
        canvas.drawBitmap(art, srcRect, dstRect, bitmapPaint);
    }

    /** "STARK HUB" at the top and "M.A.R.K" below, fading in. */
    private void drawTitle(Canvas canvas, int w, int h, long t) {
        boolean landscape = w > h;
        float unit = Math.min(w, h);

        float titleP = easeOutCubic(segment(t, TITLE_START, TITLE_END));
        if (titleP > 0f) {
            float size = unit * (landscape ? 0.16f : 0.135f);
            textPaint.setTypeface(Typeface.create(
                    "sans-serif-condensed", Typeface.BOLD));
            textPaint.setTextSize(size);
            // Spacing tightens as it comes in: cover-settling effect.
            textPaint.setLetterSpacing(0.34f - 0.27f * titleP);
            String title = "STARK HUB";
            float tw = textPaint.measureText(title);
            if (tw > w * 0.92f) {
                size *= (w * 0.92f) / tw;
                textPaint.setTextSize(size);
                tw = textPaint.measureText(title);
            }
            float baseY = h * (landscape ? 0.20f : 0.115f)
                    + (1f - titleP) * unit * 0.035f;
            textPaint.setColor(Color.WHITE);
            textPaint.setAlpha((int) (255 * titleP));
            textPaint.setShadowLayer(unit * 0.012f, 0, unit * 0.006f,
                    Color.argb(200, 0, 0, 0));
            textPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(title, w / 2f, baseY, textPaint);
            textPaint.clearShadowLayer();

            // Thin line under the title, opening from the center.
            float lineW = tw * 0.62f * titleP;
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            paint.setColor(Color.argb((int) (190 * titleP), 255, 255, 255));
            float lineY = baseY + size * 0.34f;
            canvas.drawRect(w / 2f - lineW / 2f, lineY,
                    w / 2f + lineW / 2f,
                    lineY + Math.max(1.5f, unit * 0.0035f), paint);
        }

        float markP = easeOutCubic(segment(t, MARK_START, MARK_END));
        if (markP > 0f) {
            float size = unit * (landscape ? 0.055f : 0.05f);
            textPaint.setTypeface(Typeface.create(
                    "sans-serif-condensed", Typeface.BOLD));
            textPaint.setTextSize(size);
            textPaint.setLetterSpacing(0.42f - 0.12f * markP);
            textPaint.setColor(Color.WHITE);
            textPaint.setAlpha((int) (235 * markP));
            textPaint.setShadowLayer(unit * 0.008f, 0, unit * 0.004f,
                    Color.argb(200, 0, 0, 0));
            textPaint.setTextAlign(Paint.Align.CENTER);
            float baseY = h * (landscape ? 0.93f : 0.945f)
                    + (1f - markP) * unit * 0.02f;
            canvas.drawText("M.A.R.K", w / 2f, baseY, textPaint);
            textPaint.clearShadowLayer();
        }
        textPaint.setAlpha(255);
    }

    /**
     * The two diagonal doors. The seam runs from (0.63w, 0) to (0.37w, h);
     * each panel slides perpendicular to the seam, one up-left and the
     * other down-right, like a door opening diagonally.
     */
    private void drawDoors(Canvas canvas, int w, int h, long t) {
        float open = easeInOutCubic(segment(t, DOORS_START, DOORS_END));
        if (open >= 1f) return;

        float seamTopX = w * 0.68f;
        float seamBotX = w * 0.32f;
        // Seam direction and its perpendicular (opening direction).
        float dx = seamBotX - seamTopX;
        float dy = h;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        float px = dy / len;   // perpendicular pointing right-up
        float py = -dx / len;
        float travel = (Math.max(seamTopX, w - seamBotX) / Math.max(px, 0.35f)) * 1.12f * open;

        float glow = easeOutCubic(segment(t, 0L, SEAM_GLOW_END))
                * (1f - open * 0.85f);

        // Left panel (exits left-down) and right one (right-up).
        drawPanel(canvas, w, h,
                new float[]{0, 0, seamTopX, 0, seamBotX, h, 0, h},
                -px * travel, -py * travel, true, glow);
        drawPanel(canvas, w, h,
                new float[]{seamTopX, 0, w, 0, w, h, seamBotX, h},
                px * travel, py * travel, false, glow);

        // Seam glow while the doors still touch/separate.
        if (glow > 0.02f) {
            float offLx = -px * travel;
            float offLy = -py * travel;
            float offRx = px * travel;
            float offRy = py * travel;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            // Wide, faint halo on both sides of the seam.
            paint.setStrokeWidth(Math.min(w, h) * 0.028f);
            paint.setColor(Color.argb((int) (38 * glow), 190, 230, 255));
            canvas.drawLine(seamTopX + offLx, offLy,
                    seamBotX + offLx, h + offLy, paint);
            canvas.drawLine(seamTopX + offRx, offRy,
                    seamBotX + offRx, h + offRy, paint);
            // Bright seam line.
            paint.setStrokeWidth(Math.max(1.5f, Math.min(w, h) * 0.004f));
            paint.setColor(Color.argb((int) (235 * glow), 235, 248, 255));
            canvas.drawLine(seamTopX + offLx, offLy,
                    seamBotX + offLx, h + offLy, paint);
            canvas.drawLine(seamTopX + offRx, offRy,
                    seamBotX + offRx, h + offRy, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        // Arc reactor at the seam's center: lights up, then fades as it opens.
        float reactorA = easeOutCubic(segment(t, 80L, SEAM_GLOW_END))
                * (1f - segment(t, DOORS_START, DOORS_START + 650L));
        if (reactorA > 0.02f) {
            float cx = (seamTopX + seamBotX) / 2f;
            float cy = h / 2f;
            float r = Math.min(w, h) * 0.075f;
            float pulse = 1f + 0.06f * (float) Math.sin(t / 160.0);
            drawReactor(canvas, cx, cy, r * pulse, reactorA);
        }
    }

    private void drawPanel(Canvas canvas, int w, int h, float[] pts,
                           float offX, float offY, boolean left, float glow) {
        path.reset();
        path.moveTo(pts[0] + offX, pts[1] + offY);
        for (int i = 2; i < pts.length; i += 2) {
            path.lineTo(pts[i] + offX, pts[i + 1] + offY);
        }
        path.close();

        // Graphite with a diagonal gradient, one side slightly lighter.
        int c1 = left ? Color.parseColor("#26282E") : Color.parseColor("#1B1C21");
        int c2 = left ? Color.parseColor("#131418") : Color.parseColor("#0C0D10");
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(offX, offY, w + offX, h + offY,
                c1, c2, Shader.TileMode.CLAMP));
        canvas.drawPath(path, paint);
        paint.setShader(null);

        // Thin diagonal stripes clipped to the panel (brushed metal).
        canvas.save();
        canvas.clipPath(path);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, Math.min(w, h) * 0.0018f));
        paint.setColor(Color.argb(26, 255, 255, 255));
        float step = Math.min(w, h) * 0.09f;
        for (float x = -h; x < w + h; x += step) {
            canvas.drawLine(x + offX, offY, x + h * 0.42f + offX, h + offY, paint);
        }
        // Inner shadow along the seam, to give the door depth.
        float seamTopX = w * 0.68f + offX;
        float seamBotX = w * 0.32f + offX;
        paint.setStrokeWidth(Math.min(w, h) * 0.05f);
        paint.setColor(Color.argb(90, 0, 0, 0));
        canvas.drawLine(seamTopX, offY, seamBotX, h + offY, paint);
        canvas.restore();

        // Detail line parallel to the seam, inside the panel.
        float inset = (left ? -1f : 1f) * Math.min(w, h) * 0.055f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, Math.min(w, h) * 0.0022f));
        paint.setColor(Color.argb(56, 255, 255, 255));
        canvas.drawLine(seamTopX + inset, offY, seamBotX + inset, h + offY, paint);

        // Bright seam edge of this panel.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.5f, Math.min(w, h) * 0.0035f));
        paint.setColor(Color.argb(
                (int) (120 + 110 * glow), 220, 232, 245));
        canvas.drawLine(seamTopX, offY, seamBotX, h + offY, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** Simple arc reactor: halo, ring, core and radial strokes. */
    private void drawReactor(Canvas canvas, float cx, float cy, float r,
                             float alpha) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, cy, r * 2.6f,
                Color.argb((int) (88 * alpha), 190, 230, 255),
                Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r * 2.6f, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(r * 0.16f);
        paint.setColor(Color.argb((int) (245 * alpha), 240, 250, 255));
        canvas.drawCircle(cx, cy, r, paint);
        paint.setStrokeWidth(r * 0.10f);
        paint.setColor(Color.argb((int) (200 * alpha), 200, 232, 255));
        canvas.drawCircle(cx, cy, r * 0.62f, paint);

        // Radial strokes between the rings.
        paint.setStrokeWidth(r * 0.09f);
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5.0;
            float x1 = cx + (float) Math.cos(a) * r * 0.68f;
            float y1 = cy + (float) Math.sin(a) * r * 0.68f;
            float x2 = cx + (float) Math.cos(a) * r * 0.92f;
            float y2 = cy + (float) Math.sin(a) * r * 0.92f;
            canvas.drawLine(x1, y1, x2, y2, paint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb((int) (255 * alpha), 245, 252, 255));
        canvas.drawCircle(cx, cy, r * 0.34f, paint);
    }
}
