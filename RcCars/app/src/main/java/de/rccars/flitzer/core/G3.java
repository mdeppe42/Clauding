package de.rccars.flitzer.core;

/**
 * Drawing helpers for simple 3D shapes in the oblique view. All positions are world coordinates
 * (x, y on the ground, z up); the Gfx must be in view space (x, y*K).
 */
public final class G3 {
    private static final float K = Proj.K, H = Proj.H;
    private static final float[] P = new float[64];

    private G3() {
    }

    public static float vx(float x) {
        return x;
    }

    public static float vy(float y, float z) {
        return y * K - z * H;
    }

    // ------------------------------------------------------------------ shadows

    /** Soft elliptical shadow on the ground centered at (x, y). */
    public static void shadow(Gfx g, float x, float y, float rx, float ry, float alpha) {
        if (rx <= 0 || ry <= 0) return;
        g.save();
        g.translate(x, y * K);
        g.scale(rx, ry * K);
        g.radialGradient(0, 0, 1, M.withAlpha(0xFF000000, (int) (alpha * 255)), 0x00000000);
        g.fillCircle(0, 0, 1);
        g.setColor(0xFF000000);
        g.restore();
    }

    /** Soft rotated shadow (for cars and long objects). */
    public static void shadowRot(Gfx g, float x, float y, float a, float rx, float ry, float alpha) {
        g.save();
        g.translate(x, y * K);
        g.scale(1, K);
        g.rotate(a);
        g.scale(rx, ry);
        g.radialGradient(0, 0, 1, M.withAlpha(0xFF000000, (int) (alpha * 255)), 0x00000000);
        g.fillCircle(0, 0, 1);
        g.setColor(0xFF000000);
        g.restore();
    }

    /** Shadow cast by an object of the given height (blob stretched away from the sun). */
    public static void castShadow(Gfx g, float x, float y, float r, float height, float alpha) {
        float ox = height * Proj.SX * 0.5f, oy = height * Proj.SY * 0.5f;
        shadow(g, x + ox, y + oy, r * 1.15f + height * 0.18f, r * 1.05f + height * 0.2f, alpha);
    }

    // ------------------------------------------------------------------ boxes and prisms

    /** Axis aligned box with automatic shading (top, front and the visible side). */
    public static void box(Gfx g, float x, float y, float z0, float hx, float hy, float h, int color) {
        float l = x - hx, r = x + hx;
        float yb = vy(y + hy, z0), yt = vy(y + hy, z0 + h), ytb = vy(y - hy, z0 + h);
        // front face
        g.linearGradient(0, yt, Proj.lit(color, 0.70f), 0, yb, Proj.lit(color, 0.56f));
        g.fillRect(l, yt, r, yb);
        // top face
        g.linearGradient(l, ytb, Proj.lit(color, 1.04f), r, yt, Proj.lit(color, 0.92f));
        g.fillRect(l, ytb, r, yt);
        g.setColor(Proj.lit(color, 1.12f));
        g.fillRect(l, ytb, r, ytb + 0.8f);
        g.setColor(Proj.lit(color, 0.45f));
        g.fillRect(l, yt - 0.4f, r, yt + 0.4f);
    }

    /** Box with separate top and front colors and no gradient (cheap, for details). */
    public static void boxFlat(Gfx g, float x, float y, float z0, float hx, float hy, float h, int top, int front) {
        float l = x - hx, r = x + hx;
        float yb = vy(y + hy, z0), yt = vy(y + hy, z0 + h), ytb = vy(y - hy, z0 + h);
        g.setColor(front);
        g.fillRect(l, yt, r, yb);
        g.setColor(top);
        g.fillRect(l, ytb, r, yt);
    }

    /**
     * Vertical prism over a convex footprint (world x,y pairs, counter-clockwise or clockwise),
     * drawing the faces turned towards the viewer and the top.
     */
    public static void prism(Gfx g, float[] xy, int n, float z0, float z1, int color) {
        g.setStrokeWidth(0.6f);
        // orientation
        float area = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            area += xy[i * 2] * xy[j * 2 + 1] - xy[j * 2] * xy[i * 2 + 1];
        }
        float sgn = area >= 0 ? 1 : -1;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float ax = xy[i * 2], ay = xy[i * 2 + 1], bx = xy[j * 2], by = xy[j * 2 + 1];
            // outward normal of edge a->b
            float nx = (by - ay) * sgn, ny = -(bx - ax) * sgn;
            float nl = M.len(nx, ny);
            if (nl < 1e-4f) continue;
            nx /= nl;
            ny /= nl;
            if (ny * Proj.CY <= 0.001f) continue;
            float sh = Proj.shade(nx, ny, 0);
            P[0] = ax;
            P[1] = vy(ay, z0);
            P[2] = bx;
            P[3] = vy(by, z0);
            P[4] = bx;
            P[5] = vy(by, z1);
            P[6] = ax;
            P[7] = vy(ay, z1);
            g.setColor(Proj.lit(color, sh * 0.95f));
            g.fillStrokePoly(P, 4);
        }
        for (int i = 0; i < n; i++) {
            P[i * 2] = xy[i * 2];
            P[i * 2 + 1] = vy(xy[i * 2 + 1], z1);
        }
        g.setColor(Proj.lit(color, Proj.shade(0, 0, 1)));
        g.fillStrokePoly(P, n);
    }

    /** Rotated box (yaw a) as a prism. */
    public static void boxRot(Gfx g, float x, float y, float z0, float a, float hx, float hy, float h, int color) {
        float c = M.cos(a), s = M.sin(a);
        float[] q = Q;
        q[0] = x + c * hx - s * hy;
        q[1] = y + s * hx + c * hy;
        q[2] = x - c * hx - s * hy;
        q[3] = y - s * hx + c * hy;
        q[4] = x - c * hx + s * hy;
        q[5] = y - s * hx - c * hy;
        q[6] = x + c * hx + s * hy;
        q[7] = y + s * hx - c * hy;
        prism(g, q, 4, z0, z0 + h, color);
    }

    private static final float[] Q = new float[8];

    /** Gable roof over an axis aligned rectangle, ridge along x. */
    public static void roofX(Gfx g, float x, float y, float z0, float hx, float hy, float rise, int color) {
        g.setStrokeWidth(0.6f);
        float l = x - hx, r = x + hx;
        // back slope (faces north, mostly hidden) is drawn first as the ridge silhouette
        P[0] = l;
        P[1] = vy(y - hy, z0);
        P[2] = r;
        P[3] = vy(y - hy, z0);
        P[4] = r;
        P[5] = vy(y, z0 + rise);
        P[6] = l;
        P[7] = vy(y, z0 + rise);
        g.setColor(Proj.lit(color, 0.95f));
        g.fillStrokePoly(P, 4);
        // front slope
        P[0] = l;
        P[1] = vy(y, z0 + rise);
        P[2] = r;
        P[3] = vy(y, z0 + rise);
        P[4] = r;
        P[5] = vy(y + hy, z0);
        P[6] = l;
        P[7] = vy(y + hy, z0);
        g.linearGradient(0, P[1], Proj.lit(color, 0.92f), 0, P[5], Proj.lit(color, 0.7f));
        g.fillStrokePoly(P, 4);
        g.setColor(Proj.lit(color, 1.15f));
        g.setStrokeWidth(1.2f);
        g.line(l, vy(y, z0 + rise), r, vy(y, z0 + rise));
    }

    // ------------------------------------------------------------------ round shapes

    /** Upright cylinder. */
    public static void cylinder(Gfx g, float x, float y, float z0, float r, float h, int color) {
        float cyB = vy(y, z0), cyT = vy(y, z0 + h), ry = r * K;
        g.linearGradient(x - r, 0, Proj.lit(color, 0.92f), x + r, 0, Proj.lit(color, 0.55f));
        g.fillOval(x, cyB, r, ry);
        g.fillRect(x - r, cyT, x + r, cyB);
        g.setColor(Proj.lit(color, 1.02f));
        g.fillOval(x, cyT, r, ry);
        g.setColor(0xFF000000);
    }

    /** Cylinder with a separate top color. */
    public static void cylinder(Gfx g, float x, float y, float z0, float r, float h, int color, int top) {
        float cyB = vy(y, z0), cyT = vy(y, z0 + h), ry = r * K;
        g.linearGradient(x - r, 0, Proj.lit(color, 0.92f), x + r, 0, Proj.lit(color, 0.55f));
        g.fillOval(x, cyB, r, ry);
        g.fillRect(x - r, cyT, x + r, cyB);
        g.setColor(top);
        g.fillOval(x, cyT, r, ry);
    }

    /** Truncated cone (r0 at the bottom, r1 at the top). */
    public static void frustum(Gfx g, float x, float y, float z0, float r0, float r1, float h, int color, int top) {
        float cyB = vy(y, z0), cyT = vy(y, z0 + h);
        g.linearGradient(x - Math.max(r0, r1), 0, Proj.lit(color, 0.95f), x + Math.max(r0, r1), 0, Proj.lit(color, 0.55f));
        g.fillOval(x, cyB, r0, r0 * K);
        P[0] = x - r0;
        P[1] = cyB;
        P[2] = x + r0;
        P[3] = cyB;
        P[4] = x + r1;
        P[5] = cyT;
        P[6] = x - r1;
        P[7] = cyT;
        g.fillPoly(P, 4);
        if (top != 0) {
            g.setColor(top);
            g.fillOval(x, cyT, r1, r1 * K);
        }
        g.setColor(0xFF000000);
    }

    public static void cone(Gfx g, float x, float y, float z0, float r, float h, int color) {
        float cyB = vy(y, z0), tip = vy(y, z0 + h);
        g.linearGradient(x - r, 0, Proj.lit(color, 1.0f), x + r, 0, Proj.lit(color, 0.55f));
        g.fillOval(x, cyB, r, r * K);
        P[0] = x - r;
        P[1] = cyB;
        P[2] = x + r;
        P[3] = cyB;
        P[4] = x;
        P[5] = tip;
        g.fillPoly(P, 3);
        g.setColor(0xFF000000);
    }

    /** Sphere with a highlight towards the sun. */
    public static void sphere(Gfx g, float x, float y, float z, float r, int color) {
        float cx = x, cy = vy(y, z);
        g.radialGradient(cx - r * 0.38f, cy - r * 0.42f, r * 1.45f, Proj.lit(color, 1.22f), Proj.lit(color, 0.5f));
        g.fillCircle(cx, cy, r);
        g.setColor(0xFF000000);
    }

    /** Ellipsoid seen from the camera: rx sideways, ry along y, rz up. */
    public static void ellipsoid(Gfx g, float x, float y, float z, float rx, float ry, float rz, int color) {
        float cx = x, cy = vy(y, z);
        float sy = M.sqrt(ry * K * ry * K + rz * H * rz * H);
        g.save();
        g.translate(cx, cy);
        g.scale(1, sy / rx);
        g.radialGradient(-rx * 0.38f, -rx * 0.42f, rx * 1.45f, Proj.lit(color, 1.18f), Proj.lit(color, 0.52f));
        g.fillCircle(0, 0, rx);
        g.setColor(0xFF000000);
        g.restore();
    }

    /**
     * Ellipsoid with yaw a: semi axes rl along the heading, rw across, rh up. The exact projected
     * silhouette is filled with a gradient lit from the sun side.
     */
    public static void ellipsoidRot(Gfx g, float x, float y, float z, float a, float rl, float rw, float rh, int color) {
        float c = M.cos(a), s = M.sin(a);
        float a1x = c * rl, a1y = K * s * rl;
        float a2x = -s * rw, a2y = K * c * rw;
        float a3y = -H * rh;
        float cxx = a1x * a1x + a2x * a2x;
        float cxy = a1x * a1y + a2x * a2y;
        float cyy = a1y * a1y + a2y * a2y + a3y * a3y;
        float th = 0.5f * (float) Math.atan2(2 * cxy, cxx - cyy);
        float mid = (cxx + cyy) * 0.5f, dif = M.sqrt((cxx - cyy) * (cxx - cyy) * 0.25f + cxy * cxy);
        float s1 = M.sqrt(Math.max(1e-4f, mid + dif)), s2 = M.sqrt(Math.max(1e-4f, mid - dif));
        float vx = x, vyy = vy(y, z);
        // highlight offset (view) mapped into the unit circle space
        float hx = -0.36f * Math.max(s1, s2), hy = -0.42f * Math.max(s1, s2);
        float ct = M.cos(th), st = M.sin(th);
        float ux = (hx * ct + hy * st) / s1, uy = (-hx * st + hy * ct) / s2;
        g.save();
        g.translate(vx, vyy);
        g.rotate(th);
        g.scale(s1, s2);
        g.radialGradient(ux, uy, 1.5f, Proj.lit(color, 1.2f), Proj.lit(color, 0.5f));
        g.fillCircle(0, 0, 1);
        g.setColor(0xFF000000);
        g.restore();
    }

    /** Horizontal cylinder lying along the x axis (logs, pipes, barrels on their side). */
    public static void cylinderX(Gfx g, float x, float y, float z, float halfLen, float r, int color, int endColor) {
        float cy = vy(y, z + r);
        float ry = M.sqrt(r * K * r * K + r * H * r * H);
        g.linearGradient(0, cy - ry, Proj.lit(color, 1.08f), 0, cy + ry, Proj.lit(color, 0.55f));
        g.fillRoundRect(x - halfLen, cy - ry, x + halfLen, cy + ry, Math.min(ry, halfLen) * 0.3f);
        g.setColor(endColor);
        g.fillOval(x + halfLen, cy, r * 0.32f, ry);
        g.setColor(0xFF000000);
    }

    /** Horizontal cylinder lying along the y axis: we look at its round end. */
    public static void cylinderY(Gfx g, float x, float y, float z, float halfLen, float r, int color, int endColor) {
        float cyFront = vy(y + halfLen, z + r), cyBack = vy(y - halfLen, z + r);
        g.linearGradient(x - r, 0, Proj.lit(color, 1.0f), x + r, 0, Proj.lit(color, 0.55f));
        g.fillRect(x - r, cyBack, x + r, cyFront);
        g.fillCircle(x, cyBack, r);
        g.setColor(endColor);
        g.fillCircle(x, cyFront, r);
        g.setColor(0xFF000000);
    }

    /** Square frustum (obelisks, plinths): half size r0 at the bottom, r1 at the top. */
    public static void frustumSquare(Gfx g, float x, float y, float z0, float r0, float r1, float h, int color) {
        g.setStrokeWidth(0.6f);
        float z1 = z0 + h;
        // side faces (lean inwards, so they are slightly visible)
        for (int s = -1; s <= 1; s += 2) {
            P[0] = x + s * r0;
            P[1] = vy(y - r0, z0);
            P[2] = x + s * r0;
            P[3] = vy(y + r0, z0);
            P[4] = x + s * r1;
            P[5] = vy(y + r1, z1);
            P[6] = x + s * r1;
            P[7] = vy(y - r1, z1);
            g.setColor(Proj.lit(color, s < 0 ? 0.82f : 0.5f));
            g.fillStrokePoly(P, 4);
        }
        P[0] = x - r0;
        P[1] = vy(y + r0, z0);
        P[2] = x + r0;
        P[3] = vy(y + r0, z0);
        P[4] = x + r1;
        P[5] = vy(y + r1, z1);
        P[6] = x - r1;
        P[7] = vy(y + r1, z1);
        g.linearGradient(x - r0, 0, Proj.lit(color, 0.78f), x + r0, 0, Proj.lit(color, 0.6f));
        g.fillPoly(P, 4);
        P[0] = x - r1;
        P[1] = vy(y - r1, z1);
        P[2] = x + r1;
        P[3] = vy(y - r1, z1);
        P[4] = x + r1;
        P[5] = vy(y + r1, z1);
        P[6] = x - r1;
        P[7] = vy(y + r1, z1);
        g.setColor(Proj.lit(color, 1.0f));
        g.fillStrokePoly(P, 4);
    }

    // ------------------------------------------------------------------ lines and polygons

    public static void line(Gfx g, float x1, float y1, float z1, float x2, float y2, float z2) {
        g.line(x1, vy(y1, z1), x2, vy(y2, z2));
    }

    /** Filled 3D quad. */
    public static void quad(Gfx g, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                            float x4, float y4, float z4) {
        P[0] = x1;
        P[1] = vy(y1, z1);
        P[2] = x2;
        P[3] = vy(y2, z2);
        P[4] = x3;
        P[5] = vy(y3, z3);
        P[6] = x4;
        P[7] = vy(y4, z4);
        g.fillStrokePoly(P, 4);
    }

    /** Flat polygon on the ground plane at height z (world x,y pairs). */
    public static void ground(Gfx g, float[] xy, int n, float z) {
        for (int i = 0; i < n; i++) {
            P[i * 2] = xy[i * 2];
            P[i * 2 + 1] = vy(xy[i * 2 + 1], z);
        }
        g.fillPoly(P, n);
    }
}
