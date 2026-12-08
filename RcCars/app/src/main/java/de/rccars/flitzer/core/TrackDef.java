package de.rccars.flitzer.core;

import java.util.ArrayList;

/** Static description of a race track: centerline control points, theme, objects. */
public final class TrackDef {
    public static final int THEME_KIDS_ROOM = 0;
    public static final int THEME_GARDEN = 1;
    public static final int THEME_GARAGE = 2;
    public static final int THEME_KITCHEN = 3;

    public final String name;
    public final String subtitle;
    public final int theme;
    public final float worldW, worldH;
    public final float halfWidth;
    /** Closed loop of control points x0,y0,x1,y1,... in driving order. */
    public final float[] ctrl;
    /** Where on the loop (0..1 of its length) the start/finish line sits. */
    public final float startFrac;

    public final ArrayList<Obstacle> obstacles = new ArrayList<Obstacle>();
    /** Oval surface zones: type, cx, cy, rx, ry. */
    public final ArrayList<float[]> zones = new ArrayList<float[]>();
    /** Turbo pickups: fraction along the track, lateral position -1..1. */
    public final ArrayList<float[]> pickups = new ArrayList<float[]>();

    /** Off-road behaviour: top speed multiplier, grip multiplier, extra drag. */
    public float offroadSpeed = 0.62f, offroadGrip = 0.85f, offroadDrag = 0.9f;
    /** Grip multiplier on the road itself (kitchen tiles are slippery). */
    public float roadGrip = 1f;
    public boolean autoBarriers = true;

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

    public TrackDef obstacle(Obstacle o) {
        obstacles.add(o);
        return this;
    }

    /** Obstacle positioned relative to the centerline (fraction of the lap, lateral units, positive = right). */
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

    public TrackDef rel(int kind, float frac, float lateral, float size, int color, float mass) {
        relObstacles.add(new RelObstacle(kind, frac, lateral, size, color, mass));
        return this;
    }

    public TrackDef zone(int type, float cx, float cy, float rx, float ry) {
        zones.add(new float[]{type, cx, cy, rx, ry});
        return this;
    }

    /** Oval zones placed relative to the centerline: type, frac, lateral, rx, ry. */
    public final ArrayList<float[]> relZones = new ArrayList<float[]>();

    public TrackDef relZone(int type, float frac, float lateral, float rx, float ry) {
        relZones.add(new float[]{type, frac, lateral, rx, ry});
        return this;
    }

    public TrackDef pickup(float frac, float lateral) {
        pickups.add(new float[]{frac, lateral});
        return this;
    }

    public static final int DECOR_RUG_ROUND = 0;
    public static final int DECOR_RUG_RECT = 1;
    public static final int DECOR_FLOWERS = 2;
    public static final int DECOR_STAIN = 3;
    public static final int DECOR_PUZZLE = 4;
    public static final int DECOR_MAT = 5;

    /** A purely visual floor decoration. */
    public static final class Decor {
        public final int type, color;
        public final float x, y, w, h;

        Decor(int type, float x, float y, float w, float h, int color) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.color = color;
        }
    }

    public final ArrayList<Decor> decor = new ArrayList<Decor>();

    public TrackDef decor(int type, float x, float y, float w, float h, int color) {
        decor.add(new Decor(type, x, y, w, h, color));
        return this;
    }

    public TrackDef offroad(float speed, float grip, float drag) {
        offroadSpeed = speed;
        offroadGrip = grip;
        offroadDrag = drag;
        return this;
    }
}
