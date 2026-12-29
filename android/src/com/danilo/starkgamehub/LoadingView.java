package com.danilo.starkgamehub;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/**
 * Calm loading screen for the GameHub automatic opening.
 *
 * It covers the scramble (home screen -> shortcut -> GameHub -> Play)
 * with the black-and-white Superior Iron Man artwork breathing slowly:
 * a very light breathing zoom, a slow arc-reactor glow and
 * "Abrindo {jogo}…" ("Opening {game}…") underneath. No frantic spinner.
 * A simple tap only shows the exit hint; holding (long-press) cancels;
 * on failure it shows a short message and a "Fechar" (Close) button.
 * GameHubAutoService shows/hides it, in a TYPE_ACCESSIBILITY_OVERLAY
 * window over the launcher/GameHub.
 */
public class LoadingView extends View {

    interface Listener {
        /** Long-press: cancel the opening and take the screen down. */
        void onCancelRequested();
        /** "Fechar" (Close) button on the failure screen. */
        void onCloseRequested();
    }

    private static final long LONG_PRESS_MS = 650L;
    private static final long HINT_MS = 2600L;

    private final Bitmap art;
    private final Listener listener;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(
            Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();
    private final RectF closeRect = new RectF();

    private String gameName = "";
    private boolean failed = false;
    private String failTitle = "";
    private String failSub = "";

    private long startAt = -1L;
    private long hintUntil = 0L;
    private boolean stopped = false;

    private float downX = 0f;
    private float downY = 0f;
    private boolean downActive = false;
    private boolean longPressFired = false;
    private final Runnable longPressRunnable = new Runnable() {
        @Override public void run() {
            if (downActive && !longPressFired) {
                longPressFired = true;
                if (listener != null) listener.onCancelRequested();
            }
        }
    };

    public LoadingView(Context context, Bitmap art, Listener listener) {
        super(context);
        this.art = art;
        this.listener = listener;
        setClickable(true);
        setContentDescription("Abrindo jogo");
    }

    void setGameName(String name) {
        gameName = name != null ? name.trim() : "";
        failed = false;
        failTitle = "";
        failSub = "";
        hintUntil = 0L;
        setContentDescription("Abrindo " + gameName);
        invalidate();
    }

    void setFailed(String title, String sub) {
        failed = true;
        failTitle = title != null ? title : "";
        failSub = sub != null ? sub : "";
        setContentDescription(failTitle);
        invalidate();
    }

    boolean isFailed() {
        return failed;
    }

    /** Stops the animation loop (before removing the window). */
    void stopAnimating() {
        stopped = true;
        removeCallbacks(longPressRunnable);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        stopped = false;
        startAt = SystemClock.uptimeMillis();
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopped = true;
        removeCallbacks(longPressRunnable);
        super.onDetachedFromWindow();
    }

    // ------------------------------------------------------------ touch

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float density = getResources().getDisplayMetrics().density;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downActive = true;
                longPressFired = false;
                downX = event.getX();
                downY = event.getY();
                removeCallbacks(longPressRunnable);
                postDelayed(longPressRunnable, LONG_PRESS_MS);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (downActive
                        && Math.hypot(event.getX() - downX,
                                event.getY() - downY) > 24f * density) {
                    // Dragged: neither a long-press nor a simple tap.
                    downActive = false;
                    removeCallbacks(longPressRunnable);
                }
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPressRunnable);
                if (downActive && !longPressFired) {
                    if (failed && closeRect.contains(
                            event.getX(), event.getY())) {
                        if (listener != null) listener.onCloseRequested();
                    } else if (!failed) {
                        // A simple tap does not close by accident: only the hint.
                        hintUntil = SystemClock.uptimeMillis() + HINT_MS;
                        invalidate();
                    }
                }
                downActive = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPressRunnable);
                downActive = false;
                return true;
            default:
                return true;
        }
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

        canvas.drawColor(Color.parseColor("#0B0C0F"));
        drawArt(canvas, w, h, t);
        drawBottom(canvas, w, h, t, now);

        if (!stopped) postInvalidateOnAnimation();
    }

    /**
     * Black-and-white artwork: dimmed ambient background + the whole
     * artwork breathing (slow sine scale, ~6.4s period), without
     * cropping the face.
     */
    private void drawArt(Canvas canvas, int w, int h, long t) {
        boolean landscape = w > h;
        if (art != null && !art.isRecycled()) {
            drawBitmapCover(canvas, w, h, 1.12f);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            paint.setColor(Color.argb(165, 0, 0, 0));
            canvas.drawRect(0, 0, w, h, paint);

            float breathe = 1f + 0.016f
                    * (float) Math.sin(t * 2.0 * Math.PI / 6400.0);
            float artRatio = art.getWidth() / (float) art.getHeight();
            float boxW = w * (landscape ? 0.62f : 1f);
            float boxH = h * (landscape ? 0.96f : 0.80f);
            float drawW = boxW;
            float drawH = drawW / artRatio;
            if (drawH > boxH) {
                drawH = boxH;
                drawW = drawH * artRatio;
            }
            float cx = w / 2f;
            float cy = h * (landscape ? 0.48f : 0.44f);
            float dw = drawW * breathe;
            float dh = drawH * breathe;
            dstRect.set(cx - dw / 2f, cy - dh / 2f,
                    cx + dw / 2f, cy + dh / 2f);

            // Halo breathing along, very faint.
            float glow = 0.5f + 0.5f
                    * (float) Math.sin(t * 2.0 * Math.PI / 6400.0 - 0.6);
            paint.setShader(new RadialGradient(cx, cy,
                    Math.max(dw, dh) * 0.72f,
                    Color.argb((int) (34 + 30 * glow), 200, 225, 255),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, Math.max(dw, dh) * 0.72f, paint);
            paint.setShader(null);

            paint.setColor(Color.argb(150, 0, 0, 0));
            float shadow = Math.min(w, h) * 0.012f;
            canvas.drawRect(dstRect.left + shadow,
                    dstRect.top + shadow * 1.6f,
                    dstRect.right + shadow,
                    dstRect.bottom + shadow * 1.6f, paint);

            srcRect.set(0, 0, art.getWidth(), art.getHeight());
            bitmapPaint.setAlpha(255);
            canvas.drawBitmap(art, srcRect, dstRect, bitmapPaint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, w * 0.0016f));
            paint.setColor(Color.argb(80, 255, 255, 255));
            canvas.drawRect(dstRect, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        // Gradient at the bottom so the text reads well over the artwork.
        float botH = h * 0.34f;
        paint.setShader(new LinearGradient(0, h - botH, 0, h,
                Color.TRANSPARENT, Color.argb(232, 0, 0, 0),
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

    /** Reactor pulsing slowly + "Abrindo {jogo}…" ("Opening {game}…") (or the failure). */
    private void drawBottom(Canvas canvas, int w, int h, long t, long now) {
        float unit = Math.min(w, h);
        boolean landscape = w > h;
        float cx = w / 2f;

        // Arc reactor: slow glow and size pulse (~3.2s period).
        float pulse = 0.5f + 0.5f
                * (float) Math.sin(t * 2.0 * Math.PI / 3200.0);
        float reactorY = h * (landscape ? 0.80f : 0.845f);
        float r = unit * 0.030f * (1f + 0.10f * pulse);
        drawReactor(canvas, cx, reactorY, r, 0.55f + 0.45f * pulse);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(
                "sans-serif-condensed", Typeface.BOLD));
        textPaint.setShadowLayer(unit * 0.008f, 0, unit * 0.004f,
                Color.argb(200, 0, 0, 0));

        if (failed) {
            float size = unit * 0.052f;
            textPaint.setTextSize(size);
            textPaint.setLetterSpacing(0.02f);
            textPaint.setColor(Color.WHITE);
            textPaint.setAlpha(245);
            canvas.drawText(failTitle, cx,
                    h * (landscape ? 0.905f : 0.908f), textPaint);

            if (!failSub.isEmpty()) {
                textPaint.setTypeface(Typeface.create(
                        "sans-serif", Typeface.NORMAL));
                textPaint.setTextSize(unit * 0.034f);
                textPaint.setColor(Color.argb(255, 190, 195, 205));
                canvas.drawText(failSub, cx,
                        h * (landscape ? 0.945f : 0.942f), textPaint);
            }
            textPaint.clearShadowLayer();
            drawCloseButton(canvas, w, h, unit, landscape);
            return;
        }

        // Calm little dots: they light up one by one in a ~1.8s cycle.
        int dots = 1 + (int) ((t / 600L) % 3L);
        StringBuilder sb = new StringBuilder("Abrindo ");
        sb.append(gameName);
        for (int i = 0; i < dots; i++) sb.append('.');
        String text = sb.toString();

        float size = unit * 0.054f;
        textPaint.setTextSize(size);
        textPaint.setLetterSpacing(0.03f);
        float tw = textPaint.measureText(text);
        if (tw > w * 0.92f) {
            size *= (w * 0.92f) / tw;
            textPaint.setTextSize(size);
        }
        textPaint.setColor(Color.WHITE);
        textPaint.setAlpha(245);
        canvas.drawText(text, cx,
                h * (landscape ? 0.915f : 0.925f), textPaint);

        // Exit hint only after a tap (little text on screen).
        if (now < hintUntil) {
            float fade = Math.min(1f, (hintUntil - now) / 500f);
            textPaint.setTypeface(Typeface.create(
                    "sans-serif", Typeface.NORMAL));
            textPaint.setTextSize(unit * 0.032f);
            textPaint.setLetterSpacing(0f);
            textPaint.setColor(Color.argb(255, 190, 195, 205));
            textPaint.setAlpha((int) (230 * fade));
            canvas.drawText("Segure a tela ou aperte Voltar para cancelar",
                    cx, h * (landscape ? 0.962f : 0.965f), textPaint);
        }
        textPaint.clearShadowLayer();
        textPaint.setAlpha(255);
    }

    private void drawCloseButton(Canvas canvas, int w, int h,
                                 float unit, boolean landscape) {
        float bw = unit * 0.34f;
        float bh = unit * 0.085f;
        float cy = landscape ? h * 0.93f : h * 0.972f;
        // On failure the button sits in the bottom-right corner, clear of the text.
        float right = w - unit * 0.05f;
        closeRect.set(right - bw, h - unit * 0.04f - bh,
                right, h - unit * 0.04f);
        if (landscape) {
            closeRect.set(right - bw, cy - bh / 2f, right, cy + bh / 2f);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(Color.argb(235, 44, 46, 54));
        canvas.drawRoundRect(closeRect, bh / 2f, bh / 2f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, unit * 0.002f));
        paint.setColor(Color.argb(150, 255, 255, 255));
        canvas.drawRoundRect(closeRect, bh / 2f, bh / 2f, paint);
        paint.setStyle(Paint.Style.FILL);

        textPaint.setTypeface(Typeface.create(
                "sans-serif", Typeface.BOLD));
        textPaint.setTextSize(unit * 0.038f);
        textPaint.setLetterSpacing(0.04f);
        textPaint.setColor(Color.WHITE);
        textPaint.setAlpha(245);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = closeRect.centerY()
                - (fm.ascent + fm.descent) / 2f;
        canvas.drawText("Fechar", closeRect.centerX(), baseline, textPaint);
        textPaint.setAlpha(255);
    }

    /** Simple arc reactor, in the same drawing as the animated opening. */
    private void drawReactor(Canvas canvas, float cx, float cy, float r,
                             float alpha) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, cy, r * 2.8f,
                Color.argb((int) (70 * alpha), 190, 230, 255),
                Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r * 2.8f, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(r * 0.16f);
        paint.setColor(Color.argb((int) (245 * alpha), 240, 250, 255));
        canvas.drawCircle(cx, cy, r, paint);
        paint.setStrokeWidth(r * 0.10f);
        paint.setColor(Color.argb((int) (200 * alpha), 200, 232, 255));
        canvas.drawCircle(cx, cy, r * 0.62f, paint);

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
