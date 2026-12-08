package de.rccars.flitzer.core;

/** A small pool of short-lived particles (dust, smoke, sparks, splashes). */
public final class Particles {
    private static final int MAX = 420;
    private final float[] x = new float[MAX], y = new float[MAX], vx = new float[MAX], vy = new float[MAX];
    private final float[] life = new float[MAX], maxLife = new float[MAX], size = new float[MAX], grow = new float[MAX];
    private final int[] color = new int[MAX];
    private int next;

    public void spawn(float px, float py, float pvx, float pvy, float lifeS, float sz, float growPerS, int col) {
        int i = next;
        next = (next + 1) % MAX;
        x[i] = px;
        y[i] = py;
        vx[i] = pvx;
        vy[i] = pvy;
        life[i] = lifeS;
        maxLife[i] = lifeS;
        size[i] = sz;
        grow[i] = growPerS;
        color[i] = col;
    }

    public void update(float dt) {
        float damp = M.exp(-2.5f * dt);
        for (int i = 0; i < MAX; i++) {
            if (life[i] <= 0) continue;
            life[i] -= dt;
            x[i] += vx[i] * dt;
            y[i] += vy[i] * dt;
            vx[i] *= damp;
            vy[i] *= damp;
            size[i] += grow[i] * dt;
        }
    }

    public void draw(Gfx g, float l, float t, float r, float b) {
        for (int i = 0; i < MAX; i++) {
            if (life[i] <= 0) continue;
            if (x[i] < l - 30 || x[i] > r + 30 || y[i] < t - 30 || y[i] > b + 30) continue;
            float f = life[i] / maxLife[i];
            g.setColor(M.alpha(color[i], f));
            g.fillCircle(x[i], y[i], Math.max(0.5f, size[i]));
        }
    }

    public void clear() {
        for (int i = 0; i < MAX; i++) life[i] = 0;
    }
}
