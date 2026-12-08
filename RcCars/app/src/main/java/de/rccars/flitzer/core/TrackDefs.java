package de.rccars.flitzer.core;

/** The built-in tracks. */
public final class TrackDefs {
    private TrackDefs() {
    }

    public static TrackDef[] all() {
        return new TrackDef[]{kidsRoom(), garden(), garage(), kitchen()};
    }

    static TrackDef kidsRoom() {
        TrackDef d = new TrackDef("Kinderzimmer", "Teppich-Rallye zwischen Bauklötzen",
                TrackDef.THEME_KIDS_ROOM, 3200, 2200, 85, 0.06f,
                560, 400, 1400, 360, 2300, 380, 2780, 520, 2900, 860, 2650, 1100, 2150, 1120,
                1900, 1230, 1830, 1420, 2000, 1580, 2450, 1565, 2760, 1565, 2908, 1627, 2970, 1775, 2908, 1923, 2760, 1985, 2250, 1990,
                1300, 1940, 800, 1800, 620, 1500, 780, 1210, 640, 930, 430, 640);
        d.offroad(0.62f, 0.85f, 0.9f);
        d.decor(TrackDef.DECOR_RUG_ROUND, 1500, 1000, 520, 380, 0xFFE57373);
        d.decor(TrackDef.DECOR_PUZZLE, 2350, 700, 300, 160, 0);
        d.decor(TrackDef.DECOR_RUG_RECT, 1250, 1650, 300, 120, 0xFF7E57C2);
        // toy blocks and books
        d.obstacle(Obstacle.box(Obstacle.BLOCK, 1400, 900, 36, 36, 0xFFE53935));
        d.obstacle(Obstacle.box(Obstacle.BLOCK, 1480, 960, 30, 30, 0xFF1E88E5));
        d.obstacle(Obstacle.box(Obstacle.BLOCK, 1560, 880, 32, 32, 0xFF43A047));
        d.obstacle(Obstacle.box(Obstacle.BOOKS, 1180, 1250, 70, 50, 0xFFC62828));
        d.obstacle(Obstacle.box(Obstacle.BLOCK, 2350, 1360, 34, 34, 0xFFFDD835));
        d.obstacle(Obstacle.box(Obstacle.BLOCK, 300, 1900, 40, 40, 0xFF8E24AA));
        d.obstacle(Obstacle.box(Obstacle.BOOKS, 2950, 250, 90, 60, 0xFF1565C0));
        d.obstacle(Obstacle.pushable(Obstacle.BALL, 1700, 1080, 34, 0xFFE53935, 0.5f));
        d.obstacle(Obstacle.pushable(Obstacle.BALL, 600, 1150, 26, 0xFF1E88E5, 0.35f));
        d.rel(Obstacle.BALL, 0.40f, -40, 20, 0xFF43A047, 0.3f);
        d.rel(Obstacle.BALL, 0.70f, 45, 18, 0xFFFDD835, 0.3f);
        d.pickup(0.12f, 0.0f);
        d.pickup(0.55f, -0.4f);
        d.pickup(0.80f, 0.4f);
        return d;
    }

    static TrackDef garden() {
        TrackDef d = new TrackDef("Garten", "Feldweg, Teich und Gartenzwerge",
                TrackDef.THEME_GARDEN, 3400, 2400, 90, 0.04f,
                600, 500, 1500, 380, 2400, 450, 2950, 700, 3050, 1150, 2900, 1550, 2500, 1600,
                2150, 1700, 1800, 2000, 1000, 1980, 550, 1750, 450, 1300, 560, 1020,
                470, 760);
        d.offroad(0.58f, 0.8f, 1.1f);
        d.zone(Track.WATER, 1500, 1250, 330, 210);
        d.decor(TrackDef.DECOR_FLOWERS, 1200, 800, 120, 70, 0);
        d.decor(TrackDef.DECOR_FLOWERS, 2600, 1000, 100, 80, 0);
        d.decor(TrackDef.DECOR_FLOWERS, 900, 2250, 140, 60, 0);
        d.decor(TrackDef.DECOR_FLOWERS, 3200, 2100, 100, 120, 0);
        d.obstacle(Obstacle.circle(Obstacle.TREE, 2000, 950, 95, 0));
        d.obstacle(Obstacle.circle(Obstacle.TREE, 250, 2150, 110, 0));
        d.obstacle(Obstacle.circle(Obstacle.TREE, 3200, 250, 100, 0));
        d.obstacle(Obstacle.circle(Obstacle.TREE, 2700, 2200, 90, 0));
        d.obstacle(Obstacle.circle(Obstacle.POT, 1000, 1350, 34, 0xFFE91E63));
        d.obstacle(Obstacle.circle(Obstacle.POT, 2550, 1330, 30, 0xFFFFEB3B));
        d.obstacle(Obstacle.circle(Obstacle.GNOME, 1150, 1200, 22, 0));
        d.obstacle(Obstacle.circle(Obstacle.ROCK, 1850, 1600, 30, 0));
        d.obstacle(Obstacle.circle(Obstacle.ROCK, 800, 1500, 26, 0));
        d.relZone(Track.WATER, 0.27f, 30, 62, 42);
        d.relZone(Track.WATER, 0.63f, -28, 58, 40);
        d.pickup(0.10f, 0.0f);
        d.pickup(0.45f, 0.3f);
        d.pickup(0.75f, -0.3f);
        return d;
    }

    static TrackDef garage() {
        TrackDef d = new TrackDef("Garage", "Achterbahn mit Ölflecken",
                TrackDef.THEME_GARAGE, 3200, 2200, 85, 0.30f,
                1250, 1450, 1600, 1100, 1950, 750, 2400, 450, 2850, 550, 2950, 1000, 2850, 1500,
                2400, 1750, 1950, 1450, 1600, 1100, 1250, 750, 800, 450, 350, 550, 250, 1100,
                350, 1650, 800, 1750);
        d.offroad(0.66f, 0.85f, 0.8f);
        d.obstacle(Obstacle.box(Obstacle.SHELF, 1600, 200, 380, 90, 0xFF8D6E63));
        d.obstacle(Obstacle.box(Obstacle.CRATE, 2950, 1950, 70, 70, 0));
        d.obstacle(Obstacle.circle(Obstacle.TIRES, 1600, 1950, 40, 0));
        d.obstacle(Obstacle.circle(Obstacle.TIRES, 1680, 1990, 36, 0));
        d.obstacle(Obstacle.circle(Obstacle.CAN, 2650, 1100, 28, 0xFFC62828));
        d.obstacle(Obstacle.circle(Obstacle.CAN, 600, 1100, 26, 0xFF1565C0));
        d.decor(TrackDef.DECOR_STAIN, 900, 1150, 90, 50, 0xFF222222);
        d.decor(TrackDef.DECOR_STAIN, 2300, 1100, 70, 40, 0xFF222222);
        d.relZone(Track.OIL, 0.17f, 25, 55, 40);
        d.relZone(Track.OIL, 0.58f, -30, 60, 38);
        d.relZone(Track.OIL, 0.88f, 20, 50, 42);
        for (int i = 0; i < 3; i++) {
            d.rel(Obstacle.CONE, 0.36f + i * 0.012f, -62, 11, 0, 0.12f);
            d.rel(Obstacle.CONE, 0.66f + i * 0.012f, 62, 11, 0, 0.12f);
        }
        d.rel(Obstacle.CONE, 0.10f, 66, 11, 0, 0.12f);
        d.rel(Obstacle.CONE, 0.45f, -66, 11, 0, 0.12f);
        d.pickup(0.05f, 0.0f);
        d.pickup(0.50f, 0.0f);
        d.pickup(0.72f, 0.35f);
        return d;
    }

    static TrackDef kitchen() {
        TrackDef d = new TrackDef("Küche", "Glatte Fliesen, Tisch- und Stuhlbeine",
                TrackDef.THEME_KITCHEN, 3000, 2200, 80, 0.04f,
                500, 400, 1300, 330, 2000, 420, 2400, 370, 2700, 450, 2830, 700, 2650, 1000, 2680, 1350,
                2700, 1650, 2350, 1880, 1800, 1800, 1500, 1500, 1200, 1200, 850, 1350, 700, 1800,
                380, 1820, 250, 1350, 380, 850);
        d.offroad(0.72f, 0.8f, 0.7f);
        d.roadGrip = 0.82f;
        int wood = 0xFF8D6E63;
        d.obstacle(Obstacle.circle(Obstacle.LEG, 1150, 660, 26, wood));
        d.obstacle(Obstacle.circle(Obstacle.LEG, 1950, 660, 26, wood));
        d.obstacle(Obstacle.circle(Obstacle.LEG, 1150, 1000, 26, wood));
        d.obstacle(Obstacle.circle(Obstacle.LEG, 1950, 1000, 26, wood));
        d.decor(TrackDef.DECOR_MAT, 1550, 830, 520, 270, 0x22000000);
        // chairs: the road runs between their legs
        int chair = 0xFFA1887F;
        for (float f : new float[]{0.555f, 0.865f}) {
            d.rel(Obstacle.LEG, f, -112, 15, chair, 0);
            d.rel(Obstacle.LEG, f, 112, 15, chair, 0);
            d.rel(Obstacle.LEG, f + 0.028f, -112, 15, chair, 0);
            d.rel(Obstacle.LEG, f + 0.028f, 112, 15, chair, 0);
        }
        d.rel(Obstacle.FRUIT, 0.30f, 10, 17, 0xFFFF9800, 0.25f);
        d.rel(Obstacle.FRUIT, 0.68f, -35, 16, 0xFFD32F2F, 0.25f);
        d.rel(Obstacle.FRUIT, 0.94f, 40, 16, 0xFF7CB342, 0.25f);
        d.relZone(Track.OIL, 0.20f, -20, 50, 34);
        d.relZone(Track.OIL, 0.75f, 25, 46, 36);
        d.pickup(0.10f, 0.0f);
        d.pickup(0.48f, 0.0f);
        d.pickup(0.78f, 0.0f);
        return d;
    }
}
