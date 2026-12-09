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

    /**
     * Direction towards the sun (normalized): from the upper left. It depends on the time of day
     * ({@link #setSun}): high at noon, low and warm in the evening.
     */
    public static float LX = -0.36f, LY = -0.40f, LZ = 0.84f;
    /** Ground offset of a shadow per unit of height (-L.xy / L.z). */
    public static float SX = 0.43f, SY = 0.48f;
    /** How dark cast shadows are (soft under clouds). */
    public static float shadowStrength = 1f;
    /** Tint of the sunlight on pre-rendered cars. */
    public static int sunColor = 0xFFFFFFFF;
    private static int sunKind = -1;
    /** Direction towards the camera. */
    public static final float CY = 0.60f, CZ = 0.80f;

    private Proj() {
    }

    /** Sun for the weather / time of day (Settings.SUN, RAIN, EVENING); night tracks keep a high moon. */
    public static synchronized void setSun(int weather, boolean night) {
        int kind = night ? 3 : weather;
        if (kind == sunKind) return;
        sunKind = kind;
        float x, y, z;
        switch (kind) {
            case 2:  // evening: low sun from the west, long warm shadows
                x = -0.76f;
                y = -0.30f;
                z = 0.58f;
                shadowStrength = 0.9f;
                sunColor = 0xFFFFD9A8;
                break;
            case 1:  // rain: diffuse light, faint short shadows
                x = -0.26f;
                y = -0.32f;
                z = 0.91f;
                shadowStrength = 0.5f;
                sunColor = 0xFFE3ECF2;
                break;
            case 3:  // moon
                x = 0.30f;
                y = -0.42f;
                z = 0.86f;
                shadowStrength = 0.75f;
                sunColor = 0xFFC5D3F0;
                break;
            default: // sunny midday: high sun, short crisp shadows
                x = -0.32f;
                y = -0.37f;
                z = 0.87f;
                shadowStrength = 1f;
                sunColor = 0xFFFFFAF0;
                break;
        }
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        LX = x / l;
        LY = y / l;
        LZ = z / l;
        SX = -LX / LZ;
        SY = -LY / LZ;
    }

    public static int sunKind() {
        return sunKind;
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
