package de.rccars.flitzer.core;

import java.util.Random;

/**
 * The six built-in tracks. Layouts, decoration and hazards are original designs for this game.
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
        return 6;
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
                return golf();
            case 5:
                return haunted();
            default:
                return pond();
        }
    }


    // ------------------------------------------------------------------ helpers

    /** Road half width of all tracks. */
    private static final float HW = 54f;
    /** Clearance of props behind the walls. */
    private static final float PROP_GAP = 34f;

    /**
     * Centerline control points of a loop wound around a chain of circles (cx, cy, signed radius;
     * positive turns right on screen, negative left), joined by their common tangents.
     */
    static float[] belt(float... c) {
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
    static float startAt(float[] ctrl, float x, float y) {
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

    /** Fraction of the lap closest to world point (x, y). */
    private static float f(Path p, float x, float y) {
        return p.nearestGlobal(x, y) / (float) p.n;
    }

    /** Distance from (x, y) to the nearest road edge of the main loop and the shortcuts. */
    private static float roadGap(TrackDef d, Path p, float x, float y) {
        int i = p.nearestGlobal(x, y);
        float best = M.len(p.px[i] - x, p.py[i] - y) - p.hw;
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
    private static void fill(TrackDef d, Path p, Random r, int count, float x0, float y0, float x1, float y1,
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
    private static void prop(TrackDef d, Path p, int kind, float x, float y, float rad) {
        if (roadGap(d, p, x, y) < d.wallMargin + PROP_GAP - 6 + rad || !free(d, x, y, rad, 2)) return;
        d.circle(kind, x, y, rad);
    }

    /** Places a box prop if its corners are clear of roads. */
    private static void boxProp(TrackDef d, Path p, int kind, float x, float y, float hw, float hh, int color) {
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

    // ------------------------------------------------------------------ 1 pond

    static TrackDef pond() {
        float[] c = belt(1950, 1250, -110, 1450, 1060, 80, 1950, 900, -80, 1300, 730, 90, 1300, 600, 90, 1950, 460, -100,
                1450, 270, 90, 1270, 290, -90, 300, 290, -90, 300, 520, -90, 520, 700, 90, 520, 880, 90, 300, 1060, -90,
                300, 1270, -90);
        TrackDef d = new TrackDef("Seerosenteich", "Serpentinen, Steg und Furt am Wasser", TrackDef.THEME_POND,
                2200, 1500, HW, startAt(c, 820, 1360), c);
        // the ford through the reed marsh in the west
        Path p = path(d);
        d.shortcut(f(p, 210, 470), f(p, 210, 1110), 0.85f, 0.35f, 210, 640, 210, 800, 210, 960);
        Random r = new Random(11);
        // the pond with its northern arm under the bridge, a pool between the serpentines
        d.zone(Track.DEEP, 905, 770, 160, 300);
        d.zone(Track.DEEP, 960, 1010, 120, 120);
        d.zone(Track.DEEP, 895, 330, 62, 170);
        d.zone(Track.DEEP, 1620, 665, 210, 52);
        d.bridge(f(p, 1170, 200), f(p, 640, 200), 44, 170);
        // marsh: shallow water and mud along the ford
        creek(d, Track.WATER, 46, 205, 660, 215, 780, 200, 900);
        d.zone(Track.MUD, 215, 960, 60, 46);
        d.zone(Track.WATER, 420, 790, 90, 70);
        d.zone(Track.MUD, 470, 870, 60, 40);
        // the brook through the southern serpentines, with a kicker to jump it on the third lane
        creek(d, Track.WATER, 40, 1735, 1500, 1720, 1400, 1738, 1260, 1722, 1120, 1730, 1000, 1725, 900);
        d.kicker(f(p, 1610, 980), 0, 82, 0, 24);
        d.relZone(Track.MUD, f(p, 1500, 360), 10, 70, 46);
        // walls: logs, stones by the marsh, a plank fence along the pool
        d.border(f(p, 210, 300), f(p, 210, 1260), 0, Theme.BARRIER_STONES);
        d.border(f(p, 1940, 820), f(p, 1940, 559), 0, Theme.BARRIER_PLANKS);
        d.branchWall = Theme.BARRIER_STONES;
        // animals
        d.critter(Critter.FROG, f(p, 1000, 1360), 0, HW + 40, 0);
        d.critter(Critter.FROG, f(p, 610, 800), 0, HW + 40, 0);
        d.critter(Critter.FROG, f(p, 1700, 820), 0, HW + 40, 0);
        d.critter(Critter.FROG, f(p, 1550, 520), 0, HW + 40, 0);
        d.critter(Critter.FROG, f(p, 600, 200), 0, HW + 40, 0);
        d.critter(Critter.FROG, f(p, 1720, 1140), 0, HW + 40, 0);
        d.critterAt(Critter.DUCK, 900, 700, 120, 0);
        d.critterAt(Critter.DUCK, 930, 900, 110, 0);
        d.critterAt(Critter.DUCK, 1620, 665, 150, 0);
        d.critterAt(Critter.BIRD, 1200, 1250, 0, 0);
        d.critterAt(Critter.BIRD, 420, 400, 0, 0);
        // water plants, jetty, stones
        d.decor(TrackDef.DECOR_LILY, 880, 640, 100, 120);
        d.decor(TrackDef.DECOR_LILY, 950, 950, 90, 80);
        d.decor(TrackDef.DECOR_LILY, 1540, 665, 90, 30);
        d.decor(TrackDef.DECOR_LILY, 1760, 668, 70, 26);
        d.decor(TrackDef.DECOR_LILY, 400, 790, 50, 40);
        d.decor(TrackDef.DECOR_JETTY, 1050, 880, 60, 14, 0, 0);
        d.decor(TrackDef.DECOR_STONES, 1300, 1250, 80, 40);
        d.decor(TrackDef.DECOR_STONES, 760, 1240, 70, 34);
        d.decor(TrackDef.DECOR_FLOWERBED, 1100, 1250, 90, 30);
        d.decor(TrackDef.DECOR_FLOWERBED, 1700, 160, 130, 40);
        d.decor(TrackDef.DECOR_PATCH, 420, 420, 110, 60, 0, 0x443E2E1E);
        float[] reeds = {760, 520, 1050, 560, 760, 1000, 1080, 1100, 900, 1150, 790, 450, 1010, 430, 1400, 665, 1840, 665,
                1250, 620, 330, 700, 500, 760, 330, 900, 470, 930, 820, 120, 980, 140};
        for (int i = 0; i < reeds.length; i += 2) prop(d, p, Obstacle.REEDS, reeds[i], reeds[i + 1], 20);
        prop(d, p, Obstacle.WILLOW, 1180, 1180, 18);
        prop(d, p, Obstacle.WILLOW, 720, 1200, 17);
        prop(d, p, Obstacle.WILLOW, 1120, 420, 17);
        boxProp(d, p, Obstacle.LOG, 1150, 1000, 11, 50, 0);
        float[] keep = {905, 770, 200, 340, 960, 1010, 160, 160, 895, 300, 100, 200, 1620, 665, 250, 70};
        fill(d, p, r, 70, 40, 40, 2160, 1460, new int[]{Obstacle.BUSH, Obstacle.BUSH, Obstacle.ROCK, Obstacle.REEDS}, 9, 17,
                keep);
        fill(d, p, r, 22, 40, 40, 2160, 1460, new int[]{Obstacle.TREE, Obstacle.STUMP, Obstacle.BUSH}, 13, 17, keep);
        // on the road
        d.pickup(f(p, 1250, 1360), 0);
        d.pickup(f(p, 1700, 530), -0.4f);
        d.pickup(f(p, 450, 200), 0.4f);
        return d;
    }

    // ------------------------------------------------------------------ 2 construction site

    static TrackDef site() {
        float[] c = belt(300, 1270, -90, 700, 1180, -180, 1450, 450, 150, 1900, 400, 100, 1650, 580, -80, 1900, 740, 80,
                1600, 900, -80, 1900, 1120, 140, 1520, 1170, 190, 760, 450, -150, 300, 400, -100, 560, 580, 80, 300, 740,
                -80, 560, 900, 80, 300, 1070, -90);
        TrackDef d = new TrackDef("Baustelle", "Kreuzung mit Überführung, Rohr und Sandgrube", TrackDef.THEME_SITE,
                2200, 1500, HW, startAt(c, 1872, 300), c);
        Path p = path(d);
        Random r = new Random(23);
        d.offroad(0.66f, 0.85f, 0.8f);
        // the flyover crosses the ramp road in the middle
        d.bridge(f(p, 1305, 1170), f(p, 935, 465), 52, 190);
        // a drain pipe to drive through, a kicker on the top road
        d.tunnel(f(p, 1860, 820), f(p, 1660, 820), TrackDef.TUNNEL_PIPE);
        d.kicker(f(p, 1250, 600), 0, 95, 0, 26);
        // sand pit in the west, mud and puddles
        d.zone(Track.SAND, 430, 580, 150, 110);
        d.zone(Track.SAND, 440, 900, 140, 100);
        d.relZone(Track.MUD, f(p, 1780, 980), 10, 80, 50);
        d.relZone(Track.WATER, f(p, 400, 300), -10, 70, 46);
        d.relZone(Track.MUD, f(p, 1700, 1300), 0, 70, 50);
        // walls: concrete on the flyover roads, tyres in the sand pit, drain pipe edges in the east
        d.border(f(p, 870, 1240), f(p, 1310, 390), 0, Theme.BARRIER_JERSEY);
        d.border(f(p, 1340, 1240), f(p, 900, 390), 0, Theme.BARRIER_JERSEY);
        d.border(f(p, 300, 400), f(p, 210, 1200), 0, Theme.BARRIER_TIRES);
        d.border(f(p, 1660, 500), f(p, 1660, 980), 0, Theme.BARRIER_TUBE);
        // hazards
        d.critter(Critter.WRECKER, f(p, 430, 820), 0, HW + 10, 2.9f);
        d.critter(Critter.WRECKER, f(p, 1780, 660), 0, HW + 8, 3.3f);
        d.critter(Critter.ROLLER, f(p, 470, 1360), 0, HW - 8, 70);
        d.critterAt(Critter.BIRD, 1100, 1200, 0, 0);
        d.critterAt(Critter.BIRD, 1700, 1200, 0, 0);
        // machines and material in the pockets
        boxProp(d, p, Obstacle.EXCAVATOR, 1100, 230, 60, 42, 0);
        prop(d, p, Obstacle.CRANE, 1100, 1350, 30);
        prop(d, p, Obstacle.MIXER, 1750, 1180, 28);
        boxProp(d, p, Obstacle.CONTAINER, 2120, 720, 30, 90, 0);
        boxProp(d, p, Obstacle.CONTAINER, 1780, 900, 90, 34, 0xFF1E88E5);
        boxProp(d, p, Obstacle.PIPES, 430, 740, 70, 22, 0);
        boxProp(d, p, Obstacle.BRICKS, 1950, 1400, 34, 26, 0);
        boxProp(d, p, Obstacle.BRICKS, 960, 1080, 30, 24, 0);
        boxProp(d, p, Obstacle.PIPES, 1240, 1050, 60, 22, 0);
        d.decor(TrackDef.DECOR_TARMAC, 1100, 1300, 140, 80);
        d.decor(TrackDef.DECOR_GRAVEL, 1100, 260, 160, 90);
        d.decor(TrackDef.DECOR_GRAVEL, 1760, 1200, 120, 70);
        d.decor(TrackDef.DECOR_PLANKS, 1500, 1060, 40, 30);
        d.decor(TrackDef.DECOR_MUDTRACKS, 2050, 700, 70, 30, 1.2f, 0);
        float[] keep = {1100, 1350, 60, 60, 1750, 1180, 60, 60, 1100, 230, 110, 80};
        fill(d, p, r, 55, 40, 40, 2160, 1460,
                new int[]{Obstacle.BARREL, Obstacle.SIGN, Obstacle.ROCK, Obstacle.BUSH, Obstacle.BARREL}, 9, 15, keep);
        for (int i = 0; i < 16; i++) {
            float x = 60 + r.nextFloat() * 2080, y = 60 + r.nextFloat() * 1380;
            boxProp(d, p, Obstacle.CRATE, x, y, 14 + r.nextFloat() * 8, 14 + r.nextFloat() * 8, 0);
        }
        // pushable cones and drums on the road
        d.rel(Obstacle.CONE, f(p, 1800, 300), HW * 0.6f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 1820, 300), HW * 0.2f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 400, 660), -HW * 0.55f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 1750, 500), HW * 0.5f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 1200, 1250), -HW * 0.5f, 9, 0.12f);
        d.rel(Obstacle.BARREL, f(p, 1720, 1320), HW * 0.55f, 14, 0.6f);
        d.rel(Obstacle.BARREL, f(p, 500, 980), -HW * 0.5f, 14, 0.6f);
        d.pickup(f(p, 1000, 1000), 0);
        d.pickup(f(p, 1800, 660), -0.4f);
        d.pickup(f(p, 300, 500), 0.4f);
        return d;
    }

    // ------------------------------------------------------------------ 3 farm

    static TrackDef farm() {
        float[] c = belt(400, 1200, 140, 1500, 920, -140, 400, 640, 140, 1900, 590, 90, 1900, 1250, 90);
        TrackDef d = new TrackDef("Bauernhof", "Felder, Scheune, Hühner und Reifenschaukeln", TrackDef.THEME_FARM,
                2200, 1500, HW, startAt(c, 1350, 1340), c);
        d.offroad(0.6f, 0.85f, 1.0f);
        Path p = path(d);
        // mud shortcut across the field between the second and third lane
        d.shortcut(f(p, 1180, 1060), f(p, 1180, 780), 0.85f, 0.4f, 1290, 985, 1295, 855);
        d.zone(Track.MUD, 1295, 920, 60, 80);
        Random r = new Random(31);
        // the brook crosses the two lower lanes
        creek(d, Track.WATER, 44, 820, 1500, 800, 1400, 818, 1260, 800, 1120, 815, 1000, 805, 930);
        d.zone(Track.DEEP, 810, 925, 60, 34);
        // barn over the top lane
        d.tunnel(f(p, 1030, 500), f(p, 1250, 500), TrackDef.TUNNEL_BARN);
        d.hump(f(p, 1600, 1340), 0, 110, 0, 16);
        d.hump(f(p, 600, 1340), 0, 110, 0, 14);
        d.hump(f(p, 1000, 780), 0, 110, 0, 15);
        d.relZone(Track.MUD, f(p, 1700, 500), 0, 80, 52);
        // walls: hay bales, plank fences along the fields, tyres in the yard
        d.border(f(p, 450, 1060), f(p, 450, 780), 0, Theme.BARRIER_PLANKS);
        d.border(f(p, 1990, 700), f(p, 1990, 1200), 0, Theme.BARRIER_TIRES);
        d.branchWall = Theme.BARRIER_PLANKS;
        // hazards and animals
        d.critter(Critter.SWING, f(p, 700, 780), 0, HW + 6, 2.7f);
        d.critter(Critter.SWING, f(p, 1150, 1340), 0, HW + 8, 3.1f);
        d.critter(Critter.MOLE, f(p, 700, 1060), 18, 0, 0);
        d.critter(Critter.MOLE, f(p, 1000, 1060), -20, 0, 0);
        d.critter(Critter.MOLE, f(p, 1990, 900), 10, 0, 0);
        d.critter(Critter.MOLE, f(p, 1700, 1340), -14, 0, 0);
        d.critterAt(Critter.CHICKEN, 700, 300, 150, 0);
        d.critterAt(Critter.CHICKEN, 900, 280, 150, 0);
        d.critterAt(Critter.CHICKEN, 1500, 330, 150, 0);
        d.critterAt(Critter.CHICKEN, 1780, 900, 120, 0);
        d.critterAt(Critter.CHICKEN, 1600, 1200, 100, 0);
        d.critterAt(Critter.BIRD, 1000, 920, 0, 0);
        d.critterAt(Critter.BIRD, 1500, 650, 0, 0);
        // the farmyard above the top lane
        boxProp(d, p, Obstacle.BARN, 1550, 230, 110, 60, 0);
        prop(d, p, Obstacle.WELL, 850, 240, 24);
        boxProp(d, p, Obstacle.TRACTOR, 330, 280, 46, 26, 0);
        boxProp(d, p, Obstacle.TROUGH, 1800, 850, 40, 14, 0);
        boxProp(d, p, Obstacle.FENCE, 1800, 1000, 100, 4, 0);
        prop(d, p, Obstacle.HAYROLL, 1950, 250, 26);
        prop(d, p, Obstacle.HAYROLL, 2060, 330, 24);
        boxProp(d, p, Obstacle.HAY, 600, 230, 34, 20, 0);
        d.decor(TrackDef.DECOR_MUDTRACKS, 1100, 270, 120, 40, 0.1f, 0);
        d.zone(Track.MUD, 1800, 920, 110, 70);
        // fields between the lanes
        d.decor(TrackDef.DECOR_CROPS, 1100, 1200, 560, 56);
        d.decor(TrackDef.DECOR_FIELD, 450, 1200, 140, 56);
        d.decor(TrackDef.DECOR_CROPS, 600, 920, 160, 56);
        d.decor(TrackDef.DECOR_FIELD, 1050, 920, 200, 56);
        d.decor(TrackDef.DECOR_CROPS, 1000, 640, 500, 56);
        d.decor(TrackDef.DECOR_FIELD, 1650, 640, 160, 56);
        d.circle(Obstacle.SCARECROW, 1100, 1200, 12);
        d.circle(Obstacle.SCARECROW, 1000, 640, 12);
        float[] keep = {1100, 1200, 580, 70, 600, 920, 170, 70, 1050, 920, 220, 70, 1000, 640, 520, 70, 1650, 640, 170, 70,
                1550, 230, 140, 90, 810, 925, 80, 50, 1800, 920, 120, 80};
        fill(d, p, r, 50, 40, 40, 2160, 1460,
                new int[]{Obstacle.BUSH, Obstacle.HAYROLL, Obstacle.MILKCAN, Obstacle.BUSH, Obstacle.ROCK}, 9, 16, keep);
        fill(d, p, r, 12, 40, 40, 2160, 1460, new int[]{Obstacle.TREE}, 14, 17, keep);
        // loose things on the road
        d.rel(Obstacle.MILKCAN, f(p, 1500, 500), -HW * 0.6f, 10, 0.25f);
        d.rel(Obstacle.MILKCAN, f(p, 1520, 500), -HW * 0.3f, 10, 0.25f);
        d.rel(Obstacle.MILKCAN, f(p, 300, 900), HW * 0.5f, 10, 0.25f);
        d.pickup(f(p, 900, 1340), 0);
        d.pickup(f(p, 1400, 780), 0.4f);
        d.pickup(f(p, 1990, 800), -0.3f);
        return d;
    }

    // ------------------------------------------------------------------ 4 backyard

    static TrackDef yard() {
        float[] c = belt(600, 350, 90, 780, 550, -90, 1300, 550, -90, 1480, 350, 90, 1850, 350, 90, 1850, 610, 90, 1550, 790,
                -90, 1550, 1010, -90, 1850, 1220, 120, 1300, 1250, 90, 1120, 900, -90, 900, 900, -90, 720, 1250, 90, 300,
                1250, 90, 300, 350, 90);
        TrackDef d = new TrackDef("Hinterhof", "Unterm Gartentisch durch, Vorsicht Hund!", TrackDef.THEME_YARD,
                2200, 1500, HW, startAt(c, 210, 760), c);
        d.offroad(0.7f, 0.9f, 0.7f);
        Path p = path(d);
        // sandbox shortcut across the mouth of the lower bay
        d.shortcut(f(p, 1380, 1340), f(p, 640, 1340), 0.85f, 0.4f, 1150, 1345, 1000, 1350, 850, 1345);
        d.zone(Track.SAND, 1000, 1350, 230, 70);
        d.decor(TrackDef.DECOR_SANDBOX, 1000, 1350, 250, 72);
        Random r = new Random(41);
        // garden table over the patio lane
        float t0 = f(p, 860, 640), t1 = f(p, 1220, 640);
        d.tunnel(t0, t1, TrackDef.TUNNEL_TABLE);
        for (int s = -1; s <= 1; s += 2) {
            d.rel(Obstacle.TABLE_LEG, t0 + 0.002f, s * (HW + 32), 7, 0);
            d.rel(Obstacle.TABLE_LEG, t1 - 0.002f, s * (HW + 32), 7, 0);
        }
        d.decor(TrackDef.DECOR_PATIO, 1040, 450, 260, 120);
        d.kicker(f(p, 1720, 700), 0, 90, 0, 24);
        d.relZone(Track.WATER, f(p, 1940, 500), 0, 60, 44);
        d.relZone(Track.WATER, f(p, 810, 1100), 0, 60, 44);
        // walls: brick edging, the garden hose along the lawn, tyres by the sandbox
        d.border(f(p, 1940, 400), f(p, 1460, 1000), 0, Theme.BARRIER_TUBE);
        d.border(f(p, 1300, 1340), f(p, 700, 1340), 0, Theme.BARRIER_TIRES);
        d.branchWall = Theme.BARRIER_TIRES;
        // animals
        d.critterAt(Critter.DOG, 1700, 900, 160, 0);
        boxProp(d, p, Obstacle.DOGHOUSE, 1700, 860, 32, 26, 0);
        d.critter(Critter.CAT, f(p, 210, 1000), 0, HW + 50, 0);
        d.critter(Critter.CAT, f(p, 1000, 810), 0, HW + 50, 0);
        d.critter(Critter.CAT, f(p, 1700, 260), 0, HW + 50, 0);
        d.critterAt(Critter.BIRD, 500, 800, 0, 0);
        d.critterAt(Critter.BIRD, 1650, 450, 0, 0);
        // garden furniture and beds
        d.circle(Obstacle.POOL, 480, 760, 110);
        boxProp(d, p, Obstacle.SHED, 470, 1100, 80, 55, 0);
        prop(d, p, Obstacle.GRILL, 1250, 450, 16);
        boxProp(d, p, Obstacle.CHAIR, 880, 420, 16, 14, 0);
        boxProp(d, p, Obstacle.CHAIR, 1180, 380, 16, 14, 0);
        prop(d, p, Obstacle.BIRDBATH, 2090, 1000, 16);
        d.decor(TrackDef.DECOR_FLOWERBED, 1000, 1040, 90, 120);
        d.decor(TrackDef.DECOR_FLOWERBED, 2060, 900, 50, 220);
        d.decor(TrackDef.DECOR_FLOWERBED, 1000, 120, 280, 50);
        d.decor(TrackDef.DECOR_LEAVES, 450, 450, 130, 90);
        d.decor(TrackDef.DECOR_HOSE, 1700, 1000, 120, 14, 0.4f, 0);
        int[] gn = {0xFFE53935, 0xFF1E88E5, 0xFFFDD835, 0xFF43A047};
        float[] gnomes = {350, 1150, 640, 330, 1000, 920, 1380, 1180, 1600, 560, 2080, 1200, 700, 1000, 2050, 200};
        for (int i = 0; i < gnomes.length; i += 2) {
            if (roadGap(d, p, gnomes[i], gnomes[i + 1]) > d.wallMargin + PROP_GAP + 9)
                d.circle(Obstacle.GNOME, gnomes[i], gnomes[i + 1], 9, gn[(i / 2) % 4]);
        }
        float[] keep = {480, 760, 130, 130, 470, 1100, 100, 80, 1040, 450, 280, 140, 1700, 880, 60, 50};
        fill(d, p, r, 60, 40, 40, 2160, 1460, new int[]{Obstacle.BUSH, Obstacle.POT, Obstacle.BUSH, Obstacle.POT}, 9, 15,
                keep);
        fill(d, p, r, 8, 40, 40, 2160, 1460, new int[]{Obstacle.TREE}, 14, 17, keep);
        d.rel(Obstacle.BALL, f(p, 1550, 1100), HW * 0.4f, 15, 0xFFE53935, 0.3f);
        d.rel(Obstacle.BALL, f(p, 500, 260), -HW * 0.3f, 13, 0xFF1E88E5, 0.3f);
        d.rel(Obstacle.BALL, f(p, 1210, 1000), 0, 12, 0xFFFDD835, 0.25f);
        d.pickup(f(p, 1650, 260), 0);
        d.pickup(f(p, 1000, 810), -0.3f);
        d.pickup(f(p, 450, 1340), 0.4f);
        return d;
    }

    // ------------------------------------------------------------------ 5 minigolf

    static TrackDef golf() {
        float[] c = belt(1900, 1200, -140, 1400, 970, 90, 1400, 300, 90, 1900, 300, 90, 1900, 600, 90, 900, 600, 90, 720, 400,
                -90, 400, 400, -90, 400, 1250, -90, 700, 1250, -90, 880, 950, 90, 1000, 950, 90, 1180, 1250, -90);
        TrackDef d = new TrackDef("Minigolf", "Über die Brücke und durch die Windmühle", TrackDef.THEME_GOLF,
                2200, 1500, HW, startAt(c, 1640, 1340), c);
        d.offroad(0.62f, 0.8f, 1.0f);
        d.wallMargin = 6f;
        Path p = path(d);
        // bunker shortcut
        d.shortcut(f(p, 960, 690), f(p, 310, 800), 0.8f, 0.35f, 760, 690, 560, 692, 410, 715);
        d.zone(Track.SAND, 560, 690, 150, 60);
        Random r = new Random(53);
        // windmill on the top lane, bridge over the crossing
        float w0 = f(p, 1560, 210), w1 = f(p, 1740, 210);
        d.tunnel(w0, w1, TrackDef.TUNNEL_WINDMILL);
        d.critter(Critter.WINDMILL, w0, 0, 1.5f, 0);
        d.bridge(f(p, 1310, 960), f(p, 1310, 400), 44, 170);
        // jump over the water hazard
        d.kicker(f(p, 1760, 1060), 0, 85, 0, 26);
        d.zone(Track.WATER, 1590, 1062, 46, 80);
        d.zone(Track.SAND, 1000, 860, 60, 50);
        // hazards
        d.critter(Critter.GOLFBALL, f(p, 1700, 690), 0, HW + 30, 150);
        d.critter(Critter.GOLFBALL, f(p, 310, 1000), 0, HW + 30, 130);
        d.critter(Critter.GOLFBALL, f(p, 790, 1100), 0, HW + 30, 140);
        d.critter(Critter.GOLFBALL, f(p, 1990, 450), 0, HW + 30, 160);
        d.critterAt(Critter.BIRD, 1650, 450, 0, 0);
        d.critterAt(Critter.DUCK, 600, 1050, 70, 0);
        // the course around
        d.zone(Track.DEEP, 600, 1050, 110, 80);
        d.decor(TrackDef.DECOR_GOLFLANE, 1650, 450, 210, 40, 0.0f, 0);
        d.decor(TrackDef.DECOR_GOLFLANE, 1650, 880, 220, 40, 0.0f, 0xFF2A8C40);
        d.decor(TrackDef.DECOR_GOLFLANE, 560, 500, 140, 36, 0.0f, 0xFF3FA555);
        d.decor(TrackDef.DECOR_GOLFLANE, 1640, 1200, 200, 34, 0.0f, 0);
        d.decor(TrackDef.DECOR_HOLE, 1820, 450, 8, 8);
        d.decor(TrackDef.DECOR_HOLE, 1830, 880, 8, 8);
        d.decor(TrackDef.DECOR_HOLE, 660, 500, 8, 8);
        d.decor(TrackDef.DECOR_FOUNTAIN, 940, 1120, 50, 50);
        d.circle(Obstacle.FLAG, 1822, 446, 6);
        d.circle(Obstacle.FLAG, 1832, 876, 6);
        d.circle(Obstacle.FLAG, 662, 496, 6);
        prop(d, p, Obstacle.LIGHTHOUSE, 1500, 560, 24);
        prop(d, p, Obstacle.LIGHTHOUSE, 450, 1180, 22);
        boxProp(d, p, Obstacle.GOLFBLOCK, 1480, 880, 40, 14, 0);
        boxProp(d, p, Obstacle.GOLFBLOCK, 1640, 1200, 14, 30, 0);
        boxProp(d, p, Obstacle.BENCH, 1000, 1420, 40, 10, 0);
        boxProp(d, p, Obstacle.BENCH, 2080, 1000, 10, 40, 0);
        float[] keep = {1650, 450, 230, 60, 1650, 880, 240, 60, 560, 500, 160, 50, 1640, 1200, 220, 50, 600, 1050, 130, 100};
        fill(d, p, r, 55, 40, 40, 2160, 1460, new int[]{Obstacle.BUSH, Obstacle.BUSH, Obstacle.ROCK, Obstacle.POT}, 9, 15,
                keep);
        fill(d, p, r, 10, 40, 40, 2160, 1460, new int[]{Obstacle.TREE}, 13, 16, keep);
        d.rel(Obstacle.GOLFBALL, f(p, 1990, 400), -HW * 0.4f, 9, 0.15f);
        d.rel(Obstacle.GOLFBALL, f(p, 700, 690), HW * 0.4f, 9, 0.15f);
        d.pickup(f(p, 1800, 210), 0);
        d.pickup(f(p, 1450, 1340), -0.3f);
        d.pickup(f(p, 310, 600), 0.3f);
        return d;
    }

    // ------------------------------------------------------------------ 6 haunted graveyard

    static TrackDef haunted() {
        float[] c = belt(1900, 320, 90, 1900, 520, 90, 1100, 700, -90, 1100, 900, -90, 1900, 1150, 160, 700, 1220, 90, 520,
                800, -90, 300, 620, 90, 300, 320, 90);
        TrackDef d = new TrackDef("Geisterfriedhof", "Gruft, Sense und Geister bei Nacht", TrackDef.THEME_HAUNT,
                2200, 1500, HW, startAt(c, 800, 230), c);
        Path p = path(d);
        Random r = new Random(67);
        d.offroad(0.62f, 0.82f, 0.95f);
        // the crypt on the top lane
        d.tunnel(f(p, 1150, 230), f(p, 1400, 230), TrackDef.TUNNEL_CRYPT);
        // hazards
        d.critter(Critter.SCYTHE, f(p, 1500, 990), 0, HW + 14, 2.5f);
        d.critter(Critter.SCYTHE, f(p, 1200, 1310), 0, HW + 12, 2.8f);
        d.critter(Critter.PIT, f(p, 1500, 610), 22, 30, 0);
        d.critter(Critter.PIT, f(p, 610, 1000), -22, 28, 0);
        d.critter(Critter.PIT, f(p, 1700, 230), 20, 28, 0);
        d.critter(Critter.HAND, f(p, 1300, 610), 22, 0, 0);
        d.critter(Critter.HAND, f(p, 1990, 420), -20, 0, 0);
        d.critter(Critter.HAND, f(p, 210, 450), 10, 0, 0);
        d.critter(Critter.HAND, f(p, 1700, 990), -24, 0, 0);
        d.critter(Critter.HAND, f(p, 900, 1310), 20, 0, 0);
        d.critter(Critter.GHOST, f(p, 1600, 610), 0, 150, 0.5f);
        d.critter(Critter.GHOST, f(p, 500, 230), 0, 150, 0.6f);
        d.critter(Critter.GHOST, f(p, 1400, 1310), 0, 150, 0.45f);
        d.critterAt(Critter.BAT, 1400, 420, 260, 0);
        d.critterAt(Critter.BAT, 700, 600, 200, 0);
        d.critterAt(Critter.BAT, 1500, 1150, 180, 0);
        d.relZone(Track.ICE, f(p, 1990, 420), 0, 100, 56);
        d.relZone(Track.ICE, f(p, 1010, 800), 0, 90, 56);
        d.relZone(Track.ICE, f(p, 400, 710), 0, 90, 52);
        d.relZone(Track.MUD, f(p, 1800, 1310), 0, 80, 50);
        // walls: stone walls, iron railings along the crypt lane, hedges in the south
        d.border(f(p, 400, 230), f(p, 1850, 230), 0, Theme.BARRIER_IRON);
        d.border(f(p, 1850, 1310), f(p, 700, 1300), 0, Theme.BARRIER_HEDGE);
        // graves in rows, tombs and dead trees
        for (int row = 0; row < 3; row++) {
            for (int k = 0; k < 14; k++) {
                float x = 380 + k * 105 + (row & 1) * 50, y = 345 + row * 62;
                float jx = x + (r.nextFloat() - 0.5f) * 14, jy = y + (r.nextFloat() - 0.5f) * 8;
                if (roadGap(d, p, jx, jy) < d.wallMargin + PROP_GAP + 12 || !free(d, jx, jy, 14, 4)) continue;
                if (r.nextFloat() < 0.3f) d.circle(Obstacle.CROSS, jx, jy, 10);
                else d.box(Obstacle.GRAVE, jx, jy, 15, 6);
            }
        }
        for (int row = 0; row < 2; row++) {
            for (int k = 0; k < 7; k++) {
                float x = 1180 + k * 105 + (row & 1) * 50, y = 760 + row * 70;
                float jx = x + (r.nextFloat() - 0.5f) * 14, jy = y + (r.nextFloat() - 0.5f) * 8;
                if (roadGap(d, p, jx, jy) < d.wallMargin + PROP_GAP + 12 || !free(d, jx, jy, 14, 4)) continue;
                d.box(Obstacle.GRAVE, jx, jy, 15, 6);
            }
        }
        boxProp(d, p, Obstacle.TOMB, 400, 1080, 50, 30, 0);
        boxProp(d, p, Obstacle.TOMB, 1500, 1150, 46, 28, 0);
        prop(d, p, Obstacle.OBELISK, 800, 1050, 18);
        prop(d, p, Obstacle.OBELISK, 1900, 820, 16);
        prop(d, p, Obstacle.DEADTREE, 300, 1250, 18);
        prop(d, p, Obstacle.DEADTREE, 2080, 1250, 18);
        prop(d, p, Obstacle.DEADTREE, 1300, 1150, 17);
        d.decor(TrackDef.DECOR_GRAVEMOUND, 600, 1200, 90, 50);
        d.decor(TrackDef.DECOR_LEAVES, 1700, 1150, 160, 70);
        d.decor(TrackDef.DECOR_LEAVES, 900, 420, 200, 80);
        float[] keep = {};
        fill(d, p, r, 40, 40, 40, 2160, 1460,
                new int[]{Obstacle.GRAVE, Obstacle.CROSS, Obstacle.BUSH, Obstacle.DEADTREE, Obstacle.ROCK}, 9, 15, keep);
        // lanterns along the lanes
        for (int i = 0; i < 18; i++) {
            float fr = i / 18f + 0.01f;
            d.rel(Obstacle.LANTERN, fr, (i % 2 == 0 ? 1 : -1) * (HW + d.wallMargin + 28), 7, 0);
        }
        d.rel(Obstacle.PUMPKIN, f(p, 1700, 610), HW * 0.5f, 13, 0.5f);
        d.rel(Obstacle.PUMPKIN, f(p, 1300, 990), -HW * 0.5f, 12, 0.5f);
        d.rel(Obstacle.PUMPKIN, f(p, 610, 1100), HW * 0.4f, 13, 0.5f);
        d.pickup(f(p, 1700, 1310), -0.4f);
        d.pickup(f(p, 1600, 230), 0);
        d.pickup(f(p, 210, 500), 0.4f);
        return d;
    }
}
