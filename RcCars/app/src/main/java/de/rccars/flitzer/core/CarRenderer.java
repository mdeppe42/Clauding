package de.rccars.flitzer.core;

/**
 * Draws the RC cars as small shaded 3D models (lofted body, cabin, wheels, details) in the oblique
 * view. Faces are transformed, back-face culled, lit (diffuse + specular) and depth sorted.
 */
public final class CarRenderer {
    static final int MAXF = 340;
    static final int MAXV = 32;
    // face buffers (world coordinates, plus the local model coordinates for painting)
    static final float[] FX = new float[MAXF * MAXV], FY = new float[MAXF * MAXV], FZ = new float[MAXF * MAXV];
    static final float[] FLU = new float[MAXF * MAXV], FLV = new float[MAXF * MAXV], FLW = new float[MAXF * MAXV];
    static final int[] FN = new int[MAXF], FCOL = new int[MAXF], FKIND = new int[MAXF];
    private static final int[] ORDER = new int[MAXF];
    static final float[] FDEPTH = new float[MAXF], FREFX = new float[MAXF], FREFY = new float[MAXF],
            FREFZ = new float[MAXF], FWIDTH = new float[MAXF], FTONE = new float[MAXF];
    /** Faces of the painted body (pattern, own painting, numbers). */
    static final boolean[] FPAINT = new boolean[MAXF];
    static int nf;
    private static final float[] PT = new float[MAXV * 2];

    static final int K_PAINT = 0;   // glossy paint
    static final int K_MATTE = 1;
    static final int K_GLASS = 2;
    static final int K_LIGHT = 3;   // emissive, no shading
    static final int K_LINE = 4;    // tube between two points
    static final int K_DECAL = 5;   // matte, drawn above the surface below
    static final int K_FLAG = 6;    // thin two-sided cloth

    /** Parts of a car: the body is pre-rendered, wheels and antenna are drawn live around it. */
    public static final int PART_BODY = 1, PART_FAR = 2, PART_NEAR = 4, PART_ANTENNA = 8, PART_ALL = 15;
    private static int mask = PART_ALL, part = PART_BODY;
    private static Design design;
    private static boolean paintOn;
    private static float paintLum = 1f;
    private static int tireStyle, rimStyle, rimColor;
    private static float antBend, flagT;
    // paint context of the last built car (read by the sprite baker)
    static Design pcDesign;
    static int pcNumber, pcBase;
    static float pcHl, pcHw, pcWMid, pcNumU, pcNumR, pcSideU, pcSideW, pcSideR, pcStickU, pcStickW;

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
        if (nf >= MAXF || (mask & part) == 0) return -1;
        FN[nf] = 0;
        FKIND[nf] = kind;
        FCOL[nf] = color;
        boolean p = paintOn && kind == K_PAINT;
        FPAINT[nf] = p;
        FTONE[nf] = p ? M.clamp(lum(color) / paintLum, 0.3f, 1.3f) : 1f;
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
        int o = f * MAXV + k;
        FX[o] = tu;
        FY[o] = tv;
        FZ[o] = tw;
        FLU[o] = u;
        FLV[o] = v;
        FLW[o] = w;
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

    /** Segments around a wheel (the OpenGL models use more). */
    static int WSEG = 12;
    private static final int[] RIM_COLORS = {0xFFCFD8DC, 0xFFFFC107, 0xFF37474F, 0xFFECEFF1, 0xFFFAFAFA, 0};

    private static float lum(int c) {
        return Math.max(1f, ((c >> 16) & 255) * 0.3f + ((c >> 8) & 255) * 0.59f + (c & 255) * 0.11f);
    }

    /** Wheel with axis along v, centered at (u, v, w), radius r, half width hw. */
    private static void wheel(float u, float v, float w, float r, float hw, float steerA, float spin, int rim) {
        float ou = refU, ov = refV, ow = refW;
        int oldPart = part;
        if (tireStyle == 3) {
            v += M.sign(v) * hw * 0.25f;
            hw *= 1.45f;
        }
        // which side of the body the wheel is on, seen from the camera
        xf(u, v, w);
        float dw = tv * Proj.CY + tw * Proj.CZ;
        xf(u, 0, w);
        float dc = tv * Proj.CY + tw * Proj.CZ;
        part = dw > dc ? PART_NEAR : PART_FAR;
        if ((mask & part) == 0) {
            part = oldPart;
            return;
        }
        if (rimColor != 0) rim = rimColor;
        refU = u;
        refV = v;
        refW = w;
        float cs = M.cos(steerA), ss = M.sin(steerA);
        int stripes = (int) Math.floor(spin * 2f);
        boolean knobby = tireStyle == 2, slick = tireStyle == 1;
        for (int k = 0; k < WSEG; k++) {
            float a0 = k * M.TAU / WSEG, a1 = (k + 1) * M.TAU / WSEG;
            float r0 = knobby ? r * ((k & 1) == 0 ? 1.07f : 0.96f) : r, r1 = knobby ? r * (((k + 1) & 1) == 0 ? 1.07f : 0.96f) : r;
            float c0 = M.cos(a0) * r0, s0 = M.sin(a0) * r0, c1 = M.cos(a1) * r1, s1 = M.sin(a1) * r1;
            int col = slick ? 0xFF232323 : (((k + stripes) & 1) == 0 ? 0xFF262626 : 0xFF1A1A1A);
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
                float rr = knobby ? r * ((k & 1) == 0 ? 1.07f : 0.96f) : r;
                wv(u, v, w, M.cos(a0) * rr, side * hw, M.sin(a0) * rr, cs, ss);
            }
            end();
            if (begin(K_DECAL, rim) < 0) break;
            if (rimStyle == 3) {
                for (int k = 0; k < 10; k++) {
                    float a0 = k * M.TAU / 10 + spin, rr = r * ((k & 1) == 0 ? 0.64f : 0.3f);
                    wv(u, v, w, M.cos(a0) * rr, side * (hw + 0.2f), M.sin(a0) * rr, cs, ss);
                }
            } else {
                int nk = rimStyle == 4 ? 12 : 8;
                float rr = rimStyle == 4 ? 0.68f : 0.58f;
                for (int k = 0; k < nk; k++) {
                    float a0 = k * M.TAU / nk + spin;
                    wv(u, v, w, M.cos(a0) * r * rr, side * (hw + 0.2f), M.sin(a0) * r * rr, cs, ss);
                }
            }
            end();
            if (begin(K_DECAL, Proj.lit(rim, 0.62f)) < 0) break;
            for (int k = 0; k < 6; k++) {
                float a0 = k * M.TAU / 6 + spin;
                wv(u, v, w, M.cos(a0) * r * 0.17f, side * (hw + 0.45f), M.sin(a0) * r * 0.17f, cs, ss);
            }
            end();
        }
        part = oldPart;
        refU = ou;
        refV = ov;
        refW = ow;
    }

    private static void wv(float u, float v, float w, float du, float dv, float dw, float cs, float ss) {
        vtx(u + du * cs - dv * ss, v + du * ss + dv * cs, w + dw);
    }

    /** Rough ellipsoid (helmet), faces turned forward and level get the visor color. */
    private static void blob(float u, float v, float w, float ru, float rv, float rw, int col, int visor) {
        float ou = refU, ov = refV, ow = refW;
        refU = u;
        refV = v;
        refW = w;
        int ns = 5, nr = 8;
        for (int i = 0; i < ns; i++) {
            float t0 = -M.PI / 2 + i * M.PI / ns, t1 = -M.PI / 2 + (i + 1) * M.PI / ns;
            float h0 = M.sin(t0), h1 = M.sin(t1), q0 = M.cos(t0), q1 = M.cos(t1);
            for (int k = 0; k < nr; k++) {
                float p0 = k * M.TAU / nr, p1 = (k + 1) * M.TAU / nr;
                float mu = M.cos((p0 + p1) / 2) * (q0 + q1) / 2, mw = (h0 + h1) / 2;
                boolean vis = mu > 0.5f && mw > -0.35f && mw < 0.4f;
                int c = vis ? visor : (Math.abs(M.sin((p0 + p1) / 2)) < 0.3f && mw > 0.3f ? 0xFFF5F5F5 : col);
                quad(vis ? K_GLASS : K_PAINT, c,
                        u + M.cos(p0) * q0 * ru, v + M.sin(p0) * q0 * rv, w + h0 * rw,
                        u + M.cos(p1) * q0 * ru, v + M.sin(p1) * q0 * rv, w + h0 * rw,
                        u + M.cos(p1) * q1 * ru, v + M.sin(p1) * q1 * rv, w + h1 * rw,
                        u + M.cos(p0) * q1 * ru, v + M.sin(p0) * q1 * rv, w + h1 * rw);
            }
        }
        refU = ou;
        refV = ov;
        refW = ow;
    }

    /** Rear spoiler of the given kind (1 small lip, 2 wing, 3 double wing). */
    private static void spoiler(int kind, float u, float wBase, float wTop, float hwid, int color) {
        if (kind <= 0) return;
        int wingCol = Proj.lit(color, 0.85f);
        if (design != null && design.pattern == Design.P_TWOTONE) wingCol = design.accentColor();
        boolean old = paintOn;
        paintOn = false;
        if (kind == 1) {
            box(K_PAINT, wingCol, u, 0, wBase - 0.4f, 2.4f, hwid * 0.86f, 2.0f);
            paintOn = old;
            return;
        }
        float h = wTop - wBase;
        box(K_MATTE, 0xFF212121, u, -hwid * 0.55f, wBase, 1.2f, 1.2f, h + (kind == 3 ? 4.6f : 0));
        box(K_MATTE, 0xFF212121, u, hwid * 0.55f, wBase, 1.2f, 1.2f, h + (kind == 3 ? 4.6f : 0));
        box(K_PAINT, wingCol, u - 0.5f, 0, wTop, 4.2f, hwid * 1.02f, 1.6f);
        if (kind == 3) {
            box(K_PAINT, wingCol, u - 1.0f, 0, wTop + 4.6f, 3.8f, hwid * 1.02f, 1.4f);
            box(K_MATTE, 0xFF263238, u - 0.8f, -hwid * 1.04f, wTop - 1.5f, 4.6f, 0.5f, 8.2f);
            box(K_MATTE, 0xFF263238, u - 0.8f, hwid * 1.04f, wTop - 1.5f, 4.6f, 0.5f, 8.2f);
        }
        paintOn = old;
    }

    /** Whip antenna of the design's kind (with a flag, a checkered flag or plain), bent backwards by the speed. */
    private static void antenna(float u, float v, float w, float len, int flagCol) {
        int kind = design != null ? design.antenna : Design.ANT_FLAG;
        boolean checker = kind == Design.ANT_CHECKER;
        int old = part;
        part = PART_ANTENNA;
        if ((mask & part) == 0) {
            part = old;
            return;
        }
        float bend = antBend;
        float tu0 = u - bend * len * 0.55f, tw0 = w + len * (1f - bend * 0.18f);
        tube(0xFF212121, 0.9f, u, v, w, (u + tu0) / 2 - bend * 2f, v, (w + tw0) / 2);
        tube(0xFF212121, 0.8f, (u + tu0) / 2 - bend * 2f, v, (w + tw0) / 2, tu0, v, tw0);
        if (kind == Design.ANT_PLAIN) {
            // a plain whip: a little longer, with a cap on the tip
            float tu1 = tu0 - bend * 2.4f, tw1 = tw0 + 4.5f * (1f - bend * 0.3f);
            tube(0xFF212121, 0.7f, tu0, v, tw0, tu1, v, tw1);
            box(K_MATTE, 0xFF37474F, tu1, v, tw1 - 0.6f, 0.75f, 0.75f, 1.3f);
            part = old;
            return;
        }
        // flag: three waving strips
        float fl = 7.5f, fh = 4.6f;
        int segs = 3;
        for (int i = 0; i < segs; i++) {
            float a = i / (float) segs, b = (i + 1) / (float) segs;
            float wa = M.sin(flagT * 9f - a * 4f) * 1.6f * a, wb = M.sin(flagT * 9f - b * 4f) * 1.6f * b;
            float ua = tu0 - a * fl, ub = tu0 - b * fl;
            float top = tw0, bot = tw0 - fh;
            if (checker) {
                for (int r = 0; r < 2; r++) {
                    float z0 = top - r * fh / 2, z1 = top - (r + 1) * fh / 2;
                    int c = ((i + r) & 1) == 0 ? 0xFFFAFAFA : 0xFF212121;
                    if (begin(K_FLAG, c) < 0) break;
                    vtx(ua, v + wa, z0);
                    vtx(ub, v + wb, z0 - bend * 0.6f);
                    vtx(ub, v + wb, z1 - bend * 0.6f);
                    vtx(ua, v + wa, z1);
                    end();
                }
            } else {
                if (begin(K_FLAG, flagCol) < 0) break;
                vtx(ua, v + wa, top);
                vtx(ub, v + wb, top - bend * 0.6f);
                vtx(ub, v + wb, bot - bend * 0.6f);
                vtx(ua, v + wa, bot);
                end();
            }
        }
        part = old;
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

    private static final float[] STADIUM_BODY = {
            -1.00f, 0.58f, 9.0f, 0.62f, 15.0f, 0.58f, 16.0f,
            -0.36f, 0.62f, 8.6f, 0.66f, 15.6f, 0.62f, 16.6f,
            0.50f, 0.62f, 8.6f, 0.66f, 15.2f, 0.58f, 16.2f,
            0.84f, 0.58f, 9.0f, 0.60f, 13.8f, 0.48f, 14.6f,
            1.00f, 0.50f, 10.0f, 0.50f, 12.6f, 0.38f, 13.0f};
    private static final float[] STADIUM_CAB = {
            -0.34f, 0.60f, 16.4f, 0.58f, 19.4f, 0.48f, 24.4f,
            0.06f, 0.60f, 16.4f, 0.58f, 19.4f, 0.48f, 24.6f,
            0.32f, 0.60f, 16.0f, 0.54f, 17.4f, 0.44f, 18.2f};
    private static final float[] BAJA_BODY = {
            -1.00f, 0.60f, 8.0f, 0.68f, 12.0f, 0.52f, 13.4f,
            -0.70f, 0.80f, 7.0f, 0.86f, 13.0f, 0.72f, 15.0f,
            0.20f, 0.82f, 7.0f, 0.88f, 13.0f, 0.74f, 15.0f,
            0.66f, 0.78f, 7.4f, 0.82f, 12.2f, 0.62f, 13.8f,
            0.90f, 0.66f, 8.0f, 0.68f, 11.2f, 0.48f, 12.0f,
            1.00f, 0.50f, 8.6f, 0.50f, 10.4f, 0.34f, 10.8f};
    private static final float[] BAJA_CABIN = {
            -0.64f, 0.70f, 14.8f, 0.66f, 18.0f, 0.38f, 22.0f,
            -0.40f, 0.76f, 14.8f, 0.70f, 20.0f, 0.50f, 25.0f,
            -0.02f, 0.76f, 14.8f, 0.70f, 20.0f, 0.50f, 25.2f,
            0.20f, 0.74f, 14.8f, 0.66f, 18.6f, 0.44f, 22.4f,
            0.36f, 0.70f, 14.4f, 0.60f, 16.4f, 0.36f, 17.6f};

    private static int flagColor(int number) {
        if (design != null) return design.antenna == Design.ANT_CHECKER ? 0 : design.accentColor();
        return number % 3 == 0 ? 0xFFFFEB3B : (number % 3 == 1 ? 0xFFF5F5F5 : 0xFFFF7043);
    }

    private static boolean wantsAntenna() {
        return design == null || design.antenna > 0;
    }

    private static int headColor() {
        return design != null ? Design.LIGHT_COLORS[design.lights] : 0xFFFFF8E1;
    }

    private static void buildRacer(int number, int color, float hl, float hwid, float steer, float spin) {
        int dark = Proj.lit(color, 0.55f);
        pcWMid = 6.6f;
        pcNumU = 0.56f * hl;
        pcNumR = hwid * 0.40f;
        pcSideU = -0.08f * hl;
        pcSideW = 6.4f;
        pcSideR = 3.6f;
        pcStickU = -0.56f * hl;
        pcStickW = 6.4f;
        paintOn = true;
        loft(RACER_BODY, hl, hwid, K_PAINT, Proj.lit(color, 0.9f), K_PAINT, color, K_PAINT, color,
                K_PAINT, color, K_MATTE, dark);
        loft(RACER_CABIN, hl, hwid, K_PAINT, color, K_GLASS, 0xFF1D2A33, K_PAINT, color,
                K_GLASS, 0xFF1D2A33, K_GLASS, 0xFF1D2A33);
        paintOn = false;
        if (design == null) {
            stripe(RACER_BODY, hl, hwid, 0.30f, 0.98f, -0.16f, 0.07f, 0xFFF5F5F5);
            stripe(RACER_BODY, hl, hwid, 0.30f, 0.98f, 0.16f, 0.07f, 0xFFF5F5F5);
            stripe(RACER_CABIN, hl, hwid, -0.55f, 0.0f, 0f, 0.14f, 0xFFF5F5F5);
        }
        spoiler(design != null ? design.spoiler : 2, -0.9f * hl, 11, 17.2f, hwid, color);
        lights(hl, hwid, 5.0f, 0.62f, 1.6f);
        if (wantsAntenna()) antenna(-0.74f * hl, hwid * 0.62f, 10.6f, 24f, flagColor(number));
        float wr = 7.2f;
        float wy = hwid * 0.98f - 3.0f;
        wheel(0.6f * hl, -wy, wr, wr, 3.2f, steer, spin, 0xFFCFD8DC);
        wheel(0.6f * hl, wy, wr, wr, 3.2f, steer, spin, 0xFFCFD8DC);
        wheel(-0.6f * hl, -wy, wr, wr + 0.4f, 3.6f, 0, spin, 0xFFCFD8DC);
        wheel(-0.6f * hl, wy, wr, wr + 0.4f, 3.6f, 0, spin, 0xFFCFD8DC);
    }

    private static void buildBuggy(int number, int color, float hl, float hwid, float steer, float spin) {
        pcWMid = 8.2f;
        pcNumU = 0.66f * hl;
        pcNumR = hwid * 0.34f;
        pcSideU = 0.18f * hl;
        pcSideW = 8.2f;
        pcSideR = 3.2f;
        pcStickU = -0.62f * hl;
        pcStickW = 8.6f;
        paintOn = true;
        loft(BUGGY_BODY, hl, hwid, K_PAINT, Proj.lit(color, 0.9f), K_PAINT, color, K_PAINT, color,
                K_PAINT, color, K_MATTE, Proj.lit(color, 0.5f));
        paintOn = false;
        // engine and seat
        box(K_MATTE, 0xFF37474F, -0.78f * hl, 0, 12, 0.2f * hl, hwid * 0.32f, 6.5f);
        box(K_MATTE, 0xFF90A4AE, -0.92f * hl, hwid * 0.2f, 15, 1.6f, 1.6f, 6f);
        box(K_MATTE, 0xFF212121, -0.2f * hl, 0, 12.5f, 0.12f * hl, hwid * 0.3f, 3.5f);
        box(K_MATTE, 0xFF212121, -0.3f * hl, 0, 13, 0.04f * hl, hwid * 0.3f, 8f);
        // driver with helmet
        box(K_MATTE, 0xFF37474F, -0.16f * hl, 0, 13.5f, 2.6f, hwid * 0.2f, 5.5f);
        int helmet = design != null ? Design.PALETTE[design.helmet] : (number % 2 == 0 ? 0xFFE53935 : 0xFF1E88E5);
        blob(-0.14f * hl, 0, 21.2f, 3.4f, 3.1f, 3.3f, helmet, 0xFF263238);
        if (design == null) stripe(BUGGY_BODY, hl, hwid, 0.35f, 0.98f, 0, 0.1f, 0xFFF5F5F5);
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
        spoiler(design != null ? design.spoiler : 0, -0.86f * hl, 19, 27.5f, hwid * 0.8f, color);
        lights(hl, hwid * 0.6f, 7.0f, 0.5f, 1.4f);
        if (wantsAntenna()) antenna(-0.55f * hl, -vw * 0.8f, 25, 20f, flagColor(number));
        float wr = 9.6f;
        float wy = hwid * 1.02f - 3.2f;
        wheel(0.62f * hl, -wy, wr, wr, 3.8f, steer, spin, 0xFFFFC107);
        wheel(0.62f * hl, wy, wr, wr, 3.8f, steer, spin, 0xFFFFC107);
        wheel(-0.6f * hl, -wy, wr + 0.6f, wr + 0.6f, 4.4f, 0, spin, 0xFFFFC107);
        wheel(-0.6f * hl, wy, wr + 0.6f, wr + 0.6f, 4.4f, 0, spin, 0xFFFFC107);
    }

    private static void buildTruck(int number, int color, float hl, float hwid, float steer, float spin) {
        pcWMid = 19.0f;
        pcNumU = 0.74f * hl;
        pcNumR = hwid * 0.36f;
        pcSideU = 0.14f * hl;
        pcSideW = 19.0f;
        pcSideR = 4.2f;
        pcStickU = -0.62f * hl;
        pcStickW = 18.6f;
        // chassis
        box(K_MATTE, 0xFF303030, 0, 0, 8.5f, hl * 0.8f, hwid * 0.42f, 6f);
        paintOn = true;
        loft(TRUCK_BODY, hl, hwid, K_PAINT, Proj.lit(color, 0.88f), K_PAINT, color, K_PAINT, color,
                K_PAINT, Proj.lit(color, 0.92f), K_MATTE, Proj.lit(color, 0.5f));
        loft(TRUCK_CABIN, hl, hwid, K_PAINT, color, K_GLASS, 0xFF1D2A33, K_PAINT, color,
                K_GLASS, 0xFF1D2A33, K_PAINT, Proj.lit(color, 0.8f));
        paintOn = false;
        // truck bed (dark inner floor)
        refW = -100;
        quad(K_DECAL, Proj.lit(color, 0.45f), -0.95f * hl, -hwid * 0.74f, 24.3f, -0.5f * hl, -hwid * 0.74f, 24.4f,
                -0.5f * hl, hwid * 0.74f, 24.4f, -0.95f * hl, hwid * 0.74f, 24.3f);
        refW = 10;
        if (design == null) {
            stripe(TRUCK_BODY, hl, hwid, 0.32f, 0.98f, 0, 0.42f, Proj.lit(color, 0.75f));
            stripe(TRUCK_BODY, hl, hwid, -0.95f, -0.5f, 0, 0.1f, 0xFFF5F5F5);
        }
        // roof lights
        for (int k = -1; k <= 1; k++) box(K_LIGHT, 0xFFFFE082, -0.05f * hl, k * hwid * 0.3f, 35, 1.0f, 1.4f, 1.4f);
        // bull bar
        tube(0xFF9E9E9E, 2.0f, 1.04f * hl, -hwid * 0.6f, 13, 1.04f * hl, hwid * 0.6f, 13);
        tube(0xFF9E9E9E, 1.6f, 1.04f * hl, -hwid * 0.5f, 13, 1.0f * hl, -hwid * 0.5f, 20);
        tube(0xFF9E9E9E, 1.6f, 1.04f * hl, hwid * 0.5f, 13, 1.0f * hl, hwid * 0.5f, 20);
        spoiler(design != null ? design.spoiler : 0, -0.9f * hl, 24, 31f, hwid * 0.9f, color);
        lights(hl, hwid, 18.0f, 0.62f, 1.8f);
        if (wantsAntenna()) antenna(-0.3f * hl, hwid * 0.66f, 28, 20f, flagColor(number));
        // shock absorbers to the wheel hubs
        for (int s = -1; s <= 1; s += 2) {
            tube(0xFFFFC107, 1.6f, 0.52f * hl, s * hwid * 0.42f, 18f, 0.6f * hl, s * hwid * 0.62f, 11f);
            tube(0xFFFFC107, 1.6f, -0.52f * hl, s * hwid * 0.42f, 18f, -0.6f * hl, s * hwid * 0.62f, 11f);
        }
        float wr = 12.8f;
        float wy = hwid * 1.0f - 2.6f;
        wheel(0.6f * hl, -wy, wr, wr, 5f, steer, spin, 0xFFB0BEC5);
        wheel(0.6f * hl, wy, wr, wr, 5f, steer, spin, 0xFFB0BEC5);
        wheel(-0.6f * hl, -wy, wr, wr, 5f, 0, spin, 0xFFB0BEC5);
        wheel(-0.6f * hl, wy, wr, wr, 5f, 0, spin, 0xFFB0BEC5);
    }

    /**
     * Stadium truck (own design): a short pickup shell with cab and load bed sits narrow on a low
     * chassis, the big off-road wheels stand outside it; nerf bars, bumper and shock towers.
     */
    private static void buildStadium(int number, int color, float hl, float hwid, float steer, float spin) {
        pcWMid = 12.4f;
        pcNumU = 0.66f * hl;
        pcNumR = hwid * 0.32f;
        pcSideU = 0.0f;
        pcSideW = 12.2f;
        pcSideR = 3.4f;
        pcStickU = -0.66f * hl;
        pcStickW = 12.2f;
        // chassis plate and the shock towers
        box(K_MATTE, 0xFF2B2B2B, 0, 0, 5.4f, hl * 0.86f, hwid * 0.44f, 3.2f);
        int shock = 0xFF9E9E9E;
        for (int s = -1; s <= 1; s += 2) {
            tube(shock, 1.3f, 0.5f * hl, s * hwid * 0.40f, 8.5f, 0.56f * hl, s * hwid * 0.66f, 16f);
            tube(shock, 1.3f, -0.5f * hl, s * hwid * 0.40f, 8.5f, -0.56f * hl, s * hwid * 0.66f, 16f);
        }
        paintOn = true;
        loft(STADIUM_BODY, hl, hwid, K_PAINT, Proj.lit(color, 0.88f), K_PAINT, color, K_PAINT, color,
                K_PAINT, Proj.lit(color, 0.92f), K_MATTE, Proj.lit(color, 0.5f));
        loft(STADIUM_CAB, hl, hwid, K_PAINT, color, K_GLASS, 0xFF1D2A33, K_PAINT, color,
                K_GLASS, 0xFF1D2A33, K_GLASS, 0xFF1D2A33);
        paintOn = false;
        // the load bed (dark floor) and its tail gate edge
        refW = -100;
        quad(K_DECAL, Proj.lit(color, 0.42f), -0.96f * hl, -hwid * 0.5f, 16.3f, -0.4f * hl, -hwid * 0.54f, 16.9f,
                -0.4f * hl, hwid * 0.54f, 16.9f, -0.96f * hl, hwid * 0.5f, 16.3f);
        refW = 10;
        if (design == null) {
            stripe(STADIUM_BODY, hl, hwid, 0.36f, 0.98f, -0.2f, 0.07f, 0xFFF5F5F5);
            stripe(STADIUM_BODY, hl, hwid, 0.36f, 0.98f, 0.2f, 0.07f, 0xFFF5F5F5);
        }
        // nerf bars between the wheels, bumpers front and back
        int bar = 0xFF37474F;
        for (int s = -1; s <= 1; s += 2) {
            tube(bar, 1.8f, 0.3f * hl, s * hwid * 0.78f, 7.5f, -0.3f * hl, s * hwid * 0.78f, 7.5f);
            tube(bar, 1.4f, 0.3f * hl, s * hwid * 0.78f, 7.5f, 0.3f * hl, s * hwid * 0.44f, 7.2f);
            tube(bar, 1.4f, -0.3f * hl, s * hwid * 0.78f, 7.5f, -0.3f * hl, s * hwid * 0.44f, 7.2f);
        }
        box(K_MATTE, 0xFF263238, 1.0f * hl, 0, 6.0f, 2.2f, hwid * 0.46f, 3.2f);
        box(K_MATTE, 0xFF263238, -1.0f * hl, 0, 6.0f, 2.0f, hwid * 0.40f, 3.0f);
        spoiler(design != null ? design.spoiler : 1, -0.9f * hl, 16.4f, 23.5f, hwid * 0.7f, color);
        lights(hl, hwid * 0.9f, 12.0f, 0.56f, 1.5f);
        if (wantsAntenna()) antenna(-0.38f * hl, hwid * 0.5f, 22, 20f, flagColor(number));
        float wr = 10.6f;
        float wy = hwid * 1.0f - 3.6f;
        wheel(0.62f * hl, -wy, wr, wr, 4.6f, steer, spin, 0xFFECEFF1);
        wheel(0.62f * hl, wy, wr, wr, 4.6f, steer, spin, 0xFFECEFF1);
        wheel(-0.62f * hl, -wy, wr + 0.3f, wr + 0.3f, 5.0f, 0, spin, 0xFFECEFF1);
        wheel(-0.62f * hl, wy, wr + 0.3f, wr + 0.3f, 5.0f, 0, spin, 0xFFECEFF1);
    }

    /**
     * Baja bug (own design): a round small car body with a domed roof, cut away at the back where the
     * engine and the exhaust sit in a tube frame; round headlamps, bull bar and a spare wheel.
     */
    private static void buildBaja(int number, int color, float hl, float hwid, float steer, float spin) {
        pcWMid = 11.0f;
        pcNumU = 0.62f * hl;
        pcNumR = hwid * 0.36f;
        pcSideU = 0.02f * hl;
        pcSideW = 11.0f;
        pcSideR = 3.4f;
        pcStickU = -0.5f * hl;
        pcStickW = 11.0f;
        box(K_MATTE, 0xFF2B2B2B, 0, 0, 4.6f, hl * 0.84f, hwid * 0.46f, 3.0f);
        paintOn = true;
        loft(BAJA_BODY, hl, hwid, K_PAINT, Proj.lit(color, 0.88f), K_PAINT, color, K_PAINT, color,
                K_PAINT, Proj.lit(color, 0.95f), K_MATTE, Proj.lit(color, 0.5f));
        loft(BAJA_CABIN, hl, hwid, K_PAINT, color, K_GLASS, 0xFF1D2A33, K_PAINT, color,
                K_GLASS, 0xFF1D2A33, K_GLASS, 0xFF1D2A33);
        paintOn = false;
        if (design == null) stripe(BAJA_BODY, hl, hwid, 0.4f, 0.98f, 0, 0.16f, 0xFFF5F5F5);
        // engine and exhaust in the open back, held by a tube frame
        box(K_MATTE, 0xFF455A64, -1.02f * hl, 0, 7.5f, 2.6f, hwid * 0.42f, 6.0f);
        box(K_MATTE, 0xFF90A4AE, -1.06f * hl, -hwid * 0.2f, 13.5f, 1.2f, 2.0f, 1.6f);
        tube(0xFFB0BEC5, 1.4f, -1.04f * hl, hwid * 0.25f, 9f, -1.16f * hl, hwid * 0.3f, 12.5f);
        tube(0xFFB0BEC5, 1.4f, -1.04f * hl, -hwid * 0.05f, 9f, -1.16f * hl, -hwid * 0.02f, 12.5f);
        int cage = 0xFF263238;
        for (int s = -1; s <= 1; s += 2) {
            tube(cage, 1.6f, -0.62f * hl, s * hwid * 0.62f, 21.5f, -1.1f * hl, s * hwid * 0.5f, 9f);
        }
        tube(cage, 1.6f, -1.1f * hl, -hwid * 0.5f, 9f, -1.1f * hl, hwid * 0.5f, 9f);
        // spare wheel on the hood rack, bull bar and round lamps on the fenders
        box(K_MATTE, 0xFF263238, 0.74f * hl, 0, 13.0f, 2.8f, hwid * 0.28f, 0.8f);
        wheelFlat(0.74f * hl, 0, 14.6f, 5.0f, 1.6f);
        int bar = 0xFF9E9E9E;
        tube(bar, 1.9f, 1.06f * hl, -hwid * 0.55f, 7.5f, 1.06f * hl, hwid * 0.55f, 7.5f);
        tube(bar, 1.5f, 1.06f * hl, -hwid * 0.42f, 7.5f, 0.98f * hl, -hwid * 0.42f, 14.0f);
        tube(bar, 1.5f, 1.06f * hl, hwid * 0.42f, 7.5f, 0.98f * hl, hwid * 0.42f, 14.0f);
        tube(bar, 1.4f, 0.98f * hl, -hwid * 0.42f, 14.0f, 0.98f * hl, hwid * 0.42f, 14.0f);
        spoiler(design != null ? design.spoiler : 0, -0.7f * hl, 21f, 25.5f, hwid * 0.66f, color);
        lights(hl, hwid, 11.4f, 0.56f, 1.9f);
        if (wantsAntenna()) antenna(-0.58f * hl, -hwid * 0.6f, 21.5f, 20f, flagColor(number));
        float wr = 9.8f;
        float wy = hwid * 1.0f - 3.4f;
        wheel(0.6f * hl, -wy, wr, wr, 4.3f, steer, spin, 0xFFCFD8DC);
        wheel(0.6f * hl, wy, wr, wr, 4.3f, steer, spin, 0xFFCFD8DC);
        wheel(-0.6f * hl, -wy, wr + 0.5f, wr + 0.5f, 4.8f, 0, spin, 0xFFCFD8DC);
        wheel(-0.6f * hl, wy, wr + 0.5f, wr + 0.5f, 4.8f, 0, spin, 0xFFCFD8DC);
    }

    /** A wheel lying flat (the spare on the baja bug's rack). */
    private static void wheelFlat(float u, float v, float w, float r, float h) {
        float ou = refU, ov = refV, ow = refW;
        refU = u;
        refV = v;
        refW = w - 50;
        int n = 10;
        for (int k = 0; k < n; k++) {
            float a0 = k * M.TAU / n, a1 = (k + 1) * M.TAU / n;
            quad(K_MATTE, (k & 1) == 0 ? 0xFF262626 : 0xFF1C1C1C, u + M.cos(a0) * r, v + M.sin(a0) * r, w,
                    u + M.cos(a1) * r, v + M.sin(a1) * r, w, u + M.cos(a1) * r, v + M.sin(a1) * r, w + h,
                    u + M.cos(a0) * r, v + M.sin(a0) * r, w + h);
        }
        refW = w - 50;
        if (begin(K_MATTE, 0xFF2B2B2B) >= 0) {
            for (int k = 0; k < n; k++) vtx(u + M.cos(k * M.TAU / n) * r, v + M.sin(k * M.TAU / n) * r, w + h);
            end();
        }
        if (begin(K_DECAL, 0xFFCFD8DC) >= 0) {
            for (int k = 0; k < 8; k++) vtx(u + M.cos(k * M.TAU / 8) * r * 0.55f, v + M.sin(k * M.TAU / 8) * r * 0.55f,
                    w + h + 0.2f);
            end();
        }
        refU = ou;
        refV = ov;
        refW = ow;
    }

    /** Head and tail lights on the front and back caps. */
    private static void lights(float hl, float hwid, float z, float vf, float size) {
        int head = headColor();
        for (int side = -1; side <= 1; side += 2) {
            float v = side * vf * hwid;
            quad(K_LIGHT, head, hl + 0.3f, v - size, z - size * 0.6f, hl + 0.3f, v + size, z - size * 0.6f,
                    hl + 0.3f, v + size, z + size * 0.6f, hl + 0.3f, v - size, z + size * 0.6f);
            quad(K_LIGHT, 0xFFE53935, -hl - 0.3f, v - size, z - size * 0.5f, -hl - 0.3f, v + size, z - size * 0.5f,
                    -hl - 0.3f, v + size, z + size * 0.5f, -hl - 0.3f, v - size, z + size * 0.5f);
        }
    }

    // ------------------------------------------------------------------ generic models (vehicles in the scenery)

    private static void resetState() {
        mask = PART_ALL;
        part = PART_BODY;
        design = null;
        paintOn = false;
        tireStyle = 0;
        rimStyle = 0;
        rimColor = 0;
    }

    public static void beginModel(float x, float y, float z, float a) {
        resetState();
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
        float a = M.clamp(0.5f - h / 260f, 0.1f, 0.5f) * Proj.shadowStrength;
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

    /** Antenna whip bend (0..1) and flag time for the next car that is built. */
    public static void antennaState(float bend, float time) {
        antBend = M.clamp(bend, 0f, 1f);
        flagT = time;
    }

    public static void draw(Gfx g, Car c, float extraPitch, float extraRoll) {
        antennaState(c.speed() / 600f, c.wheelSpin * 0.05f + c.number);
        build(c.spec.style, c.spec.length, c.spec.width, c.color, c.design, c.number, c.x, c.y, c.z, c.a,
                c.pitch + extraPitch, c.roll + extraRoll, c.steer * 0.5f, c.wheelSpin, PART_ALL);
        render(g);
        if (c.turbo > 0) turboGlow(g, c.x, c.y, c.z, c.a, c.spec.length * 0.5f);
    }

    /** Draws a car model in view space at world position (x, y, z) with yaw a. */
    public static void draw(Gfx g, int style, float len, float wid, int color, float x, float y, float z, float a,
                            float pitch, float roll, float steer, float spin, boolean glow) {
        build(style, len, wid, color, null, 0, x, y, z, a, pitch, roll, steer, spin, PART_ALL);
        render(g);
        if (glow) turboGlow(g, x, y, z, a, len * 0.5f);
    }

    /** Draws only the given parts (PART_*) of a car, e.g. the wheels around a pre-rendered body. */
    public static void drawParts(Gfx g, Car c, float pitch, float roll, int parts) {
        build(c.spec.style, c.spec.length, c.spec.width, c.color, c.design, c.number, c.x, c.y, c.z, c.a,
                pitch, roll, c.steer * 0.5f, c.wheelSpin, parts);
        render(g);
    }

    /** Draws the faces of the last {@link #build}. */
    static void renderBuilt(Gfx g) {
        render(g);
    }

    static void turboGlow(Gfx g, float x, float y, float z, float a, float hl) {
        float ex = x - M.cos(a) * (hl + 3), ey = y - M.sin(a) * (hl + 3);
        float vy = Proj.vy(ey, z + 8);
        g.radialGradient(ex, vy, 14, 0xAAFFB300, 0x00FF6F00);
        g.fillCircle(ex, vy, 14);
        g.setColor(0xFF000000);
    }

    /**
     * Builds the faces of a car (the parts in partMask) into the face buffers. Callers that run in
     * parallel with other 3D drawing must hold {@link TrackTiles#LOCK}.
     */
    static void build(int style, float len, float wid, int color, Design d, int number, float x, float y, float z, float a,
                      float pitch, float roll, float steer, float spin, int partMask) {
        resetState();
        mask = partMask;
        design = d;
        paintLum = lum(color);
        if (d != null) {
            tireStyle = d.tires;
            rimStyle = d.rims;
            rimColor = d.rims == 5 ? d.accentColor() : RIM_COLORS[d.rims];
        }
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
        pcDesign = d;
        pcNumber = d != null ? d.number : number;
        pcBase = color;
        pcHl = hl;
        pcHw = hwid;
        if (style == CarSpec.STYLE_BUGGY) buildBuggy(number, color, hl, hwid, steer, spin);
        else if (style == CarSpec.STYLE_TRUCK) buildTruck(number, color, hl, hwid, steer, spin);
        else if (style == CarSpec.STYLE_STADIUM) buildStadium(number, color, hl, hwid, steer, spin);
        else if (style == CarSpec.STYLE_BAJA) buildBaja(number, color, hl, hwid, steer, spin);
        else buildRacer(number, color, hl, hwid, steer, spin);
        mask = PART_ALL;
        part = PART_BODY;
        paintOn = false;
    }

    /** Pattern color of a painted face at its center (the vector drawing has no per-pixel paint). */
    private static int facePaint(int f) {
        int n = FN[f], o = f * MAXV;
        float u = 0, v = 0, w = 0;
        for (int k = 0; k < n; k++) {
            u += FLU[o + k];
            v += FLV[o + k];
            w += FLW[o + k];
        }
        u /= n;
        v /= n;
        w /= n;
        // sideways share of the local normal
        float nx = 0, ny = 0, nz = 0;
        for (int k = 0; k < n; k++) {
            int j = (k + 1) % n;
            nx += (FLV[o + k] - FLV[o + j]) * (FLW[o + k] + FLW[o + j]);
            ny += (FLW[o + k] - FLW[o + j]) * (FLU[o + k] + FLU[o + j]);
            nz += (FLU[o + k] - FLU[o + j]) * (FLV[o + k] + FLV[o + j]);
        }
        float nl = Math.max(1e-5f, M.sqrt(nx * nx + ny * ny + nz * nz));
        float side = Math.abs(ny) / nl;
        int c = design.paint(pcBase, u, v, w, pcHl, pcHw, pcWMid, side);
        return Proj.lit(c, FTONE[f]);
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
            if (FKIND[f] == K_FLAG && facing < 0) {
                nx = -nx;
                ny = -ny;
                nz = -nz;
                facing = -facing;
            }
            if (facing <= 0.01f) continue;
            FDEPTH[f] = depth + (FKIND[f] == K_DECAL || FKIND[f] == K_LIGHT ? 0.35f : 0);
            int col = FCOL[f];
            if (FPAINT[f] && design != null) col = facePaint(f);
            FCOL[f] = shadeColor(col, FKIND[f], nx, ny, nz);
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
        resetState();
    }

    static int shadeColor(int col, int kind, float nx, float ny, float nz) {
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
