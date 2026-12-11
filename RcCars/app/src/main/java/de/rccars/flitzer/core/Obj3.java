package de.rccars.flitzer.core;

/**
 * 3D models of the track's obstacles. Static ones are merged into the world chunks of
 * {@link Struct3}; pushable ones are built around the origin and drawn with their own matrix.
 * Colors and proportions follow the oblique painters, so the tracks keep their look.
 */
final class Obj3 {
    private static final int M0 = Mesh3.MATTE, GL = Mesh3.GLOSSY, LEAF = Mesh3.FOLIAGE, LAMP = Mesh3.LAMP, MET = Mesh3.METAL;

    private Obj3() {
    }

    /** True for every obstacle that has a model (all kinds). */
    static boolean has(Obstacle o) {
        return o.kind >= 0 && o.kind < Obstacle.KINDS;
    }

    private static int ao(int col, float a) {
        return Struct3.ao(col, a);
    }

    private static int mul(int c, float k) {
        int r = M.clamp(Math.round(((c >> 16) & 255) * k), 0, 255);
        int g = M.clamp(Math.round(((c >> 8) & 255) * k), 0, 255);
        int b = M.clamp(Math.round((c & 255) * k), 0, 255);
        return (c & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static float hash01(int n) {
        n = (n << 13) ^ n;
        return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / 2147483648f;
    }

    /** Builds the model of o standing at (x, y) (its own position for static ones, 0, 0 for pushable ones). */
    static void build(Mesh3 mb, Obstacle o, float x, float y) {
        float r = o.r, h = o.height;
        int c = o.color, v = o.variant;
        mb.jitter(0f);
        mb.sway(0f);
        switch (o.kind) {
            case Obstacle.ROCK:
                rock(mb, x, y, r, c != 0 ? c : (v == 0 ? 0xFF8D8A84 : (v == 1 ? 0xFF7E776E : 0xFF9A958C)), v,
                        Math.round(x * 7) * 31 + Math.round(y * 3));
                break;
            case Obstacle.BUSH:
                bush(mb, x, y, r, c != 0 ? c : 0xFF3F7A2A, v);
                break;
            case Obstacle.TREE:
                tree(mb, x, y, r, h, c != 0 ? c : (v == 2 ? 0xFF4C7F2A : 0xFF3D7027), v);
                break;
            case Obstacle.WILLOW:
                willow(mb, x, y, r, h, v);
                break;
            case Obstacle.DEADTREE:
                deadTree(mb, x, y, r, h, v);
                break;
            case Obstacle.STUMP:
                stump(mb, x, y, r, h, v);
                break;
            case Obstacle.LOG:
                log(mb, o, x, y);
                break;
            case Obstacle.FENCE:
                fence(mb, o, x, y, c != 0 ? c : 0xFF9C7448);
                break;
            case Obstacle.HAY:
                hay(mb, x, y, o.hw, o.hh, h);
                break;
            case Obstacle.HAYROLL:
                hayRoll(mb, x, y, r, h);
                break;
            case Obstacle.BARREL:
                barrel(mb, x, y, r, h, c != 0 ? c : (v == 0 ? 0xFF1E5AA8 : (v == 1 ? 0xFFC62828 : 0xFF2E7D32)));
                break;
            case Obstacle.CONE:
                cone(mb, x, y, r, h);
                break;
            case Obstacle.BALL:
                ball(mb, x, y, r, c != 0 ? c : (v == 0 ? 0xFFE53935 : (v == 1 ? 0xFF1E88E5 : 0xFFFDD835)));
                break;
            case Obstacle.GOLFBALL:
                mb.paint(0xFFF5F5F5, GL, 0.55f);
                mb.ellipsoid(x, y, r, r, r, r, 14, 8, -1f);
                break;
            case Obstacle.CRATE:
                crate(mb, x, y, o.box ? o.hw : r, o.box ? o.hh : r, h);
                break;
            case Obstacle.REEDS:
                reeds(mb, x, y, r, h, v);
                break;
            case Obstacle.BARRICADE:
                barricade(mb, o, x, y);
                break;
            case Obstacle.BRICKS:
                bricks(mb, x, y, o.hw, o.hh, h);
                break;
            case Obstacle.EXCAVATOR:
                excavator(mb, x, y, o.hw, o.hh);
                break;
            case Obstacle.MIXER:
                mixer(mb, x, y, r);
                break;
            case Obstacle.CONTAINER:
                container(mb, x, y, o.hw, o.hh, h, c != 0 ? c : (v == 0 ? 0xFFB23A2E : (v == 1 ? 0xFF2F5D8C : 0xFF3E7D46)));
                break;
            case Obstacle.CRANE:
                crane(mb, x, y, h);
                break;
            case Obstacle.SIGN:
                sign(mb, x, y, h);
                break;
            case Obstacle.PIPES:
                pipes(mb, o, x, y);
                break;
            case Obstacle.TRACTOR:
                tractor(mb, o, x, y, c != 0 ? c : (v == 1 ? 0xFFC62828 : 0xFF2E7D32));
                break;
            case Obstacle.TROUGH:
                trough(mb, x, y, o.hw, o.hh, h);
                break;
            case Obstacle.BARN:
                barn(mb, x, y, o.hw, o.hh, h);
                break;
            case Obstacle.SCARECROW:
                scarecrow(mb, x, y, h, v);
                break;
            case Obstacle.MILKCAN:
                milkCan(mb, x, y, r, h);
                break;
            case Obstacle.WELL:
                well(mb, x, y, r, h);
                break;
            case Obstacle.GNOME:
                gnome(mb, x, y, r, h, v, c);
                break;
            case Obstacle.DOGHOUSE:
                doghouse(mb, x, y, o.hw, o.hh, h);
                break;
            case Obstacle.POT:
                pot(mb, x, y, r, h, v);
                break;
            case Obstacle.BIRDBATH:
                birdbath(mb, x, y, r, h);
                break;
            case Obstacle.SHED:
                shed(mb, x, y, o.hw, o.hh, h);
                break;
            case Obstacle.HEDGE:
                hedge(mb, x, y, o.hw, o.hh, h);
                break;
            case Obstacle.GRILL:
                grill(mb, x, y, r, h);
                break;
            case Obstacle.POOL:
                pool(mb, x, y, r, h);
                break;
            case Obstacle.CHAIR:
                chair(mb, x, y, o.hw, o.hh, c != 0 ? c : 0xFFF5F5F5);
                break;
            case Obstacle.TABLE_LEG:
                mb.paint(ao(0xFF8D6E4F, 0.7f), M0, 0.15f);
                mb.frustum(x, y, 0, r, r, h, 14, true, false);
                mb.paint(0xFF6D5038, M0, 0.1f);
                mb.frustum(x, y, 0, r * 1.15f, r, 4, 14, true, false);
                break;
            case Obstacle.FLAG:
                flag(mb, x, y, h);
                break;
            case Obstacle.GOLFBLOCK:
                mb.paint(c != 0 ? c : (v == 0 ? 0xFFE0DED6 : (v == 1 ? 0xFFD84315 : 0xFF1565C0)), GL, 0.3f);
                Struct3.bevelBox(mb, x - o.hw, y - o.hh, 0, x + o.hw, y + o.hh, h, Math.min(3f, h * 0.2f));
                break;
            case Obstacle.BENCH:
                bench(mb, o, x, y);
                break;
            case Obstacle.LIGHTHOUSE:
                lighthouse(mb, x, y, r, h);
                break;
            case Obstacle.GRAVE:
                grave(mb, o, x, y);
                break;
            case Obstacle.CROSS:
                cross(mb, x, y, h, v);
                break;
            case Obstacle.OBELISK:
                obelisk(mb, x, y, r, h);
                break;
            case Obstacle.TOMB:
                tomb(mb, x, y, o.hw, o.hh, h);
                break;
            case Obstacle.IRONFENCE:
                ironFence(mb, o, x, y);
                break;
            case Obstacle.PUMPKIN:
                pumpkin(mb, x, y, r);
                break;
            case Obstacle.LANTERN:
                lantern(mb, x, y, h);
                break;
            case Obstacle.PILLAR:
                mb.paint(ao(c != 0 ? c : 0xFF8D8A84, 0.8f), M0, 0.1f);
                mb.jitter(0.06f);
                mb.box(x - r, y - r, 0, x + r, y + r, h, false);
                mb.jitter(0f);
                break;
            case Obstacle.TIRESTACK:
                tireStack(mb, x, y, r, h, c, v);
                break;
            case Obstacle.FLOODLIGHT:
                floodlight(mb, x, y, h);
                break;
            case Obstacle.GRANDSTAND:
                grandstand(mb, o, x, y);
                break;
            case Obstacle.BILLBOARD:
                billboard(mb, o, x, y);
                break;
            case Obstacle.MERMAID:
                mermaid(mb, x, y, r);
                break;
            default:
                mb.paint(0xFF888888);
                mb.box(x - o.hw, y - o.hh, 0, x + o.hw, y + o.hh, h, false);
                break;
        }
        mb.jitter(0f);
        mb.sway(0f);
    }

    // ------------------------------------------------------------------ shared shapes

    /** A tube from a to b with end discs in another color. */
    private static void rod(Mesh3 mb, float ax, float ay, float az, float bx, float by, float bz, float r, int seg, int side, int end,
                            float gloss) {
        mb.paint(side, M0, gloss);
        mb.tube(ax, ay, az, bx, by, bz, r, r, seg, false);
        float dx = bx - ax, dy = by - ay, dz = bz - az, l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (l < 1e-4f) return;
        mb.paint(end, M0, gloss);
        discAxis(mb, bx, by, bz, dx / l, dy / l, dz / l, r, seg);
        discAxis(mb, ax, ay, az, -dx / l, -dy / l, -dz / l, r, seg);
    }

    /** A flat disc at (cx, cy, cz) facing direction (wx, wy, wz) (unit length). */
    private static void discAxis(Mesh3 mb, float cx, float cy, float cz, float wx, float wy, float wz, float r, int seg) {
        frame(mb, cx, cy, cz, wx, wy, wz);
        mb.disc(0, 0, 0, r, seg, true);
        mb.pop();
    }

    /** Pushes a frame at (ox, oy, oz) whose local z points along (wx, wy, wz) (unit length). */
    private static void frame(Mesh3 mb, float ox, float oy, float oz, float wx, float wy, float wz) {
        float px, py, pz;
        if (Math.abs(wz) < 0.9f) {
            px = -wy;
            py = wx;
            pz = 0;
        } else {
            px = 1;
            py = 0;
            pz = 0;
        }
        float pl = (float) Math.sqrt(px * px + py * py + pz * pz);
        px /= pl;
        py /= pl;
        pz /= pl;
        float qx = wy * pz - wz * py, qy = wz * px - wx * pz, qz = wx * py - wy * px;
        mb.push();
        mb.basis(ox, oy, oz, px, py, pz, qx, qy, qz, wx, wy, wz);
    }

    /** Walls of a box as vertical planks of width pw with slightly different shades (no top, no bottom). */
    private static void plankWalls(Mesh3 mb, float x0, float y0, float x1, float y1, float z0, float z1, float pw, int col, float var,
                                   int kind, float gloss) {
        float[] cx = {x0, x1, x1, x0, x0}, cy = {y0, y0, y1, y1, y0};
        int n = 0;
        for (int s = 0; s < 4; s++) {
            float ax = cx[s], ay = cy[s], bx = cx[s + 1], by = cy[s + 1];
            float len = M.len(bx - ax, by - ay);
            int k = Math.max(1, Math.round(len / pw));
            for (int i = 0; i < k; i++) {
                float f0 = i / (float) k, f1 = (i + 1) / (float) k;
                float px0 = M.lerp(ax, bx, f0), py0 = M.lerp(ay, by, f0), px1 = M.lerp(ax, bx, f1), py1 = M.lerp(ay, by, f1);
                float sh = 1f + var * (hash01(n++ * 7 + 3) * 2f - 1f);
                mb.paint(mul(col, sh), kind, gloss);
                mb.face(px0, py0, z0, px1, py1, z0, px1, py1, z1, px0, py0, z1);
            }
        }
    }

    /**
     * Gabled roof with its ridge along x over the box (x0..x1, y0..y1): eaves at zb, ridge rh higher,
     * overhang ov, gable triangles in the wall color gc.
     */
    private static void gable(Mesh3 mb, float x0, float y0, float x1, float y1, float zb, float rh, float ov, int roof, int gc) {
        float yc = (y0 + y1) / 2, zt = zb + rh;
        float ex0 = x0 - ov, ex1 = x1 + ov, ey0 = y0 - ov, ey1 = y1 + ov;
        float drop = ov * rh / Math.max(1f, yc - y0);
        float ez = zb - drop;
        mb.paint(roof, M0, 0.2f);
        mb.jitter(0.05f);
        mb.face(ex0, ey0, ez, ex1, ey0, ez, ex1, yc, zt, ex0, yc, zt);
        mb.face(ex1, ey1, ez, ex0, ey1, ez, ex0, yc, zt, ex1, yc, zt);
        mb.jitter(0f);
        // undersides and the edge boards
        int under = ao(mul(roof, 0.55f), 0.6f);
        mb.paint(under, M0, 0.05f);
        float t = 2.5f;
        mb.face(ex1, ey0, ez - t, ex0, ey0, ez - t, ex0, yc, zt - t, ex1, yc, zt - t);
        mb.face(ex0, ey1, ez - t, ex1, ey1, ez - t, ex1, yc, zt - t, ex0, yc, zt - t);
        mb.paint(mul(roof, 0.75f), M0, 0.1f);
        mb.face(ex0, ey0, ez - t, ex1, ey0, ez - t, ex1, ey0, ez, ex0, ey0, ez);
        mb.face(ex1, ey1, ez - t, ex0, ey1, ez - t, ex0, ey1, ez, ex1, ey1, ez);
        mb.face(ex0, ey1, ez - t, ex0, ey0, ez - t, ex0, ey0, ez, ex0, ey1, ez);
        mb.face(ex1, ey0, ez - t, ex1, ey1, ez - t, ex1, ey1, ez, ex1, ey0, ez);
        // ridge cap
        mb.paint(mul(roof, 0.8f), M0, 0.2f);
        mb.tube(ex0, yc, zt + 0.5f, ex1, yc, zt + 0.5f, 1.8f, 1.8f, 6, true);
        // gables
        mb.paint(gc, M0, 0.1f);
        mb.face3(x0, y1, zb, x0, y0, zb, x0, yc, zt);
        mb.face3(x1, y0, zb, x1, y1, zb, x1, yc, zt);
    }

    /** Square frustum (flat faces) standing on z0 with half sizes r0 (bottom) and r1 (top), top face included. */
    private static void sqFrustum(Mesh3 mb, float x, float y, float z0, float r0, float r1, float h) {
        float z1 = z0 + h;
        mb.face(x - r0, y - r0, z0, x + r0, y - r0, z0, x + r1, y - r1, z1, x - r1, y - r1, z1);
        mb.face(x + r0, y - r0, z0, x + r0, y + r0, z0, x + r1, y + r1, z1, x + r1, y - r1, z1);
        mb.face(x + r0, y + r0, z0, x - r0, y + r0, z0, x - r1, y + r1, z1, x + r1, y + r1, z1);
        mb.face(x - r0, y + r0, z0, x - r0, y - r0, z0, x - r1, y - r1, z1, x - r1, y + r1, z1);
        if (r1 > 0.01f) mb.face(x - r1, y - r1, z1, x + r1, y - r1, z1, x + r1, y + r1, z1, x - r1, y + r1, z1);
    }

    /** A wheel (tire with a hub) with its axle along y. */
    private static void wheelY(Mesh3 mb, float x, float y, float zc, float r, float w, int hub) {
        mb.paint(0xFF212121, M0, 0.12f);
        mb.tube(x, y - w / 2, zc, x, y + w / 2, zc, r, r, 16, false);
        mb.paint(0xFF2A2A2A, M0, 0.1f);
        discAxis(mb, x, y + w / 2, zc, 0, 1, 0, r, 16);
        discAxis(mb, x, y - w / 2, zc, 0, -1, 0, r, 16);
        mb.paint(hub, GL, 0.4f);
        mb.tube(x, y + w / 2 - 0.5f, zc, x, y + w / 2 + 1.2f, zc, r * 0.45f, r * 0.42f, 12, true);
        mb.tube(x, y - w / 2 + 0.5f, zc, x, y - w / 2 - 1.2f, zc, r * 0.45f, r * 0.42f, 12, true);
    }

    // ------------------------------------------------------------------ nature

    /** A faceted stone: an ellipsoid with a jittered radius, flat shaded, sunk into the ground a little. */
    private static void rock(Mesh3 mb, float x, float y, float r, int col, int v, int seed) {
        int seg = 8, rings = 4;
        float rx = r, ry = r * 0.9f, rz = r * 0.78f, cz = r * 0.32f;
        int np = (rings + 1) * seg;
        float[] px = new float[np], py = new float[np], pz = new float[np];
        float rot = hash01(seed) * M.TAU;
        for (int i = 0; i <= rings; i++) {
            float t = 1.95f * i / rings; // from the top down to a little below the equator
            for (int k = 0; k < seg; k++) {
                float a = rot + (k + 0.5f * (i & 1)) * M.TAU / seg;
                float f = i == 0 ? 1f : 0.8f + 0.36f * hash01(seed + i * 131 + k * 17);
                int q = i * seg + k;
                px[q] = x + M.cos(a) * M.sin(t) * rx * f;
                py[q] = y + M.sin(a) * M.sin(t) * ry * f;
                pz[q] = i == 0 ? cz + rz * 0.92f : Math.max(-1f, cz + M.cos(t) * rz * f);
            }
        }
        int moss = M.mix(col, 0xFF5E7A34, 0.55f);
        for (int i = 0; i < rings; i++) {
            for (int k = 0; k < seg; k++) {
                int k1 = (k + 1) % seg;
                int u0 = i * seg + k, u1 = i * seg + k1, l0 = (i + 1) * seg + k, l1 = (i + 1) * seg + k1;
                for (int tri = 0; tri < 2; tri++) {
                    if (i == 0 && tri == 1) continue; // the pole: one triangle per step
                    int a = u0, b = l0, cc = l1;
                    if (tri == 1) {
                        b = l1;
                        cc = u1;
                    }
                    float ax = px[a], ay = py[a], az = pz[a];
                    if (i == 0) {
                        ax = x;
                        ay = y;
                    }
                    float ux = px[b] - ax, uy = py[b] - ay, uz = pz[b] - az, wx = px[cc] - ax, wy = py[cc] - ay, wz = pz[cc] - az;
                    float nz = ux * wy - uy * wx, nl = (float) Math.sqrt(sq(uy * wz - uz * wy) + sq(uz * wx - ux * wz) + nz * nz);
                    float up = nl > 0 ? nz / nl : 0;
                    int fc = mul(col, 0.88f + 0.22f * hash01(seed + a * 7 + b * 3 + tri));
                    if (v == 1 && up > 0.55f) fc = M.mix(fc, moss, M.clamp((up - 0.55f) * 3f, 0f, 1f));
                    mb.paint(ao(fc, i == rings - 1 ? 0.62f : (i == rings - 2 ? 0.85f : 1f)), M0, 0.18f);
                    mb.face3(ax, ay, az, px[b], py[b], pz[b], px[cc], py[cc], pz[cc]);
                }
            }
        }
    }

    private static float sq(float a) {
        return a * a;
    }

    private static final float[] CL = new float[40 * 6];

    /**
     * A leafy crown: a dark core and n leaf clumps spread over a dome; lower clumps darker, colors
     * varied a little per clump.
     */
    private static void canopy(Mesh3 mb, float x, float y, float zc, float cr, int leaf, int v, int n, float flat, float sway,
                               int seg) {
        mb.sway(sway);
        mb.jitter(0.13f);
        mb.paint(ao(mul(leaf, 0.72f), 0.55f), LEAF, 0.05f);
        mb.ellipsoid(x, y, zc, cr * 1.2f, cr * 1.15f, cr * 0.95f * flat, seg, seg / 2 + 1, -1f);
        for (int i = 0; i < n; i++) {
            float u = (i + 0.5f) / n;
            float el = (float) Math.acos(1f - u * 1.25f);
            float az = i * 2.39996f + v * 0.9f;
            float sr = M.sin(el), cz = M.cos(el);
            float dx = M.cos(az) * sr, dy = M.sin(az) * sr;
            float rad = cr * (0.6f + 0.2f * hash01(i * 7 + v * 31));
            float hv = hash01(i * 13 + v * 17);
            int base = M.mix(leaf, hv < 0.5f ? 0xFF8BAA3C : 0xFF2E6B3A, 0.22f * Math.abs(hv - 0.5f) * 2f);
            float a = 0.62f + 0.38f * M.clamp(cz * 0.8f + 0.25f, 0f, 1f);
            mb.paint(ao(base, a), LEAF, 0.08f);
            mb.ellipsoid(x + dx * cr * 1.4f, y + dy * cr * 1.28f, zc + cz * cr * 0.92f * flat, rad, rad * 0.95f, rad * 0.88f, seg,
                    seg / 2 + 1, -1f);
        }
        mb.jitter(0f);
        mb.sway(0f);
    }

    private static void bush(Mesh3 mb, float x, float y, float r, int col, int v) {
        canopy(mb, x, y, r * 0.5f, r * 0.5f, col, v, 8, 0.8f, 0.08f, 8);
        if (v == 2) {
            for (int i = 0; i < 7; i++) {
                float a = i * 1.7f;
                mb.paint(i % 2 == 0 ? 0xFFF8BBD0 : 0xFFFFF59D, M0, 0.2f);
                float fr = r * 0.11f;
                mb.ellipsoid(x + M.cos(a) * r * 0.62f, y + M.sin(a) * r * 0.55f, r * (0.75f + 0.15f * (i % 3)), fr, fr, fr * 0.7f, 6, 3,
                        -1f);
            }
        }
    }

    private static void tree(Mesh3 mb, float x, float y, float r, float h, int leaf, int v) {
        int seed = Math.round(x * 3.1f) * 73 + Math.round(y * 1.7f) * 151;
        float h1 = hash01(seed), h2 = hash01(seed + 1), h3 = hash01(seed + 2), h4 = hash01(seed + 3);
        if (h1 < 0.33f) leaf = M.mix(leaf, 0xFF93AC3A, 0.24f);
        else if (h1 > 0.7f) leaf = M.mix(leaf, 0xFF22543C, 0.26f);
        if (h4 > 0.94f) leaf = M.mix(leaf, 0xFFC8782A, 0.42f);
        float crown = 1.5f * (0.88f + 0.26f * h2);
        int clumps = 12 + (int) (h3 * 7);
        float flat = 0.85f + 0.3f * h3;
        float zc = h * (0.72f + 0.1f * h2), cr = r * crown;
        // trunk with a root flare and a few limbs into the crown
        int bark = 0xFF6B4B32;
        mb.jitter(0.08f);
        mb.paint(ao(bark, 0.55f), M0, 0.05f);
        mb.frustum(x, y, 0, r * 1.05f, r * 0.78f, h * 0.08f, 10, false, false);
        mb.paint(ao(bark, 0.9f), M0, 0.05f);
        mb.frustum(x, y, h * 0.08f, r * 0.78f, r * 0.5f, zc - h * 0.08f, 10, false, false);
        for (int k = 0; k < 3; k++) {
            float a = seed * 0.37f + k * 2.1f;
            float z0 = zc * (0.55f + 0.1f * k);
            mb.tube(x, y, z0, x + M.cos(a) * cr * 0.8f, y + M.sin(a) * cr * 0.7f, z0 + cr * 0.75f, r * 0.32f, r * 0.15f, 6, false);
        }
        mb.jitter(0f);
        canopy(mb, x, y, zc, cr, leaf, v + (seed & 15) * 3, clumps, flat, 0.45f, 9);
    }

    private static void willow(Mesh3 mb, float x, float y, float r, float h, int v) {
        mb.jitter(0.08f);
        mb.paint(ao(0xFF5E4630, 0.75f), M0, 0.05f);
        mb.frustum(x, y, 0, r * 0.8f, r * 0.55f, h * 0.62f, 10, false, false);
        mb.jitter(0f);
        float cr = r * 1.7f, zc = h * 0.8f;
        int leaf = 0xFF6E9A3A;
        mb.sway(0.35f);
        mb.jitter(0.12f);
        for (int i = 0; i < 7; i++) {
            float a = i * 0.9f + v;
            mb.paint(ao(leaf, 0.75f), LEAF, 0.06f);
            mb.ellipsoid(x + M.cos(a) * cr * 0.9f, y + M.sin(a) * cr * 0.8f, zc + (i % 3) * 8, cr * 0.95f, cr * 0.95f, cr * 0.8f, 9, 5,
                    -1f);
        }
        mb.paint(mul(leaf, 1.08f), LEAF, 0.06f);
        mb.ellipsoid(x, y, zc + 20, cr * 1.1f, cr * 1.1f, cr * 0.85f, 10, 6, -1f);
        // hanging strands all round
        for (int i = 0; i < 30; i++) {
            float a = i / 30f * M.TAU + v;
            float px = x + M.cos(a) * cr * 1.75f, py = y + M.sin(a) * cr * 1.6f;
            mb.paint(ao(i % 3 == 0 ? 0xFF8AB548 : 0xFF6E9A3A, 0.8f), LEAF, 0.05f);
            float bot = zc - 60 - (i * 37 % 30);
            mb.tube(px, py, zc + 8, px + M.sin(i) * 3, py + M.cos(i) * 3, bot, 2.4f, 1.2f, 4, false);
        }
        mb.jitter(0f);
        mb.sway(0f);
    }

    private static void deadTree(Mesh3 mb, float x, float y, float r, float h, int v) {
        int bark = 0xFF3E352E;
        mb.jitter(0.1f);
        mb.paint(ao(bark, 0.7f), M0, 0.04f);
        float top = h * 0.55f;
        mb.frustum(x, y, 0, r * 0.75f, r * 0.45f, top, 9, false, false);
        int seed = Math.round(x) * 17 + Math.round(y) * 5;
        mb.paint(0xFF4A4038, M0, 0.04f);
        branch(mb, x, y, top, r * 0.45f, 0.4f + v, 0.75f, 1.05f, 5, seed);
        branch(mb, x, y, top, r * 0.42f, 2.6f + v, 0.7f, 0.95f, 5, seed + 9);
        branch(mb, x, y, top * 0.75f, r * 0.35f, 4.4f + v, 0.45f, 0.75f, 4, seed + 21);
        branch(mb, x, y, top * 0.85f, r * 0.35f, 5.6f - v, 0.6f, 0.8f, 4, seed + 33);
        mb.jitter(0f);
    }

    /** A bare branch in 3D (azimuth az, elevation el) splitting in two until depth runs out. */
    private static void branch(Mesh3 mb, float x, float y, float z, float w, float az, float el, float len, int depth, int seed) {
        float l = 26 * len + depth * 5;
        float ce = M.cos(el);
        float x2 = x + M.cos(az) * ce * l, y2 = y + M.sin(az) * ce * l, z2 = z + M.sin(el) * l;
        mb.tube(x, y, z, x2, y2, z2, Math.max(0.6f, w), Math.max(0.5f, w * 0.65f), depth > 2 ? 6 : 4, false);
        if (depth <= 1) return;
        float j = hash01(seed + depth * 7);
        branch(mb, x2, y2, z2, w * 0.62f, az - 0.5f - 0.3f * j, el + 0.15f, len * 0.75f, depth - 1, seed * 3 + 1);
        branch(mb, x2, y2, z2, w * 0.62f, az + 0.45f + 0.3f * j, el - 0.1f, len * 0.7f, depth - 1, seed * 5 + 2);
    }

    private static void stump(Mesh3 mb, float x, float y, float r, float h, int v) {
        mb.jitter(0.08f);
        mb.paint(ao(0xFF6D4C33, 0.7f), M0, 0.05f);
        mb.frustum(x, y, -1, r * 1.08f, r, h + 1, 14, false, false);
        for (int k = 0; k < 4; k++) {
            float a = k * 1.6f + v;
            mb.tube(x + M.cos(a) * r * 0.6f, y + M.sin(a) * r * 0.6f, h * 0.5f, x + M.cos(a) * r * 1.5f, y + M.sin(a) * r * 1.5f, -1f,
                    r * 0.3f, r * 0.12f, 5, false);
        }
        mb.jitter(0f);
        // the cut: light wood with rings
        mb.paint(0xFFC9A877, M0, 0.12f);
        mb.disc(x, y, h, r * 0.98f, 14, true);
        mb.paint(0xFFB28E5E, M0, 0.1f);
        mb.disc(x, y, h + 0.15f, r * 0.62f, 14, true);
        mb.paint(0xFFC9A877, M0, 0.1f);
        mb.disc(x, y, h + 0.3f, r * 0.42f, 12, true);
        mb.paint(0xFFA5814F, M0, 0.1f);
        mb.disc(x, y, h + 0.45f, r * 0.12f, 8, true);
    }

    private static void log(Mesh3 mb, Obstacle o, float x, float y) {
        boolean ax = o.hw >= o.hh;
        float len = ax ? o.hw : o.hh, rr = ax ? o.hh : o.hw;
        float dx = ax ? len : 0, dy = ax ? 0 : len;
        mb.jitter(0.08f);
        rod(mb, x - dx, y - dy, rr * 0.92f, x + dx, y + dy, rr * 0.92f, rr, 12, ao(0xFF6B4A30, 0.8f), 0xFFC4A27A, 0.05f);
        mb.jitter(0f);
        // a stub of a branch
        mb.paint(0xFF5E4029, M0, 0.05f);
        mb.tube(x + dx * 0.3f, y + dy * 0.3f, rr * 1.4f, x + dx * 0.3f + (ax ? 6 : 8), y + dy * 0.3f + (ax ? 8 : 6), rr * 2.2f, rr * 0.25f,
                rr * 0.15f, 5, true);
    }

    private static void reeds(Mesh3 mb, float x, float y, float r, float h, int v) {
        mb.sway(0.9f);
        for (int i = 0; i < 16; i++) {
            float a = i * 2.39996f + v;
            float d = r * M.sqrt((i + 0.5f) / 16f);
            float px = x + M.cos(a) * d, py = y + M.sin(a) * d;
            float hh = h * (0.65f + 0.35f * ((i * 7 + v) % 5) / 4f);
            float bx = ((i * 13) % 7 - 3) * 1.6f, by = ((i * 5) % 7 - 3) * 1.4f;
            mb.paint(i % 3 == 0 ? 0xFF7C9A3C : (i % 3 == 1 ? 0xFF5E7E2C : 0xFF8FA84A), LEAF, 0.1f);
            mb.tube(px, py, 0, px + bx, py + by, hh, 1.2f, 0.5f, 3, false);
            if (i % 3 == 0) {
                mb.paint(0xFF5D4030, M0, 0.1f);
                mb.ellipsoid(px + bx * 0.86f, py + by * 0.86f, hh * 0.85f, 2.3f, 2.3f, 5.5f, 6, 4, -1f);
            }
        }
        mb.sway(0f);
    }

    // ------------------------------------------------------------------ farm & wood

    private static void fence(Mesh3 mb, Obstacle o, float x, float y, int wood) {
        boolean alongX = o.hw >= o.hh;
        float len = alongX ? o.hw : o.hh, h = o.height;
        int posts = Math.max(2, Math.round(len * 2 / 34f) + 1);
        mb.jitter(0.07f);
        for (int i = 0; i < posts; i++) {
            float f = -len + 2 * len * i / (posts - 1);
            float px = alongX ? x + f : x, py = alongX ? y : y + f;
            mb.paint(ao(mul(wood, 0.85f), 0.8f), M0, 0.05f);
            mb.box(px - 3.5f, py - 3.5f, 0, px + 3.5f, py + 3.5f, h, false);
            mb.paint(mul(wood, 0.75f), M0, 0.05f);
            mb.face(px - 3.5f, py - 3.5f, h, px + 3.5f, py - 3.5f, h, px, py, h + 3, px - 3.5f, py - 3.5f, h);
        }
        mb.paint(wood, M0, 0.06f);
        for (int k = 0; k < 2; k++) {
            float z = h * (0.38f + 0.4f * k);
            if (alongX) mb.box(x - o.hw, y + 3.5f, z, x + o.hw, y + 5.3f, z + 5, true);
            else mb.box(x + 3.5f, y - o.hh, z, x + 5.3f, y + o.hh, z + 5, true);
        }
        mb.jitter(0f);
    }

    private static void hay(Mesh3 mb, float x, float y, float hw, float hh, float h) {
        mb.jitter(0.12f);
        mb.paint(ao(0xFFD8B65A, 0.85f), M0, 0.04f);
        Struct3.bevelBox(mb, x - hw, y - hh, 0, x + hw, y + hh, h, 2.5f);
        mb.jitter(0f);
        mb.paint(0xFF8D5A2B, M0, 0.1f);
        boolean ax = hw >= hh;
        for (int k = -1; k <= 1; k += 2) {
            if (ax) {
                float px = x + k * hw * 0.45f;
                mb.box(px - 0.8f, y - hh - 0.3f, -0.2f, px + 0.8f, y + hh + 0.3f, h + 0.3f, false);
            } else {
                float py = y + k * hh * 0.45f;
                mb.box(x - hw - 0.3f, py - 0.8f, -0.2f, x + hw + 0.3f, py + 0.8f, h + 0.3f, false);
            }
        }
    }

    private static void hayRoll(Mesh3 mb, float x, float y, float r, float h) {
        mb.jitter(0.12f);
        mb.paint(ao(0xFFD9B458, 0.75f), M0, 0.04f);
        float[] prof = {r * 0.96f, 0f, r, h * 0.12f, r, h * 0.88f, r * 0.94f, h, 0f, h};
        mb.lathe(x, y, 0, prof, 5, 18, true);
        mb.jitter(0f);
        mb.paint(0xFFC9A04A, M0, 0.04f);
        for (int k = 1; k <= 3; k++) {
            mb.paint(k % 2 == 0 ? 0xFFE8C977 : 0xFFC9A04A, M0, 0.04f);
            mb.disc(x, y, h + 0.12f * k, r * (1f - k * 0.24f), 14, true);
        }
        mb.paint(0xFF2E7D32, GL, 0.3f);
        mb.tube(x, y, h * 0.5f - 1.5f, x, y, h * 0.5f + 1.5f, r + 0.4f, r + 0.4f, 18, false);
    }

    private static void barrel(Mesh3 mb, float x, float y, float r, float h, int col) {
        float[] prof = {r * 0.94f, 0f, r, h * 0.06f, r * 1.03f, h * 0.5f, r, h * 0.94f, r * 0.94f, h, 0f, h};
        mb.paint(ao(col, 0.8f), GL, 0.45f);
        mb.lathe(x, y, 0, prof, 6, 16, true);
        mb.paint(mul(col, 0.62f), GL, 0.4f);
        for (int k = 1; k <= 2; k++) mb.tube(x, y, h * k / 3f - 1f, x, y, h * k / 3f + 1f, r * 1.045f, r * 1.045f, 16, false);
        mb.paint(mul(col, 0.75f), GL, 0.4f);
        mb.disc(x, y, h + 0.2f, r * 0.82f, 16, true);
        mb.paint(0xFF424242, MET, 0.6f);
        mb.frustum(x + r * 0.45f, y, h, r * 0.13f, r * 0.11f, 1.2f, 8, true, false);
    }

    private static void cone(Mesh3 mb, float x, float y, float r, float h) {
        mb.paint(0xFF3A3A3A, M0, 0.2f);
        mb.box(x - r * 0.95f, y - r * 0.95f, 0, x + r * 0.95f, y + r * 0.95f, 2.5f, false);
        float rb = r * 0.72f;
        mb.paint(0xFFFF6D00, GL, 0.5f);
        mb.frustum(x, y, 2.5f, rb, rb * 0.58f, (h - 2.5f) * 0.42f, 14, false, false);
        mb.paint(0xFFF5F5F5, GL, 0.6f);
        mb.frustum(x, y, 2.5f + (h - 2.5f) * 0.42f, rb * 0.58f, rb * 0.4f, (h - 2.5f) * 0.18f, 14, false, false);
        mb.paint(0xFFFF6D00, GL, 0.5f);
        mb.frustum(x, y, 2.5f + (h - 2.5f) * 0.6f, rb * 0.4f, rb * 0.08f, (h - 2.5f) * 0.4f, 14, true, false);
    }

    /** A beach ball: segments in the color and white. */
    private static void ball(Mesh3 mb, float x, float y, float r, int col) {
        int seg = 18, rings = 9;
        for (int s = 0; s < 6; s++) {
            mb.paint(s % 2 == 0 ? col : 0xFFF5F5F5, GL, 0.6f);
            int base = mb.vertexCount();
            int k0 = s * 3;
            for (int i = 0; i <= rings; i++) {
                float t = M.PI * i / rings, st = M.sin(t), ct = M.cos(t);
                for (int k = k0; k <= k0 + 3; k++) {
                    float a = k * M.TAU / seg;
                    float nx = st * M.cos(a), ny = st * M.sin(a);
                    mb.vertex(x + nx * r, y + ny * r, r + ct * r, nx, ny, ct);
                }
            }
            for (int i = 0; i < rings; i++) {
                for (int k = 0; k < 3; k++) {
                    int a = base + i * 4 + k, b = a + 4;
                    mb.quadOut(a, b, b + 1, a + 1);
                }
            }
        }
    }

    private static void crate(Mesh3 mb, float x, float y, float hx, float hy, float h) {
        mb.jitter(0.06f);
        plankWalls(mb, x - hx, y - hy, x + hx, y + hy, 0, h, 7, 0xFFB08850, 0.08f, M0, 0.06f);
        mb.paint(0xFFB89058, M0, 0.06f);
        mb.face(x - hx, y - hy, h, x + hx, y - hy, h, x + hx, y + hy, h, x - hx, y + hy, h);
        // frame boards
        mb.paint(0xFF8E6A3C, M0, 0.06f);
        float t = 2.2f;
        mb.box(x - hx - 0.4f, y - hy - 0.4f, 0, x + hx + 0.4f, y + hy + 0.4f, t, false);
        mb.box(x - hx - 0.4f, y - hy - 0.4f, h - t, x + hx + 0.4f, y + hy + 0.4f, h + 0.2f, false);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                float px = x + sx * (hx - t / 2), py = y + sy * (hy - t / 2);
                mb.box(px - t / 2 - 0.4f, py - t / 2 - 0.4f, t, px + t / 2 + 0.4f, py + t / 2 + 0.4f, h - t, false);
            }
        }
        mb.jitter(0f);
    }

    // ------------------------------------------------------------------ construction site

    private static void barricade(Mesh3 mb, Obstacle o, float x, float y) {
        boolean alongX = o.hw >= o.hh;
        float len = alongX ? o.hw : o.hh, h = o.height;
        for (int s = -1; s <= 1; s += 2) {
            float px = alongX ? x + s * len * 0.8f : x, py = alongX ? y : y + s * len * 0.8f;
            mb.paint(0xFFBDBDBD, MET, 0.4f);
            mb.box(px - 2, py - 2, 0, px + 2, py + 2, h, false);
            mb.paint(ao(0xFF616161, 0.7f), M0, 0.2f);
            mb.box(px - (alongX ? 4 : 9), py - (alongX ? 9 : 4), 0, px + (alongX ? 4 : 9), py + (alongX ? 9 : 4), 3, false);
        }
        float z = h * 0.55f;
        int n = Math.max(2, Math.round(len * 2 / 8f));
        for (int k = 0; k < n; k++) {
            float f0 = -len + 2 * len * k / n, f1 = -len + 2 * len * (k + 1) / n;
            mb.paint(k % 2 == 0 ? 0xFFF5F5F5 : 0xFFD32F2F, GL, 0.5f);
            if (alongX) mb.box(x + f0, y - 1.5f, z, x + f1, y + 1.5f, z + 11, k == 0 || k == n - 1);
            else mb.box(x - 1.5f, y + f0, z, x + 1.5f, y + f1, z + 11, k == 0 || k == n - 1);
        }
        // warning lamp
        float lx = x + (alongX ? len * 0.8f : 0), ly = y + (alongX ? 0 : len * 0.8f);
        mb.paint(0xFF424242, M0, 0.2f);
        mb.box(lx - 1.5f, ly - 1.5f, h, lx + 1.5f, ly + 1.5f, h + 2, false);
        mb.paint(0xFFFFB300, LAMP, 0.5f);
        mb.ellipsoid(lx, ly, h + 5, 3.4f, 3.4f, 3.6f, 8, 5, -1f);
    }

    private static void bricks(Mesh3 mb, float x, float y, float hw, float hh, float h) {
        // pallet
        mb.paint(ao(0xFFA1887F, 0.7f), M0, 0.05f);
        mb.box(x - hw - 2, y - hh - 2, 0, x + hw + 2, y + hh + 2, 5, false);
        int rows = 5;
        float rz = (h - 5) / rows;
        for (int k = 0; k < rows; k++) {
            float z0 = 5 + k * rz;
            int col = mul(0xFFB5523B, 0.9f + 0.18f * hash01(k * 7 + Math.round(x)));
            mb.paint(col, M0, 0.08f);
            mb.jitter(0.1f);
            float inset = (k % 2) * 0.6f;
            mb.box(x - hw + inset, y - hh + inset, z0 + 0.4f, x + hw - inset, y + hh - inset, z0 + rz, false);
            mb.jitter(0f);
            mb.paint(0xFFD8CCBE, M0, 0.05f);
            mb.box(x - hw + 0.8f, y - hh + 0.8f, z0, x + hw - 0.8f, y + hh - 0.8f, z0 + 0.45f, false);
        }
    }

    private static void excavator(Mesh3 mb, float x, float y, float hw, float hh) {
        int yel = 0xFFF9A825;
        // crawler tracks with round ends
        for (int s = -1; s <= 1; s += 2) {
            float ty = y + s * hh * 0.62f, tw = hh * 0.3f;
            mb.paint(ao(0xFF2B2B2B, 0.8f), M0, 0.15f);
            mb.box(x - hw + 8, ty - tw, 0, x + hw - 8, ty + tw, 16, false);
            rod(mb, x - hw + 8, ty - tw, 8, x - hw + 8, ty + tw, 8, 8, 12, 0xFF2B2B2B, 0xFF3A3A3A, 0.15f);
            rod(mb, x + hw - 8, ty - tw, 8, x + hw - 8, ty + tw, 8, 8, 12, 0xFF2B2B2B, 0xFF3A3A3A, 0.15f);
            mb.paint(0xFF555555, MET, 0.4f);
            for (float px = x - hw + 14; px < x + hw - 10; px += 12) rod(mb, px, ty - tw - 0.3f, 6, px, ty + tw + 0.3f, 6, 3, 8, 0xFF555555, 0xFF777777, 0.4f);
        }
        // turntable and body
        mb.paint(0xFF333333, MET, 0.3f);
        mb.frustum(x - hw * 0.1f, y, 16, hh * 0.6f, hh * 0.6f, 3, 16, false, false);
        mb.paint(yel, GL, 0.45f);
        Struct3.bevelBox(mb, x - hw * 0.8f, y - hh * 0.85f, 19, x + hw * 0.6f, y + hh * 0.85f, 46, 3);
        mb.paint(0xFF333333, M0, 0.2f);
        mb.box(x - hw * 0.8f - 3, y - hh * 0.8f, 19, x - hw * 0.8f, y + hh * 0.8f, 40, false);
        // cab with windows
        float cx0 = x + hw * 0.25f - hw * 0.28f, cx1 = x + hw * 0.25f + hw * 0.28f, cy0 = y - hh * 0.75f, cy1 = y + hh * 0.15f;
        mb.paint(yel, GL, 0.45f);
        mb.box(cx0, cy0, 46, cx1, cy1, 54, false);
        mb.box(cx0, cy0, 54, cx0 + 2.5f, cy1, 78, false);
        mb.box(cx1 - 2.5f, cy0, 54, cx1, cy1, 78, false);
        mb.box(cx0, cy0, 77, cx1, cy1, 80, false);
        mb.paint(0xFF4FC3F7, GL, 0.9f);
        mb.box(cx0 + 2.5f, cy0 + 0.5f, 54, cx1 - 2.5f, cy1 - 0.5f, 77, false);
        // arm reaching forward (+x), bucket on the ground
        float ay = y + hh * 0.3f, ax0 = x + hw * 0.5f;
        float ax1 = x + hw + 40, az1 = 110, ax2 = x + hw + 70, az2 = 30;
        mb.paint(mul(yel, 0.92f), GL, 0.45f);
        mb.tube(ax0, ay, 40, ax1, ay, az1, 6.5f, 5.5f, 4, true);
        mb.tube(ax1, ay, az1, ax2, ay, az2, 5f, 4.2f, 4, true);
        mb.paint(0xFF9E9E9E, MET, 0.6f);
        mb.tube(ax0 + 4, ay, 30, ax1 - 14, ay, az1 - 8, 2.2f, 2.2f, 8, true);
        mb.paint(0xFF424242, MET, 0.4f);
        mb.box(ax2 - 12, ay - 9, az2 - 22, ax2 + 12, ay + 9, az2 + 4, false);
        mb.paint(0xFF616161, MET, 0.5f);
        for (int k = 0; k < 4; k++) {
            float ty = ay - 7 + k * 4.6f;
            mb.box(ax2 + 10, ty - 1, az2 - 24, ax2 + 14, ty + 1, az2 - 18, false);
        }
    }

    private static void mixer(Mesh3 mb, float x, float y, float r) {
        mb.paint(ao(0xFF616161, 0.8f), MET, 0.3f);
        mb.box(x - r * 0.9f, y - r * 0.5f, 8, x + r * 0.9f, y + r * 0.5f, 18, false);
        for (int s = -1; s <= 1; s += 2) {
            for (int e = -1; e <= 1; e += 2) wheelY(mb, x + e * r * 0.55f, y + s * r * 0.5f, 9, 9, 5, 0xFF9E9E9E);
        }
        // drum on a slant
        mb.push();
        mb.translate(x, y, 42);
        mb.rotY(-0.25f);
        mb.paint(0xFFEF6C00, GL, 0.55f);
        mb.ellipsoid(0, 0, 0, r * 0.85f, r * 0.7f, 22, 16, 9, -1f);
        mb.paint(0xFFF5F5F5, GL, 0.5f);
        for (int k = -1; k <= 1; k += 2) mb.tube(k * r * 0.35f - 1.5f, 0, 0, k * r * 0.35f + 1.5f, 0, 0, r * 0.66f * 1.02f, r * 0.66f * 1.02f, 16, false);
        mb.paint(0xFF263238, M0, 0.2f);
        mb.tube(r * 0.8f, 0, 4, r * 0.98f, 0, 10, 6, 4.5f, 10, true);
        mb.pop();
        mb.paint(0xFF455A64, MET, 0.4f);
        mb.box(x + r * 0.6f, y - r * 0.4f, 18, x + r * 0.9f, y + r * 0.4f, 46, false);
    }

    private static void container(Mesh3 mb, float x, float y, float hw, float hh, float h, int col) {
        mb.paint(ao(col, 0.85f), MET, 0.35f);
        mb.box(x - hw, y - hh, 0, x + hw, y + hh, h, false);
        // corrugation on the long sides
        boolean ax = hw >= hh;
        mb.paint(mul(col, 0.82f), MET, 0.35f);
        if (ax) {
            for (float px = x - hw + 6; px < x + hw - 3; px += 7) {
                mb.box(px - 1.4f, y + hh, 3, px + 1.4f, y + hh + 1f, h - 3, false);
                mb.box(px - 1.4f, y - hh - 1f, 3, px + 1.4f, y - hh, h - 3, false);
            }
        } else {
            for (float py = y - hh + 6; py < y + hh - 3; py += 7) {
                mb.box(x + hw, py - 1.4f, 3, x + hw + 1f, py + 1.4f, h - 3, false);
                mb.box(x - hw - 1f, py - 1.4f, 3, x - hw, py + 1.4f, h - 3, false);
            }
        }
        // corner posts and door bars
        mb.paint(mul(col, 0.65f), MET, 0.4f);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                float px = x + sx * (hw - 1.5f), py = y + sy * (hh - 1.5f);
                mb.box(px - 2, py - 2, 0, px + 2, py + 2, h + 0.5f, false);
            }
        }
        mb.paint(0xFFB0BEC5, MET, 0.6f);
        for (int k = 0; k < 4; k++) {
            float f = -0.6f + k * 0.4f;
            if (ax) mb.box(x + hw, y + f * hh - 0.6f, 4, x + hw + 1.2f, y + f * hh + 0.6f, h - 4, false);
            else mb.box(x + f * hw - 0.6f, y + hh, 4, x + f * hw + 0.6f, y + hh + 1.2f, h - 4, false);
        }
    }

    private static void crane(Mesh3 mb, float x, float y, float h) {
        int yel = 0xFFF9A825;
        mb.paint(ao(0xFF9E9E9E, 0.7f), M0, 0.1f);
        mb.jitter(0.06f);
        mb.box(x - 34, y - 34, 0, x + 34, y + 34, 24, false);
        mb.jitter(0f);
        // lattice tower: four chords and zig-zag braces on each face
        float m = 9;
        mb.paint(yel, GL, 0.4f);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) mb.box(x + sx * m - 1.4f, y + sy * m - 1.4f, 24, x + sx * m + 1.4f, y + sy * m + 1.4f, h, false);
        }
        int seg = 16;
        float step = (h - 24) / seg;
        for (int k = 0; k < seg; k++) {
            float z0 = 24 + k * step, z1 = z0 + step;
            mb.tube(x - m, y + m, z0, x + m, y + m, z1, 0.8f, 0.8f, 4, false);
            mb.tube(x + m, y - m, z0, x - m, y - m, z1, 0.8f, 0.8f, 4, false);
            mb.tube(x + m, y + m, z0, x + m, y - m, z1, 0.8f, 0.8f, 4, false);
            mb.tube(x - m, y - m, z0, x - m, y + m, z1, 0.8f, 0.8f, 4, false);
        }
        // jib (+x) and counter-jib (-x) as triangular lattices
        float jz = h;
        jib(mb, x - 6, x + 180, y, jz, 6, 9);
        jib(mb, x - 92, x - 6, y, jz, 7, 7);
        mb.paint(0xFF757575, M0, 0.1f);
        mb.box(x - 90, y - 9, jz - 14, x - 66, y + 9, jz + 1, false);
        // cab and the peak with stay cables
        mb.paint(0xFF455A64, GL, 0.4f);
        mb.box(x + 6 - 12, y - 6 - 9 - 9, jz - 4, x + 6 + 12, y - 6, jz + 12, false);
        mb.paint(0xFF90CAF9, GL, 0.9f);
        mb.box(x + 6 + 11, y - 23, jz, x + 6 + 12.5f, y - 7, jz + 10, false);
        mb.paint(yel, GL, 0.4f);
        sqFrustum(mb, x, y, jz + 9, 6, 2, 34);
        mb.paint(0xFF424242, MET, 0.5f);
        mb.tube(x, y, jz + 42, x + 170, y, jz + 9, 0.7f, 0.7f, 4, false);
        mb.tube(x, y, jz + 42, x - 80, y, jz + 9, 0.7f, 0.7f, 4, false);
        // trolley, cable, hook block
        mb.box(x + 144, y - 7, jz - 4, x + 156, y + 7, jz, false);
        mb.tube(x + 150, y, jz - 4, x + 150, y, jz - 90, 0.5f, 0.5f, 4, false);
        mb.paint(0xFFE53935, GL, 0.5f);
        mb.box(x + 144, y - 6, jz - 100, x + 156, y + 6, jz - 90, false);
        mb.paint(0xFF616161, MET, 0.5f);
        mb.tube(x + 150, y, jz - 100, x + 150, y, jz - 108, 1.6f, 0.6f, 6, false);
    }

    /** A triangular lattice girder along x from xa to xb at height z. */
    private static void jib(Mesh3 mb, float xa, float xb, float y, float z, float hwid, float hgt) {
        mb.paint(0xFFF9A825, GL, 0.4f);
        mb.tube(xa, y - hwid, z, xb, y - hwid, z, 1.2f, 1.2f, 4, true);
        mb.tube(xa, y + hwid, z, xb, y + hwid, z, 1.2f, 1.2f, 4, true);
        mb.tube(xa, y, z + hgt, xb, y, z + hgt * 0.6f, 1.2f, 1.2f, 4, true);
        int n = Math.max(2, Math.round((xb - xa) / 12f));
        for (int k = 0; k < n; k++) {
            float f0 = xa + (xb - xa) * k / n, f1 = xa + (xb - xa) * (k + 1) / n;
            float zt0 = z + hgt * (1f - 0.4f * k / n), zt1 = z + hgt * (1f - 0.4f * (k + 1) / n);
            mb.tube(f0, y - hwid, z, f1, y, zt1, 0.6f, 0.6f, 3, false);
            mb.tube(f0, y + hwid, z, f1, y, zt1, 0.6f, 0.6f, 3, false);
            mb.tube(f1, y - hwid, z, f1, y + hwid, z, 0.6f, 0.6f, 3, false);
            if (k == 0) mb.tube(f0, y, zt0, f0, y, z, 0.6f, 0.6f, 3, false);
        }
    }

    private static void sign(Mesh3 mb, float x, float y, float h) {
        mb.paint(0xFF9E9E9E, MET, 0.5f);
        mb.frustum(x, y, 0, 1.6f, 1.6f, h * 0.8f, 8, true, false);
        mb.paint(ao(0xFF555555, 0.7f), M0, 0.2f);
        mb.box(x - 6, y - 6, 0, x + 6, y + 6, 2.5f, false);
        // triangular plate facing +y (the camera), white with a red border, symbol
        float cz = h * 0.78f, t = 0.8f;
        float yf = y + 1.8f;
        mb.paint(0xFFD32F2F, GL, 0.5f);
        triPlate(mb, x, yf, cz, 18, t);
        mb.paint(0xFFFFFFFF, GL, 0.5f);
        triPlate(mb, x, yf + t + 0.05f, cz - 1.5f, 11.5f, 0.15f);
        mb.paint(0xFF212121, M0, 0.2f);
        mb.box(x - 2.5f, yf + t + 0.2f, cz - 6, x - 0.5f, yf + t + 0.5f, cz + 2, false);
        mb.box(x + 0.5f, yf + t + 0.2f, cz - 6, x + 2.5f, yf + t + 0.5f, cz - 1, false);
        mb.paint(0xFF707070, M0, 0.2f);
        triPlate(mb, x, y + 1.7f, cz, 18, -0.1f);
    }

    /** An upright triangle plate (point up) of size s in the x-z plane at y, t thick towards +y. */
    private static void triPlate(Mesh3 mb, float x, float y, float cz, float s, float t) {
        float zb = cz - s * 0.6f, zt = cz + s * 0.9f;
        float y1 = y + t;
        if (t > 0) {
            mb.face3(x - s, y1, zb, x, y1, zt, x + s, y1, zb);
            mb.face(x + s, y, zb, x - s, y, zb, x - s, y1, zb, x + s, y1, zb);
            mb.face(x, y, zt, x + s, y, zb, x + s, y1, zb, x, y1, zt);
            mb.face(x - s, y, zb, x, y, zt, x, y1, zt, x - s, y1, zb);
        } else {
            mb.face3(x + s, y, zb, x, y, zt, x - s, y, zb);
        }
    }

    private static void pipes(Mesh3 mb, Obstacle o, float x, float y) {
        boolean ax = o.hw >= o.hh;
        float len = ax ? o.hw : o.hh, rr = (ax ? o.hh : o.hw) / 2.1f;
        for (int k = 0; k < 3; k++) {
            float off = k == 2 ? 0 : (k == 0 ? -rr : rr);
            float z = (k == 2 ? rr * 1.7f : 0) + rr;
            float x0 = ax ? x - len : x + off, x1 = ax ? x + len : x + off, y0 = ax ? y + off : y - len, y1 = ax ? y + off : y + len;
            mb.jitter(0.06f);
            mb.paint(ao(0xFFA8A49A, k == 2 ? 1f : 0.8f), M0, 0.08f);
            mb.tube(x0, y0, z, x1, y1, z, rr, rr, 14, false);
            mb.jitter(0f);
            float dx = (x1 - x0) / (2 * len), dy = (y1 - y0) / (2 * len);
            mb.paint(0xFF9A968C, M0, 0.08f);
            discAxis(mb, x1, y1, z, dx, dy, 0, rr, 14);
            discAxis(mb, x0, y0, z, -dx, -dy, 0, rr, 14);
            mb.paint(0xFF3A3834, M0, 0f);
            discAxis(mb, x1 + dx * 0.2f, y1 + dy * 0.2f, z, dx, dy, 0, rr * 0.72f, 14);
            discAxis(mb, x0 - dx * 0.2f, y0 - dy * 0.2f, z, -dx, -dy, 0, rr * 0.72f, 14);
        }
    }

    // ------------------------------------------------------------------ farm

    private static void tractor(Mesh3 mb, Obstacle o, float x, float y, int body) {
        boolean ax = o.hw >= o.hh;
        float L = ax ? o.hw : o.hh, W = ax ? o.hh : o.hw;
        float dir = o.variant == 2 ? -1 : 1;
        mb.push();
        // local frame: forward along +x
        if (ax) mb.basis(x, y, 0, dir, 0, 0, 0, dir, 0, 0, 0, 1);
        else mb.basis(x, y, 0, 0, dir, 0, -dir, 0, 0, 0, 0, 1);
        float rx = -L * 0.45f, fx = L * 0.6f;
        wheelY(mb, rx, -W * 0.8f, 26, 26, 12, 0xFFFFC107);
        wheelY(mb, rx, W * 0.8f, 26, 26, 12, 0xFFFFC107);
        wheelY(mb, fx, -W * 0.65f, 15, 15, 9, 0xFFFFC107);
        wheelY(mb, fx, W * 0.65f, 15, 15, 9, 0xFFFFC107);
        // hood and body
        mb.paint(body, GL, 0.55f);
        Struct3.bevelBox(mb, -L * 0.35f, -W * 0.45f, 16, L * 0.75f, W * 0.45f, 40, 3);
        mb.paint(0xFF263238, M0, 0.2f);
        mb.box(L * 0.75f, -W * 0.35f, 18, L * 0.78f, W * 0.35f, 36, false);
        // fenders over the big wheels
        mb.paint(mul(body, 0.85f), GL, 0.5f);
        for (int s = -1; s <= 1; s += 2) mb.box(rx - 24, s * W * 0.8f - 7, 46, rx + 24, s * W * 0.8f + 7, 49, false);
        // cab: posts, glass, roof
        float c0 = rx - 16, c1 = rx + 18, cw = W * 0.6f;
        mb.paint(0xFF263238, M0, 0.3f);
        for (int sx = 0; sx < 2; sx++) {
            for (int sy = -1; sy <= 1; sy += 2) {
                float px = sx == 0 ? c0 : c1, py = sy * cw;
                mb.box(px - 1.5f, py - 1.5f, 40, px + 1.5f, py + 1.5f, 76, false);
            }
        }
        mb.paint(0xFF90CAF9, GL, 0.95f);
        mb.box(c0 + 1, -cw + 1, 44, c1 - 1, cw - 1, 74, false);
        mb.paint(body, GL, 0.55f);
        Struct3.bevelBox(mb, c0 - 4, -cw - 4, 76, c1 + 4, cw + 4, 80, 1.5f);
        // exhaust and headlights
        mb.paint(0xFF37474F, MET, 0.6f);
        mb.tube(L * 0.5f, -W * 0.25f, 40, L * 0.5f, -W * 0.25f, 66, 1.8f, 1.8f, 8, true);
        mb.paint(0xFFFFF59D, LAMP, 0.6f);
        mb.box(L * 0.77f, -W * 0.32f, 30, L * 0.79f, -W * 0.18f, 35, false);
        mb.box(L * 0.77f, W * 0.18f, 30, L * 0.79f, W * 0.32f, 35, false);
        mb.pop();
    }

    private static void trough(Mesh3 mb, float x, float y, float hw, float hh, float h) {
        mb.jitter(0.06f);
        plankWalls(mb, x - hw, y - hh, x + hw, y + hh, 0, h, 8, ao(0xFF8A6A48, 0.85f), 0.07f, M0, 0.05f);
        mb.paint(0xFF7A5C3D, M0, 0.05f);
        float t = 2.5f;
        mb.face(x - hw, y - hh, h, x + hw, y - hh, h, x + hw - t, y - hh + t, h, x - hw + t, y - hh + t, h);
        mb.face(x + hw, y + hh, h, x - hw, y + hh, h, x - hw + t, y + hh - t, h, x + hw - t, y + hh - t, h);
        mb.face(x + hw, y - hh, h, x + hw, y + hh, h, x + hw - t, y + hh - t, h, x + hw - t, y - hh + t, h);
        mb.face(x - hw, y + hh, h, x - hw, y - hh, h, x - hw + t, y - hh + t, h, x - hw + t, y + hh - t, h);
        mb.jitter(0f);
        mb.paint(0xFF4F86A8, GL, 0.95f);
        mb.face(x - hw + t, y - hh + t, h - 3, x + hw - t, y - hh + t, h - 3, x + hw - t, y + hh - t, h - 3, x - hw + t, y + hh - t, h - 3);
        mb.paint(0xFF5A4530, M0, 0.05f);
        mb.face(x - hw + t, y + hh - t, h - 3, x + hw - t, y + hh - t, h - 3, x + hw - t, y + hh - t, h, x - hw + t, y + hh - t, h);
        mb.face(x + hw - t, y - hh + t, h - 3, x - hw + t, y - hh + t, h - 3, x - hw + t, y - hh + t, h, x + hw - t, y - hh + t, h);
    }

    private static void barn(Mesh3 mb, float x, float y, float hw, float hh, float height) {
        float h = height * 0.55f;
        mb.jitter(0.05f);
        plankWalls(mb, x - hw, y - hh, x + hw, y + hh, 0, h, 12, ao(0xFFA8332A, 0.85f), 0.07f, M0, 0.08f);
        mb.jitter(0f);
        // white corner boards and a base course
        mb.paint(0xFFF0EEE8, M0, 0.1f);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                float px = x + sx * hw, py = y + sy * hh;
                mb.box(px - 2.5f, py - 2.5f, 0, px + 2.5f, py + 2.5f, h, false);
            }
        }
        mb.paint(ao(0xFF6E6A62, 0.6f), M0, 0.05f);
        mb.box(x - hw - 1, y - hh - 1, 0, x + hw + 1, y + hh + 1, 6, false);
        // big door on the +y side with a white frame and cross braces
        float dw = Math.min(hw * 0.35f, 60), dz = h * 0.78f, dy = y + hh;
        mb.paint(0xFF7E241D, M0, 0.1f);
        mb.box(x - dw, dy, 6, x + dw, dy + 1.2f, dz, false);
        mb.paint(0xFFF5F5F5, M0, 0.15f);
        mb.box(x - dw - 2, dy + 1.2f, 6, x - dw + 1, dy + 2.6f, dz + 2, false);
        mb.box(x + dw - 1, dy + 1.2f, 6, x + dw + 2, dy + 2.6f, dz + 2, false);
        mb.box(x - dw - 2, dy + 1.2f, dz - 1, x + dw + 2, dy + 2.6f, dz + 2, false);
        mb.box(x - 1, dy + 1.2f, 6, x + 1, dy + 2.6f, dz, false);
        mb.tube(x - dw + 1, dy + 1.9f, 8, x - 1, dy + 1.9f, dz - 2, 1.1f, 1.1f, 4, false);
        mb.tube(x + 1, dy + 1.9f, 8, x + dw - 1, dy + 1.9f, dz - 2, 1.1f, 1.1f, 4, false);
        // hay loft window in the gable
        gable(mb, x - hw, y - hh, x + hw, y + hh, h, height * 0.45f, 7, 0xFF5D4037, ao(0xFFA8332A, 0.9f));
        mb.paint(0xFFF5F5F5, M0, 0.1f);
        mb.box(x + hw, y - 8, h + 6, x + hw + 1.2f, y + 8, h + 22, false);
        mb.paint(0xFF2B1D12, M0, 0f);
        mb.box(x + hw + 0.2f, y - 6, h + 8, x + hw + 1.4f, y + 6, h + 20, false);
    }

    private static void scarecrow(Mesh3 mb, float x, float y, float h, int v) {
        mb.paint(0xFF6D4C33, M0, 0.05f);
        mb.box(x - 1.8f, y - 1.8f, 0, x + 1.8f, y + 1.8f, h * 0.85f, false);
        mb.tube(x - 28, y, h * 0.62f, x + 28, y, h * 0.62f, 1.6f, 1.6f, 5, true);
        int shirt = v == 1 ? 0xFF1565C0 : 0xFFC62828;
        mb.sway(0.06f);
        mb.paint(shirt, M0, 0.12f);
        mb.jitter(0.08f);
        mb.face(x - 22, y + 4, h * 0.66f, x - 12, y + 4, h * 0.3f, x + 12, y + 4, h * 0.3f, x + 22, y + 4, h * 0.66f);
        mb.face(x + 22, y - 4, h * 0.66f, x + 12, y - 4, h * 0.3f, x - 12, y - 4, h * 0.3f, x - 22, y - 4, h * 0.66f);
        mb.face(x - 22, y - 4, h * 0.66f, x - 22, y + 4, h * 0.66f, x + 22, y + 4, h * 0.66f, x + 22, y - 4, h * 0.66f);
        mb.face(x - 12, y + 4, h * 0.3f, x - 12, y - 4, h * 0.3f, x + 12, y - 4, h * 0.3f, x + 12, y + 4, h * 0.3f);
        mb.face(x - 22, y - 4, h * 0.66f, x - 12, y - 4, h * 0.3f, x - 12, y + 4, h * 0.3f, x - 22, y + 4, h * 0.66f);
        mb.face(x + 22, y + 4, h * 0.66f, x + 12, y + 4, h * 0.3f, x + 12, y - 4, h * 0.3f, x + 22, y - 4, h * 0.66f);
        mb.jitter(0f);
        // straw hands, head and hat
        mb.paint(0xFFE6C66B, LEAF, 0.05f);
        mb.tube(x - 27, y, h * 0.62f, x - 33, y, h * 0.52f, 2.4f, 0.6f, 5, false);
        mb.tube(x + 27, y, h * 0.62f, x + 33, y, h * 0.52f, 2.4f, 0.6f, 5, false);
        mb.paint(0xFFE8D7A8, M0, 0.08f);
        mb.ellipsoid(x, y, h * 0.78f, 8, 8, 8.5f, 10, 6, -1f);
        mb.paint(0xFF263238, M0, 0f);
        mb.ellipsoid(x - 2.6f, y + 7.4f, h * 0.8f, 1.1f, 0.6f, 1.1f, 5, 3, -1f);
        mb.ellipsoid(x + 2.6f, y + 7.4f, h * 0.8f, 1.1f, 0.6f, 1.1f, 5, 3, -1f);
        mb.paint(0xFF8D6E3F, M0, 0.08f);
        mb.frustum(x, y, h * 0.85f, 15, 14, 1.2f, 14, true, true);
        mb.frustum(x, y, h * 0.85f + 1.2f, 8, 6.5f, 8, 12, true, false);
        mb.sway(0f);
    }

    private static void milkCan(Mesh3 mb, float x, float y, float r, float h) {
        float[] prof = {r * 0.95f, 0f, r, h * 0.05f, r, h * 0.66f, r * 0.62f, h * 0.84f, r * 0.55f, h * 0.9f, 0f, h * 0.9f};
        mb.paint(ao(0xFFB0BEC5, 0.8f), MET, 0.75f);
        mb.lathe(x, y, 0, prof, 6, 16, true);
        mb.paint(0xFF90A4AE, MET, 0.7f);
        mb.frustum(x, y, h * 0.88f, r * 0.64f, r * 0.6f, h * 0.12f, 14, true, false);
        mb.paint(0xFF78909C, MET, 0.6f);
        for (int s = -1; s <= 1; s += 2) mb.tube(x + s * r * 0.98f, y - 2.5f, h * 0.72f, x + s * r * 0.98f, y + 2.5f, h * 0.72f, 1.2f, 1.2f, 6, true);
    }

    private static void well(Mesh3 mb, float x, float y, float r, float h) {
        float hw = h * 0.4f;
        mb.jitter(0.12f);
        mb.paint(ao(0xFF8D8A84, 0.75f), M0, 0.1f);
        float[] prof = {r, 0f, r, hw, r * 0.78f, hw, r * 0.78f, hw - 6};
        mb.lathe(x, y, 0, prof, 4, 18, false);
        mb.jitter(0f);
        mb.paint(0xFF1E2A2E, GL, 0.9f);
        mb.disc(x, y, hw - 6, r * 0.78f, 18, true);
        mb.paint(0xFF6D4C33, M0, 0.05f);
        for (int s = -1; s <= 1; s += 2) mb.box(x + s * r * 0.9f - 2.5f, y - 2.5f, 0, x + s * r * 0.9f + 2.5f, y + 2.5f, h * 0.85f, false);
        mb.paint(0xFF5D4037, M0, 0.05f);
        mb.tube(x - r * 0.9f, y, h * 0.62f, x + r * 0.9f, y, h * 0.62f, 2.2f, 2.2f, 8, true);
        mb.paint(0xFF9E9E9E, MET, 0.5f);
        mb.tube(x, y, h * 0.62f, x, y, hw + 4, 0.4f, 0.4f, 4, false);
        mb.paint(0xFF795548, M0, 0.1f);
        mb.frustum(x, y, hw + 2, 3.5f, 4.5f, 6, 10, true, true);
        gable(mb, x - r * 1.15f, y - r * 0.6f, x + r * 1.15f, y + r * 0.6f, h * 0.8f, h * 0.3f, 3, 0xFF7B4B2A, 0xFF7B4B2A);
    }

    // ------------------------------------------------------------------ backyard

    private static void gnome(Mesh3 mb, float x, float y, float r, float h, int v, int c) {
        int coat = c != 0 ? c : (v == 0 ? 0xFF1E88E5 : (v == 1 ? 0xFF43A047 : 0xFF8E24AA));
        mb.paint(0xFF5D4037, GL, 0.4f);
        mb.ellipsoid(x - r * 0.3f, y + 1, 2, r * 0.28f, r * 0.38f, 3, 8, 4, -1f);
        mb.ellipsoid(x + r * 0.3f, y + 1, 2, r * 0.28f, r * 0.38f, 3, 8, 4, -1f);
        mb.paint(coat, GL, 0.55f);
        mb.frustum(x, y, 3, r * 0.75f, r * 0.5f, h * 0.42f, 14, false, false);
        mb.paint(0xFF3E2723, GL, 0.5f);
        mb.frustum(x, y, h * 0.3f, r * 0.63f, r * 0.6f, 2.5f, 14, false, false);
        mb.paint(0xFFFFD54F, MET, 0.7f);
        mb.box(x - 1.5f, y + r * 0.58f, h * 0.3f, x + 1.5f, y + r * 0.66f, h * 0.3f + 2.5f, false);
        mb.paint(coat, GL, 0.55f);
        mb.tube(x - r * 0.5f, y, h * 0.4f, x - r * 0.75f, y + r * 0.4f, h * 0.22f, 1.8f, 1.5f, 6, true);
        mb.tube(x + r * 0.5f, y, h * 0.4f, x + r * 0.75f, y + r * 0.4f, h * 0.22f, 1.8f, 1.5f, 6, true);
        mb.paint(0xFFFFCCBC, GL, 0.4f);
        mb.ellipsoid(x, y, h * 0.58f, r * 0.42f, r * 0.42f, r * 0.42f, 12, 7, -1f);
        mb.paint(0xFFE57373, GL, 0.5f);
        mb.ellipsoid(x, y + r * 0.42f, h * 0.57f, r * 0.11f, r * 0.11f, r * 0.11f, 6, 4, -1f);
        // beard
        mb.paint(0xFFF5F5F5, M0, 0.2f);
        mb.push();
        mb.translate(x, y + r * 0.25f, h * 0.52f);
        mb.rotX(-2.6f);
        mb.frustum(0, 0, 0, r * 0.38f, 0.3f, r * 0.75f, 10, false, true);
        mb.pop();
        mb.paint(0xFFD32F2F, GL, 0.5f);
        mb.frustum(x, y, h * 0.64f, r * 0.48f, 0.4f, h * 0.36f, 14, false, true);
    }

    private static void doghouse(Mesh3 mb, float x, float y, float hw, float hh, float height) {
        float h = height * 0.6f;
        mb.jitter(0.05f);
        int wall = ao(0xFFB5793F, 0.85f);
        // horizontal boards: shade per course
        int rows = 5;
        for (int k = 0; k < rows; k++) {
            float z0 = h * k / rows, z1 = h * (k + 1) / rows;
            mb.paint(mul(wall, 0.94f + 0.12f * hash01(k * 3 + 1)), M0, 0.06f);
            mb.box(x - hw, y - hh, z0, x + hw, y + hh, z1, false);
        }
        mb.jitter(0f);
        // arched door on +y
        float dw = hw * 0.38f;
        mb.paint(0xFF1C130C, M0, 0f);
        mb.box(x - dw, y + hh, 0, x + dw, y + hh + 0.3f, h * 0.55f, false);
        frame(mb, x, y + hh + 0.3f, h * 0.55f, 0, 1, 0);
        mb.ellipsoid(0, 0, 0, dw, dw, 0.15f, 12, 2, 0f);
        mb.pop();
        gable(mb, x - hw, y - hh, x + hw, y + hh, h, height * 0.42f, 5, 0xFFB23A2E, wall);
        mb.paint(0xFFF5F5F5, M0, 0.2f);
        mb.box(x - 9, y + hh, h * 0.82f, x + 9, y + hh + 0.8f, h * 0.95f, false);
        mb.paint(0xFF5D4037, M0, 0.1f);
        mb.box(x - 6, y + hh + 0.8f, h * 0.87f, x + 6, y + hh + 1f, h * 0.9f, false);
    }

    private static void pot(Mesh3 mb, float x, float y, float r, float h, int v) {
        float[] prof = {r * 0.72f, 0f, r, h * 0.55f, r * 1.06f, h * 0.55f, r * 1.06f, h * 0.55f + 4, r * 0.92f, h * 0.55f + 4};
        mb.paint(ao(0xFFC4683B, 0.85f), M0, 0.15f);
        mb.lathe(x, y, 0, prof, 5, 16, false);
        mb.paint(0xFF4E342E, M0, 0f);
        mb.disc(x, y, h * 0.55f + 2, r * 0.92f, 14, true);
        int leaf = 0xFF4C8A2A;
        mb.sway(0.15f);
        mb.jitter(0.12f);
        for (int i = 0; i < 6; i++) {
            float a = i * 1.26f + v;
            mb.paint(ao(leaf, 0.8f + 0.2f * (i % 2)), LEAF, 0.1f);
            mb.ellipsoid(x + M.cos(a) * r * 0.45f, y + M.sin(a) * r * 0.4f, h * 0.75f + (i % 2) * 6, r * 0.45f, r * 0.45f, r * 0.4f, 8, 4,
                    -1f);
        }
        mb.jitter(0f);
        int fl = v == 0 ? 0xFFE91E63 : (v == 1 ? 0xFFFFEB3B : 0xFFFF7043);
        for (int i = 0; i < 6; i++) {
            float a = i * 1.05f + v * 0.5f;
            mb.paint(fl, GL, 0.3f);
            float fr = r * 0.17f;
            mb.ellipsoid(x + M.cos(a) * r * 0.55f, y + M.sin(a) * r * 0.5f, h * 0.95f + (i % 3) * 3, fr, fr, fr * 0.6f, 7, 3, -1f);
            mb.paint(0xFFFFF59D, M0, 0.2f);
            mb.disc(x + M.cos(a) * r * 0.55f, y + M.sin(a) * r * 0.5f, h * 0.95f + (i % 3) * 3 + fr * 0.62f, fr * 0.35f, 6, true);
        }
        mb.sway(0f);
    }

    private static void birdbath(Mesh3 mb, float x, float y, float r, float h) {
        float[] ped = {r * 0.5f, 0f, r * 0.5f, 3f, r * 0.28f, 6f, r * 0.25f, h * 0.7f, r * 0.4f, h * 0.76f};
        mb.jitter(0.06f);
        mb.paint(ao(0xFFB0A898, 0.8f), M0, 0.15f);
        mb.lathe(x, y, 0, ped, 5, 14, true);
        float[] bowl = {r * 0.4f, h * 0.75f, r, h * 0.97f, r * 1.02f, h, r * 0.9f, h, r * 0.9f, h - 2};
        mb.paint(0xFFC8C0B0, M0, 0.15f);
        mb.lathe(x, y, 0, bowl, 5, 18, true);
        mb.jitter(0f);
        mb.paint(0xFF6FA8C8, GL, 0.95f);
        mb.disc(x, y, h - 2, r * 0.9f, 18, true);
    }

    private static void shed(Mesh3 mb, float x, float y, float hw, float hh, float height) {
        float h = height * 0.62f;
        mb.jitter(0.05f);
        plankWalls(mb, x - hw, y - hh, x + hw, y + hh, 0, h, 9, ao(0xFF8D6E4F, 0.85f), 0.07f, M0, 0.06f);
        mb.jitter(0f);
        float fy = y + hh;
        mb.paint(0xFF5D4037, M0, 0.1f);
        mb.box(x - 20, fy, 0, x + 20, fy + 1.2f, h * 0.8f, false);
        mb.paint(0xFFFFE082, MET, 0.8f);
        mb.ellipsoid(x + 14, fy + 1.6f, h * 0.4f, 1.6f, 1f, 1.6f, 6, 3, -1f);
        mb.paint(0xFFEEEEEE, M0, 0.1f);
        mb.box(x + hw * 0.45f - 1.5f, fy, h * 0.42f, x + hw * 0.8f + 1.5f, fy + 1f, h * 0.78f, false);
        mb.paint(0xFF90CAF9, GL, 0.95f);
        mb.box(x + hw * 0.45f, fy + 0.6f, h * 0.45f, x + hw * 0.8f, fy + 1.3f, h * 0.75f, false);
        gable(mb, x - hw, y - hh, x + hw, y + hh, h, height * 0.38f, 9, 0xFF455A64, ao(0xFF8D6E4F, 0.9f));
    }

    private static void hedge(Mesh3 mb, float x, float y, float hw, float hh, float h) {
        mb.jitter(0.14f);
        mb.paint(ao(0xFF3D6E2A, 0.7f), LEAF, 0.06f);
        mb.box(x - hw, y - hh, 0, x + hw, y + hh, h - 4, false);
        mb.sway(0.04f);
        boolean ax = hw >= hh;
        float len = ax ? hw : hh, wid = ax ? hh : hw;
        for (float f = -len + 7; f <= len - 4; f += 11) {
            float px = ax ? x + f : x, py = ax ? y : y + f;
            for (int s = -1; s <= 1; s += 2) {
                float qx = ax ? px : px + s * wid * 0.45f, qy = ax ? py + s * wid * 0.45f : py;
                mb.paint(ao(s < 0 ? 0xFF4C8A2A : 0xFF467F28, 0.95f), LEAF, 0.08f);
                mb.ellipsoid(qx, qy, h - 5, 8.5f, 8.5f, 7, 8, 4, -1f);
            }
        }
        mb.sway(0f);
        mb.jitter(0f);
    }

    private static void grill(Mesh3 mb, float x, float y, float r, float h) {
        mb.paint(0xFF424242, MET, 0.5f);
        for (int k = 0; k < 3; k++) {
            float a = k * 2.1f + 0.4f;
            mb.tube(x + M.cos(a) * r * 0.85f, y + M.sin(a) * r * 0.85f, 0, x + M.cos(a) * r * 0.3f, y + M.sin(a) * r * 0.3f, h * 0.55f,
                    1.3f, 1.3f, 5, true);
        }
        mb.paint(0xFF263238, GL, 0.75f);
        mb.ellipsoid(x, y, h * 0.62f, r, r, r * 0.6f, 16, 8, -1f);
        mb.paint(0xFF9E9E9E, MET, 0.7f);
        mb.tube(x - 3, y, h * 0.62f + r * 0.6f + 1, x + 3, y, h * 0.62f + r * 0.6f + 1, 1.2f, 1.2f, 6, true);
        mb.tube(x - r, y, h * 0.62f, x + r, y, h * 0.62f, r * 1.01f, r * 1.01f, 16, false);
    }

    private static void pool(Mesh3 mb, float x, float y, float r, float h) {
        // inflatable rim: two stacked rings
        float[] rim = {r - 7, 0f, r, 0f, r + 1.5f, h * 0.5f, r, h, r - 7, h, r - 7, 0f};
        mb.paint(0xFF29B6F6, GL, 0.7f);
        mb.lathe(x, y, 0, rim, 6, 24, true);
        mb.paint(0xFFE1F5FE, GL, 0.6f);
        mb.tube(x, y, h * 0.48f, x, y, h * 0.52f, r + 1.6f, r + 1.6f, 24, false);
        mb.paint(0xFF4FC3F7, GL, 1f);
        mb.disc(x, y, h * 0.7f, r - 6.5f, 24, true);
        // floating ring
        float[] tor = new float[17 * 2];
        for (int k = 0; k <= 16; k++) {
            float a = -M.PI / 2 + k * M.TAU / 16;
            tor[k * 2] = r * 0.18f + M.cos(a) * 2.6f;
            tor[k * 2 + 1] = M.sin(a) * 2.6f;
        }
        mb.paint(0xFFFF7043, GL, 0.7f);
        mb.lathe(x - r * 0.35f, y + r * 0.1f, h * 0.7f + 1f, tor, 17, 16, true);
    }

    private static void chair(Mesh3 mb, float x, float y, float hw, float hh, int col) {
        mb.paint(mul(col, 0.85f), GL, 0.5f);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                float px = x + sx * hw * 0.8f, py = y + sy * hh * 0.8f;
                mb.tube(px, py, 0, px, py, 22, 1.4f, 1.4f, 6, false);
            }
        }
        mb.paint(col, GL, 0.5f);
        Struct3.bevelBox(mb, x - hw, y - hh, 22, x + hw, y + hh, 25, 1f);
        mb.box(x - hw, y - hh, 25, x + hw, y - hh + 3, 48, false);
        mb.paint(mul(col, 0.92f), GL, 0.5f);
        for (int s = -1; s <= 1; s += 2) mb.box(x + s * hw - 1.5f, y - hh, 25, x + s * hw + 1.5f, y + hh * 0.6f, 34, false);
    }

    // ------------------------------------------------------------------ minigolf

    private static void flag(Mesh3 mb, float x, float y, float h) {
        mb.paint(0xFF1A1A1A, M0, 0f);
        mb.disc(x, y, 0.3f, 5, 12, true);
        mb.paint(0xFFEEEEEE, GL, 0.5f);
        mb.frustum(x, y, -2, 1.3f, 1.1f, h + 2, 8, true, false);
        mb.sway(0.25f);
        mb.paint(0xFFE53935, M0, 0.2f);
        // a cloth with a few waves, both faces
        int n = 6;
        for (int k = 0; k < n; k++) {
            float f0 = k / (float) n, f1 = (k + 1) / (float) n;
            float x0 = x + 1 + 26 * f0, x1 = x + 1 + 26 * f1;
            float w0 = M.sin(f0 * 5f) * 2.4f * f0, w1 = M.sin(f1 * 5f) * 2.4f * f1;
            float t0 = h - 7.5f * f0, t1 = h - 7.5f * f1, b0 = h - 15 + 7.5f * f0, b1 = h - 15 + 7.5f * f1;
            mb.face(x0, y + w0, b0, x1, y + w1, b1, x1, y + w1, t1, x0, y + w0, t0);
            mb.face(x1, y + w1, b1, x0, y + w0, b0, x0, y + w0, t0, x1, y + w1, t1);
        }
        mb.sway(0f);
    }

    private static void bench(Mesh3 mb, Obstacle o, float x, float y) {
        boolean ax = o.hw >= o.hh;
        float len = ax ? o.hw : o.hh;
        mb.push();
        if (ax) mb.basis(x, y, 0, 1, 0, 0, 0, 1, 0, 0, 0, 1);
        else mb.basis(x, y, 0, 0, 1, 0, -1, 0, 0, 0, 0, 1);
        mb.paint(0xFF424242, MET, 0.5f);
        for (int s = -1; s <= 1; s += 2) {
            float px = s * len * 0.8f;
            mb.box(px - 1.5f, -7, 0, px + 1.5f, 7, 2, false);
            mb.box(px - 1.5f, -1.5f, 2, px + 1.5f, 1.5f, 14, false);
            mb.box(px - 1.5f, -9, 14, px + 1.5f, 8, 15, false);
            mb.box(px - 1.5f, -10, 14, px + 1.5f, -8, 30, false);
        }
        mb.jitter(0.06f);
        for (int k = 0; k < 3; k++) {
            float off = (k - 1) * 5;
            mb.paint(mul(0xFF9C6B3C, 0.95f + 0.1f * k), M0, 0.15f);
            Struct3.bevelBox(mb, -len, off - 2, 15, len, off + 2, 18, 0.6f);
        }
        mb.paint(0xFF8D5E33, M0, 0.15f);
        mb.box(-len, -10, 20, len, -8, 25, false);
        mb.box(-len, -10, 26, len, -8, 30, false);
        mb.jitter(0f);
        mb.pop();
    }

    private static void lighthouse(Mesh3 mb, float x, float y, float r, float h) {
        int bands = 5;
        for (int k = 0; k < bands; k++) {
            float z0 = h * 0.78f * k / bands, z1 = h * 0.78f * (k + 1) / bands;
            float r0 = r * (1 - 0.35f * k / bands), r1 = r * (1 - 0.35f * (k + 1) / bands);
            mb.paint(ao(k % 2 == 0 ? 0xFFE53935 : 0xFFF5F5F5, k == 0 ? 0.8f : 1f), GL, 0.45f);
            mb.frustum(x, y, z0, r0, r1, z1 - z0, 18, false, false);
        }
        float rt = r * 0.65f, zg = h * 0.78f;
        mb.paint(0xFF37474F, MET, 0.5f);
        mb.frustum(x, y, zg, rt * 1.25f, rt * 1.25f, 2, 18, true, true);
        mb.paint(0xFFFFF59D, LAMP, 0.9f);
        mb.frustum(x, y, zg + 2, rt * 0.9f, rt * 0.9f, h * 0.1f - 2, 12, false, false);
        mb.paint(0xFF263238, MET, 0.5f);
        for (int k = 0; k < 6; k++) {
            float a = k * M.TAU / 6;
            float px = x + M.cos(a) * rt * 0.92f, py = y + M.sin(a) * rt * 0.92f;
            mb.tube(px, py, zg + 2, px, py, h * 0.88f, 0.6f, 0.6f, 4, false);
        }
        mb.paint(0xFF424242, MET, 0.5f);
        mb.frustum(x, y, h * 0.88f, rt, 0.5f, h * 0.12f, 14, false, true);
        mb.paint(0xFF263238, M0, 0.2f);
        mb.box(x - 3, y + r * 0.9f - 2, 0, x + 3, y + r * 0.9f + 0.5f, 10, false);
    }

    // ------------------------------------------------------------------ cemetery

    private static void grave(Mesh3 mb, Obstacle o, float x, float y) {
        float h = o.height;
        float hw = o.box ? o.hw : o.r, hh = o.box ? o.hh : o.r * 0.4f;
        int stone = o.variant == 1 ? 0xFF7D7A75 : (o.variant == 2 ? 0xFF8F8C86 : 0xFF6E6C68);
        mb.paint(ao(0xFF5A5650, 0.6f), M0, 0.1f);
        mb.jitter(0.08f);
        mb.box(x - hw - 3, y - hh - 3, 0, x + hw + 3, y + hh + 3, 4, false);
        float zt = h - hw;
        mb.paint(ao(stone, 0.85f), M0, 0.15f);
        mb.box(x - hw, y - hh, 4, x + hw, y + hh, zt, false);
        // rounded top: a half cylinder across x
        int seg = 10;
        for (int k = 0; k < seg; k++) {
            float a0 = M.PI * k / seg, a1 = M.PI * (k + 1) / seg;
            float x0 = x + M.cos(a0) * hw, z0 = zt + M.sin(a0) * hw * 0.95f, x1 = x + M.cos(a1) * hw, z1 = zt + M.sin(a1) * hw * 0.95f;
            mb.face(x0, y - hh, z0, x0, y + hh, z0, x1, y + hh, z1, x1, y - hh, z1);
            mb.face3(x, y + hh, zt, x1, y + hh, z1, x0, y + hh, z0);
            mb.face3(x, y - hh, zt, x0, y - hh, z0, x1, y - hh, z1);
        }
        mb.jitter(0f);
        // engraved cross and line on the front (+y)
        mb.paint(mul(stone, 0.55f), M0, 0.05f);
        float fz = zt * 0.7f, fy = y + hh;
        mb.box(x - 0.8f, fy, fz - 7, x + 0.8f, fy + 0.25f, fz + 6, false);
        mb.box(x - 4, fy, fz + 1.5f, x + 4, fy + 0.25f, fz + 3.1f, false);
        mb.box(x - hw * 0.5f, fy, zt * 0.32f - 0.6f, x + hw * 0.5f, fy + 0.25f, zt * 0.32f + 0.6f, false);
        mb.paint(0xFF4E6B2E, M0, 0.05f);
        mb.ellipsoid(x - hw * 0.5f, fy, 6, hw * 0.4f, 0.6f, 2.5f, 8, 3, -1f);
    }

    private static void cross(Mesh3 mb, float x, float y, float h, int v) {
        int col = v == 1 ? 0xFF5D4632 : 0xFF77746E;
        mb.jitter(0.08f);
        mb.paint(ao(0xFF55524D, 0.6f), M0, 0.1f);
        mb.box(x - 8, y - 6, 0, x + 8, y + 6, 4, false);
        mb.paint(ao(col, 0.85f), M0, 0.12f);
        mb.box(x - 3.5f, y - 3, 4, x + 3.5f, y + 3, h, false);
        mb.box(x - 13, y - 3, h * 0.62f, x + 13, y + 3, h * 0.62f + 6, false);
        mb.jitter(0f);
    }

    private static void obelisk(Mesh3 mb, float x, float y, float r, float h) {
        mb.jitter(0.06f);
        mb.paint(ao(0xFF6E6C68, 0.6f), M0, 0.15f);
        mb.box(x - r * 1.3f, y - r * 1.3f, 0, x + r * 1.3f, y + r * 1.3f, 8, false);
        mb.paint(0xFF85827C, M0, 0.2f);
        sqFrustum(mb, x, y, 8, r, r * 0.6f, h * 0.82f);
        mb.paint(0xFF6E6B66, M0, 0.2f);
        sqFrustum(mb, x, y, 8 + h * 0.82f, r * 0.6f, 0f, h - 8 - h * 0.82f);
        mb.jitter(0f);
    }

    private static void tomb(Mesh3 mb, float x, float y, float hw, float hh, float h) {
        mb.jitter(0.07f);
        mb.paint(ao(0xFF8A8782, 0.7f), M0, 0.15f);
        mb.box(x - hw, y - hh, 0, x + hw, y + hh, h, false);
        mb.paint(0xFF9C9993, M0, 0.2f);
        Struct3.bevelBox(mb, x - hw * 0.95f, y - hh * 0.9f, h, x + hw * 0.95f, y + hh * 0.9f, h + 4, 1.5f);
        mb.jitter(0f);
        mb.paint(0xFF5A5854, M0, 0.05f);
        mb.box(x - hw * 0.5f, y - 0.6f, h + 4, x + hw * 0.5f, y + 0.6f, h + 4.3f, false);
    }

    private static void ironFence(Mesh3 mb, Obstacle o, float x, float y) {
        boolean ax = o.hw >= o.hh;
        float len = ax ? o.hw : o.hh, h = o.height;
        mb.paint(0xFF1C1C1F, MET, 0.55f);
        for (float f = -len; f <= len + 0.1f; f += 9) {
            float px = ax ? x + f : x, py = ax ? y : y + f;
            mb.box(px - 0.9f, py - 0.9f, 0, px + 0.9f, py + 0.9f, h, false);
            sqFrustum(mb, px, py, h, 1.8f, 0f, 6);
        }
        for (int k = 0; k < 2; k++) {
            float z = h * (0.2f + 0.6f * k);
            if (ax) mb.box(x - len, y - 1.1f, z - 1.2f, x + len, y + 1.1f, z + 1.2f, true);
            else mb.box(x - 1.1f, y - len, z - 1.2f, x + 1.1f, y + len, z + 1.2f, true);
        }
    }

    private static void pumpkin(Mesh3 mb, float x, float y, float r) {
        int col = 0xFFEF6C00;
        float z = r * 0.7f;
        mb.jitter(0.06f);
        for (int k = 0; k < 6; k++) {
            float a = k * M.TAU / 6;
            mb.paint(ao(mul(col, 0.9f + 0.08f * (k % 2)), 0.85f), GL, 0.45f);
            mb.ellipsoid(x + M.cos(a) * r * 0.32f, y + M.sin(a) * r * 0.32f, z, r * 0.62f, r * 0.62f, r * 0.68f, 10, 6, -1f);
        }
        mb.jitter(0f);
        mb.paint(0xFF33691E, M0, 0.2f);
        mb.tube(x, y, z + r * 0.62f, x + 2, y + 1, z + r * 0.62f + 7, 1.8f, 1.2f, 6, true);
        // a glowing face towards +y (the camera)
        float fy = y + r * 0.92f;
        mb.paint(0xFFFFC94D, LAMP, 0.5f);
        mb.face3(x - r * 0.45f, fy, z + r * 0.12f, x - r * 0.1f, fy, z + r * 0.1f, x - r * 0.25f, fy + 0.1f, z + r * 0.38f);
        mb.face3(x + r * 0.1f, fy, z + r * 0.1f, x + r * 0.45f, fy, z + r * 0.12f, x + r * 0.25f, fy + 0.1f, z + r * 0.38f);
        mb.face(x - r * 0.4f, fy, z - r * 0.25f, x + r * 0.4f, fy, z - r * 0.25f, x + r * 0.4f, fy, z - r * 0.05f, x - r * 0.4f, fy, z - r * 0.05f);
    }

    private static void lantern(Mesh3 mb, float x, float y, float h) {
        mb.paint(0xFF263238, MET, 0.5f);
        mb.frustum(x, y, 0, 2.6f, 1.5f, h - 10, 8, false, false);
        mb.frustum(x, y, 0, 5, 4, 3, 10, true, false);
        mb.box(x - 7, y - 7, h - 11, x + 7, y + 7, h - 9, false);
        mb.paint(0xFFFFD87A, LAMP, 0.8f);
        mb.box(x - 5, y - 5, h - 9, x + 5, y + 5, h + 7, false);
        mb.paint(0xFF263238, MET, 0.5f);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) mb.box(x + sx * 5.5f - 0.8f, y + sy * 5.5f - 0.8f, h - 9, x + sx * 5.5f + 0.8f, y + sy * 5.5f + 0.8f, h + 8, false);
        }
        sqFrustum(mb, x, y, h + 8, 9, 0.5f, 8);
        mb.frustum(x, y, h + 16, 1.2f, 0.4f, 3, 6, true, false);
    }

    // ------------------------------------------------------------------ race circuit, arena, mermaid

    private static void tireStack(Mesh3 mb, float x, float y, float r, float h, int col, int v) {
        int n = Math.max(2, Math.round(h / 8f));
        float th = h / n;
        for (int k = 0; k < n; k++) {
            float z = k * th;
            float dx = ((k * 7 + v * 3) % 5 - 2) * 0.8f;
            int cc = col != 0 && (k + v) % 2 == 0 ? col : 0xFF26272B;
            float[] prof = {r * 0.9f, 0f, r, th * 0.18f, r, th * 0.82f, r * 0.9f, th, r * 0.55f, th, r * 0.48f, th * 0.82f};
            mb.paint(ao(cc, k == 0 ? 0.7f : 0.92f), M0, 0.15f);
            mb.lathe(x + dx, y, z, prof, 5, 10, true);
        }
        mb.paint(0xFF0E0E10, M0, 0f);
        mb.disc(x, y, h - th * 0.4f, r * 0.5f, 14, true);
    }

    private static void floodlight(Mesh3 mb, float x, float y, float h) {
        mb.paint(ao(0xFF4A5056, 0.7f), M0, 0.2f);
        mb.box(x - 8, y - 8, 0, x + 8, y + 8, 6, false);
        // lattice mast
        mb.paint(0xFF8A9096, MET, 0.55f);
        float b = 5f, t = 2.5f, top = h - 14;
        int seg = 12;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) mb.tube(x + sx * b, y + sy * b, 6, x + sx * t, y + sy * t, top, 0.9f, 0.7f, 4, false);
        }
        for (int k = 0; k < seg; k++) {
            float f0 = k / (float) seg, f1 = (k + 1) / (float) seg;
            float z0 = 6 + (top - 6) * f0, z1 = 6 + (top - 6) * f1, w0 = M.lerp(b, t, f0), w1 = M.lerp(b, t, f1);
            mb.tube(x - w0, y + w0, z0, x + w1, y + w1, z1, 0.45f, 0.45f, 3, false);
            mb.tube(x + w0, y - w0, z0, x - w1, y - w1, z1, 0.45f, 0.45f, 3, false);
            mb.tube(x + w0, y + w0, z0, x + w1, y - w1, z1, 0.45f, 0.45f, 3, false);
            mb.tube(x - w0, y - w0, z0, x - w1, y + w1, z1, 0.45f, 0.45f, 3, false);
        }
        // lamp bank tilted down towards +y
        mb.push();
        mb.translate(x, y, h);
        mb.rotX(0.6f);
        mb.paint(0xFF37474F, MET, 0.5f);
        mb.box(-26, -4, -12, 26, 2, 12, true);
        mb.paint(0xFFFFFDE7, LAMP, 0.9f);
        for (int row = 0; row < 2; row++) {
            for (int k = 0; k < 4; k++) {
                float lx = -19 + k * 12.6f, lz = 5.5f - row * 11;
                frame(mb, lx, 2, lz, 0, 1, 0);
                mb.ellipsoid(0, 0, 0, 4.4f, 4.4f, 1.6f, 10, 3, 0f);
                mb.pop();
            }
        }
        mb.pop();
        mb.paint(0xFF37474F, MET, 0.5f);
        mb.box(x - 2, y - 2, top, x + 2, y + 2, h - 6, false);
    }

    private static final int[] FANS = {0xFFE53935, 0xFF1E88E5, 0xFFFDD835, 0xFF43A047, 0xFFFFFFFF, 0xFF8E24AA, 0xFFFF7043};

    private static void grandstand(Mesh3 mb, Obstacle o, float x, float y) {
        float hw = o.hw, hh = o.hh, h = o.height;
        int rows = 5;
        float step = hh * 2 / rows;
        for (int k = 0; k < rows; k++) {
            float y0 = y - hh + step * k, y1 = y0 + step;
            float zz = h * 0.55f * (rows - k) / rows;
            mb.jitter(0.04f);
            mb.paint(ao(0xFFB0B4B8, 0.8f + 0.04f * k), M0, 0.1f);
            mb.box(x - hw, y0, 0, x + hw, y1, zz, false);
            mb.jitter(0f);
            // a bench strip and the spectators on this step
            mb.paint(0xFF78909C, M0, 0.2f);
            mb.box(x - hw, y0 + step * 0.15f, zz, x + hw, y0 + step * 0.45f, zz + 2.5f, false);
            int n = Math.max(3, (int) (hw * 2 / 9));
            for (int q = 0; q < n; q++) {
                float sx = x - hw + 5 + q * (hw * 2 - 10) / Math.max(1, n - 1);
                int seed = q * 31 + k * 17 + o.variant * 7;
                if (seed % 7 == 3) continue;
                float sy = y0 + step * 0.45f;
                mb.paint(FANS[seed % FANS.length], M0, 0.25f);
                mb.box(sx - 3, sy - 2.2f, zz + 2.5f, sx + 3, sy + 2.2f, zz + 10, false);
                mb.paint((seed & 1) == 0 ? 0xFFFFCC9E : 0xFF8D5A3B, M0, 0.2f);
                mb.ellipsoid(sx, sy, zz + 12.6f, 2.6f, 2.6f, 2.8f, 7, 4, -1f);
                if ((seed & 6) == 6) {
                    mb.paint(FANS[(seed + 2) % FANS.length], M0, 0.2f);
                    mb.box(sx + 2.5f, sy - 0.5f, zz + 8, sx + 3.5f, sy + 0.5f, zz + 20, false);
                    mb.box(sx + 3.5f, sy - 0.3f, zz + 15, sx + 10, sy + 0.3f, zz + 20, false);
                }
            }
        }
        // back wall, posts, roof sloping to the front
        mb.paint(ao(0xFF90A4AE, 0.8f), M0, 0.1f);
        mb.box(x - hw, y - hh - 3, 0, x + hw, y - hh, h * 0.62f, false);
        mb.paint(0xFF607D8B, MET, 0.5f);
        for (int s = -1; s <= 1; s += 2) {
            mb.box(x + s * (hw - 3) - 1.6f, y - hh - 2, 0, x + s * (hw - 3) + 1.6f, y - hh + 1, h, false);
            mb.box(x + s * (hw - 3) - 1.2f, y - hh, h - 2, x + s * (hw - 3) + 1.2f, y + hh * 0.1f, h, false);
        }
        int roof = o.color != 0 ? o.color : 0xFFD32F2F;
        float rx0 = x - hw - 6, rx1 = x + hw + 6, ry0 = y - hh - 6, ry1 = y + hh * 0.1f;
        int n = Math.max(2, Math.round((rx1 - rx0) / 22f));
        for (int k = 0; k < n; k++) {
            float a = rx0 + (rx1 - rx0) * k / n, b2 = rx0 + (rx1 - rx0) * (k + 1) / n;
            mb.paint(k % 2 == 0 ? roof : 0xFFF5F5F5, GL, 0.4f);
            mb.face(a, ry0, h + 1.5f, b2, ry0, h + 1.5f, b2, ry1, h - 6.5f, a, ry1, h - 6.5f);
            mb.paint(ao(mul(k % 2 == 0 ? roof : 0xFFF5F5F5, 0.6f), 0.7f), M0, 0.1f);
            mb.face(b2, ry0, h, a, ry0, h, a, ry1, h - 8, b2, ry1, h - 8);
        }
        mb.paint(mul(roof, 0.8f), GL, 0.4f);
        mb.face(rx0, ry1, h - 8, rx1, ry1, h - 8, rx1, ry1, h - 6.5f, rx0, ry1, h - 6.5f);
        mb.face(rx1, ry0, h, rx0, ry0, h, rx0, ry0, h + 1.5f, rx1, ry0, h + 1.5f);
    }

    private static final int[] AD_COLORS = {0xFF1565C0, 0xFFE53935, 0xFF2E7D32, 0xFFFF8F00, 0xFF6A1B9A};
    private static final String[] ADS = {"TURBO", "FLITZER", "SPEED", "VOLLGAS", "RC"};

    /** The word on a billboard. */
    static String adText(Obstacle o) {
        int k = o.variant + (Math.round(o.x / 97f) & 3);
        return ADS[k % ADS.length];
    }

    /** Board color of a billboard (the writing on it is drawn by the world). */
    static int adColor(Obstacle o) {
        int k = o.variant + (Math.round(o.x / 97f) & 3);
        return o.color != 0 ? o.color : AD_COLORS[k % AD_COLORS.length];
    }

    private static void billboard(Mesh3 mb, Obstacle o, float x, float y) {
        float h = o.height;
        boolean along = o.hw >= o.hh;
        float w = along ? o.hw : o.hh;
        int col = adColor(o);
        float z0 = h * 0.3f;
        mb.push();
        if (along) mb.basis(x, y, 0, 1, 0, 0, 0, 1, 0, 0, 0, 1);
        else mb.basis(x, y, 0, 0, 1, 0, -1, 0, 0, 0, 0, 1);
        mb.paint(0xFF455A64, MET, 0.5f);
        for (int s = -1; s <= 1; s += 2) {
            mb.box(s * w * 0.7f - 1.8f, -1.8f, 0, s * w * 0.7f + 1.8f, 1.8f, z0 + 4, false);
            mb.box(s * w * 0.7f - 1.2f, -8, z0 * 0.2f, s * w * 0.7f + 1.2f, -1.8f, z0 * 0.2f + 2.4f, false);
        }
        mb.paint(0xFFECEFF1, GL, 0.3f);
        mb.box(-w - 2, -1.5f, z0 - 2, w + 2, 1.5f, h + 2, false);
        mb.paint(col, GL, 0.35f);
        mb.box(-w, 1.5f, z0, w, 1.9f, h, false);
        mb.paint(mul(col, 0.8f), GL, 0.3f);
        mb.box(-w, -1.9f, z0, w, -1.5f, h, false);
        mb.pop();
    }

    private static void mermaid(Mesh3 mb, float x, float y, float r) {
        rock(mb, x, y, r, 0xFF8C8F92, 1, 77);
        float seat = r * 0.85f;
        // tail curling down the rock to a fin in the water
        mb.paint(0xFF1E9E8A, GL, 0.7f);
        mb.tube(x, y, seat + 2, x + r * 0.35f, y + r * 0.25f, seat - 2, 5, 4.4f, 8, false);
        mb.tube(x + r * 0.35f, y + r * 0.25f, seat - 2, x + r * 0.7f, y + r * 0.45f, seat * 0.55f, 4.4f, 3.2f, 8, false);
        mb.tube(x + r * 0.7f, y + r * 0.45f, seat * 0.55f, x + r * 0.95f, y + r * 0.62f, seat * 0.25f, 3.2f, 1.6f, 8, true);
        mb.paint(0xFF26C6A9, GL, 0.6f);
        float fx = x + r * 0.98f, fy = y + r * 0.66f, fz = seat * 0.22f;
        mb.face3(fx, fy, fz, fx + 10, fy + 3, fz + 9, fx + 13, fy + 4, fz - 2);
        mb.face3(fx, fy, fz, fx + 13, fy + 4, fz - 2, fx + 10, fy + 3, fz + 9);
        // body, shell top, arms, head, hair
        mb.paint(0xFFFFCFA8, GL, 0.35f);
        mb.frustum(x, y, seat, 5, 4.2f, 17, 10, false, false);
        mb.paint(0xFFB39DDB, GL, 0.6f);
        mb.ellipsoid(x - 2.4f, y + 3.6f, seat + 12, 2.8f, 1.6f, 2.6f, 7, 4, -1f);
        mb.ellipsoid(x + 2.4f, y + 3.6f, seat + 12, 2.8f, 1.6f, 2.6f, 7, 4, -1f);
        mb.paint(0xFFFFCFA8, GL, 0.35f);
        mb.tube(x + 4.5f, y, seat + 15, x + 9, y + 2, seat + 24, 1.5f, 1.3f, 6, true);
        mb.tube(x - 4.5f, y, seat + 15, x - 8, y + 2, seat + 6, 1.5f, 1.3f, 6, true);
        mb.paint(0xFFFFD54F, MET, 0.8f);
        mb.box(x + 8, y + 1, seat + 24, x + 13, y + 3, seat + 26, false);
        mb.paint(0xFFFFCFA8, GL, 0.35f);
        mb.ellipsoid(x, y, seat + 23, 5.4f, 5.4f, 5.8f, 12, 7, -1f);
        mb.paint(0xFFD84315, M0, 0.3f);
        mb.ellipsoid(x, y - 1.2f, seat + 24.5f, 6, 5.6f, 5.6f, 12, 7, -1f);
        mb.tube(x, y - 2.5f, seat + 24, x - 1, y - 4.5f, seat + 8, 5.2f, 3, 8, true);
        mb.paint(0xFF263238, M0, 0f);
        mb.ellipsoid(x - 2, y + 5.1f, seat + 23.5f, 0.9f, 0.4f, 0.9f, 5, 3, -1f);
        mb.ellipsoid(x + 2, y + 5.1f, seat + 23.5f, 0.9f, 0.4f, 0.9f, 5, 3, -1f);
    }
}
