package de.rccars.flitzer.core;

/**
 * Settings of the screen effects for one frame (see {@link Gfx#beginFx}). Positions and sizes are in
 * the coordinates that were current when the effect was begun.
 */
public final class Fx {
    /** The ground: water and wet roads, before anything stands or drives on it. */
    public static final int GROUND = 0;
    /** The whole picture of the world: glow, color mood, vignette, shock waves, drops, miniature look. */
    public static final int SCENE = 1;

    public float time;

    // ---- ground
    /** Low resolution map of the ground: red = water, green = water depth, blue = road (may be null). */
    public GImage mask;
    /** Mask pixel (u, v) shows the point (maskX0 + u / maskQ, maskY0 + v / maskQ). */
    public float maskX0, maskY0, maskQ = 1f;
    /** 0..1: rain falling on the roads (rings in the wet surface). */
    public float rain;
    /** Color mirrored by water and the wet road. */
    public int sky = 0xFFCFE6F5;
    /** Direction of the light on the screen (for glints on the waves). */
    public float sunX = -0.6f, sunY = -0.5f;
    /** 0 by day, 1 at night (fainter glints). */
    public float night;

    // ---- scene
    /** Enables the programmable effects below (glow, color, shock waves, drops). */
    public boolean shaders;
    /** Glow around bright things: strength 0..1 and the brightness where it starts. */
    public float bloom, bloomThreshold = 0.8f;
    public float saturation = 1f, contrast, vignette;
    /** Color multipliers for the dark and the bright parts of the picture (split toning). */
    public final float[] shadowTint = {1f, 1f, 1f}, lightTint = {1f, 1f, 1f};
    /** 0..1: rain drops on the lens. */
    public float lensRain;
    /** Up to four shock waves: x, y, radius, strength (push in pixels of the coordinates at begin). */
    public final float[] shock = new float[16];
    public int shocks;
    /** Miniature look: height of each blurred band and strongest blur, as fractions of the picture height. */
    public float tiltBand, tiltRadius;

    public void clearShocks() {
        shocks = 0;
        java.util.Arrays.fill(shock, 0f);
    }

    public void addShock(float x, float y, float radius, float strength) {
        if (shocks >= 4) return;
        int o = shocks * 4;
        shock[o] = x;
        shock[o + 1] = y;
        shock[o + 2] = radius;
        shock[o + 3] = strength;
        shocks++;
    }

    static void tint(float[] t, float r, float g, float b) {
        t[0] = r;
        t[1] = g;
        t[2] = b;
    }
}
