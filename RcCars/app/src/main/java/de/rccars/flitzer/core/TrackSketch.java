package de.rccars.flitzer.core;

import java.util.HashMap;

/**
 * A small plan of a custom track for lists (the editor's list, tracks shared in a multiplayer game): the
 * ground in the theme's colour and the road as a line, drawn from the layout without building the track.
 */
final class TrackSketch {
    private static final HashMap<String, float[]> CACHE = new HashMap<String, float[]>();
    private static final int MAX_CACHE = 64;

    private TrackSketch() {
    }

    /** The road's middle line of a layout (every few points of the editor's line), or null if it is broken. */
    private static synchronized float[] line(String layout) {
        float[] p = CACHE.get(layout);
        if (p == null && !CACHE.containsKey(layout)) {
            Editor e = Editor.decode(layout);
            if (e != null) {
                try {
                    float[] c = e.ctrl();
                    int n = c.length / 2, step = Math.max(1, n / 160);
                    p = new float[(n / step) * 2];
                    for (int i = 0, k = 0; i < n / step; i++, k += 2) {
                        p[k] = c[i * step * 2];
                        p[k + 1] = c[i * step * 2 + 1];
                    }
                } catch (RuntimeException ex) {
                    p = null;
                }
            }
            if (CACHE.size() >= MAX_CACHE) CACHE.clear();
            CACHE.put(layout, p);
        }
        return p;
    }

    /** Draws the plan of layout into the box l, t, r, b (keeping its proportions). */
    static void draw(Gfx g, String layout, int theme, float l, float t, float r, float b) {
        Theme th = Theme.of(M.clamp(theme, 0, Editor.THEME_NAMES.length - 1));
        float s = Math.min((r - l) / Editor.W, (b - t) / Editor.H);
        float w = Editor.W * s, h = Editor.H * s, x0 = (l + r - w) / 2, y0 = (t + b - h) / 2;
        g.setColor(th.g2);
        g.fillRoundRect(x0, y0, x0 + w, y0 + h, 6);
        float[] p = line(layout);
        if (p == null || p.length < 6) return;
        float[] q = new float[p.length];
        for (int i = 0; i < p.length; i += 2) {
            q[i] = x0 + p[i] * s;
            q[i + 1] = y0 + p[i + 1] * s;
        }
        g.setStrokeWidth(Math.max(2f, Editor.HW * 2.4f * s));
        g.setColor(th.rEdge);
        g.strokePoly(q, q.length / 2, true);
        g.setStrokeWidth(Math.max(1f, Editor.HW * 1.7f * s));
        g.setColor(th.r2);
        g.strokePoly(q, q.length / 2, true);
        g.setStrokeWidth(1f);
    }
}
