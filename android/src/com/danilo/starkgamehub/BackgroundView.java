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
    // Mark 41: skins de fábrica inspiradas nas cores das armaduras
    // (só cores/brilho próprios, sem arte nem logo de terceiros).
    static final String SKIN_IRON_616 = "homem_de_ferro_616";
    static final String SKIN_SUPERIOR = "homem_de_ferro_superior";
    static final String SKIN_CUSTOM = "imagem";
    static final String SKIN_CUSTOM_PARTICLES = "imagem_particulas";

    // Mark 41: três fontes de fundo, escolhidas na Personalização.
    static final String BG_AMBIENT = "ambiente_fullhd";
    static final String BG_FACTORY = "fabrica";
    static final String BG_CUSTOM = "imagem_propria";

    private String skin = SKIN_GRAPHITE;
    private String bgMode = BG_AMBIENT;
    private Bitmap customBitmap;
    // Mark 41: capa da seleção em alta resolução (Full HD), sem
    // reduzir para miniatura — o Mark 40 encolhia para 36px e o
    // fundo ficava borrado ao esticar para a tela inteira.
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
        // Guarda a capa em resolução cheia (quem chama decodifica
        // com teto de ~1920px e cacheia); aqui só referencia.
        ambientBitmap = (source != null && !source.isRecycled())
                ? source : null;
        if (BG_AMBIENT.equals(bgMode)) invalidate();
    }

    void setBgMode(String mode, String skin, Bitmap customBitmap) {
        this.bgMode = mode == null ? BG_AMBIENT : mode;
        setSkin(skin, customBitmap);
    }

    void setSkin(String skin, Bitmap customBitmap) {
        this.skin = skin == null ? SKIN_GRAPHITE : skin;
        this.customBitmap = customBitmap;
        startTime = System.currentTimeMillis();
        invalidate();
        updateAnimation();
    }

    private boolean isAnimated() {
        if (BG_AMBIENT.equals(bgMode)) return false;
        if (BG_CUSTOM.equals(bgMode)) {
            return SKIN_CUSTOM_PARTICLES.equals(skin);
        }
        return SKIN_FOG.equals(skin) || SKIN_PARTICLES.equals(skin)
                || SKIN_GRID.equals(skin) || SKIN_AURORA.equals(skin)
                || SKIN_IRON_616.equals(skin)
                || SKIN_SUPERIOR.equals(skin);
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

        boolean ambient = BG_AMBIENT.equals(bgMode);
        boolean custom = BG_CUSTOM.equals(bgMode);
        if (ambient && ambientBitmap != null
                && !ambientBitmap.isRecycled()) {
            // Mark 41: arte da seleção em alta resolução atrás dos
            // cartões, nítida, só com véu escuro para leitura.
            paint.setFilterBitmap(true);
            paint.setAlpha(185);
            drawBitmapCover(canvas, ambientBitmap, w, h);
            paint.setAlpha(255);
            paint.setFilterBitmap(false);
            paint.setShader(new LinearGradient(0, 0, 0, h,
                    Color.argb(105, 7, 8, 11),
                    Color.argb(195, 7, 8, 11),
                    Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
        }
        if (custom && customBitmap != null && !customBitmap.isRecycled()) {
            paint.setFilterBitmap(true);
            drawBitmapCover(canvas, customBitmap, w, h);
            paint.setFilterBitmap(false);
            // Véu escuro para o texto continuar legível
            paint.setColor(Color.argb(150, 8, 9, 11));
            canvas.drawRect(0, 0, w, h, paint);
        }

        if (!ambient) {
            if (custom) {
                if (SKIN_CUSTOM_PARTICLES.equals(skin)) {
                    drawParticles(canvas, w, h, t);
                }
            } else if (SKIN_FOG.equals(skin)) {
                drawFog(canvas, w, h, t);
            } else if (SKIN_PARTICLES.equals(skin)) {
                drawParticles(canvas, w, h, t);
            } else if (SKIN_GRID.equals(skin)) {
                drawGrid(canvas, w, h, t);
            } else if (SKIN_AURORA.equals(skin)) {
                drawAurora(canvas, w, h, t);
            } else if (SKIN_IRON_616.equals(skin)) {
                drawIron616(canvas, w, h, t);
            } else if (SKIN_SUPERIOR.equals(skin)) {
                drawSuperior(canvas, w, h, t);
            }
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
        canvas.drawBitmap(bmp, srcRect, dstRect, paint);
    }

    /** Vermelho profundo + dourado, brilho de reator discreto. */
    private void drawIron616(Canvas canvas, int w, int h, float t) {
        paint.setShader(new LinearGradient(0, 0, w, h,
                Color.argb(235, 58, 8, 10), Color.argb(245, 16, 6, 8),
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        // Faixas douradas diagonais, bem sutis.
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 3; i++) {
            paint.setStrokeWidth(2f + i);
            paint.setColor(Color.argb(46 - i * 10, 212, 160, 55));
            float y = h * (0.72f + i * 0.09f);
            canvas.drawLine(-w * 0.1f, y, w * 1.1f, y - h * 0.34f, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        drawReactorGlow(canvas, w * 0.5f, h * 0.34f,
                Math.min(w, h) * 0.30f, t,
                Color.argb(120, 190, 225, 255));
    }

    /** Prata/cromo + preto/grafite, luz fria premium e sombria. */
    private void drawSuperior(Canvas canvas, int w, int h, float t) {
        paint.setShader(new LinearGradient(0, 0, w, h,
                Color.argb(240, 38, 42, 50), Color.argb(248, 8, 9, 12),
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        // Linhas cromadas finas, como placas de armadura.
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 4; i++) {
            paint.setStrokeWidth(1.5f);
            paint.setColor(Color.argb(52 - i * 9, 205, 215, 228));
            float y = h * (0.18f + i * 0.2f);
            canvas.drawLine(0, y, w * 0.42f, y + h * 0.05f, paint);
            canvas.drawLine(w * 0.58f, y + h * 0.05f, w, y, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        drawReactorGlow(canvas, w * 0.5f, h * 0.34f,
                Math.min(w, h) * 0.28f, t,
                Color.argb(105, 205, 230, 255));
    }

    /** Brilho circular pulsante, desenhado à mão. */
    private void drawReactorGlow(Canvas canvas, float cx, float cy,
                                 float r, float t, int core) {
        float pulse = 0.88f + 0.12f * (float) Math.sin(t * 1.6f);
        paint.setShader(new RadialGradient(cx, cy, r * pulse,
                core, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r * pulse, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f);
        paint.setColor(Color.argb(90, 220, 238, 255));
        canvas.drawCircle(cx, cy, r * 0.34f * pulse, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(150, 235, 248, 255));
        canvas.drawCircle(cx, cy, r * 0.10f * pulse, paint);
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
