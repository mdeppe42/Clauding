package de.rccars.flitzer.core;

import java.util.Random;

/**
 * The six built-in tracks, ordered from easy to hard. Layouts, decoration and hazards are original designs
 * for this game; each layout is a band wound around a chain of circles, like a real circuit with
 * straights, sweepers, hairpins and chicanes.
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

    // ------------------------------------------------------------------ 1 pond (easy)

    static TrackDef pond() {
        final float hw = 68f;
        float[] c = belt(2000, 1270, -250, 2055, 470, -220, 1500, 190, 190, 880, 400, -230, 1180, 850, 200, 560, 1000, -200,
                420, 1310, -200, 1200, 1630, 260);
        TrackDef d = new TrackDef("Seerosenteich", "Weite Kurven rund um den Teich", TrackDef.THEME_POND,
                2400, 1650, hw, startAt(c, 2262, 860), c);
        d.difficulty(1, 0.92f, 1f);
        d.offroad(0.75f, 0.9f, 0.7f);
        Path p = path(d);
        Random r = new Random(11);
        // the pond in the big infield, its northern arm runs under the wooden bridge
        d.zone(Track.DEEP, 1770, 880, 270, 240);
        d.zone(Track.DEEP, 1630, 1060, 150, 90, 0.3f);
        d.zone(Track.DEEP, 1960, 700, 120, 130);
        d.zone(Track.DEEP, 1735, 400, 48, 190);
        creek(d, Track.WATER, 40, 1735, 230, 1725, 120, 1745, 0);
        d.bridge(f(p, 1990, 268), f(p, 1470, 388), 40, 140);
        // a brook trickles from the pond across the bottom straight (a shallow ford)
        creek(d, Track.WATER, 38, 1600, 1120, 1585, 1260, 1600, 1400, 1590, 1520, 1605, 1650);
        d.hump(f(p, 880, 1430), 0, 110, 0, 12);
        // reed marsh in the west bay
        d.zone(Track.WATER, 650, 1170, 110, 70, -0.3f);
        d.zone(Track.MUD, 860, 1240, 80, 46);
        d.zone(Track.DEEP, 890, 410, 80, 70);
        // walls: logs, planks along the pond, stones by the marsh
        d.border(f(p, 2255, 1150), f(p, 2285, 560), -1, Theme.BARRIER_PLANKS);
        d.border(f(p, 360, 1000), f(p, 600, 1480), 0, Theme.BARRIER_STONES);
        // animals: a few frogs, ducks on the water
        d.critter(Critter.FROG, f(p, 2262, 660), 0, hw + 40, 0);
        d.critter(Critter.FROG, f(p, 1300, 1395), 0, hw + 40, 0);
        d.critter(Critter.FROG, f(p, 700, 820), 0, hw + 40, 0);
        d.critterAt(Critter.DUCK, 1770, 860, 150, 0);
        d.critterAt(Critter.DUCK, 1700, 1000, 110, 0);
        d.critterAt(Critter.DUCK, 900, 410, 45, 0);
        d.critterAt(Critter.BIRD, 1200, 1250, 0, 0);
        d.critterAt(Critter.BIRD, 420, 400, 0, 0);
        // water plants, jetty, stones
        d.decor(TrackDef.DECOR_LILY, 1780, 850, 140, 110);
        d.decor(TrackDef.DECOR_LILY, 1650, 1060, 90, 50);
        d.decor(TrackDef.DECOR_LILY, 1960, 690, 70, 70);
        d.decor(TrackDef.DECOR_LILY, 650, 1170, 60, 40);
        d.decor(TrackDef.DECOR_LILY, 890, 410, 50, 40);
        d.decor(TrackDef.DECOR_JETTY, 1540, 800, 70, 14, 0, 0);
        d.decor(TrackDef.DECOR_STONES, 1110, 860, 60, 50);
        d.decor(TrackDef.DECOR_STONES, 1320, 1180, 90, 40);
        d.decor(TrackDef.DECOR_STONES, 2120, 1090, 50, 60);
        d.decor(TrackDef.DECOR_FLOWERBED, 980, 1110, 80, 40);
        d.decor(TrackDef.DECOR_PATCH, 420, 300, 140, 90, 0, 0x443E2E1E);
        float[] reeds = {1500, 700, 1520, 940, 1560, 1140, 1960, 1060, 2080, 900, 2070, 560, 1640, 620, 1880, 620, 560, 1100,
                760, 1120, 540, 1250, 780, 1300, 820, 330, 960, 470, 1680, 480, 1790, 470, 1560, 1250, 1640, 1270};
        for (int i = 0; i < reeds.length; i += 2) prop(d, p, Obstacle.REEDS, reeds[i], reeds[i + 1], 20);
        prop(d, p, Obstacle.WILLOW, 1150, 860, 18);
        prop(d, p, Obstacle.WILLOW, 960, 1250, 17);
        prop(d, p, Obstacle.WILLOW, 2140, 1160, 17);
        prop(d, p, Obstacle.WILLOW, 830, 470, 15);
        boxProp(d, p, Obstacle.LOG, 1050, 980, 50, 11, 0);
        float[] keep = {1770, 880, 300, 270, 1630, 1060, 170, 110, 1960, 700, 140, 150, 1735, 400, 70, 210, 650, 1170, 130, 90,
                890, 410, 100, 90};
        fill(d, p, r, 90, 40, 40, 2360, 1610, new int[]{Obstacle.BUSH, Obstacle.BUSH, Obstacle.ROCK, Obstacle.REEDS}, 9, 17,
                keep);
        fill(d, p, r, 34, 40, 40, 2360, 1610, new int[]{Obstacle.TREE, Obstacle.TREE, Obstacle.STUMP, Obstacle.BUSH}, 13, 18,
                keep);
        d.pickup(f(p, 2262, 600), 0);
        d.pickup(f(p, 1000, 1410), 0.3f);
        d.pickup(f(p, 780, 790), -0.3f);
        return d;
    }

    // ------------------------------------------------------------------ 2 construction site (easy)

    static TrackDef site() {
        final float hw = 64f;
        float[] c = belt(1880, 370, 190, 2160, 830, -150, 1950, 1270, 170, 560, 380, -230, 40, 840, 210, 330, 1230, -180,
                950, 1250, -160);
        TrackDef d = new TrackDef("Baustelle", "Eine Acht mit Überführung und Schikane", TrackDef.THEME_SITE,
                2400, 1600, hw, startAt(c, 820, 1410), c);
        d.difficulty(2, 0.94f, 0.7f);
        d.offroad(0.7f, 0.88f, 0.8f);
        Path p = path(d);
        Random r = new Random(23);
        // the flyover lifts the north-west diagonal over the other one
        d.bridge(f(p, 1630, 1179), f(p, 1081, 597), 52, 180);
        // a drain pipe on the west side, a kicker on the north-east diagonal
        d.tunnel(f(p, 318, 470), f(p, 285, 690), TrackDef.TUNNEL_PIPE);
        d.kicker(f(p, 1530, 585), 0, 90, 0, 24);
        // sand pit inside the west loop, mud in the chicane, a puddle
        d.zone(Track.SAND, 640, 820, 200, 160, 0.4f);
        d.relZone(Track.MUD, f(p, 2060, 830), 8, 70, 48);
        d.relZone(Track.WATER, f(p, 245, 1000), 0, 60, 44);
        // walls: concrete along the diagonals, tyres around the west hairpin, tubes in the chicane
        d.border(f(p, 1760, 1300), f(p, 820, 380), 0, Theme.BARRIER_JERSEY);
        d.border(f(p, 1060, 1120), f(p, 1700, 260), 0, Theme.BARRIER_JERSEY);
        d.border(f(p, 160, 1150), f(p, 650, 1410), 0, Theme.BARRIER_TIRES);
        d.border(f(p, 2080, 560), f(p, 2110, 1120), 0, Theme.BARRIER_TUBE);
        // hazards: one slow wrecking ball, a roller in the west
        d.critter(Critter.WRECKER, f(p, 2115, 1080), 0, hw + 10, 3.4f);
        d.critter(Critter.ROLLER, f(p, 250, 880), 0, hw - 10, 60);
        d.critterAt(Critter.BIRD, 1350, 1300, 0, 0);
        d.critterAt(Critter.BIRD, 1800, 800, 0, 0);
        // machines and material
        boxProp(d, p, Obstacle.EXCAVATOR, 610, 760, 60, 42, 0);
        prop(d, p, Obstacle.CRANE, 1360, 330, 30);
        prop(d, p, Obstacle.MIXER, 1780, 720, 28);
        boxProp(d, p, Obstacle.CONTAINER, 1850, 960, 34, 80, 0xFF1E88E5);
        boxProp(d, p, Obstacle.CONTAINER, 2310, 380, 30, 90, 0);
        boxProp(d, p, Obstacle.CONTAINER, 1350, 1470, 90, 30, 0xFF43A047);
        boxProp(d, p, Obstacle.PIPES, 760, 990, 70, 22, 0);
        boxProp(d, p, Obstacle.PIPES, 1360, 1300, 60, 22, 0);
        boxProp(d, p, Obstacle.BRICKS, 1320, 520, 34, 26, 0);
        boxProp(d, p, Obstacle.BRICKS, 2290, 1250, 30, 24, 0);
        boxProp(d, p, Obstacle.BRICKS, 480, 980, 30, 24, 0);
        d.decor(TrackDef.DECOR_TARMAC, 1350, 1380, 150, 70);
        d.decor(TrackDef.DECOR_GRAVEL, 1360, 330, 150, 110);
        d.decor(TrackDef.DECOR_GRAVEL, 1790, 820, 130, 160);
        d.decor(TrackDef.DECOR_PLANKS, 820, 600, 40, 30);
        d.decor(TrackDef.DECOR_MUDTRACKS, 2290, 800, 60, 30, 1.2f, 0);
        d.decor(TrackDef.DECOR_MUDTRACKS, 600, 1530, 160, 26, 0.05f, 0);
        float[] keep = {640, 820, 220, 180, 1360, 330, 80, 80, 1780, 720, 60, 60};
        fill(d, p, r, 70, 40, 40, 2360, 1560,
                new int[]{Obstacle.BARREL, Obstacle.SIGN, Obstacle.ROCK, Obstacle.BUSH, Obstacle.BARREL}, 9, 15, keep);
        for (int i = 0; i < 22; i++) {
            float x = 60 + r.nextFloat() * 2280, y = 60 + r.nextFloat() * 1480;
            boxProp(d, p, Obstacle.CRATE, x, y, 14 + r.nextFloat() * 8, 14 + r.nextFloat() * 8, 0);
        }
        // pushable cones and drums
        d.rel(Obstacle.CONE, f(p, 2075, 700), hw * 0.55f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 2085, 760), hw * 0.55f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 560, 150), -hw * 0.5f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 1950, 1440), hw * 0.5f, 9, 0.12f);
        d.rel(Obstacle.BARREL, f(p, 1200, 1140), -hw * 0.55f, 14, 0.6f);
        d.rel(Obstacle.BARREL, f(p, 180, 1250), hw * 0.5f, 14, 0.6f);
        d.pickup(f(p, 2120, 1000), 0);
        d.pickup(f(p, 1200, 1145), 0.3f);
        d.pickup(f(p, 560, 152), -0.3f);
        return d;
    }

    // ------------------------------------------------------------------ 3 farm (medium)

    static TrackDef farm() {
        final float hw = 62f;
        float[] c = belt(2000, 1220, -160, 2030, 360, -150, 1500, 120, 180, 930, 330, -150, 1250, 760, 140, 760, 860, 150,
                330, 520, -150, 300, 1250, -160, 1100, 1300, 150);
        TrackDef d = new TrackDef("Bauernhof", "Lange Geraden, Haarnadel und Scheune", TrackDef.THEME_FARM,
                2300, 1550, hw, startAt(c, 1880, 1350), c);
        d.difficulty(3, 0.96f, 0.4f);
        d.offroad(0.62f, 0.85f, 1.0f);
        Path p = path(d);
        Random r = new Random(31);
        // barn over the top straight
        d.tunnel(f(p, 1910, 222), f(p, 1700, 262), TrackDef.TUNNEL_BARN);
        // duck pond in the farmyard, its brook crosses the bottom straight (a ford)
        d.zone(Track.DEEP, 1560, 1010, 120, 70, -0.2f);
        creek(d, Track.WATER, 40, 1500, 1080, 1470, 1180, 1490, 1300, 1475, 1420, 1490, 1550);
        // bumps on the long east straight
        d.hump(f(p, 2168, 1000), 0, 110, 0, 15);
        d.hump(f(p, 2172, 640), 0, 110, 0, 15);
        d.relZone(Track.MUD, f(p, 470, 690), 0, 80, 52);
        d.relZone(Track.MUD, f(p, 1250, 900), 0, 70, 50);
        // walls: hay bales, plank fences along the fields, tyres in the yard
        d.border(f(p, 140, 700), f(p, 140, 1150), 0, Theme.BARRIER_PLANKS);
        d.border(f(p, 2160, 1150), f(p, 2178, 420), 0, Theme.BARRIER_TIRES);
        // swings, moles, chickens
        d.critter(Critter.SWING, f(p, 160, 900), 0, hw + 6, 2.8f);
        d.critter(Critter.SWING, f(p, 600, 1345), 0, hw + 8, 3.1f);
        d.critter(Critter.MOLE, f(p, 1350, 290), 16, 0, 0);
        d.critter(Critter.MOLE, f(p, 1060, 450), -18, 0, 0);
        d.critter(Critter.MOLE, f(p, 950, 1005), 14, 0, 0);
        d.critterAt(Critter.CHICKEN, 1700, 700, 150, 0);
        d.critterAt(Critter.CHICKEN, 1900, 860, 120, 0);
        d.critterAt(Critter.CHICKEN, 1650, 520, 120, 0);
        d.critterAt(Critter.CHICKEN, 420, 900, 100, 0);
        d.critterAt(Critter.BIRD, 1000, 1100, 0, 0);
        d.critterAt(Critter.BIRD, 1800, 600, 0, 0);
        // the farmyard in the big infield
        boxProp(d, p, Obstacle.BARN, 1800, 560, 110, 60, 0);
        prop(d, p, Obstacle.WELL, 1960, 880, 24);
        boxProp(d, p, Obstacle.TRACTOR, 1620, 800, 46, 26, 0);
        boxProp(d, p, Obstacle.TROUGH, 1850, 1060, 40, 14, 0);
        boxProp(d, p, Obstacle.FENCE, 1760, 1160, 110, 4, 0);
        prop(d, p, Obstacle.HAYROLL, 2000, 450, 24);
        prop(d, p, Obstacle.HAYROLL, 1560, 420, 24);
        prop(d, p, Obstacle.HAYROLL, 930, 340, 26);
        boxProp(d, p, Obstacle.HAY, 1350, 1060, 34, 20, 0);
        d.decor(TrackDef.DECOR_MUDTRACKS, 1700, 700, 140, 36, 0.4f, 0);
        d.zone(Track.MUD, 1950, 1050, 80, 60);
        // fields
        d.decor(TrackDef.DECOR_CROPS, 420, 960, 130, 220);
        d.decor(TrackDef.DECOR_FIELD, 600, 520, 110, 100);
        d.decor(TrackDef.DECOR_CROPS, 2000, 680, 60, 160);
        d.decor(TrackDef.DECOR_FIELD, 1000, 1110, 120, 40);
        d.decor(TrackDef.DECOR_CROPS, 1300, 80, 300, 40);
        d.circle(Obstacle.SCARECROW, 420, 960, 12);
        d.circle(Obstacle.SCARECROW, 600, 520, 12);
        float[] keep = {420, 960, 150, 240, 600, 520, 130, 120, 2000, 680, 80, 180, 1000, 1110, 130, 60, 1300, 80, 320, 60,
                1800, 560, 140, 90, 1560, 1010, 140, 90, 1950, 1050, 100, 80};
        fill(d, p, r, 60, 40, 40, 2260, 1510,
                new int[]{Obstacle.BUSH, Obstacle.HAYROLL, Obstacle.MILKCAN, Obstacle.BUSH, Obstacle.ROCK}, 9, 16, keep);
        fill(d, p, r, 18, 40, 40, 2260, 1510, new int[]{Obstacle.TREE}, 14, 17, keep);
        // loose milk cans
        d.rel(Obstacle.MILKCAN, f(p, 1500, 300), -hw * 0.6f, 10, 0.25f);
        d.rel(Obstacle.MILKCAN, f(p, 1520, 300), -hw * 0.3f, 10, 0.25f);
        d.rel(Obstacle.MILKCAN, f(p, 300, 1405), hw * 0.5f, 10, 0.25f);
        d.pickup(f(p, 2170, 820), 0);
        d.pickup(f(p, 760, 1320), 0.3f);
        d.pickup(f(p, 1250, 620), -0.3f);
        return d;
    }

    // ------------------------------------------------------------------ 4 backyard (medium)

    static TrackDef yard() {
        final float hw = 58f;
        float[] c = belt(320, 330, 130, 1000, 300, 120, 1250, 570, -120, 1940, 320, 130, 1970, 800, 120, 1500, 870, -120,
                1700, 1240, 120, 900, 1240, 120, 950, 860, -115, 330, 1100, 130);
        TrackDef d = new TrackDef("Hinterhof", "Enge Kehren unterm Gartentisch, Vorsicht Hund!", TrackDef.THEME_YARD,
                2200, 1500, hw, startAt(c, 192, 700), c);
        d.difficulty(4, 0.98f, 0.2f);
        d.offroad(0.7f, 0.9f, 0.7f);
        Path p = path(d);
        Random r = new Random(41);
        // garden table over the top straight
        float t0 = f(p, 520, 196), t1 = f(p, 820, 186);
        d.tunnel(t0, t1, TrackDef.TUNNEL_TABLE);
        for (int s = -1; s <= 1; s += 2) {
            d.rel(Obstacle.TABLE_LEG, t0 + 0.002f, s * (hw + 32), 7, 0);
            d.rel(Obstacle.TABLE_LEG, t1 - 0.002f, s * (hw + 32), 7, 0);
        }
        d.decor(TrackDef.DECOR_PATIO, 670, 190, 260, 110);
        d.kicker(f(p, 1560, 470), 0, 90, 0, 24);
        d.relZone(Track.WATER, f(p, 2080, 560), 0, 60, 44);
        d.relZone(Track.WATER, f(p, 1300, 1360), 0, 60, 44);
        // sandbox between the southern hairpins
        d.zone(Track.SAND, 1250, 1120, 170, 60);
        d.decor(TrackDef.DECOR_SANDBOX, 1250, 1120, 190, 64);
        // walls: brick edging, the garden hose along the lawn, tyres by the sandbox
        d.border(f(p, 2070, 330), f(p, 2088, 800), 0, Theme.BARRIER_TUBE);
        d.border(f(p, 1600, 1360), f(p, 1000, 1360), 0, Theme.BARRIER_TIRES);
        // the dog by its kennel, cats
        d.critterAt(Critter.DOG, 400, 640, 160, 0);
        boxProp(d, p, Obstacle.DOGHOUSE, 400, 600, 32, 26, 0);
        d.critter(Critter.CAT, f(p, 192, 1000), 0, hw + 50, 0);
        d.critter(Critter.CAT, f(p, 1700, 360), 0, hw + 50, 0);
        d.critter(Critter.CAT, f(p, 1700, 830), 0, hw + 50, 0);
        d.critterAt(Critter.BIRD, 600, 800, 0, 0);
        d.critterAt(Critter.BIRD, 1650, 600, 0, 0);
        // garden furniture and beds
        d.circle(Obstacle.POOL, 640, 560, 105);
        boxProp(d, p, Obstacle.SHED, 560, 930, 80, 55, 0);
        prop(d, p, Obstacle.GRILL, 1760, 560, 16);
        boxProp(d, p, Obstacle.CHAIR, 1680, 640, 16, 14, 0);
        boxProp(d, p, Obstacle.CHAIR, 1840, 470, 16, 14, 0);
        prop(d, p, Obstacle.BIRDBATH, 2120, 1100, 16);
        d.decor(TrackDef.DECOR_FLOWERBED, 1250, 960, 120, 40);
        d.decor(TrackDef.DECOR_FLOWERBED, 1500, 120, 200, 50);
        d.decor(TrackDef.DECOR_LEAVES, 800, 750, 110, 80);
        d.decor(TrackDef.DECOR_HOSE, 1500, 1000, 90, 14, 0.4f, 0);
        int[] gn = {0xFFE53935, 0xFF1E88E5, 0xFFFDD835, 0xFF43A047};
        float[] gnomes = {350, 1300, 700, 760, 1250, 1000, 1600, 1100, 1800, 680, 2120, 1300, 860, 420, 2060, 150, 1150, 820};
        for (int i = 0; i < gnomes.length; i += 2) {
            if (roadGap(d, p, gnomes[i], gnomes[i + 1]) > d.wallMargin + PROP_GAP + 9)
                d.circle(Obstacle.GNOME, gnomes[i], gnomes[i + 1], 9, gn[(i / 2) % 4]);
        }
        float[] keep = {640, 560, 125, 125, 560, 930, 100, 80, 1250, 1120, 230, 110, 400, 620, 90, 80, 670, 190, 280, 130};
        fill(d, p, r, 70, 40, 40, 2160, 1460, new int[]{Obstacle.BUSH, Obstacle.POT, Obstacle.BUSH, Obstacle.POT}, 9, 15,
                keep);
        fill(d, p, r, 14, 40, 40, 2160, 1460, new int[]{Obstacle.TREE}, 14, 17, keep);
        d.rel(Obstacle.BALL, f(p, 1820, 1240), hw * 0.4f, 15, 0xFFE53935, 0.3f);
        d.rel(Obstacle.BALL, f(p, 1000, 180), -hw * 0.3f, 13, 0xFF1E88E5, 0.3f);
        d.rel(Obstacle.BALL, f(p, 800, 1100), 0, 12, 0xFFFDD835, 0.25f);
        d.pickup(f(p, 192, 470), 0);
        d.pickup(f(p, 1080, 1360), 0.3f);
        d.pickup(f(p, 1700, 360), -0.3f);
        return d;
    }

    // ------------------------------------------------------------------ 5 minigolf (hard)

    static TrackDef golf() {
        final float hw = 56f;
        float[] c = belt(1600, 290, 130, 1860, 620, 220, 1950, 1150, 140, 1350, 1260, 110, 640, 280, -120, 260, 470, -110,
                520, 820, 110, 270, 1190, -110, 880, 1250, -110);
        TrackDef d = new TrackDef("Minigolf", "Windmühle, Brücke und Bunker-Abkürzung", TrackDef.THEME_GOLF,
                2200, 1500, hw, startAt(c, 1450, 1357), c);
        d.difficulty(5, 1.0f, 0f);
        d.offroad(0.62f, 0.8f, 1.0f);
        d.wallMargin = 6f;
        Path p = path(d);
        // bunker shortcut across the mouth of the western hairpin
        d.shortcut(f(p, 300, 600), f(p, 300, 1060), 0.8f, 0.35f, 255, 740, 250, 900);
        d.zone(Track.SAND, 255, 830, 60, 150);
        Random r = new Random(53);
        // windmill on the east straight, bridge over the crossing
        float w0 = f(p, 2085, 860), w1 = f(p, 2088, 1040);
        d.tunnel(w0, w1, TrackDef.TUNNEL_WINDMILL);
        d.critter(Critter.WINDMILL, w0, 0, 1.6f, 0);
        d.bridge(f(p, 1225, 1262), f(p, 975, 715), 46, 160);
        // jump over the water hazard on the north-east diagonal
        d.kicker(f(p, 1280, 660), 0, 85, 0, 26);
        d.zone(Track.WATER, 1360, 500, 46, 90, 0.4f);
        // hazards
        d.critter(Critter.GOLFBALL, f(p, 1800, 300), 0, hw + 30, 150);
        d.critter(Critter.GOLFBALL, f(p, 160, 470), 0, hw + 30, 130);
        d.critter(Critter.GOLFBALL, f(p, 600, 1330), 0, hw + 30, 140);
        d.critterAt(Critter.BIRD, 1650, 700, 0, 0);
        d.critterAt(Critter.DUCK, 720, 540, 60, 0);
        // the course around
        d.zone(Track.DEEP, 720, 540, 110, 80);
        d.decor(TrackDef.DECOR_GOLFLANE, 1620, 640, 200, 40, 0.3f, 0);
        d.decor(TrackDef.DECOR_GOLFLANE, 1650, 960, 220, 40, -0.1f, 0xFF2A8C40);
        d.decor(TrackDef.DECOR_GOLFLANE, 650, 980, 100, 34, 0.5f, 0xFF3FA555);
        d.decor(TrackDef.DECOR_HOLE, 1780, 700, 8, 8);
        d.decor(TrackDef.DECOR_HOLE, 1840, 940, 8, 8);
        d.decor(TrackDef.DECOR_HOLE, 720, 1020, 8, 8);
        d.decor(TrackDef.DECOR_FOUNTAIN, 1110, 1310, 46, 46);
        d.circle(Obstacle.FLAG, 1782, 696, 6);
        d.circle(Obstacle.FLAG, 1842, 936, 6);
        d.circle(Obstacle.FLAG, 722, 1016, 6);
        prop(d, p, Obstacle.LIGHTHOUSE, 1500, 1100, 24);
        prop(d, p, Obstacle.LIGHTHOUSE, 900, 400, 22);
        boxProp(d, p, Obstacle.GOLFBLOCK, 1500, 820, 40, 14, 0);
        boxProp(d, p, Obstacle.GOLFBLOCK, 1700, 420, 14, 30, 0);
        boxProp(d, p, Obstacle.BENCH, 1000, 1440, 40, 10, 0);
        boxProp(d, p, Obstacle.BENCH, 2150, 700, 10, 40, 0);
        float[] keep = {1620, 640, 220, 70, 1650, 960, 240, 70, 650, 980, 120, 60, 720, 540, 130, 100, 1110, 1310, 60, 60};
        fill(d, p, r, 60, 40, 40, 2160, 1460, new int[]{Obstacle.BUSH, Obstacle.BUSH, Obstacle.ROCK, Obstacle.POT}, 9, 15,
                keep);
        fill(d, p, r, 12, 40, 40, 2160, 1460, new int[]{Obstacle.TREE}, 13, 16, keep);
        d.rel(Obstacle.GOLFBALL, f(p, 1700, 210), -hw * 0.4f, 9, 0.15f);
        d.rel(Obstacle.GOLFBALL, f(p, 400, 1310), hw * 0.4f, 9, 0.15f);
        d.pickup(f(p, 640, 160), 0);
        d.pickup(f(p, 600, 1330), -0.3f);
        d.pickup(f(p, 1790, 340), 0.3f);
        return d;
    }

    // ------------------------------------------------------------------ 6 haunted graveyard (hardest)

    static TrackDef haunted() {
        final float hw = 52f;
        float[] c = belt(1975, 1240, -110, 1870, 330, -100, 1500, 110, 150, 1120, 300, -95, 1420, 700, 90, 1050, 840, -90,
                1280, 1100, 90, 700, 1110, 90, 620, 700, -90, 420, 300, -100, 250, 1230, -100, 1250, 1290, -100);
        TrackDef d = new TrackDef("Geisterfriedhof", "Schikanen, Glatteis und Geister – für Profis", TrackDef.THEME_HAUNT,
                2200, 1500, hw, startAt(c, 720, 1358), c);
        d.difficulty(6, 1.02f, 0f);
        Path p = path(d);
        Random r = new Random(67);
        d.offroad(0.62f, 0.82f, 0.95f);
        // the crypt on the west side
        d.tunnel(f(p, 305, 480), f(p, 262, 760), TrackDef.TUNNEL_CRYPT);
        // hazards
        d.critter(Critter.SCYTHE, f(p, 2060, 820), 0, hw + 14, 2.5f);
        d.critter(Critter.SCYTHE, f(p, 1600, 1372), 0, hw + 12, 2.8f);
        d.critter(Critter.PIT, f(p, 1700, 245), 18, 28, 0);
        d.critter(Critter.PIT, f(p, 1240, 770), -18, 26, 0);
        d.critter(Critter.PIT, f(p, 950, 1376), 18, 28, 0);
        d.critter(Critter.HAND, f(p, 230, 1000), 16, 0, 0);
        d.critter(Critter.HAND, f(p, 1300, 245), -16, 0, 0);
        d.critter(Critter.HAND, f(p, 1240, 520), 16, 0, 0);
        d.critter(Critter.HAND, f(p, 1150, 975), -16, 0, 0);
        d.critter(Critter.HAND, f(p, 660, 900), 16, 0, 0);
        d.critter(Critter.GHOST, f(p, 2065, 600), 0, 150, 0.5f);
        d.critter(Critter.GHOST, f(p, 950, 1195), 0, 150, 0.6f);
        d.critter(Critter.GHOST, f(p, 420, 200), 0, 150, 0.45f);
        d.critterAt(Critter.BAT, 1750, 800, 260, 0);
        d.critterAt(Critter.BAT, 800, 500, 200, 0);
        d.critterAt(Critter.BAT, 450, 900, 180, 0);
        d.relZone(Track.ICE, f(p, 1510, 700), 0, 90, 52);
        d.relZone(Track.ICE, f(p, 960, 840), 0, 90, 52);
        d.relZone(Track.ICE, f(p, 1500, 262), 0, 100, 52);
        d.relZone(Track.MUD, f(p, 2080, 1050), 0, 80, 50);
        // walls: iron railings in the chicanes, hedges along the bottom
        d.border(f(p, 1080, 410), f(p, 700, 1200), 0, Theme.BARRIER_IRON);
        d.border(f(p, 300, 1330), f(p, 1900, 1352), 0, Theme.BARRIER_HEDGE);
        // graves in rows, tombs and dead trees
        for (int row = 0; row < 6; row++) {
            for (int k = 0; k < 5; k++) {
                float x = 1620 + k * 90 + (row & 1) * 45, y = 420 + row * 130;
                float jx = x + (r.nextFloat() - 0.5f) * 14, jy = y + (r.nextFloat() - 0.5f) * 8;
                if (roadGap(d, p, jx, jy) < d.wallMargin + PROP_GAP + 12 || !free(d, jx, jy, 14, 4)) continue;
                if (r.nextFloat() < 0.3f) d.circle(Obstacle.CROSS, jx, jy, 10);
                else d.box(Obstacle.GRAVE, jx, jy, 15, 6);
            }
        }
        for (int row = 0; row < 6; row++) {
            for (int k = 0; k < 2; k++) {
                float x = 410 + k * 90 + (row & 1) * 40, y = 480 + row * 120;
                float jx = x + (r.nextFloat() - 0.5f) * 14, jy = y + (r.nextFloat() - 0.5f) * 8;
                if (roadGap(d, p, jx, jy) < d.wallMargin + PROP_GAP + 12 || !free(d, jx, jy, 14, 4)) continue;
                d.box(Obstacle.GRAVE, jx, jy, 15, 6);
            }
        }
        boxProp(d, p, Obstacle.TOMB, 800, 470, 50, 30, 0);
        boxProp(d, p, Obstacle.TOMB, 1800, 1150, 46, 28, 0);
        prop(d, p, Obstacle.OBELISK, 1700, 1000, 18);
        prop(d, p, Obstacle.OBELISK, 480, 1080, 16);
        prop(d, p, Obstacle.DEADTREE, 1350, 450, 18);
        prop(d, p, Obstacle.DEADTREE, 2100, 150, 18);
        prop(d, p, Obstacle.DEADTREE, 900, 1000, 17);
        d.decor(TrackDef.DECOR_GRAVEMOUND, 800, 620, 80, 40);
        d.decor(TrackDef.DECOR_LEAVES, 1800, 900, 160, 90);
        d.decor(TrackDef.DECOR_LEAVES, 480, 700, 80, 160);
        float[] keep = {};
        fill(d, p, r, 50, 40, 40, 2160, 1460,
                new int[]{Obstacle.GRAVE, Obstacle.CROSS, Obstacle.BUSH, Obstacle.DEADTREE, Obstacle.ROCK}, 9, 15, keep);
        // lanterns along the lanes
        for (int i = 0; i < 22; i++) {
            float fr = i / 22f + 0.01f;
            d.rel(Obstacle.LANTERN, fr, (i % 2 == 0 ? 1 : -1) * (hw + d.wallMargin + 28), 7, 0);
        }
        d.rel(Obstacle.PUMPKIN, f(p, 2075, 450), hw * 0.5f, 13, 0.5f);
        d.rel(Obstacle.PUMPKIN, f(p, 1300, 780), -hw * 0.4f, 12, 0.5f);
        d.rel(Obstacle.PUMPKIN, f(p, 280, 1100), hw * 0.4f, 13, 0.5f);
        d.pickup(f(p, 1800, 1360), -0.3f);
        d.pickup(f(p, 1900, 232), 0);
        d.pickup(f(p, 330, 330), 0.3f);
        return d;
    }
}
