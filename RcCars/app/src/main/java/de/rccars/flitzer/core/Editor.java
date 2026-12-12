package de.rccars.flitzer.core;

import java.util.ArrayList;
import java.util.Random;

/**
 * Model of the track editor: a loop wound around a chain of circles (like the built-in tracks),
 * joined by straight tangents. The player moves circles, changes their size and turning direction
 * and road width and picks a theme; power-ups are spread automatically or set by hand on the road.
 * {@link #build} turns the layout into a full track with walls and decoration, {@link #validate} says
 * whether it can be driven.
 */
public final class Editor {
    public static final float W = 2400f, H = 1650f, HW = 66f;
    public static final float MIN_R = 100f, MAX_R = 340f;
    public static final int MIN_CIRCLES = 3, MAX_CIRCLES = 12;
    public static final String[] THEME_NAMES = {"Teich", "Baustelle", "Bauernhof", "Garten", "Minigolf", "Friedhof",
            "Rennstrecke", "Arena"};
    /** Road width around a circle: narrow, normal, wide. */
    public static final float[] WIDTHS = {0.7f, 1f, 1.32f};
    public static final String[] WIDTH_NAMES = {"Schmal", "Normal", "Breit"};
    public static final int MAX_ITEMS = 12;
    private static final String PREFIX = "E1", PREFIX2 = "E2";

    public int theme;
    /** Circles: x, y, signed radius (positive = right turn on screen), road width factor. */
    public final ArrayList<float[]> circles = new ArrayList<float[]>();
    /** Power-ups spread automatically, or the spots in {@link #items} set by hand. */
    public boolean autoItems = true;
    /** Power-up spots set by hand (world x, y on the road). */
    public final ArrayList<float[]> items = new ArrayList<float[]>();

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
        e.circles.add(new float[]{520, 460, 230, 1f});
        e.circles.add(new float[]{1900, 440, 220, 1.32f});
        e.circles.add(new float[]{1980, 1150, 200, 1f});
        e.circles.add(new float[]{1240, 1000, -170, 0.7f});
        e.circles.add(new float[]{520, 1200, 210, 1f});
        return e;
    }

    public Editor copy() {
        Editor e = new Editor();
        e.theme = theme;
        for (int i = 0; i < circles.size(); i++) e.circles.add(circles.get(i).clone());
        e.autoItems = autoItems;
        for (int i = 0; i < items.size(); i++) e.items.add(items.get(i).clone());
        return e;
    }

    // ------------------------------------------------------------------ storage

    public String encode() {
        StringBuilder sb = new StringBuilder(PREFIX2).append(';').append(theme).append(';').append(autoItems ? 1 : 0);
        for (int i = 0; i < circles.size(); i++) {
            float[] c = circles.get(i);
            sb.append(";C").append(Math.round(c[0])).append(',').append(Math.round(c[1])).append(',').append(Math.round(c[2]))
                    .append(',').append(Math.round(c[3] * 100));
        }
        for (int i = 0; i < items.size(); i++) {
            float[] p = items.get(i);
            sb.append(";P").append(Math.round(p[0])).append(',').append(Math.round(p[1]));
        }
        return sb.toString();
    }

    public static Editor decode(String s) {
        if (s == null || s.length() > TrackLib.MAX_LAYOUT) return null;
        boolean v2 = s.startsWith(PREFIX2 + ";");
        if (!v2 && !s.startsWith(PREFIX + ";")) return null;
        try {
            String[] parts = s.split(";");
            Editor e = new Editor();
            e.theme = M.clamp(Integer.parseInt(parts[1]), 0, THEME_NAMES.length - 1);
            int first = 2;
            if (v2) {
                e.autoItems = !"0".equals(parts[2]);
                first = 3;
            }
            for (int i = first; i < parts.length; i++) {
                String part = parts[i];
                boolean item = false;
                if (v2) {
                    if (part.isEmpty()) continue;
                    item = part.charAt(0) == 'P';
                    part = part.substring(1);
                }
                String[] v = part.split(",");
                if (item) {
                    if (v.length >= 2 && e.items.size() < MAX_ITEMS) {
                        e.items.add(new float[]{M.clamp(num(v[0]), 0, W), M.clamp(num(v[1]), 0, H)});
                    }
                    continue;
                }
                if (v.length < 3 || e.circles.size() >= MAX_CIRCLES) continue;
                float r = num(v[2]);
                float ar = M.clamp(Math.abs(r), MIN_R, MAX_R);
                float w = v.length > 3 ? M.clamp(num(v[3]) / 100f, WIDTHS[0], WIDTHS[WIDTHS.length - 1]) : 1f;
                e.circles.add(new float[]{M.clamp(num(v[0]), 0, W), M.clamp(num(v[1]), 0, H),
                        r < 0 ? -ar : ar, w});
            }
            return e.circles.size() >= MIN_CIRCLES ? e : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** A number of a stored or received layout; anything that is not a finite number makes it unreadable. */
    private static float num(String s) {
        if (s.length() > 12) throw new NumberFormatException("too long");
        float f = Float.parseFloat(s);
        if (Float.isNaN(f) || Float.isInfinite(f)) throw new NumberFormatException("not finite");
        return f;
    }

    /** Index of the width step (narrow, normal, wide) of circle i. */
    public int widthStep(int i) {
        float w = circles.get(i)[3];
        int best = 1;
        for (int k = 0; k < WIDTHS.length; k++) if (Math.abs(WIDTHS[k] - w) < Math.abs(WIDTHS[best] - w)) best = k;
        return best;
    }

    /** The drivable track of a library entry, or null if its layout cannot be driven (yet). */
    static TrackDef libDef(TrackLib.Entry entry) {
        Editor e = entry.editor();
        if (e == null || e.validate() != null) return null;
        return e.build(entry.title, entry.author, entry.foreign);
    }

    // ------------------------------------------------------------------ geometry

    public float[] flat() {
        float[] c = new float[circles.size() * 3];
        for (int i = 0; i < circles.size(); i++) System.arraycopy(circles.get(i), 0, c, i * 3, 3);
        return c;
    }

    /** Middle of the arc the road takes around circle i. */
    public float[] arcMid(int i) {
        int n = circles.size();
        float[] c = circles.get(i);
        float[] in = straight((i - 1 + n) % n), out = straight(i);
        double a0 = Math.atan2(in[3] - c[1], in[2] - c[0]), a1 = Math.atan2(out[1] - c[1], out[0] - c[0]);
        double d = a1 - a0;
        if (c[2] > 0) {
            while (d < 0) d += 2 * Math.PI;
        } else {
            while (d > 0) d -= 2 * Math.PI;
        }
        double m = a0 + d / 2, r = Math.abs(c[2]);
        return new float[]{(float) (c[0] + Math.cos(m) * r), (float) (c[1] + Math.sin(m) * r)};
    }

    /** The centerline with the road widths, sample 0 at startFrac; widths are keyed at each arc middle. */
    public Path path(float[] ctrl, float startFrac) {
        Path p = Path.loop(ctrl, startFrac, Track.SPACING, HW);
        p.widths(widthKeys(p));
        return p;
    }

    private ArrayList<float[]> widthKeys(Path p) {
        ArrayList<float[]> keys = new ArrayList<float[]>();
        for (int i = 0; i < circles.size(); i++) {
            float[] m = arcMid(i);
            keys.add(new float[]{p.nearestGlobal(m[0], m[1]) / (float) p.n, circles.get(i)[3]});
        }
        return keys;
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
        circles.add(best + 1, new float[]{x, y, sign * 150f, 1f});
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
        Path p = path(ctrl, 0);
        if (p.length < 2600) return "Die Strecke ist zu kurz";
        if (p.length > 16000) return "Die Strecke ist zu lang";
        float margin = 8f;
        // inside the garden
        for (int i = 0; i < p.n; i++) {
            float m = Math.min(Math.min(p.px[i], W - p.px[i]), Math.min(p.py[i], H - p.py[i]));
            if (m < p.w[i] + margin + Track.WALL + 20) {
                problemX = p.px[i];
                problemY = p.py[i];
                return "Die Strecke ragt über den Rand";
            }
        }
        // curves
        for (int i = 0; i < p.n; i++) {
            float c = (Math.abs(p.curv[p.idx(i - 1)]) + Math.abs(p.curv[i]) + Math.abs(p.curv[p.idx(i + 1)])) / 3f;
            if (c > 0 && 1f / c < p.w[i] + margin + 10) {
                problemX = p.px[i];
                problemY = p.py[i];
                return "Eine Kurve ist zu eng";
            }
        }
        // distinct parts must not touch (no crossings: there are no bridges here)
        int skip = (int) (p.maxW * 5 / p.spacing);
        for (int i = 0; i < p.n; i += 2) {
            for (int j = i + skip; j < p.n; j += 2) {
                if (p.n - (j - i) < skip) continue;
                float dx = p.px[i] - p.px[j], dy = p.py[i] - p.py[j];
                float need = p.w[i] + p.w[j] + 2 * margin + 12;
                if (dx * dx + dy * dy < need * need) {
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
            {Obstacle.TIRESTACK, Obstacle.BUSH, Obstacle.TIRESTACK, Obstacle.CONE},
            {Obstacle.TIRESTACK, Obstacle.BARREL, Obstacle.ROCK, Obstacle.TIRESTACK},
    };
    private static final int[][] BIG = {
            {Obstacle.TREE, Obstacle.TREE, Obstacle.STUMP, Obstacle.WILLOW},
            {Obstacle.ROCK, Obstacle.BUSH},
            {Obstacle.TREE},
            {Obstacle.TREE},
            {Obstacle.TREE},
            {Obstacle.DEADTREE, Obstacle.TREE},
            {Obstacle.TREE, Obstacle.FLOODLIGHT},
            {Obstacle.FLOODLIGHT, Obstacle.ROCK},
    };

    /** Where the power-ups lie: the spots set by hand, or spread evenly over the lap. */
    public ArrayList<float[]> itemSpots(Path p) {
        ArrayList<float[]> out = new ArrayList<float[]>();
        if (!autoItems) {
            for (int i = 0; i < items.size(); i++) {
                float[] it = items.get(i);
                int k = p.nearestGlobal(it[0], it[1]);
                if (Math.abs(p.lateral(k, it[0], it[1])) <= p.w[k] + 4) out.add(it);
            }
            return out;
        }
        int count = M.clamp(Math.round(p.length / 1050f), 3, 9);
        float[] lat = {0f, 0.35f, -0.35f, 0.15f, -0.2f};
        for (int i = 0; i < count; i++) {
            int k = p.idx(Math.round((0.12f + 0.8f * i / Math.max(1, count - 1)) * p.n));
            float l = lat[i % lat.length] * p.w[k];
            out.add(new float[]{p.offX(k, l), p.offY(k, l)});
        }
        return out;
    }

    /** The automatic spots of a layout (also when it is set to hand placement). */
    ArrayList<float[]> itemSpotsOf(Editor e, Path p) {
        boolean was = e.autoItems;
        e.autoItems = true;
        ArrayList<float[]> out = e.itemSpots(p);
        e.autoItems = was;
        return out;
    }

    /** True if (x, y) lies on the road of the current layout. */
    public boolean onRoad(Path p, float x, float y) {
        int k = p.nearestGlobal(x, y);
        return M.len(p.px[k] - x, p.py[k] - y) <= p.w[k];
    }

    /** Index of the hand-set power-up near (x, y), or -1. */
    public int itemNear(float x, float y, float r) {
        for (int i = items.size() - 1; i >= 0; i--) {
            float[] it = items.get(i);
            if (M.len(it[0] - x, it[1] - y) < r) return i;
        }
        return -1;
    }

    /** The full track (call only for a valid layout) with its title and author. */
    public TrackDef build(String title, String author, boolean foreign) {
        float[] ctrl = ctrl();
        float[] sp = startPoint();
        float startFrac = TrackDefs.startAt(ctrl, sp[0], sp[1]);
        String a = author == null ? "" : author;
        String sub = (foreign ? "von " + a : "Selbst gebaut") + " · " + THEME_NAMES[theme];
        TrackDef d = new TrackDef(title, sub, theme, W, H, HW, startFrac, ctrl);
        d.custom = true;
        d.author = a;
        d.foreign = foreign;
        d.difficulty(2, 0.95f, 0.6f);
        if (theme == TrackDef.THEME_POND) d.offroad(0.75f, 0.9f, 0.7f);
        Path p = path(ctrl, startFrac);
        ArrayList<float[]> keys = widthKeys(p);
        for (int i = 0; i < keys.size(); i++) d.width(keys.get(i)[0], keys.get(i)[1]);
        Random r = new Random(encode().hashCode());
        // a hump on the second longest straight
        int main = longest(-1);
        int second = longest(main);
        if (second >= 0) {
            float[] s = straight(second);
            if (s[4] > 380) {
                float fr = p.nearestGlobal((s[0] + s[2]) / 2, (s[1] + s[3]) / 2) / (float) p.n;
                d.hump(fr, 0, 110, 0, 12);
            }
        }
        // power-ups: lateral offsets are given in parts of 0.8 of the local half width
        ArrayList<float[]> spots = itemSpots(p);
        for (int i = 0; i < spots.size(); i++) {
            float[] it = spots.get(i);
            int k = p.nearestGlobal(it[0], it[1]);
            float fr = k / (float) p.n;
            if (!d.ramps.isEmpty()) {
                float rf = d.ramps.get(0)[1];
                float dist = Math.abs(fr - rf);
                if (Math.min(dist, 1 - dist) * p.length < 160) fr += 160f / p.length;
            }
            d.pickup(fr % 1f, M.clamp(p.lateral(k, it[0], it[1]) / (p.w[k] * 0.8f), -0.75f, 0.75f));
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
