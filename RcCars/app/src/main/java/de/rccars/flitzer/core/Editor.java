package de.rccars.flitzer.core;

import java.util.ArrayList;
import java.util.Random;

/**
 * Model of the track editor: a loop wound around a chain of circles (like the built-in tracks),
 * joined by straight tangents. The player moves circles, changes their size and turning direction
 * and picks a theme; {@link #build} turns the layout into a full track with walls, decoration and
 * item boxes, {@link #validate} says whether it can be driven.
 */
public final class Editor {
    public static final int SLOTS = 3;
    public static final float W = 2400f, H = 1650f, HW = 66f;
    public static final float MIN_R = 100f, MAX_R = 340f;
    public static final int MIN_CIRCLES = 3, MAX_CIRCLES = 12;
    public static final String[] THEME_NAMES = {"Teich", "Baustelle", "Bauernhof", "Garten", "Minigolf", "Friedhof"};
    private static final String PREFIX = "E1";

    public int theme;
    /** Circles: x, y, signed radius (positive = right turn on screen). */
    public final ArrayList<float[]> circles = new ArrayList<float[]>();

    // result of the last validate()
    /** Problem spot in world coordinates (NaN when none). */
    public float problemX = Float.NaN, problemY = Float.NaN;
    /** Lap length of the last valid layout. */
    public float lapLength;

    public Editor() {
    }

    /** A simple starting layout: an oval with a kink. */
    public static Editor starter(int theme) {
        Editor e = new Editor();
        e.theme = theme;
        e.circles.add(new float[]{520, 460, 230});
        e.circles.add(new float[]{1900, 440, 220});
        e.circles.add(new float[]{1980, 1150, 200});
        e.circles.add(new float[]{1240, 1000, -170});
        e.circles.add(new float[]{520, 1200, 210});
        return e;
    }

    public Editor copy() {
        Editor e = new Editor();
        e.theme = theme;
        for (int i = 0; i < circles.size(); i++) e.circles.add(circles.get(i).clone());
        return e;
    }

    // ------------------------------------------------------------------ storage

    private static String key(int slot) {
        return "editor_" + slot;
    }

    public String encode() {
        StringBuilder sb = new StringBuilder(PREFIX).append(';').append(theme);
        for (int i = 0; i < circles.size(); i++) {
            float[] c = circles.get(i);
            sb.append(';').append(Math.round(c[0])).append(',').append(Math.round(c[1])).append(',').append(Math.round(c[2]));
        }
        return sb.toString();
    }

    public static Editor decode(String s) {
        if (s == null || !s.startsWith(PREFIX + ";")) return null;
        try {
            String[] parts = s.split(";");
            Editor e = new Editor();
            e.theme = M.clamp(Integer.parseInt(parts[1]), 0, THEME_NAMES.length - 1);
            for (int i = 2; i < parts.length && e.circles.size() < MAX_CIRCLES; i++) {
                String[] v = parts[i].split(",");
                if (v.length < 3) continue;
                float r = Float.parseFloat(v[2]);
                float ar = M.clamp(Math.abs(r), MIN_R, MAX_R);
                e.circles.add(new float[]{M.clamp(Float.parseFloat(v[0]), 0, W), M.clamp(Float.parseFloat(v[1]), 0, H),
                        r < 0 ? -ar : ar});
            }
            return e.circles.size() >= MIN_CIRCLES ? e : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** The layout saved in a slot, or null if the slot is empty. */
    public static Editor load(Settings st, int slot) {
        return decode(st.getString(key(slot), ""));
    }

    public void save(Settings st, int slot) {
        st.putString(key(slot), encode());
    }

    public static void delete(Settings st, int slot) {
        st.putString(key(slot), "");
    }

    /** The drivable track of a slot, or null if the slot is empty or its layout is not valid. */
    public static TrackDef loadDef(Settings st, int slot) {
        Editor e = load(st, slot);
        if (e == null || e.validate() != null) return null;
        return e.build(slot);
    }

    // ------------------------------------------------------------------ geometry

    public float[] flat() {
        float[] c = new float[circles.size() * 3];
        for (int i = 0; i < circles.size(); i++) System.arraycopy(circles.get(i), 0, c, i * 3, 3);
        return c;
    }

    /** Centerline control points (a dense polyline). */
    public float[] ctrl() {
        return TrackDefs.belt(flat());
    }

    /**
     * The straight between circle i and the next one: start x, y, end x, y and length; the length is
     * negative when the two circles are too close for a tangent.
     */
    public float[] straight(int i) {
        int n = circles.size();
        float[] a = circles.get(i), b = circles.get((i + 1) % n);
        double dx = b[0] - a[0], dy = b[1] - a[1];
        double k = b[2] - a[2], q = dx * dx + dy * dy - k * k;
        if (q <= 0) return new float[]{a[0], a[1], b[0], b[1], -1};
        double l = Math.sqrt(q);
        double th = Math.atan2(dy, dx) - Math.atan2(k, l);
        double rx = -Math.sin(th), ry = Math.cos(th);
        return new float[]{(float) (a[0] - rx * a[2]), (float) (a[1] - ry * a[2]), (float) (b[0] - rx * b[2]),
                (float) (b[1] - ry * b[2]), (float) l};
    }

    /** Index of the longest straight. */
    private int longest(int skip) {
        int best = -1;
        float bl = -1;
        for (int i = 0; i < circles.size(); i++) {
            if (i == skip) continue;
            float l = straight(i)[4];
            if (l > bl) {
                bl = l;
                best = i;
            }
        }
        return best;
    }

    /** The start line: on the longest straight, with room for the grid behind it. */
    private float[] startPoint() {
        float[] s = straight(longest(-1));
        float len = s[4];
        float at = Math.min(len - 40, Math.max(410, len * 0.62f));
        float u = at / Math.max(1, len);
        return new float[]{s[0] + (s[2] - s[0]) * u, s[1] + (s[3] - s[1]) * u};
    }

    /** True if (x, y) lies inside the polygon of the circle centers. */
    public boolean insideCenters(float x, float y) {
        boolean in = false;
        int n = circles.size();
        for (int i = 0, j = n - 1; i < n; j = i++) {
            float[] a = circles.get(i), b = circles.get(j);
            if ((a[1] > y) != (b[1] > y) && x < (b[0] - a[0]) * (y - a[1]) / (b[1] - a[1]) + a[0]) in = !in;
        }
        return in;
    }

    /** Sum of the signs of the radii: positive for a mostly clockwise loop. */
    public int majority() {
        int s = 0;
        for (int i = 0; i < circles.size(); i++) s += circles.get(i)[2] > 0 ? 1 : -1;
        return s >= 0 ? 1 : -1;
    }

    /** Inserts a circle at (x, y) where it lengthens the chain the least; returns its index. */
    public int insert(float x, float y) {
        int n = circles.size();
        int best = 0;
        float bc = Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            float[] a = circles.get(i), b = circles.get((i + 1) % n);
            float cost = M.len(x - a[0], y - a[1]) + M.len(x - b[0], y - b[1]) - M.len(b[0] - a[0], b[1] - a[1]);
            if (cost < bc) {
                bc = cost;
                best = i;
            }
        }
        int sign = insideCenters(x, y) ? -majority() : majority();
        circles.add(best + 1, new float[]{x, y, sign * 150f});
        return best + 1;
    }

    // ------------------------------------------------------------------ validation

    /** Null if the layout can be driven, otherwise the reason (for the player). */
    public String validate() {
        problemX = problemY = Float.NaN;
        lapLength = 0;
        int n = circles.size();
        if (n < MIN_CIRCLES) return "Mindestens " + MIN_CIRCLES + " Kreise nötig";
        for (int i = 0; i < n; i++) {
            float[] s = straight(i);
            if (s[4] < 30) {
                float[] a = circles.get(i), b = circles.get((i + 1) % n);
                problemX = (a[0] + b[0]) / 2;
                problemY = (a[1] + b[1]) / 2;
                return "Zwei Kreise liegen zu dicht beieinander";
            }
        }
        float[] st = straight(longest(-1));
        if (st[4] < 460) {
            problemX = (st[0] + st[2]) / 2;
            problemY = (st[1] + st[3]) / 2;
            return "Eine Gerade muss länger sein (Startaufstellung)";
        }
        float[] ctrl = ctrl();
        Path p = Path.loop(ctrl, 0, Track.SPACING, HW);
        if (p.length < 2600) return "Die Strecke ist zu kurz";
        if (p.length > 16000) return "Die Strecke ist zu lang";
        float margin = 8f;
        // inside the garden
        for (int i = 0; i < p.n; i++) {
            float m = Math.min(Math.min(p.px[i], W - p.px[i]), Math.min(p.py[i], H - p.py[i]));
            if (m < HW + margin + Track.WALL + 20) {
                problemX = p.px[i];
                problemY = p.py[i];
                return "Die Strecke ragt über den Rand";
            }
        }
        // curves
        for (int i = 0; i < p.n; i++) {
            float c = (Math.abs(p.curv[p.idx(i - 1)]) + Math.abs(p.curv[i]) + Math.abs(p.curv[p.idx(i + 1)])) / 3f;
            if (c > 0 && 1f / c < HW + margin + 10) {
                problemX = p.px[i];
                problemY = p.py[i];
                return "Eine Kurve ist zu eng";
            }
        }
        // distinct parts must not touch (no crossings: there are no bridges here)
        int skip = (int) (HW * 5 / p.spacing);
        float need = 2 * (HW + margin) + 12, need2 = need * need;
        for (int i = 0; i < p.n; i += 2) {
            for (int j = i + skip; j < p.n; j += 2) {
                if (p.n - (j - i) < skip) continue;
                float dx = p.px[i] - p.px[j], dy = p.py[i] - p.py[j];
                if (dx * dx + dy * dy < need2) {
                    problemX = (p.px[i] + p.px[j]) / 2;
                    problemY = (p.py[i] + p.py[j]) / 2;
                    return "Strecke berührt oder kreuzt sich";
                }
            }
        }
        lapLength = p.length;
        return null;
    }

    // ------------------------------------------------------------------ track

    private static final int[][] SMALL = {
            {Obstacle.BUSH, Obstacle.BUSH, Obstacle.ROCK, Obstacle.REEDS},
            {Obstacle.BARREL, Obstacle.SIGN, Obstacle.ROCK, Obstacle.BUSH, Obstacle.BARREL},
            {Obstacle.BUSH, Obstacle.HAYROLL, Obstacle.MILKCAN, Obstacle.BUSH, Obstacle.ROCK},
            {Obstacle.BUSH, Obstacle.POT, Obstacle.BUSH, Obstacle.POT, Obstacle.GNOME},
            {Obstacle.BUSH, Obstacle.BUSH, Obstacle.ROCK, Obstacle.POT},
            {Obstacle.GRAVE, Obstacle.CROSS, Obstacle.BUSH, Obstacle.DEADTREE, Obstacle.ROCK},
    };
    private static final int[][] BIG = {
            {Obstacle.TREE, Obstacle.TREE, Obstacle.STUMP, Obstacle.WILLOW},
            {Obstacle.ROCK, Obstacle.BUSH},
            {Obstacle.TREE},
            {Obstacle.TREE},
            {Obstacle.TREE},
            {Obstacle.DEADTREE, Obstacle.TREE},
    };

    /** The full track (call only for a valid layout). */
    public TrackDef build(int slot) {
        float[] ctrl = ctrl();
        float[] sp = startPoint();
        float startFrac = TrackDefs.startAt(ctrl, sp[0], sp[1]);
        TrackDef d = new TrackDef("Eigene Strecke " + (slot + 1), "Selbst gebaut · " + THEME_NAMES[theme], theme, W, H, HW,
                startFrac, ctrl);
        d.custom = true;
        d.difficulty(2, 0.95f, 0.6f);
        if (theme == TrackDef.THEME_POND) d.offroad(0.75f, 0.9f, 0.7f);
        Path p = Path.loop(ctrl, startFrac, Track.SPACING, HW);
        Random r = new Random(encode().hashCode());
        // a hump on the second longest straight, item boxes spread over the lap
        int main = longest(-1);
        int second = longest(main);
        if (second >= 0) {
            float[] s = straight(second);
            if (s[4] > 380) {
                float fr = p.nearestGlobal((s[0] + s[2]) / 2, (s[1] + s[3]) / 2) / (float) p.n;
                d.hump(fr, 0, 110, 0, 12);
            }
        }
        float[] boxes = {0.22f, 0.5f, 0.78f};
        float[] lat = {0, 0.3f, -0.3f};
        for (int i = 0; i < boxes.length; i++) {
            float fr = boxes[i];
            if (!d.ramps.isEmpty()) {
                float rf = d.ramps.get(0)[1];
                float dist = Math.abs(fr - rf);
                if (Math.min(dist, 1 - dist) * p.length < 220) fr += 0.06f;
            }
            d.pickup(fr % 1f, lat[i]);
        }
        if (theme == TrackDef.THEME_HAUNT) {
            for (int i = 0; i < 16; i++) {
                d.rel(Obstacle.LANTERN, i / 16f + 0.02f, (i % 2 == 0 ? 1 : -1) * (HW + d.wallMargin + 28), 7, 0);
            }
        }
        if (theme == TrackDef.THEME_SITE) {
            for (int i = 0; i < 14; i++) {
                float x = 60 + r.nextFloat() * (W - 120), y = 60 + r.nextFloat() * (H - 120);
                TrackDefs.boxProp(d, p, Obstacle.CRATE, x, y, 14 + r.nextFloat() * 8, 14 + r.nextFloat() * 8, 0);
            }
        }
        TrackDefs.fill(d, p, r, 80, 40, 40, W - 40, H - 40, SMALL[theme], 9, 16);
        TrackDefs.fill(d, p, r, 26, 40, 40, W - 40, H - 40, BIG[theme], 13, 18);
        return d;
    }
}
