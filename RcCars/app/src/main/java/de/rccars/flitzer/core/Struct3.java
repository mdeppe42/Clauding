package de.rccars.flitzer.core;

import de.rccars.flitzer.core.gl.GlGfx;
import de.rccars.flitzer.core.gl.GlMesh;
import de.rccars.flitzer.core.gl.GlProgram;

/**
 * The built parts of a track as real 3D models: the walls along the roads in all their styles,
 * bridges with decks, pillars and railings, jump ramps, kicker ramps, the wall around the world and
 * the tunnels. Everything static is collected in a grid of chunks (drawn when in sight); each
 * tunnel is its own model so it can fade while the camera's car drives through.
 */
public final class Struct3 {
    private static final float CELL = 400f;
    private final Track t;
    private final int theme;
    private final float gx0, gy0;
    private final int gcols, grows;
    private final Mesh3[] builders;
    public GlMesh[] cells;
    public float[] bounds;
    /** One model per tunnel and its bounds. */
    public GlMesh[] roofs;
    public float[] roofBounds;
    /** Start lights in five states: 0..3 red lamps lit, 4 all green. */
    public GlMesh[] lamps;
    /** World position of each of the three lamps (x, y, z), on the camera side of the beam. */
    public final float[] lampPos = new float[9];
    static final float GANTRY_Z = 74f;
    private final float[] P = new float[4];

    public Struct3(Track t) {
        this.t = t;
        this.theme = t.def.theme;
        gx0 = -480;
        gy0 = -480;
        gcols = (int) Math.ceil((t.worldW + 960) / CELL);
        grows = (int) Math.ceil((t.worldH + 960) / CELL);
        builders = new Mesh3[gcols * grows];
        build();
    }

    private Mesh3 at(float x, float y) {
        int c = M.clamp((int) ((x - gx0) / CELL), 0, gcols - 1), r = M.clamp((int) ((y - gy0) / CELL), 0, grows - 1);
        int i = r * gcols + c;
        if (builders[i] == null) builders[i] = new Mesh3();
        return builders[i];
    }

    static int ao(int col, float a) {
        return (M.clamp(Math.round(a * 255), 0, 255) << 24) | (col & 0xFFFFFF);
    }

    private void build() {
        Theme th = Theme.of(theme);
        for (int i = 0; i < t.barriers.size(); i++) wall(t.barriers.get(i));
        for (int k = 0; k < t.bridgeRanges.size(); k++) {
            int[] br = t.bridgeRanges.get(k);
            bridge(br[0], br[1]);
        }
        for (int i = 0; i < t.ramps.length; i++) if (t.ramps[i].type == TrackDef.RAMP_KICKER) kicker(t.ramps[i]);
        border(th);
        gantry();
        for (int i = 0; i < t.obstacles.size(); i++) {
            Obstacle o = t.obstacles.get(i);
            if (!o.dynamic() && Obj3.has(o)) Obj3.build(at(o.x, o.y), o, o.x, o.y);
        }
        beams();
        roofs = new GlMesh[t.tunnelRanges.size()];
        roofBounds = new float[roofs.length * 6];
        for (int k = 0; k < roofs.length; k++) {
            int[] tr = t.tunnelRanges.get(k);
            Mesh3 mb = new Mesh3();
            tunnel(mb, tr[0], tr[1], tr[2]);
            roofs[k] = mb.build();
            putBounds(roofBounds, k, mb);
        }
        cells = new GlMesh[builders.length];
        bounds = new float[builders.length * 6];
        for (int i = 0; i < builders.length; i++) {
            if (builders[i] == null) continue;
            cells[i] = builders[i].build();
            putBounds(bounds, i, builders[i]);
            builders[i] = null;
        }
    }

    private static void putBounds(float[] b, int i, Mesh3 m) {
        b[i * 6] = m.minX;
        b[i * 6 + 1] = m.minY;
        b[i * 6 + 2] = m.minZ;
        b[i * 6 + 3] = m.maxX;
        b[i * 6 + 4] = m.maxY;
        b[i * 6 + 5] = m.maxZ;
    }

    // ------------------------------------------------------------------ walls

    /** Elements of a wall at a fixed spacing: x, y, dir x, dir y, index (from the whole wall's arc length). */
    private float[] walk(Track.Wall w, float step) {
        int np = w.pts.length / 2;
        float total = w.arc[np - 1];
        int n = Math.max(0, (int) Math.ceil(total / step - 1e-4f));
        float[] e = new float[n * 5];
        int seg = 0;
        for (int k = 0; k < n; k++) {
            float a = k * step;
            while (seg < np - 2 && w.arc[seg + 1] < a) seg++;
            float sl = w.arc[seg + 1] - w.arc[seg];
            float u = sl > 1e-4f ? (a - w.arc[seg]) / sl : 0;
            float x1 = w.pts[seg * 2], y1 = w.pts[seg * 2 + 1], x2 = w.pts[seg * 2 + 2], y2 = w.pts[seg * 2 + 3];
            float l = Math.max(1e-4f, M.len(x2 - x1, y2 - y1));
            e[k * 5] = x1 + (x2 - x1) * u;
            e[k * 5 + 1] = y1 + (y2 - y1) * u;
            e[k * 5 + 2] = (x2 - x1) / l;
            e[k * 5 + 3] = (y2 - y1) / l;
            e[k * 5 + 4] = k;
        }
        return e;
    }

    /**
     * A continuous wall: cross-section with bottom half width hb, top half width ht and height h,
     * swept along the polyline in pieces (one per chunk), sides and top in their own colors.
     */
    private void strip(Track.Wall w, float hb, float ht, float h, float z0, int side, int top, int kind, float gloss) {
        float[] p = w.pts;
        int np = p.length / 2;
        if (np < 2) return;
        float[] rx = new float[np], ry = new float[np], sc = new float[np];
        for (int i = 0; i < np; i++) {
            int a = Math.max(0, i - 1), b = Math.min(np - 1, i + 1);
            float tx = p[b * 2] - p[a * 2], ty = p[b * 2 + 1] - p[a * 2 + 1];
            float tl = Math.max(1e-4f, M.len(tx, ty));
            rx[i] = -ty / tl;
            ry[i] = tx / tl;
            sc[i] = 1f;
            if (i > 0 && i < np - 1) {
                float ax = p[i * 2] - p[a * 2], ay = p[i * 2 + 1] - p[a * 2 + 1];
                float al = Math.max(1e-4f, M.len(ax, ay));
                sc[i] = 1f / Math.max(0.5f, (-ay / al) * rx[i] + (ax / al) * ry[i]);
            }
        }
        // closed loops: the ends meet
        boolean closed = M.len(p[0] - p[np * 2 - 2], p[1] - p[np * 2 - 1]) < 0.5f;
        float[] prof = {hb, z0, ht, z0 + h, -ht, z0 + h, -hb, z0};
        for (int s0 = 0; s0 < np - 1; s0 += 12) {
            int s1 = Math.min(np - 1, s0 + 12);
            int mid = (s0 + s1) / 2;
            Mesh3 mb = at(p[mid * 2], p[mid * 2 + 1]);
            for (int f = 0; f < 3; f++) {
                float l0 = prof[f * 2], h0 = prof[f * 2 + 1], l1 = prof[f * 2 + 2], h1 = prof[f * 2 + 3];
                float el = l1 - l0, eh = h1 - h0, nn = Math.max(1e-4f, M.len(el, eh));
                float nl = eh / nn, nh = -el / nn;
                mb.paint(ao(f == 1 ? top : side, 1f), kind, gloss);
                int base = mb.vertexCount();
                for (int i = s0; i <= s1; i++) {
                    float x = p[i * 2], y = p[i * 2 + 1], k = sc[i];
                    float vx = rx[i], vy = ry[i];
                    if (closed && (i == 0 || i == np - 1)) {
                        // average the two ends' directions
                        float ax = rx[0] + rx[np - 1], ay = ry[0] + ry[np - 1];
                        float al = Math.max(1e-4f, M.len(ax, ay));
                        vx = ax / al;
                        vy = ay / al;
                    }
                    float aoB = f == 1 ? 1f : 0.62f;
                    mb.vertexC(x + vx * l0 * k, y + vy * l0 * k, h0, vx * nl, vy * nl, nh, ao(f == 1 ? top : side, h0 <= z0 + 0.01f ? aoB : 1f));
                    mb.vertexC(x + vx * l1 * k, y + vy * l1 * k, h1, vx * nl, vy * nl, nh, ao(f == 1 ? top : side, h1 <= z0 + 0.01f ? aoB : 1f));
                }
                for (int i = 0; i < s1 - s0; i++) {
                    int a = base + i * 2;
                    mb.quadOut(a, a + 1, a + 3, a + 2);
                }
            }
        }
    }

    private void wall(Track.Wall w) {
        switch (w.style) {
            case Theme.BARRIER_STONES: {
                float[] e = walk(w, 10f);
                for (int k = 0; k < e.length / 5; k++) {
                    float x = e[k * 5], y = e[k * 5 + 1];
                    int id = (int) e[k * 5 + 4];
                    float h = Noise.hash(id, 31);
                    float r = 5.6f + h * 2.6f;
                    int col = M.mix(0xFF8D8A84, 0xFF6F665C, Noise.hash(id, 7));
                    Mesh3 mb = at(x, y);
                    mb.paint(col, Mesh3.MATTE, 0.08f);
                    mb.push();
                    mb.translate(x + (h - 0.5f) * 2f, y, 0);
                    mb.rotZ(Noise.hash(id, 19) * M.TAU);
                    mb.ellipsoid(0, 0, r * 0.45f, r, r * 0.9f, r * 0.75f, 8, 5, -0.55f);
                    mb.pop();
                }
                break;
            }
            case Theme.BARRIER_HAY: {
                float[] e = walk(w, 25f);
                for (int k = 0; k < e.length / 5; k++) {
                    float x = e[k * 5], y = e[k * 5 + 1];
                    int id = (int) e[k * 5 + 4];
                    float h = Noise.hash(id, 5);
                    float a = (float) Math.atan2(e[k * 5 + 3], e[k * 5 + 2]) + (h - 0.5f) * 0.12f;
                    int col = M.mix(0xFFD8B65A, 0xFFC9A24C, Noise.hash(id, 9));
                    float hh = 15f + h * 1.5f;
                    Mesh3 mb = at(x, y);
                    mb.push();
                    mb.translate(x, y, 0);
                    mb.rotZ(a);
                    mb.paint(col, Mesh3.MATTE, 0.05f);
                    bevelBox(mb, -11.6f, -8.6f, 0, 11.6f, 8.6f, hh, 1.8f);
                    mb.paint(0xFF6E4E22, Mesh3.MATTE, 0.05f);
                    for (int s = -1; s <= 1; s += 2) {
                        mb.box(s * 5f - 0.6f, -8.75f, -0.1f, s * 5f + 0.6f, 8.75f, hh + 0.15f, false);
                    }
                    mb.pop();
                }
                break;
            }
            case Theme.BARRIER_BARRICADE: {
                float[] e = walk(w, 17f);
                for (int k = 0; k < e.length / 5; k++) {
                    float x = e[k * 5], y = e[k * 5 + 1];
                    int id = (int) e[k * 5 + 4];
                    float a = (float) Math.atan2(e[k * 5 + 3], e[k * 5 + 2]);
                    Mesh3 mb = at(x, y);
                    mb.push();
                    mb.translate(x, y, 0);
                    mb.rotZ(a);
                    mb.paint((id & 1) == 0 ? 0xFFE53935 : 0xFFF2F2F0, Mesh3.GLOSSY, 0.45f);
                    bevelBox(mb, -8f, -5.5f, 0, 8f, 5.5f, 15f, 1.6f);
                    mb.pop();
                }
                break;
            }
            case Theme.BARRIER_TIRES: {
                float[] e = walk(w, 14.5f);
                for (int k = 0; k < e.length / 5; k++) {
                    float x = e[k * 5], y = e[k * 5 + 1];
                    int id = (int) e[k * 5 + 4];
                    boolean paint = id % 4 == 0;
                    Mesh3 mb = at(x, y);
                    tire(mb, x, y, 0, 0xFF2A2A2A, false);
                    tire(mb, x, y, 5f, paint ? 0xFFE8E8E4 : 0xFF2C2C2C, true);
                }
                break;
            }
            case Theme.BARRIER_LOGS: {
                float[] e = walk(w, 34f);
                for (int k = 0; k < e.length / 5; k++) {
                    float x = e[k * 5], y = e[k * 5 + 1], dx = e[k * 5 + 2], dy = e[k * 5 + 3];
                    int id = (int) e[k * 5 + 4];
                    float h = Noise.hash(id, 3);
                    float r = 6.2f + h * 0.8f, hl = 16.5f;
                    int col = M.mix(0xFF7A5634, 0xFF8E6A44, Noise.hash(id, 11));
                    Mesh3 mb = at(x, y);
                    mb.paint(col, Mesh3.MATTE, 0.06f);
                    mb.tube(x - dx * hl, y - dy * hl, r, x + dx * hl, y + dy * hl, r, r, r * 0.97f, 10, false);
                    // cut ends, lighter with rings
                    mb.paint(0xFFC9A26E, Mesh3.MATTE, 0.05f);
                    for (int s = -1; s <= 1; s += 2) {
                        mb.push();
                        float ex = x + dx * hl * s, ey = y + dy * hl * s;
                        mb.basis(ex, ey, r, -dy, dx, 0, 0, 0, 1, dx * s, dy * s, 0);
                        mb.disc(0, 0, 0, r * (s > 0 ? 0.97f : 1f), 10, true);
                        mb.pop();
                    }
                    if ((id & 1) == 0) {
                        float sx = x - dx * 17f, sy = y - dy * 17f;
                        mb.paint(0xFF6B4A30, Mesh3.MATTE, 0.05f);
                        mb.frustum(sx, sy, 0, 2.3f, 2.1f, 15f, 6, true, false);
                    }
                }
                break;
            }
            case Theme.BARRIER_TUBE: {
                float[] p = w.pts;
                int np = p.length / 2;
                for (int i = 0; i < np - 1; i++) {
                    float x1 = p[i * 2], y1 = p[i * 2 + 1], x2 = p[i * 2 + 2], y2 = p[i * 2 + 3];
                    float l = Math.max(1e-3f, M.len(x2 - x1, y2 - y1));
                    float ex = (x2 - x1) / l * 0.8f, ey = (y2 - y1) / l * 0.8f;
                    Mesh3 mb = at((x1 + x2) / 2, (y1 + y2) / 2);
                    mb.paint(0xFFF2A51A, Mesh3.GLOSSY, 0.5f);
                    mb.tube(x1 - ex, y1 - ey, 5.8f, x2 + ex, y2 + ey, 5.8f, 5.8f, 5.8f, 10, false);
                }
                float[] e = walk(w, 4.5f);
                for (int k = 0; k < e.length / 5; k++) {
                    float x = e[k * 5], y = e[k * 5 + 1], dx = e[k * 5 + 2], dy = e[k * 5 + 3];
                    Mesh3 mb = at(x, y);
                    mb.paint(0xFFD88A0E, Mesh3.GLOSSY, 0.4f);
                    mb.tube(x - dx * 0.8f, y - dy * 0.8f, 5.8f, x + dx * 0.8f, y + dy * 0.8f, 5.8f, 6.3f, 6.3f, 10, true);
                }
                break;
            }
            case Theme.BARRIER_BRICK: {
                strip(w, 6f, 6f, 12f, 0f, 0xFFB0533C, 0xFFC4664C, Mesh3.MATTE, 0.06f);
                // a coping of lighter stone on top
                strip(w, 6.8f, 6.8f, 1.6f, 12f, 0xFFD9CBB4, 0xFFE6DAC4, Mesh3.MATTE, 0.08f);
                break;
            }
            case Theme.BARRIER_JERSEY: {
                strip(w, 7f, 6f, 3f, 0f, 0xFFBDBAB2, 0xFFD6D3CB, Mesh3.MATTE, 0.1f);
                strip(w, 6f, 3.5f, 12f, 3f, 0xFFC4C1B9, 0xFFD6D3CB, Mesh3.MATTE, 0.1f);
                float[] e = walk(w, 30f);
                for (int k = 0; k < e.length / 5; k++) {
                    float x = e[k * 5], y = e[k * 5 + 1], dx = e[k * 5 + 2], dy = e[k * 5 + 3];
                    Mesh3 mb = at(x, y);
                    mb.push();
                    mb.basis(x, y, 0, dx, dy, 0, -dy, dx, 0, 0, 0, 1);
                    mb.paint(0xFF8E8B84, Mesh3.MATTE, 0.05f);
                    mb.box(-0.5f, -7.1f, 0, 0.5f, 7.1f, 3.05f, false);
                    mb.box(-0.5f, -6.1f, 3f, 0.5f, 6.1f, 4f, false);
                    mb.pop();
                }
                break;
            }
            case Theme.BARRIER_PLANKS: {
                strip(w, 2.2f, 2.2f, 14f, 0f, 0xFF8D6E4A, 0xFFA8865E, Mesh3.MATTE, 0.06f);
                float[] e = walk(w, 32f);
                for (int k = 0; k < e.length / 5; k++) {
                    float x = e[k * 5], y = e[k * 5 + 1];
                    float a = (float) Math.atan2(e[k * 5 + 3], e[k * 5 + 2]);
                    Mesh3 mb = at(x, y);
                    mb.push();
                    mb.translate(x, y, 0);
                    mb.rotZ(a);
                    mb.paint(0xFF6B4A30, Mesh3.MATTE, 0.05f);
                    mb.box(-2.6f, -3.4f, 0, 2.6f, 3.4f, 17f, false);
                    mb.pop();
                }
                break;
            }
            case Theme.BARRIER_HEDGE: {
                strip(w, 8f, 7f, 10f, 0f, 0xFF2E5A1E, 0xFF3D6E28, Mesh3.FOLIAGE, 0.05f);
                float[] e = walk(w, 8f);
                for (int k = 0; k < e.length / 5; k++) {
                    float x = e[k * 5], y = e[k * 5 + 1];
                    int id = (int) e[k * 5 + 4];
                    float h = Noise.hash(id, 17);
                    Mesh3 mb = at(x, y);
                    mb.paint(M.mix(0xFF3E7A2A, 0xFF5A9234, h), Mesh3.FOLIAGE, 0.05f);
                    mb.sway(0.01f);
                    mb.ellipsoid(x, y, 9f + h * 2f, 7f, 7.5f, 5.5f, 8, 4, -0.2f);
                    mb.sway(0f);
                }
                break;
            }
            case Theme.BARRIER_IRON: {
                strip(w, 4f, 4f, 7f, 0f, 0xFF55524D, 0xFF6A665F, Mesh3.MATTE, 0.08f);
                float[] e = walk(w, 6f);
                for (int k = 0; k < e.length / 5; k++) {
                    float x = e[k * 5], y = e[k * 5 + 1];
                    int id = (int) e[k * 5 + 4];
                    float top = id % 5 == 0 ? 36f : 31f;
                    Mesh3 mb = at(x, y);
                    mb.paint(0xFF1C1C1F, Mesh3.METAL, 0.5f);
                    mb.box(x - 0.8f, y - 0.8f, 7f, x + 0.8f, y + 0.8f, top, false);
                    mb.frustum(x, y, top, 1.6f, 0f, 4f, 4, false, true);
                }
                float[] p = w.pts;
                for (int i = 0; i < p.length / 2 - 1; i++) {
                    float x1 = p[i * 2], y1 = p[i * 2 + 1], x2 = p[i * 2 + 2], y2 = p[i * 2 + 3];
                    Mesh3 mb = at((x1 + x2) / 2, (y1 + y2) / 2);
                    mb.paint(0xFF1C1C1F, Mesh3.METAL, 0.5f);
                    for (int r = 0; r < 2; r++) {
                        float z = r == 0 ? 13f : 28f;
                        mb.tube(x1, y1, z, x2, y2, z, 0.8f, 0.8f, 4, false);
                    }
                }
                break;
            }
            case Theme.BARRIER_CURB:
                strip(w, 5f, 3.8f, 8f, 0f, 0xFFE4E0D6, 0xFFF4F1EA, Mesh3.MATTE, 0.12f);
                break;
            default: { // garden edging: round wooden palisade
                float[] e = walk(w, 6.4f);
                for (int k = 0; k < e.length / 5; k++) {
                    float x = e[k * 5], y = e[k * 5 + 1];
                    int id = (int) e[k * 5 + 4];
                    float hh = 9 + (id % 3) * 1.4f;
                    Mesh3 mb = at(x, y);
                    mb.paint(0xFF9C6B3C, Mesh3.MATTE, 0.06f);
                    mb.frustum(x, y, 0, 3.1f, 3.1f, hh, 8, false, false);
                    mb.paint(0xFFC9A26E, Mesh3.MATTE, 0.05f);
                    mb.frustum(x, y, hh, 3.1f, 1.2f, 1.6f, 8, true, false);
                }
                break;
            }
        }
    }

    /** A box with its upper edges rounded off by a bevel of size b. */
    static void bevelBox(Mesh3 mb, float x0, float y0, float z0, float x1, float y1, float z1, float b) {
        mb.box(x0, y0, z0, x1, y1, z1 - b, false);
        // top part: narrower, joined by slanted faces
        float zt = z1 - b;
        mb.face(x0 + b, y0 + b, z1, x1 - b, y0 + b, z1, x1 - b, y1 - b, z1, x0 + b, y1 - b, z1);
        mb.face(x0, y0, zt, x1, y0, zt, x1 - b, y0 + b, z1, x0 + b, y0 + b, z1);
        mb.face(x1, y1, zt, x0, y1, zt, x0 + b, y1 - b, z1, x1 - b, y1 - b, z1);
        mb.face(x1, y0, zt, x1, y1, zt, x1 - b, y1 - b, z1, x1 - b, y0 + b, z1);
        mb.face(x0, y1, zt, x0, y0, zt, x0 + b, y0 + b, z1, x0 + b, y1 - b, z1);
    }

    static final float[] TIRE = {6.4f, 0f, 7.2f, 0.9f, 7.2f, 4.1f, 6.4f, 5f, 4.6f, 5f, 3.4f, 4.2f};

    static void tire(Mesh3 mb, float x, float y, float z, int col) {
        tire(mb, x, y, z, col, true);
    }

    /** A lying tyre; without top only its outer side (when another one lies on it). */
    static void tire(Mesh3 mb, float x, float y, float z, int col, boolean top) {
        mb.paint(col, Mesh3.MATTE, 0.15f);
        mb.lathe(x, y, z, TIRE, top ? 6 : 4, 10, true);
        if (!top) return;
        mb.paint(0xFF111111, Mesh3.MATTE, 0f);
        mb.disc(x, y, z + 3.2f, 3.5f, 8, true);
    }

    // ------------------------------------------------------------------ bridges and jump ramps

    private float ex(int i, float side) {
        return t.offX(i, side * (t.hwAt(i) + StructurePainter.DECK_EDGE));
    }

    private float ey(int i, float side) {
        return t.offY(i, side * (t.hwAt(i) + StructurePainter.DECK_EDGE));
    }

    private static int sideColor(int theme, int deck) {
        switch (theme) {
            case TrackDef.THEME_ARENA:
            case TrackDef.THEME_SITE:
            case TrackDef.THEME_FARM:
                return 0xFF7A5536;
            default:
                return deck;
        }
    }

    private void bridge(int i0, int count) {
        int col = StructurePainter.deckColor(theme), rail = StructurePainter.railColor(theme);
        float thick = StructurePainter.DECK_THICK;
        for (int k = 0; k < count; k++) {
            int i = t.wrap(i0 + k), j = t.wrap(i0 + k + 1);
            float zi = t.zMain[i], zj = t.zMain[j];
            if (t.gap[i]) continue;
            Mesh3 mb = at((t.px[i] + t.px[j]) / 2, (t.py[i] + t.py[j]) / 2);
            if (t.gap[j]) {
                endFace(mb, i, zi, col, 1);
                continue;
            }
            if (zi < 0.5f && zj < 0.5f) continue;
            boolean earth = t.solid[i];
            // deck surface
            mb.paint(col, Mesh3.MATTE, 0.12f);
            int a = mb.vertex(ex(i, -1), ey(i, -1), zi, 0, 0, 1), b = mb.vertex(ex(j, -1), ey(j, -1), zj, 0, 0, 1);
            int c = mb.vertex(ex(j, 1), ey(j, 1), zj, 0, 0, 1), d = mb.vertex(ex(i, 1), ey(i, 1), zi, 0, 0, 1);
            mb.quadOut(a, b, c, d);
            deckDetail(mb, i, j, zi, zj, col);
            // the sides: a slab, or earth down to the ground on the jump ramps
            int sc = earth ? sideColor(theme, col) : M.mix(col, 0xFF000000, 0.12f);
            for (int s = -1; s <= 1; s += 2) {
                float bi = earth ? 0 : Math.max(0, zi - thick), bj = earth ? 0 : Math.max(0, zj - thick);
                mb.paint(sc, Mesh3.MATTE, 0.06f);
                float nx = -t.ty[i] * s, ny = t.tx[i] * s;
                int p0 = mb.vertexC(ex(i, s), ey(i, s), zi, nx, ny, 0, ao(sc, 1f));
                int p1 = mb.vertexC(ex(j, s), ey(j, s), zj, nx, ny, 0, ao(sc, 1f));
                int p2 = mb.vertexC(ex(j, s), ey(j, s), bj, nx, ny, 0, ao(sc, earth ? 0.6f : 0.85f));
                int p3 = mb.vertexC(ex(i, s), ey(i, s), bi, nx, ny, 0, ao(sc, earth ? 0.6f : 0.85f));
                mb.quadOut(p0, p1, p2, p3);
                if (earth && ((i & 1) == 0)) {
                    // boards across the earth wall
                    mb.paint(M.mix(sc, 0xFF000000, 0.25f), Mesh3.MATTE, 0f);
                    for (float hh = 8; hh < Math.min(zi, zj); hh += 9) {
                        float ox = nx * 0.15f, oy = ny * 0.15f;
                        int q0 = mb.vertex(ex(i, s) + ox, ey(i, s) + oy, hh, nx, ny, 0);
                        int q1 = mb.vertex(ex(j, s) + ox, ey(j, s) + oy, hh, nx, ny, 0);
                        int q2 = mb.vertex(ex(j, s) + ox, ey(j, s) + oy, hh + 0.8f, nx, ny, 0);
                        int q3 = mb.vertex(ex(i, s) + ox, ey(i, s) + oy, hh + 0.8f, nx, ny, 0);
                        mb.quadOut(q0, q1, q2, q3);
                    }
                }
            }
            if (!earth) {
                // underside
                mb.paint(M.mix(col, 0xFF000000, 0.3f), Mesh3.MATTE, 0f);
                float bi = Math.max(0, zi - thick), bj = Math.max(0, zj - thick);
                int u0 = mb.vertex(ex(i, -1), ey(i, -1), bi, 0, 0, -1), u1 = mb.vertex(ex(j, -1), ey(j, -1), bj, 0, 0, -1);
                int u2 = mb.vertex(ex(j, 1), ey(j, 1), bj, 0, 0, -1), u3 = mb.vertex(ex(i, 1), ey(i, 1), bi, 0, 0, -1);
                mb.quadOut(u0, u1, u2, u3);
                // pillars
                if (k % 5 == 2 && bi > 3f) {
                    int pc = M.mix(col, 0xFF000000, 0.2f);
                    mb.paint(pc, Mesh3.MATTE, 0.05f);
                    for (int s = -1; s <= 1; s += 2) {
                        float px = t.offX(i, s * (t.hwAt(i) + 2)), py = t.offY(i, s * (t.hwAt(i) + 2));
                        mb.push();
                        mb.translate(px, py, 0);
                        mb.rotZ((float) Math.atan2(t.ty[i], t.tx[i]));
                        if (theme == TrackDef.THEME_SITE || theme == TrackDef.THEME_CIRCUIT || theme == TrackDef.THEME_GOLF) {
                            mb.box(-3.5f, -3.5f, 0, 3.5f, 3.5f, bi, false);
                        } else {
                            mb.frustum(0, 0, 0, 3.4f, 3.0f, bi, 8, false, false);
                        }
                        mb.pop();
                    }
                    // a cross beam under the deck
                    mb.paint(M.mix(col, 0xFF000000, 0.25f), Mesh3.MATTE, 0.05f);
                    mb.tube(t.offX(i, -t.hwAt(i) - 2), t.offY(i, -t.hwAt(i) - 2), bi - 1.5f, t.offX(i, t.hwAt(i) + 2),
                            t.offY(i, t.hwAt(i) + 2), bi - 1.5f, 1.8f, 1.8f, 6, false);
                }
            }
            // railings
            if (!(zi < 1.5f && zj < 1.5f)) {
                for (int s = -1; s <= 1; s += 2) railing(mb, i, j, s, rail, k == 0);
            }
        }
        // the landing ramp's face over the gap
        for (int k = 1; k <= count; k++) {
            int i = t.wrap(i0 + k);
            if (t.gap[t.wrap(i - 1)] && !t.gap[i]) endFace(at(t.px[i], t.py[i]), i, t.zMain[i], col, -1);
        }
    }

    private void deckDetail(Mesh3 mb, int i, int j, float zi, float zj, int col) {
        float lift = 0.12f;
        if (theme == TrackDef.THEME_SITE) {
            for (int s = -1; s <= 1; s += 2) {
                float w0 = t.hwAt(i) + StructurePainter.DECK_EDGE - 7, w1 = w0 + 4;
                mb.paint((i & 1) == 0 ? 0xFFFFC107 : 0xFF212121, Mesh3.MATTE, 0.1f);
                deckBand(mb, i, j, zi + lift, zj + lift, s * w0, s * w1);
            }
            return;
        }
        if (theme == TrackDef.THEME_GOLF) {
            mb.paint(0xFF34A84C, Mesh3.MATTE, 0.02f);
            deckBand(mb, i, j, zi + lift, zj + lift, -(t.hwAt(i) - 4), t.hwAt(i) - 4);
            return;
        }
        // plank joints across the deck
        mb.paint(M.mix(col, 0xFF000000, 0.35f), Mesh3.MATTE, 0f);
        for (int h = 0; h < 2; h++) {
            float f0 = h * 0.5f, f1 = f0 + 0.04f;
            float W = t.hwAt(i) + StructurePainter.DECK_EDGE;
            int a = mb.vertex(lerpX(i, j, f0, -W), lerpY(i, j, f0, -W), M.lerp(zi, zj, f0) + lift, 0, 0, 1);
            int b = mb.vertex(lerpX(i, j, f1, -W), lerpY(i, j, f1, -W), M.lerp(zi, zj, f1) + lift, 0, 0, 1);
            int c = mb.vertex(lerpX(i, j, f1, W), lerpY(i, j, f1, W), M.lerp(zi, zj, f1) + lift, 0, 0, 1);
            int d = mb.vertex(lerpX(i, j, f0, W), lerpY(i, j, f0, W), M.lerp(zi, zj, f0) + lift, 0, 0, 1);
            mb.quadOut(a, b, c, d);
        }
    }

    private float lerpX(int i, int j, float f, float lat) {
        return M.lerp(t.offX(i, lat), t.offX(j, lat), f);
    }

    private float lerpY(int i, int j, float f, float lat) {
        return M.lerp(t.offY(i, lat), t.offY(j, lat), f);
    }

    /** A band on the deck between lateral offsets l0 and l1. */
    private void deckBand(Mesh3 mb, int i, int j, float zi, float zj, float l0, float l1) {
        int a = mb.vertex(t.offX(i, l0), t.offY(i, l0), zi, 0, 0, 1), b = mb.vertex(t.offX(j, l0), t.offY(j, l0), zj, 0, 0, 1);
        int c = mb.vertex(t.offX(j, l1), t.offY(j, l1), zj, 0, 0, 1), d = mb.vertex(t.offX(i, l1), t.offY(i, l1), zi, 0, 0, 1);
        mb.quadOut(a, b, c, d);
    }

    /** The vertical face at the lip of a jump (dir 1) or at the top of its landing (dir -1). */
    private void endFace(Mesh3 mb, int i, float z, int col, int dir) {
        if (z < 1) return;
        int sc = M.mix(sideColor(theme, col), 0xFF000000, 0.1f);
        float nx = t.tx[i] * dir, ny = t.ty[i] * dir;
        mb.paint(sc, Mesh3.MATTE, 0.05f);
        int a = mb.vertex(ex(i, -1), ey(i, -1), z, nx, ny, 0), b = mb.vertex(ex(i, 1), ey(i, 1), z, nx, ny, 0);
        int c = mb.vertexC(ex(i, 1), ey(i, 1), 0, nx, ny, 0, ao(sc, 0.6f)), d = mb.vertexC(ex(i, -1), ey(i, -1), 0, nx, ny, 0, ao(sc, 0.6f));
        mb.quadOut(a, b, c, d);
        // a striped warning edge along the top
        int seg = 6;
        float ox = nx * 0.2f, oy = ny * 0.2f;
        for (int k = 0; k < seg; k++) {
            float f0 = k / (float) seg, f1 = (k + 1) / (float) seg;
            float x0 = M.lerp(ex(i, -1), ex(i, 1), f0) + ox, y0 = M.lerp(ey(i, -1), ey(i, 1), f0) + oy;
            float x1 = M.lerp(ex(i, -1), ex(i, 1), f1) + ox, y1 = M.lerp(ey(i, -1), ey(i, 1), f1) + oy;
            mb.paint((k & 1) == 0 ? 0xFFF5F5F5 : 0xFFE53935, Mesh3.GLOSSY, 0.3f);
            int p = mb.vertex(x0, y0, z - 0.2f, nx, ny, 0), q = mb.vertex(x1, y1, z - 0.2f, nx, ny, 0);
            int r = mb.vertex(x1, y1, z - 3.5f, nx, ny, 0), s = mb.vertex(x0, y0, z - 3.5f, nx, ny, 0);
            mb.quadOut(p, q, r, s);
        }
    }

    private void railing(Mesh3 mb, int i, int j, int side, int col, boolean firstPost) {
        float zi = t.zMain[i], zj = t.zMain[j];
        float w = t.hwAt(i) + StructurePainter.DECK_EDGE - 3, wj = t.hwAt(j) + StructurePainter.DECK_EDGE - 3;
        float x1 = t.offX(i, side * w), y1 = t.offY(i, side * w), x2 = t.offX(j, side * wj), y2 = t.offY(j, side * wj);
        float h = StructurePainter.RAIL_H;
        if (theme == TrackDef.THEME_SITE) {
            mb.paint(0xFF9E9E9E, Mesh3.METAL, 0.5f);
            mb.box(x2 - 1, y2 - 1, zj, x2 + 1, y2 + 1, zj + h + 1, false);
            if (firstPost) mb.box(x1 - 1, y1 - 1, zi, x1 + 1, y1 + 1, zi + h + 1, false);
            mb.paint((i & 1) == 0 ? 0xFFD32F2F : 0xFFF5F5F5, Mesh3.GLOSSY, 0.4f);
            plank(mb, x1, y1, zi + h - 6, x2, y2, zj + h - 6, 4f, 1.2f);
            return;
        }
        if (theme == TrackDef.THEME_GOLF) {
            mb.paint(col, Mesh3.MATTE, 0.08f);
            plank(mb, x1, y1, zi, x2, y2, zj, 9f, 3f);
            return;
        }
        int postCol = Proj.lit(col, 0.8f);
        mb.paint(postCol, Mesh3.MATTE, 0.08f);
        mb.box(x2 - 1.5f, y2 - 1.5f, zj, x2 + 1.5f, y2 + 1.5f, zj + h + 1, false);
        if (firstPost) mb.box(x1 - 1.5f, y1 - 1.5f, zi, x1 + 1.5f, y1 + 1.5f, zi + h + 1, false);
        mb.paint(col, Mesh3.MATTE, 0.1f);
        float rw = theme == TrackDef.THEME_YARD ? 1f : 1.5f;
        mb.tube(x1, y1, zi + h, x2, y2, zj + h, rw, rw, 5, false);
        mb.paint(Proj.lit(col, 0.85f), Mesh3.MATTE, 0.08f);
        mb.tube(x1, y1, zi + h * 0.5f, x2, y2, zj + h * 0.5f, 1f, 1f, 5, false);
        if (theme == TrackDef.THEME_YARD) {
            mb.paint(col, Mesh3.MATTE, 0.1f);
            for (int k = 1; k < 4; k++) {
                float f = k / 4f;
                float px = M.lerp(x1, x2, f), py = M.lerp(y1, y2, f), pz = M.lerp(zi, zj, f);
                mb.box(px - 1.1f, py - 1.1f, pz, px + 1.1f, py + 1.1f, pz + h + 2, false);
            }
        }
    }

    /** An upright plank (or low wall) of height hh and thickness th from point 1 to point 2. */
    private static void plank(Mesh3 mb, float x1, float y1, float z1, float x2, float y2, float z2, float hh, float th) {
        float dx = x2 - x1, dy = y2 - y1, l = Math.max(1e-3f, M.len(dx, dy));
        float nx = -dy / l * th / 2, ny = dx / l * th / 2;
        float ux = dx / l * th * 0.3f, uy = dy / l * th * 0.3f;
        x1 -= ux;
        y1 -= uy;
        x2 += ux;
        y2 += uy;
        mb.face(x1 + nx, y1 + ny, z1, x2 + nx, y2 + ny, z2, x2 + nx, y2 + ny, z2 + hh, x1 + nx, y1 + ny, z1 + hh);
        mb.face(x2 - nx, y2 - ny, z2, x1 - nx, y1 - ny, z1, x1 - nx, y1 - ny, z1 + hh, x2 - nx, y2 - ny, z2 + hh);
        mb.face(x1 - nx, y1 - ny, z1 + hh, x1 + nx, y1 + ny, z1 + hh, x2 + nx, y2 + ny, z2 + hh, x2 - nx, y2 - ny, z2 + hh);
        mb.face(x1 - nx, y1 - ny, z1, x1 + nx, y1 + ny, z1, x1 + nx, y1 + ny, z1 + hh, x1 - nx, y1 - ny, z1 + hh);
        mb.face(x2 + nx, y2 + ny, z2, x2 - nx, y2 - ny, z2, x2 - nx, y2 - ny, z2 + hh, x2 + nx, y2 + ny, z2 + hh);
    }

    // ------------------------------------------------------------------ kicker ramps

    private void kicker(Track.Ramp r) {
        int col = theme == TrackDef.THEME_SITE ? 0xFF8D8D8D : (theme == TrackDef.THEME_GOLF ? 0xFF2E9E46
                : (theme == TrackDef.THEME_HAUNT ? 0xFF4E4036 : 0xFFA07A4C));
        float ux = r.ux, uy = r.uy, vx = -uy, vy = ux;
        float L = r.len, W = r.halfW;
        Mesh3 mb = at(r.x + ux * L / 2, r.y + uy * L / 2);
        int steps = 10;
        float[] hs = new float[steps + 1];
        for (int k = 0; k <= steps; k++) {
            float u = Math.min(L * k / steps, L - 0.01f);
            hs[k] = r.heightAt(r.x + ux * u, r.y + uy * u);
        }
        for (int k = 0; k < steps; k++) {
            float u0 = L * k / steps, u1 = L * (k + 1) / steps;
            float h0 = hs[k], h1 = hs[k + 1];
            float slope = (h1 - h0) / (u1 - u0), nl = M.sqrt(1 + slope * slope);
            float nx = -slope * ux / nl, ny = -slope * uy / nl, nz = 1 / nl;
            mb.paint((k & 1) == 0 ? col : M.mix(col, 0xFF000000, 0.08f), Mesh3.MATTE, 0.1f);
            int a = mb.vertex(r.x + ux * u0 - vx * W, r.y + uy * u0 - vy * W, h0, nx, ny, nz);
            int b = mb.vertex(r.x + ux * u1 - vx * W, r.y + uy * u1 - vy * W, h1, nx, ny, nz);
            int c = mb.vertex(r.x + ux * u1 + vx * W, r.y + uy * u1 + vy * W, h1, nx, ny, nz);
            int d = mb.vertex(r.x + ux * u0 + vx * W, r.y + uy * u0 + vy * W, h0, nx, ny, nz);
            mb.quadOut(a, b, c, d);
        }
        // sides
        int sc = M.mix(col, 0xFF000000, 0.2f);
        for (int s = -1; s <= 1; s += 2) {
            mb.paint(sc, Mesh3.MATTE, 0.05f);
            for (int k = 0; k < steps; k++) {
                float u0 = L * k / steps, u1 = L * (k + 1) / steps;
                float bx = r.x + vx * W * s, by = r.y + vy * W * s;
                int a = mb.vertex(bx + ux * u0, by + uy * u0, hs[k], vx * s, vy * s, 0);
                int b = mb.vertex(bx + ux * u1, by + uy * u1, hs[k + 1], vx * s, vy * s, 0);
                int c = mb.vertexC(bx + ux * u1, by + uy * u1, 0, vx * s, vy * s, 0, ao(sc, 0.7f));
                int d = mb.vertexC(bx + ux * u0, by + uy * u0, 0, vx * s, vy * s, 0, ao(sc, 0.7f));
                mb.quadOut(a, b, c, d);
            }
        }
        // back face
        float hEnd = hs[steps];
        float bx = r.x + ux * L, by = r.y + uy * L;
        mb.paint(M.mix(col, 0xFF000000, 0.3f), Mesh3.MATTE, 0f);
        int a = mb.vertex(bx - vx * W, by - vy * W, hEnd, ux, uy, 0), b = mb.vertex(bx + vx * W, by + vy * W, hEnd, ux, uy, 0);
        int c = mb.vertex(bx + vx * W, by + vy * W, 0, ux, uy, 0), d = mb.vertex(bx - vx * W, by - vy * W, 0, ux, uy, 0);
        mb.quadOut(a, b, c, d);
        // hazard chevrons on the lip
        float u = L - 3f, h = r.heightAt(r.x + ux * u, r.y + uy * u) + 0.15f;
        float slope = (hs[steps] - hs[steps - 1]) / (L / steps);
        for (int k = -2; k <= 2; k++) {
            float lat = k * W * 0.38f;
            mb.paint((k & 1) == 0 ? 0xFFFFC107 : 0xFF212121, Mesh3.GLOSSY, 0.3f);
            float cx = r.x + ux * u + vx * lat, cy = r.y + uy * u + vy * lat;
            float hw = W * 0.15f;
            int p0 = mb.vertex(cx - vx * hw - ux * 2, cy - vy * hw - uy * 2, h - slope * 2, 0, 0, 1);
            int p1 = mb.vertex(cx - vx * hw + ux * 2, cy - vy * hw + uy * 2, h + slope * 2, 0, 0, 1);
            int p2 = mb.vertex(cx + vx * hw + ux * 2, cy + vy * hw + uy * 2, h + slope * 2, 0, 0, 1);
            int p3 = mb.vertex(cx + vx * hw - ux * 2, cy + vy * hw - uy * 2, h - slope * 2, 0, 0, 1);
            mb.quadOut(p0, p1, p2, p3);
        }
    }

    // ------------------------------------------------------------------ the wall around the world

    private void border(Theme th) {
        float W = Track.WALL, hh = 26, ww = t.worldW, wh = t.worldH;
        int col = th.border2;
        float step = CELL;
        for (float x = W - 8; x < ww - W + 8; x += step) {
            float x1 = Math.min(ww - W + 8, x + step);
            Mesh3 mb = at((x + x1) / 2, W);
            mb.paint(col, Mesh3.MATTE, 0.08f);
            mb.box(x, W - 8, 0, x1, W, hh, false);
            mb = at((x + x1) / 2, wh - W);
            mb.paint(col, Mesh3.MATTE, 0.08f);
            mb.box(x, wh - W, 0, x1, wh - W + 8, hh, false);
        }
        for (float y = W; y < wh - W; y += step) {
            float y1 = Math.min(wh - W, y + step);
            Mesh3 mb = at(W, (y + y1) / 2);
            mb.paint(col, Mesh3.MATTE, 0.08f);
            mb.box(W - 8, y, 0, W, y1, hh, false);
            mb = at(ww - W, (y + y1) / 2);
            mb.paint(col, Mesh3.MATTE, 0.08f);
            mb.box(ww - W, y, 0, ww - W + 8, y1, hh, false);
        }
        if (th.barrier == Theme.BARRIER_IRON || th.barrier == Theme.BARRIER_EDGING) {
            int pc = Proj.lit(col, 0.55f);
            for (float x = W; x < ww - W; x += 60) {
                Mesh3 mb = at(x, W);
                mb.paint(pc, Mesh3.MATTE, 0.1f);
                mb.box(x - 2, W - 9, 0, x + 2, W + 1, hh + 3, false);
            }
        }
    }

    // ------------------------------------------------------------------ pendulum beams

    /** The beams pendulum hazards hang from (their posts are obstacles of their own). */
    private void beams() {
        for (int i = 0; i < t.critterSpawns.size(); i++) {
            float[] cs = t.critterSpawns.get(i);
            int type = (int) cs[0];
            if (type != Critter.SWING && type != Critter.WRECKER && type != Critter.SCYTHE) continue;
            float span = Scenery.beamSpan(t, (int) cs[6]);
            float ang = cs[3];
            float ax = -M.sin(ang), ay = M.cos(ang);
            float x1 = cs[1] - ax * span, y1 = cs[2] - ay * span, x2 = cs[1] + ax * span, y2 = cs[2] + ay * span;
            int col = type == Critter.WRECKER ? 0xFFF9A825 : (type == Critter.SCYTHE ? 0xFF3B3029 : 0xFF7A5634);
            Mesh3 mb = at(cs[1], cs[2]);
            float z = CritterPainter.BEAM_Z;
            mb.push();
            mb.basis(x1, y1, z, ax, ay, 0, -ay, ax, 0, 0, 0, 1);
            float len = 2 * span;
            if (type == Critter.WRECKER) {
                // a steel girder: flanges and a web
                mb.paint(col, Mesh3.GLOSSY, 0.4f);
                mb.box(-6, -5, 1, len + 6, 5, 3, true);
                mb.box(-6, -5, -9, len + 6, 5, -7, true);
                mb.box(-6, -1, -7, len + 6, 1, 1, false);
            } else {
                mb.paint(col, Mesh3.MATTE, 0.08f);
                mb.jitter(0.08f);
                bevelBox(mb, -6, -4.5f, -8, len + 6, 4.5f, 2, 1.5f);
                mb.box(-6, -4.5f, -8.5f, len + 6, 4.5f, -8, true);
                mb.jitter(0f);
            }
            if (type == Critter.SCYTHE) {
                // a crow sitting on the beam
                mb.paint(0xFF1A1A1A, Mesh3.GLOSSY, 0.4f);
                mb.ellipsoid(len * 0.2f, 0, 8, 5, 4, 6, 8, 5, -1f);
                mb.ellipsoid(len * 0.2f + 3, 0, 15, 3.2f, 3.2f, 3.2f, 8, 5, -1f);
                mb.paint(0xFFFFC107, Mesh3.GLOSSY, 0.4f);
                mb.tube(len * 0.2f + 5.5f, 0, 15, len * 0.2f + 9, 0, 14.5f, 1f, 0.2f, 5, true);
            }
            mb.pop();
        }
    }

    // ------------------------------------------------------------------ start gantry

    /** Posts and a checkered beam over the start line, the lamps as separate meshes per state. */
    private void gantry() {
        float x0 = t.px[0], y0 = t.py[0], tx = t.tx[0], ty = t.ty[0];
        float nx = -ty, ny = tx, w = t.hwAt(0) + 18;
        float ax = x0 + nx * w, ay = y0 + ny * w;
        float len = 2 * w, th = 4f, z0 = GANTRY_Z, z1 = GANTRY_Z + 13;
        Mesh3 mb = at(x0, y0);
        mb.push();
        // local x along the beam, y along the road, z up
        mb.basis(ax, ay, 0, -nx, -ny, 0, tx, ty, 0, 0, 0, 1);
        for (int s = 0; s < 2; s++) {
            float px = s * len;
            mb.paint(ao(0xFF546E7A, 0.75f), Mesh3.METAL, 0.4f);
            mb.box(px - 6, -6, 0, px + 6, 6, 4, false);
            mb.paint(0xFF78909C, Mesh3.METAL, 0.6f);
            mb.cylinder(px, 0, 4, 3.2f, z1 - 2, 12);
            mb.paint(0xFF607D8B, Mesh3.METAL, 0.5f);
            mb.box(px - 4.5f, -th - 1, z0 - 4, px + 4.5f, th + 1, z1 + 1.5f, false);
        }
        float bx0 = -2, bx1 = len + 2;
        mb.paint(0xFF90A4AE, Mesh3.METAL, 0.5f);
        mb.face(bx0, -th, z1, bx1, -th, z1, bx1, th, z1, bx0, th, z1);
        mb.paint(ao(0xFF6E7F88, 0.8f), Mesh3.MATTE, 0f);
        mb.face(bx0, th, z0, bx1, th, z0, bx1, -th, z0, bx0, -th, z0);
        mb.face(bx1, -th, z0, bx1, th, z0, bx1, th, z1, bx1, -th, z1);
        mb.face(bx0, th, z0, bx0, -th, z0, bx0, -th, z1, bx0, th, z1);
        int cells = 14;
        for (int k = 0; k < cells; k++) {
            float u0 = bx0 + (bx1 - bx0) * k / cells, u1 = bx0 + (bx1 - bx0) * (k + 1) / cells;
            for (int row = 0; row < 2; row++) {
                float za = z0 + row * (z1 - z0) / 2, zb = za + (z1 - z0) / 2;
                mb.paint(((k + row) & 1) == 0 ? 0xFFF5F5F5 : 0xFF263238, Mesh3.GLOSSY, 0.35f);
                mb.face(u1, th, za, u0, th, za, u0, th, zb, u1, th, zb);
                mb.paint(((k + row + 1) & 1) == 0 ? 0xFFF5F5F5 : 0xFF263238, Mesh3.GLOSSY, 0.35f);
                mb.face(u0, -th, za, u1, -th, za, u1, -th, zb, u0, -th, zb);
            }
        }
        // lamp housings on both faces
        mb.paint(0xFF1C1C1C, Mesh3.GLOSSY, 0.3f);
        for (int k = 0; k < 3; k++) {
            float u = len * (0.5f + (k - 1) * 0.11f);
            mb.box(u - 8, th, z0 - 17, u + 8, th + 5, z0 + 1, true);
            mb.box(u - 8, -th - 5, z0 - 17, u + 8, -th, z0 + 1, true);
            mb.box(u - 9, th + 4, z0 - 4, u + 9, th + 9, z0 - 3, true);
            mb.box(u - 9, -th - 9, z0 - 4, u + 9, -th - 4, z0 - 3, true);
        }
        mb.pop();
        // the camera looks from +y: the lamps on the beam face turned that way
        float sgn = ty >= 0 ? 1f : -1f;
        for (int k = 0; k < 3; k++) {
            float u = len * (0.5f + (k - 1) * 0.11f);
            lampPos[k * 3] = ax - nx * u + tx * (th + 7) * sgn;
            lampPos[k * 3 + 1] = ay - ny * u + ty * (th + 7) * sgn;
            lampPos[k * 3 + 2] = z0 - 8;
        }
        lamps = new GlMesh[5];
        for (int state = 0; state < 5; state++) {
            Mesh3 lm = new Mesh3();
            lm.basis(ax, ay, 0, -nx, -ny, 0, tx, ty, 0, 0, 0, 1);
            for (int k = 0; k < 3; k++) {
                float u = len * (0.5f + (k - 1) * 0.11f);
                boolean on = state == 4 || k < state;
                int col = state == 4 ? 0xFF76FF03 : (on ? 0xFFFF1744 : 0xFF3A2020);
                lm.paint(col, on ? Mesh3.LAMP : Mesh3.GLOSSY, 0.8f);
                lm.ellipsoid(u, th + 5, z0 - 8, 5.5f, 2f, 5.5f, 12, 6, -1f);
                lm.ellipsoid(u, -th - 5, z0 - 8, 5.5f, 2f, 5.5f, 12, 6, -1f);
            }
            lamps[state] = lm.build();
        }
    }

    // ------------------------------------------------------------------ tunnels

    private static int tunnelColor(int style) {
        switch (style) {
            case TrackDef.TUNNEL_TABLE:
                return 0xFFF2EEE4;
            case TrackDef.TUNNEL_CRYPT:
                return 0xFF6E6A63;
            case TrackDef.TUNNEL_WINDMILL:
                return 0xFFE8E0CF;
            case TrackDef.TUNNEL_BARN:
                return 0xFFA8332A;
            case TrackDef.TUNNEL_TUBE:
                return 0xFF29B6F6;
            default:
                return 0xFFA8A49A;
        }
    }

    private void tunnel(Mesh3 mb, int i0, int count, int style) {
        float z = StructurePainter.roofZ(style);
        float w = t.maxHw(i0, count) + 18;
        int col = tunnelColor(style);
        int n = count + 1;
        float[] path = new float[n * 2];
        for (int k = 0; k < n; k++) {
            int i = t.wrap(i0 + k);
            path[k * 2] = t.px[i];
            path[k * 2 + 1] = t.py[i];
        }
        boolean round = style == TrackDef.TUNNEL_PIPE || style == TrackDef.TUNNEL_TUBE || style == TrackDef.TUNNEL_CRYPT;
        int kind = style == TrackDef.TUNNEL_TUBE ? Mesh3.GLOSSY : Mesh3.MATTE;
        float gloss = style == TrackDef.TUNNEL_TUBE ? 0.6f : 0.06f;
        if (round) {
            // a thick arch: outside, inside (darker) and the ring faces at both ends
            int seg = 12;
            float th = style == TrackDef.TUNNEL_TUBE ? 3f : 7f;
            float[] outer = new float[(seg + 1) * 2], inner = new float[(seg + 1) * 2];
            for (int k = 0; k <= seg; k++) {
                float a = k * M.PI / seg;
                // from the right foot over the top to the left foot
                outer[k * 2] = M.cos(a) * w;
                outer[k * 2 + 1] = M.sin(a) * z;
                inner[(seg - k) * 2] = M.cos(a) * (w - th);
                inner[(seg - k) * 2 + 1] = M.sin(a) * (z - th);
            }
            mb.paint(col, kind, gloss);
            sweepSmooth(mb, path, n, outer, seg + 1, 1f);
            mb.paint(M.mix(col, 0xFF000000, 0.35f), kind, gloss * 0.5f);
            sweepSmooth(mb, path, n, inner, seg + 1, 0.55f);
            // bands every few samples on the pipe, a darker crown on the crypt
            if (style != TrackDef.TUNNEL_TUBE) {
                for (int k = 2; k < n - 1; k += 4) {
                    float[] band = new float[(seg + 1) * 2];
                    for (int q = 0; q <= seg; q++) {
                        float a = q * M.PI / seg;
                        band[q * 2] = M.cos(a) * (w + 0.6f);
                        band[q * 2 + 1] = M.sin(a) * (z + 0.6f);
                    }
                    float[] bp = {path[k * 2] - (path[k * 2 + 2] - path[k * 2]) * 0.08f,
                            path[k * 2 + 1] - (path[k * 2 + 3] - path[k * 2 + 1]) * 0.08f,
                            path[k * 2] + (path[k * 2 + 2] - path[k * 2]) * 0.08f,
                            path[k * 2 + 1] + (path[k * 2 + 3] - path[k * 2 + 1]) * 0.08f};
                    mb.paint(M.mix(col, 0xFF000000, 0.18f), kind, gloss);
                    sweepSmooth(mb, bp, 2, band, seg + 1, 1f);
                }
            }
            for (int e = 0; e < 2; e++) {
                int k = e == 0 ? 0 : n - 1;
                ring(mb, k, path, n, outer, inner, seg, col, e == 0 ? -1 : 1);
            }
            if (style == TrackDef.TUNNEL_CRYPT) {
                for (int e = 0; e < 2; e++) {
                    int k = e == 0 ? 0 : n - 1;
                    int i = t.wrap(i0 + k);
                    float dir = e == 0 ? -1 : 1;
                    mb.paint(0xFFE0DCCF, Mesh3.MATTE, 0.1f);
                    mb.ellipsoid(t.px[i] + t.tx[i] * dir * 1.5f, t.py[i] + t.ty[i] * dir * 1.5f, z * 0.9f, 5, 5, 5.5f, 8, 5, -1f);
                }
            }
            return;
        }
        if (style == TrackDef.TUNNEL_TABLE) {
            // table top with a checkered cloth hanging down the sides, legs at the ends
            float[] top = {w + 2, z, -w - 2, z};
            mb.paint(col, Mesh3.MATTE, 0.1f);
            sweepFlat(mb, path, n, new float[]{w + 2, z - 3, w + 2, z, -w - 2, z, -w - 2, z - 3}, 4);
            for (int k = 0; k < n - 1; k++) {
                for (int c = -2; c < 2; c++) {
                    if (((c + k) & 1) != 0) continue;
                    float wa = c * w / 2, wb = (c + 1) * w / 2;
                    float[] seg2 = {path[k * 2], path[k * 2 + 1], path[k * 2 + 2], path[k * 2 + 3]};
                    mb.paint(0xFFE53935, Mesh3.MATTE, 0.08f);
                    sweepFlat(mb, seg2, 2, new float[]{wb, z + 0.15f, wa, z + 0.15f}, 2);
                }
            }
            for (int s = -1; s <= 1; s += 2) {
                for (int k = 0; k < n - 1; k++) {
                    float[] seg2 = {path[k * 2], path[k * 2 + 1], path[k * 2 + 2], path[k * 2 + 3]};
                    mb.paint((k & 1) == 0 ? 0xFFE53935 : 0xFFF5F5F5, Mesh3.MATTE, 0.08f);
                    float lw = s * (w + 2.2f);
                    sweepFlat(mb, seg2, 2, s > 0 ? new float[]{lw, z - 26, lw, z - 2} : new float[]{lw, z - 2, lw, z - 26}, 2);
                }
            }
            for (int e = 0; e < 2; e++) {
                int i = t.wrap(i0 + (e == 0 ? 0 : count));
                for (int s = -1; s <= 1; s += 2) {
                    float lx = t.offX(i, s * (w - 5)), ly = t.offY(i, s * (w - 5));
                    mb.paint(0xFFE7E2D6, Mesh3.MATTE, 0.1f);
                    mb.frustum(lx, ly, 0, 2.6f, 2.2f, z - 3, 8, false, false);
                }
            }
            return;
        }
        // barn and windmill: walls and a gabled roof
        int roof = style == TrackDef.TUNNEL_BARN ? 0xFF5D4037 : 0xFF6D4C33;
        float rise = style == TrackDef.TUNNEL_BARN ? 50 : 30;
        mb.paint(col, Mesh3.MATTE, 0.06f);
        for (int s = -1; s <= 1; s += 2) {
            float wo = s * w, wi = s * (w - 5);
            float[] prof = s > 0 ? new float[]{wo, 0, wo, z, wi, z, wi, 0} : new float[]{wi, 0, wi, z, wo, z, wo, 0};
            sweepFlat(mb, path, n, prof, 4);
        }
        mb.paint(roof, Mesh3.MATTE, 0.08f);
        sweepFlat(mb, path, n, new float[]{w + 8, z - 4, 0, z + rise, -w - 8, z - 4}, 3);
        mb.paint(M.mix(roof, 0xFF000000, 0.4f), Mesh3.MATTE, 0f);
        sweepFlat(mb, path, n, new float[]{-w - 8, z - 5, 0, z + rise - 1, w + 8, z - 5}, 3);
        // gables above the openings
        for (int e = 0; e < 2; e++) {
            int i = t.wrap(i0 + (e == 0 ? 0 : count));
            float dir = e == 0 ? -1 : 1;
            float nx = t.tx[i] * dir, ny = t.ty[i] * dir;
            mb.paint(col, Mesh3.MATTE, 0.06f);
            int a = mb.vertex(t.offX(i, -w), t.offY(i, -w), z, nx, ny, 0);
            int b = mb.vertex(t.offX(i, w), t.offY(i, w), z, nx, ny, 0);
            int c = mb.vertex(t.px[i], t.py[i], z + rise - 3, nx, ny, 0);
            mb.triOut(a, b, c);
            // the lintel over the opening
            int p = mb.vertex(t.offX(i, -w), t.offY(i, -w), z, nx, ny, 0), q = mb.vertex(t.offX(i, w), t.offY(i, w), z, nx, ny, 0);
            int r = mb.vertex(t.offX(i, w), t.offY(i, w), z * 0.82f, nx, ny, 0), u = mb.vertex(t.offX(i, -w), t.offY(i, -w), z * 0.82f, nx, ny, 0);
            mb.quadOut(p, q, r, u);
        }
    }

    /** End ring of an arch at path point k, facing along the path (dir 1) or against it (-1). */
    private void ring(Mesh3 mb, int k, float[] path, int n, float[] outer, float[] inner, int seg, int col, int dir) {
        int a = Math.max(0, k - 1), b = Math.min(n - 1, k + 1);
        float tx = path[b * 2] - path[a * 2], ty = path[b * 2 + 1] - path[a * 2 + 1];
        float tl = Math.max(1e-4f, M.len(tx, ty));
        tx /= tl;
        ty /= tl;
        float rx = -ty, ry = tx;
        float px = path[k * 2], py = path[k * 2 + 1];
        float nx = tx * dir, ny = ty * dir;
        mb.paint(M.mix(col, 0xFFFFFFFF, 0.05f), Mesh3.MATTE, 0.08f);
        for (int q = 0; q < seg; q++) {
            float l0 = outer[q * 2], h0 = outer[q * 2 + 1], l1 = outer[q * 2 + 2], h1 = outer[q * 2 + 3];
            float m0 = inner[(seg - q) * 2], g0 = inner[(seg - q) * 2 + 1], m1 = inner[(seg - q - 1) * 2], g1 = inner[(seg - q - 1) * 2 + 1];
            int v0 = mb.vertex(px + rx * l0, py + ry * l0, h0, nx, ny, 0);
            int v1 = mb.vertex(px + rx * l1, py + ry * l1, h1, nx, ny, 0);
            int v2 = mb.vertex(px + rx * m1, py + ry * m1, g1, nx, ny, 0);
            int v3 = mb.vertex(px + rx * m0, py + ry * m0, g0, nx, ny, 0);
            mb.quadOut(v0, v1, v2, v3);
        }
    }

    /** Sweeps a profile along a path with normals smoothed across the profile (vertex AO ao). */
    private static void sweepSmooth(Mesh3 mb, float[] path, int np, float[] prof, int nprof, float ao) {
        float[] rx = new float[np], ry = new float[np];
        for (int i = 0; i < np; i++) {
            int a = Math.max(0, i - 1), b = Math.min(np - 1, i + 1);
            float tx = path[b * 2] - path[a * 2], ty = path[b * 2 + 1] - path[a * 2 + 1];
            float tl = Math.max(1e-4f, M.len(tx, ty));
            rx[i] = -ty / tl;
            ry[i] = tx / tl;
        }
        // profile vertex normals: average of the edge normals (right of each edge)
        float[] pn = new float[nprof * 2];
        for (int e = 0; e < nprof - 1; e++) {
            float el = prof[e * 2 + 2] - prof[e * 2], eh = prof[e * 2 + 3] - prof[e * 2 + 1];
            float nn = Math.max(1e-4f, M.len(el, eh));
            float nl = eh / nn, nh = -el / nn;
            pn[e * 2] += nl;
            pn[e * 2 + 1] += nh;
            pn[e * 2 + 2] += nl;
            pn[e * 2 + 3] += nh;
        }
        int base = mb.vertexCount();
        for (int i = 0; i < np; i++) {
            for (int q = 0; q < nprof; q++) {
                float l = prof[q * 2], h = prof[q * 2 + 1];
                float nl = pn[q * 2], nh = pn[q * 2 + 1];
                mb.vertex(path[i * 2] + rx[i] * l, path[i * 2 + 1] + ry[i] * l, h, rx[i] * nl, ry[i] * nl, nh);
            }
        }
        for (int i = 0; i < np - 1; i++) {
            for (int q = 0; q < nprof - 1; q++) {
                int a = base + i * nprof + q;
                mb.quadOut(a, a + 1, a + nprof + 1, a + nprof);
            }
        }
    }

    /** Sweeps a profile with hard edges between its faces. */
    private static void sweepFlat(Mesh3 mb, float[] path, int np, float[] prof, int nprof) {
        mb.sweep(path, np, null, prof, nprof, true);
    }

    // ------------------------------------------------------------------ drawing

    private final float[] cp = new float[4];

    /** True if the box lies outside the view (all corners beyond one side of the picture). */
    static boolean outside(float[] vp, float[] b, int i, float[] tmp) {
        int all = 0x3F;
        for (int k = 0; k < 8; k++) {
            float x = b[i * 6 + ((k & 1) == 0 ? 0 : 3)], y = b[i * 6 + ((k & 2) == 0 ? 1 : 4)], z = b[i * 6 + ((k & 4) == 0 ? 2 : 5)];
            float cx = vp[0] * x + vp[4] * y + vp[8] * z + vp[12];
            float cy = vp[1] * x + vp[5] * y + vp[9] * z + vp[13];
            float cz = vp[2] * x + vp[6] * y + vp[10] * z + vp[14];
            float cw = vp[3] * x + vp[7] * y + vp[11] * z + vp[15];
            int m = 0;
            if (cx < -cw) m |= 1;
            if (cx > cw) m |= 2;
            if (cy < -cw) m |= 4;
            if (cy > cw) m |= 8;
            if (cz < -cw) m |= 16;
            if (cz > cw) m |= 32;
            all &= m;
            if (all == 0) return false;
        }
        return all != 0;
    }

    /** Draws the static chunks in sight with the program in use (vp: the matrix used for culling). */
    public void draw(GlGfx g, GlProgram p, float[] vp) {
        for (int i = 0; i < cells.length; i++) {
            if (cells[i] == null || outside(vp, bounds, i, cp)) continue;
            Scene3.draw(g, p, cells[i], null);
        }
    }

    /** Frees the GPU buffers of all static models (they are uploaded again when drawn). */
    public void release(GlGfx g) {
        release(g, cells);
        release(g, roofs);
        release(g, lamps);
    }

    private static void release(GlGfx g, GlMesh[] ms) {
        if (ms == null) return;
        for (GlMesh m : ms) if (m != null) m.release(g.gl, g.generation);
    }
}
