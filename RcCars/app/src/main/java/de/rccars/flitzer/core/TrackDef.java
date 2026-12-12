package de.rccars.flitzer.core;

import java.util.ArrayList;

/**
 * Static description of a race track: centerline, theme, shortcuts, bridges, ramps, tunnels,
 * surface zones, obstacles, moving hazards and decoration. Positions along the track are given as
 * fractions of the lap measured from the start line, lateral offsets in world units (positive = right).
 */
public final class TrackDef {
    public static final int THEME_POND = 0;
    public static final int THEME_SITE = 1;
    public static final int THEME_FARM = 2;
    public static final int THEME_YARD = 3;
    public static final int THEME_GOLF = 4;
    public static final int THEME_HAUNT = 5;
    public static final int THEME_CIRCUIT = 6;
    public static final int THEME_ARENA = 7;
    /** Number of themes. */
    public static final int THEMES = 8;

    public final String name;
    public final String subtitle;
    public final int theme;
    public final float worldW, worldH;
    public final float halfWidth;
    public final float[] ctrl;
    public final float startFrac;

    /** Off-road behaviour: top speed multiplier, grip multiplier, extra drag. */
    public float offroadSpeed = 0.62f, offroadGrip = 0.85f, offroadDrag = 0.9f;
    public float roadGrip = 1f;
    /** Free strip between the road edge and the face of the walls that line every road. */
    public float wallMargin = 8f;
    /** Wall style of the shortcuts (-1: theme default). */
    public int branchWall = -1;
    /** Difficulty 1 (easy) .. 6 (hardest), shown in the menu. */
    public int level = 1;
    /** Pace of the computer drivers on this track (multiplies their skill). */
    public float aiPace = 1f;
    /** 0..1: how forgiving the walls are (less bounce and scrubbing when sliding along them). */
    public float wallSoft = 0f;
    /** Built with the track editor. */
    public boolean custom;
    /** Custom tracks: who made it, and whether that was somebody else (saved from a multiplayer game). */
    public String author = "";
    public boolean foreign;

    /** Name of a difficulty level for the menu. */
    public static String levelName(int level) {
        switch (level) {
            case 1:
            case 2:
                return "Leicht";
            case 3:
            case 4:
                return "Mittel";
            case 5:
            case 6:
                return "Schwer";
            default:
                return "Profi";
        }
    }

    public static int levelColor(int level) {
        switch (level) {
            case 1:
            case 2:
                return 0xFF2E7D32;
            case 3:
            case 4:
                return 0xFFEF6C00;
            case 5:
            case 6:
                return 0xFFD32F2F;
            default:
                return 0xFF6A1B9A;
        }
    }

    public TrackDef difficulty(int level, float aiPace, float wallSoft) {
        this.level = level;
        this.aiPace = aiPace;
        this.wallSoft = wallSoft;
        return this;
    }

    public TrackDef(String name, String subtitle, int theme, float worldW, float worldH, float halfWidth,
                    float startFrac, float... ctrl) {
        this.name = name;
        this.subtitle = subtitle;
        this.theme = theme;
        this.worldW = worldW;
        this.worldH = worldH;
        this.halfWidth = halfWidth;
        this.startFrac = startFrac;
        this.ctrl = ctrl;
    }

    // ------------------------------------------------------------------ obstacles

    public final ArrayList<Obstacle> obstacles = new ArrayList<Obstacle>();

    public TrackDef obstacle(Obstacle o) {
        obstacles.add(o);
        return this;
    }

    public TrackDef circle(int kind, float x, float y, float r) {
        return obstacle(Obstacle.circle(kind, x, y, r, 0));
    }

    public TrackDef circle(int kind, float x, float y, float r, int color) {
        return obstacle(Obstacle.circle(kind, x, y, r, color));
    }

    public TrackDef box(int kind, float x, float y, float hw, float hh) {
        return obstacle(Obstacle.box(kind, x, y, hw, hh, 0));
    }

    public TrackDef box(int kind, float x, float y, float hw, float hh, int color) {
        return obstacle(Obstacle.box(kind, x, y, hw, hh, color));
    }

    public TrackDef push(int kind, float x, float y, float r, float mass) {
        return obstacle(Obstacle.pushable(kind, x, y, r, 0, mass));
    }

    /** Obstacle positioned relative to the centerline. */
    public static final class RelObstacle {
        public final int kind, color;
        public final float frac, lateral, size, mass;

        RelObstacle(int kind, float frac, float lateral, float size, int color, float mass) {
            this.kind = kind;
            this.frac = frac;
            this.lateral = lateral;
            this.size = size;
            this.color = color;
            this.mass = mass;
        }
    }

    public final ArrayList<RelObstacle> relObstacles = new ArrayList<RelObstacle>();

    public TrackDef rel(int kind, float frac, float lateral, float size, float mass) {
        relObstacles.add(new RelObstacle(kind, frac, lateral, size, 0, mass));
        return this;
    }

    public TrackDef rel(int kind, float frac, float lateral, float size, int color, float mass) {
        relObstacles.add(new RelObstacle(kind, frac, lateral, size, color, mass));
        return this;
    }

    // ------------------------------------------------------------------ surface zones

    /** Elliptical surface zone (rotated by angle). */
    public static final class Zone {
        public final int type;
        public final float cx, cy, rx, ry, angle;

        public Zone(int type, float cx, float cy, float rx, float ry, float angle) {
            this.type = type;
            this.cx = cx;
            this.cy = cy;
            this.rx = rx;
            this.ry = ry;
            this.angle = angle;
        }

        /** 1 at the center, 0 at the rim, negative outside. */
        public float value(float x, float y) {
            float dx = x - cx, dy = y - cy;
            float c = M.cos(angle), s = M.sin(angle);
            float u = (dx * c + dy * s) / rx, v = (-dx * s + dy * c) / ry;
            return 1f - M.sqrt(u * u + v * v);
        }

        /** Approximate signed distance to the rim in world units (positive inside). */
        public float dist(float x, float y) {
            float dx = x - cx, dy = y - cy;
            float c = M.cos(angle), s = M.sin(angle);
            float u = (dx * c + dy * s) / rx, v = (-dx * s + dy * c) / ry;
            float q = M.sqrt(u * u + v * v);
            if (q < 1e-4f) return Math.min(rx, ry);
            float cu = u / q, cv = v / q;
            float g = M.sqrt(cu * cu / (rx * rx) + cv * cv / (ry * ry));
            return (1f - q) / g;
        }
    }

    public final ArrayList<Zone> zones = new ArrayList<Zone>();

    public TrackDef zone(int type, float cx, float cy, float rx, float ry) {
        zones.add(new Zone(type, cx, cy, rx, ry, 0));
        return this;
    }

    public TrackDef zone(int type, float cx, float cy, float rx, float ry, float angle) {
        zones.add(new Zone(type, cx, cy, rx, ry, angle));
        return this;
    }

    /** Zones on the track, aligned with its direction: type, frac, lateral, radius along, radius across. */
    public final ArrayList<float[]> relZones = new ArrayList<float[]>();

    public TrackDef relZone(int type, float frac, float lateral, float along, float across) {
        relZones.add(new float[]{type, frac, lateral, along, across});
        return this;
    }

    // ------------------------------------------------------------------ track features

    /** Road width along the lap: (fraction, factor of the half width) keys; empty = the same everywhere. */
    public final ArrayList<float[]> widths = new ArrayList<float[]>();

    /** The road has factor times the normal width at fraction frac (smoothly joined to the next keys). */
    public TrackDef width(float frac, float factor) {
        widths.add(new float[]{((frac % 1f) + 1f) % 1f, factor});
        return this;
    }

    public final ArrayList<float[]> pickups = new ArrayList<float[]>();

    public TrackDef pickup(float frac, float lateral) {
        pickups.add(new float[]{frac, lateral});
        return this;
    }

    /** A shortcut leaving the main track at fromFrac and joining it again at toFrac. */
    public static final class BranchDef {
        public final float fromFrac, toFrac, width, aiChance;
        public final float[] pts;

        BranchDef(float fromFrac, float toFrac, float width, float aiChance, float[] pts) {
            this.fromFrac = fromFrac;
            this.toFrac = toFrac;
            this.width = width;
            this.aiChance = aiChance;
            this.pts = pts;
        }
    }

    public final ArrayList<BranchDef> branches = new ArrayList<BranchDef>();
    /**
     * Hidden shortcuts: painted as a worn trail through the surroundings instead of a road and left
     * off the map, so only those who look closely find them.
     */
    public boolean hiddenShortcuts;

    /** @param width half width as a fraction of the main road's; pts are the waypoints in between */
    public TrackDef shortcut(float fromFrac, float toFrac, float width, float aiChance, float... pts) {
        branches.add(new BranchDef(fromFrac, toFrac, width, aiChance, pts));
        return this;
    }

    /** Raised section of the main track: from, to (fractions), deck height, ramp length. */
    public final ArrayList<float[]> bridges = new ArrayList<float[]>();

    public TrackDef bridge(float from, float to, float height, float ramp) {
        bridges.add(new float[]{from, to, height, ramp});
        return this;
    }

    /**
     * Jumps over another part of the track: from, lip, landing top and end of the ramps (fractions of the
     * lap), height of the lip and of the landing top. Between lip and landing there is no deck.
     */
    public final ArrayList<float[]> jumps = new ArrayList<float[]>();

    public TrackDef jump(float from, float lip, float land, float to, float lipZ, float landZ) {
        jumps.add(new float[]{from, lip, land, to, lipZ, landZ});
        return this;
    }

    public static final int RAMP_KICKER = 0;
    public static final int RAMP_HUMP = 1;

    /** Ramps: type, frac, lateral, length, half width (0 = road), height. */
    public final ArrayList<float[]> ramps = new ArrayList<float[]>();

    public TrackDef kicker(float frac, float lateral, float length, float halfWidth, float height) {
        ramps.add(new float[]{RAMP_KICKER, frac, lateral, length, halfWidth, height});
        return this;
    }

    public TrackDef hump(float frac, float lateral, float length, float halfWidth, float height) {
        ramps.add(new float[]{RAMP_HUMP, frac, lateral, length, halfWidth, height});
        return this;
    }

    public static final int TUNNEL_PIPE = 0;
    public static final int TUNNEL_TABLE = 1;
    public static final int TUNNEL_CRYPT = 2;
    public static final int TUNNEL_WINDMILL = 3;
    public static final int TUNNEL_BARN = 4;
    public static final int TUNNEL_TUBE = 5;

    /** Covered sections: from, to, style. */
    public final ArrayList<float[]> tunnels = new ArrayList<float[]>();

    public TrackDef tunnel(float from, float to, int style) {
        tunnels.add(new float[]{from, to, style});
        return this;
    }

    // ------------------------------------------------------------------ moving hazards

    public static final class CritterDef {
        public final int type;
        public final float frac, lateral, x, y, a, b;

        CritterDef(int type, float frac, float lateral, float x, float y, float a, float b) {
            this.type = type;
            this.frac = frac;
            this.lateral = lateral;
            this.x = x;
            this.y = y;
            this.a = a;
            this.b = b;
        }
    }

    public final ArrayList<CritterDef> critters = new ArrayList<CritterDef>();

    /** Hazard anchored to the track: type, frac, lateral, two type specific parameters. */
    public TrackDef critter(int type, float frac, float lateral, float a, float b) {
        critters.add(new CritterDef(type, frac, lateral, 0, 0, a, b));
        return this;
    }

    /** Hazard at an absolute position. */
    public TrackDef critterAt(int type, float x, float y, float a, float b) {
        critters.add(new CritterDef(type, -1, 0, x, y, a, b));
        return this;
    }

    // ------------------------------------------------------------------ decoration

    public static final int DECOR_FLOWERBED = 0;
    public static final int DECOR_LILY = 1;
    public static final int DECOR_PATCH = 2;
    public static final int DECOR_PLANKS = 3;
    public static final int DECOR_HOLE = 4;
    public static final int DECOR_PATIO = 5;
    public static final int DECOR_FIELD = 6;
    public static final int DECOR_LEAVES = 7;
    public static final int DECOR_GRAVEMOUND = 8;
    public static final int DECOR_STONES = 9;
    public static final int DECOR_SANDBOX = 10;
    public static final int DECOR_TARMAC = 11;
    public static final int DECOR_MUDTRACKS = 12;
    public static final int DECOR_GOLFLANE = 13;
    public static final int DECOR_HOSE = 14;
    public static final int DECOR_GRAVEL = 15;
    public static final int DECOR_FOUNTAIN = 16;
    public static final int DECOR_JETTY = 17;
    public static final int DECOR_CROPS = 18;

    /** A purely visual ground decoration (baked into the ground images). */
    public static final class Decor {
        public final int type, color;
        public final float x, y, w, h, angle;

        Decor(int type, float x, float y, float w, float h, float angle, int color) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.angle = angle;
            this.color = color;
        }
    }

    public final ArrayList<Decor> decor = new ArrayList<Decor>();

    public TrackDef decor(int type, float x, float y, float w, float h) {
        decor.add(new Decor(type, x, y, w, h, 0, 0));
        return this;
    }

    public TrackDef decor(int type, float x, float y, float w, float h, float angle, int color) {
        decor.add(new Decor(type, x, y, w, h, angle, color));
        return this;
    }

    // ------------------------------------------------------------------ walls

    /** Wall style overrides along the main loop: from, to, side (-1 left, 1 right, 0 both), style. */
    public final ArrayList<float[]> borderStyles = new ArrayList<float[]>();

    public TrackDef border(float from, float to, int side, int style) {
        borderStyles.add(new float[]{from, to, side, style});
        return this;
    }

    /** Open areas (ellipses) that widen the drivable corridor: no walls inside. */
    public final ArrayList<Zone> openAreas = new ArrayList<Zone>();

    public TrackDef open(float cx, float cy, float rx, float ry, float angle) {
        openAreas.add(new Zone(0, cx, cy, rx, ry, angle));
        return this;
    }

    public TrackDef offroad(float speed, float grip, float drag) {
        offroadSpeed = speed;
        offroadGrip = grip;
        offroadDrag = drag;
        return this;
    }
}
