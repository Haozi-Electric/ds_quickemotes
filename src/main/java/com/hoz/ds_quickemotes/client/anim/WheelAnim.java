package com.hoz.ds_quickemotes.client.anim;

import net.minecraft.util.Mth;

public final class WheelAnim {
    public static final float OPEN_MS = 150f;

    public static final float OPEN_ALPHA_MS = 80f;

    public static final float CLOSE_MS = 90f;

    public static final float CLOSE_SHRINK = 0.08f;

    public static final float MAX_FRAME_MS = 100f;

    public static final float HOVER_SLIDE_TAU = 50f;

    public static final float HOVER_HOLD_MS = 250f;

    public static final float HOVER_FADE_TAU = 60f;

    public static final float HOVER_COLOR_TAU = 70f;

    public static final float INDICATOR_TAU = 60f;

    public static final float TITLE_TAU = 45f;

    public static final float BUTTON_TAU = 40f;

    public static final float LABEL_GROW_TAU = 60f;

    public static final float PAGE_MS = 120f;

    public static final float LABEL_GROW = 0.15f;

    public static float easeOutCubic(final float t) {
        float u = 1f - t;
        return 1f - u * u * u;
    }

    public static float smooth(final float current, final float target, final float tauMs, final float dtMs) {
        return current + (target - current) * (1f - (float) Math.exp(-dtMs / tauMs));
    }

    public static int mulAlpha(final int argb, final float mul) {
        int alpha = argb >>> 24;
        if (alpha == 0) {
            alpha = 0xFF;
        }
        int scaled = Mth.clamp((int) (alpha * mul), 0, 255);
        if (scaled > 0 && scaled < 4) {
            scaled = 4;
        }
        return (scaled << 24) | (argb & 0xFFFFFF);
    }

    private WheelAnim() { }
}
