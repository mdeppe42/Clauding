package de.rccars.flitzer.core;

/** A solid object on the floor: either a circle or an axis aligned box. Light ones can be pushed. */
public final class Obstacle {
    // kinds (drawing style)
    public static final int BLOCK = 0;   // toy building block (box)
    public static final int BALL = 1;    // toy ball (circle, pushable)
    public static final int TREE = 2;    // tree / bush (circle)
    public static final int POT = 3;     // flower pot (circle)
    public static final int CONE = 4;    // traffic cone (circle, pushable)
    public static final int TIRES = 5;   // stack of tires (circle)
    public static final int CRATE = 6;   // wooden crate (box)
    public static final int LEG = 7;     // table / chair leg (circle)
    public static final int FRUIT = 8;   // apple / orange (circle, pushable)
    public static final int GNOME = 9;   // garden gnome (circle)
    public static final int CAN = 10;    // oil can / paint bucket (circle)
    public static final int BOOKS = 11;  // stack of books (box)
    public static final int ROCK = 12;   // stone (circle)
    public static final int SHELF = 13;  // big furniture / workbench (box)

    public final int kind;
    public final boolean box;
    public float x, y;
    public final float r;        // circle radius
    public final float hw, hh;   // box half extents
    public final int color;
    public final float mass;     // 0 = immovable
    public float vx, vy;
    public float angle;          // visual rotation (rolling ball, pushed cone)
    public final float seed;     // per-object variation for drawing

    private Obstacle(int kind, boolean box, float x, float y, float r, float hw, float hh, int color, float mass, float seed) {
        this.kind = kind;
        this.box = box;
        this.x = x;
        this.y = y;
        this.r = r;
        this.hw = hw;
        this.hh = hh;
        this.color = color;
        this.mass = mass;
        this.seed = seed;
    }

    public static Obstacle circle(int kind, float x, float y, float r, int color) {
        return new Obstacle(kind, false, x, y, r, r, r, color, 0, (x * 13 + y * 7) % 100 / 100f);
    }

    public static Obstacle pushable(int kind, float x, float y, float r, int color, float mass) {
        return new Obstacle(kind, false, x, y, r, r, r, color, mass, (x * 13 + y * 7) % 100 / 100f);
    }

    public static Obstacle box(int kind, float x, float y, float hw, float hh, int color) {
        return new Obstacle(kind, true, x, y, Math.max(hw, hh), hw, hh, color, 0, (x * 13 + y * 7) % 100 / 100f);
    }

    public boolean dynamic() {
        return mass > 0;
    }

    public Obstacle copy() {
        Obstacle o = new Obstacle(kind, box, x, y, r, hw, hh, color, mass, seed);
        o.angle = angle;
        return o;
    }

    /** Bounding radius used for broad checks. */
    public float extent() {
        return box ? M.len(hw, hh) : r;
    }
}
