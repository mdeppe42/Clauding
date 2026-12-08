package de.rccars.flitzer.core;

/**
 * The oblique camera: an orthographic view tilted about 37 degrees from straight down.
 * Ground point (x, y) at height z appears at view position (x, y * K - z * H).
 * Things further down the screen (larger y) and higher up are closer to the viewer.
 */
public final class Proj {
    /** Ground foreshortening (cos of the tilt). */
    public static final float K = 0.80f;
    /** How far one unit of height lifts a point on screen (sin of the tilt). */
    public static final float H = 0.60f;

    /** Direction towards the sun (normalized): from the upper left, fairly steep. */
    public static final float LX = -0.36f, LY = -0.40f, LZ = 0.84f;
    /** Ground offset of a shadow per unit of height (-L.xy / L.z). */
    public static final float SX = 0.43f, SY = 0.48f;
    /** Direction towards the camera. */
    public static final float CY = 0.60f, CZ = 0.80f;

    private Proj() {
    }

    public static float vy(float y, float z) {
        return y * K - z * H;
    }

    /** Depth for painter's sorting: larger is closer to the viewer. */
    public static float depth(float y, float z) {
        return y * CY + z * CZ;
    }

    /** Lambert + ambient shade factor for a surface normal. */
    public static float shade(float nx, float ny, float nz) {
        float d = nx * LX + ny * LY + nz * LZ;
        return 0.52f + 0.55f * Math.max(0f, d);
    }

    /** Multiplies the RGB channels of a color by f (clamped). */
    public static int lit(int c, float f) {
        int r = Math.min(255, (int) (((c >> 16) & 255) * f));
        int g = Math.min(255, (int) (((c >> 8) & 255) * f));
        int b = Math.min(255, (int) ((c & 255) * f));
        return (c & 0xFF000000) | (r << 16) | (g << 8) | b;
    }
}
