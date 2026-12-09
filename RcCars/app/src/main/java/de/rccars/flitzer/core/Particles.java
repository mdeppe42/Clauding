package de.rccars.flitzer.core;

/** A pool of short-lived particles (dust, splashes, sparks, feathers) moving in 3D. */
public final class Particles {
    public static final int GRAVITY = 1;
    public static final int FLUTTER = 2;
    public static final int GLOW = 4;
    /** Drawn as a short bright streak along the motion (sparks). */
    public static final int SPARK = 8;

    private static final int MAX = 520;
    private final float[] x = new float[MAX], y = new float[MAX], z = new float[MAX];
    private final float[] vx = new float[MAX], vy = new float[MAX], vz = new float[MAX];
    private final float[] life = new float[MAX], maxLife = new float[MAX], size = new float[MAX], grow = new float[MAX];
    private final int[] color = new int[MAX], flags = new int[MAX];
    private int next;
    /** Share of the requested particles that are actually made (graphics quality / battery saver). */
    public static float density = 1f;
    private float skipAcc;

    public void spawn(float px, float py, float pz, float pvx, float pvy, float pvz, float lifeS, float sz, float growPerS,
                      int col, int fl) {
        if (density < 1f) {
            skipAcc += 1f - density;
            if (skipAcc >= 1f) {
                skipAcc -= 1f;
                return;
            }
        }
        int i = next;
        next = (next + 1) % MAX;
        x[i] = px;
        y[i] = py;
        z[i] = pz;
        vx[i] = pvx;
        vy[i] = pvy;
        vz[i] = pvz;
        life[i] = lifeS;
        maxLife[i] = lifeS;
        size[i] = sz;
        grow[i] = growPerS;
        color[i] = col;
        flags[i] = fl;
    }

    public void update(float dt) {
        float damp = M.exp(-2.5f * dt);
        for (int i = 0; i < MAX; i++) {
            if (life[i] <= 0) continue;
            life[i] -= dt;
            x[i] += vx[i] * dt;
            y[i] += vy[i] * dt;
            z[i] += vz[i] * dt;
            int f = flags[i];
            if ((f & GRAVITY) != 0) {
                vz[i] -= 900 * dt;
                if (z[i] < 0) {
                    z[i] = 0;
                    vz[i] = 0;
                    vx[i] *= 0.5f;
                    vy[i] *= 0.5f;
                }
            } else if ((f & FLUTTER) != 0) {
                vz[i] = Math.max(vz[i] - 300 * dt, -40f);
                if (z[i] < 0) z[i] = 0;
                vx[i] += M.sin(life[i] * 9 + i) * 80 * dt;
            } else {
                vz[i] *= damp;
            }
            vx[i] *= damp;
            vy[i] *= damp;
            size[i] = Math.max(0.3f, size[i] + grow[i] * dt);
        }
    }

    /** Draws in view coordinates (x, y*K - z*H). */
    public void draw(Gfx g, float l, float t, float r, float b) {
        for (int i = 0; i < MAX; i++) {
            if (life[i] <= 0) continue;
            float sx = x[i], sy = Proj.vy(y[i], z[i]);
            if (sx < l - 30 || sx > r + 30 || sy < t - 30 || sy > b + 30) continue;
            float f = life[i] / maxLife[i];
            if ((flags[i] & SPARK) != 0) {
                float ex = sx - vx[i] * 0.035f, ey = sy - (vy[i] * Proj.K - vz[i] * Proj.H) * 0.035f;
                g.setStrokeWidth(size[i] * 2.6f);
                g.setColor(M.alpha(color[i], f * 0.3f));
                g.line(sx, sy, ex, ey);
                g.setStrokeWidth(size[i]);
                g.setColor(M.alpha(color[i], Math.min(1f, f * 1.6f)));
                g.line(sx, sy, ex, ey);
                continue;
            }
            if ((flags[i] & GLOW) != 0) {
                g.setColor(M.alpha(color[i], f * 0.35f));
                g.fillCircle(sx, sy, size[i] * 2f);
            }
            g.setColor(M.alpha(color[i], Math.min(1f, f * 1.4f)));
            g.fillCircle(sx, sy, size[i]);
        }
    }

    public void clear() {
        for (int i = 0; i < MAX; i++) life[i] = 0;
    }
}
