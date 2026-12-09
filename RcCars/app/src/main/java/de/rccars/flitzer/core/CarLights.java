package de.rccars.flitzer.core;

/**
 * Up to {@link #MAX} lights shining on one car (explosions, headlights, lanterns ...), for the light
 * shader that brightens the pre-rendered pictures through their normal pictures. Positions are
 * relative to the car's ground point in world units; {@link #frame} turns them into the frame of
 * one picture.
 */
public final class CarLights {
    public static final int MAX = 4;

    public int n;
    /** Per light: x, y, z (relative to the car) and the reach. */
    public final float[] pos = new float[MAX * 4];
    /** Per light: red, green, blue (0..1) and strength. */
    public final float[] col = new float[MAX * 4];
    /** Height at which picture pixels are placed in 3D (the middle height of the car). */
    public float zMid;
    /** How much the highlights show (1 for the body; mud is dull). */
    public float shine = 1f;

    public void clear() {
        n = 0;
    }

    /**
     * Adds a light, or replaces the weakest one if all places are taken and this one is stronger at
     * the car (weight: strength at the car's position).
     */
    public void offer(float dx, float dy, float dz, float reach, float r, float g, float b, float strength) {
        float w = weight(dx, dy, dz, reach, strength);
        if (w < 0.03f) return;
        int slot = n;
        if (n >= MAX) {
            slot = -1;
            float min = w;
            for (int i = 0; i < MAX; i++) {
                int o = i * 4;
                float wi = weight(pos[o], pos[o + 1], pos[o + 2], pos[o + 3], col[o + 3]);
                if (wi < min) {
                    min = wi;
                    slot = i;
                }
            }
            if (slot < 0) return;
        } else {
            n++;
        }
        int o = slot * 4;
        pos[o] = dx;
        pos[o + 1] = dy;
        pos[o + 2] = dz;
        pos[o + 3] = reach;
        col[o] = r;
        col[o + 1] = g;
        col[o + 2] = b;
        col[o + 3] = strength;
    }

    private static float weight(float dx, float dy, float dz, float reach, float strength) {
        float d2 = dx * dx + dy * dy + dz * dz;
        return strength / (1f + d2 / (reach * reach));
    }

    /**
     * The lights in the frame of a picture baked at angle ak while the car stands at angle a: the
     * positions are turned by ak - a, so they meet the picture's normals from the right side.
     */
    public CarLights frame(float ak, float a, float zMid, CarLights out) {
        float c = M.cos(ak - a), s = M.sin(ak - a);
        out.n = n;
        out.zMid = zMid;
        out.shine = shine;
        for (int i = 0; i < n; i++) {
            int o = i * 4;
            float x = pos[o], y = pos[o + 1];
            out.pos[o] = x * c - y * s;
            out.pos[o + 1] = x * s + y * c;
            out.pos[o + 2] = pos[o + 2];
            out.pos[o + 3] = pos[o + 3];
            out.col[o] = col[o];
            out.col[o + 1] = col[o + 1];
            out.col[o + 2] = col[o + 2];
            out.col[o + 3] = col[o + 3];
        }
        return out;
    }
}
