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
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/**
 * Fundo do Hub: skins escuras em cinza, desenhadas à mão (sem imagens de
 * terceiros). Animações leves, pausadas quando a tela não está visível.
 */
class BackgroundView extends View {

    static final String SKIN_GRAPHITE = "grafite";
    static final String SKIN_FOG = "nevoa";
    static final String SKIN_PARTICLES = "particulas";
    static final String SKIN_GRID = "grade";
    static final String SKIN_AURORA = "aurora";
    static final String SKIN_CUSTOM = "imagem";
    static final String SKIN_CUSTOM_PARTICLES = "imagem_particulas";

    private String skin = SKIN_GRAPHITE;
    private Bitmap customBitmap;
    // Mark 40: capa da seleção, reduzida para virar fundo desfocado.
    private Bitmap ambientBitmap;
    private boolean running = false;
    private long startTime = System.currentTimeMillis();

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect srcRect = new Rect();
    private final Rect dstRect = new Rect();

    // Partículas determinísticas (posições fixas, sobem devagar).
    private static final int PARTICLES = 70;
    private final float[] px = new float[PARTICLES];
    private final float[] py = new float[PARTICLES];
    private final float[] ps = new float[PARTICLES];
    private final float[] pr = new float[PARTICLES];

    BackgroundView(Context context) {
        super(context);
        Random rnd = new Random(42L);
        for (int i = 0; i < PARTICLES; i++) {
            px[i] = rnd.nextFloat();
            py[i] = rnd.nextFloat();
            ps[i] = 0.008f + rnd.nextFloat() * 0.02f; // fração da altura por segundo
            pr[i] = 1.2f + rnd.nextFloat() * 2.4f;
        }
    }

    void setAmbient(Bitmap source) {
        Bitmap next = null;
        if (source != null && !source.isRecycled()
                && source.getWidth() > 0 && source.getHeight() > 0) {
            int w = 36;
            int h = Math.max(12, Math.min(54, Math.round(
                    36f * source.getHeight() / source.getWidth())));
            try {
                next = Bitmap.createScaledBitmap(source, w, h, true);
            } catch (Exception ignored) {
                next = null;
            }
        }
        if (ambientBitmap != null && ambientBitmap != next
                && !ambientBitmap.isRecycled()) {
            ambientBitmap.recycle();
        }
        ambientBitmap = next;
        invalidate();
    }

    void setSkin(String skin, Bitmap customBitmap) {
        this.skin = skin == null ? SKIN_GRAPHITE : skin;
        this.customBitmap = customBitmap;
        startTime = System.currentTimeMillis();
        invalidate();
        updateAnimation();
    }

    private boolean isAnimated() {
        return SKIN_FOG.equals(skin) || SKIN_PARTICLES.equals(skin)
                || SKIN_GRID.equals(skin) || SKIN_AURORA.equals(skin)
                || SKIN_CUSTOM_PARTICLES.equals(skin);
    }

    void setPaused(boolean paused) {
        running = !paused;
        updateAnimation();
    }

    private void updateAnimation() {
        if (isAnimated() && running && isShown()) {
            postInvalidateDelayed(40L);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        running = true;
        updateAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) updateAnimation();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;
        float t = (System.currentTimeMillis() - startTime) / 1000f;

        // Base grafite profunda (Mark 36): gradiente diagonal com
        // brilho frio no canto, como tela de console portátil.
        paint.setShader(new LinearGradient(0, 0, w, h,
                Color.parseColor("#1B1E26"), Color.parseColor("#0A0B0E"),
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        // Brilho principal, bem sutil, atrás do destaque.
        paint.setShader(new RadialGradient(w * 0.22f, -h * 0.18f,
                Math.max(w, h) * 0.85f,
                Color.argb(52, 148, 175, 220), Color.TRANSPARENT,
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        // Segundo brilho quente, quase invisível, no canto oposto.
        paint.setShader(new RadialGradient(w * 1.05f, h * 1.1f,
                Math.max(w, h) * 0.7f,
                Color.argb(26, 220, 190, 150), Color.TRANSPARENT,
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        boolean custom = SKIN_CUSTOM.equals(skin) || SKIN_CUSTOM_PARTICLES.equals(skin);
        if (!custom && ambientBitmap != null
                && !ambientBitmap.isRecycled()) {
            // Arte da seleção bem escurecida atrás dos cartões:
            // cara de console, sem competir com as capas.
            paint.setFilterBitmap(true);
            paint.setAlpha(118);
            drawBitmapCover(canvas, ambientBitmap, w, h);
            paint.setAlpha(255);
            paint.setFilterBitmap(false);
            paint.setShader(new LinearGradient(0, 0, 0, h,
                    Color.argb(132, 7, 8, 11),
                    Color.argb(205, 7, 8, 11),
                    Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
        }
        if (custom && customBitmap != null && !customBitmap.isRecycled()) {
            drawBitmapCover(canvas, customBitmap, w, h);
            // Véu escuro para o texto continuar legível
            paint.setColor(Color.argb(150, 8, 9, 11));
            canvas.drawRect(0, 0, w, h, paint);
        }

        if (SKIN_FOG.equals(skin)) {
            drawFog(canvas, w, h, t);
        } else if (SKIN_PARTICLES.equals(skin) || SKIN_CUSTOM_PARTICLES.equals(skin)) {
            drawParticles(canvas, w, h, t);
        } else if (SKIN_GRID.equals(skin)) {
            drawGrid(canvas, w, h, t);
        } else if (SKIN_AURORA.equals(skin)) {
            drawAurora(canvas, w, h, t);
        }

        // Vinheta suave nas bordas: o centro (jogos) fica em foco.
        paint.setShader(new RadialGradient(w * 0.5f, h * 0.46f,
                Math.max(w, h) * 0.78f,
                Color.TRANSPARENT, Color.argb(120, 0, 0, 0),
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        if (isAnimated() && running && isShown()) {
            postInvalidateDelayed(40L);
        }
    }

    private void drawBitmapCover(Canvas canvas, Bitmap bmp, int w, int h) {
        float scale = Math.max((float) w / bmp.getWidth(), (float) h / bmp.getHeight());
        int sw = Math.round(w / scale);
        int sh = Math.round(h / scale);
        int left = (bmp.getWidth() - sw) / 2;
        int top = (bmp.getHeight() - sh) / 2;
        srcRect.set(left, top, left + sw, top + sh);
        dstRect.set(0, 0, w, h);
        paint.setAlpha(255);
        canvas.drawBitmap(bmp, srcRect, dstRect, paint);
    }

    private void drawFog(Canvas canvas, int w, int h, float t) {
        for (int i = 0; i < 3; i++) {
            float cx = w * (0.25f + 0.25f * i)
                    + (float) Math.sin(t * 0.11f + i * 2.1f) * w * 0.16f;
            float cy = h * (0.22f + 0.3f * i)
                    + (float) Math.cos(t * 0.09f + i * 1.7f) * h * 0.08f;
            float r = h * (0.42f + 0.1f * i);
            int alpha = 34 - i * 7;
            paint.setShader(new RadialGradient(cx, cy, r,
                    Color.argb(alpha, 156, 163, 175), Color.TRANSPARENT,
                    Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, r, paint);
        }
        paint.setShader(null);
    }

    private void drawParticles(Canvas canvas, int w, int h, float t) {
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < PARTICLES; i++) {
            float yFrac = py[i] - (t * ps[i]) % 1f;
            if (yFrac < 0) yFrac += 1f;
            float x = px[i] * w + (float) Math.sin(t * 0.4f + i) * 6f;
            float y = yFrac * h;
            int alpha = 40 + (int) (70 * (0.5f + 0.5f * Math.sin(t * 0.8f + i * 1.3f)));
            paint.setColor(Color.argb(alpha, 209, 213, 219));
            canvas.drawCircle(x, y, pr[i], paint);
        }
    }

    private void drawGrid(Canvas canvas, int w, int h, float t) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f);
        int step = Math.max(36, w / 12);
        int offset = (int) ((t * 14f) % step);
        paint.setColor(Color.argb(26, 156, 163, 175));
        for (int x = -step + offset; x < w + step; x += step) {
            canvas.drawLine(x, 0, x, h, paint);
        }
        for (int y = -step + offset; y < h + step; y += step) {
            canvas.drawLine(0, y, w, y, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawAurora(Canvas canvas, int w, int h, float t) {
        int[] colors = new int[]{
                Color.argb(38, 100, 116, 139),
                Color.argb(30, 71, 85, 105),
                Color.argb(24, 148, 163, 184)
        };
        for (int band = 0; band < 3; band++) {
            Path path = new Path();
            float baseY = h * (0.16f + band * 0.14f);
            path.moveTo(0, baseY);
            for (int x = 0; x <= w; x += 24) {
                float y = baseY
                        + (float) Math.sin(x * 0.008f + t * 0.35f + band * 1.6f) * h * 0.045f
                        + (float) Math.sin(x * 0.003f - t * 0.18f + band) * h * 0.03f;
                path.lineTo(x, y);
            }
            path.lineTo(w, 0);
            path.lineTo(0, 0);
            path.close();
            paint.setColor(colors[band]);
            canvas.drawPath(path, paint);
        }
    }
}
