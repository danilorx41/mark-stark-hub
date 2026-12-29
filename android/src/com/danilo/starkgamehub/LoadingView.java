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
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/**
 * Calm loading screen for the GameHub automatic opening.
 *
 * It covers the "scramble" (home screen -> shortcut -> GameHub ->
 * Play) with the black-and-white Superior Iron Man artwork breathing
 * slowly and "Abrindo {jogo}…" ("Opening {game}…") underneath. No
 * frantic spinner. A simple tap only shows the exit hint; holding
 * (long press) cancels; on failure, it shows a short message and a
 * Close button.
 *
 * v18 (real user test: "it doesn't fit well, a piece is missing"):
 * the geometry comes from LoadingLayout — backdrop with overscan
 * past the edges, whole uncropped artwork and a text block anchored
 * with a safe margin in portrait and landscape. GameHubAutoService
 * shows/hides it, in a TYPE_ACCESSIBILITY_OVERLAY window at the real
 * screen size.
 */
public class LoadingView extends View {

    interface Listener {
        /** Long press: cancel the opening and take the screen away. */
        void onCancelRequested();
        /** Close button on the failure screen. */
        void onCloseRequested();
        /** Copy-diagnostics button on the failure screen. */
        void onCopyDiagnosticRequested();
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
    private final RectF shadowRect = new RectF();
    private final RectF buttonRect = new RectF();
    private final Path clipPath = new Path();
    private android.graphics.Typeface boldTypeface = null;
    private android.graphics.Typeface normalTypeface = null;
    private RadialGradient vignetteGradient = null;
    private int vignetteW = 0;
    private int vignetteH = 0;

    private String gameName = "";
    private String statusText = "";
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
        // Opaque background from the first frame: no transparent pixel
        // showing the scramble underneath while the artwork draws.
        setBackgroundColor(Color.parseColor("#0B0C0F"));
    }

    void setGameName(String name) {
        gameName = name != null ? name.trim() : "";
        statusText = "";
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

    /**
     * Calm status line under the title (e.g. "Confirmando que
     * o jogo entrou…", "Confirming the game has started…"). Without
     * it, 10-20s of coverage look like a frozen screen. Only redraws
     * when it changes.
     */
    void setStatusText(String status) {
        String next = status != null ? status.trim() : "";
        if (next.equals(statusText)) return;
        statusText = next;
        invalidate();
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
        postInvalidateDelayed(33L);
    }

    @Override
    protected void onDetachedFromWindow() {
        stopped = true;
        removeCallbacks(longPressRunnable);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // Rotated mid-opening: redraw at the new size right away.
        invalidate();
    }

    // ------------------------------------------------------------ touch

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float density = getResources().getDisplayMetrics().density;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_POINTER_DOWN:
                downActive = false;
                removeCallbacks(longPressRunnable);
                return true;
            case MotionEvent.ACTION_DOWN:
                downActive = true;
                longPressFired = false;
                downX = event.getX();
                downY = event.getY();
                removeCallbacks(longPressRunnable);
                if (!failed) {
                    postDelayed(longPressRunnable, LONG_PRESS_MS);
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (downActive
                        && Math.hypot(event.getX() - downX,
                                event.getY() - downY) > 24f * density) {
                    downActive = false;
                    removeCallbacks(longPressRunnable);
                }
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPressRunnable);
                if (downActive && !longPressFired) {
                    LoadingLayout layout = layout();
                    if (failed && layout.copyContains(
                            event.getX(), event.getY())) {
                        if (listener != null) {
                            listener.onCopyDiagnosticRequested();
                        }
                    } else if (failed && layout.closeContains(
                            event.getX(), event.getY())) {
                        if (listener != null) listener.onCloseRequested();
                    } else if (!failed) {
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

    private LoadingLayout layout() {
        float ratio = art != null && !art.isRecycled()
                && art.getHeight() > 0
                ? art.getWidth() / (float) art.getHeight() : 0.87f;
        return LoadingLayout.compute(getWidth(), getHeight(), ratio, failed);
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
        LoadingLayout layout = layout();

        drawBackdrop(canvas, layout);
        drawArt(canvas, layout, t);
        drawBottom(canvas, layout, t, now);

        // ~30fps is enough for the calm breathing/pulse and saves CPU/GPU
        // (and heat) while the game compiles underneath.
        if (!stopped) postInvalidateDelayed(33L);
    }

    /**
     * Graphite/black backdrop covering the whole screen + overscan,
     * with the artwork enlarged and heavily darkened as ambience and
     * a soft vignette. This is what guarantees "no missing piece"
     * at the edges.
     */
    private void drawBackdrop(Canvas canvas, LoadingLayout layout) {
        float o = layout.overscan;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(Color.parseColor("#0B0C0F"));
        canvas.drawRect(-o, -o, layout.width + o, layout.height + o, paint);

        if (art != null && !art.isRecycled()) {
            float scale = Math.max((layout.width + o * 2) / art.getWidth(),
                    (layout.height + o * 2) / art.getHeight()) * 1.08f;
            float dw = art.getWidth() * scale;
            float dh = art.getHeight() * scale;
            dstRect.set((layout.width - dw) / 2f,
                    (layout.height - dh) / 2f,
                    (layout.width + dw) / 2f,
                    (layout.height + dh) / 2f);
            srcRect.set(0, 0, art.getWidth(), art.getHeight());
            bitmapPaint.setAlpha(70);
            canvas.drawBitmap(art, srcRect, dstRect, bitmapPaint);
            bitmapPaint.setAlpha(255);
            paint.setColor(Color.argb(150, 5, 6, 9));
            canvas.drawRect(-o, -o, layout.width + o,
                    layout.height + o, paint);
        }

        // Vignette: darker edges, breathing center.
        if (vignetteGradient == null
                || vignetteW != (int) layout.width
                || vignetteH != (int) layout.height) {
            vignetteW = (int) layout.width;
            vignetteH = (int) layout.height;
            float radius = Math.max(layout.width, layout.height)
                    * 0.78f;
            vignetteGradient = new RadialGradient(
                    layout.width / 2f, layout.height * 0.42f, radius,
                    Color.TRANSPARENT, Color.argb(190, 0, 0, 0),
                    Shader.TileMode.CLAMP);
        }
        paint.setShader(vignetteGradient);
        canvas.drawRect(-o, -o, layout.width + o, layout.height + o, paint);
        paint.setShader(null);
    }

    /** Whole artwork, with gentle breathing, rounded corners and frame. */
    private void drawArt(Canvas canvas, LoadingLayout layout, long t) {
        if (art == null || art.isRecycled()) return;
        float breathe = 1f + 0.012f
                * (float) Math.sin(t * 2.0 * Math.PI / 6400.0);
        float cx = (layout.artLeft + layout.artRight) / 2f;
        float cy = (layout.artTop + layout.artBottom) / 2f;
        float dw = (layout.artRight - layout.artLeft) * breathe;
        float dh = (layout.artBottom - layout.artTop) * breathe;
        dstRect.set(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f);

        // Calm halo behind the artwork.
        float glow = 0.5f + 0.5f
                * (float) Math.sin(t * 2.0 * Math.PI / 6400.0 - 0.6);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, cy,
                Math.max(dw, dh) * 0.74f,
                Color.argb((int) (30 + 26 * glow), 200, 225, 255),
                Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, Math.max(dw, dh) * 0.74f, paint);
        paint.setShader(null);

        // Soft offset shadow.
        paint.setColor(Color.argb(160, 0, 0, 0));
        float shadow = layout.unit * 0.014f;
        shadowRect.set(dstRect);
        shadowRect.offset(shadow * 0.6f, shadow);
        canvas.drawRoundRect(shadowRect, layout.artCorner,
                layout.artCorner, paint);

        // Artwork clipped to the rounded corners.
        int save = canvas.save();
        clipPath.reset();
        clipPath.addRoundRect(dstRect, layout.artCorner,
                layout.artCorner, Path.Direction.CW);
        canvas.clipPath(clipPath);
        srcRect.set(0, 0, art.getWidth(), art.getHeight());
        bitmapPaint.setAlpha(255);
        canvas.drawBitmap(art, srcRect, dstRect, bitmapPaint);
        // Very slow diagonal sheen sweeping across the artwork.
        float sweep = (float) ((t % 9000L) / 9000.0);
        float sx = dstRect.left - dw * 0.6f + sweep * dw * 2.2f;
        paint.setShader(new LinearGradient(sx, dstRect.top,
                sx + dw * 0.45f, dstRect.bottom,
                new int[]{Color.TRANSPARENT,
                        Color.argb(26, 255, 255, 255), Color.TRANSPARENT},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(dstRect, paint);
        paint.setShader(null);
        canvas.restoreToCount(save);

        // Thin frame.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, layout.unit * 0.0022f));
        paint.setColor(Color.argb(110, 255, 255, 255));
        canvas.drawRoundRect(dstRect, layout.artCorner,
                layout.artCorner, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** Slowly pulsing reactor + text (or failure + Close). */
    private void drawBottom(Canvas canvas, LoadingLayout layout,
                            long t, long now) {
        float cx = layout.width / 2f;

        // Gradient behind the block so the text reads well.
        float gradTop = layout.reactorCy - layout.unit * 0.10f;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, gradTop, 0,
                layout.height + layout.overscan,
                Color.TRANSPARENT, Color.argb(225, 0, 0, 0),
                Shader.TileMode.CLAMP));
        canvas.drawRect(-layout.overscan, gradTop,
                layout.width + layout.overscan,
                layout.height + layout.overscan, paint);
        paint.setShader(null);

        float pulse = 0.5f + 0.5f
                * (float) Math.sin(t * 2.0 * Math.PI / 3200.0);
        float r = layout.reactorR * (1f + 0.10f * pulse);
        drawReactor(canvas, layout.reactorCx, layout.reactorCy, r,
                0.55f + 0.45f * pulse);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setShadowLayer(layout.unit * 0.008f, 0,
                layout.unit * 0.004f, Color.argb(200, 0, 0, 0));

        if (failed) {
            drawFittedText(canvas, failTitle, cx, layout.titleBaseline,
                    layout.titleSize, layout.textMaxWidth, true,
                    Color.WHITE, 245);
            if (!failSub.isEmpty()) {
                drawFittedText(canvas, failSub, cx, layout.subBaseline,
                        layout.subSize, layout.textMaxWidth, false,
                        Color.argb(255, 190, 195, 205), 235);
            }
            textPaint.clearShadowLayer();
            drawButton(canvas, layout.copyLeft, layout.copyTop,
                    layout.copyRight, layout.copyBottom,
                    "Copiar diagnóstico", layout);
            drawButton(canvas, layout.closeLeft, layout.closeTop,
                    layout.closeRight, layout.closeBottom,
                    "Fechar", layout);
            return;
        }

        int dots = 1 + (int) ((t / 600L) % 3L);
        StringBuilder sb = new StringBuilder("Abrindo ");
        sb.append(gameName);
        for (int i = 0; i < dots; i++) sb.append('.');
        drawFittedText(canvas, sb.toString(), cx, layout.titleBaseline,
                layout.titleSize, layout.textMaxWidth, true,
                Color.WHITE, 245);

        if (now < hintUntil) {
            float fade = Math.min(1f, (hintUntil - now) / 500f);
            drawFittedText(canvas,
                    "Segure a tela ou aperte Voltar para cancelar",
                    cx, layout.subBaseline, layout.subSize,
                    layout.textMaxWidth, false,
                    Color.argb(255, 190, 195, 205), (int) (230 * fade));
        } else if (!statusText.isEmpty()) {
            drawFittedText(canvas, statusText, cx, layout.subBaseline,
                    layout.subSize, layout.textMaxWidth, false,
                    Color.argb(255, 190, 195, 205), 220);
        }
        textPaint.clearShadowLayer();
        textPaint.setAlpha(255);
    }

    private void drawFittedText(Canvas canvas, String text, float cx,
                                float baseline, float size, float maxWidth,
                                boolean bold, int color, int alpha) {
        if (text == null || text.isEmpty()) return;
        if (bold && boldTypeface == null) {
            boldTypeface = android.graphics.Typeface.create(
                    "sans-serif-condensed",
                    android.graphics.Typeface.BOLD);
        }
        if (!bold && normalTypeface == null) {
            normalTypeface = android.graphics.Typeface.create(
                    "sans-serif", android.graphics.Typeface.NORMAL);
        }
        textPaint.setTypeface(bold ? boldTypeface : normalTypeface);
        textPaint.setLetterSpacing(bold ? 0.03f : 0f);
        textPaint.setTextSize(size);
        float tw = textPaint.measureText(text);
        if (tw > maxWidth && tw > 0f) {
            textPaint.setTextSize(size * maxWidth / tw);
        }
        textPaint.setColor(color);
        textPaint.setAlpha(alpha);
        canvas.drawText(text, cx, baseline, textPaint);
    }

    private void drawButton(Canvas canvas, float left, float top,
                            float right, float bottom, String label,
                            LoadingLayout layout) {
        RectF rect = buttonRect;
        rect.set(left, top, right, bottom);
        float radius = rect.height() / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(Color.argb(240, 44, 46, 54));
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, layout.unit * 0.0025f));
        paint.setColor(Color.argb(170, 255, 255, 255));
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setStyle(Paint.Style.FILL);

        if (boldTypeface == null) {
            boldTypeface = android.graphics.Typeface.create(
                    "sans-serif-condensed",
                    android.graphics.Typeface.BOLD);
        }
        textPaint.setTypeface(boldTypeface);
        float size = layout.unit * 0.042f;
        textPaint.setTextSize(size);
        textPaint.setLetterSpacing(0.04f);
        float tw = textPaint.measureText(label);
        float maxW = rect.width() * 0.88f;
        if (tw > maxW && tw > 0f) {
            textPaint.setTextSize(size * maxW / tw);
        }
        textPaint.setColor(Color.WHITE);
        textPaint.setAlpha(245);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = rect.centerY() - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(label, rect.centerX(), baseline, textPaint);
        textPaint.setAlpha(255);
    }

    /** Simple arc reactor, same drawing as the animated opening. */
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
