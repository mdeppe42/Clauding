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

    private static Path path(TrackDef d) {
        return Path.loop(d.ctrl, d.startFrac, Track.SPACING, d.halfWidth);
    }

    /** Fraction of the lap closest to world point (x, y). */
    private static float f(Path p, float x, float y) {
        return p.nearestGlobal(x, y) / (float) p.n;
    }

    /** Distance from (x, y) to the road edge of the main loop. */
    private static float roadGap(Path p, float x, float y) {
        int i = p.nearestGlobal(x, y);
        return M.len(p.px[i] - x, p.py[i] - y) - p.hw;
    }

    /** Random obstacles in a rectangle, keeping a gap to the road and to the given keep-out ellipses. */
    private static void scatter(TrackDef d, Path p, Random r, int kind, float x0, float y0, float x1, float y1, int count,
                                float rmin, float rmax, float gap, float... keepOut) {
        int tries = 0;
        int placed = 0;
        while (placed < count && tries < count * 30) {
            tries++;
            float x = x0 + r.nextFloat() * (x1 - x0), y = y0 + r.nextFloat() * (y1 - y0);
            float rad = rmin + r.nextFloat() * (rmax - rmin);
            if (roadGap(p, x, y) < gap + rad) continue;
            boolean bad = false;
            for (int k = 0; k + 3 < keepOut.length; k += 4) {
                float u = (x - keepOut[k]) / keepOut[k + 2], v = (y - keepOut[k + 1]) / keepOut[k + 3];
                if (u * u + v * v < 1) bad = true;
            }
            for (int k = 0; k < d.obstacles.size() && !bad; k++) {
                Obstacle o = d.obstacles.get(k);
                if (M.len(o.x - x, o.y - y) < o.extent() + rad + 14) bad = true;
            }
            if (bad) continue;
            d.circle(kind, x, y, rad);
            placed++;
        }
    }

    /** Obstacles along the outside of the road edge between two lap fractions. */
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

    private static void edge(TrackDef d, Path p, int kind, float from, float to, float step, float side, float gap, float size,
                             int color) {
        float lap = p.length;
        float span = to - from;
        if (span < 0) span += 1;
        int count = Math.max(1, (int) (span * lap / step));
        for (int k = 0; k <= count; k++) {
            float fr = (from + span * k / count) % 1f;
            d.rel(kind, fr, side * (p.hw + gap + size), size, color, 0);
        }
    }

    // ------------------------------------------------------------------ 1 pond

    static TrackDef pond() {
        TrackDef d = new TrackDef("Seerosenteich", "Frösche, Steg und Furt am Wasser", TrackDef.THEME_POND,
                3300, 2500, 72, 0.0f,
                1150, 2100, 1600, 2110, 2300, 2070, 2780, 1950, 2980, 1640,
                2830, 1320, 2580, 1150, 2620, 880, 2880, 640, 2830, 360,
                2450, 280, 2000, 360, 1550, 440, 1150, 400, 760, 320,
                440, 470, 340, 820, 500, 1180, 390, 1560, 430, 1900, 720, 2075);
        Path p = path(d);
        Random r = new Random(11);
        // the pond with its northern arm, a small pool inside the bend and the creek
        d.zone(Track.DEEP, 1450, 1250, 640, 340);
        d.zone(Track.DEEP, 960, 1190, 290, 240);
        d.zone(Track.DEEP, 1500, 600, 120, 250, 0.15f);
        d.zone(Track.DEEP, 1480, 860, 170, 110);
        d.zone(Track.DEEP, 2300, 1260, 130, 95);
        creek(d, Track.WATER, 52, 1800, 1560, 1860, 1760, 1830, 1960, 1880, 2160, 1850, 2350, 1880, 2520);
        // bridge over the arm
        d.bridge(f(p, 1890, 395), f(p, 1110, 400), 52, 230);
        // kicker in front of the creek
        d.kicker(f(p, 1590, 2108), 0, 95, 0, 27);
        // shortcut: the ford through the reed marsh in the east
        d.shortcut(f(p, 2975, 1660), f(p, 2860, 610), 0.82f, 0.35f, 3085, 1350, 3090, 1000, 3010, 760);
        creek(d, Track.WATER, 80, 3060, 1440, 3100, 1250, 3070, 1060, 3020, 860);
        d.zone(Track.MUD, 3070, 1420, 80, 70);
        // frogs hop across the road by the water
        d.critter(Critter.FROG, f(p, 500, 1180), -20, p.hw + 40, 0);
        d.critter(Critter.FROG, f(p, 470, 1080), 20, p.hw + 40, 0);
        d.critter(Critter.FROG, f(p, 2590, 1150), 0, p.hw + 40, 0);
        d.critter(Critter.FROG, f(p, 2600, 1060), 10, p.hw + 40, 0);
        d.critter(Critter.FROG, f(p, 760, 330), 0, p.hw + 40, 0);
        d.critter(Critter.FROG, f(p, 2100, 2080), 0, p.hw + 40, 0);
        d.critterAt(Critter.DUCK, 1350, 1230, 230, 0);
        d.critterAt(Critter.DUCK, 1600, 1300, 150, 0);
        d.critterAt(Critter.DUCK, 950, 1180, 110, 0);
        d.critterAt(Critter.BIRD, 1900, 1750, 0, 0);
        d.critterAt(Critter.BIRD, 700, 1650, 0, 0);
        // water plants and the jetty
        d.decor(TrackDef.DECOR_LILY, 1250, 1200, 260, 140);
        d.decor(TrackDef.DECOR_LILY, 1700, 1350, 170, 100);
        d.decor(TrackDef.DECOR_LILY, 900, 1150, 140, 110);
        d.decor(TrackDef.DECOR_LILY, 1520, 600, 60, 150);
        d.decor(TrackDef.DECOR_JETTY, 1350, 1640, 26, 70);
        d.decor(TrackDef.DECOR_STONES, 2000, 1640, 120, 60);
        d.decor(TrackDef.DECOR_STONES, 820, 1480, 90, 50);
        d.decor(TrackDef.DECOR_FLOWERBED, 2250, 1700, 110, 60);
        d.decor(TrackDef.DECOR_PATCH, 600, 900, 160, 110, 0, 0x443E2E1E);
        // reeds on the shores
        float[] reeds = {830, 1020, 1100, 960, 1720, 1010, 2060, 1300, 1720, 1560, 1000, 1440, 740, 1330, 1620, 740, 1390, 760,
                2190, 1180, 2420, 1330, 1880, 1520, 3210, 1060, 2950, 1010, 2990, 1250};
        for (int i = 0; i < reeds.length; i += 2) d.circle(Obstacle.REEDS, reeds[i], reeds[i + 1], 24);
        d.circle(Obstacle.WILLOW, 1150, 1760, 18);
        d.circle(Obstacle.WILLOW, 2150, 1500, 17);
        d.circle(Obstacle.WILLOW, 2050, 860, 18);
        d.circle(Obstacle.TREE, 900, 1760, 15);
        d.circle(Obstacle.TREE, 160, 1250, 16);
        d.circle(Obstacle.TREE, 170, 2300, 16);
        d.circle(Obstacle.TREE, 3150, 2300, 15);
        d.circle(Obstacle.TREE, 1250, 150, 14);
        d.circle(Obstacle.TREE, 2200, 150, 15);
        d.circle(Obstacle.TREE, 3170, 420, 15);
        d.circle(Obstacle.STUMP, 2400, 1700, 16);
        d.box(Obstacle.LOG, 1950, 2330, 60, 11);
        d.box(Obstacle.LOG, 700, 650, 11, 55);
        float[] keep = {1450, 1250, 700, 400, 960, 1190, 330, 290, 1500, 600, 170, 300, 2300, 1260, 170, 140, 1850, 1900, 90, 420,
                3075, 1120, 140, 400};
        scatter(d, p, r, Obstacle.BUSH, 60, 60, 3240, 2440, 26, 18, 30, 40, keep);
        scatter(d, p, r, Obstacle.ROCK, 60, 60, 3240, 2440, 14, 14, 26, 36, keep);
        scatter(d, p, r, Obstacle.TREE, 60, 60, 3240, 2440, 8, 13, 17, 60, keep);
        d.rel(Obstacle.LOG, f(p, 2800, 1940), p.hw + 60, 14, 0);
        d.pickup(f(p, 2300, 2070), 0);
        d.pickup(f(p, 2450, 285), 0.5f);
        d.pickup(f(p, 345, 800), -0.4f);
        return d;
    }

    // ------------------------------------------------------------------ 2 construction site

    static TrackDef site() {
        TrackDef d = new TrackDef("Baustelle", "Über die Brücke, durchs Rohr, ab in den Sand", TrackDef.THEME_SITE,
                3400, 2400, 70, 0.0f,
                3110, 1150, 3080, 1560, 2880, 1860, 2450, 1900, 2100, 1620,
                1700, 1200, 1300, 780, 1000, 470, 560, 450, 260, 800,
                230, 1300, 380, 1780, 750, 2020, 1100, 1930, 1350, 1620,
                1700, 1200, 2050, 780, 2450, 470, 2880, 470, 3060, 680, 3110, 960);
        Path p = path(d);
        Random r = new Random(22);
        d.offroad(0.66f, 0.85f, 0.8f);
        // ramp bridge over the crossing
        d.bridge(f(p, 1290, 1690), f(p, 2140, 700), 64, 270);
        // concrete pipe tunnel
        d.tunnel(f(p, 2860, 1870), f(p, 2480, 1900), TrackDef.TUNNEL_PIPE);
        // plank jump
        d.kicker(f(p, 2560, 470), 0, 100, 0, 30);
        // sand shortcut through the left loop
        d.shortcut(f(p, 700, 445), f(p, 450, 1870), 0.85f, 0.4f, 540, 640, 570, 1000, 590, 1400, 540, 1700);
        d.zone(Track.SAND, 570, 1180, 120, 430);
        d.zone(Track.SAND, 1950, 1980, 170, 70);
        // mud puddles on the road
        d.relZone(Track.MUD, f(p, 3090, 1480), 15, 80, 52);
        d.relZone(Track.MUD, f(p, 1000, 470), -10, 90, 55);
        d.relZone(Track.WATER, f(p, 260, 950), 10, 70, 50);
        // moving machines
        d.critter(Critter.ROLLER, f(p, 820, 2010), 0, p.hw + 40, 85);
        d.critter(Critter.WRECKER, f(p, 820, 450), 0, 72, 2.9f);
        d.critter(Critter.WRECKER, f(p, 2950, 500), 0, 68, 3.3f);
        d.critterAt(Critter.BIRD, 1700, 1950, 0, 0);
        // site equipment
        d.box(Obstacle.EXCAVATOR, 1700, 400, 60, 42);
        d.circle(Obstacle.CRANE, 1720, 1950, 30);
        d.box(Obstacle.CONTAINER, 2650, 1150, 95, 36);
        d.box(Obstacle.CONTAINER, 2700, 1260, 95, 36);
        d.box(Obstacle.CONTAINER, 950, 1150, 36, 90);
        d.circle(Obstacle.MIXER, 2620, 820, 34);
        d.box(Obstacle.BRICKS, 2400, 1350, 34, 26);
        d.box(Obstacle.BRICKS, 2480, 1400, 30, 24);
        d.box(Obstacle.PIPES, 1050, 830, 70, 24);
        d.box(Obstacle.PIPES, 2200, 1150, 26, 70);
        d.box(Obstacle.CRATE, 1550, 1900, 24, 24);
        d.circle(Obstacle.SIGN, 3250, 1100, 10);
        d.circle(Obstacle.SIGN, 1450, 600, 10);
        d.box(Obstacle.BARRICADE, 3250, 1700, 12, 60);
        d.box(Obstacle.BARRICADE, 2000, 2200, 70, 12);
        d.box(Obstacle.BARRICADE, 120, 1600, 12, 70);
        d.box(Obstacle.CRATE, 2100, 300, 22, 22);
        d.box(Obstacle.CRATE, 2150, 330, 18, 18);
        // cones and barrels to knock around
        d.rel(Obstacle.CONE, f(p, 2980, 1750), p.hw * 0.6f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 2950, 1790), p.hw * 0.62f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 400, 1820), -p.hw * 0.6f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 330, 1650), -p.hw * 0.55f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 1300, 780), p.hw * 0.55f, 9, 0.12f);
        d.rel(Obstacle.CONE, f(p, 2300, 560), -p.hw * 0.55f, 9, 0.12f);
        d.rel(Obstacle.BARREL, f(p, 2150, 1650), p.hw + 30, 15, 0.6f);
        d.rel(Obstacle.BARREL, f(p, 3110, 1000), -p.hw - 30, 15, 0.6f);
        d.rel(Obstacle.BARREL, f(p, 3110, 1050), -p.hw - 32, 15, 0.6f);
        d.rel(Obstacle.BARREL, f(p, 600, 2000), p.hw + 30, 15, 0.6f);
        float[] keep = {570, 1180, 200, 520, 1700, 1200, 300, 300};
        scatter(d, p, r, Obstacle.ROCK, 60, 60, 3340, 2340, 12, 12, 22, 40, keep);
        scatter(d, p, r, Obstacle.CRATE, 60, 60, 3340, 2340, 5, 16, 20, 50, keep);
        scatter(d, p, r, Obstacle.BUSH, 60, 60, 3340, 2340, 6, 18, 24, 50, keep);
        d.decor(TrackDef.DECOR_TARMAC, 1700, 1600, 120, 70);
        d.decor(TrackDef.DECOR_TARMAC, 2600, 1650, 90, 50);
        d.decor(TrackDef.DECOR_PLANKS, 1300, 300, 60, 30);
        d.decor(TrackDef.DECOR_PLANKS, 3200, 2250, 40, 50);
        d.decor(TrackDef.DECOR_GRAVEL, 850, 1500, 120, 80);
        d.decor(TrackDef.DECOR_GRAVEL, 2700, 900, 140, 90);
        d.decor(TrackDef.DECOR_MUDTRACKS, 1500, 1350, 90, 40, 0.7f, 0);
        d.decor(TrackDef.DECOR_MUDTRACKS, 2300, 900, 90, 40, -0.4f, 0);
        d.pickup(f(p, 3100, 1300), 0);
        d.pickup(f(p, 1150, 620), -0.4f);
        d.pickup(f(p, 2700, 470), -0.4f);
        return d;
    }

    // ------------------------------------------------------------------ 3 farm

    static TrackDef farm() {
        TrackDef d = new TrackDef("Bauernhof", "Furten, Hühner, Maulwürfe und Reifenschaukeln", TrackDef.THEME_FARM,
                3600, 2600, 70, 0.0f,
                1300, 2290, 1900, 2150, 2250, 2280, 2700, 2300, 3150, 2050,
                3250, 1600, 2950, 1300, 3050, 950, 3250, 600, 2950, 280,
                2450, 330, 2150, 650, 1800, 450, 1400, 300, 950, 380,
                700, 700, 950, 1050, 900, 1400, 500, 1550, 350, 1900, 800, 2250);
        Path p = path(d);
        Random r = new Random(33);
        d.offroad(0.6f, 0.85f, 1.0f);
        // two fords
        creek(d, Track.WATER, 55, 2080, 1600, 2050, 1800, 2100, 2000, 2060, 2200, 2090, 2400, 2060, 2620);
        creek(d, Track.WATER, 52, 2720, 1290, 2950, 1370, 3150, 1480, 3350, 1560, 3560, 1610);
        d.zone(Track.DEEP, 2080, 1520, 90, 100);
        // mud shortcut across the pig pasture
        d.shortcut(f(p, 2470, 330), f(p, 1760, 435), 0.85f, 0.4f, 2200, 300, 1950, 330);
        d.zone(Track.MUD, 2110, 320, 230, 75);
        d.relZone(Track.MUD, f(p, 700, 720), 0, 90, 60);
        // the barn the road runs through
        d.tunnel(f(p, 1370, 300), f(p, 1030, 360), TrackDef.TUNNEL_BARN);
        // humps on the dirt road
        d.hump(f(p, 3240, 1680), 0, 120, 0, 18);
        d.hump(f(p, 520, 1540), 0, 120, 0, 16);
        d.hump(f(p, 2900, 2190), 0, 110, 0, 14);
        // tire swings
        d.critter(Critter.SWING, f(p, 930, 1220), 0, 62, 2.7f);
        d.critter(Critter.SWING, f(p, 2620, 2300), 0, 66, 3.1f);
        // moles in the field, chickens around the barn
        d.critter(Critter.MOLE, f(p, 3060, 980), 18, 0, 0);
        d.critter(Critter.MOLE, f(p, 3150, 760), -22, 0, 0);
        d.critter(Critter.MOLE, f(p, 3000, 1180), -10, 0, 0);
        d.critter(Critter.MOLE, f(p, 1500, 2230), 20, 0, 0);
        d.critterAt(Critter.CHICKEN, 1200, 560, 150, 0);
        d.critterAt(Critter.CHICKEN, 1450, 520, 150, 0);
        d.critterAt(Critter.CHICKEN, 1050, 560, 120, 0);
        d.critterAt(Critter.CHICKEN, 700, 1100, 150, 0);
        d.critterAt(Critter.CHICKEN, 2450, 2100, 140, 0);
        d.critterAt(Critter.BIRD, 1900, 1200, 0, 0);
        d.critterAt(Critter.BIRD, 2500, 900, 0, 0);
        // farm buildings and things
        d.box(Obstacle.BARN, 1700, 1050, 120, 75);
        d.box(Obstacle.TRACTOR, 2450, 1350, 46, 26);
        d.box(Obstacle.TROUGH, 1450, 700, 40, 14);
        d.circle(Obstacle.WELL, 1950, 850, 26);
        d.circle(Obstacle.SCARECROW, 2600, 750, 12);
        d.circle(Obstacle.SCARECROW, 1300, 1600, 12);
        d.box(Obstacle.HAY, 2300, 1650, 34, 20);
        d.box(Obstacle.HAY, 2340, 1700, 34, 20);
        d.circle(Obstacle.HAYROLL, 1250, 1150, 28);
        d.circle(Obstacle.HAYROLL, 1310, 1210, 28);
        d.circle(Obstacle.HAYROLL, 3400, 2350, 28);
        d.box(Obstacle.FENCE, 1700, 1250, 200, 4);
        d.box(Obstacle.FENCE, 2150, 890, 160, 4);
        d.box(Obstacle.FENCE, 3420, 1100, 4, 220);
        d.rel(Obstacle.MILKCAN, f(p, 1500, 300), -p.hw - 28, 10, 0.25f);
        d.rel(Obstacle.MILKCAN, f(p, 1520, 305), -p.hw - 50, 10, 0.25f);
        d.rel(Obstacle.HAY, f(p, 1900, 2150), -p.hw - 40, 22, 0);
        d.decor(TrackDef.DECOR_CROPS, 2050, 1100, 300, 170);
        d.decor(TrackDef.DECOR_FIELD, 2550, 1050, 170, 200);
        d.decor(TrackDef.DECOR_CROPS, 1500, 1750, 300, 150);
        d.decor(TrackDef.DECOR_FIELD, 3350, 1000, 120, 300);
        d.decor(TrackDef.DECOR_MUDTRACKS, 1950, 650, 80, 30, 0.3f, 0);
        float[] keep = {2050, 1100, 330, 200, 2550, 1050, 200, 230, 1500, 1750, 330, 180, 2080, 2120, 100, 560,
                3110, 1460, 450, 120, 2110, 320, 260, 110, 1700, 1050, 170, 140};
        scatter(d, p, r, Obstacle.TREE, 60, 60, 3540, 2540, 18, 14, 18, 60, keep);
        scatter(d, p, r, Obstacle.BUSH, 60, 60, 3540, 2540, 14, 18, 26, 40, keep);
        scatter(d, p, r, Obstacle.HAYROLL, 60, 60, 3540, 2540, 4, 24, 28, 50, keep);
        d.pickup(f(p, 2700, 2300), 0);
        d.pickup(f(p, 950, 380), 0.4f);
        d.pickup(f(p, 3250, 600), -0.4f);
        return d;
    }

    // ------------------------------------------------------------------ 4 backyard

    static TrackDef yard() {
        TrackDef d = new TrackDef("Hinterhof", "Vorsicht, bissiger Hund!", TrackDef.THEME_YARD,
                3200, 2400, 68, 0.0f,
                1300, 2060, 2300, 2050, 2800, 1880, 2950, 1450, 2900, 900,
                2950, 500, 2700, 260, 2200, 330, 1950, 700, 1800, 1100,
                1500, 1260, 1200, 1100, 1050, 700, 800, 330, 450, 380,
                300, 800, 450, 1300, 350, 1700, 550, 2000);
        Path p = path(d);
        Random r = new Random(44);
        d.offroad(0.7f, 0.9f, 0.7f);
        // garden table: the road runs underneath
        float t0 = f(p, 2930, 1320), t1 = f(p, 2905, 1000);
        d.tunnel(t0, t1, TrackDef.TUNNEL_TABLE);
        for (int s = -1; s <= 1; s += 2) {
            d.rel(Obstacle.TABLE_LEG, t0 + 0.002f, s * (p.hw + 26), 7, 0);
            d.rel(Obstacle.TABLE_LEG, t1 - 0.002f, s * (p.hw + 26), 7, 0);
        }
        // sandbox shortcut over the top
        d.shortcut(f(p, 2210, 330), f(p, 790, 330), 0.82f, 0.35f, 1850, 250, 1500, 230, 1150, 250);
        d.zone(Track.SAND, 1500, 240, 260, 80);
        d.decor(TrackDef.DECOR_SANDBOX, 1500, 240, 250, 70);
        // ramp over the garden hose
        d.kicker(f(p, 330, 1000), 0, 95, 0, 26);
        d.decor(TrackDef.DECOR_HOSE, 360, 1180, 120, 14, 1.6f, 0);
        // the chained dog by its house next to the straight
        d.box(Obstacle.DOGHOUSE, 1750, 1815, 34, 28);
        d.critterAt(Critter.DOG, 1750, 1870, 175, 0);
        // cats, birds, puddles from the sprinkler
        d.critter(Critter.CAT, f(p, 380, 1550), 0, p.hw + 50, 0);
        d.critter(Critter.CAT, f(p, 2700, 260), 0, p.hw + 50, 0);
        d.critterAt(Critter.BIRD, 1500, 900, 0, 0);
        d.critterAt(Critter.BIRD, 2300, 1550, 0, 0);
        d.critterAt(Critter.BIRD, 700, 1400, 0, 0);
        d.relZone(Track.WATER, f(p, 1300, 1170), 0, 70, 50);
        d.relZone(Track.WATER, f(p, 2900, 640), 10, 60, 45);
        // garden furniture and plants
        d.circle(Obstacle.POOL, 1500, 720, 120);
        d.circle(Obstacle.GRILL, 2400, 1350, 18);
        d.box(Obstacle.CHAIR, 2250, 1450, 16, 14);
        d.box(Obstacle.CHAIR, 2330, 1500, 16, 14);
        d.box(Obstacle.SHED, 230, 2240, 90, 60);
        d.circle(Obstacle.BIRDBATH, 700, 1150, 18);
        d.box(Obstacle.HEDGE, 1600, 60, 600, 18);
        d.box(Obstacle.HEDGE, 3150, 1300, 18, 500);
        d.circle(Obstacle.TREE, 2500, 900, 18);
        d.circle(Obstacle.TREE, 900, 1650, 17);
        d.circle(Obstacle.TREE, 3100, 2280, 16);
        d.circle(Obstacle.TREE, 100, 120, 16);
        // gnomes and flower pots line the path
        int[] gn = {0xFF1E88E5, 0xFF43A047, 0xFF8E24AA, 0xFFE53935};
        d.rel(Obstacle.GNOME, f(p, 2000, 2055), -p.hw - 28, 9, gn[0], 0);
        d.rel(Obstacle.GNOME, f(p, 2600, 1980), -p.hw - 30, 9, gn[1], 0);
        d.rel(Obstacle.GNOME, f(p, 1950, 700), p.hw + 30, 9, gn[2], 0);
        d.rel(Obstacle.GNOME, f(p, 1050, 700), -p.hw - 30, 9, gn[3], 0);
        d.rel(Obstacle.GNOME, f(p, 450, 1300), p.hw + 28, 9, gn[1], 0);
        d.rel(Obstacle.GNOME, f(p, 600, 380), -p.hw - 30, 9, gn[0], 0);
        d.rel(Obstacle.GNOME, f(p, 2950, 700), -p.hw - 30, 9, gn[3], 0);
        d.rel(Obstacle.GNOME, f(p, 1500, 1260), -p.hw - 30, 9, gn[2], 0);
        d.circle(Obstacle.GNOME, 1300, 900, 10);
        d.circle(Obstacle.GNOME, 2450, 1700, 10);
        edge(d, p, Obstacle.POT, f(p, 1350, 2060), f(p, 2250, 2050), 260, 1, 34, 14, 0);
        d.decor(TrackDef.DECOR_PATIO, 2350, 1500, 200, 130);
        d.decor(TrackDef.DECOR_FLOWERBED, 1500, 1650, 260, 90);
        d.decor(TrackDef.DECOR_FLOWERBED, 650, 700, 120, 80);
        d.decor(TrackDef.DECOR_FLOWERBED, 2500, 650, 150, 90);
        d.decor(TrackDef.DECOR_FLOWERBED, 2700, 2250, 220, 60);
        d.decor(TrackDef.DECOR_LEAVES, 2500, 900, 150, 110);
        d.decor(TrackDef.DECOR_LEAVES, 900, 1650, 120, 100);
        d.decor(TrackDef.DECOR_FOUNTAIN, 1000, 1500, 60, 60);
        d.decor(TrackDef.DECOR_GRAVEL, 230, 2240, 140, 110);
        float[] keep = {1500, 720, 180, 180, 1500, 240, 300, 120, 2350, 1500, 240, 170, 1500, 1650, 300, 120};
        scatter(d, p, r, Obstacle.BUSH, 60, 60, 3140, 2340, 16, 16, 26, 40, keep);
        scatter(d, p, r, Obstacle.POT, 60, 60, 3140, 2340, 8, 12, 15, 40, keep);
        d.rel(Obstacle.BALL, f(p, 2900, 1700), -p.hw - 40, 17, 0xFFE53935, 0.3f);
        d.rel(Obstacle.BALL, f(p, 700, 2000), p.hw + 50, 15, 0xFF1E88E5, 0.3f);
        d.rel(Obstacle.BALL, f(p, 1050, 800), p.hw * 0.4f, 13, 0xFFFDD835, 0.25f);
        d.pickup(f(p, 2300, 2050), 0);
        d.pickup(f(p, 1500, 1260), -0.3f);
        d.pickup(f(p, 450, 380), 0.4f);
        return d;
    }

    // ------------------------------------------------------------------ 5 minigolf

    static TrackDef golf() {
        TrackDef d = new TrackDef("Minigolf", "Über die Bahnen und durch die Windmühle", TrackDef.THEME_GOLF,
                3300, 2400, 66, 0.0f,
                1300, 2040, 2200, 2030, 2750, 1900, 2950, 1500, 2950, 1000,
                2950, 600, 2700, 330, 2250, 330, 2000, 650, 1700, 950,
                1350, 700, 1100, 380, 650, 330, 380, 600, 400, 1100,
                650, 1400, 450, 1750, 700, 2000);
        Path p = path(d);
        Random r = new Random(55);
        d.offroad(0.62f, 0.8f, 1.0f);
        // windmill with its rotor in front of the entrance
        float w0 = f(p, 2950, 1290), w1 = f(p, 2950, 1080);
        d.tunnel(w0, w1, TrackDef.TUNNEL_WINDMILL);
        d.critter(Critter.WINDMILL, w0, 0, 1.5f, 0);
        // bridge over the water hazard
        d.bridge(f(p, 385, 590), f(p, 420, 1170), 46, 180);
        d.zone(Track.DEEP, 400, 880, 250, 95);
        d.zone(Track.DEEP, 700, 880, 120, 80);
        // sand bunker shortcut across the top
        d.shortcut(f(p, 2260, 330), f(p, 1090, 375), 0.8f, 0.35f, 1950, 280, 1650, 270, 1350, 290);
        d.zone(Track.SAND, 1660, 270, 220, 70);
        // jump over a bunker on the straight
        d.kicker(f(p, 1650, 2036), 0, 90, 0, 28);
        d.zone(Track.SAND, 1890, 2034, 70, 95);
        // golf balls rolling across
        d.critter(Critter.GOLFBALL, f(p, 2950, 700), 0, p.hw + 30, 150);
        d.critter(Critter.GOLFBALL, f(p, 650, 330), 0, p.hw + 30, 130);
        d.critter(Critter.GOLFBALL, f(p, 500, 1700), 0, p.hw + 30, 140);
        d.critter(Critter.GOLFBALL, f(p, 1350, 700), 0, p.hw + 30, 160);
        d.critterAt(Critter.BIRD, 1700, 1500, 0, 0);
        d.critterAt(Critter.DUCK, 650, 880, 90, 0);
        // the course: lanes with holes and flags, obstacles from minigolf
        d.decor(TrackDef.DECOR_GOLFLANE, 1500, 1350, 360, 45, 0.15f, 0);
        d.decor(TrackDef.DECOR_GOLFLANE, 2200, 1100, 260, 40, -0.5f, 0xFF2A8C40);
        d.decor(TrackDef.DECOR_GOLFLANE, 1200, 1700, 250, 40, 0.0f, 0xFF3FA555);
        d.decor(TrackDef.DECOR_GOLFLANE, 2450, 1650, 200, 40, 0.4f, 0);
        d.decor(TrackDef.DECOR_GOLFLANE, 1700, 600, 160, 36, 0.9f, 0);
        d.decor(TrackDef.DECOR_HOLE, 2600, 2230, 8, 8);
        d.decor(TrackDef.DECOR_HOLE, 3150, 900, 8, 8);
        d.decor(TrackDef.DECOR_HOLE, 900, 2230, 8, 8);
        d.decor(TrackDef.DECOR_HOLE, 150, 400, 8, 8);
        d.decor(TrackDef.DECOR_PATIO, 2050, 1500, 120, 80);
        d.decor(TrackDef.DECOR_FLOWERBED, 900, 1100, 140, 90);
        d.decor(TrackDef.DECOR_FLOWERBED, 2600, 1300, 120, 80);
        d.circle(Obstacle.FLAG, 2615, 2225, 6);
        d.circle(Obstacle.FLAG, 3165, 895, 6);
        d.circle(Obstacle.FLAG, 915, 2225, 6);
        d.circle(Obstacle.FLAG, 165, 395, 6);
        d.circle(Obstacle.LIGHTHOUSE, 2350, 1300, 26);
        d.circle(Obstacle.LIGHTHOUSE, 900, 650, 22);
        d.box(Obstacle.GOLFBLOCK, 1500, 1500, 60, 16);
        d.box(Obstacle.GOLFBLOCK, 1850, 1200, 16, 50);
        d.box(Obstacle.GOLFBLOCK, 1150, 1300, 40, 40);
        d.box(Obstacle.GOLFBLOCK, 2550, 900, 40, 16);
        d.box(Obstacle.BENCH, 2050, 1580, 40, 10);
        d.box(Obstacle.BENCH, 1650, 2250, 40, 10);
        d.box(Obstacle.BENCH, 3150, 1700, 10, 40);
        d.circle(Obstacle.PILLAR, 1300, 1550, 14);
        float[] keep = {1500, 1350, 400, 120, 2200, 1100, 300, 200, 1200, 1700, 290, 90, 2450, 1650, 240, 140,
                1700, 600, 200, 200, 400, 880, 420, 140, 1660, 270, 280, 110, 2050, 1500, 160, 120};
        scatter(d, p, r, Obstacle.BUSH, 60, 60, 3240, 2340, 18, 18, 26, 40, keep);
        scatter(d, p, r, Obstacle.TREE, 60, 60, 3240, 2340, 9, 13, 16, 60, keep);
        d.rel(Obstacle.GOLFBALL, f(p, 2200, 2030), p.hw + 30, 9, 0.15f);
        d.rel(Obstacle.GOLFBALL, f(p, 1700, 950), -p.hw * 0.5f, 9, 0.15f);
        d.pickup(f(p, 2200, 2030), -0.3f);
        d.pickup(f(p, 2950, 800), 0);
        d.pickup(f(p, 650, 330), 0.3f);
        return d;
    }

    // ------------------------------------------------------------------ 6 haunted cemetery

    static TrackDef haunted() {
        TrackDef d = new TrackDef("Geisterfriedhof", "Gruft, Sense und Geister bei Nacht", TrackDef.THEME_HAUNT,
                3300, 2500, 70, 0.0f,
                1300, 2130, 2150, 2080, 2700, 1950, 2950, 1600, 2900, 1200,
                2950, 800, 2800, 420, 2350, 300, 1950, 500, 1700, 900,
                1350, 1000, 1150, 700, 1050, 380, 650, 330, 380, 650,
                450, 1100, 350, 1500, 450, 1900, 800, 2110);
        Path p = path(d);
        Random r = new Random(66);
        d.offroad(0.62f, 0.82f, 0.95f);
        // crypt tunnel
        d.tunnel(f(p, 2720, 390), f(p, 2420, 300), TrackDef.TUNNEL_CRYPT);
        // swinging scythes
        d.critter(Critter.SCYTHE, f(p, 2930, 1010), 0, 74, 2.5f);
        d.critter(Critter.SCYTHE, f(p, 650, 330), 0, 70, 2.8f);
        // opening graves, grabbing hands, ghosts
        d.critter(Critter.PIT, f(p, 2150, 2080), 24, 30, 0);
        d.critter(Critter.PIT, f(p, 450, 1150), -24, 30, 0);
        d.critter(Critter.PIT, f(p, 1350, 1000), 20, 28, 0);
        d.critter(Critter.HAND, f(p, 1700, 900), 22, 0, 0);
        d.critter(Critter.HAND, f(p, 1500, 1000), -26, 0, 0);
        d.critter(Critter.HAND, f(p, 380, 700), 10, 0, 0);
        d.critter(Critter.HAND, f(p, 2900, 1300), -20, 0, 0);
        d.critter(Critter.GHOST, f(p, 2950, 1620), 0, 170, 0.5f);
        d.critter(Critter.GHOST, f(p, 1050, 420), 0, 160, 0.6f);
        d.critter(Critter.GHOST, f(p, 1800, 2110), 0, 150, 0.45f);
        d.critterAt(Critter.BAT, 1600, 1500, 260, 0);
        d.critterAt(Critter.BAT, 2300, 900, 200, 0);
        d.critterAt(Critter.BAT, 800, 1200, 180, 0);
        // slime shortcut through the middle and slime puddles
        d.shortcut(f(p, 1960, 490), f(p, 1040, 400), 0.8f, 0.45f, 1700, 420, 1450, 420, 1220, 400);
        d.zone(Track.ICE, 1460, 420, 210, 70);
        d.relZone(Track.ICE, f(p, 2900, 1200), 0, 100, 60);
        d.relZone(Track.ICE, f(p, 380, 1000), 0, 90, 55);
        d.zone(Track.DEEP, 1650, 1550, 220, 140);
        // graves, monuments and dead trees
        int[] rowsY = {1250, 1400, 1700, 1850};
        for (int k = 0; k < rowsY.length; k++) {
            for (float x = 950; x < 2450; x += 120) {
                float jx = x + r.nextFloat() * 30, jy = rowsY[k] + r.nextFloat() * 20;
                if (M.len((jx - 1650) / 280f, (jy - 1550) / 200f) < 1) continue;
                if (roadGap(p, jx, jy) < 60) continue;
                if (r.nextFloat() < 0.15f) d.circle(Obstacle.CROSS, jx, jy, 10);
                else d.box(Obstacle.GRAVE, jx, jy, 15, 6);
                d.decor(TrackDef.DECOR_GRAVEMOUND, jx, jy + 32, 18, 26);
            }
        }
        d.circle(Obstacle.OBELISK, 2550, 1000, 18);
        d.circle(Obstacle.OBELISK, 800, 900, 16);
        d.box(Obstacle.TOMB, 2300, 1100, 50, 30);
        d.box(Obstacle.TOMB, 2150, 650, 40, 26);
        d.circle(Obstacle.DEADTREE, 2600, 1500, 18);
        d.circle(Obstacle.DEADTREE, 1100, 1000, 16);
        d.circle(Obstacle.DEADTREE, 150, 1300, 16);
        d.circle(Obstacle.DEADTREE, 3150, 2300, 17);
        d.circle(Obstacle.DEADTREE, 2000, 150, 16);
        d.circle(Obstacle.DEADTREE, 3150, 300, 15);
        d.box(Obstacle.IRONFENCE, 1650, 1130, 300, 3);
        d.box(Obstacle.IRONFENCE, 1650, 1990, 300, 3);
        // lanterns light the way
        float[][] lamps = {{1700, 2130}, {2700, 1950}, {2950, 1450}, {2950, 800}, {2350, 300}, {1700, 900}, {1150, 700},
                {650, 330}, {450, 1100}, {450, 1900}};
        for (int i = 0; i < lamps.length; i++) {
            float fr = f(p, lamps[i][0], lamps[i][1]);
            d.rel(Obstacle.LANTERN, fr, (i % 2 == 0 ? 1 : -1) * (p.hw + 30), 7, 0);
        }
        // pumpkins to bump into
        d.rel(Obstacle.PUMPKIN, f(p, 2400, 2050), p.hw * 0.55f, 13, 0.5f);
        d.rel(Obstacle.PUMPKIN, f(p, 2950, 900), -p.hw * 0.5f, 12, 0.5f);
        d.rel(Obstacle.PUMPKIN, f(p, 1150, 650), p.hw * 0.5f, 13, 0.5f);
        d.rel(Obstacle.PUMPKIN, f(p, 400, 1700), -p.hw - 30, 14, 0.5f);
        d.rel(Obstacle.PUMPKIN, f(p, 2000, 2090), -p.hw - 30, 14, 0.5f);
        d.decor(TrackDef.DECOR_LEAVES, 2500, 1700, 160, 120);
        d.decor(TrackDef.DECOR_LEAVES, 800, 700, 150, 110);
        d.decor(TrackDef.DECOR_STONES, 2200, 1600, 80, 60);
        d.decor(TrackDef.DECOR_PATCH, 1650, 1550, 320, 230, 0, 0x55203010);
        float[] keep = {1650, 1550, 400, 560, 1460, 420, 260, 110};
        scatter(d, p, r, Obstacle.DEADTREE, 60, 60, 3240, 2440, 6, 13, 16, 80, keep);
        scatter(d, p, r, Obstacle.ROCK, 60, 60, 3240, 2440, 10, 12, 20, 40, keep);
        scatter(d, p, r, Obstacle.BUSH, 60, 60, 3240, 2440, 10, 16, 24, 40, keep);
        d.pickup(f(p, 2150, 2080), -0.5f);
        d.pickup(f(p, 2350, 300), 0);
        d.pickup(f(p, 380, 650), 0.4f);
        return d;
    }
}
