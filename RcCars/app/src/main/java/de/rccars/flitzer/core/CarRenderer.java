package de.rccars.flitzer.core;

/**
 * Draws the RC cars as small shaded 3D models (lofted body, cabin, wheels, details) in the oblique
 * view. Faces are transformed, back-face culled, lit (diffuse + specular) and depth sorted.
 */
public final class CarRenderer {
    private static final int MAXF = 220;
    private static final int MAXV = 12;
    // face buffers
    private static final float[] FX = new float[MAXF * MAXV], FY = new float[MAXF * MAXV], FZ = new float[MAXF * MAXV];
    private static final int[] FN = new int[MAXF], FCOL = new int[MAXF], FKIND = new int[MAXF], ORDER = new int[MAXF];
    private static final float[] FDEPTH = new float[MAXF], FREFX = new float[MAXF], FREFY = new float[MAXF],
            FREFZ = new float[MAXF], FWIDTH = new float[MAXF];
    private static int nf;
    private static final float[] PT = new float[MAXV * 2];

    private static final int K_PAINT = 0;   // glossy paint
    private static final int K_MATTE = 1;
    private static final int K_GLASS = 2;
    private static final int K_LIGHT = 3;   // emissive, no shading
    private static final int K_LINE = 4;    // tube between two points
    private static final int K_DECAL = 5;   // matte, drawn above the surface below

    // current transform
    private static float cx, cy, cz, ca, sa, cp, sp, cr, sr;
    private static float refU, refV, refW;

    private CarRenderer() {
    }

    // ------------------------------------------------------------------ transform

    private static float tu, tv, tw;

    private static void xf(float u, float v, float w) {
        // roll about u, pitch about v, then yaw
        float v1 = v * cr + w * sr;
        float w1 = w * cr - v * sr;
        float u2 = u * cp - w1 * sp;
        float w2 = w1 * cp + u * sp;
        tu = cx + u2 * ca - v1 * sa;
        tv = cy + u2 * sa + v1 * ca;
        tw = cz + w2;
    }

    private static int begin(int kind, int color) {
        if (nf >= MAXF) return -1;
        FN[nf] = 0;
        FKIND[nf] = kind;
        FCOL[nf] = color;
        xf(refU, refV, refW);
        FREFX[nf] = tu;
        FREFY[nf] = tv;
        FREFZ[nf] = tw;
        return nf;
    }

    private static void vtx(float u, float v, float w) {
        int f = nf;
        int k = FN[f];
        if (k >= MAXV) return;
        xf(u, v, w);
        FX[f * MAXV + k] = tu;
        FY[f * MAXV + k] = tv;
        FZ[f * MAXV + k] = tw;
        FN[f] = k + 1;
    }

    private static void end() {
        if (FN[nf] >= 2) nf++;
    }

    private static void quad(int kind, int col, float u1, float v1, float w1, float u2, float v2, float w2,
                             float u3, float v3, float w3, float u4, float v4, float w4) {
        if (begin(kind, col) < 0) return;
        vtx(u1, v1, w1);
        vtx(u2, v2, w2);
        vtx(u3, v3, w3);
        vtx(u4, v4, w4);
        end();
    }

    private static void tube(int col, float width, float u1, float v1, float w1, float u2, float v2, float w2) {
        if (begin(K_LINE, col) < 0) return;
        vtx(u1, v1, w1);
        vtx(u2, v2, w2);
        FWIDTH[nf] = width;
        end();
    }

    /** Box in local coordinates (center u, v, w = bottom). */
    private static void box(int kind, int col, float u, float v, float w, float hu, float hv, float h) {
        float ou = refU, ov = refV, ow = refW;
        refU = u;
        refV = v;
        refW = w + h / 2;
        float u0 = u - hu, u1 = u + hu, v0 = v - hv, v1 = v + hv, w0 = w, w1 = w + h;
        quad(kind, col, u0, v0, w1, u1, v0, w1, u1, v1, w1, u0, v1, w1); // top
        quad(kind, col, u1, v0, w0, u1, v1, w0, u1, v1, w1, u1, v0, w1); // front
        quad(kind, col, u0, v0, w0, u0, v1, w0, u0, v1, w1, u0, v0, w1); // back
        quad(kind, col, u0, v0, w0, u1, v0, w0, u1, v0, w1, u0, v0, w1); // left
        quad(kind, col, u0, v1, w0, u1, v1, w0, u1, v1, w1, u0, v1, w1); // right
        refU = ou;
        refV = ov;
        refW = ow;
    }

    // ------------------------------------------------------------------ lofted shapes

    /**
     * Lofted body: sections of (u, hwBottom, zBottom, hwShoulder, zShoulder, hwTop, zTop), u and the
     * half widths as fractions of the half length / half width. Colors: lower side, upper side, top, front cap, back cap.
     */
    private static void loft(float[] s, float hl, float hwid, int kLow, int cLow, int kUp, int cUp, int kTop, int cTop,
                             int kFront, int cFront, int kBack, int cBack) {
        int n = s.length / 7;
        float ou = refU, ov = refV, ow = refW;
        float uMin = s[0] * hl, uMax = s[(n - 1) * 7] * hl;
        refU = (uMin + uMax) / 2;
        refV = 0;
        refW = (s[2] + s[6]) / 2;
        for (int i = 0; i + 1 < n; i++) {
            int a = i * 7, b = (i + 1) * 7;
            float ua = s[a] * hl, ub = s[b] * hl;
            for (int side = -1; side <= 1; side += 2) {
                // lower side: bottom -> shoulder
                quad(kLow, cLow, ua, side * s[a + 1] * hwid, s[a + 2], ub, side * s[b + 1] * hwid, s[b + 2],
                        ub, side * s[b + 3] * hwid, s[b + 4], ua, side * s[a + 3] * hwid, s[a + 4]);
                // upper side: shoulder -> top edge
                quad(kUp, cUp, ua, side * s[a + 3] * hwid, s[a + 4], ub, side * s[b + 3] * hwid, s[b + 4],
                        ub, side * s[b + 5] * hwid, s[b + 6], ua, side * s[a + 5] * hwid, s[a + 6]);
            }
            quad(kTop, cTop, ua, -s[a + 5] * hwid, s[a + 6], ub, -s[b + 5] * hwid, s[b + 6],
                    ub, s[b + 5] * hwid, s[b + 6], ua, s[a + 5] * hwid, s[a + 6]);
        }
        cap(s, 0, hl, hwid, kBack, cBack);
        cap(s, (n - 1) * 7, hl, hwid, kFront, cFront);
        refU = ou;
        refV = ov;
        refW = ow;
    }

    private static void cap(float[] s, int a, float hl, float hwid, int kind, int col) {
        if (begin(kind, col) < 0) return;
        float u = s[a] * hl;
        vtx(u, -s[a + 1] * hwid, s[a + 2]);
        vtx(u, -s[a + 3] * hwid, s[a + 4]);
        vtx(u, -s[a + 5] * hwid, s[a + 6]);
        vtx(u, s[a + 5] * hwid, s[a + 6]);
        vtx(u, s[a + 3] * hwid, s[a + 4]);
        vtx(u, s[a + 1] * hwid, s[a + 2]);
        end();
    }

    private static float topZ(float[] s, float uf) {
        int n = s.length / 7;
        if (uf <= s[0]) return s[6];
        for (int i = 0; i + 1 < n; i++) {
            float a = s[i * 7], b = s[(i + 1) * 7];
            if (uf <= b) return M.lerp(s[i * 7 + 6], s[(i + 1) * 7 + 6], (uf - a) / Math.max(1e-4f, b - a));
        }
        return s[(n - 1) * 7 + 6];
    }

    private static float topW(float[] s, float uf) {
        int n = s.length / 7;
        if (uf <= s[0]) return s[5];
        for (int i = 0; i + 1 < n; i++) {
            float a = s[i * 7], b = s[(i + 1) * 7];
            if (uf <= b) return M.lerp(s[i * 7 + 5], s[(i + 1) * 7 + 5], (uf - a) / Math.max(1e-4f, b - a));
        }
        return s[(n - 1) * 7 + 5];
    }

    /** Stripe decal along the top of a loft from uf0 to uf1, half width vf (fraction of the half width). */
    private static void stripe(float[] s, float hl, float hwid, float uf0, float uf1, float vOff, float vf, int col) {
        float ow = refW;
        refW = -100;
        int steps = 4;
        for (int i = 0; i < steps; i++) {
            float a = M.lerp(uf0, uf1, i / (float) steps), b = M.lerp(uf0, uf1, (i + 1) / (float) steps);
            float za = topZ(s, a) + 0.25f, zb = topZ(s, b) + 0.25f;
            float wa = Math.min(vf, topW(s, a)), wb = Math.min(vf, topW(s, b));
            quad(K_DECAL, col, a * hl, (vOff - wa) * hwid, za, b * hl, (vOff - wb) * hwid, zb,
                    b * hl, (vOff + wb) * hwid, zb, a * hl, (vOff + wa) * hwid, za);
        }
        refW = ow;
    }

    private static final int WSEG = 12;

    /** Wheel with axis along v, centered at (u, v, w), radius r, half width hw. */
    private static void wheel(float u, float v, float w, float r, float hw, float steerA, float spin, int rim) {
        float ou = refU, ov = refV, ow = refW;
        refU = u;
        refV = v;
        refW = w;
        float cs = M.cos(steerA), ss = M.sin(steerA);
        int stripes = (int) Math.floor(spin * 2f);
        for (int k = 0; k < WSEG; k++) {
            float a0 = k * M.TAU / WSEG, a1 = (k + 1) * M.TAU / WSEG;
            float c0 = M.cos(a0) * r, s0 = M.sin(a0) * r, c1 = M.cos(a1) * r, s1 = M.sin(a1) * r;
            int col = ((k + stripes) & 1) == 0 ? 0xFF262626 : 0xFF1A1A1A;
            // tread quad: points (u + c, v +- hw, w + s), rotated by steering around the wheel center
            if (begin(K_MATTE, col) < 0) break;
            wv(u, v, w, c0, -hw, s0, cs, ss);
            wv(u, v, w, c1, -hw, s1, cs, ss);
            wv(u, v, w, c1, hw, s1, cs, ss);
            wv(u, v, w, c0, hw, s0, cs, ss);
            end();
        }
        for (int side = -1; side <= 1; side += 2) {
            if (begin(K_MATTE, 0xFF2B2B2B) < 0) break;
            for (int k = 0; k < WSEG; k++) {
                float a0 = k * M.TAU / WSEG;
                wv(u, v, w, M.cos(a0) * r, side * hw, M.sin(a0) * r, cs, ss);
            }
            end();
            if (begin(K_DECAL, rim) < 0) break;
            for (int k = 0; k < 8; k++) {
                float a0 = k * M.TAU / 8 + spin;
                wv(u, v, w, M.cos(a0) * r * 0.58f, side * (hw + 0.2f), M.sin(a0) * r * 0.58f, cs, ss);
            }
            end();
        }
        refU = ou;
        refV = ov;
        refW = ow;
    }

    private static void wv(float u, float v, float w, float du, float dv, float dw, float cs, float ss) {
        vtx(u + du * cs - dv * ss, v + du * ss + dv * cs, w + dw);
    }

    // ------------------------------------------------------------------ models

    private static final float[] RACER_BODY = {
            -1.00f, 0.84f, 3.5f, 0.92f, 9.0f, 0.80f, 11.0f,
            -0.72f, 0.96f, 3.0f, 1.00f, 10.0f, 0.88f, 12.2f,
            -0.20f, 0.96f, 3.0f, 1.00f, 10.0f, 0.88f, 12.0f,
            0.30f, 0.95f, 3.0f, 0.99f, 8.6f, 0.82f, 9.8f,
            0.78f, 0.82f, 3.5f, 0.86f, 6.6f, 0.64f, 7.4f,
            1.00f, 0.64f, 4.0f, 0.66f, 5.6f, 0.48f, 6.2f};
    private static final float[] RACER_CABIN = {
            -0.62f, 0.72f, 11.6f, 0.68f, 15.0f, 0.50f, 16.6f,
            -0.30f, 0.74f, 12.0f, 0.70f, 16.5f, 0.56f, 18.4f,
            0.02f, 0.72f, 11.8f, 0.66f, 15.6f, 0.50f, 17.2f,
            0.26f, 0.64f, 10.2f, 0.56f, 11.6f, 0.40f, 12.0f};
    private static final float[] BUGGY_BODY = {
            -1.00f, 0.50f, 5.0f, 0.56f, 11.0f, 0.46f, 12.0f,
            -0.45f, 0.62f, 4.0f, 0.68f, 12.0f, 0.58f, 13.2f,
            0.35f, 0.56f, 4.0f, 0.60f, 10.0f, 0.48f, 11.0f,
            0.80f, 0.46f, 5.0f, 0.48f, 9.0f, 0.36f, 9.6f,
            1.00f, 0.36f, 6.5f, 0.38f, 8.6f, 0.28f, 9.0f};
    private static final float[] TRUCK_BODY = {
            -1.00f, 0.86f, 14.0f, 0.90f, 23.0f, 0.86f, 24.0f,
            -0.12f, 0.90f, 14.0f, 0.92f, 23.5f, 0.88f, 24.5f,
            0.62f, 0.90f, 14.0f, 0.92f, 22.0f, 0.84f, 23.2f,
            1.00f, 0.80f, 15.0f, 0.82f, 20.0f, 0.70f, 21.0f};
    private static final float[] TRUCK_CABIN = {
            -0.40f, 0.86f, 23.8f, 0.84f, 28.0f, 0.70f, 35.0f,
            0.05f, 0.86f, 23.8f, 0.84f, 28.0f, 0.70f, 35.2f,
            0.30f, 0.84f, 23.2f, 0.82f, 26.0f, 0.66f, 28.0f};

    private static void buildRacer(Car c, int color, float hl, float hwid, float steer, float spin) {
        int dark = Proj.lit(color, 0.55f);
        loft(RACER_BODY, hl, hwid, K_PAINT, Proj.lit(color, 0.9f), K_PAINT, color, K_PAINT, color,
                K_PAINT, color, K_MATTE, dark);
        loft(RACER_CABIN, hl, hwid, K_PAINT, color, K_GLASS, 0xFF1D2A33, K_PAINT, color,
                K_GLASS, 0xFF1D2A33, K_GLASS, 0xFF1D2A33);
        stripe(RACER_BODY, hl, hwid, 0.30f, 0.98f, -0.16f, 0.07f, 0xFFF5F5F5);
        stripe(RACER_BODY, hl, hwid, 0.30f, 0.98f, 0.16f, 0.07f, 0xFFF5F5F5);
        stripe(RACER_CABIN, hl, hwid, -0.55f, 0.0f, 0f, 0.14f, 0xFFF5F5F5);
        // rear wing
        float wu = -0.9f * hl;
        box(K_MATTE, 0xFF212121, wu, -hwid * 0.55f, 11, 1.2f, 1.2f, 6.5f);
        box(K_MATTE, 0xFF212121, wu, hwid * 0.55f, 11, 1.2f, 1.2f, 6.5f);
        box(K_PAINT, Proj.lit(color, 0.85f), wu - 0.5f, 0, 17.2f, 4.2f, hwid * 1.02f, 1.6f);
        lights(hl, hwid, 5.0f, 0.62f, 1.6f);
        float wr = 7.2f;
        float wy = hwid * 0.98f - 3.0f;
        wheel(0.6f * hl, -wy, wr, wr, 3.2f, steer, spin, 0xFFCFD8DC);
        wheel(0.6f * hl, wy, wr, wr, 3.2f, steer, spin, 0xFFCFD8DC);
        wheel(-0.6f * hl, -wy, wr, wr + 0.4f, 3.6f, 0, spin, 0xFFCFD8DC);
        wheel(-0.6f * hl, wy, wr, wr + 0.4f, 3.6f, 0, spin, 0xFFCFD8DC);
    }

    private static void buildBuggy(Car c, int color, float hl, float hwid, float steer, float spin) {
        loft(BUGGY_BODY, hl, hwid, K_PAINT, Proj.lit(color, 0.9f), K_PAINT, color, K_PAINT, color,
                K_PAINT, color, K_MATTE, Proj.lit(color, 0.5f));
        // engine and seat
        box(K_MATTE, 0xFF37474F, -0.78f * hl, 0, 12, 0.2f * hl, hwid * 0.32f, 6.5f);
        box(K_MATTE, 0xFF90A4AE, -0.92f * hl, hwid * 0.2f, 15, 1.6f, 1.6f, 6f);
        box(K_MATTE, 0xFF212121, -0.2f * hl, 0, 12.5f, 0.12f * hl, hwid * 0.3f, 3.5f);
        box(K_MATTE, 0xFF212121, -0.3f * hl, 0, 13, 0.04f * hl, hwid * 0.3f, 8f);
        stripe(BUGGY_BODY, hl, hwid, 0.35f, 0.98f, 0, 0.1f, 0xFFF5F5F5);
        // roll cage
        int cage = 0xFF263238;
        float hu = 0.12f * hl, ru = -0.48f * hl, vw = hwid * 0.52f;
        tube(cage, 1.7f, hu, -vw, 12, hu, -vw * 0.8f, 24);
        tube(cage, 1.7f, hu, vw, 12, hu, vw * 0.8f, 24);
        tube(cage, 1.7f, ru, -vw, 13, ru, -vw * 0.8f, 25);
        tube(cage, 1.7f, ru, vw, 13, ru, vw * 0.8f, 25);
        tube(cage, 1.7f, hu, -vw * 0.8f, 24, ru, -vw * 0.8f, 25);
        tube(cage, 1.7f, hu, vw * 0.8f, 24, ru, vw * 0.8f, 25);
        tube(cage, 1.7f, ru, -vw * 0.8f, 25, ru, vw * 0.8f, 25);
        tube(cage, 1.7f, hu, -vw * 0.8f, 24, hu, vw * 0.8f, 24);
        tube(cage, 1.4f, ru, -vw * 0.8f, 25, -0.95f * hl, -vw * 0.6f, 12);
        tube(cage, 1.4f, ru, vw * 0.8f, 25, -0.95f * hl, vw * 0.6f, 12);
        // front bumper
        tube(0xFF455A64, 1.8f, 1.02f * hl, -hwid * 0.45f, 7, 1.02f * hl, hwid * 0.45f, 7);
        // light bar
        box(K_MATTE, 0xFF212121, hu, 0, 24.4f, 1.0f, vw * 0.6f, 1.4f);
        lights(hl, hwid * 0.6f, 7.0f, 0.5f, 1.4f);
        float wr = 9.6f;
        float wy = hwid * 1.02f - 3.2f;
        wheel(0.62f * hl, -wy, wr, wr, 3.8f, steer, spin, 0xFFFFC107);
        wheel(0.62f * hl, wy, wr, wr, 3.8f, steer, spin, 0xFFFFC107);
        wheel(-0.6f * hl, -wy, wr + 0.6f, wr + 0.6f, 4.4f, 0, spin, 0xFFFFC107);
        wheel(-0.6f * hl, wy, wr + 0.6f, wr + 0.6f, 4.4f, 0, spin, 0xFFFFC107);
    }

    private static void buildTruck(Car c, int color, float hl, float hwid, float steer, float spin) {
        // chassis
        box(K_MATTE, 0xFF303030, 0, 0, 8.5f, hl * 0.8f, hwid * 0.42f, 6f);
        loft(TRUCK_BODY, hl, hwid, K_PAINT, Proj.lit(color, 0.88f), K_PAINT, color, K_PAINT, color,
                K_PAINT, Proj.lit(color, 0.92f), K_MATTE, Proj.lit(color, 0.5f));
        loft(TRUCK_CABIN, hl, hwid, K_PAINT, color, K_GLASS, 0xFF1D2A33, K_PAINT, color,
                K_GLASS, 0xFF1D2A33, K_PAINT, Proj.lit(color, 0.8f));
        // truck bed (dark inner floor)
        refW = -100;
        quad(K_DECAL, Proj.lit(color, 0.45f), -0.95f * hl, -hwid * 0.74f, 24.3f, -0.5f * hl, -hwid * 0.74f, 24.4f,
                -0.5f * hl, hwid * 0.74f, 24.4f, -0.95f * hl, hwid * 0.74f, 24.3f);
        refW = 10;
        stripe(TRUCK_BODY, hl, hwid, 0.32f, 0.98f, 0, 0.42f, Proj.lit(color, 0.75f));
        stripe(TRUCK_BODY, hl, hwid, -0.95f, -0.5f, 0, 0.1f, 0xFFF5F5F5);
        // roof lights
        for (int k = -1; k <= 1; k++) box(K_LIGHT, 0xFFFFE082, -0.05f * hl, k * hwid * 0.3f, 35, 1.0f, 1.4f, 1.4f);
        // bull bar
        tube(0xFF9E9E9E, 2.0f, 1.04f * hl, -hwid * 0.6f, 13, 1.04f * hl, hwid * 0.6f, 13);
        tube(0xFF9E9E9E, 1.6f, 1.04f * hl, -hwid * 0.5f, 13, 1.0f * hl, -hwid * 0.5f, 20);
        tube(0xFF9E9E9E, 1.6f, 1.04f * hl, hwid * 0.5f, 13, 1.0f * hl, hwid * 0.5f, 20);
        lights(hl, hwid, 18.0f, 0.62f, 1.8f);
        float wr = 12.2f;
        float wy = hwid * 1.0f - 2.6f;
        wheel(0.6f * hl, -wy, wr, wr, 5f, steer, spin, 0xFFB0BEC5);
        wheel(0.6f * hl, wy, wr, wr, 5f, steer, spin, 0xFFB0BEC5);
        wheel(-0.6f * hl, -wy, wr, wr, 5f, 0, spin, 0xFFB0BEC5);
        wheel(-0.6f * hl, wy, wr, wr, 5f, 0, spin, 0xFFB0BEC5);
    }

    /** Head and tail lights on the front and back caps. */
    private static void lights(float hl, float hwid, float z, float vf, float size) {
        for (int side = -1; side <= 1; side += 2) {
            float v = side * vf * hwid;
            quad(K_LIGHT, 0xFFFFF8E1, hl + 0.3f, v - size, z - size * 0.6f, hl + 0.3f, v + size, z - size * 0.6f,
                    hl + 0.3f, v + size, z + size * 0.6f, hl + 0.3f, v - size, z + size * 0.6f);
            quad(K_LIGHT, 0xFFE53935, -hl - 0.3f, v - size, z - size * 0.5f, -hl - 0.3f, v + size, z - size * 0.5f,
                    -hl - 0.3f, v + size, z + size * 0.5f, -hl - 0.3f, v - size, z + size * 0.5f);
        }
    }

    // ------------------------------------------------------------------ generic models (vehicles in the scenery)

    public static void beginModel(float x, float y, float z, float a) {
        cx = x;
        cy = y;
        cz = z;
        ca = M.cos(a);
        sa = M.sin(a);
        cp = 1;
        sp = 0;
        cr = 1;
        sr = 0;
        nf = 0;
        refU = 0;
        refV = 0;
        refW = 0;
    }

    public static void modelBox(int color, boolean glossy, float u, float v, float w, float hu, float hv, float h) {
        box(glossy ? K_PAINT : K_MATTE, color, u, v, w, hu, hv, h);
    }

    /** Drum / wheel with its axis across (v). */
    public static void modelWheel(float u, float v, float w, float r, float hw, int rim, float spin) {
        wheel(u, v, w, r, hw, 0, spin, rim);
    }

    public static void modelTube(int color, float width, float u1, float v1, float w1, float u2, float v2, float w2) {
        tube(color, width, u1, v1, w1, u2, v2, w2);
    }

    public static void modelLight(int color, float u, float v, float w, float size) {
        box(K_LIGHT, color, u, v, w, size, size, size * 2);
    }

    public static void endModel(Gfx g) {
        render(g);
    }

    // ------------------------------------------------------------------ drawing

    /** Soft shadow under a car standing on ground height gz. */
    public static void shadow(Gfx g, Car c, float gz) {
        float h = Math.max(0, c.z - gz);
        float a = M.clamp(0.5f - h / 260f, 0.1f, 0.5f);
        float grow = 1f + h / 180f;
        // cast shadow, falling away from the sun like the shadows of the scenery
        float off = h + 9f;
        G3.shadowRot(g, c.x + off * Proj.SX, Proj.vy(c.y + off * Proj.SY, gz) / Proj.K, c.a,
                c.spec.length * 0.64f * grow, c.spec.width * 0.78f * grow, a * 0.8f);
        // dark contact shadow right under the wheels
        if (h < 30) {
            float k = 1f - h / 30f;
            G3.shadowRot(g, c.x + 1.5f, Proj.vy(c.y + 1.5f, gz) / Proj.K, c.a, c.spec.length * 0.56f, c.spec.width * 0.62f,
                    0.55f * k);
        }
    }

    public static void draw(Gfx g, Car c, float extraPitch, float extraRoll) {
        draw(g, c.spec.style, c.spec.length, c.spec.width, c.color, c.x, c.y, c.z, c.a,
                c.pitch + extraPitch, c.roll + extraRoll, c.steer * 0.5f, c.wheelSpin, c.turbo > 0);
    }

    /** Draws a car model in view space at world position (x, y, z) with yaw a. */
    public static void draw(Gfx g, int style, float len, float wid, int color, float x, float y, float z, float a,
                            float pitch, float roll, float steer, float spin, boolean glow) {
        cx = x;
        cy = y;
        cz = z;
        ca = M.cos(a);
        sa = M.sin(a);
        cp = M.cos(pitch);
        sp = M.sin(pitch);
        cr = M.cos(roll);
        sr = M.sin(roll);
        nf = 0;
        float hl = len * 0.5f, hwid = wid * 0.5f;
        refU = 0;
        refV = 0;
        refW = 10;
        if (style == CarSpec.STYLE_BUGGY) buildBuggy(null, color, hl, hwid, steer, spin);
        else if (style == CarSpec.STYLE_TRUCK) buildTruck(null, color, hl, hwid, steer, spin);
        else buildRacer(null, color, hl, hwid, steer, spin);
        render(g);
        if (glow) {
            float ex = x - ca * (hl + 3), ey = y - sa * (hl + 3);
            float vy = Proj.vy(ey, z + 8);
            g.radialGradient(ex, vy, 14, 0xAAFFB300, 0x00FF6F00);
            g.fillCircle(ex, vy, 14);
            g.setColor(0xFF000000);
        }
    }

    private static void render(Gfx g) {
        int vis = 0;
        for (int f = 0; f < nf; f++) {
            int n = FN[f];
            int o = f * MAXV;
            float dsum = 0;
            for (int k = 0; k < n; k++) dsum += FY[o + k] * Proj.CY + FZ[o + k] * Proj.CZ;
            float depth = dsum / n;
            if (FKIND[f] == K_LINE) {
                FDEPTH[f] = depth + 0.4f;
                ORDER[vis++] = f;
                continue;
            }
            // normal (Newell), oriented away from the reference point
            float nx = 0, ny = 0, nz = 0, mx = 0, my = 0, mz = 0;
            for (int k = 0; k < n; k++) {
                int j = (k + 1) % n;
                float x1 = FX[o + k], y1 = FY[o + k], z1 = FZ[o + k];
                float x2 = FX[o + j], y2 = FY[o + j], z2 = FZ[o + j];
                nx += (y1 - y2) * (z1 + z2);
                ny += (z1 - z2) * (x1 + x2);
                nz += (x1 - x2) * (y1 + y2);
                mx += x1;
                my += y1;
                mz += z1;
            }
            mx /= n;
            my /= n;
            mz /= n;
            float nl = M.sqrt(nx * nx + ny * ny + nz * nz);
            if (nl < 1e-5f) continue;
            nx /= nl;
            ny /= nl;
            nz /= nl;
            if (nx * (mx - FREFX[f]) + ny * (my - FREFY[f]) + nz * (mz - FREFZ[f]) < 0) {
                nx = -nx;
                ny = -ny;
                nz = -nz;
            }
            float facing = ny * Proj.CY + nz * Proj.CZ;
            if (facing <= 0.01f) continue;
            FDEPTH[f] = depth + (FKIND[f] == K_DECAL || FKIND[f] == K_LIGHT ? 0.35f : 0);
            FCOL[f] = shadeColor(FCOL[f], FKIND[f], nx, ny, nz);
            ORDER[vis++] = f;
        }
        // insertion sort by depth (far first)
        for (int i = 1; i < vis; i++) {
            int f = ORDER[i];
            float d = FDEPTH[f];
            int j = i - 1;
            while (j >= 0 && FDEPTH[ORDER[j]] > d) {
                ORDER[j + 1] = ORDER[j];
                j--;
            }
            ORDER[j + 1] = f;
        }
        g.setStrokeWidth(0.5f);
        for (int i = 0; i < vis; i++) {
            int f = ORDER[i];
            int n = FN[f], o = f * MAXV;
            if (FKIND[f] == K_LINE) {
                g.setColor(FCOL[f]);
                g.setStrokeWidth(FWIDTH[f]);
                g.line(FX[o], Proj.vy(FY[o], FZ[o]), FX[o + 1], Proj.vy(FY[o + 1], FZ[o + 1]));
                g.setColor(0x55FFFFFF);
                g.setStrokeWidth(FWIDTH[f] * 0.35f);
                g.line(FX[o] - 0.3f, Proj.vy(FY[o], FZ[o]) - 0.4f, FX[o + 1] - 0.3f, Proj.vy(FY[o + 1], FZ[o + 1]) - 0.4f);
                g.setStrokeWidth(0.5f);
                continue;
            }
            for (int k = 0; k < n; k++) {
                PT[k * 2] = FX[o + k];
                PT[k * 2 + 1] = Proj.vy(FY[o + k], FZ[o + k]);
            }
            g.setColor(FCOL[f]);
            g.fillStrokePoly(PT, n);
        }
    }

    private static int shadeColor(int col, int kind, float nx, float ny, float nz) {
        if (kind == K_LIGHT) return col;
        float sh = Proj.shade(nx, ny, nz);
        int c = Proj.lit(col, sh);
        if (kind == K_PAINT || kind == K_GLASS) {
            // specular highlight: reflect the sun direction about the normal, compare with the camera
            float d = nx * Proj.LX + ny * Proj.LY + nz * Proj.LZ;
            float rx = 2 * d * nx - Proj.LX, ry = 2 * d * ny - Proj.LY, rz = 2 * d * nz - Proj.LZ;
            float s = Math.max(0, ry * Proj.CY + rz * Proj.CZ);
            s = s * s;
            s = s * s;
            s = s * s;
            float amt = kind == K_GLASS ? 0.75f * s + 0.08f : 0.55f * s;
            // clear coat / glass: a faint reflection of the sky on faces turned upwards
            float sky = Math.max(0f, nz) * (kind == K_GLASS ? 0.3f : 0.1f);
            if (sky > 0) c = M.mix(c, 0xFFCFE3F2, sky);
            c = M.mix(c, 0xFFFFFFFF, M.clamp(amt, 0, 0.85f));
        }
        return c;
    }
}
