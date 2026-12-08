package de.rccars.flitzer.core;

/** Small math and color helpers. */
public final class M {
    public static final float PI = (float) Math.PI;
    public static final float TAU = (float) (Math.PI * 2);

    private M() {
    }

    public static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public static float sign(float v) {
        return v > 0 ? 1f : (v < 0 ? -1f : 0f);
    }

    /** Wraps an angle to [-PI, PI]. */
    public static float wrapAngle(float a) {
        while (a > PI) a -= TAU;
        while (a < -PI) a += TAU;
        return a;
    }

    public static float len(float x, float y) {
        return (float) Math.sqrt(x * x + y * y);
    }

    public static float cos(float a) {
        return (float) Math.cos(a);
    }

    public static float sin(float a) {
        return (float) Math.sin(a);
    }

    public static float sqrt(float v) {
        return (float) Math.sqrt(v);
    }

    public static float exp(float v) {
        return (float) Math.exp(v);
    }

    /** Moves value toward target by at most maxDelta. */
    public static float approach(float value, float target, float maxDelta) {
        if (value < target) return Math.min(value + maxDelta, target);
        return Math.max(value - maxDelta, target);
    }

    // ---- colors ----

    public static int rgb(int r, int g, int b) {
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static int alpha(int color, float a) {
        int al = clamp((int) (((color >>> 24) & 0xFF) * a), 0, 255);
        return (al << 24) | (color & 0xFFFFFF);
    }

    public static int withAlpha(int color, int a) {
        return (clamp(a, 0, 255) << 24) | (color & 0xFFFFFF);
    }

    /** Mixes two colors; t=0 gives a, t=1 gives b. */
    public static int mix(int a, int b, float t) {
        t = clamp(t, 0, 1);
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int ra = (int) (aa + (ba - aa) * t), rr = (int) (ar + (br - ar) * t);
        int rg = (int) (ag + (bg - ag) * t), rb = (int) (ab + (bb - ab) * t);
        return (ra << 24) | (rr << 16) | (rg << 8) | rb;
    }

    public static int darker(int c, float f) {
        return mix(c, 0xFF000000 | 0, f) | (c & 0xFF000000);
    }

    public static int lighter(int c, float f) {
        return mix(c, 0xFFFFFFFF, f) | (c & 0xFF000000);
    }

    /** Formats milliseconds as m:ss.cc */
    public static String time(int ms) {
        if (ms < 0) return "--:--.--";
        int cs = (ms / 10) % 100;
        int s = (ms / 1000) % 60;
        int m = ms / 60000;
        return m + ":" + (s < 10 ? "0" : "") + s + "." + (cs < 10 ? "0" : "") + cs;
    }
}
