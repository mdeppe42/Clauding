package de.rccars.flitzer.core;

/** Bridges, tunnels, ramps, barriers and the world border in the oblique view. */
public final class StructurePainter {
    private static final float[] P = new float[64];
    public static final float DECK_EDGE = 10f;
    public static final float DECK_THICK = 9f;
    public static final float RAIL_H = 15f;

    private StructurePainter() {
    }

    // ------------------------------------------------------------------ bridges

    static int deckColor(int theme) {
        switch (theme) {
            case TrackDef.THEME_SITE:
                return 0xFF8C9196;
            case TrackDef.THEME_GOLF:
                return 0xFFB9B4A8;
            case TrackDef.THEME_HAUNT:
                return 0xFF5A4A3C;
            case TrackDef.THEME_YARD:
                return 0xFFB38A5A;
            default:
                return 0xFF9C7A52;
        }
    }

    static int railColor(int theme) {
        switch (theme) {
            case TrackDef.THEME_SITE:
                return 0xFFF9A825;
            case TrackDef.THEME_GOLF:
                return 0xFFE8E4DA;
            case TrackDef.THEME_HAUNT:
                return 0xFF2B2420;
            case TrackDef.THEME_YARD:
                return 0xFFF5F5F5;
            default:
                return 0xFF7A5634;
        }
    }

    private static float edgeX(Track t, int i, float side) {
        return t.offX(i, side * (t.hw + DECK_EDGE));
    }

    private static float edgeY(Track t, int i, float side) {
        return t.offY(i, side * (t.hw + DECK_EDGE));
    }

    /** Which side of the bridge faces the camera at sample i (+1 right, -1 left). */
    public static int frontSide(Track t, int i) {
        // right normal is (-ty, tx); it faces the camera if its y component is positive
        return t.tx[i] >= 0 ? 1 : -1;
    }

    /** Shadow of a bridge section on the ground (baked). */
    public static void deckShadow(Gfx g, Track t, int i0, int count) {
        g.setColor(0x40000000);
        for (int k = 0; k < count; k++) {
            int i = t.wrap(i0 + k), j = t.wrap(i0 + k + 1);
            float zi = t.zMain[i], zj = t.zMain[j];
            if (zi < 1 && zj < 1) continue;
            P[0] = edgeX(t, i, -1) + zi * Proj.SX;
            P[1] = (edgeY(t, i, -1) + zi * Proj.SY) * Proj.K;
            P[2] = edgeX(t, j, -1) + zj * Proj.SX;
            P[3] = (edgeY(t, j, -1) + zj * Proj.SY) * Proj.K;
            P[4] = edgeX(t, j, 1) + zj * Proj.SX;
            P[5] = (edgeY(t, j, 1) + zj * Proj.SY) * Proj.K;
            P[6] = edgeX(t, i, 1) + zi * Proj.SX;
            P[7] = (edgeY(t, i, 1) + zi * Proj.SY) * Proj.K;
            g.fillPoly(P, 4);
        }
    }

    /** Deck of samples i0..i0+count with the railing on the far side. */
    public static void deck(Gfx g, Track t, int i0, int count) {
        int theme = t.def.theme;
        int col = deckColor(theme), rail = railColor(theme);
        g.setStrokeWidth(0.7f);
        // far railing first
        for (int k = 0; k < count; k++) {
            int i = t.wrap(i0 + k), j = t.wrap(i0 + k + 1);
            if (t.zMain[i] < 1.5f && t.zMain[j] < 1.5f) continue;
            railing(g, t, i, j, -frontSide(t, i), rail, theme, k == 0);
        }
        for (int k = 0; k < count; k++) {
            int i = t.wrap(i0 + k), j = t.wrap(i0 + k + 1);
            float zi = t.zMain[i], zj = t.zMain[j];
            if (zi < 0.5f && zj < 0.5f) continue;
            int fs = frontSide(t, i);
            // front fascia
            P[0] = edgeX(t, i, fs);
            P[1] = G3.vy(edgeY(t, i, fs), zi);
            P[2] = edgeX(t, j, fs);
            P[3] = G3.vy(edgeY(t, j, fs), zj);
            P[4] = P[2];
            P[5] = G3.vy(edgeY(t, j, fs), Math.max(0, zj - DECK_THICK));
            P[6] = P[0];
            P[7] = G3.vy(edgeY(t, i, fs), Math.max(0, zi - DECK_THICK));
            g.setColor(Proj.lit(col, 0.6f));
            g.fillStrokePoly(P, 4);
            // deck surface
            P[0] = edgeX(t, i, -1);
            P[1] = G3.vy(edgeY(t, i, -1), zi);
            P[2] = edgeX(t, j, -1);
            P[3] = G3.vy(edgeY(t, j, -1), zj);
            P[4] = edgeX(t, j, 1);
            P[5] = G3.vy(edgeY(t, j, 1), zj);
            P[6] = edgeX(t, i, 1);
            P[7] = G3.vy(edgeY(t, i, 1), zi);
            float slope = (zj - zi) / t.spacing;
            // surfaces tilted towards the sun are brighter
            float sh = Proj.shade(-slope * t.tx[i] * 0.7f, -slope * t.ty[i] * 0.7f, 1f);
            g.setColor(Proj.lit(col, sh));
            g.fillStrokePoly(P, 4);
            deckDetail(g, t, i, j, zi, zj, theme, col);
        }
    }

    private static void deckDetail(Gfx g, Track t, int i, int j, float zi, float zj, int theme, int col) {
        if (theme == TrackDef.THEME_SITE) {
            // steel plates with hazard stripes at the edges
            g.setColor(0x33000000);
            g.setStrokeWidth(1f);
            g.line(edgeX(t, i, -1), G3.vy(edgeY(t, i, -1), zi), edgeX(t, i, 1), G3.vy(edgeY(t, i, 1), zi));
            for (int s = -1; s <= 1; s += 2) {
                float w = t.hw + DECK_EDGE - 5;
                g.setColor((i & 1) == 0 ? 0xFFFFC107 : 0xFF212121);
                g.setStrokeWidth(4f);
                g.line(t.offX(i, s * w), G3.vy(t.offY(i, s * w), zi + 0.3f), t.offX(j, s * w), G3.vy(t.offY(j, s * w), zj + 0.3f));
            }
            return;
        }
        if (theme == TrackDef.THEME_GOLF) {
            // stone slabs and a green felt lane
            g.setColor(0x22000000);
            g.setStrokeWidth(1f);
            g.line(edgeX(t, i, -1), G3.vy(edgeY(t, i, -1), zi), edgeX(t, i, 1), G3.vy(edgeY(t, i, 1), zi));
            float w = t.hw - 4;
            P[0] = t.offX(i, -w);
            P[1] = G3.vy(t.offY(i, -w), zi + 0.3f);
            P[2] = t.offX(j, -w);
            P[3] = G3.vy(t.offY(j, -w), zj + 0.3f);
            P[4] = t.offX(j, w);
            P[5] = G3.vy(t.offY(j, w), zj + 0.3f);
            P[6] = t.offX(i, w);
            P[7] = G3.vy(t.offY(i, w), zi + 0.3f);
            g.setColor(0xFF34A84C);
            g.fillStrokePoly(P, 4);
            return;
        }
        // planks across the deck: two plank joints per sample
        g.setStrokeWidth(1f);
        for (int h = 0; h < 2; h++) {
            float f = h * 0.5f;
            float x1 = M.lerp(edgeX(t, i, -1), edgeX(t, j, -1), f), y1 = M.lerp(edgeY(t, i, -1), edgeY(t, j, -1), f);
            float x2 = M.lerp(edgeX(t, i, 1), edgeX(t, j, 1), f), y2 = M.lerp(edgeY(t, i, 1), edgeY(t, j, 1), f);
            float z = M.lerp(zi, zj, f);
            g.setColor(0x55000000);
            g.line(x1, G3.vy(y1, z), x2, G3.vy(y2, z));
        }
        // worn wheel tracks
        g.setColor(0x18000000);
        g.setStrokeWidth(9f);
        for (int s = -1; s <= 1; s += 2) {
            float w = t.hw * 0.42f * s;
            g.line(t.offX(i, w), G3.vy(t.offY(i, w), zi), t.offX(j, w), G3.vy(t.offY(j, w), zj));
        }
        if (theme == TrackDef.THEME_HAUNT && ((i * 7) % 11) == 0) {
            // a missing plank
            float x1 = M.lerp(edgeX(t, i, -1), edgeX(t, j, -1), 0.2f), y1 = M.lerp(edgeY(t, i, -1), edgeY(t, j, -1), 0.2f);
            float x2 = M.lerp(edgeX(t, i, 1), edgeX(t, j, 1), 0.2f) * 0.4f + x1 * 0.6f;
            float y2 = M.lerp(edgeY(t, i, 1), edgeY(t, j, 1), 0.2f) * 0.4f + y1 * 0.6f;
            g.setColor(0xFF15110E);
            g.setStrokeWidth(4f);
            g.line(x1, G3.vy(y1, zi), x2, G3.vy(y2, zi));
        }
    }

    /** Railing on one side between samples i and j. */
    public static void railing(Gfx g, Track t, int i, int j, int side, int col, int theme, boolean firstPost) {
        float zi = t.zMain[i], zj = t.zMain[j];
        float w = t.hw + DECK_EDGE - 3;
        float x1 = t.offX(i, side * w), y1 = t.offY(i, side * w), x2 = t.offX(j, side * w), y2 = t.offY(j, side * w);
        float h = RAIL_H;
        if (theme == TrackDef.THEME_SITE) {
            // steel guard rail with a striped plank
            post(g, x2, y2, zj, h, 0xFF9E9E9E, 2f);
            if (firstPost) post(g, x1, y1, zi, h, 0xFF9E9E9E, 2f);
            g.setColor(Proj.lit(col, 0.75f));
            g.setStrokeWidth(5f);
            g.line(x1, G3.vy(y1, zi + h - 4), x2, G3.vy(y2, zj + h - 4));
            g.setColor((i & 1) == 0 ? 0xFFD32F2F : 0xFFF5F5F5);
            g.setStrokeWidth(3f);
            g.line(x1, G3.vy(y1, zi + h - 3.5f), x2, G3.vy(y2, zj + h - 3.5f));
            return;
        }
        if (theme == TrackDef.THEME_GOLF) {
            // low stone parapet
            P[0] = x1;
            P[1] = G3.vy(y1, zi);
            P[2] = x2;
            P[3] = G3.vy(y2, zj);
            P[4] = x2;
            P[5] = G3.vy(y2, zj + 9);
            P[6] = x1;
            P[7] = G3.vy(y1, zi + 9);
            g.setColor(Proj.lit(col, side == frontSide(t, i) ? 0.78f : 0.92f));
            g.fillStrokePoly(P, 4);
            g.setColor(Proj.lit(col, 1.05f));
            g.setStrokeWidth(3.5f);
            g.line(x1, G3.vy(y1, zi + 9), x2, G3.vy(y2, zj + 9));
            return;
        }
        int postCol = Proj.lit(col, 0.8f);
        post(g, x2, y2, zj, h, postCol, 3f);
        if (firstPost) post(g, x1, y1, zi, h, postCol, 3f);
        g.setColor(col);
        g.setStrokeWidth(theme == TrackDef.THEME_YARD ? 2f : 3f);
        g.line(x1, G3.vy(y1, zi + h), x2, G3.vy(y2, zj + h));
        g.setColor(Proj.lit(col, 0.85f));
        g.setStrokeWidth(2f);
        g.line(x1, G3.vy(y1, zi + h * 0.5f), x2, G3.vy(y2, zj + h * 0.5f));
        if (theme == TrackDef.THEME_YARD) {
            // pickets
            g.setColor(col);
            g.setStrokeWidth(2.2f);
            for (int k = 1; k < 4; k++) {
                float f = k / 4f;
                float px = M.lerp(x1, x2, f), py = M.lerp(y1, y2, f), pz = M.lerp(zi, zj, f);
                g.line(px, G3.vy(py, pz), px, G3.vy(py, pz + h + 2));
            }
        }
    }

    private static void post(Gfx g, float x, float y, float z, float h, int col, float w) {
        g.setColor(col);
        g.setStrokeWidth(w);
        g.line(x, G3.vy(y, z), x, G3.vy(y, z + h + 1));
    }

    /** Front railing of samples i0..i0+count. */
    public static void frontRailing(Gfx g, Track t, int i0, int count) {
        int theme = t.def.theme;
        int rail = railColor(theme);
        for (int k = 0; k < count; k++) {
            int i = t.wrap(i0 + k), j = t.wrap(i0 + k + 1);
            if (t.zMain[i] < 1.5f && t.zMain[j] < 1.5f) continue;
            railing(g, t, i, j, frontSide(t, i), rail, theme, k == 0);
        }
    }

    // ------------------------------------------------------------------ tunnels

    public static float roofZ(int style) {
        switch (style) {
            case TrackDef.TUNNEL_TABLE:
                return 74f;
            case TrackDef.TUNNEL_WINDMILL:
                return 110f;
            case TrackDef.TUNNEL_BARN:
                return 96f;
            case TrackDef.TUNNEL_CRYPT:
                return 60f;
            default:
                return 52f;
        }
    }

    /** Darkened road surface and soot under a tunnel roof (baked). */
    public static void tunnelFloor(Gfx g, Track t, int i0, int count) {
        g.setStrokeWidth(0.8f);
        for (int k = 0; k <= count; k++) {
            int i = t.wrap(i0 + k), j = t.wrap(i0 + k + 1);
            float w = t.hw + 14;
            P[0] = t.offX(i, -w);
            P[1] = t.offY(i, -w) * Proj.K;
            P[2] = t.offX(j, -w);
            P[3] = t.offY(j, -w) * Proj.K;
            P[4] = t.offX(j, w);
            P[5] = t.offY(j, w) * Proj.K;
            P[6] = t.offX(i, w);
            P[7] = t.offY(i, w) * Proj.K;
            float edge = Math.min(k, count - k);
            g.setColor(M.withAlpha(0xFF000000, (int) (60 + Math.min(1f, edge / 3f) * 60)));
            g.fillPoly(P, 4);
        }
    }

    /**
     * Tunnel roof between samples a and b (inclusive), alpha 0..1. The style decides the look:
     * concrete pipe, garden table with cloth, crypt vault, windmill tower, barn, plastic tube.
     */
    public static void tunnelRoof(Gfx g, Track t, int i0, int count, int a, int b, int style, float alpha, float time) {
        float z = roofZ(style);
        float w = t.hw + 18;
        int col;
        switch (style) {
            case TrackDef.TUNNEL_TABLE:
                col = 0xFFF2EEE4;
                break;
            case TrackDef.TUNNEL_CRYPT:
                col = 0xFF6E6A63;
                break;
            case TrackDef.TUNNEL_WINDMILL:
                col = 0xFFE8E0CF;
                break;
            case TrackDef.TUNNEL_BARN:
                col = 0xFFA8332A;
                break;
            case TrackDef.TUNNEL_TUBE:
                col = 0xFF29B6F6;
                break;
            default:
                col = 0xFFA8A49A;
                break;
        }
        int al = (int) (M.clamp(alpha, 0, 1) * 255);
        g.setStrokeWidth(0.8f);
        for (int k = a; k <= b && k < count; k++) {
            int i = t.wrap(i0 + k), j = t.wrap(i0 + k + 1);
            int fs = frontSide(t, i);
            boolean round = style == TrackDef.TUNNEL_PIPE || style == TrackDef.TUNNEL_TUBE || style == TrackDef.TUNNEL_CRYPT;
            // front wall
            float fx1 = t.offX(i, fs * w), fy1 = t.offY(i, fs * w), fx2 = t.offX(j, fs * w), fy2 = t.offY(j, fs * w);
            P[0] = fx1;
            P[1] = G3.vy(fy1, 0);
            P[2] = fx2;
            P[3] = G3.vy(fy2, 0);
            P[4] = fx2;
            P[5] = G3.vy(fy2, round ? z * 0.55f : z);
            P[6] = fx1;
            P[7] = G3.vy(fy1, round ? z * 0.55f : z);
            g.setColor(M.withAlpha(Proj.lit(col, 0.62f), al));
            g.fillStrokePoly(P, 4);
            if (round) {
                // rounded top in three bands
                float[] bandZ = {0.55f, 0.85f, 1f, 0.85f, 0.55f};
                float[] bandW = {1f, 0.75f, 0f, -0.75f, -1f};
                for (int s = 0; s < 4; s++) {
                    float wa = bandW[s] * w * fs, wb = bandW[s + 1] * w * fs;
                    float za = bandZ[s] * z, zb = bandZ[s + 1] * z;
                    P[0] = t.offX(i, wa);
                    P[1] = G3.vy(t.offY(i, wa), za);
                    P[2] = t.offX(j, wa);
                    P[3] = G3.vy(t.offY(j, wa), za);
                    P[4] = t.offX(j, wb);
                    P[5] = G3.vy(t.offY(j, wb), zb);
                    P[6] = t.offX(i, wb);
                    P[7] = G3.vy(t.offY(i, wb), zb);
                    float sh = s == 0 ? 0.75f : (s == 1 ? 0.95f : (s == 2 ? 1.05f : 0.9f));
                    g.setColor(M.withAlpha(Proj.lit(col, sh), al));
                    g.fillStrokePoly(P, 4);
                }
                if (style == TrackDef.TUNNEL_PIPE && (k % 4) == 0) {
                    g.setColor(M.withAlpha(0xFF000000, al / 5));
                    g.setStrokeWidth(2f);
                    g.line(fx1, G3.vy(fy1, 0), fx1, G3.vy(fy1, z * 0.55f));
                    g.setStrokeWidth(0.8f);
                }
                if (style == TrackDef.TUNNEL_CRYPT && (k % 2) == 0) {
                    g.setColor(M.withAlpha(0xFF000000, al / 6));
                    g.setStrokeWidth(1f);
                    for (int r = 1; r < 4; r++) g.line(fx1, G3.vy(fy1, z * 0.14f * r), fx2, G3.vy(fy2, z * 0.14f * r));
                    g.setStrokeWidth(0.8f);
                }
                continue;
            }
            // flat or gabled roofs
            if (style == TrackDef.TUNNEL_BARN || style == TrackDef.TUNNEL_WINDMILL) {
                int roof = style == TrackDef.TUNNEL_BARN ? 0xFF5D4037 : 0xFF6D4C33;
                float rise = style == TrackDef.TUNNEL_BARN ? 50 : 30;
                for (int s = -1; s <= 1; s += 2) {
                    P[0] = t.offX(i, s * (w + 8));
                    P[1] = G3.vy(t.offY(i, s * (w + 8)), z - 4);
                    P[2] = t.offX(j, s * (w + 8));
                    P[3] = G3.vy(t.offY(j, s * (w + 8)), z - 4);
                    P[4] = t.px[j];
                    P[5] = G3.vy(t.py[j], z + rise);
                    P[6] = t.px[i];
                    P[7] = G3.vy(t.py[i], z + rise);
                    g.setColor(M.withAlpha(Proj.lit(roof, s == fs ? 0.8f : 1.0f), al));
                    g.fillStrokePoly(P, 4);
                }
                if (style == TrackDef.TUNNEL_BARN && (k % 2) == 0) {
                    g.setColor(M.withAlpha(0xFF000000, al / 5));
                    g.setStrokeWidth(1f);
                    g.line(fx1, G3.vy(fy1, 0), fx1, G3.vy(fy1, z));
                    g.setStrokeWidth(0.8f);
                }
                continue;
            }
            // table top with a hanging cloth
            P[0] = t.offX(i, -w);
            P[1] = G3.vy(t.offY(i, -w), z);
            P[2] = t.offX(j, -w);
            P[3] = G3.vy(t.offY(j, -w), z);
            P[4] = t.offX(j, w);
            P[5] = G3.vy(t.offY(j, w), z);
            P[6] = t.offX(i, w);
            P[7] = G3.vy(t.offY(i, w), z);
            g.setColor(M.withAlpha(col, al));
            g.fillStrokePoly(P, 4);
            // checkered cloth pattern
            g.setColor(M.withAlpha(0xFFE53935, al * 2 / 3));
            for (int c = -2; c < 2; c++) {
                if (((c + k) & 1) != 0) continue;
                float wa = c * w / 2, wb = (c + 1) * w / 2;
                P[0] = t.offX(i, wa);
                P[1] = G3.vy(t.offY(i, wa), z + 0.2f);
                P[2] = t.offX(j, wa);
                P[3] = G3.vy(t.offY(j, wa), z + 0.2f);
                P[4] = t.offX(j, wb);
                P[5] = G3.vy(t.offY(j, wb), z + 0.2f);
                P[6] = t.offX(i, wb);
                P[7] = G3.vy(t.offY(i, wb), z + 0.2f);
                g.fillPoly(P, 4);
            }
        }
        // portals at both ends
        if (a == 0) portal(g, t, i0, style, z, w, col, al, -1);
        if (b >= count - 1) portal(g, t, t.wrap(i0 + count), style, z, w, col, al, 1);
    }

    private static void portal(Gfx g, Track t, int i, int style, float z, float w, int col, int al, int dir) {
        // the portal face is perpendicular to the track; draw it only if it faces the camera
        float ny = t.ty[i] * dir;
        if (ny <= 0.05f && style != TrackDef.TUNNEL_WINDMILL) return;
        float x1 = t.offX(i, -w), y1 = t.offY(i, -w), x2 = t.offX(i, w), y2 = t.offY(i, w);
        float hz = style == TrackDef.TUNNEL_TABLE ? z : z;
        int face = Proj.lit(col, 0.5f + 0.45f * Math.max(0, ny));
        if (style == TrackDef.TUNNEL_TABLE) {
            // table edge and cloth hem
            g.setColor(M.withAlpha(face, al));
            g.setStrokeWidth(5f);
            g.line(x1, G3.vy(y1, hz), x2, G3.vy(y2, hz));
            return;
        }
        boolean round = style == TrackDef.TUNNEL_PIPE || style == TrackDef.TUNNEL_TUBE || style == TrackDef.TUNNEL_CRYPT;
        int n = 0;
        int seg = 10;
        // outer outline (arch or rectangle), inner opening dark
        for (int k = 0; k <= seg; k++) {
            float f = k / (float) seg;
            float lat = -w + 2 * w * f;
            float zz = round ? z * M.sqrt(Math.max(0, 1 - (2 * f - 1) * (2 * f - 1))) : z;
            P[n++] = t.offX(i, lat);
            P[n++] = G3.vy(t.offY(i, lat), Math.max(zz, round ? z * 0.55f * (1 - Math.abs(2 * f - 1)) : zz));
        }
        P[n++] = x2;
        P[n++] = G3.vy(y2, 0);
        P[n++] = x1;
        P[n++] = G3.vy(y1, 0);
        g.setColor(M.withAlpha(face, al));
        g.fillPoly(P, n / 2);
        // opening
        n = 0;
        float wi = t.hw + 4, zi = z * 0.82f;
        for (int k = 0; k <= seg; k++) {
            float f = k / (float) seg;
            float lat = -wi + 2 * wi * f;
            float zz = round ? zi * M.sqrt(Math.max(0, 1 - (2 * f - 1) * (2 * f - 1))) : zi;
            P[n++] = t.offX(i, lat);
            P[n++] = G3.vy(t.offY(i, lat), zz);
        }
        P[n++] = t.offX(i, wi);
        P[n++] = G3.vy(t.offY(i, wi), 0);
        P[n++] = t.offX(i, -wi);
        P[n++] = G3.vy(t.offY(i, -wi), 0);
        g.setColor(M.withAlpha(0xFF0E0C0A, al));
        g.fillPoly(P, n / 2);
        if (style == TrackDef.TUNNEL_CRYPT) {
            // skull keystone
            float kx = t.px[i], ky = G3.vy(t.py[i], z * 0.92f);
            g.setColor(M.withAlpha(0xFFE0DCCF, al));
            g.fillCircle(kx, ky, 5);
            g.setColor(M.withAlpha(0xFF111111, al));
            g.fillCircle(kx - 1.8f, ky - 0.5f, 1.2f);
            g.fillCircle(kx + 1.8f, ky - 0.5f, 1.2f);
        }
    }

    // ------------------------------------------------------------------ ramps

    public static void ramp(Gfx g, Track.Ramp r, int theme) {
        float ux = r.ux, uy = r.uy, vx = -uy, vy = ux;
        if (r.type == TrackDef.RAMP_HUMP) return; // earth humps are shaded into the ground (GroundPainter)
        int col = theme == TrackDef.THEME_SITE ? 0xFF8D8D8D : (theme == TrackDef.THEME_GOLF ? 0xFF2E9E46
                : (theme == TrackDef.THEME_HAUNT ? 0xFF4E4036 : 0xFFA07A4C));
        float L = r.len, W = r.halfW, Hh = r.height;
        float x0 = r.x, y0 = r.y;
        // shadow behind the high end
        g.setColor(0x44000000);
        P[0] = x0 + ux * L - vx * W;
        P[1] = (y0 + uy * L - vy * W) * Proj.K;
        P[2] = x0 + ux * L + vx * W;
        P[3] = (y0 + uy * L + vy * W) * Proj.K;
        P[4] = P[2] + Hh * Proj.SX;
        P[5] = (y0 + uy * L + vy * W + Hh * Proj.SY) * Proj.K;
        P[6] = P[0] + Hh * Proj.SX;
        P[7] = (y0 + uy * L - vy * W + Hh * Proj.SY) * Proj.K;
        g.fillPoly(P, 4);
        int steps = 6;
        g.setStrokeWidth(0.7f);
        // side faces (the one facing the camera) and the end face
        for (int s = -1; s <= 1; s += 2) {
            if (vy * s <= 0) continue;
            int n = 0;
            for (int k = 0; k <= steps; k++) {
                float u = L * k / steps;
                P[n++] = x0 + ux * u + vx * W * s;
                P[n++] = G3.vy(y0 + uy * u + vy * W * s, r.heightAt(x0 + ux * u, y0 + uy * u));
            }
            P[n++] = x0 + ux * L + vx * W * s;
            P[n++] = G3.vy(y0 + uy * L + vy * W * s, 0);
            g.setColor(Proj.lit(col, 0.6f));
            g.fillStrokePoly(P, n / 2);
        }
        if (uy > 0) {
            float hEnd = r.heightAt(x0 + ux * (L - 0.01f), y0 + uy * (L - 0.01f));
            P[0] = x0 + ux * L - vx * W;
            P[1] = G3.vy(y0 + uy * L - vy * W, 0);
            P[2] = x0 + ux * L + vx * W;
            P[3] = G3.vy(y0 + uy * L + vy * W, 0);
            P[4] = P[2];
            P[5] = G3.vy(y0 + uy * L + vy * W, hEnd);
            P[6] = P[0];
            P[7] = G3.vy(y0 + uy * L - vy * W, hEnd);
            g.setColor(Proj.lit(col, 0.55f));
            g.fillStrokePoly(P, 4);
        }
        // top surface in strips
        for (int k = 0; k < steps; k++) {
            float u0 = L * k / steps, u1 = L * (k + 1) / steps;
            float h0 = r.heightAt(x0 + ux * u0, y0 + uy * u0), h1 = r.heightAt(x0 + ux * (u1 - 0.01f), y0 + uy * (u1 - 0.01f));
            P[0] = x0 + ux * u0 - vx * W;
            P[1] = G3.vy(y0 + uy * u0 - vy * W, h0);
            P[2] = x0 + ux * u1 - vx * W;
            P[3] = G3.vy(y0 + uy * u1 - vy * W, h1);
            P[4] = x0 + ux * u1 + vx * W;
            P[5] = G3.vy(y0 + uy * u1 + vy * W, h1);
            P[6] = x0 + ux * u0 + vx * W;
            P[7] = G3.vy(y0 + uy * u0 + vy * W, h0);
            float slope = (h1 - h0) / (u1 - u0);
            g.setColor(Proj.lit(col, Proj.shade(-slope * ux, -slope * uy, 1f)));
            g.fillStrokePoly(P, 4);
            // planks / tread
            g.setColor(0x40000000);
            g.setStrokeWidth(1f);
            g.line(P[0], P[1], P[6], P[7]);
            g.setStrokeWidth(0.7f);
        }
        // hazard chevrons on the lip
        float u = L - 2, h = r.heightAt(x0 + ux * u, y0 + uy * u);
        for (int k = -2; k <= 2; k++) {
            float lat = k * W * 0.38f;
            g.setColor((k & 1) == 0 ? 0xFFFFC107 : 0xFF212121);
            g.setStrokeWidth(4f);
            g.line(x0 + ux * u + vx * (lat - W * 0.15f), G3.vy(y0 + uy * u + vy * (lat - W * 0.15f), h),
                    x0 + ux * u + vx * (lat + W * 0.15f), G3.vy(y0 + uy * u + vy * (lat + W * 0.15f), h));
        }
    }

    // ------------------------------------------------------------------ barriers

    public static float barrierHeight(int style) {
        switch (style) {
            case Theme.BARRIER_IRON:
                return 34;
            case Theme.BARRIER_HAY:
                return 20;
            case Theme.BARRIER_BARRICADE:
                return 18;
            case Theme.BARRIER_STONES:
                return 14;
            default:
                return 10;
        }
    }

    /** Barrier elements of a polyline from point index p0 to p1 (exclusive). */
    public static void barrier(Gfx g, float[] pts, int p0, int p1, Theme th) {
        int style = th.barrier;
        int n = pts.length / 2;
        p1 = Math.min(p1, n);
        switch (style) {
            case Theme.BARRIER_STONES:
                for (int i = p0; i < p1; i++) {
                    float x = pts[i * 2], y = pts[i * 2 + 1];
                    float h = Noise.hash(Math.round(x), Math.round(y));
                    float r = 8.5f + h * 4;
                    int col = M.mix(0xFF8D8A84, 0xFF6F665C, h);
                    G3.ellipsoid(g, x, y, r * 0.5f, r, r * 0.9f, r * 0.72f, col);
                    if (i + 1 < n) {
                        float mx = (x + pts[i * 2 + 2]) / 2, my = (y + pts[i * 2 + 3]) / 2;
                        float h2 = Noise.hash(Math.round(mx), Math.round(my) + 7);
                        G3.ellipsoid(g, mx, my, 4, 6 + h2 * 2, 5.5f, 5, M.mix(0xFF9A958C, 0xFF7E776E, h2));
                    }
                }
                break;
            case Theme.BARRIER_HAY:
                for (int i = p0; i < p1; i += 2) {
                    if (i + 1 >= n) break;
                    float x1 = pts[i * 2], y1 = pts[i * 2 + 1], x2 = pts[i * 2 + 2], y2 = pts[i * 2 + 3];
                    float a = (float) Math.atan2(y2 - y1, x2 - x1);
                    G3.boxRot(g, (x1 + x2) / 2, (y1 + y2) / 2, 0, a, 15, 10, 18, 0xFFD8B65A);
                    g.setColor(0x66A0782A);
                    g.setStrokeWidth(1f);
                    float cx = (x1 + x2) / 2, cy = (y1 + y2) / 2;
                    g.line(cx - 10, G3.vy(cy, 9), cx + 10, G3.vy(cy, 9));
                }
                break;
            case Theme.BARRIER_BARRICADE:
                for (int i = p0; i < p1; i++) {
                    if (i + 1 >= n) break;
                    float x1 = pts[i * 2], y1 = pts[i * 2 + 1], x2 = pts[i * 2 + 2], y2 = pts[i * 2 + 3];
                    float a = (float) Math.atan2(y2 - y1, x2 - x1);
                    int col = (i & 1) == 0 ? 0xFFE53935 : 0xFFF5F5F5;
                    G3.boxRot(g, (x1 + x2) / 2, (y1 + y2) / 2, 0, a, 7.6f, 6, 16, col);
                }
                break;
            case Theme.BARRIER_IRON:
                wall(g, pts, p0, p1, 3, 6, 0xFF55524D);
                g.setColor(0xFF1C1C1F);
                g.setStrokeWidth(1.8f);
                for (int i = p0; i < p1; i++) {
                    if (i + 1 >= n) break;
                    float x1 = pts[i * 2], y1 = pts[i * 2 + 1], x2 = pts[i * 2 + 2], y2 = pts[i * 2 + 3];
                    for (int k = 0; k < 2; k++) {
                        float f = k / 2f;
                        float px = M.lerp(x1, x2, f), py = M.lerp(y1, y2, f);
                        g.line(px, G3.vy(py, 6), px, G3.vy(py, 34));
                        P[0] = px - 2;
                        P[1] = G3.vy(py, 34);
                        P[2] = px + 2;
                        P[3] = G3.vy(py, 34);
                        P[4] = px;
                        P[5] = G3.vy(py, 39);
                        g.fillPoly(P, 3);
                    }
                    g.line(x1, G3.vy(y1, 12), x2, G3.vy(y2, 12));
                    g.line(x1, G3.vy(y1, 30), x2, G3.vy(y2, 30));
                }
                break;
            case Theme.BARRIER_CURB:
                wall(g, pts, p0, p1, 4, 10, 0xFFE8E4DA);
                break;
            default: // garden edging: round wooden palisade
                for (int i = p0; i < p1; i++) {
                    if (i + 1 >= n) break;
                    float x1 = pts[i * 2], y1 = pts[i * 2 + 1], x2 = pts[i * 2 + 2], y2 = pts[i * 2 + 3];
                    for (int k = 0; k < 3; k++) {
                        float f = k / 3f;
                        float px = M.lerp(x1, x2, f), py = M.lerp(y1, y2, f);
                        float hh = 9 + ((i * 3 + k) % 3) * 1.5f;
                        G3.cylinder(g, px, py, 0, 3f, hh, 0xFF9C6B3C, 0xFFC9A26E);
                    }
                }
                break;
        }
    }

    /** Continuous low wall along a polyline. */
    private static void wall(Gfx g, float[] pts, int p0, int p1, float halfW, float h, int col) {
        int n = pts.length / 2;
        g.setStrokeWidth(0.8f);
        for (int i = p0; i < p1; i++) {
            if (i + 1 >= n) break;
            float x1 = pts[i * 2], y1 = pts[i * 2 + 1], x2 = pts[i * 2 + 2], y2 = pts[i * 2 + 3];
            float dx = x2 - x1, dy = y2 - y1, l = Math.max(1e-3f, M.len(dx, dy));
            float nx = -dy / l * halfW, ny = dx / l * halfW;
            // face towards the camera
            float s = ny >= 0 ? 1 : -1;
            P[0] = x1 + nx * s;
            P[1] = G3.vy(y1 + ny * s, 0);
            P[2] = x2 + nx * s;
            P[3] = G3.vy(y2 + ny * s, 0);
            P[4] = P[2];
            P[5] = G3.vy(y2 + ny * s, h);
            P[6] = P[0];
            P[7] = G3.vy(y1 + ny * s, h);
            g.setColor(Proj.lit(col, 0.72f));
            g.fillStrokePoly(P, 4);
            P[0] = x1 - nx;
            P[1] = G3.vy(y1 - ny, h);
            P[2] = x2 - nx;
            P[3] = G3.vy(y2 - ny, h);
            P[4] = x2 + nx;
            P[5] = G3.vy(y2 + ny, h);
            P[6] = x1 + nx;
            P[7] = G3.vy(y1 + ny, h);
            g.setColor(Proj.lit(col, 1.02f));
            g.fillStrokePoly(P, 4);
        }
    }

    // ------------------------------------------------------------------ world border

    /** The fence / wall around the play area (drawn in view space). */
    public static void border(Gfx g, Track t, float l, float top, float r, float b) {
        Theme th = Theme.of(t.def.theme);
        float W = Track.WALL, h = 26;
        float ww = t.worldW, wh = t.worldH;
        // ground band
        g.setColor(th.border1);
        g.fillRect(-400, -400 * Proj.K, ww + 400, W * Proj.K);
        g.fillRect(-400, (wh - W) * Proj.K, ww + 400, (wh + 400) * Proj.K);
        g.fillRect(-400, 0, W, wh * Proj.K);
        g.fillRect(ww - W, 0, ww + 400, wh * Proj.K);
        // the wall itself along the inner edge
        int col = th.border2;
        // north wall: front face visible
        g.setColor(Proj.lit(col, 0.7f));
        g.fillRect(W - 4, G3.vy(W, h), ww - W + 4, G3.vy(W, 0));
        g.setColor(Proj.lit(col, 1.0f));
        g.fillRect(W - 4, G3.vy(W - 8, h), ww - W + 4, G3.vy(W, h));
        // side walls: top only
        g.fillRect(W - 8, G3.vy(W - 8, h), W, G3.vy(wh - W, h));
        g.fillRect(ww - W, G3.vy(W - 8, h), ww - W + 8, G3.vy(wh - W, h));
        g.setColor(Proj.lit(col, 0.6f));
        g.fillRect(W - 8, G3.vy(wh - W, h), W, G3.vy(wh - W, 0));
        g.fillRect(ww - W, G3.vy(wh - W, h), ww - W + 8, G3.vy(wh - W, 0));
        // south wall: only the top is visible above the ground band
        g.setColor(Proj.lit(col, 1.0f));
        g.fillRect(W - 8, G3.vy(wh - W, h), ww - W + 8, G3.vy(wh - W + 8, h));
        g.setColor(Proj.lit(col, 0.72f));
        g.fillRect(W - 8, G3.vy(wh - W + 8, h), ww - W + 8, G3.vy(wh - W + 8, 0));
        if (th.barrier == Theme.BARRIER_IRON || th.barrier == Theme.BARRIER_EDGING) {
            // posts on the wall
            g.setColor(Proj.lit(col, 0.5f));
            g.setStrokeWidth(2f);
            for (float x = W; x < ww - W; x += 60) g.line(x, G3.vy(W, 0), x, G3.vy(W, h));
        }
    }
}
