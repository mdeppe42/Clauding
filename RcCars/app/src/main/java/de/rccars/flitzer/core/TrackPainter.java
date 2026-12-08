package de.rccars.flitzer.core;

/**
 * Paints the static part of a track (floor, road, zones, barriers, static obstacles, walls).
 * The caller sets up the transform; l/t/r/b is the visible world rectangle used for culling.
 */
public final class TrackPainter {

    private static final class Style {
        int ground, groundA, groundB;
        int road, roadBorder, roadSpeckA, roadSpeckB;
        float borderWidth;
        int edgeLine;
        float edgeWidth, edgeInset;
        int center;
        int curbA, curbB;
        int barrierA, barrierB, barrierInner;
        int wall, wallLine;
    }

    private static final Style[] STYLES = new Style[4];

    static {
        Style k = new Style();
        k.ground = 0xFF5677B0;
        k.groundA = 0x2EFFFFFF;
        k.groundB = 0x26000030;
        k.road = 0xFF5E636B;
        k.roadBorder = 0xFF3B3F46;
        k.borderWidth = 7;
        k.roadSpeckA = 0x18FFFFFF;
        k.roadSpeckB = 0x1A000000;
        k.edgeLine = 0xFFF5F5F5;
        k.edgeWidth = 4;
        k.edgeInset = 9;
        k.center = 0xFFFFD54F;
        k.curbA = 0xFFE53935;
        k.curbB = 0xFFFFFFFF;
        k.barrierA = 0xFFE53935;
        k.barrierB = 0xFFFAFAFA;
        k.barrierInner = 0;
        k.wall = 0xFFD9B88A;
        k.wallLine = 0xFFB08D60;
        STYLES[TrackDef.THEME_KIDS_ROOM] = k;

        Style gd = new Style();
        gd.ground = 0xFF5B9E3A;
        gd.groundA = 0x55408A25;
        gd.groundB = 0x4D8BC34A;
        gd.road = 0xFFB38B5D;
        gd.roadBorder = 0xFF7D5C3B;
        gd.borderWidth = 9;
        gd.roadSpeckA = 0x40FFFFFF;
        gd.roadSpeckB = 0x40603F22;
        gd.edgeLine = 0;
        gd.center = 0;
        gd.curbA = 0;
        gd.barrierA = 0xFF8A6A44;
        gd.barrierB = 0xFF9E7B52;
        gd.barrierInner = 0xFFC9A273;
        gd.wall = 0xFF2F5E23;
        gd.wallLine = 0xFF3F7A2E;
        STYLES[TrackDef.THEME_GARDEN] = gd;

        Style ga = new Style();
        ga.ground = 0xFF9B9B95;
        ga.groundA = 0x22FFFFFF;
        ga.groundB = 0x22000000;
        ga.road = 0xFF45484D;
        ga.roadBorder = 0xFF2E3034;
        ga.borderWidth = 6;
        ga.roadSpeckA = 0x16FFFFFF;
        ga.roadSpeckB = 0x20000000;
        ga.edgeLine = 0xFFFFC107;
        ga.edgeWidth = 5;
        ga.edgeInset = 9;
        ga.center = 0xFFEEEEEE;
        ga.curbA = 0xFFFFC107;
        ga.curbB = 0xFF212121;
        ga.barrierA = 0xFF1E1E1E;
        ga.barrierB = 0xFF262626;
        ga.barrierInner = 0xFF4A4A4A;
        ga.wall = 0xFF5F6366;
        ga.wallLine = 0xFFFFC107;
        STYLES[TrackDef.THEME_GARAGE] = ga;

        Style kt = new Style();
        kt.ground = 0xFFEDE6D6;
        kt.groundA = 0xFFC9BFA9;
        kt.groundB = 0x33000000;
        kt.road = 0x2C2F6FB0;
        kt.roadBorder = 0;
        kt.borderWidth = 0;
        kt.roadSpeckA = 0;
        kt.roadSpeckB = 0;
        kt.edgeLine = 0xFF3D8BD8;
        kt.edgeWidth = 12;
        kt.edgeInset = 6;
        kt.center = 0;
        kt.curbA = 0;
        kt.barrierA = 0xFFFFD54F;
        kt.barrierB = 0xFF66BB6A;
        kt.barrierInner = 0;
        kt.wall = 0xFFF5F5F0;
        kt.wallLine = 0xFFB0A898;
        STYLES[TrackDef.THEME_KITCHEN] = kt;
    }

    private static final float[] Q = new float[8];

    private TrackPainter() {
    }

    public static int groundColor(int theme) {
        return STYLES[theme].ground;
    }

    public static int roadColor(int theme) {
        Style s = STYLES[theme];
        return theme == TrackDef.THEME_KITCHEN ? 0xFF3D8BD8 : s.road;
    }

    static float hash(int a, int b, int c) {
        int x = a * 374761393 + b * 668265263 + c * 1274126177;
        x = (x ^ (x >>> 13)) * 1274126177;
        x ^= x >>> 16;
        return (x & 0xFFFFFF) / 16777216f;
    }

    public static void paint(Gfx g, Track t, float l, float tp, float r, float b, boolean detail) {
        Style s = STYLES[t.def.theme];
        ground(g, t, s, l, tp, r, b, detail);
        decor(g, t, l, tp, r, b);
        road(g, t, s, l, tp, r, b, detail);
        zones(g, t, l, tp, r, b);
        startLine(g, t);
        barriers(g, t, s, l, tp, r, b);
        for (int i = 0; i < t.obstacles.size(); i++) {
            Obstacle o = t.obstacles.get(i);
            if (o.dynamic()) continue;
            float e = o.extent() + 20;
            if (o.x + e < l || o.x - e > r || o.y + e < tp || o.y - e > b) continue;
            ObstaclePainter.draw(g, o);
        }
        walls(g, t, s);
    }

    // ------------------------------------------------------------------ floor

    private static void ground(Gfx g, Track t, Style s, float l, float tp, float r, float b, boolean detail) {
        int theme = t.def.theme;
        g.setColor(s.ground);
        g.fillRect(Math.max(0, l), Math.max(0, tp), Math.min(t.worldW, r), Math.min(t.worldH, b));
        final int cell = 96;
        int c0 = Math.max(0, (int) (l / cell) - 1), c1 = (int) (r / cell) + 1;
        int r0 = Math.max(0, (int) (tp / cell) - 1), r1 = (int) (b / cell) + 1;

        if (theme == TrackDef.THEME_KITCHEN) {
            final int tile = 100;
            int tc0 = Math.max(0, (int) (l / tile)), tc1 = (int) (r / tile) + 1;
            int tr0 = Math.max(0, (int) (tp / tile)), tr1 = (int) (b / tile) + 1;
            g.setColor(s.groundA);
            for (int ry = tr0; ry <= tr1; ry++) {
                for (int cx = tc0; cx <= tc1; cx++) {
                    if (((cx + ry) & 1) == 0) g.fillRect(cx * tile, ry * tile, cx * tile + tile, ry * tile + tile);
                }
            }
            g.setColor(0x55A59C88);
            for (int cx = tc0; cx <= tc1; cx++) g.fillRect(cx * tile - 1.5f, tp, cx * tile + 1.5f, b);
            for (int ry = tr0; ry <= tr1; ry++) g.fillRect(l, ry * tile - 1.5f, r, ry * tile + 1.5f);
            if (!detail) return;
            for (int ry = r0; ry <= r1; ry++) {
                for (int cx = c0; cx <= c1; cx++) {
                    for (int k = 0; k < 6; k++) {
                        float x = (cx + hash(cx, ry, k)) * cell, y = (ry + hash(cx, ry, k + 50)) * cell;
                        g.setColor(k % 2 == 0 ? 0x30FFFFFF : 0x14000000);
                        g.fillCircle(x, y, 1.5f + hash(cx, ry, k + 90) * 2f);
                    }
                }
            }
            return;
        }
        if (theme == TrackDef.THEME_GARDEN) {
            // lawn mowing stripes
            g.setColor(0x14FFFFFF);
            for (int band = 0; band * 160 < t.worldW; band += 2) {
                float x0 = band * 160f;
                if (x0 + 160 < l || x0 > r) continue;
                g.fillRect(x0, tp, x0 + 160, b);
            }
        }
        if (theme == TrackDef.THEME_GARAGE) {
            g.setColor(0x40000000);
            for (float x = 480; x < t.worldW; x += 480) if (x > l - 4 && x < r + 4) g.fillRect(x - 1.5f, tp, x + 1.5f, b);
            for (float y = 480; y < t.worldH; y += 480) if (y > tp - 4 && y < b + 4) g.fillRect(l, y - 1.5f, r, y + 1.5f);
        }
        if (!detail) return;
        for (int ry = r0; ry <= r1; ry++) {
            for (int cx = c0; cx <= c1; cx++) {
                if (theme == TrackDef.THEME_GARDEN) {
                    g.setStrokeWidth(1.8f);
                    for (int k = 0; k < 42; k++) {
                        float x = (cx + hash(cx, ry, k)) * cell, y = (ry + hash(cx, ry, k + 100)) * cell;
                        float ang = -M.PI / 2 + (hash(cx, ry, k + 200) - 0.5f) * 1.2f;
                        float len = 5 + hash(cx, ry, k + 300) * 6;
                        g.setColor(k % 2 == 0 ? s.groundA : s.groundB);
                        g.line(x, y, x + M.cos(ang) * len, y + M.sin(ang) * len);
                    }
                    if (hash(cx, ry, 999) < 0.18f) {
                        float x = (cx + 0.5f) * cell, y = (ry + 0.5f) * cell;
                        g.setColor(0xFFFFFFFF);
                        for (int p = 0; p < 4; p++) g.fillCircle(x + M.cos(p * 1.57f) * 3, y + M.sin(p * 1.57f) * 3, 2.6f);
                        g.setColor(0xFFFFEB3B);
                        g.fillCircle(x, y, 2f);
                    }
                } else {
                    int count = theme == TrackDef.THEME_KIDS_ROOM ? 70 : 28;
                    float size = theme == TrackDef.THEME_KIDS_ROOM ? 2.4f : 2f;
                    for (int k = 0; k < count; k++) {
                        float x = (cx + hash(cx, ry, k)) * cell, y = (ry + hash(cx, ry, k + 100)) * cell;
                        g.setColor(k % 2 == 0 ? s.groundA : s.groundB);
                        g.fillRect(x, y, x + size, y + size);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ decorations

    private static void decor(Gfx g, Track t, float l, float tp, float r, float b) {
        for (int i = 0; i < t.def.decor.size(); i++) {
            TrackDef.Decor d = t.def.decor.get(i);
            float ex = d.w + 30, ey = d.h + 30;
            if (d.x + ex < l || d.x - ex > r || d.y + ey < tp || d.y - ey > b) continue;
            switch (d.type) {
                case TrackDef.DECOR_RUG_ROUND: {
                    int c = d.color;
                    for (int ring = 0; ring < 5; ring++) {
                        float f = 1f - ring * 0.18f;
                        g.setColor(ring % 2 == 0 ? c : M.lighter(c, 0.3f));
                        g.fillOval(d.x, d.y, d.w * f, d.h * f);
                    }
                    break;
                }
                case TrackDef.DECOR_RUG_RECT: {
                    int c = d.color;
                    g.setColor(0xFFF5F0E0);
                    g.setStrokeWidth(3);
                    for (float y = d.y - d.h + 8; y < d.y + d.h - 4; y += 12) {
                        g.line(d.x - d.w - 14, y, d.x - d.w, y);
                        g.line(d.x + d.w, y, d.x + d.w + 14, y);
                    }
                    g.setColor(M.darker(c, 0.25f));
                    g.fillRect(d.x - d.w, d.y - d.h, d.x + d.w, d.y + d.h);
                    g.setColor(c);
                    g.fillRect(d.x - d.w + 18, d.y - d.h + 18, d.x + d.w - 18, d.y + d.h - 18);
                    g.setColor(M.lighter(c, 0.35f));
                    for (float x = d.x - d.w + 50; x < d.x + d.w - 40; x += 70) {
                        Q[0] = x;
                        Q[1] = d.y;
                        Q[2] = x + 25;
                        Q[3] = d.y - 25;
                        Q[4] = x + 50;
                        Q[5] = d.y;
                        Q[6] = x + 25;
                        Q[7] = d.y + 25;
                        g.fillPoly(Q, 4);
                    }
                    break;
                }
                case TrackDef.DECOR_FLOWERS: {
                    int[] cols = {0xFFE91E63, 0xFFFFEB3B, 0xFFFFFFFF, 0xFFAB47BC, 0xFFFF7043};
                    g.setColor(0x403E2723);
                    g.fillOval(d.x, d.y, d.w, d.h);
                    for (int k = 0; k < 16; k++) {
                        float ang = hash(i, k, 1) * M.TAU, rad = M.sqrt(hash(i, k, 2));
                        float fx = d.x + M.cos(ang) * rad * d.w * 0.85f, fy = d.y + M.sin(ang) * rad * d.h * 0.85f;
                        g.setColor(0xFF2E7D32);
                        g.fillCircle(fx + 3, fy + 3, 5);
                        g.setColor(cols[(int) (hash(i, k, 3) * cols.length)]);
                        for (int p = 0; p < 5; p++) g.fillCircle(fx + M.cos(p * 1.256f) * 4.5f, fy + M.sin(p * 1.256f) * 4.5f, 3.6f);
                        g.setColor(0xFFFFC107);
                        g.fillCircle(fx, fy, 2.6f);
                    }
                    break;
                }
                case TrackDef.DECOR_STAIN: {
                    g.setColor(M.alpha(d.color, 0.5f));
                    g.fillOval(d.x, d.y, d.w, d.h);
                    g.fillOval(d.x + d.w * 0.4f, d.y - d.h * 0.2f, d.w * 0.6f, d.h * 0.5f);
                    break;
                }
                case TrackDef.DECOR_PUZZLE: {
                    int[] cols = {0xFFEF5350, 0xFF42A5F5, 0xFF66BB6A, 0xFFFFCA28};
                    float sq = 110;
                    int k = 0;
                    for (float y = d.y - d.h; y < d.y + d.h - 1; y += sq) {
                        for (float x = d.x - d.w; x < d.x + d.w - 1; x += sq) {
                            g.setColor(cols[k++ % cols.length]);
                            g.fillRect(x, y, Math.min(x + sq, d.x + d.w), Math.min(y + sq, d.y + d.h));
                            g.setColor(0x22000000);
                            g.fillCircle(x + sq * 0.5f, y + 2, 12);
                        }
                        k++;
                    }
                    break;
                }
                case TrackDef.DECOR_MAT:
                default: {
                    g.setColor(d.color);
                    g.fillRoundRect(d.x - d.w, d.y - d.h, d.x + d.w, d.y + d.h, 18);
                    g.setColor(M.darker(d.color, 0.2f));
                    g.setStrokeWidth(4);
                    g.strokeRoundRect(d.x - d.w + 10, d.y - d.h + 10, d.x + d.w - 10, d.y + d.h - 10, 12);
                    break;
                }
            }
        }
    }

    // ------------------------------------------------------------------ road

    private static float[] offsetPoly(Track t, float d) {
        float[] p = new float[t.n * 2];
        for (int i = 0; i < t.n; i++) {
            p[i * 2] = t.offX(i, d);
            p[i * 2 + 1] = t.offY(i, d);
        }
        return p;
    }

    private static float[] smoothCurv(Track t) {
        float[] sm = new float[t.n];
        for (int i = 0; i < t.n; i++) {
            float s = 0;
            for (int k = -3; k <= 3; k++) s += t.curv[t.wrap(i + k)];
            sm[i] = s / 7f;
        }
        return sm;
    }

    private static void road(Gfx g, Track t, Style s, float l, float tp, float r, float b, boolean detail) {
        float hw = t.hw;
        float[] center = offsetPoly(t, 0);
        if (s.roadBorder != 0) {
            g.setColor(s.roadBorder);
            g.setStrokeWidth(2 * hw + 2 * s.borderWidth);
            g.strokePoly(center, t.n, true);
        }
        g.setColor(s.road);
        g.setStrokeWidth(2 * hw);
        g.strokePoly(center, t.n, true);

        int theme = t.def.theme;
        if (detail && s.roadSpeckA != 0) {
            final int cell = 64;
            int c0 = Math.max(0, (int) (l / cell) - 1), c1 = (int) (r / cell) + 1;
            int r0 = Math.max(0, (int) (tp / cell) - 1), r1 = (int) (b / cell) + 1;
            for (int ry = r0; ry <= r1; ry++) {
                for (int cx = c0; cx <= c1; cx++) {
                    int count = theme == TrackDef.THEME_GARDEN ? 22 : 40;
                    for (int k = 0; k < count; k++) {
                        float x = (cx + hash(cx, ry, k + 7)) * cell, y = (ry + hash(cx, ry, k + 77)) * cell;
                        if (t.surfaceAt(x, y) != Track.ROAD) continue;
                        g.setColor(k % 2 == 0 ? s.roadSpeckA : s.roadSpeckB);
                        if (theme == TrackDef.THEME_GARDEN) g.fillCircle(x, y, 1.5f + hash(cx, ry, k + 177) * 2.5f);
                        else g.fillRect(x, y, x + 2.2f, y + 2.2f);
                    }
                }
            }
        }

        float[] sm = smoothCurv(t);
        // curbs on corners
        if (s.curbA != 0) {
            float cw = 13;
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < t.n; i++) {
                    if (Math.abs(sm[i]) < 1f / 600f) continue;
                    int j = t.wrap(i + 1);
                    float d0 = side * (hw - cw), d1 = side * hw;
                    Q[0] = t.offX(i, d0);
                    Q[1] = t.offY(i, d0);
                    Q[2] = t.offX(j, d0);
                    Q[3] = t.offY(j, d0);
                    Q[4] = t.offX(j, d1);
                    Q[5] = t.offY(j, d1);
                    Q[6] = t.offX(i, d1);
                    Q[7] = t.offY(i, d1);
                    g.setColor(((i / 2) & 1) == 0 ? s.curbA : s.curbB);
                    g.fillPoly(Q, 4);
                }
            }
        }
        if (s.edgeLine != 0) {
            g.setColor(s.edgeLine);
            g.setStrokeWidth(s.edgeWidth);
            for (int side = -1; side <= 1; side += 2) {
                float[] e = offsetPoly(t, side * (hw - s.edgeInset));
                if (s.curbA == 0) {
                    g.strokePoly(e, t.n, true);
                } else {
                    // edge line only on straights (curbs replace it in corners)
                    for (int i = 0; i < t.n; i++) {
                        if (Math.abs(sm[i]) >= 1f / 600f) continue;
                        int j = t.wrap(i + 1);
                        g.line(e[i * 2], e[i * 2 + 1], e[j * 2], e[j * 2 + 1]);
                    }
                }
            }
        }
        if (s.center != 0) {
            g.setColor(s.center);
            g.setStrokeWidth(4);
            for (int i = 6; i < t.n - 4; i += 5) {
                int j = t.wrap(i + 2);
                g.line(t.px[i], t.py[i], t.px[j], t.py[j]);
            }
        }
        if (theme == TrackDef.THEME_GARDEN) {
            // border stones along both edges
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < t.n; i += 2) {
                    float d = side * (hw + 5);
                    float x = t.offX(i, d), y = t.offY(i, d);
                    if (x < l - 20 || x > r + 20 || y < tp - 20 || y > b + 20) continue;
                    float rad = 5 + hash(i, side + 5, 3) * 3;
                    g.setColor(0xFF6E6A64);
                    g.fillCircle(x + 1.5f, y + 1.5f, rad);
                    g.setColor(0xFFA8A39A);
                    g.fillCircle(x, y, rad);
                    g.setColor(0xFFC9C4BA);
                    g.fillCircle(x - rad * 0.3f, y - rad * 0.3f, rad * 0.4f);
                }
            }
        }
        if (theme == TrackDef.THEME_KITCHEN) {
            // direction arrows painted on the floor
            g.setColor(0x553D8BD8);
            for (int i = t.n / 16; i < t.n; i += t.n / 8) {
                g.save();
                g.translate(t.px[i], t.py[i]);
                g.rotate((float) Math.atan2(t.ty[i], t.tx[i]));
                Q[0] = 18;
                Q[1] = 0;
                Q[2] = -10;
                Q[3] = -18;
                Q[4] = -4;
                Q[5] = 0;
                Q[6] = -10;
                Q[7] = 18;
                g.fillPoly(Q, 4);
                g.restore();
            }
        }
    }

    // ------------------------------------------------------------------ zones

    private static void zones(Gfx g, Track t, float l, float tp, float r, float b) {
        boolean kitchen = t.def.theme == TrackDef.THEME_KITCHEN;
        for (int i = 0; i < t.zones.size(); i++) {
            float[] z = t.zones.get(i);
            int type = (int) z[0];
            float x = z[1], y = z[2], rx = z[3], ry = z[4];
            if (x + rx + 40 < l || x - rx - 40 > r || y + ry + 40 < tp || y - ry - 40 > b) continue;
            if (type == Track.WATER && rx < 120) {
                g.setColor(0xFF6B5136);
                g.fillOval(x, y, rx + 6, ry + 6);
                g.setColor(0xFF5D7F98);
                g.fillOval(x, y, rx, ry);
                g.setColor(0xFF7FA3BD);
                g.fillOval(x - rx * 0.15f, y - ry * 0.15f, rx * 0.6f, ry * 0.55f);
                g.setColor(0x55FFFFFF);
                g.fillOval(x - rx * 0.3f, y - ry * 0.35f, rx * 0.22f, ry * 0.1f);
            } else if (type == Track.OIL && kitchen) {
                g.setColor(0xF0FAFAF5);
                g.fillOval(x, y, rx, ry);
                for (int k = 0; k < 4; k++) {
                    float a = hash(i, k, 41) * M.TAU;
                    g.fillCircle(x + M.cos(a) * rx * 0.85f, y + M.sin(a) * ry * 0.85f, Math.min(rx, ry) * (0.2f + 0.15f * hash(i, k, 42)));
                }
                g.setColor(0xFFFFFFFF);
                g.fillOval(x - rx * 0.25f, y - ry * 0.3f, rx * 0.3f, ry * 0.15f);
            } else if (type == Track.WATER) {
                g.setColor(0xFF6B5136);
                g.fillOval(x, y, rx + 12, ry + 12);
                g.setColor(0xFF2F78B5);
                g.fillOval(x, y, rx + 2, ry + 2);
                g.setColor(0xFF3E8ED0);
                g.fillOval(x - rx * 0.05f, y - ry * 0.05f, rx * 0.85f, ry * 0.85f);
                g.setColor(0x33FFFFFF);
                g.setStrokeWidth(3);
                for (int k = 0; k < 4; k++) {
                    float a = hash(i, k, 11) * M.TAU, rr = 0.3f + 0.4f * hash(i, k, 12);
                    float cx = x + M.cos(a) * rx * rr, cy = y + M.sin(a) * ry * rr;
                    g.strokeCircle(cx, cy, 14 + k * 4);
                }
                for (int k = 0; k < 6; k++) {
                    float a = hash(i, k, 21) * M.TAU, rr = 0.35f + 0.5f * hash(i, k, 22);
                    float cx = x + M.cos(a) * rx * rr, cy = y + M.sin(a) * ry * rr;
                    float pr = 11 + hash(i, k, 23) * 8;
                    g.setColor(0xFF2E7D32);
                    g.fillCircle(cx, cy, pr);
                    g.setColor(0xFF43A047);
                    g.fillCircle(cx - 1, cy - 1, pr * 0.8f);
                    g.setColor(0xFF2F78B5);
                    Q[0] = cx;
                    Q[1] = cy;
                    Q[2] = cx + M.cos(a) * pr * 1.2f - M.sin(a) * pr * 0.5f;
                    Q[3] = cy + M.sin(a) * pr * 1.2f + M.cos(a) * pr * 0.5f;
                    Q[4] = cx + M.cos(a) * pr * 1.2f + M.sin(a) * pr * 0.5f;
                    Q[5] = cy + M.sin(a) * pr * 1.2f - M.cos(a) * pr * 0.5f;
                    g.fillPoly(Q, 3);
                    if (k % 3 == 0) {
                        g.setColor(0xFFF48FB1);
                        g.fillCircle(cx + 3, cy - 3, 4);
                    }
                }
            } else if (type == Track.OIL) {
                g.setColor(0xD0141414);
                g.fillOval(x, y, rx, ry);
                g.setColor(0xC0141414);
                for (int k = 0; k < 5; k++) {
                    float a = hash(i, k, 31) * M.TAU;
                    g.fillCircle(x + M.cos(a) * rx * 0.8f, y + M.sin(a) * ry * 0.8f, Math.min(rx, ry) * (0.25f + 0.2f * hash(i, k, 32)));
                }
                g.setStrokeWidth(3);
                g.setColor(0x447E57C2);
                g.strokeCircle(x - rx * 0.2f, y - ry * 0.15f, Math.min(rx, ry) * 0.45f);
                g.setColor(0x4426C6DA);
                g.strokeCircle(x - rx * 0.15f, y - ry * 0.1f, Math.min(rx, ry) * 0.32f);
                g.setColor(0x33FFFFFF);
                g.fillOval(x - rx * 0.3f, y - ry * 0.35f, rx * 0.25f, ry * 0.12f);
            }
        }
    }

    // ------------------------------------------------------------------ start line & grid

    private static void startLine(Gfx g, Track t) {
        float ang = (float) Math.atan2(t.ty[0], t.tx[0]);
        g.save();
        g.translate(t.px[0], t.py[0]);
        g.rotate(ang);
        float sq = 12;
        int cols = (int) (2 * t.hw / sq);
        float start = -cols * sq / 2;
        for (int row = 0; row < 2; row++) {
            for (int c = 0; c < cols; c++) {
                g.setColor(((row + c) & 1) == 0 ? 0xFFFFFFFF : 0xFF111111);
                g.fillRect(-sq + row * sq, start + c * sq, row * sq, start + (c + 1) * sq);
            }
        }
        g.restore();
        float[] slot = new float[3];
        for (int s = 0; s < 4; s++) {
            t.gridSlot(s, slot);
            g.save();
            g.translate(slot[0], slot[1]);
            g.rotate(slot[2]);
            g.setColor(0xCCFFFFFF);
            g.setStrokeWidth(3);
            g.line(14, -20, 14, 20);
            g.line(14, -20, -22, -20);
            g.line(14, 20, -22, 20);
            g.restore();
        }
    }

    // ------------------------------------------------------------------ barriers & walls

    private static void barriers(Gfx g, Track t, Style s, float l, float tp, float r, float b) {
        float rad = Track.BARRIER_R;
        for (int k = 0; k < t.barriers.size(); k++) {
            float[] p = t.barriers.get(k);
            g.setColor(0x40000000);
            for (int i = 0; i < p.length; i += 2) {
                if (p[i] < l - 30 || p[i] > r + 30 || p[i + 1] < tp - 30 || p[i + 1] > b + 30) continue;
                g.fillCircle(p[i] + 4, p[i + 1] + 5, rad + 1);
            }
            for (int i = 0; i < p.length; i += 2) {
                if (p[i] < l - 30 || p[i] > r + 30 || p[i + 1] < tp - 30 || p[i + 1] > b + 30) continue;
                g.setColor(((i / 2) & 1) == 0 ? s.barrierA : s.barrierB);
                g.fillCircle(p[i], p[i + 1], rad + 1);
                if (s.barrierInner != 0) {
                    g.setColor(s.barrierInner);
                    g.fillCircle(p[i], p[i + 1], rad * 0.45f);
                } else {
                    g.setColor(0x33FFFFFF);
                    g.fillCircle(p[i] - 2.5f, p[i + 1] - 2.5f, rad * 0.4f);
                }
            }
        }
    }

    private static void walls(Gfx g, Track t, Style s) {
        float w = Track.WALL, W = t.worldW, H = t.worldH;
        g.setColor(0x50000000);
        g.fillRect(w, w, W - w, w + 10);
        g.fillRect(w, w, w + 10, H - w);
        g.setColor(s.wall);
        g.fillRect(0, 0, W, w);
        g.fillRect(0, H - w, W, H);
        g.fillRect(0, 0, w, H);
        g.fillRect(W - w, 0, W, H);
        g.setColor(s.wallLine);
        g.setStrokeWidth(4);
        g.line(w, w, W - w, w);
        g.line(w, H - w, W - w, H - w);
        g.line(w, w, w, H - w);
        g.line(W - w, w, W - w, H - w);
        if (t.def.theme == TrackDef.THEME_GARAGE) {
            // hazard stripes on the walls
            g.setColor(0xFF212121);
            g.setStrokeWidth(8);
            for (float x = 20; x < W; x += 40) {
                g.line(x, 2, x + 14, w - 4);
                g.line(x, H - w + 4, x + 14, H - 2);
            }
            for (float y = 20; y < H; y += 40) {
                g.line(2, y, w - 4, y + 14);
                g.line(W - w + 4, y, W - 2, y + 14);
            }
        } else if (t.def.theme == TrackDef.THEME_GARDEN) {
            g.setColor(0xFF3F7A2E);
            for (float x = 10; x < W; x += 26) {
                g.fillCircle(x, w * 0.5f, 10);
                g.fillCircle(x, H - w * 0.5f, 10);
            }
            for (float y = 10; y < H; y += 26) {
                g.fillCircle(w * 0.5f, y, 10);
                g.fillCircle(W - w * 0.5f, y, 10);
            }
        }
    }
}
