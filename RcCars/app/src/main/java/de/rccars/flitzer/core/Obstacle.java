package de.rccars.flitzer.core;

/**
 * A solid object standing on the ground: either a circle or an axis aligned box with a height.
 * Light ones can be pushed around; cars flying higher than an object pass over it.
 */
public final class Obstacle {
    // generic
    public static final int ROCK = 0;
    public static final int BUSH = 1;
    public static final int TREE = 2;
    public static final int STUMP = 3;
    public static final int LOG = 4;
    public static final int FENCE = 5;
    public static final int HAY = 6;        // rectangular straw bale (box)
    public static final int HAYROLL = 7;    // round bale standing upright
    public static final int BARREL = 8;     // oil drum (pushable)
    public static final int CONE = 9;       // traffic cone (pushable)
    public static final int BALL = 10;      // ball (pushable)
    public static final int CRATE = 11;
    // pond
    public static final int REEDS = 12;
    public static final int WILLOW = 13;
    // construction
    public static final int BARRICADE = 14;
    public static final int BRICKS = 15;
    public static final int EXCAVATOR = 16;
    public static final int MIXER = 17;
    public static final int CONTAINER = 18;
    public static final int CRANE = 19;
    public static final int SIGN = 20;
    public static final int PIPES = 21;     // stack of small pipes
    // farm
    public static final int TRACTOR = 22;
    public static final int TROUGH = 23;
    public static final int BARN = 24;
    public static final int SCARECROW = 25;
    public static final int MILKCAN = 26;   // pushable
    public static final int WELL = 27;
    // backyard
    public static final int GNOME = 28;
    public static final int DOGHOUSE = 29;
    public static final int POT = 30;
    public static final int BIRDBATH = 31;
    public static final int SHED = 32;
    public static final int HEDGE = 33;
    public static final int GRILL = 34;
    public static final int POOL = 35;
    public static final int CHAIR = 36;
    public static final int TABLE_LEG = 37;
    // minigolf
    public static final int FLAG = 38;
    public static final int GOLFBLOCK = 39;
    public static final int BENCH = 40;
    public static final int LIGHTHOUSE = 41;
    public static final int GOLFBALL = 42;  // pushable
    // haunted
    public static final int GRAVE = 43;
    public static final int CROSS = 44;
    public static final int OBELISK = 45;
    public static final int TOMB = 46;
    public static final int DEADTREE = 47;
    public static final int IRONFENCE = 48;
    public static final int PUMPKIN = 49;   // pushable
    public static final int LANTERN = 50;
    public static final int PILLAR = 51;    // bridge / structure support
    // race circuit and arena
    public static final int TIRESTACK = 52;
    public static final int FLOODLIGHT = 53;
    public static final int GRANDSTAND = 54; // box
    public static final int BILLBOARD = 55;  // box
    // minigolf pond
    public static final int MERMAID = 56;
    public static final int KINDS = 57;

    public final int kind;
    public final boolean box;
    public float x, y;
    public final float r;        // circle radius / bounding radius
    public final float hw, hh;   // box half extents
    public final float height;
    public final int color;
    public final float mass;     // 0 = immovable
    public float vx, vy;
    public float angle;          // visual rotation (rolling, pushed)
    public float tilt;           // knocked over amount (cones)
    public final int variant;

    private Obstacle(int kind, boolean box, float x, float y, float r, float hw, float hh, float height, int color,
                     float mass, int variant) {
        this.kind = kind;
        this.box = box;
        this.x = x;
        this.y = y;
        this.r = r;
        this.hw = hw;
        this.hh = hh;
        this.height = height;
        this.color = color;
        this.mass = mass;
        this.variant = variant;
    }

    private static int variantOf(float x, float y) {
        return (int) (Noise.hash(Math.round(x), Math.round(y)) * 3);
    }

    public static Obstacle circle(int kind, float x, float y, float r, int color) {
        return new Obstacle(kind, false, x, y, r, r, r, defaultHeight(kind, r), color, 0, variantOf(x, y));
    }

    public static Obstacle pushable(int kind, float x, float y, float r, int color, float mass) {
        return new Obstacle(kind, false, x, y, r, r, r, defaultHeight(kind, r), color, mass, variantOf(x, y));
    }

    public static Obstacle box(int kind, float x, float y, float hw, float hh, int color) {
        return new Obstacle(kind, true, x, y, Math.max(hw, hh), hw, hh, defaultHeight(kind, Math.min(hw, hh)), color, 0,
                variantOf(x, y));
    }

    public static Obstacle boxH(int kind, float x, float y, float hw, float hh, float height, int color) {
        return new Obstacle(kind, true, x, y, Math.max(hw, hh), hw, hh, height, color, 0, variantOf(x, y));
    }

    public static float defaultHeight(int kind, float size) {
        switch (kind) {
            case ROCK: return size * 0.85f;
            case BUSH: return size * 1.2f;
            case TREE: return 175f;
            case WILLOW: return 165f;
            case DEADTREE: return 150f;
            case STUMP: return 16f;
            case LOG: return 16f;
            case FENCE: return 34f;
            case HAY: return 30f;
            case HAYROLL: return 44f;
            case BARREL: return 36f;
            case CONE: return 26f;
            case BALL: return size * 2f;
            case GOLFBALL: return size * 2f;
            case CRATE: return size * 1.4f;
            case REEDS: return 64f;
            case BARRICADE: return 28f;
            case BRICKS: return 28f;
            case EXCAVATOR: return 95f;
            case MIXER: return 62f;
            case CONTAINER: return 80f;
            case CRANE: return 360f;
            case SIGN: return 56f;
            case PIPES: return 34f;
            case TRACTOR: return 80f;
            case TROUGH: return 22f;
            case BARN: return 170f;
            case SCARECROW: return 96f;
            case MILKCAN: return 28f;
            case WELL: return 58f;
            case GNOME: return 44f;
            case DOGHOUSE: return 60f;
            case POT: return 30f;
            case BIRDBATH: return 46f;
            case SHED: return 150f;
            case HEDGE: return 52f;
            case GRILL: return 52f;
            case POOL: return 20f;
            case CHAIR: return 46f;
            case TABLE_LEG: return 70f;
            case FLAG: return 80f;
            case GOLFBLOCK: return 18f;
            case BENCH: return 26f;
            case LIGHTHOUSE: return 130f;
            case GRAVE: return 38f;
            case CROSS: return 46f;
            case OBELISK: return 80f;
            case TOMB: return 22f;
            case IRONFENCE: return 40f;
            case PUMPKIN: return size * 1.5f;
            case LANTERN: return 64f;
            case PILLAR: return 40f;
            case TIRESTACK: return 30f;
            case FLOODLIGHT: return 210f;
            case GRANDSTAND: return 96f;
            case BILLBOARD: return 54f;
            case MERMAID: return 66f;
            default: return 30f;
        }
    }

    public boolean dynamic() {
        return mass > 0;
    }

    /** Low objects are baked into the ground images instead of being depth sorted every frame. */
    public boolean flat() {
        return mass <= 0 && (height <= 18f || kind == LOG || kind == TOMB || kind == POOL || kind == STUMP);
    }

    public Obstacle copy() {
        Obstacle o = new Obstacle(kind, box, x, y, r, hw, hh, height, color, mass, variant);
        o.angle = angle;
        return o;
    }

    /** Bounding radius used for broad checks. */
    public float extent() {
        return box ? M.len(hw, hh) : r;
    }
}
