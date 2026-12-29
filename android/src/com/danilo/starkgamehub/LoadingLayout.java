package com.danilo.starkgamehub;

/**
 * Pure geometry for the GameHub loading screen (v18).
 *
 * Deliberately Android-free: the same math runs on the device
 * (LoadingView) and off it, in portrait/landscape render tests.
 * The rule is simple and proof against a "missing piece":
 *
 * - the backdrop covers the whole screen plus an overscan margin, so
 *   no edge pixel shows the launcher/GameHub underneath;
 * - the artwork fits WHOLE (fit), centered in the area above the text
 *   block, with breathing room around it — never cropped;
 * - the bottom block (reactor, text, hint/Close button) is anchored
 *   at the bottom with a safe margin, touching no edge and never
 *   overlapping the artwork;
 * - holds for portrait, landscape and short/wide screens: everything
 *   derives from the smaller dimension and the real window size.
 */
final class LoadingLayout {

    final float width;
    final float height;
    final boolean landscape;
    final float unit;          // smaller dimension: base for every size
    final float overscan;      // backdrop margin past the edges
    final float margin;        // minimum side breathing room

    // Whole artwork, centered in the free area above the text.
    final float artLeft;
    final float artTop;
    final float artRight;
    final float artBottom;
    final float artCorner;

    // Bottom block.
    final float reactorCx;
    final float reactorCy;
    final float reactorR;
    final float titleBaseline;
    final float titleSize;
    final float subBaseline;   // hint (normal) or subtitle (failure)
    final float subSize;
    final float textMaxWidth;

    // Failure buttons, side by side below the text: Copy
    // diagnostics (wider, it is what unblocks the fix) and Close.
    final float closeLeft;
    final float closeTop;
    final float closeRight;
    final float closeBottom;
    final float copyLeft;
    final float copyTop;
    final float copyRight;
    final float copyBottom;

    private LoadingLayout(float w, float h, float artRatio, boolean failed) {
        width = w;
        height = h;
        landscape = w > h;
        unit = Math.min(w, h);
        overscan = Math.max(24f, unit * 0.06f);
        margin = Math.max(20f, unit * 0.055f);

        float bottomPad = Math.max(28f, unit * (landscape ? 0.075f : 0.065f));
        float topPad = Math.max(24f, unit * 0.06f);

        // Bottom-block heights, from bottom to top.
        float closeH = failed ? unit * 0.105f : 0f;
        float closeGap = failed ? unit * 0.035f : 0f;
        float subH = unit * 0.055f;
        float titleH = unit * 0.085f;
        float reactorBoxH = unit * 0.115f;
        float blockH = reactorBoxH + titleH + subH + closeGap + closeH;

        // Artwork first (size), then the artwork+block group is
        // centered on screen: on a tall portrait screen there is no huge
        // empty gap at the top and the text does not stick to the bottom edge.
        float artAreaTop = topPad;
        float artAreaBottom = h - bottomPad - blockH - unit * 0.03f;
        float artAreaW = w - margin * 2f;
        float artAreaH = Math.max(unit * 0.2f, artAreaBottom - artAreaTop);
        float ratio = artRatio > 0f ? artRatio : 0.87f;
        float drawW = artAreaW;
        float drawH = drawW / ratio;
        if (drawH > artAreaH) {
            drawH = artAreaH;
            drawW = drawH * ratio;
        }
        float maxW = landscape ? w * 0.58f : w * 0.94f;
        if (drawW > maxW) {
            drawW = maxW;
            drawH = drawW / ratio;
        }
        float gap = unit * 0.045f;
        float groupH = drawH + gap + blockH;
        float availH = h - topPad - bottomPad;
        float groupTop = topPad + Math.max(0f, (availH - groupH) / 2f);
        float cx = w / 2f;
        artLeft = cx - drawW / 2f;
        artRight = cx + drawW / 2f;
        artTop = groupTop;
        artBottom = groupTop + drawH;
        artCorner = unit * 0.028f;

        float blockTop = artBottom + gap;
        float blockBottom = blockTop + blockH;
        reactorCx = cx;
        reactorCy = blockTop + reactorBoxH / 2f;
        reactorR = unit * 0.034f;
        titleSize = unit * 0.056f;
        titleBaseline = blockTop + reactorBoxH + titleH * 0.78f;
        subSize = unit * 0.036f;
        subBaseline = blockTop + reactorBoxH + titleH + subH * 0.82f;
        textMaxWidth = w - margin * 2f;

        float rowW = Math.min(w - margin * 2f,
                landscape ? unit * 1.7f : unit * 0.94f);
        float btnGap = unit * 0.03f;
        float copyW = (rowW - btnGap) * 0.60f;
        float closeW = rowW - btnGap - copyW;
        float rowLeft = (w - rowW) / 2f;
        copyLeft = rowLeft;
        copyRight = copyLeft + copyW;
        copyBottom = blockBottom;
        copyTop = copyBottom - closeH;
        closeLeft = copyRight + btnGap;
        closeRight = closeLeft + closeW;
        closeBottom = blockBottom;
        closeTop = closeBottom - closeH;
    }

    static LoadingLayout compute(float w, float h, float artRatio,
                                 boolean failed) {
        if (w <= 0f) w = 1f;
        if (h <= 0f) h = 1f;
        return new LoadingLayout(w, h, artRatio, failed);
    }

    boolean closeContains(float x, float y) {
        return x >= closeLeft && x <= closeRight
                && y >= closeTop && y <= closeBottom;
    }

    boolean copyContains(float x, float y) {
        return x >= copyLeft && x <= copyRight
                && y >= copyTop && y <= copyBottom;
    }
}
