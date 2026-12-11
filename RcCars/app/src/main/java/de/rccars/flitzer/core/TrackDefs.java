package de.rccars.flitzer.core;

import java.util.Random;

/**
 * The eight built-in tracks, ordered from easy to hard. Layouts, decoration and hazards are original designs
 * for this game; each layout is a band wound around a chain of circles, like a real circuit with
 * straights, sweepers, hairpins and chicanes. The road narrows to needle eyes and widens on the
 * straights; every track hides a shortcut that the map does not show.
 * Features are placed by world position; {@link #f} turns a position into a fraction of the lap.
 */
public final class TrackDefs {
    private TrackDefs() {
    }

    public static TrackDef[] all() {
        TrackDef[] a = new TrackDef[count()];
        for (int i = 0; i < a.length; i++) a[i] = get(i);
        return a;
    }

    public static int count() {
        return 8;
    }

    public static TrackDef get(int i) {
        switch (i) {
            case 1:
                return site();
            case 2:
                return farm();
            case 3:
                return yard();
            case 4:
                return ring();
            case 5:
                return golf();
            case 6:
                return haunted();
            case 7:
                return arena();
            default:
                return pond();
        }
    }


    // ------------------------------------------------------------------ helpers

    /** Clearance of props behind the walls. */
    static final float PROP_GAP = 34f;

    /**
     * Centerline control points of a loop wound around a chain of circles (cx, cy, signed radius;
     * positive turns right on screen, negative left), joined by their common tangents.
     */
    public static float[] belt(float... c) {
        int n = c.length / 3;
        double[] ax = new double[n], ay = new double[n], bx = new double[n], by = new double[n], len = new double[n];
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double sa = c[i * 3 + 2], sb = c[j * 3 + 2];
            double dx = c[j * 3] - c[i * 3], dy = c[j * 3 + 1] - c[i * 3 + 1];
            double k = sb - sa, l = Math.sqrt(Math.max(1, dx * dx + dy * dy - k * k));
            double th = Math.atan2(dy, dx) - Math.atan2(k, l);
            double rx = -Math.sin(th), ry = Math.cos(th);
            ax[i] = c[i * 3] - rx * sa;
            ay[i] = c[i * 3 + 1] - ry * sa;
            bx[i] = c[j * 3] - rx * sb;
            by[i] = c[j * 3 + 1] - ry * sb;
            len[i] = l;
        }
        float[] out = new float[4096];
        int m = 0;
        final double step = 20;
        for (int i = 0; i < n; i++) {
            double cx = c[i * 3], cy = c[i * 3 + 1], s = c[i * 3 + 2], r = Math.abs(s);
            int p = (i + n - 1) % n;
            double a0 = Math.atan2(by[p] - cy, bx[p] - cx), a1 = Math.atan2(ay[i] - cy, ax[i] - cx);
            double d = s > 0 ? mod(a1 - a0, 2 * Math.PI) : -mod(a0 - a1, 2 * Math.PI);
            int arcN = Math.max(1, (int) (Math.abs(d) * r / step));
            for (int k = 0; k < arcN; k++) {
                double a = a0 + d * k / arcN;
                out[m++] = (float) (cx + r * Math.cos(a));
                out[m++] = (float) (cy + r * Math.sin(a));
            }
            int lineN = Math.max(1, (int) (len[i] / step));
            for (int k = 0; k < lineN; k++) {
                double u = k / (double) lineN;
                out[m++] = (float) (ax[i] + (bx[i] - ax[i]) * u);
                out[m++] = (float) (ay[i] + (by[i] - ay[i]) * u);
            }
        }
        return java.util.Arrays.copyOf(out, m);
    }

    private static double mod(double a, double b) {
        double r = a % b;
        return r < 0 ? r + b : r;
    }

    /** Fraction of the closed control polyline nearest to (x, y), for the start line. */
    public static float startAt(float[] ctrl, float x, float y) {
        int n = ctrl.length / 2;
        double total = 0, at = 0, best = 1e18;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double d = (ctrl[i * 2] - x) * (ctrl[i * 2] - x) + (ctrl[i * 2 + 1] - y) * (ctrl[i * 2 + 1] - y);
            if (d < best) {
                best = d;
                at = total;
            }
            total += Math.hypot(ctrl[j * 2] - ctrl[i * 2], ctrl[j * 2 + 1] - ctrl[i * 2 + 1]);
        }
        return (float) (at / total);
    }

    private static Path path(TrackDef d) {
        return Path.loop(d.ctrl, d.startFrac, Track.SPACING, d.halfWidth);
    }

    /** The centerline with road widths: triples of (x, y, factor) set the width near those points. */
    private static Path path(TrackDef d, float... keys) {
        Path p = path(d);
        for (int i = 0; i + 2 < keys.length; i += 3) d.width(f(p, keys[i], keys[i + 1]), keys[i + 2]);
        p.widths(d.widths);
        return p;
    }

    /** A shortcut that the map does not show: a worn trail behind a gap in the wall. */
    private static void hidden(TrackDef d, Path p, int wall, float x0, float y0, float x1, float y1, float... pts) {
        d.hiddenShortcuts = true;
        d.branchWall = wall;
        d.shortcut(f(p, x0, y0), f(p, x1, y1), 0.8f, 0.3f, pts);
    }

    /** Power-up spots: triples of (x, y, lateral as a share of the half width). */
    private static void pickups(TrackDef d, Path p, float... v) {
        for (int i = 0; i + 2 < v.length; i += 3) d.pickup(f(p, v[i], v[i + 1]), v[i + 2]);
    }

    /**
     * A row of props beside the road between two lap fractions, behind the wall on one side
     * (side +1 right, -1 left); spots that are not clear are skipped.
     */
    private static void row(TrackDef d, Path p, int[] kinds, float f0, float f1, float step, int side, float rad,
                            float extra) {
        float span = f1 >= f0 ? f1 - f0 : f1 + 1 - f0;
        int k = 0;
        for (float s = 0; s <= span; s += step, k++) {
            int i = Math.round((f0 + s) % 1f * p.n) % p.n;
            float lat = side * (p.w[i] + d.wallMargin + PROP_GAP + rad + extra);
            prop(d, p, kinds[k % kinds.length], p.offX(i, lat), p.offY(i, lat), rad);
        }
    }

    /** Fraction of the lap closest to world point (x, y). */
    private static float f(Path p, float x, float y) {
        return p.nearestGlobal(x, y) / (float) p.n;
    }

    /** Distance from (x, y) to the nearest road edge of the main loop and the shortcuts. */
    private static float roadGap(TrackDef d, Path p, float x, float y) {
        int i = p.nearestGlobal(x, y);
        float best = M.len(p.px[i] - x, p.py[i] - y) - p.w[i];
        for (int b = 0; b < d.branches.size(); b++) {
            TrackDef.BranchDef bd = d.branches.get(b);
            int from = Math.round(bd.fromFrac * p.n) % p.n, to = Math.round(bd.toFrac * p.n) % p.n;
            float px = p.px[from], py = p.py[from];
            for (int k = 0; k <= bd.pts.length / 2; k++) {
                float qx = k < bd.pts.length / 2 ? bd.pts[k * 2] : p.px[to];
                float qy = k < bd.pts.length / 2 ? bd.pts[k * 2 + 1] : p.py[to];
                best = Math.min(best, M.sqrt(Track.segDistSq(x, y, px, py, qx, qy)) - p.hw * bd.width);
                px = qx;
                py = qy;
            }
        }
        return best;
    }

    /** True if a prop of radius rad at (x, y) keeps the given spacing to all obstacles placed so far. */
    private static boolean free(TrackDef d, float x, float y, float rad, float space) {
        for (int k = 0; k < d.obstacles.size(); k++) {
            Obstacle o = d.obstacles.get(k);
            if (M.len(o.x - x, o.y - y) < o.extent() + rad + space) return false;
        }
        return true;
    }

    /**
     * Fills a rectangle densely with props behind the walls: kinds are picked at random, radius
     * between rmin and rmax; keepOut holds ellipses (cx, cy, rx, ry) to leave free.
     */
    static void fill(TrackDef d, Path p, Random r, int count, float x0, float y0, float x1, float y1,
                             int[] kinds, float rmin, float rmax, float... keepOut) {
        int placed = 0, tries = 0;
        while (placed < count && tries < count * 40) {
            tries++;
            float x = x0 + r.nextFloat() * (x1 - x0), y = y0 + r.nextFloat() * (y1 - y0);
            float rad = rmin + r.nextFloat() * (rmax - rmin);
            if (x < Track.WALL + rad + 6 || y < Track.WALL + rad + 6 || x > d.worldW - Track.WALL - rad - 6
                    || y > d.worldH - Track.WALL - rad - 6) continue;
            if (roadGap(d, p, x, y) < d.wallMargin + PROP_GAP + rad) continue;
            boolean bad = false;
            for (int k = 0; k + 3 < keepOut.length; k += 4) {
                float u = (x - keepOut[k]) / keepOut[k + 2], v = (y - keepOut[k + 1]) / keepOut[k + 3];
                if (u * u + v * v < 1) bad = true;
            }
            if (bad || !free(d, x, y, rad, 5)) continue;
            d.circle(kinds[r.nextInt(kinds.length)], x, y, rad);
            placed++;
        }
    }

    /** Places a circle prop if the spot is clear of roads and other props. */
    static void prop(TrackDef d, Path p, int kind, float x, float y, float rad) {
        if (roadGap(d, p, x, y) < d.wallMargin + PROP_GAP - 6 + rad || !free(d, x, y, rad, 2)) return;
        d.circle(kind, x, y, rad);
    }

    /** Places a box prop if its corners are clear of roads. */
    static void boxProp(TrackDef d, Path p, int kind, float x, float y, float hw, float hh, int color) {
        float need = d.wallMargin + PROP_GAP - 10;
        if (roadGap(d, p, x - hw, y - hh) < need || roadGap(d, p, x + hw, y - hh) < need
                || roadGap(d, p, x - hw, y + hh) < need || roadGap(d, p, x + hw, y + hh) < need
                || roadGap(d, p, x, y) < need + Math.min(hw, hh)) return;
        d.box(kind, x, y, hw, hh, color);
    }

    /** A winding stream: a chain of overlapping ellipses through the given points. */
    private static void creek(TrackDef d, int type, float w, float... pts) {
        for (int i = 0; i + 3 < pts.length; i += 2) {
            float x0 = pts[i], y0 = pts[i + 1], x1 = pts[i + 2], y1 = pts[i + 3];
            float len = M.len(x1 - x0, y1 - y0);
            int steps = Math.max(1, (int) (len / (w * 1.2f)));
            for (int k = 0; k < steps; k++) {
                float u = (k + 0.5f) / steps;
                float ww = w * (0.9f + 0.2f * M.sin(i * 1.7f + k * 2.3f));
                d.zone(type, x0 + (x1 - x0) * u, y0 + (y1 - y0) * u, len / steps * 0.75f + ww * 0.3f, ww,
                        (float) Math.atan2(y1 - y0, x1 - x0));
            }
        }
    }

    // ------------------------------------------------------------------ 1 pond (easy)

    static TrackDef pond() {
        final float hw = 64f;
        float[] c = belt(1700, 360, 220, 2115, 650, 150, 2040, 1030, -100, 2135, 1350, 130, 1600, 1290, 220, 740, 380, -215,
                325, 700, -165, 570, 1040, 105, 330, 1350, -150, 800, 1320, -170);
        TrackDef d = new TrackDef("Seerosenteich", "Eine Acht um Teich und Schilf", TrackDef.THEME_POND,
                2400, 1650, hw, startAt(c, 1680, 1508), c);
        d.difficulty(1, 0.92f, 1f);
        d.offroad(0.75f, 0.9f, 0.7f);
        Path p = path(d, 1680, 1508, 1.2f, 1360, 1150, 1.0f, 1050, 620, 0.82f, 760, 165, 1.25f, 160, 690, 1.3f,
                440, 1060, 1.0f, 150, 1350, 1.25f, 700, 1480, 1.1f, 1350, 520, 1.0f, 1600, 150, 1.3f, 2220, 470, 1.0f,
                1950, 1020, 0.85f, 2240, 1380, 1.0f);
        Random r = new Random(11);
        // a muddy fishermen's trail along the west bank cuts off the reed bend
        hidden(d, p, Theme.BARRIER_LOGS, 175, 800, 200, 1300, 140, 960, 150, 1150);
        d.zone(Track.MUD, 146, 1060, 34, 70);
        // the pond in the eastern infield; a brook runs from it across the top straight (a shallow ford)
        d.zone(Track.DEEP, 1660, 770, 235, 245);
        d.zone(Track.DEEP, 1690, 1130, 150, 95, 0.2f);
        d.zone(Track.DEEP, 1850, 560, 105, 110);
        creek(d, Track.WATER, 40, 1700, 540, 1690, 380, 1715, 230, 1700, 90, 1712, 0);
        // a reed marsh in the western infield
        d.zone(Track.WATER, 830, 690, 120, 70, -0.6f);
        d.zone(Track.MUD, 770, 820, 60, 38, 0.3f);
        d.hump(f(p, 640, 1495), 0, 110, 0, 12);
        // walls: planks along the pond, stones by the marsh, logs on the western bend
        d.border(f(p, 2235, 560), f(p, 2140, 1250), 0, Theme.BARRIER_PLANKS);
        d.border(f(p, 1185, 885), f(p, 760, 165), 0, Theme.BARRIER_STONES);
        d.border(f(p, 540, 920), f(p, 180, 1380), 0, Theme.BARRIER_LOGS);
        // animals: frogs by the road, ducks on the water
        d.critter(Critter.FROG, f(p, 2235, 600), 0, hw + 40, 0);
        d.critter(Critter.FROG, f(p, 1355, 1280), 0, hw + 40, 0);
        d.critter(Critter.FROG, f(p, 1000, 470), 0, hw + 40, 0);
        d.critter(Critter.FROG, f(p, 600, 1500), 0, hw + 40, 0);
        d.critterAt(Critter.DUCK, 1660, 760, 150, 0);
        d.critterAt(Critter.DUCK, 1700, 1120, 90, 0);
        d.critterAt(Critter.DUCK, 1850, 560, 60, 0);
        d.critterAt(Critter.DUCK, 830, 690, 60, 0);
        d.critterAt(Critter.BIRD, 1200, 1300, 0, 0);
        d.critterAt(Critter.BIRD, 500, 450, 0, 0);
        d.critterAt(Critter.BIRD, 2000, 1450, 0, 0);
        // water plants, jetty, stones, beds
        d.decor(TrackDef.DECOR_LILY, 1650, 760, 160, 150);
        d.decor(TrackDef.DECOR_LILY, 1700, 1130, 100, 60);
        d.decor(TrackDef.DECOR_LILY, 1850, 560, 70, 70);
        d.decor(TrackDef.DECOR_LILY, 830, 690, 70, 40);
        d.decor(TrackDef.DECOR_JETTY, 1500, 800, 70, 14, 0, 0);
        d.decor(TrackDef.DECOR_JETTY, 1880, 1000, 60, 12, -1.2f, 0);
        d.decor(TrackDef.DECOR_STONES, 1440, 1000, 60, 50);
        d.decor(TrackDef.DECOR_STONES, 1900, 380, 50, 40);
        d.decor(TrackDef.DECOR_STONES, 680, 430, 70, 50);
        d.decor(TrackDef.DECOR_FLOWERBED, 900, 1120, 80, 40);
        d.decor(TrackDef.DECOR_FLOWERBED, 2280, 1000, 40, 90);
        d.decor(TrackDef.DECOR_PATCH, 640, 1250, 160, 80, 0, 0x443E2E1E);
        d.decor(TrackDef.DECOR_PATCH, 1250, 120, 160, 70, 0, 0x443E2E1E);
        // reeds around the water
        for (int k = 0; k < 28; k++) {
            float a = k / 28f * M.TAU;
            prop(d, p, Obstacle.REEDS, 1660 + M.cos(a) * 262, 770 + M.sin(a) * 272, 18 + (k % 3) * 2);
        }
        for (int k = 0; k < 12; k++) {
            float a = k / 12f * M.TAU;
            prop(d, p, Obstacle.REEDS, 1690 + M.cos(a) * 175, 1130 + M.sin(a) * 118, 17);
            prop(d, p, Obstacle.REEDS, 830 + M.cos(a) * 145, 690 + M.sin(a) * 92, 16);
        }
        prop(d, p, Obstacle.WILLOW, 1420, 600, 18);
        prop(d, p, Obstacle.WILLOW, 1950, 760, 17);
        prop(d, p, Obstacle.WILLOW, 1460, 1180, 17);
        prop(d, p, Obstacle.WILLOW, 640, 560, 16);
        prop(d, p, Obstacle.WILLOW, 980, 900, 16);
        prop(d, p, Obstacle.WILLOW, 2300, 120, 17);
        boxProp(d, p, Obstacle.LOG, 1000, 1000, 50, 11, 0);
        boxProp(d, p, Obstacle.LOG, 420, 1240, 40, 10, 0);
        boxProp(d, p, Obstacle.LOG, 2000, 1200, 44, 10, 0);
        // bushes and trees lining the roads, then everything in between
        int[] line = {Obstacle.BUSH, Obstacle.TREE, Obstacle.BUSH, Obstacle.ROCK};
        row(d, p, line, 0.70f, 0.80f, 0.012f, -1, 15, 4);
        row(d, p, line, 0.14f, 0.26f, 0.012f, -1, 15, 4);
        row(d, p, line, 0.46f, 0.56f, 0.012f, 1, 15, 4);
        float[] keep = {1660, 770, 270, 280, 1690, 1130, 180, 125, 1850, 560, 135, 140, 830, 690, 160, 105, 146, 1060, 60, 100,
                1700, 300, 40, 300};
        fill(d, p, r, 150, 40, 40, 2360, 1610, new int[]{Obstacle.BUSH, Obstacle.BUSH, Obstacle.ROCK, Obstacle.REEDS}, 9, 17,
                keep);
        fill(d, p, r, 60, 40, 40, 2360, 1610, new int[]{Obstacle.TREE, Obstacle.TREE, Obstacle.STUMP, Obstacle.BUSH}, 13, 18,
                keep);
        pickups(d, p, 1360, 1170, 0.3f, 1010, 470, 0, 500, 270, -0.3f, 175, 650, 0, 520, 1490, 0.3f, 1070, 1180, -0.3f,
                1400, 500, 0, 1960, 240, 0.3f, 2000, 990, 0);
        return d;
    }

    // ------------------------------------------------------------------ 2 construction site (easy)

    static TrackDef site() {
        final float hw = 62f;
        float[] c = belt(1880, 370, 190, 2160, 830, -150, 1950, 1270, 170, 560, 360, -220, 290, 630, -150, 660, 900, 115,
                300, 1220, -150, 950, 1260, -160);
        TrackDef d = new TrackDef("Baustelle", "Überführung, Schotterbett und Schikane", TrackDef.THEME_SITE,
                2400, 1600, hw, startAt(c, 820, 1410), c);
        d.difficulty(2, 0.94f, 0.7f);
        d.offroad(0.7f, 0.88f, 0.8f);
        Path p = path(d, 820, 1410, 1.25f, 1400, 760, 1.3f, 2100, 830, 0.66f, 1950, 1440, 1.0f, 1500, 450, 1.2f,
                560, 140, 1.0f, 140, 640, 0.9f, 780, 900, 0.72f, 170, 1250, 1.0f, 1150, 1180, 0.9f);
        Random r = new Random(23);
        // the flyover lifts the north-west diagonal over the north-east one
        d.bridge(f(p, 1630, 1179), f(p, 1081, 597), 52, 180);
        // a trail between the material piles cuts off the western loop
        hidden(d, p, Theme.BARRIER_PLANKS, 150, 600, 160, 1190, 140, 780, 140, 1000);
        // deep loose gravel across the wide north-east diagonal: best taken with the turbo
        d.zone(Track.GRAVEL, 1500, 650, 150, 118, -1.03f);
        // a drain pipe on the south-west bend, a kicker after the start
        d.tunnel(f(p, 520, 1040), f(p, 330, 1100), TrackDef.TUNNEL_PIPE);
        d.kicker(f(p, 1030, 1330), 0, 90, 0, 24);
        // sand pit in the eastern infield, mud and a puddle
        d.zone(Track.SAND, 1760, 860, 160, 110, 0.3f);
        d.relZone(Track.MUD, f(p, 1950, 1440), 0, 70, 48);
        d.relZone(Track.WATER, f(p, 250, 1300), 0, 60, 44);
        // walls: concrete along the diagonals, tyres around the west hairpin, tubes in the chicane
        d.border(f(p, 1135, 1250), f(p, 1550, 550), 0, Theme.BARRIER_JERSEY);
        d.border(f(p, 1620, 1160), f(p, 1060, 570), 0, Theme.BARRIER_JERSEY);
        d.border(f(p, 185, 510), f(p, 735, 800), 0, Theme.BARRIER_TIRES);
        d.border(f(p, 2070, 365), f(p, 2095, 1165), 0, Theme.BARRIER_TUBE);
        // hazards: a slow wrecking ball in the chicane, a road roller on the top straight
        d.critter(Critter.WRECKER, f(p, 2020, 900), 0, hw + 10, 3.4f);
        d.critter(Critter.ROLLER, f(p, 560, 190), 0, hw - 10, 60);
        d.critterAt(Critter.BIRD, 1350, 300, 0, 0);
        d.critterAt(Critter.BIRD, 1750, 850, 0, 0);
        d.critterAt(Critter.BIRD, 600, 500, 0, 0);
        // machines and material
        boxProp(d, p, Obstacle.EXCAVATOR, 1800, 700, 60, 42, 0);
        prop(d, p, Obstacle.MIXER, 1660, 1010, 28);
        prop(d, p, Obstacle.CRANE, 1350, 300, 30);
        prop(d, p, Obstacle.CRANE, 600, 520, 30);
        boxProp(d, p, Obstacle.CONTAINER, 2320, 600, 30, 90, 0xFF1E88E5);
        boxProp(d, p, Obstacle.CONTAINER, 2320, 1100, 30, 90, 0);
        boxProp(d, p, Obstacle.CONTAINER, 1480, 1420, 90, 30, 0xFF43A047);
        boxProp(d, p, Obstacle.CONTAINER, 1200, 90, 90, 30, 0xFFE53935);
        boxProp(d, p, Obstacle.PIPES, 720, 1180, 70, 22, 0);
        boxProp(d, p, Obstacle.PIPES, 1700, 1460, 60, 22, 0);
        boxProp(d, p, Obstacle.PIPES, 500, 420, 60, 20, 0);
        boxProp(d, p, Obstacle.BRICKS, 1280, 420, 34, 26, 0);
        boxProp(d, p, Obstacle.BRICKS, 760, 470, 30, 24, 0);
        boxProp(d, p, Obstacle.BRICKS, 1900, 1050, 30, 24, 0);
        boxProp(d, p, Obstacle.BRICKS, 430, 950, 30, 24, 0);
        d.decor(TrackDef.DECOR_TARMAC, 1480, 1420, 150, 70);
        d.decor(TrackDef.DECOR_GRAVEL, 1350, 300, 150, 110);
        d.decor(TrackDef.DECOR_GRAVEL, 600, 520, 130, 110);
        d.decor(TrackDef.DECOR_GRAVEL, 1800, 700, 120, 90);
        d.decor(TrackDef.DECOR_PLANKS, 700, 1180, 40, 30);
        d.decor(TrackDef.DECOR_MUDTRACKS, 2290, 850, 60, 30, 1.2f, 0);
        d.decor(TrackDef.DECOR_MUDTRACKS, 1000, 1530, 160, 26, 0.05f, 0);
        d.decor(TrackDef.DECOR_MUDTRACKS, 1750, 900, 120, 30, -0.5f, 0);
        int[] line = {Obstacle.BARREL, Obstacle.SIGN, Obstacle.BARREL, Obstacle.ROCK};
        row(d, p, line, 0.56f, 0.66f, 0.01f, 1, 12, 2);
        row(d, p, line, 0.18f, 0.24f, 0.01f, -1, 12, 2);
        row(d, p, line, 0.95f, 0.08f, 0.012f, -1, 12, 2);
        float[] keep = {1760, 860, 190, 140, 1350, 300, 90, 90, 600, 520, 90, 90, 1500, 650, 190, 160, 140, 900, 70, 330};
        fill(d, p, r, 110, 40, 40, 2360, 1560,
                new int[]{Obstacle.BARREL, Obstacle.SIGN, Obstacle.ROCK, Obstacle.BUSH, Obstacle.BARREL}, 9, 15, keep);
        for (int i = 0; i < 34; i++) {
            float x = 60 + r.nextFloat() * 2280, y = 60 + r.nextFloat() * 1480;
            boxProp(d, p, Obstacle.CRATE, x, y, 14 + r.nextFloat() * 8, 14 + r.nextFloat() * 8, 0);
        }
        // pushable cones and drums
        d.rel(Obstacle.CONE, f(p, 2075, 700), hw * 0.45f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 2060, 1000), -hw * 0.45f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 560, 150), -hw * 0.5f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 1950, 1440), hw * 0.5f, 9, 0.12f);
        d.rel(Obstacle.BARREL, f(p, 1200, 1170), -hw * 0.5f, 14, 0.6f);
        d.rel(Obstacle.BARREL, f(p, 180, 1250), hw * 0.5f, 14, 0.6f);
        pickups(d, p, 1240, 1050, 0.3f, 1700, 330, 0, 2060, 1050, 0, 1700, 1250, -0.3f, 1200, 700, 0.3f, 400, 170, 0,
                520, 800, -0.3f, 300, 1320, 0);
        return d;
    }

    // ------------------------------------------------------------------ 3 farm (medium)

    static TrackDef farm() {
        final float hw = 62f;
        float[] c = belt(2010, 1250, -150, 1640, 860, 115, 2010, 390, -150, 1500, 120, 180, 930, 330, -150, 1250, 760, 140,
                760, 860, 150, 330, 520, -150, 300, 1250, -160, 1100, 1300, 150);
        TrackDef d = new TrackDef("Bauernhof", "Scheune, Feldweg und Hühner", TrackDef.THEME_FARM,
                2300, 1550, hw, startAt(c, 1750, 1380), c);
        d.difficulty(3, 0.96f, 0.4f);
        d.offroad(0.62f, 0.85f, 1.0f);
        Path p = path(d, 1750, 1380, 1.25f, 1760, 860, 0.7f, 2150, 620, 1.0f, 1700, 140, 1.3f, 1150, 230, 1.0f,
                1350, 830, 0.78f, 600, 950, 1.1f, 180, 700, 1.3f, 650, 1350, 1.15f, 1100, 1150, 0.85f);
        Random r = new Random(31);
        // a field path along the eastern fence skips the bend around the farmyard
        hidden(d, p, Theme.BARRIER_HAY, 2175, 1180, 2170, 440, 2180, 1000, 2185, 800, 2180, 600);
        // the barn over the top straight
        d.tunnel(f(p, 1600, 255), f(p, 1420, 262), TrackDef.TUNNEL_BARN);
        // duck pond in the farmyard; its brook crosses the lower lane (a ford) into a little pool
        d.zone(Track.DEEP, 1980, 820, 80, 110);
        creek(d, Track.WATER, 38, 1960, 920, 1950, 1030, 1920, 1120, 1890, 1210);
        d.zone(Track.DEEP, 1890, 1220, 50, 30);
        // bumps on the long lanes
        d.hump(f(p, 560, 1330), 0, 110, 0, 15);
        d.hump(f(p, 150, 1000), 0, 110, 0, 15);
        d.relZone(Track.MUD, f(p, 520, 620), 0, 80, 52);
        d.relZone(Track.MUD, f(p, 1140, 920), 0, 70, 50);
        // walls: plank fences along the fields, hay bales around the hairpin
        d.border(f(p, 230, 400), f(p, 135, 1265), 0, Theme.BARRIER_PLANKS);
        d.border(f(p, 1320, 260), f(p, 940, 490), 0, Theme.BARRIER_HAY);
        d.border(f(p, 490, 1355), f(p, 1320, 1200), 0, Theme.BARRIER_PLANKS);
        // swings, moles, chickens
        d.critter(Critter.SWING, f(p, 155, 820), 0, hw + 6, 2.8f);
        d.critter(Critter.SWING, f(p, 700, 1290), 0, hw + 8, 3.1f);
        d.critter(Critter.MOLE, f(p, 1200, 255), 16, 0, 0);
        d.critter(Critter.MOLE, f(p, 1150, 570), -18, 0, 0);
        d.critter(Critter.MOLE, f(p, 900, 980), 14, 0, 0);
        d.critter(Critter.MOLE, f(p, 1880, 1050), -14, 0, 0);
        d.critterAt(Critter.CHICKEN, 1880, 820, 110, 0);
        d.critterAt(Critter.CHICKEN, 1820, 900, 90, 0);
        d.critterAt(Critter.CHICKEN, 1500, 450, 120, 0);
        d.critterAt(Critter.CHICKEN, 420, 1050, 100, 0);
        d.critterAt(Critter.BIRD, 1000, 1100, 0, 0);
        d.critterAt(Critter.BIRD, 1800, 600, 0, 0);
        d.critterAt(Critter.BIRD, 400, 300, 0, 0);
        // the farmyard between the lanes, the barn yard under the top straight
        boxProp(d, p, Obstacle.BARN, 1560, 450, 100, 55, 0);
        prop(d, p, Obstacle.WELL, 1830, 780, 22);
        boxProp(d, p, Obstacle.TRACTOR, 1280, 430, 46, 26, 0);
        boxProp(d, p, Obstacle.TROUGH, 1860, 960, 36, 12, 0);
        boxProp(d, p, Obstacle.FENCE, 1750, 1180, 90, 4, 0);
        prop(d, p, Obstacle.HAYROLL, 2060, 650, 22);
        prop(d, p, Obstacle.HAYROLL, 1750, 420, 22);
        prop(d, p, Obstacle.HAYROLL, 940, 330, 24);
        prop(d, p, Obstacle.HAYROLL, 1000, 1080, 22);
        boxProp(d, p, Obstacle.HAY, 1100, 1090, 34, 20, 0);
        boxProp(d, p, Obstacle.HAY, 300, 1450, 34, 20, 0);
        d.decor(TrackDef.DECOR_MUDTRACKS, 1450, 470, 140, 36, 0.1f, 0);
        d.decor(TrackDef.DECOR_MUDTRACKS, 1880, 860, 100, 30, 1.2f, 0);
        d.zone(Track.MUD, 1350, 520, 60, 36);
        // fields
        d.decor(TrackDef.DECOR_CROPS, 420, 1000, 120, 150);
        d.decor(TrackDef.DECOR_FIELD, 380, 650, 70, 120);
        d.decor(TrackDef.DECOR_CROPS, 1100, 430, 110, 60);
        d.decor(TrackDef.DECOR_FIELD, 900, 1100, 120, 40);
        d.decor(TrackDef.DECOR_CROPS, 1300, 60, 300, 36);
        d.decor(TrackDef.DECOR_FIELD, 1500, 1460, 260, 50);
        d.circle(Obstacle.SCARECROW, 420, 1000, 12);
        d.circle(Obstacle.SCARECROW, 1100, 430, 12);
        int[] line = {Obstacle.TREE, Obstacle.BUSH, Obstacle.HAYROLL, Obstacle.BUSH};
        row(d, p, line, 0.27f, 0.38f, 0.012f, -1, 15, 4);
        row(d, p, line, 0.78f, 0.86f, 0.012f, 1, 15, 4);
        row(d, p, new int[]{Obstacle.FENCE, Obstacle.MILKCAN, Obstacle.BUSH}, 0.56f, 0.62f, 0.01f, -1, 12, 2);
        float[] keep = {420, 1000, 140, 170, 380, 650, 90, 140, 1100, 430, 130, 80, 900, 1100, 130, 50, 1300, 60, 320, 50,
                1560, 450, 130, 85, 1980, 820, 100, 130, 1500, 1460, 280, 60, 2180, 800, 60, 420};
        fill(d, p, r, 100, 40, 40, 2260, 1510,
                new int[]{Obstacle.BUSH, Obstacle.HAYROLL, Obstacle.MILKCAN, Obstacle.BUSH, Obstacle.ROCK}, 9, 16, keep);
        fill(d, p, r, 36, 40, 40, 2260, 1510, new int[]{Obstacle.TREE}, 14, 17, keep);
        // loose milk cans
        d.rel(Obstacle.MILKCAN, f(p, 1500, 140), -hw * 0.6f, 10, 0.25f);
        d.rel(Obstacle.MILKCAN, f(p, 1520, 140), -hw * 0.3f, 10, 0.25f);
        d.rel(Obstacle.MILKCAN, f(p, 300, 1405), hw * 0.5f, 10, 0.25f);
        pickups(d, p, 2010, 1110, 0, 1880, 600, 0.3f, 1900, 230, -0.3f, 1100, 230, 0, 1000, 510, 0.3f, 900, 990, -0.3f,
                330, 480, 0, 160, 1150, 0.3f, 900, 1260, 0);
        return d;
    }

    // ------------------------------------------------------------------ 4 garden (medium)

    static TrackDef yard() {
        final float hw = 58f;
        float[] c = belt(320, 330, 130, 1000, 300, 120, 1250, 570, -120, 1940, 320, 130, 1970, 800, 120, 1500, 870, -120,
                1700, 1240, 120, 900, 1240, 120, 950, 860, -115, 330, 1100, 130);
        TrackDef d = new TrackDef("Garten", "Gartentisch, Pool – und eine riesige Katze", TrackDef.THEME_YARD,
                2200, 1500, hw, startAt(c, 192, 700), c);
        d.difficulty(4, 0.98f, 0.2f);
        d.offroad(0.7f, 0.9f, 0.7f);
        Path p = path(d, 192, 700, 1.25f, 600, 140, 1.0f, 1080, 200, 0.85f, 1150, 600, 0.75f, 1600, 350, 1.2f,
                2050, 600, 1.0f, 1750, 880, 0.8f, 1450, 700, 0.72f, 1350, 1000, 0.85f, 1800, 1250, 1.0f, 1300, 1350, 1.3f,
                760, 1250, 0.85f, 950, 760, 0.75f, 500, 1050, 1.1f, 260, 1150, 1.0f);
        Random r = new Random(41);
        // a trodden path through the hedge and across the lawn
        hidden(d, p, Theme.BARRIER_HEDGE, 192, 420, 1060, 470, 500, 380, 800, 420);
        // the garden table over the top straight
        float t0 = f(p, 470, 186), t1 = f(p, 770, 180);
        d.tunnel(t0, t1, TrackDef.TUNNEL_TABLE);
        for (int s = -1; s <= 1; s += 2) {
            d.rel(Obstacle.TABLE_LEG, t0 + 0.002f, s * (hw + 32), 7, 0);
            d.rel(Obstacle.TABLE_LEG, t1 - 0.002f, s * (hw + 32), 7, 0);
        }
        d.decor(TrackDef.DECOR_PATIO, 620, 180, 250, 100);
        d.kicker(f(p, 1530, 490), 0, 90, 0, 24);
        d.relZone(Track.WATER, f(p, 2080, 560), 0, 60, 44);
        d.relZone(Track.WATER, f(p, 1300, 1360), 0, 60, 44);
        // sandbox between the southern hairpins
        d.zone(Track.SAND, 1290, 1120, 130, 50);
        d.decor(TrackDef.DECOR_SANDBOX, 1290, 1120, 150, 56);
        // walls: the garden hose along the lawn, tyres by the sandbox
        d.border(f(p, 2070, 330), f(p, 2088, 800), 0, Theme.BARRIER_TUBE);
        d.border(f(p, 1600, 1360), f(p, 1000, 1360), 0, Theme.BARRIER_TIRES);
        // the big cats lie in wait by the road; the dog guards its kennel by the lawn path
        float catLat = hw + d.wallMargin + 62;
        d.critter(Critter.CAT, f(p, 1150, 1360), catLat, 0, 0);
        d.critter(Critter.CAT, f(p, 1600, 430), -catLat, 0, 0);
        d.critter(Critter.CAT, f(p, 650, 970), catLat, 0, 0);
        d.critterAt(Critter.DOG, 420, 560, 120, 0);
        boxProp(d, p, Obstacle.DOGHOUSE, 360, 560, 30, 24, 0);
        d.critterAt(Critter.BIRD, 1650, 600, 0, 0);
        d.critterAt(Critter.BIRD, 700, 1350, 0, 0);
        // garden furniture and beds
        d.circle(Obstacle.POOL, 640, 640, 95);
        boxProp(d, p, Obstacle.SHED, 420, 1330, 80, 55, 0);
        prop(d, p, Obstacle.GRILL, 1800, 540, 16);
        boxProp(d, p, Obstacle.CHAIR, 1720, 620, 16, 14, 0);
        boxProp(d, p, Obstacle.CHAIR, 1880, 470, 16, 14, 0);
        boxProp(d, p, Obstacle.CHAIR, 1900, 620, 16, 14, 0);
        d.decor(TrackDef.DECOR_PATIO, 1820, 560, 120, 90);
        prop(d, p, Obstacle.BIRDBATH, 2120, 1100, 16);
        prop(d, p, Obstacle.BIRDBATH, 900, 600, 15);
        d.decor(TrackDef.DECOR_FLOWERBED, 1250, 960, 110, 36);
        d.decor(TrackDef.DECOR_FLOWERBED, 1500, 110, 200, 46);
        d.decor(TrackDef.DECOR_FLOWERBED, 760, 560, 60, 110);
        d.decor(TrackDef.DECOR_FLOWERBED, 2120, 1300, 60, 140);
        d.decor(TrackDef.DECOR_LEAVES, 860, 300, 110, 60);
        d.decor(TrackDef.DECOR_LEAVES, 1700, 1000, 90, 60);
        d.decor(TrackDef.DECOR_HOSE, 1450, 1200, 90, 14, 0.4f, 0);
        int[] gn = {0xFFE53935, 0xFF1E88E5, 0xFFFDD835, 0xFF43A047};
        float[] gnomes = {350, 1250, 520, 1220, 1250, 1010, 1600, 1100, 1700, 700, 2120, 1400, 860, 680, 2060, 140, 1150,
                830, 330, 820, 1400, 230, 2000, 1000};
        for (int i = 0; i < gnomes.length; i += 2) {
            if (roadGap(d, p, gnomes[i], gnomes[i + 1]) > d.wallMargin + PROP_GAP + 9 && free(d, gnomes[i], gnomes[i + 1], 9, 4))
                d.circle(Obstacle.GNOME, gnomes[i], gnomes[i + 1], 9, gn[(i / 2) % 4]);
        }
        int[] line = {Obstacle.POT, Obstacle.BUSH, Obstacle.POT, Obstacle.TREE};
        row(d, p, line, 0.96f, 0.04f, 0.01f, -1, 13, 2);
        row(d, p, line, 0.62f, 0.72f, 0.012f, -1, 13, 2);
        row(d, p, new int[]{Obstacle.HEDGE, Obstacle.BUSH}, 0.26f, 0.34f, 0.01f, 1, 14, 2);
        float[] keep = {640, 640, 115, 115, 1290, 1120, 170, 80, 420, 560, 140, 110, 620, 180, 270, 120, 1820, 560, 140, 110,
                1150, 1215, 80, 80, 1512, 321, 80, 80, 559, 871, 80, 80, 620, 420, 480, 70};
        fill(d, p, r, 110, 40, 40, 2160, 1460, new int[]{Obstacle.BUSH, Obstacle.POT, Obstacle.BUSH, Obstacle.POT}, 9, 15,
                keep);
        fill(d, p, r, 26, 40, 40, 2160, 1460, new int[]{Obstacle.TREE}, 14, 17, keep);
        d.rel(Obstacle.BALL, f(p, 1820, 1240), hw * 0.4f, 15, 0xFFE53935, 0.3f);
        d.rel(Obstacle.BALL, f(p, 1000, 180), -hw * 0.3f, 13, 0xFF1E88E5, 0.3f);
        d.rel(Obstacle.BALL, f(p, 800, 1100), 0, 12, 0xFFFDD835, 0.25f);
        pickups(d, p, 192, 470, 0, 900, 175, 0.3f, 1300, 600, 0, 1900, 230, -0.3f, 2000, 950, 0.3f, 1500, 900, 0,
                1700, 1350, -0.3f, 900, 1300, 0, 330, 1100, 0.3f);
        return d;
    }

    // ------------------------------------------------------------------ 5 race circuit (hard)

    static TrackDef ring() {
        final float hw = 56f;
        float[] c = belt(500, 1400, 180, 300, 900, -150, 420, 360, 130, 1100, 180, -140, 2030, 400, 170, 760, 820, -150,
                1950, 1000, 140, 900, 1300, -100, 2060, 1480, 110);
        TrackDef d = new TrackDef("Kurvenring", "Haarnadeln und Kurven dicht an dicht", TrackDef.THEME_CIRCUIT,
                2400, 1740, hw, startAt(c, 1200, 1590), c);
        d.difficulty(5, 1.0f, 0.1f);
        d.offroad(0.65f, 0.85f, 0.9f);
        Path p = path(d, 1200, 1590, 1.3f, 330, 900, 1.05f, 1100, 330, 1.15f, 2200, 400, 1.0f, 1400, 600, 0.85f,
                610, 820, 0.75f, 1300, 920, 1.05f, 2090, 1000, 0.8f, 1400, 1170, 0.95f, 800, 1300, 0.68f, 1500, 1390, 1.0f,
                2170, 1480, 0.9f);
        Random r = new Random(59);
        // a service road between the billboards cuts through the eastern hairpin
        hidden(d, p, Theme.BARRIER_TIRES, 1640, 890, 1640, 1160, 1640, 1020);
        // gravel traps outside the corners, puddles from the last shower
        d.zone(Track.GRAVEL, 2335, 400, 42, 170);
        d.zone(Track.GRAVEL, 2200, 1010, 44, 130);
        d.zone(Track.GRAVEL, 2305, 1490, 52, 110);
        d.zone(Track.GRAVEL, 250, 1620, 80, 50, 0.7f);
        d.zone(Track.GRAVEL, 200, 150, 70, 50, -0.7f);
        d.relZone(Track.WATER, f(p, 1500, 600), 0, 60, 40);
        d.relZone(Track.WATER, f(p, 330, 1100), 0, 60, 44);
        // walls: tyres in the hairpins, concrete along the main straight
        d.border(f(p, 2060, 1370), f(p, 600, 1590), 0, Theme.BARRIER_JERSEY);
        d.border(f(p, 1900, 230), f(p, 1900, 570), 0, Theme.BARRIER_TIRES);
        d.critterAt(Critter.BIRD, 1300, 760, 0, 0);
        d.critterAt(Critter.BIRD, 600, 1300, 0, 0);
        // grandstands, billboards and floodlights between the lanes
        boxProp(d, p, Obstacle.GRANDSTAND, 800, 460, 150, 38, 0xFFD32F2F);
        boxProp(d, p, Obstacle.GRANDSTAND, 1450, 430, 160, 34, 0xFF1E88E5);
        boxProp(d, p, Obstacle.GRANDSTAND, 640, 1260, 90, 40, 0xFFFDD835);
        boxProp(d, p, Obstacle.BILLBOARD, 1180, 770, 90, 12, 0xFFE53935);
        boxProp(d, p, Obstacle.BILLBOARD, 1720, 740, 80, 12, 0xFF1E88E5);
        boxProp(d, p, Obstacle.BILLBOARD, 1180, 1050, 90, 12, 0xFF43A047);
        boxProp(d, p, Obstacle.BILLBOARD, 1500, 1050, 70, 12, 0xFFFF9100);
        boxProp(d, p, Obstacle.BILLBOARD, 1250, 1290, 80, 10, 0xFF8E24AA);
        boxProp(d, p, Obstacle.BILLBOARD, 1500, 70, 110, 12, 0xFFE53935);
        float[] lights = {560, 600, 1060, 470, 1780, 440, 1960, 400, 2300, 900, 2300, 1250, 560, 1100, 100, 1400, 100, 500,
                1900, 760, 1000, 1640, 1640, 1660};
        for (int i = 0; i < lights.length; i += 2) prop(d, p, Obstacle.FLOODLIGHT, lights[i], lights[i + 1], 14);
        d.decor(TrackDef.DECOR_TARMAC, 800, 560, 120, 30);
        int[] tires = {Obstacle.TIRESTACK, Obstacle.TIRESTACK, Obstacle.CONE};
        row(d, p, tires, 0.27f, 0.36f, 0.008f, 1, 12, 0);
        row(d, p, tires, 0.47f, 0.55f, 0.008f, -1, 12, 0);
        row(d, p, tires, 0.73f, 0.80f, 0.008f, -1, 12, 0);
        row(d, p, new int[]{Obstacle.TREE, Obstacle.BUSH}, 0.08f, 0.22f, 0.01f, 1, 15, 6);
        float[] keep = {2335, 400, 60, 190, 2200, 1010, 64, 150, 2305, 1490, 72, 130, 250, 1620, 100, 70, 200, 150, 90, 70,
                1640, 1020, 70, 160};
        fill(d, p, r, 90, 40, 40, 2360, 1700, new int[]{Obstacle.BUSH, Obstacle.BUSH, Obstacle.TIRESTACK, Obstacle.ROCK},
                9, 15, keep);
        fill(d, p, r, 30, 40, 40, 2360, 1700, new int[]{Obstacle.TREE}, 14, 17, keep);
        d.rel(Obstacle.CONE, f(p, 2200, 1100), hw * 0.4f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 700, 680), -hw * 0.3f, 9, 0.12f);
        d.rel(Obstacle.BARREL, f(p, 1300, 1380), 0, 13, 0.6f);
        pickups(d, p, 330, 1250, 0, 380, 680, 0.3f, 1020, 310, 0, 1600, 270, -0.3f, 1270, 630, 0.3f, 1000, 900, 0,
                1500, 900, -0.3f, 1430, 1190, 0, 1520, 1380, 0.3f);
        return d;
    }

    // ------------------------------------------------------------------ 6 minigolf (hard)

    static TrackDef golf() {
        final float hw = 56f;
        float[] c = belt(330, 330, 140, 980, 545, -105, 1500, 270, 135, 1960, 420, 110, 1620, 820, -95, 1900, 1210, 150,
                1170, 1085, -85, 640, 1260, 120, 230, 1100, 110, 590, 760, -90);
        TrackDef d = new TrackDef("Minigolf", "Windmühle, Wasserloch und Meerjungfrau", TrackDef.THEME_GOLF,
                2200, 1500, hw, startAt(c, 1250, 160), c);
        d.difficulty(6, 1.0f, 0f);
        d.offroad(0.62f, 0.8f, 1.0f);
        d.wallMargin = 6f;
        Path p = path(d, 1300, 180, 1.15f, 1750, 160, 1.15f, 1800, 600, 0.65f, 1980, 1300, 1.25f, 1400, 1050, 1.0f,
                1060, 990, 0.68f, 800, 1360, 1.2f, 150, 1100, 1.0f, 420, 780, 0.7f, 150, 330, 1.3f, 650, 450, 1.0f);
        Random r = new Random(53);
        // a bunker behind the hedge cuts the eastern hairpin
        hidden(d, p, Theme.BARRIER_HEDGE, 1835, 620, 1835, 1015, 1845, 820);
        d.zone(Track.SAND, 1842, 820, 32, 70);
        // the pond in the waist of the course, with the mermaid on her rock
        d.zone(Track.DEEP, 1075, 825, 195, 72);
        d.zone(Track.DEEP, 1000, 805, 110, 68, -0.2f);
        d.zone(Track.DEEP, 1160, 845, 100, 60, 0.15f);
        d.decor(TrackDef.DECOR_LILY, 960, 810, 70, 40);
        d.decor(TrackDef.DECOR_LILY, 1190, 850, 60, 34);
        d.circle(Obstacle.MERMAID, 1080, 822, 24);
        d.critterAt(Critter.DUCK, 1000, 800, 50, 0);
        // the windmill on the south-east straight
        float w0 = f(p, 1700, 1270), w1 = f(p, 1540, 1185);
        d.tunnel(w0, w1, TrackDef.TUNNEL_WINDMILL);
        d.critter(Critter.WINDMILL, w0, 0, 1.6f, 0);
        // a kicker over the water hazard on the north-west diagonal
        d.kicker(f(p, 560, 375), 0, 85, 0, 26);
        d.zone(Track.WATER, 690, 500, 40, 80, 0.76f);
        // hazards: rolling golf balls
        d.critter(Critter.GOLFBALL, f(p, 1680, 195), 0, hw + 30, 150);
        d.critter(Critter.GOLFBALL, f(p, 1990, 1080), 0, hw + 30, 140);
        d.critter(Critter.GOLFBALL, f(p, 130, 1155), 0, hw + 30, 130);
        d.critter(Critter.GOLFBALL, f(p, 815, 620), 0, hw + 30, 140);
        d.critterAt(Critter.BIRD, 1600, 460, 0, 0);
        d.critterAt(Critter.BIRD, 560, 1080, 0, 0);
        // lanes, holes and flags
        d.decor(TrackDef.DECOR_GOLFLANE, 1600, 450, 170, 40, 0.2f, 0);
        d.decor(TrackDef.DECOR_GOLFLANE, 900, 300, 150, 36, -0.3f, 0xFF2A8C40);
        d.decor(TrackDef.DECOR_GOLFLANE, 560, 1080, 120, 34, 0.5f, 0xFF3FA555);
        d.decor(TrackDef.DECOR_GOLFLANE, 700, 180, 120, 30, 0.1f, 0);
        d.decor(TrackDef.DECOR_HOLE, 1730, 480, 8, 8);
        d.decor(TrackDef.DECOR_HOLE, 1010, 260, 8, 8);
        d.decor(TrackDef.DECOR_HOLE, 640, 1130, 8, 8);
        d.decor(TrackDef.DECOR_HOLE, 800, 190, 8, 8);
        d.circle(Obstacle.FLAG, 1732, 476, 6);
        d.circle(Obstacle.FLAG, 1012, 256, 6);
        d.circle(Obstacle.FLAG, 642, 1126, 6);
        d.circle(Obstacle.FLAG, 802, 186, 6);
        d.decor(TrackDef.DECOR_FOUNTAIN, 1170, 1330, 46, 46);
        prop(d, p, Obstacle.LIGHTHOUSE, 1450, 460, 22);
        prop(d, p, Obstacle.LIGHTHOUSE, 860, 420, 22);
        prop(d, p, Obstacle.LIGHTHOUSE, 2100, 820, 22);
        boxProp(d, p, Obstacle.GOLFBLOCK, 1550, 560, 40, 14, 0);
        boxProp(d, p, Obstacle.GOLFBLOCK, 450, 1080, 14, 34, 0);
        boxProp(d, p, Obstacle.GOLFBLOCK, 1320, 1290, 40, 14, 0);
        boxProp(d, p, Obstacle.BENCH, 1000, 1440, 40, 10, 0);
        boxProp(d, p, Obstacle.BENCH, 2150, 600, 10, 40, 0);
        boxProp(d, p, Obstacle.BENCH, 900, 1000, 36, 10, 0);
        int[] line = {Obstacle.BUSH, Obstacle.POT, Obstacle.BUSH, Obstacle.TREE};
        row(d, p, line, 0.02f, 0.10f, 0.01f, -1, 13, 2);
        row(d, p, line, 0.48f, 0.56f, 0.01f, 1, 13, 2);
        row(d, p, line, 0.76f, 0.88f, 0.01f, -1, 13, 2);
        float[] keep = {1075, 825, 230, 110, 1600, 450, 190, 60, 900, 300, 170, 60, 560, 1080, 140, 60, 700, 180, 140, 50,
                1170, 1330, 60, 60, 1842, 820, 60, 220};
        fill(d, p, r, 100, 40, 40, 2160, 1460, new int[]{Obstacle.BUSH, Obstacle.BUSH, Obstacle.ROCK, Obstacle.POT}, 9, 15,
                keep);
        fill(d, p, r, 22, 40, 40, 2160, 1460, new int[]{Obstacle.TREE}, 13, 16, keep);
        d.rel(Obstacle.GOLFBALL, f(p, 1700, 200), -hw * 0.4f, 9, 0.15f);
        d.rel(Obstacle.GOLFBALL, f(p, 400, 1310), hw * 0.4f, 9, 0.15f);
        d.rel(Obstacle.GOLFBALL, f(p, 1300, 1080), hw * 0.3f, 9, 0.15f);
        pickups(d, p, 1500, 200, 0, 2000, 350, -0.3f, 1650, 720, 0, 1950, 1150, 0.3f, 1300, 1080, 0, 900, 1170, -0.3f,
                330, 1320, 0, 500, 650, 0.3f, 280, 230, 0);
        return d;
    }

    // ------------------------------------------------------------------ 7 haunted graveyard (very hard)

    static TrackDef haunted() {
        final float hw = 52f;
        float[] c = belt(1975, 1240, -110, 1870, 330, -100, 1500, 110, 150, 1120, 300, -95, 1420, 700, 90, 1050, 840, -90,
                1280, 1100, 90, 700, 1110, 90, 620, 700, -90, 420, 300, -100, 250, 1230, -100, 1250, 1290, -100);
        TrackDef d = new TrackDef("Geisterfriedhof", "Nadelöhre, Glatteis und Geister – für Profis", TrackDef.THEME_HAUNT,
                2200, 1500, hw, startAt(c, 720, 1358), c);
        d.difficulty(7, 1.02f, 0f);
        Path p = path(d, 720, 1358, 1.25f, 1960, 1300, 0.9f, 1980, 800, 1.1f, 1700, 230, 0.75f, 1450, 270, 0.9f,
                1000, 330, 0.68f, 1450, 620, 0.85f, 1100, 760, 0.68f, 1000, 900, 0.75f, 1350, 1050, 0.7f, 900, 1150, 1.0f,
                600, 1000, 0.8f, 690, 720, 0.68f, 420, 200, 0.72f, 250, 600, 1.2f, 160, 1100, 1.2f, 280, 1300, 0.95f);
        Random r = new Random(67);
        d.offroad(0.62f, 0.82f, 0.95f);
        // a path between the graves cuts the northern loop
        hidden(d, p, Theme.BARRIER_HEDGE, 1520, 235, 1430, 590, 1490, 400);
        // the crypt on the west side
        d.tunnel(f(p, 305, 480), f(p, 262, 760), TrackDef.TUNNEL_CRYPT);
        // hazards
        d.critter(Critter.SCYTHE, f(p, 2060, 820), 0, hw + 14, 2.5f);
        d.critter(Critter.SCYTHE, f(p, 1600, 1372), 0, hw + 12, 2.8f);
        d.critter(Critter.PIT, f(p, 1750, 240), 18, 28, 0);
        d.critter(Critter.PIT, f(p, 1240, 770), -18, 26, 0);
        d.critter(Critter.PIT, f(p, 950, 1376), 18, 28, 0);
        d.critter(Critter.HAND, f(p, 230, 1000), 16, 0, 0);
        d.critter(Critter.HAND, f(p, 1300, 245), -16, 0, 0);
        d.critter(Critter.HAND, f(p, 1240, 520), 16, 0, 0);
        d.critter(Critter.HAND, f(p, 1150, 975), -16, 0, 0);
        d.critter(Critter.HAND, f(p, 660, 900), 16, 0, 0);
        d.critter(Critter.HAND, f(p, 1960, 1100), -14, 0, 0);
        d.critter(Critter.GHOST, f(p, 2065, 600), 0, 150, 0.5f);
        d.critter(Critter.GHOST, f(p, 950, 1195), 0, 150, 0.6f);
        d.critter(Critter.GHOST, f(p, 420, 200), 0, 150, 0.45f);
        d.critterAt(Critter.BAT, 1750, 800, 260, 0);
        d.critterAt(Critter.BAT, 800, 500, 200, 0);
        d.critterAt(Critter.BAT, 450, 900, 180, 0);
        d.critterAt(Critter.BAT, 1300, 420, 150, 0);
        d.relZone(Track.ICE, f(p, 1510, 700), 0, 90, 52);
        d.relZone(Track.ICE, f(p, 960, 840), 0, 90, 52);
        d.relZone(Track.ICE, f(p, 1250, 250), 0, 100, 52);
        d.relZone(Track.MUD, f(p, 2080, 1050), 0, 80, 50);
        d.relZone(Track.MUD, f(p, 160, 1000), 0, 80, 56);
        // walls: iron railings in the chicanes, hedges along the bottom
        d.border(f(p, 1080, 410), f(p, 700, 1200), 0, Theme.BARRIER_IRON);
        d.border(f(p, 300, 1330), f(p, 1900, 1352), 0, Theme.BARRIER_HEDGE);
        // graves in rows, tombs and dead trees
        for (int row = 0; row < 7; row++) {
            for (int k = 0; k < 5; k++) {
                float x = 1620 + k * 80 + (row & 1) * 40, y = 400 + row * 115;
                float jx = x + (r.nextFloat() - 0.5f) * 14, jy = y + (r.nextFloat() - 0.5f) * 8;
                if (roadGap(d, p, jx, jy) < d.wallMargin + PROP_GAP + 12 || !free(d, jx, jy, 14, 4)) continue;
                if (r.nextFloat() < 0.3f) d.circle(Obstacle.CROSS, jx, jy, 10);
                else d.box(Obstacle.GRAVE, jx, jy, 15, 6);
            }
        }
        for (int row = 0; row < 7; row++) {
            for (int k = 0; k < 3; k++) {
                float x = 400 + k * 80 + (row & 1) * 40, y = 460 + row * 105;
                float jx = x + (r.nextFloat() - 0.5f) * 14, jy = y + (r.nextFloat() - 0.5f) * 8;
                if (roadGap(d, p, jx, jy) < d.wallMargin + PROP_GAP + 12 || !free(d, jx, jy, 14, 4)) continue;
                d.box(Obstacle.GRAVE, jx, jy, 15, 6);
            }
        }
        for (int k = 0; k < 9; k++) {
            float x = 800 + k * 70, y = 1240 + (k & 1) * 10;
            if (roadGap(d, p, x, y) < d.wallMargin + PROP_GAP + 12 || !free(d, x, y, 14, 4)) continue;
            if (k % 3 == 1) d.circle(Obstacle.CROSS, x, y, 10);
            else d.box(Obstacle.GRAVE, x, y, 15, 6);
        }
        boxProp(d, p, Obstacle.TOMB, 800, 470, 50, 30, 0);
        boxProp(d, p, Obstacle.TOMB, 1800, 1150, 46, 28, 0);
        boxProp(d, p, Obstacle.TOMB, 1270, 400, 40, 24, 0);
        prop(d, p, Obstacle.OBELISK, 1700, 1000, 18);
        prop(d, p, Obstacle.OBELISK, 480, 1080, 16);
        prop(d, p, Obstacle.OBELISK, 1150, 1180, 15);
        prop(d, p, Obstacle.DEADTREE, 1350, 460, 18);
        prop(d, p, Obstacle.DEADTREE, 2100, 150, 18);
        prop(d, p, Obstacle.DEADTREE, 900, 1000, 17);
        prop(d, p, Obstacle.DEADTREE, 100, 150, 17);
        prop(d, p, Obstacle.DEADTREE, 2120, 1400, 17);
        d.decor(TrackDef.DECOR_GRAVEMOUND, 800, 620, 80, 40);
        d.decor(TrackDef.DECOR_GRAVEMOUND, 1300, 370, 70, 34);
        d.decor(TrackDef.DECOR_LEAVES, 1800, 900, 160, 90);
        d.decor(TrackDef.DECOR_LEAVES, 480, 700, 80, 160);
        d.decor(TrackDef.DECOR_LEAVES, 1100, 1240, 160, 50);
        float[] keep = {1490, 400, 70, 190};
        fill(d, p, r, 80, 40, 40, 2160, 1460,
                new int[]{Obstacle.GRAVE, Obstacle.CROSS, Obstacle.BUSH, Obstacle.DEADTREE, Obstacle.ROCK}, 9, 15, keep);
        // lanterns along the lanes, iron fences on the bends
        TrackDef.BranchDef cut = d.branches.get(0);
        for (int i = 0; i < 30; i++) {
            float fr = i / 30f + 0.01f;
            if (Math.abs(M.wrapAngle((fr - cut.fromFrac) * M.TAU)) < 0.12f
                    || Math.abs(M.wrapAngle((fr - cut.toFrac) * M.TAU)) < 0.12f) continue;
            d.rel(Obstacle.LANTERN, fr, (i % 2 == 0 ? 1 : -1) * (hw + d.wallMargin + 28), 7, 0);
        }
        row(d, p, new int[]{Obstacle.IRONFENCE, Obstacle.DEADTREE, Obstacle.IRONFENCE}, 0.60f, 0.66f, 0.01f, -1, 12, 2);
        d.rel(Obstacle.PUMPKIN, f(p, 2075, 450), hw * 0.5f, 13, 0.5f);
        d.rel(Obstacle.PUMPKIN, f(p, 1300, 780), -hw * 0.4f, 12, 0.5f);
        d.rel(Obstacle.PUMPKIN, f(p, 280, 1100), hw * 0.4f, 13, 0.5f);
        pickups(d, p, 1800, 1360, -0.3f, 1980, 900, 0, 1900, 232, 0, 1150, 260, 0.3f, 1400, 650, 0, 1150, 1000, 0,
                800, 1110, -0.3f, 600, 560, 0, 330, 330, 0.3f, 200, 900, 0);
        return d;
    }

    // ------------------------------------------------------------------ 8 jump arena (hardest)

    static TrackDef arena() {
        final float hw = 56f;
        float[] c = belt(840, 330, 130, 1900, 360, 140, 1050, 620, -120, 1350, 1450, -160, 1950, 900, 200, 700, 1300, -140,
                920, 1530, 80, 330, 1480, 130, 330, 760, 130, 590, 850, -120);
        TrackDef d = new TrackDef("Sprung-Arena", "Zwei Sprünge über die Gegengerade", TrackDef.THEME_ARENA,
                2400, 1750, hw, startAt(c, 1250, 500), c);
        d.difficulty(8, 1.04f, 0f);
        d.offroad(0.6f, 0.8f, 1.0f);
        Path p = path(d, 1300, 205, 1.3f, 2040, 360, 0.85f, 1400, 500, 1.05f, 930, 620, 0.72f, 1090, 1130, 1.1f,
                1350, 1610, 0.64f, 1655, 1117, 1.0f, 2150, 900, 1.15f, 1600, 1125, 1.15f, 560, 1300, 0.75f, 1000, 1530, 0.66f,
                600, 1610, 1.1f, 200, 1200, 1.2f, 330, 630, 0.7f, 590, 970, 0.66f, 710, 600, 1.0f);
        Random r = new Random(71);
        // the dive down the diagonal jumps over the back straight; the back straight jumps the climb back up
        d.jump(f(p, 1006, 873), f(p, 1059, 1035), f(p, 1121, 1225), f(p, 1167, 1368), 46, 34);
        d.jump(f(p, 1905, 1093), f(p, 1755, 1107), f(p, 1555, 1127), f(p, 1396, 1142), 46, 34);
        // a gap between the hay bales cuts the northern hairpin
        hidden(d, p, Theme.BARRIER_HAY, 1500, 205, 1500, 500, 1500, 350);
        // whoops on the west straight, mud and a puddle
        for (int k = 0; k < 4; k++) d.hump(f(p, 200, 1380 - k * 110), 0, 70, 0, 10);
        d.relZone(Track.MUD, f(p, 1950, 697), 0, 80, 56);
        d.relZone(Track.MUD, f(p, 707, 700), 0, 70, 50);
        d.relZone(Track.WATER, f(p, 1350, 1610), 0, 50, 40);
        d.kicker(f(p, 700, 1610), 0, 80, 0, 22);
        // walls: tyres everywhere, concrete along the back straight
        d.border(f(p, 1950, 1100), f(p, 760, 1160), 0, Theme.BARRIER_JERSEY);
        d.critterAt(Critter.BIRD, 1900, 1450, 0, 0);
        d.critterAt(Critter.BIRD, 350, 350, 0, 0);
        // the stadium: grandstands round the edge, floodlights, billboards
        boxProp(d, p, Obstacle.GRANDSTAND, 1950, 1470, 230, 60, 0xFFD32F2F);
        boxProp(d, p, Obstacle.GRANDSTAND, 340, 320, 160, 60, 0xFF1E88E5);
        boxProp(d, p, Obstacle.GRANDSTAND, 2280, 450, 50, 170, 0xFFFDD835);
        boxProp(d, p, Obstacle.GRANDSTAND, 1250, 360, 160, 34, 0xFF43A047);
        boxProp(d, p, Obstacle.BILLBOARD, 1800, 360, 80, 12, 0xFFE53935);
        boxProp(d, p, Obstacle.BILLBOARD, 400, 1180, 70, 12, 0xFFFF9100);
        boxProp(d, p, Obstacle.BILLBOARD, 1600, 1680, 120, 12, 0xFF1E88E5);
        boxProp(d, p, Obstacle.BILLBOARD, 2250, 1250, 90, 12, 0xFF8E24AA);
        float[] lights = {1950, 900, 850, 930, 1350, 1400, 100, 100, 2300, 100, 2300, 1650, 100, 1650, 1200, 60, 600, 560,
                2300, 800, 1700, 1300, 420, 1100};
        for (int i = 0; i < lights.length; i += 2) prop(d, p, Obstacle.FLOODLIGHT, lights[i], lights[i + 1], 14);
        d.decor(TrackDef.DECOR_MUDTRACKS, 1950, 1300, 200, 30, 0.1f, 0);
        d.decor(TrackDef.DECOR_MUDTRACKS, 420, 560, 140, 26, -0.4f, 0);
        d.decor(TrackDef.DECOR_TARMAC, 2050, 1640, 300, 50);
        int[] tires = {Obstacle.TIRESTACK, Obstacle.HAY, Obstacle.TIRESTACK};
        row(d, p, tires, 0.20f, 0.30f, 0.008f, 1, 13, 0);
        row(d, p, tires, 0.42f, 0.50f, 0.008f, -1, 13, 0);
        row(d, p, tires, 0.62f, 0.72f, 0.008f, 1, 13, 0);
        row(d, p, tires, 0.88f, 0.98f, 0.008f, 1, 13, 0);
        float[] keep = {1500, 350, 70, 170};
        fill(d, p, r, 90, 40, 40, 2360, 1710,
                new int[]{Obstacle.TIRESTACK, Obstacle.BARREL, Obstacle.ROCK, Obstacle.HAYROLL, Obstacle.TIRESTACK}, 10, 15,
                keep);
        d.rel(Obstacle.BARREL, f(p, 1950, 697), hw * 0.4f, 13, 0.6f);
        d.rel(Obstacle.CONE, f(p, 200, 900), -hw * 0.4f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 960, 1600), hw * 0.3f, 9, 0.12f);
        pickups(d, p, 1700, 500, 0, 980, 760, 0.3f, 1250, 1580, 0, 1760, 760, 0, 2150, 900, 0.3f, 650, 1250, 0,
                500, 1610, -0.3f, 200, 1000, 0.3f, 470, 880, 0, 900, 205, 0);
        return d;
    }
}
