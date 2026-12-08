package de.rccars.flitzer.core;

/**
 * The walls that line the roads, in the oblique view. Each style is drawn in chunks of a wall
 * polyline; elements are placed by arc length so neighbouring chunks join without seams.
 */
public final class WallPainter {
    private static final float[] P = new float[64];
    /** Elements of a chunk: x, y, dir x, dir y, index. */
    private static final float[] E = new float[5 * 160];
    private static final float[] S = new float[4 * 160];

    private WallPainter() {
    }

    /** Half thickness of a wall (its center line lies this far behind the face). */
    public static float half(int style) {
        switch (style) {
            case Theme.BARRIER_HAY:
                return 9f;
            case Theme.BARRIER_HEDGE:
                return 8.5f;
            case Theme.BARRIER_TIRES:
                return 7.5f;
            case Theme.BARRIER_STONES:
            case Theme.BARRIER_LOGS:
            case Theme.BARRIER_JERSEY:
                return 7f;
            case Theme.BARRIER_BARRICADE:
            case Theme.BARRIER_TUBE:
            case Theme.BARRIER_BRICK:
                return 6f;
            case Theme.BARRIER_CURB:
                return 5f;
            case Theme.BARRIER_IRON:
            case Theme.BARRIER_EDGING:
                return 4f;
            case Theme.BARRIER_PLANKS:
                return 3f;
            default:
                return 5f;
        }
    }

    /** Height of the tallest part of a wall. */
    public static float height(int style) {
        switch (style) {
            case Theme.BARRIER_IRON:
                return 36;
            case Theme.BARRIER_HAY:
            case Theme.BARRIER_PLANKS:
                return 17;
            case Theme.BARRIER_BARRICADE:
            case Theme.BARRIER_HEDGE:
            case Theme.BARRIER_JERSEY:
                return 15;
            case Theme.BARRIER_LOGS:
                return 15;
            case Theme.BARRIER_TUBE:
            case Theme.BARRIER_BRICK:
            case Theme.BARRIER_EDGING:
                return 12;
            case Theme.BARRIER_STONES:
            case Theme.BARRIER_TIRES:
                return 11;
            default:
                return 8;
        }
    }

    /** Draws the wall elements between points p0 and p1. */
    public static void draw(Gfx g, Track.Wall w, int p0, int p1) {
        int np = w.pts.length / 2;
        p1 = Math.min(p1, np - 1);
        if (p1 <= p0) return;
        int style = w.style;
        shadow(g, w, p0, p1, height(style), half(style));
        switch (style) {
            case Theme.BARRIER_STONES: {
                int c = walk(w, p0, p1, 10f);
                for (int e = 0; e < c; e++) {
                    float x = E[e * 5], y = E[e * 5 + 1];
                    float h = Noise.hash((int) E[e * 5 + 4], 31);
                    float r = 5.6f + h * 2.6f;
                    int col = M.mix(0xFF8D8A84, 0xFF6F665C, Noise.hash((int) E[e * 5 + 4], 7));
                    G3.ellipsoid(g, x + (h - 0.5f) * 2f, y, r * 0.45f, r, r * 0.9f, r * 0.75f, col);
                }
                break;
            }
            case Theme.BARRIER_HAY: {
                int c = walk(w, p0, p1, 25f);
                for (int e = 0; e < c; e++) {
                    float x = E[e * 5], y = E[e * 5 + 1];
                    int k = (int) E[e * 5 + 4];
                    float h = Noise.hash(k, 5);
                    float a = (float) Math.atan2(E[e * 5 + 3], E[e * 5 + 2]) + (h - 0.5f) * 0.12f;
                    int col = M.mix(0xFFD8B65A, 0xFFC9A24C, Noise.hash(k, 9));
                    G3.boxRot(g, x, y, 0, a, 11.6f, 8.6f, 15f + h * 1.5f, col);
                    // twine
                    float ca = M.cos(a), sa = M.sin(a);
                    g.setColor(0x88805A20);
                    g.setStrokeWidth(1.1f);
                    for (int s = -1; s <= 1; s += 2) {
                        float tx = x + ca * 5f * s, ty = y + sa * 5f * s;
                        g.line(tx + sa * 8.6f, G3.vy(ty - ca * 8.6f, 15.5f + h * 1.5f), tx - sa * 8.6f,
                                G3.vy(ty + ca * 8.6f, 15.5f + h * 1.5f));
                    }
                }
                break;
            }
            case Theme.BARRIER_BARRICADE: {
                int c = walk(w, p0, p1, 17f);
                for (int e = 0; e < c; e++) {
                    float x = E[e * 5], y = E[e * 5 + 1];
                    int k = (int) E[e * 5 + 4];
                    float a = (float) Math.atan2(E[e * 5 + 3], E[e * 5 + 2]);
                    int col = (k & 1) == 0 ? 0xFFE53935 : 0xFFF2F2F0;
                    G3.boxRot(g, x, y, 0, a, 8f, 5.5f, 15f, col);
                    g.setColor((k & 1) == 0 ? 0xFF9E2421 : 0xFFB8B8B4);
                    g.fillOval(x, G3.vy(y, 15f), 3.2f, 1.6f);
                }
                break;
            }
            case Theme.BARRIER_TIRES: {
                int c = walk(w, p0, p1, 14.5f);
                for (int e = 0; e < c; e++) {
                    float x = E[e * 5], y = E[e * 5 + 1];
                    int k = (int) E[e * 5 + 4];
                    boolean paint = k % 4 == 0;
                    G3.cylinder(g, x, y, 0, 7.2f, 5f, 0xFF2A2A2A, 0xFF3C3C3C);
                    G3.cylinder(g, x, y, 5f, 7.2f, 5f, paint ? 0xFFE8E8E4 : 0xFF2C2C2C, paint ? 0xFFF7F7F4 : 0xFF404040);
                    g.setColor(0xFF111111);
                    g.fillOval(x, G3.vy(y, 10f), 3.4f, 3.4f * Proj.K);
                }
                break;
            }
            case Theme.BARRIER_LOGS: {
                int c = walk(w, p0, p1, 34f);
                for (int e = 0; e < c; e++) {
                    float x = E[e * 5], y = E[e * 5 + 1], dx = E[e * 5 + 2], dy = E[e * 5 + 3];
                    int k = (int) E[e * 5 + 4];
                    float h = Noise.hash(k, 3);
                    float r = 6.2f + h * 0.8f, hl = 16.5f;
                    int col = M.mix(0xFF7A5634, 0xFF8E6A44, Noise.hash(k, 11));
                    tube(g, x - dx * hl, y - dy * hl, x + dx * hl, y + dy * hl, r, r, col, 0xFFC9A26E, true);
                    // bark lines
                    g.setColor(0x553A2614);
                    g.setStrokeWidth(1f);
                    g.line(x - dx * hl * 0.8f, G3.vy(y - dy * hl * 0.8f, r * 1.55f), x + dx * hl * 0.6f,
                            G3.vy(y + dy * hl * 0.6f, r * 1.6f));
                    // a stake at every joint, on the road side
                    if ((k & 1) == 0) {
                        float sx = x - dx * 17f, sy = y - dy * 17f;
                        G3.cylinder(g, sx, sy, 0, 2.3f, 15f, 0xFF6B4A30, 0xFF9C7A52);
                    }
                }
                break;
            }
            case Theme.BARRIER_TUBE: {
                // corrugated drain pipe
                int col = 0xFFF2A51A;
                for (int i = order0(w, p0, p1); i != order1(w, p0, p1); i += orderStep(w, p0, p1)) {
                    float x1 = w.pts[i * 2], y1 = w.pts[i * 2 + 1], x2 = w.pts[i * 2 + 2], y2 = w.pts[i * 2 + 3];
                    float l = Math.max(1e-3f, M.len(x2 - x1, y2 - y1));
                    float ex = (x2 - x1) / l * 2.5f, ey = (y2 - y1) / l * 2.5f;
                    tube(g, x1 - ex, y1 - ey, x2 + ex, y2 + ey, 5.8f, 5.8f, col, col, false);
                }
                int c = walk(w, p0, p1, 4.5f);
                g.setStrokeWidth(1.1f);
                g.setColor(0x66A0600A);
                for (int e = 0; e < c; e++) {
                    float x = E[e * 5], y = E[e * 5 + 1], dx = E[e * 5 + 2], dy = E[e * 5 + 3];
                    float nx = -dy * 5.6f, ny = dx * 5.6f;
                    g.line(x + nx, G3.vy(y + ny, 5.8f), x, G3.vy(y, 11.5f));
                    g.line(x - nx, G3.vy(y - ny, 5.8f), x, G3.vy(y, 11.5f));
                }
                break;
            }
            case Theme.BARRIER_BRICK:
                strip(g, w, p0, p1, 6f, 6f, 12f, 0xFFB0533C, 0xFFC4664C);
                mortar(g, w, p0, p1, 6f, 12f, 0x88E8D8C0);
                break;
            case Theme.BARRIER_JERSEY:
                strip(g, w, p0, p1, 7f, 3.5f, 15f, 0xFFBDBAB2, 0xFFD6D3CB);
                joints(g, w, p0, p1, 7f, 3.5f, 15f, 30f, 0x66000000);
                break;
            case Theme.BARRIER_PLANKS: {
                strip(g, w, p0, p1, 2.2f, 2.2f, 14f, 0xFF8D6E4A, 0xFFA8865E);
                joints(g, w, p0, p1, 2.2f, 2.2f, 14f, 6f, 0x443A2614);
                int c = walk(w, p0, p1, 32f);
                for (int e = 0; e < c; e++) {
                    float x = E[e * 5], y = E[e * 5 + 1];
                    float a = (float) Math.atan2(E[e * 5 + 3], E[e * 5 + 2]);
                    G3.boxRot(g, x, y, 0, a, 2.6f, 3.4f, 17f, 0xFF6B4A30);
                }
                break;
            }
            case Theme.BARRIER_HEDGE: {
                strip(g, w, p0, p1, 8f, 7f, 10f, 0xFF2E5A1E, 0xFF3D6E28);
                int c = walk(w, p0, p1, 8f);
                for (int e = 0; e < c; e++) {
                    float x = E[e * 5], y = E[e * 5 + 1];
                    int k = (int) E[e * 5 + 4];
                    float h = Noise.hash(k, 17);
                    int col = M.mix(0xFF3E7A2A, 0xFF5A9234, h);
                    G3.ellipsoid(g, x, y, 9f + h * 2f, 7f, 7.5f, 5.5f, col);
                }
                break;
            }
            case Theme.BARRIER_IRON:
                strip(g, w, p0, p1, 4f, 4f, 7f, 0xFF55524D, 0xFF6A665F);
                iron(g, w, p0, p1);
                break;
            case Theme.BARRIER_CURB:
                strip(g, w, p0, p1, 5f, 3.8f, 8f, 0xFFE4E0D6, 0xFFF4F1EA);
                break;
            default: { // garden edging: round wooden palisade
                int c = walk(w, p0, p1, 6.4f);
                for (int e = 0; e < c; e++) {
                    float x = E[e * 5], y = E[e * 5 + 1];
                    int k = (int) E[e * 5 + 4];
                    float hh = 9 + (k % 3) * 1.4f;
                    G3.cylinder(g, x, y, 0, 3.1f, hh, 0xFF9C6B3C, 0xFFC9A26E);
                }
                break;
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    /** Darkened ground along the foot of the wall and its soft shadow towards the sun's far side. */
    private static void shadow(Gfx g, Track.Wall w, int p0, int p1, float h, float half) {
        int m = 0;
        for (int i = p0; i <= p1 && m < 40; i++, m++) {
            S[m * 2] = w.pts[i * 2];
            S[m * 2 + 1] = G3.vy(w.pts[i * 2 + 1], 0);
        }
        g.setColor(0x1A000000);
        g.setStrokeWidth(half * 2 + 8f);
        g.strokePoly(S, m, false);
        for (int pass = 0; pass < 2; pass++) {
            float f = pass == 0 ? 0.8f : 0.45f;
            float ox = Proj.SX * h * f, oy = Proj.SY * h * f;
            m = 0;
            for (int i = p0; i <= p1 && m < 40; i++, m++) {
                S[m * 2] = w.pts[i * 2] + ox;
                S[m * 2 + 1] = G3.vy(w.pts[i * 2 + 1] + oy, 0);
            }
            for (int i = p1; i >= p0 && m < 80; i--, m++) {
                S[m * 2] = w.pts[i * 2];
                S[m * 2 + 1] = G3.vy(w.pts[i * 2 + 1], 0);
            }
            g.setColor(pass == 0 ? 0x1C000000 : 0x22000000);
            g.fillPoly(S, m);
        }
    }

    /**
     * Element positions every step units of arc length between points p0 and p1, ordered from back to
     * front. Returns the count; the elements are in E (x, y, dir x, dir y, index).
     */
    private static int walk(Track.Wall w, int p0, int p1, float step) {
        float a0 = w.arc[p0], a1 = w.arc[p1];
        int k0 = (int) Math.ceil(a0 / step - 1e-4f), k1 = (int) Math.ceil(a1 / step - 1e-4f) - 1;
        int cnt = 0, seg = p0;
        for (int k = k0; k <= k1 && cnt < 160; k++) {
            float a = k * step;
            while (seg < p1 - 1 && w.arc[seg + 1] < a) seg++;
            float sl = w.arc[seg + 1] - w.arc[seg];
            float u = sl > 1e-4f ? (a - w.arc[seg]) / sl : 0;
            float x1 = w.pts[seg * 2], y1 = w.pts[seg * 2 + 1], x2 = w.pts[seg * 2 + 2], y2 = w.pts[seg * 2 + 3];
            float l = Math.max(1e-4f, M.len(x2 - x1, y2 - y1));
            E[cnt * 5] = x1 + (x2 - x1) * u;
            E[cnt * 5 + 1] = y1 + (y2 - y1) * u;
            E[cnt * 5 + 2] = (x2 - x1) / l;
            E[cnt * 5 + 3] = (y2 - y1) / l;
            E[cnt * 5 + 4] = k;
            cnt++;
        }
        if (cnt > 1 && E[1] > E[(cnt - 1) * 5 + 1]) {
            for (int i = 0, j = cnt - 1; i < j; i++, j--) {
                for (int q = 0; q < 5; q++) {
                    float t = E[i * 5 + q];
                    E[i * 5 + q] = E[j * 5 + q];
                    E[j * 5 + q] = t;
                }
            }
        }
        return cnt;
    }

    /** Segment order from back to front: first index, end (exclusive) and step. */
    private static boolean backwards(Track.Wall w, int p0, int p1) {
        return w.pts[p0 * 2 + 1] > w.pts[p1 * 2 + 1];
    }

    private static int order0(Track.Wall w, int p0, int p1) {
        return backwards(w, p0, p1) ? p1 - 1 : p0;
    }

    private static int order1(Track.Wall w, int p0, int p1) {
        return backwards(w, p0, p1) ? p0 - 1 : p1;
    }

    private static int orderStep(Track.Wall w, int p0, int p1) {
        return backwards(w, p0, p1) ? -1 : 1;
    }

    /**
     * A continuous wall along the polyline with a sloped visible side (bottom half width hb, top half
     * width ht), height h, side color and top color.
     */
    private static void strip(Gfx g, Track.Wall w, int p0, int p1, float hb, float ht, float h, int side, int top) {
        g.setStrokeWidth(0.7f);
        int st = orderStep(w, p0, p1);
        for (int i = order0(w, p0, p1); i != order1(w, p0, p1); i += st) {
            float x1 = w.pts[i * 2], y1 = w.pts[i * 2 + 1], x2 = w.pts[i * 2 + 2], y2 = w.pts[i * 2 + 3];
            float dx = x2 - x1, dy = y2 - y1, l = Math.max(1e-3f, M.len(dx, dy));
            dx /= l;
            dy /= l;
            // stretch a little so the joints close on curves
            x1 -= dx * ht * 0.6f;
            y1 -= dy * ht * 0.6f;
            x2 += dx * ht * 0.6f;
            y2 += dy * ht * 0.6f;
            float nx = -dy, ny = dx;
            float s = ny >= 0 ? 1 : -1;
            // the side facing the camera
            P[0] = x1 + nx * hb * s;
            P[1] = G3.vy(y1 + ny * hb * s, 0);
            P[2] = x2 + nx * hb * s;
            P[3] = G3.vy(y2 + ny * hb * s, 0);
            P[4] = x2 + nx * ht * s;
            P[5] = G3.vy(y2 + ny * ht * s, h);
            P[6] = x1 + nx * ht * s;
            P[7] = G3.vy(y1 + ny * ht * s, h);
            float lean = (hb - ht) / h;
            g.setColor(Proj.lit(side, Proj.shade(nx * s, ny * s, lean) * 0.95f));
            g.fillStrokePoly(P, 4);
            P[0] = x1 - nx * ht;
            P[1] = G3.vy(y1 - ny * ht, h);
            P[2] = x2 - nx * ht;
            P[3] = G3.vy(y2 - ny * ht, h);
            P[4] = x2 + nx * ht;
            P[5] = G3.vy(y2 + ny * ht, h);
            P[6] = x1 + nx * ht;
            P[7] = G3.vy(y1 + ny * ht, h);
            g.setColor(Proj.lit(top, Proj.shade(0, 0, 1)));
            g.fillStrokePoly(P, 4);
        }
    }

    /** Lines across the visible side of a strip every step units (joints of blocks, boards). */
    private static void joints(Gfx g, Track.Wall w, int p0, int p1, float hb, float ht, float h, float step, int col) {
        int c = walk(w, p0, p1, step);
        g.setColor(col);
        g.setStrokeWidth(1f);
        for (int e = 0; e < c; e++) {
            float x = E[e * 5], y = E[e * 5 + 1], dx = E[e * 5 + 2], dy = E[e * 5 + 3];
            float nx = -dy, ny = dx;
            float s = ny >= 0 ? 1 : -1;
            g.line(x + nx * hb * s, G3.vy(y + ny * hb * s, 0), x + nx * ht * s, G3.vy(y + ny * ht * s, h));
            g.line(x + nx * ht * s, G3.vy(y + ny * ht * s, h), x - nx * ht * s, G3.vy(y - ny * ht * s, h));
        }
    }

    /** Brick pattern on a straight-sided strip. */
    private static void mortar(Gfx g, Track.Wall w, int p0, int p1, float hw, float h, int col) {
        g.setColor(col);
        g.setStrokeWidth(0.9f);
        for (int i = p0; i < p1; i++) {
            float x1 = w.pts[i * 2], y1 = w.pts[i * 2 + 1], x2 = w.pts[i * 2 + 2], y2 = w.pts[i * 2 + 3];
            float dx = x2 - x1, dy = y2 - y1, l = Math.max(1e-3f, M.len(dx, dy));
            float nx = -dy / l, ny = dx / l;
            float s = ny >= 0 ? 1 : -1;
            float fx = nx * hw * s, fy = ny * hw * s;
            g.line(x1 + fx, G3.vy(y1 + fy, h * 0.5f), x2 + fx, G3.vy(y2 + fy, h * 0.5f));
        }
        int c = walk(w, p0, p1, 5f);
        for (int e = 0; e < c; e++) {
            float x = E[e * 5], y = E[e * 5 + 1], dx = E[e * 5 + 2], dy = E[e * 5 + 3];
            int k = (int) E[e * 5 + 4];
            float nx = -dy, ny = dx;
            float s = ny >= 0 ? 1 : -1;
            float fx = x + nx * hw * s, fy = y + ny * hw * s;
            if ((k & 1) == 0) g.line(fx, G3.vy(fy, 0), fx, G3.vy(fy, h * 0.5f));
            else g.line(fx, G3.vy(fy, h * 0.5f), fx, G3.vy(fy, h));
            if (k % 2 == 0) g.line(x + nx * hw, G3.vy(y + ny * hw, h), x - nx * hw, G3.vy(y - ny * hw, h));
        }
    }

    /** Iron railings on the low stone base. */
    private static void iron(Gfx g, Track.Wall w, int p0, int p1) {
        int c = walk(w, p0, p1, 6f);
        g.setColor(0xFF1C1C1F);
        g.setStrokeWidth(1.6f);
        for (int e = 0; e < c; e++) {
            float x = E[e * 5], y = E[e * 5 + 1];
            int k = (int) E[e * 5 + 4];
            float top = k % 5 == 0 ? 36f : 31f;
            g.line(x, G3.vy(y, 7), x, G3.vy(y, top));
            P[0] = x - 1.8f;
            P[1] = G3.vy(y, top);
            P[2] = x + 1.8f;
            P[3] = G3.vy(y, top);
            P[4] = x;
            P[5] = G3.vy(y, top + 4);
            g.fillPoly(P, 3);
        }
        for (int i = p0; i < p1; i++) {
            float x1 = w.pts[i * 2], y1 = w.pts[i * 2 + 1], x2 = w.pts[i * 2 + 2], y2 = w.pts[i * 2 + 3];
            g.line(x1, G3.vy(y1, 13), x2, G3.vy(y2, 13));
            g.line(x1, G3.vy(y1, 28), x2, G3.vy(y2, 28));
        }
    }

    /**
     * A horizontal tube (log, pipe) from (x1, y1) to (x2, y2) with radius r, its axis at height zc;
     * cap draws the end facing the camera.
     */
    static void tube(Gfx g, float x1, float y1, float x2, float y2, float zc, float r, int col, int capCol, boolean cap) {
        float dx = x2 - x1, dy = y2 - y1, l = Math.max(1e-3f, M.len(dx, dy));
        float ux = dx / l, uy = dy / l;
        // view-space axis and its perpendicular
        float ax = ux, ay = uy * Proj.K, al = Math.max(1e-4f, M.len(ax, ay));
        ax /= al;
        ay /= al;
        float px = -ay, py = ax;
        if (py > 0) {
            px = -px;
            py = -py; // p points up on screen
        }
        float nx = -uy, ny = ux;
        float A = px * nx + py * Proj.K * ny, B = -py * Proj.H;
        float hw = r * M.sqrt(A * A + B * B);
        float c1x = x1, c1y = G3.vy(y1, zc), c2x = x2, c2y = G3.vy(y2, zc);
        P[0] = c1x + px * hw;
        P[1] = c1y + py * hw;
        P[2] = c2x + px * hw;
        P[3] = c2y + py * hw;
        P[4] = c2x - px * hw;
        P[5] = c2y - py * hw;
        P[6] = c1x - px * hw;
        P[7] = c1y - py * hw;
        float mx = (c1x + c2x) / 2, my = (c1y + c2y) / 2;
        g.linearGradient(mx + px * hw, my + py * hw, Proj.lit(col, 1.12f), mx - px * hw, my - py * hw, Proj.lit(col, 0.5f));
        g.fillPoly(P, 4);
        if (cap) {
            // the end facing the camera: the one further south
            float ex = uy >= 0 ? x2 : x1, ey = uy >= 0 ? y2 : y1;
            float bx = -uy * r, by = ux * r * Proj.K, cz = -r * Proj.H;
            float cx = ex, cy = G3.vy(ey, zc);
            for (int k = 0; k < 12; k++) {
                float t = k * M.TAU / 12;
                P[k * 2] = cx + bx * M.cos(t);
                P[k * 2 + 1] = cy + by * M.cos(t) + cz * M.sin(t);
            }
            g.setColor(capCol);
            g.fillPoly(P, 12);
            g.setColor(Proj.lit(capCol, 0.75f));
            for (int k = 0; k < 12; k++) {
                float t = k * M.TAU / 12;
                P[k * 2] = cx + bx * 0.5f * M.cos(t);
                P[k * 2 + 1] = cy + by * 0.5f * M.cos(t) + cz * 0.5f * M.sin(t);
            }
            g.fillPoly(P, 12);
        }
        g.setColor(0xFF000000);
    }
}
