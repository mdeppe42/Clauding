package de.rccars.flitzer.core;

import java.util.Random;

/** Precomputed tileable value noise used to give the procedural textures an organic look. */
public final class Noise {
    public static final int S = 256;
    private static final int MASK = S - 1;
    /** Fractal noise 0..1, tileable with period S. */
    private static final float[] FBM = new float[S * S];
    /** Uncorrelated grain 0..1. */
    private static final float[] GRAIN = new float[S * S];

    static {
        Random r = new Random(4711);
        for (int i = 0; i < GRAIN.length; i++) GRAIN[i] = r.nextFloat();
        float amp = 1f, total = 0f;
        int[] lattice = {4, 8, 16, 32, 64};
        for (int o = 0; o < lattice.length; o++) {
            int L = lattice[o];
            float[] v = new float[L * L];
            for (int i = 0; i < v.length; i++) v[i] = r.nextFloat();
            float cell = S / (float) L;
            for (int y = 0; y < S; y++) {
                float fy = y / cell;
                int y0 = (int) fy;
                float ty = smooth(fy - y0);
                int ya = y0 % L, yb = (y0 + 1) % L;
                for (int x = 0; x < S; x++) {
                    float fx = x / cell;
                    int x0 = (int) fx;
                    float tx = smooth(fx - x0);
                    int xa = x0 % L, xb = (x0 + 1) % L;
                    float a = v[ya * L + xa] + (v[ya * L + xb] - v[ya * L + xa]) * tx;
                    float b = v[yb * L + xa] + (v[yb * L + xb] - v[yb * L + xa]) * tx;
                    FBM[y * S + x] += (a + (b - a) * ty) * amp;
                }
            }
            total += amp;
            amp *= 0.5f;
        }
        float mn = 9, mx = -9;
        for (int i = 0; i < FBM.length; i++) {
            mn = Math.min(mn, FBM[i]);
            mx = Math.max(mx, FBM[i]);
        }
        for (int i = 0; i < FBM.length; i++) FBM[i] = (FBM[i] - mn) / (mx - mn);
    }

    private Noise() {
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    /** Smooth fractal noise 0..1 at (x, y) measured in texels (period 256). */
    public static float fbm(float x, float y) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        float tx = x - x0, ty = y - y0;
        int xa = x0 & MASK, xb = (x0 + 1) & MASK, ya = (y0 & MASK) * S, yb = ((y0 + 1) & MASK) * S;
        float a = FBM[ya + xa] + (FBM[ya + xb] - FBM[ya + xa]) * tx;
        float b = FBM[yb + xa] + (FBM[yb + xb] - FBM[yb + xa]) * tx;
        return a + (b - a) * ty;
    }

    /** Per-texel grain 0..1. */
    public static float grain(int x, int y) {
        return GRAIN[((y & MASK) << 8) | (x & MASK)];
    }

    /** Pseudo random 0..1 from two integers. */
    public static float hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }
}
