package de.rccars.flitzer.core;

/**
 * Perspective drawing for the menu scenes: a camera at height eye looking straight ahead (screen x =
 * cx + f * x / z, screen y = hy + f * (eye - y) / z), boxes, faces and shapes drawn on planes (walls,
 * floors, the front of a cabinet). Each painter has its own scratch arrays.
 */
abstract class ScenePainter {
    /** Bottom of the layers that reach the lower edge (a little below it, for the vertical drift). */
    static final float BOT = Game.VH + 12f;
    final int vw;
    final int quality;
    final float[] P = new float[512];
    float cx, hy, f, eye;

    ScenePainter(int vw, int quality) {
        this.vw = vw;
        this.quality = quality;
    }

    void cam(float hy, float f, float eye) {
        this.cx = vw / 2f;
        this.hy = hy;
        this.f = f;
        this.eye = eye;
    }

    float X(float x, float z) {
        return cx + f * x / z;
    }

    float Y(float y, float z) {
        return hy + f * (eye - y) / z;
    }

    /** World x at depth z that appears at screen x sx. */
    float wx(float sx, float z) {
        return (sx - cx) * z / f;
    }

    /** Size on screen of length s at depth z. */
    float px(float s, float z) {
        return f * s / z;
    }

    void quad(Gfx g, float ax, float ay, float bx, float by, float cx2, float cy2, float dx, float dy) {
        P[0] = ax;
        P[1] = ay;
        P[2] = bx;
        P[3] = by;
        P[4] = cx2;
        P[5] = cy2;
        P[6] = dx;
        P[7] = dy;
        g.fillPoly(P, 4);
    }

    /** A quad on the ground (or at height y) from world corners (x, z). */
    void ground(Gfx g, float y, float x0, float z0, float x1, float z1, float x2, float z2, float x3, float z3) {
        quad(g, X(x0, z0), Y(y, z0), X(x1, z1), Y(y, z1), X(x2, z2), Y(y, z2), X(x3, z3), Y(y, z3));
    }

    /** A level rectangle at height y between x0..x1 and z0..z1. */
    void level(Gfx g, float y, float x0, float x1, float z0, float z1) {
        ground(g, y, x0, z0, x1, z0, x1, z1, x0, z1);
    }

    /** A vertical face at depth z (facing the camera): a plain rectangle on screen. */
    void front(Gfx g, float x0, float x1, float y0, float y1, float z) {
        g.fillRect(X(x0, z), Y(y1, z), X(x1, z), Y(y0, z));
    }

    /** A vertical face along the depth at world x from z0 to z1. */
    void side(Gfx g, float x, float z0, float z1, float y0, float y1) {
        quad(g, X(x, z0), Y(y1, z0), X(x, z1), Y(y1, z1), X(x, z1), Y(y0, z1), X(x, z0), Y(y0, z0));
    }

    /** A box: its front, the side towards the middle of the screen and its top if seen from above. */
    void box(Gfx g, float x0, float x1, float z0, float z1, float y0, float y1, int col) {
        if (eye > y1) {
            g.setColor(M.lighter(col, 0.18f));
            quad(g, X(x0, z0), Y(y1, z0), X(x1, z0), Y(y1, z0), X(x1, z1), Y(y1, z1), X(x0, z1), Y(y1, z1));
        } else if (eye < y0) {
            g.setColor(M.darker(col, 0.35f));
            quad(g, X(x0, z0), Y(y0, z0), X(x1, z0), Y(y0, z0), X(x1, z1), Y(y0, z1), X(x0, z1), Y(y0, z1));
        }
        if (x0 > 0) {
            g.setColor(M.darker(col, 0.22f));
            side(g, x0, z0, z1, y0, y1);
        } else if (x1 < 0) {
            g.setColor(M.darker(col, 0.22f));
            side(g, x1, z0, z1, y0, y1);
        }
        g.setColor(col);
        front(g, x0, x1, y0, y1, z0);
    }

    static int pick(boolean dusk, int day, int evening) {
        return dusk ? evening : day;
    }

    // ------------------------------------------------------------------ shapes on a plane

    private final float[] RING = new float[40];
    private float ox, oy, oz, ux, uy, uz, vx, vy, vz;
    float SX, SY;

    /** Sets the plane for the p* methods: point = o + u * U + v * V. */
    void plane(float ox, float oy, float oz, float ux, float uy, float uz, float vx, float vy, float vz) {
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.ux = ux;
        this.uy = uy;
        this.uz = uz;
        this.vx = vx;
        this.vy = vy;
        this.vz = vz;
    }

    /** A wall at world x (u runs into the depth, v up). */
    void wallPlane(float x) {
        plane(x, 0, 0, 0, 0, 1, 0, 1, 0);
    }

    /** A face at depth z (u runs to the right, v up). */
    void frontPlane(float z) {
        plane(0, 0, z, 1, 0, 0, 0, 1, 0);
    }

    /** Projects plane point (u, v) to SX, SY. */
    void pp(float u, float v) {
        float x = ox + u * ux + v * vx, y = oy + u * uy + v * vy, z = oz + u * uz + v * vz;
        z = Math.max(z, 0.05f);
        SX = X(x, z);
        SY = Y(y, z);
    }

    private void put(int i, float u, float v) {
        pp(u, v);
        P[i * 2] = SX;
        P[i * 2 + 1] = SY;
    }

    void prect(Gfx g, float u0, float v0, float u1, float v1) {
        put(0, u0, v0);
        put(1, u1, v0);
        put(2, u1, v1);
        put(3, u0, v1);
        g.fillPoly(P, 4);
    }

    /** A quad on the plane from four (u, v) corners. */
    void pquad(Gfx g, float u0, float v0, float u1, float v1, float u2, float v2, float u3, float v3) {
        put(0, u0, v0);
        put(1, u1, v1);
        put(2, u2, v2);
        put(3, u3, v3);
        g.fillPoly(P, 4);
    }

    /** A bar of width w from (u0, v0) to (u1, v1). */
    void pbar(Gfx g, float u0, float v0, float u1, float v1, float w) {
        float du = u1 - u0, dv = v1 - v0, l = (float) Math.sqrt(du * du + dv * dv);
        if (l < 1e-5f) return;
        float nu = -dv / l * w / 2, nv = du / l * w / 2;
        pquad(g, u0 + nu, v0 + nv, u1 + nu, v1 + nv, u1 - nu, v1 - nv, u0 - nu, v0 - nv);
    }

    /** An ellipse on the plane. */
    void poval(Gfx g, float cu, float cv, float ru, float rv) {
        int n = 18;
        for (int i = 0; i < n; i++) {
            float a = i * M.TAU / n;
            put(i, cu + M.cos(a) * ru, cv + M.sin(a) * rv);
        }
        g.fillPoly(P, n);
    }

    /** A ring on the plane. */
    void pring(Gfx g, float cu, float cv, float r, float w) {
        int n = 18;
        for (int i = 0; i <= n; i++) {
            float a = i * M.TAU / n;
            pp(cu + M.cos(a) * r, cv + M.sin(a) * r);
            RING[i * 2] = SX;
            RING[i * 2 + 1] = SY;
        }
        g.setStrokeWidth(Math.max(1f, w));
        g.strokePoly(RING, n + 1, false);
    }

    /** A polygon on the plane from (u, v) pairs. */
    void ppoly(Gfx g, float[] uv, int n) {
        for (int i = 0; i < n; i++) put(i, uv[i * 2], uv[i * 2 + 1]);
        g.fillPoly(P, n);
    }

    /** Screen size of one plane unit along v at (u, v) (for line widths). */
    float pscale(float u, float v) {
        pp(u, v);
        float y0 = SY;
        pp(u, v + 1f);
        return Math.abs(SY - y0);
    }
}
