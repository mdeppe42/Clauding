package de.rccars.flitzer.core;

/** V-shaped bow waves spreading behind cars that drive through water. */
public final class Wakes {
    private static final int MAX = 160;
    private static final float LIFE = 1.4f;
    private final float[] x = new float[MAX], y = new float[MAX], a = new float[MAX], sp = new float[MAX], age = new float[MAX];
    private int next;

    public Wakes() {
        java.util.Arrays.fill(age, LIFE);
    }

    public void add(float px, float py, float ang, float speed) {
        int i = next;
        next = (next + 1) % MAX;
        x[i] = px;
        y[i] = py;
        a[i] = ang;
        sp[i] = speed;
        age[i] = 0;
    }

    public void update(float dt) {
        for (int i = 0; i < MAX; i++) if (age[i] < LIFE) age[i] += dt;
    }

    /** Draws in view coordinates. */
    public void draw(Gfx g, float l, float t, float r, float b) {
        g.setStrokeWidth(1.6f);
        for (int i = 0; i < MAX; i++) {
            if (age[i] >= LIFE) continue;
            float px = x[i], py = y[i];
            if (px < l - 120 || px > r + 120 || py * Proj.K < t - 120 || py * Proj.K > b + 120) continue;
            float f = age[i] / LIFE;
            float spread = 10f + age[i] * Math.min(260f, sp[i]) * 0.32f;
            float back = age[i] * 30f;
            float ca = M.cos(a[i]), sa = M.sin(a[i]);
            int col = M.withAlpha(0xFFF1F8FB, (int) ((1f - f) * (1f - f) * 170));
            g.setColor(col);
            for (int side = -1; side <= 1; side += 2) {
                // a short arc of the wave front on each side
                float bx = px - ca * back, by = py - sa * back;
                float ox = -sa * side, oy = ca * side;
                float x1 = bx + ox * spread * 0.55f, y1 = by + oy * spread * 0.55f;
                float x2 = bx + ox * spread - ca * spread * 0.35f, y2 = by + oy * spread - sa * spread * 0.35f;
                g.line(x1, y1 * Proj.K, x2, y2 * Proj.K);
            }
            if (age[i] < 0.25f) {
                g.setColor(M.withAlpha(0xFFFFFFFF, (int) ((0.25f - age[i]) * 500)));
                g.fillOval(px, py * Proj.K, 9f, 5f);
            }
        }
    }
}
