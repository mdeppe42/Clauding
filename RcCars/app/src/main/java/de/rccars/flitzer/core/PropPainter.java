package de.rccars.flitzer.core;

/** Draws obstacles and scenery objects in the oblique view (view space, world positions). */
public final class PropPainter {
    private static final float[] P = new float[64];

    private PropPainter() {
    }

    /** Horizontal visual radius (may be larger than the collision shape, e.g. tree tops). */
    public static float visualRadius(Obstacle o) {
        switch (o.kind) {
            case Obstacle.TREE:
                return o.r * 4.2f + 10;
            case Obstacle.WILLOW:
                return o.r * 4.6f + 10;
            case Obstacle.DEADTREE:
                return o.r * 3.8f + 10;
            case Obstacle.CRANE:
                return 200;
            case Obstacle.EXCAVATOR:
                return o.extent() + 70;
            case Obstacle.SCARECROW:
                return 40;
            case Obstacle.FLAG:
                return 30;
            case Obstacle.LANTERN:
                return 40;
            case Obstacle.REEDS:
                return o.r + 14;
            default:
                return o.extent() + 8;
        }
    }

    public static float visualHeight(Obstacle o) {
        switch (o.kind) {
            case Obstacle.TREE:
            case Obstacle.WILLOW:
                return o.height + o.r * 2.5f;
            case Obstacle.DEADTREE:
                return o.height + 30;
            case Obstacle.EXCAVATOR:
                return o.height + 60;
            case Obstacle.LANTERN:
                return o.height + 30;
            default:
                return o.height + 12;
        }
    }

    /** Soft shadow on the ground (baked for static objects). */
    public static void shadow(Gfx g, Obstacle o) {
        float h = o.height;
        switch (o.kind) {
            case Obstacle.TREE:
            case Obstacle.WILLOW: {
                float cr = o.r * 3.6f;
                G3.shadow(g, o.x + 110 * Proj.SX, o.y + 110 * Proj.SY, cr * 1.1f, cr, 0.42f);
                G3.shadow(g, o.x + 8, o.y + 8, o.r * 1.6f, o.r * 1.4f, 0.35f);
                return;
            }
            case Obstacle.DEADTREE:
                G3.shadow(g, o.x + 70 * Proj.SX, o.y + 70 * Proj.SY, o.r * 3f, o.r * 2.2f, 0.25f);
                return;
            case Obstacle.CRANE:
                G3.shadow(g, o.x + 20, o.y + 20, 60, 50, 0.35f);
                return;
            case Obstacle.FLAG:
            case Obstacle.LANTERN:
            case Obstacle.SIGN:
                G3.shadow(g, o.x + h * 0.3f * Proj.SX, o.y + h * 0.3f * Proj.SY, 14, 10, 0.3f);
                return;
            default:
                break;
        }
        if (o.box) {
            float ox = Math.min(h, 120) * Proj.SX * 0.45f, oy = Math.min(h, 120) * Proj.SY * 0.45f;
            g.save();
            G3.shadow(g, o.x + ox, o.y + oy, o.hw * 1.25f + h * 0.12f, o.hh * 1.25f + h * 0.12f, 0.42f);
            g.restore();
        } else {
            G3.castShadow(g, o.x, o.y, o.r, Math.min(h, 100), 0.42f);
        }
    }

    public static void draw(Gfx g, Obstacle o, float time) {
        float x = o.x, y = o.y, r = o.r, h = o.height;
        int c = o.color;
        int v = o.variant;
        switch (o.kind) {
            case Obstacle.ROCK:
                rock(g, x, y, r, c != 0 ? c : (v == 0 ? 0xFF8D8A84 : (v == 1 ? 0xFF7E776E : 0xFF9A958C)), v);
                break;
            case Obstacle.BUSH:
                bush(g, x, y, r, c != 0 ? c : 0xFF3F7A2A, v);
                break;
            case Obstacle.TREE:
                tree(g, x, y, r, h, c != 0 ? c : (v == 2 ? 0xFF4C7F2A : 0xFF3D7027), v);
                break;
            case Obstacle.WILLOW:
                willow(g, x, y, r, h, v);
                break;
            case Obstacle.DEADTREE:
                deadTree(g, x, y, r, h, v);
                break;
            case Obstacle.STUMP:
                G3.cylinder(g, x, y, 0, r, h, 0xFF6D4C33, 0xFFC9A877);
                g.setColor(0x558D6E4F);
                g.setStrokeWidth(1f);
                g.strokeCircle(x, G3.vy(y, h), r * 0.5f);
                break;
            case Obstacle.LOG:
                if (o.hw >= o.hh) G3.cylinderX(g, x, y, 0, o.hw, o.hh, 0xFF6B4A30, 0xFFC4A27A);
                else G3.cylinderY(g, x, y, 0, o.hh, o.hw, 0xFF6B4A30, 0xFFC4A27A);
                break;
            case Obstacle.FENCE:
                fence(g, o, c != 0 ? c : 0xFF9C7448);
                break;
            case Obstacle.HAY:
                hayBale(g, o);
                break;
            case Obstacle.HAYROLL:
                G3.cylinder(g, x, y, 0, r, h, 0xFFD9B458, 0xFFE8C977);
                g.setColor(0x66A07A2C);
                g.setStrokeWidth(1.2f);
                for (float k = 0.25f; k < 1f; k += 0.25f) g.strokeCircle(x, G3.vy(y, h), r * k);
                break;
            case Obstacle.BARREL:
                barrel(g, x, y, r, h, c != 0 ? c : (v == 0 ? 0xFF1E5AA8 : (v == 1 ? 0xFFC62828 : 0xFF2E7D32)));
                break;
            case Obstacle.CONE:
                trafficCone(g, o);
                break;
            case Obstacle.BALL:
                ball(g, o, c != 0 ? c : (v == 0 ? 0xFFE53935 : (v == 1 ? 0xFF1E88E5 : 0xFFFDD835)));
                break;
            case Obstacle.GOLFBALL:
                G3.sphere(g, x, y, r, r, 0xFFF5F5F5);
                g.setColor(0x22000000);
                g.fillCircle(x + r * 0.3f, G3.vy(y, r) + r * 0.2f, r * 0.12f);
                g.fillCircle(x - r * 0.1f, G3.vy(y, r) + r * 0.45f, r * 0.12f);
                break;
            case Obstacle.CRATE:
                crate(g, o);
                break;
            case Obstacle.REEDS:
                reeds(g, x, y, r, h, v, time);
                break;
            case Obstacle.BARRICADE:
                barricade(g, o);
                break;
            case Obstacle.BRICKS:
                bricks(g, o);
                break;
            case Obstacle.EXCAVATOR:
                excavator(g, o);
                break;
            case Obstacle.MIXER:
                mixer(g, x, y, r);
                break;
            case Obstacle.CONTAINER:
                container(g, o, c != 0 ? c : (v == 0 ? 0xFFB23A2E : (v == 1 ? 0xFF2F5D8C : 0xFF3E7D46)));
                break;
            case Obstacle.CRANE:
                crane(g, x, y, h);
                break;
            case Obstacle.SIGN:
                sign(g, x, y, h);
                break;
            case Obstacle.PIPES:
                pipes(g, o);
                break;
            case Obstacle.TRACTOR:
                tractor(g, o, c != 0 ? c : (v == 1 ? 0xFFC62828 : 0xFF2E7D32));
                break;
            case Obstacle.TROUGH:
                G3.box(g, x, y, 0, o.hw, o.hh, h, 0xFF8A6A48);
                g.setColor(0xFF5A8FB0);
                g.fillRect(x - o.hw + 3, G3.vy(y - o.hh + 3, h), x + o.hw - 3, G3.vy(y + o.hh - 3, h));
                break;
            case Obstacle.BARN:
                barn(g, o);
                break;
            case Obstacle.SCARECROW:
                scarecrow(g, x, y, h, v);
                break;
            case Obstacle.MILKCAN:
                G3.cylinder(g, x, y, 0, r, h * 0.7f, 0xFFB0BEC5);
                G3.frustum(g, x, y, h * 0.7f, r, r * 0.55f, h * 0.2f, 0xFFB0BEC5, 0);
                G3.cylinder(g, x, y, h * 0.9f, r * 0.62f, h * 0.1f, 0xFF90A4AE, 0xFF78909C);
                break;
            case Obstacle.WELL:
                well(g, x, y, r, h);
                break;
            case Obstacle.GNOME:
                gnome(g, x, y, r, h, v, c);
                break;
            case Obstacle.DOGHOUSE:
                doghouse(g, o);
                break;
            case Obstacle.POT:
                pot(g, x, y, r, h, v);
                break;
            case Obstacle.BIRDBATH:
                G3.cylinder(g, x, y, 0, r * 0.3f, h * 0.8f, 0xFFB0A898);
                G3.frustum(g, x, y, h * 0.75f, r * 0.45f, r, h * 0.25f, 0xFFC8C0B0, 0xFF6FA8C8);
                g.setColor(0x88FFFFFF);
                g.fillOval(x - r * 0.3f, G3.vy(y - r * 0.2f, h), r * 0.25f, r * 0.12f);
                break;
            case Obstacle.SHED:
                shed(g, o);
                break;
            case Obstacle.HEDGE:
                hedge(g, o);
                break;
            case Obstacle.GRILL:
                grill(g, x, y, r, h);
                break;
            case Obstacle.POOL:
                pool(g, x, y, r, h, time);
                break;
            case Obstacle.CHAIR:
                chair(g, o);
                break;
            case Obstacle.TABLE_LEG:
                G3.cylinder(g, x, y, 0, r, h, 0xFF8D6E4F);
                break;
            case Obstacle.FLAG:
                flag(g, x, y, h, time + v);
                break;
            case Obstacle.GOLFBLOCK:
                G3.box(g, x, y, 0, o.hw, o.hh, h, c != 0 ? c : (v == 0 ? 0xFFE0DED6 : (v == 1 ? 0xFFD84315 : 0xFF1565C0)));
                break;
            case Obstacle.BENCH:
                bench(g, o);
                break;
            case Obstacle.LIGHTHOUSE:
                lighthouse(g, x, y, r, h);
                break;
            case Obstacle.GRAVE:
                grave(g, o);
                break;
            case Obstacle.CROSS:
                cross(g, x, y, h, v);
                break;
            case Obstacle.OBELISK:
                obelisk(g, x, y, r, h);
                break;
            case Obstacle.TOMB:
                G3.box(g, x, y, 0, o.hw, o.hh, h, 0xFF8A8782);
                G3.box(g, x, y, h, o.hw * 0.9f, o.hh * 0.85f, 4, 0xFF9C9993);
                g.setColor(0x55303030);
                g.setStrokeWidth(1.5f);
                g.line(x - o.hw * 0.5f, G3.vy(y, h + 4), x + o.hw * 0.5f, G3.vy(y, h + 4));
                break;
            case Obstacle.IRONFENCE:
                ironFence(g, o);
                break;
            case Obstacle.PUMPKIN:
                pumpkin(g, x, y, r, time + v);
                break;
            case Obstacle.LANTERN:
                lantern(g, x, y, h, time + v);
                break;
            case Obstacle.PILLAR:
                G3.box(g, x, y, 0, r, r, h, c != 0 ? c : 0xFF8D8A84);
                break;
            default:
                G3.box(g, x, y, 0, o.hw, o.hh, h, 0xFF888888);
                break;
        }
    }

    // ------------------------------------------------------------------ nature

    private static void rock(Gfx g, float x, float y, float r, int col, int v) {
        float z = r * 0.45f;
        G3.ellipsoid(g, x, y, z, r, r * 0.9f, r * 0.75f, col);
        // facets and cracks
        float cy = G3.vy(y, z);
        g.setColor(M.withAlpha(0xFF000000, 40));
        P[0] = x + r * 0.1f;
        P[1] = cy - r * 0.1f;
        P[2] = x + r * 0.95f;
        P[3] = cy + r * 0.05f;
        P[4] = x + r * 0.5f;
        P[5] = cy + r * 0.62f;
        P[6] = x - r * 0.2f;
        P[7] = cy + r * 0.55f;
        g.fillPoly(P, 4);
        g.setColor(0x33FFFFFF);
        g.fillOval(x - r * 0.35f, cy - r * 0.35f, r * 0.35f, r * 0.18f);
        if (v == 1) {
            g.setColor(0x6650702A);
            g.fillOval(x - r * 0.2f, cy - r * 0.5f, r * 0.45f, r * 0.15f);
        }
    }

    private static void bush(Gfx g, float x, float y, float r, int col, int v) {
        canopy(g, x, y, r * 0.5f, r * 0.5f, col, v, 9, 0.8f);
        if (v == 2) {
            for (int i = 0; i < 6; i++) {
                float a = i * 1.7f;
                g.setColor(i % 2 == 0 ? 0xFFF8BBD0 : 0xFFFFF59D);
                g.fillCircle(x + M.cos(a) * r * 0.55f, G3.vy(y + M.sin(a) * r * 0.35f, r * 0.9f), r * 0.09f);
            }
        }
    }

    private static void tree(Gfx g, float x, float y, float r, float h, int leaf, int v) {
        // every tree a little different: leaf color, crown size and shape (from its position)
        int seed = Math.round(x * 3.1f) * 73 + Math.round(y * 1.7f) * 151;
        float h1 = hash01(seed), h2 = hash01(seed + 1), h3 = hash01(seed + 2), h4 = hash01(seed + 3);
        if (h1 < 0.33f) leaf = M.mix(leaf, 0xFF93AC3A, 0.24f);
        else if (h1 > 0.7f) leaf = M.mix(leaf, 0xFF22543C, 0.26f);
        if (h4 > 0.94f) leaf = M.mix(leaf, 0xFFC8782A, 0.42f); // turning early
        float crown = 1.5f * (0.88f + 0.26f * h2);
        int clumps = 16 + (int) (h3 * 9);
        float flat = 0.85f + 0.3f * h3;
        // trunk with bark lines and a root flare
        G3.frustum(g, x, y, 0, r * 0.78f, r * 0.55f, h * 0.5f, 0xFF6B4B32, 0);
        g.setColor(0x40000000);
        g.setStrokeWidth(1.1f);
        for (int k = -1; k <= 1; k++) {
            float bx = x + k * r * 0.28f;
            g.line(bx, G3.vy(y + r * 0.6f, 4), bx + k * 0.6f, G3.vy(y + r * 0.6f, h * 0.42f));
        }
        canopy(g, x, y, h * (0.72f + 0.1f * h2), r * crown, leaf, v + (seed & 15) * 3, clumps, flat);
    }

    private static final float[] CL = new float[40 * 6];
    private static final int[] CORD = new int[40];

    private static float hash01(int n) {
        n = (n << 13) ^ n;
        return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / 2147483648f;
    }

    /**
     * A leafy crown: a dark core and n leaf clumps spread over a dome, each lit by its direction to the
     * sun, drawn back to front and speckled with lighter and darker leaves.
     */
    private static void canopy(Gfx g, float x, float y, float zc, float cr, int leaf, int v, int n, float flat) {
        G3.sphere(g, x, y, zc, cr * 1.3f, Proj.lit(leaf, 0.55f));
        for (int i = 0; i < n; i++) {
            float u = (i + 0.5f) / n;
            float el = (float) Math.acos(1f - u * 1.2f);
            float az = i * 2.39996f + v * 0.9f;
            float sr = M.sin(el), cz = M.cos(el);
            float dx = M.cos(az) * sr, dy = M.sin(az) * sr, dz = cz;
            int o = i * 6;
            CL[o] = x + dx * cr * 1.45f;
            CL[o + 1] = y + dy * cr * 1.3f;
            CL[o + 2] = zc + dz * cr * 0.95f * flat;
            CL[o + 3] = cr * (0.62f + 0.18f * hash01(i * 7 + v * 31));
            CL[o + 4] = Proj.shade(dx * 0.8f, dy * 0.8f, dz * 0.8f + 0.25f);
            CL[o + 5] = hash01(i * 13 + v * 17);
            CORD[i] = i;
        }
        // back to front
        for (int i = 1; i < n; i++) {
            int c = CORD[i];
            float d = CL[c * 6 + 1] * Proj.CY + CL[c * 6 + 2] * Proj.CZ;
            int j = i - 1;
            while (j >= 0 && CL[CORD[j] * 6 + 1] * Proj.CY + CL[CORD[j] * 6 + 2] * Proj.CZ > d) {
                CORD[j + 1] = CORD[j];
                j--;
            }
            CORD[j + 1] = c;
        }
        for (int k = 0; k < n; k++) {
            int o = CORD[k] * 6;
            float px = CL[o], py = CL[o + 1], pz = CL[o + 2], rad = CL[o + 3], sh = CL[o + 4], hv = CL[o + 5];
            int base = M.mix(leaf, hv < 0.5f ? 0xFF8BAA3C : 0xFF2E6B3A, 0.18f * Math.abs(hv - 0.5f) * 2f);
            // a clear split between the sunny and the shaded side of the crown
            float contrast = 0.52f + (sh - 0.52f) * 1.25f;
            int col = Proj.lit(base, contrast * (0.86f + 0.1f * Proj.shadowStrength));
            G3.sphere(g, px, py, pz, rad, col);
            if (sh > 0.85f) {
                // sunlit rim
                g.setColor(M.alpha(Proj.lit(base, 1.45f), 0.35f * (sh - 0.85f) / 0.22f));
                g.fillCircle(px + Proj.LX * rad * 0.3f, G3.vy(py, pz) - rad * 0.25f, rad * 0.55f);
            }
            // leaf speckles: light towards the sun, dark on the far side
            float cy = G3.vy(py, pz);
            for (int q = 0; q < 6; q++) {
                float a = q * 2.1f + hv * 6f;
                float dd = rad * (0.35f + 0.4f * hash01(o * 3 + q));
                float sx = px + M.cos(a) * dd, sy = cy + M.sin(a) * dd * 0.85f;
                boolean lit = M.cos(a) * Proj.LX + M.sin(a) * Proj.LY > 0;
                g.setColor(lit ? M.alpha(Proj.lit(col, 1.35f), 0.7f) : M.alpha(Proj.lit(col, 0.62f), 0.6f));
                g.fillCircle(sx, sy, rad * (0.13f + 0.06f * hash01(o + q * 5)));
            }
        }
        g.setColor(0xFF000000);
    }

    private static void willow(Gfx g, float x, float y, float r, float h, int v) {
        G3.cylinder(g, x, y, 0, r * 0.6f, h * 0.55f, 0xFF5E4630);
        float cr = r * 1.7f, zc = h * 0.8f;
        int leaf = 0xFF6E9A3A;
        for (int i = 0; i < 7; i++) {
            float a = i * 0.9f + v;
            G3.sphere(g, x + M.cos(a) * cr * 0.9f, y + M.sin(a) * cr * 0.6f, zc + (i % 3) * 8, cr * 0.95f, leaf);
        }
        G3.sphere(g, x, y, zc + 20, cr * 1.1f, Proj.lit(leaf, 1.08f));
        // hanging strands
        g.setStrokeWidth(2.2f);
        for (int i = 0; i < 26; i++) {
            float a = i / 26f * M.TAU;
            float px = x + M.cos(a) * cr * 1.9f, py = y + M.sin(a) * cr * 1.3f;
            if (py < y - cr * 0.6f) continue;
            g.setColor(i % 3 == 0 ? 0xFF8AB548 : 0xFF6E9A3A);
            float top = G3.vy(py, zc + 10), bot = G3.vy(py, zc - 70 - (i * 37 % 30));
            g.line(px, top, px + M.sin(i) * 3, bot);
        }
    }

    private static void deadTree(Gfx g, float x, float y, float r, float h, int v) {
        int bark = 0xFF3E352E;
        G3.frustum(g, x, y, 0, r * 0.75f, r * 0.45f, h * 0.55f, bark, 0);
        g.setColor(bark);
        float top = h * 0.55f;
        branch(g, x, y, top, r * 0.45f, -2.0f + v * 0.2f, 1.0f, 5);
        branch(g, x, y, top, r * 0.42f, -1.0f - v * 0.1f, 0.9f, 5);
        branch(g, x, y, top * 0.75f, r * 0.35f, -2.6f, 0.7f, 4);
        branch(g, x, y, top * 0.85f, r * 0.35f, -0.4f, 0.75f, 4);
    }

    /** Recursive bare branch in the plane facing the camera (screen angle a, measured from +x). */
    private static void branch(Gfx g, float x, float y, float z, float w, float a, float len, int depth) {
        float l = 26 * len + depth * 5;
        float x2 = x + M.cos(a) * l;
        float dz = -M.sin(a) * l;
        g.setColor(depth > 3 ? 0xFF3E352E : 0xFF4A4038);
        g.setStrokeWidth(Math.max(1f, w));
        g.line(x, G3.vy(y, z), x2, G3.vy(y, z + dz));
        if (depth <= 1) return;
        branch(g, x2, y, z + dz, w * 0.62f, a - 0.45f, len * 0.75f, depth - 1);
        branch(g, x2, y, z + dz, w * 0.62f, a + 0.5f, len * 0.7f, depth - 1);
    }

    /** Positions of the cars this frame (x, y pairs): plants nearby bend away from them. */
    static float[] pushers = new float[0];
    static int pusherCount;

    /** Sets where the cars are, before the animated plants are drawn. */
    static void setPushers(Car[] cars) {
        if (pushers.length < cars.length * 2) pushers = new float[cars.length * 2];
        int n = 0;
        for (int i = 0; i < cars.length; i++) {
            if (cars[i].z > 30) continue;
            pushers[n * 2] = cars[i].x;
            pushers[n * 2 + 1] = cars[i].y;
            n++;
        }
        pusherCount = n;
    }

    private static void reeds(Gfx g, float x, float y, float r, float h, int v, float time) {
        // a gust running through the stalks
        float gust = M.sin(time * 1.7f + x * 0.013f + y * 0.007f) + 0.4f * M.sin(time * 3.9f + v);
        // pushed aside by cars driving close by
        float pushX = 0, pushY = 0, reach = r + 46f;
        for (int k = 0; k < pusherCount; k++) {
            float dx = x - pushers[k * 2], dy = y - pushers[k * 2 + 1];
            float d2 = dx * dx + dy * dy;
            if (d2 > reach * reach || d2 < 1e-3f) continue;
            float d = M.sqrt(d2), f = (1f - d / reach) * 26f;
            pushX += dx / d * f;
            pushY += dy / d * f;
        }
        g.setStrokeWidth(2f);
        for (int i = 0; i < 14; i++) {
            float a = i * 2.39996f;
            float d = r * M.sqrt((i + 0.5f) / 14f);
            float px = x + M.cos(a) * d, py = y + M.sin(a) * d * 0.8f;
            float hh = h * (0.65f + 0.35f * ((i * 7 + v) % 5) / 4f);
            float k = hh / h;
            float bend = ((i * 13) % 7 - 3) * 2.5f + gust * (2.5f + (i % 4)) * k + pushX * k;
            float by = pushY * k;
            float top = hh * (1f - Math.min(0.45f, (Math.abs(pushX) + Math.abs(pushY)) * 0.012f));
            g.setColor(i % 3 == 0 ? 0xFF7C9A3C : (i % 3 == 1 ? 0xFF5E7E2C : 0xFF8FA84A));
            g.line(px, G3.vy(py, 0), px + bend, G3.vy(py + by, top));
            if (i % 3 == 0) {
                g.setColor(0xFF5D4030);
                g.setStrokeWidth(4.5f);
                g.line(px + bend * 0.92f, G3.vy(py + by * 0.92f, top * 0.78f), px + bend * 0.97f, G3.vy(py + by * 0.97f, top * 0.92f));
                g.setStrokeWidth(2f);
            }
        }
    }

    // ------------------------------------------------------------------ farm & wood

    private static void fence(Gfx g, Obstacle o, int wood) {
        boolean alongX = o.hw >= o.hh;
        float len = alongX ? o.hw : o.hh;
        int posts = Math.max(2, Math.round(len * 2 / 34f) + 1);
        for (int i = 0; i < posts; i++) {
            float f = -len + 2 * len * i / (posts - 1);
            float px = alongX ? o.x + f : o.x, py = alongX ? o.y : o.y + f;
            G3.box(g, px, py, 0, 3.5f, 3.5f, o.height, Proj.lit(wood, 0.85f));
        }
        for (int k = 0; k < 2; k++) {
            float z = o.height * (0.38f + 0.4f * k);
            if (alongX) G3.box(g, o.x, o.y + 1, z, o.hw, 1.8f, 5, wood);
            else G3.box(g, o.x + 1, o.y, z, 1.8f, o.hh, 5, wood);
        }
    }

    private static void hayBale(Gfx g, Obstacle o) {
        G3.box(g, o.x, o.y, 0, o.hw, o.hh, o.height, 0xFFD8B65A);
        float yt = G3.vy(o.y + o.hh, o.height), yb = G3.vy(o.y + o.hh, 0);
        g.setColor(0x55A0782A);
        g.setStrokeWidth(1f);
        for (float k = 0.2f; k < 1f; k += 0.2f) g.line(o.x - o.hw, yt + (yb - yt) * k, o.x + o.hw, yt + (yb - yt) * k);
        // twine
        g.setColor(0xAA8D5A2B);
        g.setStrokeWidth(1.4f);
        float ytb = G3.vy(o.y - o.hh, o.height);
        for (int k = -1; k <= 1; k += 2) {
            float px = o.x + k * o.hw * 0.45f;
            g.line(px, ytb, px, yt);
            g.line(px, yt, px, yb);
        }
    }

    private static void crate(Gfx g, Obstacle o) {
        float hx = o.box ? o.hw : o.r, hy = o.box ? o.hh : o.r;
        G3.box(g, o.x, o.y, 0, hx, hy, o.height, 0xFFB08850);
        float yt = G3.vy(o.y + hy, o.height), yb = G3.vy(o.y + hy, 0);
        g.setColor(0x66694A28);
        g.setStrokeWidth(1.6f);
        g.line(o.x - hx, yt, o.x + hx, yb);
        g.fillRect(o.x - hx, yt, o.x + hx, yt + 2.5f);
        g.fillRect(o.x - hx, yb - 2.5f, o.x + hx, yb);
        float ytb = G3.vy(o.y - hy, o.height);
        for (float k = 1; k < 4; k++) g.fillRect(o.x - hx, ytb + (yt - ytb) * k / 4f - 0.6f, o.x + hx, ytb + (yt - ytb) * k / 4f + 0.6f);
    }

    private static void barrel(Gfx g, float x, float y, float r, float h, int col) {
        G3.cylinder(g, x, y, 0, r, h, col, Proj.lit(col, 0.9f));
        g.setColor(Proj.lit(col, 0.6f));
        g.setStrokeWidth(1.5f);
        for (int k = 1; k <= 2; k++) {
            float zz = h * k / 3f;
            float cy = G3.vy(y, zz);
            g.line(x - r, cy, x + r, cy);
        }
        float ct = G3.vy(y, h);
        g.setColor(Proj.lit(col, 0.7f));
        g.strokeCircle(x, ct, r * 0.85f);
        g.setColor(0xFF424242);
        g.fillCircle(x + r * 0.45f, ct, r * 0.12f);
    }

    private static void ball(Gfx g, Obstacle o, int col) {
        float r = o.r;
        G3.sphere(g, o.x, o.y, r, r, col);
        float cy = G3.vy(o.y, r);
        g.setColor(0xCCFFFFFF);
        g.setStrokeWidth(r * 0.22f);
        float a = o.angle;
        float w = r * 0.92f * Math.abs(M.cos(a));
        g.save();
        g.translate(o.x, cy);
        g.scale(Math.max(0.08f, w / r), 1f);
        g.strokeCircle(0, 0, r * 0.82f);
        g.restore();
    }

    private static void trafficCone(Gfx g, Obstacle o) {
        float x = o.x, y = o.y, r = o.r, h = o.height;
        if (o.tilt > 0.5f) {
            // knocked over, lying in the direction of its angle
            float ca = M.cos(o.angle), sa = M.sin(o.angle);
            G3.boxRot(g, x, y, 0, o.angle, r * 0.9f, r * 0.9f, 3, 0xFF424242);
            float tx = x + ca * h, ty = y + sa * h;
            g.setColor(0xFFFF6D00);
            P[0] = x - sa * r * 0.7f;
            P[1] = G3.vy(y + ca * r * 0.7f, r * 0.7f);
            P[2] = x + sa * r * 0.7f;
            P[3] = G3.vy(y - ca * r * 0.7f, r * 0.7f);
            P[4] = tx;
            P[5] = G3.vy(ty, 4);
            g.fillPoly(P, 3);
            g.setColor(0xFFFFFFFF);
            g.setStrokeWidth(3f);
            g.line(x + ca * h * 0.45f - sa * r * 0.4f, G3.vy(y + sa * h * 0.45f + ca * r * 0.4f, 6),
                    x + ca * h * 0.45f + sa * r * 0.4f, G3.vy(y + sa * h * 0.45f - ca * r * 0.4f, 6));
            return;
        }
        G3.boxFlat(g, x, y, 0, r * 0.95f, r * 0.95f, 2.5f, 0xFF4E4E4E, 0xFF303030);
        G3.cone(g, x, y, 2.5f, r * 0.72f, h, 0xFFFF6D00);
        g.setColor(0xFFF5F5F5);
        float yb = G3.vy(y, h * 0.42f), yt = G3.vy(y, h * 0.6f);
        float rb = r * 0.72f * (1 - 0.42f), rt = r * 0.72f * (1 - 0.6f);
        P[0] = x - rb;
        P[1] = yb;
        P[2] = x + rb;
        P[3] = yb;
        P[4] = x + rt;
        P[5] = yt;
        P[6] = x - rt;
        P[7] = yt;
        g.fillPoly(P, 4);
    }

    private static void tractor(Gfx g, Obstacle o, int body) {
        float x = o.x, y = o.y;
        boolean alongX = o.hw >= o.hh;
        float L = alongX ? o.hw : o.hh, W = alongX ? o.hh : o.hw;
        float dir = o.variant == 2 ? -1 : 1;
        // rear wheels (big), front wheels (small)
        float rx = alongX ? x - L * 0.45f * dir : x, ry = alongX ? y : y - L * 0.45f * dir;
        float fx = alongX ? x + L * 0.6f * dir : x, fy = alongX ? y : y + L * 0.6f * dir;
        wheelPair(g, rx, ry, W, 26, 12, alongX);
        G3.box(g, x + (alongX ? L * 0.2f * dir : 0), y + (alongX ? 0 : L * 0.2f * dir), 16,
                alongX ? L * 0.55f : W * 0.55f, alongX ? W * 0.55f : L * 0.55f, 22, body);
        G3.box(g, rx, ry, 22, alongX ? L * 0.32f : W * 0.7f, alongX ? W * 0.7f : L * 0.32f, 6, Proj.lit(body, 0.8f));
        // cab
        float cx = rx + (alongX ? L * 0.05f * dir : 0), cy = ry + (alongX ? 0 : L * 0.05f * dir);
        G3.box(g, cx, cy, 28, alongX ? L * 0.26f : W * 0.6f, alongX ? W * 0.6f : L * 0.26f, 34, 0xFF263238);
        G3.box(g, cx, cy, 62, alongX ? L * 0.32f : W * 0.7f, alongX ? W * 0.7f : L * 0.32f, 4, body);
        wheelPair(g, fx, fy, W * 0.8f, 15, 9, alongX);
        // exhaust
        g.setColor(0xFF37474F);
        g.setStrokeWidth(3f);
        float ex = x + (alongX ? L * 0.5f * dir : W * 0.3f), ey = y + (alongX ? -W * 0.3f : L * 0.5f * dir);
        g.line(ex, G3.vy(ey, 38), ex, G3.vy(ey, 66));
    }

    private static void wheelPair(Gfx g, float x, float y, float halfTrack, float r, float w, boolean alongX) {
        for (int s = -1; s <= 1; s += 2) {
            float wx = alongX ? x : x + s * halfTrack, wy = alongX ? y + s * halfTrack : y;
            if (alongX) {
                G3.cylinderY(g, wx, wy, 0, w / 2, r, 0xFF212121, 0xFF2B2B2B);
                g.setColor(0xFFFFC107);
                g.fillCircle(wx, G3.vy(wy + w / 2, r), r * 0.42f);
            } else {
                G3.cylinderX(g, wx, wy, 0, w / 2, r, 0xFF212121, 0xFFFFC107);
            }
        }
    }

    private static void barn(Gfx g, Obstacle o) {
        float x = o.x, y = o.y, h = o.height * 0.55f;
        G3.box(g, x, y, 0, o.hw, o.hh, h, 0xFFA8332A);
        // planks
        float yt = G3.vy(y + o.hh, h), yb = G3.vy(y + o.hh, 0);
        g.setColor(0x33000000);
        g.setStrokeWidth(1f);
        for (float px = x - o.hw + 12; px < x + o.hw; px += 12) g.line(px, yt, px, yb);
        // door with white frame
        float dw = Math.min(o.hw * 0.35f, 60);
        g.setColor(0xFF7E241D);
        g.fillRect(x - dw, yt + (yb - yt) * 0.25f, x + dw, yb);
        g.setColor(0xFFF5F5F5);
        g.setStrokeWidth(3f);
        g.strokeRoundRect(x - dw, yt + (yb - yt) * 0.25f, x + dw, yb, 0);
        g.line(x - dw, yt + (yb - yt) * 0.25f, x + dw, yb);
        g.line(x + dw, yt + (yb - yt) * 0.25f, x - dw, yb);
        G3.roofX(g, x, y, h, o.hw + 6, o.hh + 8, o.height * 0.45f, 0xFF5D4037);
    }

    private static void scarecrow(Gfx g, float x, float y, float h, int v) {
        g.setColor(0xFF6D4C33);
        g.setStrokeWidth(3.5f);
        g.line(x, G3.vy(y, 0), x, G3.vy(y, h * 0.85f));
        g.line(x - 26, G3.vy(y, h * 0.62f), x + 26, G3.vy(y, h * 0.62f));
        // shirt
        int shirt = v == 1 ? 0xFF1565C0 : 0xFFC62828;
        P[0] = x - 22;
        P[1] = G3.vy(y, h * 0.66f);
        P[2] = x + 22;
        P[3] = G3.vy(y, h * 0.66f);
        P[4] = x + 12;
        P[5] = G3.vy(y, h * 0.32f);
        P[6] = x - 12;
        P[7] = G3.vy(y, h * 0.32f);
        g.linearGradient(x - 22, 0, Proj.lit(shirt, 1.1f), x + 22, 0, Proj.lit(shirt, 0.7f));
        g.fillPoly(P, 4);
        g.setColor(0xFFE6C66B);
        g.setStrokeWidth(2f);
        g.line(x - 26, G3.vy(y, h * 0.62f), x - 30, G3.vy(y, h * 0.55f));
        g.line(x + 26, G3.vy(y, h * 0.62f), x + 30, G3.vy(y, h * 0.55f));
        G3.sphere(g, x, y, h * 0.78f, 8, 0xFFE8D7A8);
        g.setColor(0xFF8D6E3F);
        g.fillOval(x, G3.vy(y, h * 0.86f), 15, 5);
        g.fillOval(x, G3.vy(y, h * 0.9f), 8, 6);
    }

    private static void well(Gfx g, float x, float y, float r, float h) {
        G3.cylinder(g, x, y, 0, r, h * 0.4f, 0xFF8D8A84, 0xFF2E3B3F);
        g.setColor(0x33000000);
        g.setStrokeWidth(1f);
        for (int k = 1; k < 3; k++) g.line(x - r, G3.vy(y, h * 0.4f * k / 3), x + r, G3.vy(y, h * 0.4f * k / 3));
        G3.box(g, x - r * 0.9f, y, 0, 3, 3, h * 0.85f, 0xFF6D4C33);
        G3.box(g, x + r * 0.9f, y, 0, 3, 3, h * 0.85f, 0xFF6D4C33);
        G3.roofX(g, x, y, h * 0.8f, r * 1.15f, r * 0.7f, h * 0.3f, 0xFF7B4B2A);
    }

    private static void doghouse(Gfx g, Obstacle o) {
        float x = o.x, y = o.y, h = o.height * 0.6f;
        G3.box(g, x, y, 0, o.hw, o.hh, h, 0xFFB5793F);
        float yt = G3.vy(y + o.hh, h), yb = G3.vy(y + o.hh, 0);
        g.setColor(0x33000000);
        g.setStrokeWidth(1f);
        for (float k = 0.25f; k < 1f; k += 0.25f) g.line(x - o.hw, yt + (yb - yt) * k, x + o.hw, yt + (yb - yt) * k);
        // arched door
        float dw = o.hw * 0.38f;
        g.setColor(0xFF2B1D12);
        g.fillRect(x - dw, yt + (yb - yt) * 0.35f + dw * 0.5f, x + dw, yb);
        g.fillCircle(x, yt + (yb - yt) * 0.35f + dw * 0.5f, dw);
        G3.roofX(g, x, y, h, o.hw + 5, o.hh + 6, o.height * 0.42f, 0xFFB23A2E);
        // name plate
        g.setColor(0xFFF5F5F5);
        g.fillRect(x - 9, yt + 2, x + 9, yt + 7);
        g.setColor(0xFF5D4037);
        g.text("BELLO", x, yt + 6.5f, 5.5f, Gfx.ALIGN_CENTER, true);
    }

    // ------------------------------------------------------------------ construction site

    private static void barricade(Gfx g, Obstacle o) {
        boolean alongX = o.hw >= o.hh;
        float len = alongX ? o.hw : o.hh;
        for (int s = -1; s <= 1; s += 2) {
            float px = alongX ? o.x + s * len * 0.8f : o.x, py = alongX ? o.y : o.y + s * len * 0.8f;
            G3.box(g, px, py, 0, 3, 3, o.height, 0xFFBDBDBD);
            G3.box(g, px, py, 0, alongX ? 4 : 9, alongX ? 9 : 4, 3, 0xFF616161);
        }
        float z = o.height * 0.55f;
        if (alongX) {
            float yt = G3.vy(o.y + 2, z + 11), yb = G3.vy(o.y + 2, z);
            g.setColor(0xFFF5F5F5);
            g.fillRect(o.x - len, yt, o.x + len, yb);
            g.setColor(0xFFD32F2F);
            for (float px = o.x - len; px < o.x + len; px += 16) {
                P[0] = px;
                P[1] = yb;
                P[2] = px + 8;
                P[3] = yb;
                P[4] = Math.min(o.x + len, px + 16);
                P[5] = yt;
                P[6] = Math.min(o.x + len, px + 8);
                P[7] = yt;
                g.fillPoly(P, 4);
            }
            g.setColor(0x44000000);
            g.fillRect(o.x - len, yt, o.x + len, yt + 1.2f);
        } else {
            G3.box(g, o.x, o.y, z, 2, len, 11, 0xFFE53935);
            for (float py = o.y - len + 8; py < o.y + len; py += 16) G3.boxFlat(g, o.x, py, z, 2.1f, 4, 11.2f, 0xFFF5F5F5, 0xFFF5F5F5);
        }
        // warning lamp
        g.setColor(0xFFFFB300);
        g.fillCircle(o.x + (alongX ? len * 0.8f : 0), G3.vy(o.y + (alongX ? 0 : len * 0.8f), o.height + 5), 4);
    }

    private static void bricks(Gfx g, Obstacle o) {
        G3.box(g, o.x, o.y, 0, o.hw + 2, o.hh + 2, 5, 0xFFA1887F);
        G3.box(g, o.x, o.y, 5, o.hw, o.hh, o.height - 5, 0xFFB5523B);
        float yt = G3.vy(o.y + o.hh, o.height), yb = G3.vy(o.y + o.hh, 5);
        g.setColor(0x66E0D0C0);
        g.setStrokeWidth(0.8f);
        int rows = 4;
        for (int k = 1; k < rows; k++) g.line(o.x - o.hw, yt + (yb - yt) * k / rows, o.x + o.hw, yt + (yb - yt) * k / rows);
        for (int k = 0; k < rows; k++) {
            float y0 = yt + (yb - yt) * k / rows, y1 = yt + (yb - yt) * (k + 1) / rows;
            for (float px = o.x - o.hw + (k % 2) * 6 + 6; px < o.x + o.hw; px += 12) g.line(px, y0, px, y1);
        }
    }

    private static void excavator(Gfx g, Obstacle o) {
        float x = o.x, y = o.y;
        int yel = 0xFFF9A825;
        // tracks
        G3.box(g, x, y - o.hh * 0.62f, 0, o.hw, o.hh * 0.3f, 16, 0xFF2B2B2B);
        G3.box(g, x, y + o.hh * 0.62f, 0, o.hw, o.hh * 0.3f, 16, 0xFF2B2B2B);
        // body
        G3.box(g, x - o.hw * 0.1f, y, 16, o.hw * 0.7f, o.hh * 0.85f, 30, yel);
        // cab
        G3.box(g, x + o.hw * 0.25f, y - o.hh * 0.3f, 46, o.hw * 0.28f, o.hh * 0.45f, 34, yel);
        float yt = G3.vy(y - o.hh * 0.3f + o.hh * 0.45f, 78), yb = G3.vy(y - o.hh * 0.3f + o.hh * 0.45f, 52);
        g.setColor(0xFF4FC3F7);
        g.fillRect(x + o.hw * 0.25f - o.hw * 0.22f, yt, x + o.hw * 0.25f + o.hw * 0.22f, yb);
        g.setColor(0x66FFFFFF);
        g.fillRect(x + o.hw * 0.07f, yt + 2, x + o.hw * 0.15f, yb - 2);
        // arm reaching forward (+x), bucket on the ground
        float ax0 = x + o.hw * 0.5f, ay = y + o.hh * 0.3f;
        g.setColor(Proj.lit(yel, 0.85f));
        g.setStrokeWidth(11f);
        float ax1 = x + o.hw + 40, az1 = 110, ax2 = x + o.hw + 70, az2 = 30;
        g.line(ax0, G3.vy(ay, 40), ax1, G3.vy(ay, az1));
        g.setStrokeWidth(8f);
        g.line(ax1, G3.vy(ay, az1), ax2, G3.vy(ay, az2));
        g.setColor(0xFF424242);
        P[0] = ax2 - 14;
        P[1] = G3.vy(ay, az2 + 6);
        P[2] = ax2 + 14;
        P[3] = G3.vy(ay, az2 + 2);
        P[4] = ax2 + 10;
        P[5] = G3.vy(ay, az2 - 22);
        P[6] = ax2 - 12;
        P[7] = G3.vy(ay, az2 - 18);
        g.fillPoly(P, 4);
    }

    private static void mixer(Gfx g, float x, float y, float r) {
        G3.box(g, x, y, 0, r * 0.9f, r * 0.5f, 18, 0xFF616161);
        G3.cylinderY(g, x - r * 0.5f, y + r * 0.6f, 0, 2, 9, 0xFF212121, 0xFF424242);
        G3.cylinderY(g, x + r * 0.5f, y + r * 0.6f, 0, 2, 9, 0xFF212121, 0xFF424242);
        G3.ellipsoid(g, x, y, 42, r * 0.85f, r * 0.7f, 26, 0xFFEF6C00);
        float cy = G3.vy(y, 42);
        g.setColor(0x66FFFFFF);
        g.setStrokeWidth(3f);
        g.line(x - r * 0.5f, cy - 12, x + r * 0.3f, cy + 10);
        g.setColor(0xFF263238);
        g.fillOval(x + r * 0.55f, G3.vy(y, 60), 9, 6);
    }

    private static void container(Gfx g, Obstacle o, int col) {
        G3.box(g, o.x, o.y, 0, o.hw, o.hh, o.height, col);
        float yt = G3.vy(o.y + o.hh, o.height), yb = G3.vy(o.y + o.hh, 0);
        g.setColor(0x33000000);
        g.setStrokeWidth(1.5f);
        for (float px = o.x - o.hw + 6; px < o.x + o.hw; px += 7) g.line(px, yt + 2, px, yb - 2);
        float ytb = G3.vy(o.y - o.hh, o.height);
        g.setColor(0x22000000);
        for (float k = 1; k < 6; k++) g.line(o.x - o.hw, ytb + (yt - ytb) * k / 6, o.x + o.hw, ytb + (yt - ytb) * k / 6);
    }

    private static void crane(Gfx g, float x, float y, float h) {
        int yel = 0xFFF9A825;
        G3.box(g, x, y, 0, 34, 34, 24, 0xFF9E9E9E);
        float m = 9;
        G3.box(g, x, y, 24, m, m, h - 24, yel);
        // lattice
        float yt = G3.vy(y + m, h), yb = G3.vy(y + m, 24);
        g.setColor(0x88B07A00);
        g.setStrokeWidth(1.2f);
        int seg = 16;
        for (int k = 0; k < seg; k++) {
            float a = yb + (yt - yb) * k / seg, b = yb + (yt - yb) * (k + 1) / seg;
            g.line(x - m, a, x + m, b);
            g.line(x - m, b, x + m, b);
        }
        // jib and counter-jib
        G3.box(g, x + 70, y, h, 110, 5, 9, yel);
        G3.box(g, x - 50, y, h, 40, 6, 9, yel);
        G3.box(g, x - 78, y, h - 14, 12, 9, 14, 0xFF757575);
        G3.box(g, x + 6, y - 6, h - 4, 12, 9, 16, 0xFF455A64);
        g.setColor(0xFF424242);
        g.setStrokeWidth(1f);
        g.line(x, G3.vy(y, h + 40), x + 170, G3.vy(y, h + 9));
        g.line(x, G3.vy(y, h + 40), x - 80, G3.vy(y, h + 9));
        G3.box(g, x, y, h, 3, 3, 40, yel);
        g.line(x + 150, G3.vy(y, h), x + 150, G3.vy(y, h - 90));
        G3.box(g, x + 150, y, h - 100, 6, 6, 10, 0xFF616161);
    }

    private static void sign(Gfx g, float x, float y, float h) {
        g.setColor(0xFF9E9E9E);
        g.setStrokeWidth(3f);
        g.line(x, G3.vy(y, 0), x, G3.vy(y, h * 0.7f));
        float cy = G3.vy(y, h * 0.78f);
        P[0] = x;
        P[1] = cy - 17;
        P[2] = x + 17;
        P[3] = cy + 12;
        P[4] = x - 17;
        P[5] = cy + 12;
        g.setColor(0xFFD32F2F);
        g.fillPoly(P, 3);
        P[0] = x;
        P[1] = cy - 10;
        P[2] = x + 11;
        P[3] = cy + 8;
        P[4] = x - 11;
        P[5] = cy + 8;
        g.setColor(0xFFFFFFFF);
        g.fillPoly(P, 3);
        g.setColor(0xFF212121);
        g.setStrokeWidth(1.6f);
        g.line(x - 4, cy + 6, x + 1, cy - 3);
        g.fillCircle(x + 2, cy - 4, 1.6f);
        g.line(x + 1, cy - 1, x + 5, cy + 6);
    }

    private static void pipes(Gfx g, Obstacle o) {
        boolean alongX = o.hw >= o.hh;
        float len = alongX ? o.hw : o.hh, rr = (alongX ? o.hh : o.hw) / 2.1f;
        for (int k = 0; k < 3; k++) {
            float off = k == 2 ? 0 : (k == 0 ? -rr : rr);
            float z = k == 2 ? rr * 1.6f : 0;
            if (alongX) G3.cylinderX(g, o.x, o.y + off, z, len, rr, 0xFFA8A49A, 0xFF5E5A52);
            else G3.cylinderY(g, o.x + off, o.y, z, len, rr, 0xFFA8A49A, 0xFF5E5A52);
        }
    }

    // ------------------------------------------------------------------ backyard

    private static void gnome(Gfx g, float x, float y, float r, float h, int v, int c) {
        int coat = c != 0 ? c : (v == 0 ? 0xFF1E88E5 : (v == 1 ? 0xFF43A047 : 0xFF8E24AA));
        G3.cylinder(g, x - r * 0.3f, y, 0, r * 0.25f, 5, 0xFF5D4037);
        G3.cylinder(g, x + r * 0.3f, y, 0, r * 0.25f, 5, 0xFF5D4037);
        G3.frustum(g, x, y, 4, r * 0.75f, r * 0.5f, h * 0.42f, coat, 0);
        G3.cylinder(g, x, y, h * 0.3f, r * 0.62f, 2.5f, 0xFF3E2723);
        G3.sphere(g, x, y, h * 0.58f, r * 0.42f, 0xFFFFCCBC);
        // beard
        float cy = G3.vy(y + r * 0.2f, h * 0.55f);
        P[0] = x - r * 0.4f;
        P[1] = cy - 2;
        P[2] = x + r * 0.4f;
        P[3] = cy - 2;
        P[4] = x;
        P[5] = cy + r * 0.75f;
        g.setColor(0xFFF5F5F5);
        g.fillPoly(P, 3);
        g.setColor(0xFFE57373);
        g.fillCircle(x, cy - r * 0.15f, r * 0.12f);
        G3.cone(g, x, y, h * 0.66f, r * 0.48f, h * 0.36f, 0xFFD32F2F);
    }

    private static void pot(Gfx g, float x, float y, float r, float h, int v) {
        G3.frustum(g, x, y, 0, r * 0.72f, r, h * 0.55f, 0xFFC4683B, 0xFF4E342E);
        G3.cylinder(g, x, y, h * 0.5f, r * 1.04f, 4, 0xFFB65A2F, 0xFF4E342E);
        int leaf = 0xFF4C8A2A;
        for (int i = 0; i < 5; i++) {
            float a = i * 1.26f + v;
            G3.sphere(g, x + M.cos(a) * r * 0.45f, y + M.sin(a) * r * 0.3f, h * 0.75f + (i % 2) * 6, r * 0.45f, leaf);
        }
        int fl = v == 0 ? 0xFFE91E63 : (v == 1 ? 0xFFFFEB3B : 0xFFFF7043);
        for (int i = 0; i < 6; i++) {
            float a = i * 1.05f + v * 0.5f;
            g.setColor(fl);
            g.fillCircle(x + M.cos(a) * r * 0.55f, G3.vy(y + M.sin(a) * r * 0.35f, h * 0.95f + (i % 3) * 3), r * 0.16f);
        }
    }

    private static void shed(Gfx g, Obstacle o) {
        float x = o.x, y = o.y, h = o.height * 0.62f;
        G3.box(g, x, y, 0, o.hw, o.hh, h, 0xFF8D6E4F);
        float yt = G3.vy(y + o.hh, h), yb = G3.vy(y + o.hh, 0);
        g.setColor(0x26000000);
        g.setStrokeWidth(1f);
        for (float px = x - o.hw + 9; px < x + o.hw; px += 9) g.line(px, yt, px, yb);
        g.setColor(0xFF5D4037);
        g.fillRect(x - 20, yt + (yb - yt) * 0.2f, x + 20, yb);
        g.setColor(0xFFFFE082);
        g.fillCircle(x + 14, yt + (yb - yt) * 0.6f, 2);
        g.setColor(0xFF90CAF9);
        g.fillRect(x + o.hw * 0.45f, yt + (yb - yt) * 0.25f, x + o.hw * 0.8f, yt + (yb - yt) * 0.55f);
        G3.roofX(g, x, y, h, o.hw + 8, o.hh + 10, o.height * 0.38f, 0xFF455A64);
    }

    private static void hedge(Gfx g, Obstacle o) {
        G3.box(g, o.x, o.y, 0, o.hw, o.hh, o.height, 0xFF3D6E2A);
        // leafy bumps on top
        boolean alongX = o.hw >= o.hh;
        float len = alongX ? o.hw : o.hh;
        for (float f = -len + 10; f <= len - 6; f += 14) {
            float px = alongX ? o.x + f : o.x, py = alongX ? o.y : o.y + f;
            G3.sphere(g, px, py, o.height - 2, 9, 0xFF4C8A2A);
        }
    }

    private static void grill(Gfx g, float x, float y, float r, float h) {
        g.setColor(0xFF424242);
        g.setStrokeWidth(2f);
        for (int k = 0; k < 3; k++) {
            float a = k * 2.1f + 0.4f;
            g.line(x + M.cos(a) * r * 0.8f, G3.vy(y + M.sin(a) * r * 0.8f, 0), x, G3.vy(y, h * 0.55f));
        }
        G3.ellipsoid(g, x, y, h * 0.62f, r, r, r * 0.6f, 0xFF263238);
        g.setColor(0xFF9E9E9E);
        g.fillCircle(x, G3.vy(y, h * 0.62f + r * 0.6f), 2.5f);
    }

    private static void pool(Gfx g, float x, float y, float r, float h, float time) {
        G3.cylinder(g, x, y, 0, r, h, 0xFF29B6F6, 0xFF4FC3F7);
        float cy = G3.vy(y, h);
        g.setColor(0xFF4FA8D8);
        g.fillOval(x, cy, r - 6, (r - 6) * Proj.K);
        g.radialGradient(x - r * 0.3f, cy - r * 0.25f, r, 0xFF8FD8F5, 0xFF2B8CC4);
        g.fillOval(x, cy + 1, r - 7, (r - 7) * Proj.K);
        g.setColor(0x55FFFFFF);
        g.setStrokeWidth(1.5f);
        for (int k = 0; k < 3; k++) {
            float rr = (r - 10) * (0.3f + 0.3f * k) + (time * 6 % 8);
            g.strokeCircle(x + 10, cy + 4, Math.min(rr, r - 9));
        }
        // floating ring
        g.setColor(0xFFFF7043);
        g.setStrokeWidth(5f);
        g.strokeCircle(x - r * 0.35f, cy + r * 0.1f, r * 0.18f);
    }

    private static void chair(Gfx g, Obstacle o) {
        float x = o.x, y = o.y;
        int col = o.color != 0 ? o.color : 0xFFF5F5F5;
        g.setColor(Proj.lit(col, 0.75f));
        g.setStrokeWidth(2.5f);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                float px = x + sx * o.hw * 0.8f, py = y + sy * o.hh * 0.8f;
                g.line(px, G3.vy(py, 0), px, G3.vy(py, 22));
            }
        }
        G3.box(g, x, y, 22, o.hw, o.hh, 3, col);
        G3.box(g, x, y - o.hh + 2, 25, o.hw, 2, 24, col);
    }

    // ------------------------------------------------------------------ minigolf

    private static void flag(Gfx g, float x, float y, float h, float time) {
        g.setColor(0xFFEEEEEE);
        g.setStrokeWidth(2.2f);
        g.line(x, G3.vy(y, 0), x, G3.vy(y, h));
        float top = G3.vy(y, h), wave = M.sin(time * 4) * 3;
        P[0] = x;
        P[1] = top;
        P[2] = x + 26;
        P[3] = top + 7 + wave;
        P[4] = x;
        P[5] = top + 15;
        g.setColor(0xFFE53935);
        g.fillPoly(P, 3);
        g.setColor(0xFF212121);
        g.fillOval(x, G3.vy(y, 0), 7, 5);
    }

    private static void bench(Gfx g, Obstacle o) {
        float x = o.x, y = o.y;
        boolean alongX = o.hw >= o.hh;
        float len = alongX ? o.hw : o.hh;
        for (int s = -1; s <= 1; s += 2) {
            float px = alongX ? x + s * len * 0.8f : x, py = alongX ? y : y + s * len * 0.8f;
            G3.box(g, px, py, 0, 3, 3, 14, 0xFF424242);
        }
        for (int k = 0; k < 3; k++) {
            float off = (k - 1) * 5;
            if (alongX) G3.box(g, x, y + off, 14, len, 2, 3, 0xFF9C6B3C);
            else G3.box(g, x + off, y, 14, 2, len, 3, 0xFF9C6B3C);
        }
        if (alongX) G3.box(g, x, y - 9, 18, len, 1.5f, 10, 0xFF8D5E33);
    }

    private static void lighthouse(Gfx g, float x, float y, float r, float h) {
        int bands = 5;
        for (int k = 0; k < bands; k++) {
            float z0 = h * 0.78f * k / bands, z1 = h * 0.78f * (k + 1) / bands;
            float r0 = r * (1 - 0.35f * k / bands), r1 = r * (1 - 0.35f * (k + 1) / bands);
            G3.frustum(g, x, y, z0, r0, r1, z1 - z0, k % 2 == 0 ? 0xFFE53935 : 0xFFF5F5F5, 0);
        }
        float rt = r * 0.65f;
        G3.cylinder(g, x, y, h * 0.78f, rt * 0.9f, h * 0.1f, 0xFFFFF59D, 0xFFFFF176);
        G3.cone(g, x, y, h * 0.88f, rt, h * 0.12f, 0xFF424242);
    }

    // ------------------------------------------------------------------ cemetery

    private static void grave(Gfx g, Obstacle o) {
        float x = o.x, y = o.y, h = o.height;
        float hw = o.box ? o.hw : o.r, hh = o.box ? o.hh : o.r * 0.4f;
        int stone = o.variant == 1 ? 0xFF7D7A75 : (o.variant == 2 ? 0xFF8F8C86 : 0xFF6E6C68);
        // mound / base
        G3.box(g, x, y, 0, hw + 3, hh + 3, 4, 0xFF5A5650);
        float zt = h - hw;
        G3.box(g, x, y, 4, hw, hh, zt - 4, stone);
        // rounded top (front silhouette)
        float cy = G3.vy(y + hh, zt);
        g.linearGradient(x - hw, 0, Proj.lit(stone, 0.85f), x + hw, 0, Proj.lit(stone, 0.6f));
        g.fillOval(x, cy, hw, hw * 0.95f);
        g.setColor(Proj.lit(stone, 0.95f));
        g.fillOval(x, cy - hh * 2 * Proj.K, hw, hw * 0.95f);
        g.linearGradient(x - hw, 0, Proj.lit(stone, 0.85f), x + hw, 0, Proj.lit(stone, 0.6f));
        g.fillRect(x - hw, cy - hh * 2 * Proj.K, x + hw, cy);
        g.setColor(Proj.lit(stone, 0.7f));
        g.fillRect(x - hw, cy, x + hw, cy + 0.6f);
        // engraved cross / lines
        g.setColor(0x66222222);
        g.setStrokeWidth(1.4f);
        float fy = G3.vy(y + hh, zt * 0.7f);
        g.line(x, fy - 7, x, fy + 6);
        g.line(x - 4, fy - 3, x + 4, fy - 3);
        g.line(x - hw * 0.5f, G3.vy(y + hh, zt * 0.32f), x + hw * 0.5f, G3.vy(y + hh, zt * 0.32f));
        // moss
        g.setColor(0x664E6B2E);
        g.fillOval(x - hw * 0.5f, G3.vy(y + hh, 8), hw * 0.45f, 3);
    }

    private static void cross(Gfx g, float x, float y, float h, int v) {
        int col = v == 1 ? 0xFF5D4632 : 0xFF77746E;
        G3.box(g, x, y, 0, 8, 6, 4, 0xFF55524D);
        G3.box(g, x, y, 4, 3.5f, 3, h - 4, col);
        G3.box(g, x, y, h * 0.62f, 13, 3, 6, col);
    }

    private static void obelisk(Gfx g, float x, float y, float r, float h) {
        G3.box(g, x, y, 0, r * 1.3f, r * 1.3f, 8, 0xFF6E6C68);
        G3.frustumSquare(g, x, y, 8, r, r * 0.6f, h * 0.82f, 0xFF85827C);
        float zt = 8 + h * 0.82f, rt = r * 0.6f;
        P[0] = x - rt;
        P[1] = G3.vy(y + rt, zt);
        P[2] = x + rt;
        P[3] = G3.vy(y + rt, zt);
        P[4] = x;
        P[5] = G3.vy(y, h);
        g.setColor(0xFF6E6B66);
        g.fillPoly(P, 3);
    }

    private static void ironFence(Gfx g, Obstacle o) {
        boolean alongX = o.hw >= o.hh;
        float len = alongX ? o.hw : o.hh;
        g.setColor(0xFF1C1C1F);
        g.setStrokeWidth(2f);
        float h = o.height;
        for (float f = -len; f <= len + 0.1f; f += 9) {
            float px = alongX ? o.x + f : o.x, py = alongX ? o.y : o.y + f;
            g.line(px, G3.vy(py, 0), px, G3.vy(py, h));
            P[0] = px - 2.5f;
            P[1] = G3.vy(py, h);
            P[2] = px + 2.5f;
            P[3] = G3.vy(py, h);
            P[4] = px;
            P[5] = G3.vy(py, h + 6);
            g.fillPoly(P, 3);
        }
        g.setStrokeWidth(2.5f);
        for (int k = 0; k < 2; k++) {
            float z = h * (0.2f + 0.6f * k);
            if (alongX) g.line(o.x - len, G3.vy(o.y, z), o.x + len, G3.vy(o.y, z));
            else g.line(o.x, G3.vy(o.y - len, z), o.x, G3.vy(o.y + len, z));
        }
    }

    private static void pumpkin(Gfx g, float x, float y, float r, float time) {
        int col = 0xFFEF6C00;
        float z = r * 0.7f;
        G3.ellipsoid(g, x - r * 0.42f, y, z, r * 0.62f, r * 0.8f, r * 0.68f, Proj.lit(col, 0.9f));
        G3.ellipsoid(g, x + r * 0.42f, y, z, r * 0.62f, r * 0.8f, r * 0.68f, Proj.lit(col, 0.85f));
        G3.ellipsoid(g, x, y, z, r * 0.65f, r * 0.85f, r * 0.72f, col);
        float cy = G3.vy(y + r * 0.6f, z);
        // glowing face
        float glow = 0.75f + 0.25f * M.sin(time * 9) * M.sin(time * 5.3f);
        int lit = M.mix(0xFFFF8F00, 0xFFFFF176, glow);
        g.setColor(M.alpha(0xFFFFD54F, 0.25f * glow));
        g.fillCircle(x, cy, r * 1.6f);
        g.setColor(lit);
        P[0] = x - r * 0.45f;
        P[1] = cy - r * 0.15f;
        P[2] = x - r * 0.2f;
        P[3] = cy - r * 0.4f;
        P[4] = x - r * 0.1f;
        P[5] = cy - r * 0.12f;
        g.fillPoly(P, 3);
        P[0] = x + r * 0.45f;
        P[1] = cy - r * 0.15f;
        P[2] = x + r * 0.2f;
        P[3] = cy - r * 0.4f;
        P[4] = x + r * 0.1f;
        P[5] = cy - r * 0.12f;
        g.fillPoly(P, 3);
        g.fillRoundRect(x - r * 0.4f, cy + r * 0.05f, x + r * 0.4f, cy + r * 0.25f, r * 0.1f);
        g.setColor(0xFF33691E);
        g.setStrokeWidth(3f);
        float ty = G3.vy(y, z + r * 0.68f);
        g.line(x, ty, x + 3, ty - 7);
    }

    private static void lantern(Gfx g, float x, float y, float h, float time) {
        g.setColor(0xFF263238);
        g.setStrokeWidth(3f);
        g.line(x, G3.vy(y, 0), x, G3.vy(y, h - 10));
        float cy = G3.vy(y, h);
        float flick = 0.85f + 0.15f * M.sin(time * 13) * M.sin(time * 7.1f);
        g.radialGradient(x, cy, 34, M.alpha(0xFFFFE082, 0.45f * flick), 0x00FFE082);
        g.fillCircle(x, cy, 34);
        g.setColor(0xFF263238);
        g.fillRect(x - 7, cy - 10, x + 7, cy + 9);
        g.setColor(M.mix(0xFFFFB300, 0xFFFFF59D, flick));
        g.fillRect(x - 5, cy - 7, x + 5, cy + 7);
        P[0] = x - 9;
        P[1] = cy - 10;
        P[2] = x + 9;
        P[3] = cy - 10;
        P[4] = x;
        P[5] = cy - 18;
        g.setColor(0xFF263238);
        g.fillPoly(P, 3);
    }
}
