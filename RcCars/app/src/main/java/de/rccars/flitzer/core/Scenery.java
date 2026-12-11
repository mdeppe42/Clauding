package de.rccars.flitzer.core;

import java.util.ArrayList;

/**
 * The static 3D items of a track (tall obstacles, bridge decks and railings, barriers, beams),
 * each with a depth key and a bounding box in view space. They are baked into the ground images
 * and drawn again over a moving object only where they hide it.
 */
public final class Scenery {
    public static final int OBST = 0;
    public static final int DECK = 1;
    public static final int RAIL = 2;
    public static final int BARRIER = 3;
    public static final int FRAME = 4;

    public final Track track;
    public final Theme theme;
    public int n;
    public int[] kind = new int[64];
    public int[] a = new int[64], b = new int[64];
    public Object[] ref = new Object[64];
    public float[] key = new float[64], l = new float[64], t = new float[64], r = new float[64], bt = new float[64];
    /** Animated items are never baked. */
    public boolean[] live = new boolean[64];

    /** Low obstacles, baked under everything else. */
    public final ArrayList<Obstacle> flat = new ArrayList<Obstacle>();

    // spatial grid over the view
    private static final float CELL = 256f;
    private final int gcols, grows;
    private final float gx0, gy0;
    private int[][] cells;
    private int[] cellCount;

    public Scenery(Track tr) {
        this.track = tr;
        this.theme = Theme.of(tr.def.theme);
        for (int i = 0; i < tr.obstacles.size(); i++) {
            Obstacle o = tr.obstacles.get(i);
            if (o.dynamic()) continue;
            if (o.flat()) {
                flat.add(o);
                continue;
            }
            float vr = PropPainter.visualRadius(o), vh = PropPainter.visualHeight(o);
            float ext = o.box ? o.hh : o.r;
            float front = o.box ? o.y + o.hh : o.y;
            boolean anim = o.kind == Obstacle.FLAG || o.kind == Obstacle.LANTERN || o.kind == Obstacle.REEDS;
            int k = add(OBST, o, 0, 0, Proj.depth(front, 0), o.x - vr - 4, G3.vy(o.y - Math.max(ext, vr), vh) - 6,
                    o.x + vr + 4, G3.vy(o.y + Math.max(ext, vr * 0.6f), 0) + 6);
            live[k] = anim;
        }
        // bridges: deck chunks and front railings
        for (int br = 0; br < tr.bridgeRanges.size(); br++) {
            int[] rg = tr.bridgeRanges.get(br);
            int i0 = rg[0], count = rg[1];
            for (int k = 0; k < count; k += 2) {
                int len = Math.min(2, count - k);
                addDeck(i0 + k, len);
            }
        }
        // walls in chunks of 3 segments
        for (int p = 0; p < tr.barriers.size(); p++) {
            Track.Wall w = tr.barriers.get(p);
            float[] pts = w.pts;
            int np = pts.length / 2;
            float h = WallPainter.height(w.style) + 8;
            for (int s = 0; s < np - 1; s += 3) {
                int e = Math.min(np - 1, s + 3);
                float minX = 1e9f, maxX = -1e9f, minY = 1e9f, maxY = -1e9f;
                for (int q = s; q <= e; q++) {
                    minX = Math.min(minX, pts[q * 2]);
                    maxX = Math.max(maxX, pts[q * 2]);
                    minY = Math.min(minY, pts[q * 2 + 1]);
                    maxY = Math.max(maxY, pts[q * 2 + 1]);
                }
                add(BARRIER, w, s, e, Proj.depth(maxY, 0), minX - 22, G3.vy(minY - 16, h) - 4, maxX + 22,
                        G3.vy(maxY + 16, 0) + 4);
            }
        }
        // beams of pendulum hazards
        for (int i = 0; i < tr.critterSpawns.size(); i++) {
            float[] cs = tr.critterSpawns.get(i);
            int type = (int) cs[0];
            if (type != Critter.SWING && type != Critter.WRECKER && type != Critter.SCYTHE) continue;
            float span = beamSpan(tr, cs);
            float ang = cs[3];
            float ax = -M.sin(ang), ay = M.cos(ang);
            float x1 = cs[1] - ax * span, y1 = cs[2] - ay * span, x2 = cs[1] + ax * span, y2 = cs[2] + ay * span;
            add(FRAME, cs, type, 0, Proj.depth(Math.max(y1, y2), CritterPainter.BEAM_Z * 0.5f),
                    Math.min(x1, x2) - 12, G3.vy(Math.min(y1, y2), CritterPainter.BEAM_Z + 30) - 8,
                    Math.max(x1, x2) + 12, G3.vy(Math.max(y1, y2), CritterPainter.BEAM_Z - 12) + 8);
        }
        gx0 = -400;
        gy0 = -600;
        gcols = (int) Math.ceil((tr.worldW + 800) / CELL) + 1;
        grows = (int) Math.ceil((tr.worldH * Proj.K + 1000) / CELL) + 1;
        buildGrid();
    }

    /**
     * Half span of the beam over the road for pendulum hazards. The posts stand at the ends, clear of the
     * swinging tire, ball or blade (cs is the hazard's spawn: type, x, y, angle, amplitude, period, index).
     */
    public static float beamSpan(Track tr, float[] cs) {
        int type = (int) cs[0];
        float bob = type == Critter.WRECKER ? 30 : (type == Critter.SCYTHE ? 27 : 21);
        // post half width 6, then a clear gap of 10 at the far end of the swing
        return Math.max(tr.hwAt((int) cs[6]) + tr.margin + 30, cs[4] + bob + 16);
    }

    private void addDeck(int i0, int count) {
        Track tr = track;
        float minX = 1e9f, maxX = -1e9f, minVy = 1e9f, maxVy = -1e9f, maxY = -1e9f, maxZ = 0;
        for (int k = 0; k <= count; k++) {
            int i = tr.wrap(i0 + k);
            float z = tr.zMain[i];
            float w = tr.hwAt(i) + StructurePainter.DECK_EDGE + 2;
            maxZ = Math.max(maxZ, z);
            for (int s = -1; s <= 1; s += 2) {
                float x = tr.offX(i, s * w), y = tr.offY(i, s * w);
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                maxY = Math.max(maxY, y);
                minVy = Math.min(minVy, G3.vy(y, z + StructurePainter.RAIL_H + 4));
                maxVy = Math.max(maxVy, G3.vy(y, Math.max(0, z - StructurePainter.DECK_THICK)));
            }
        }
        if (maxZ < 1f) return;
        add(DECK, null, i0, count, Proj.depth(maxY, maxZ), minX - 4, minVy - 4, maxX + 4, maxVy + 4);
        add(RAIL, null, i0, count, Proj.depth(maxY, maxZ + StructurePainter.RAIL_H), minX - 4, minVy - 4, maxX + 4, maxVy + 4);
    }

    private int add(int k, Object o, int pa, int pb, float depth, float l0, float t0, float r0, float b0) {
        if (n == kind.length) grow();
        kind[n] = k;
        ref[n] = o;
        a[n] = pa;
        b[n] = pb;
        key[n] = depth;
        l[n] = l0;
        t[n] = t0;
        r[n] = r0;
        bt[n] = b0;
        return n++;
    }

    private void grow() {
        int m = kind.length * 2;
        kind = java.util.Arrays.copyOf(kind, m);
        a = java.util.Arrays.copyOf(a, m);
        b = java.util.Arrays.copyOf(b, m);
        ref = java.util.Arrays.copyOf(ref, m);
        key = java.util.Arrays.copyOf(key, m);
        l = java.util.Arrays.copyOf(l, m);
        t = java.util.Arrays.copyOf(t, m);
        r = java.util.Arrays.copyOf(r, m);
        bt = java.util.Arrays.copyOf(bt, m);
        live = java.util.Arrays.copyOf(live, m);
    }

    private void buildGrid() {
        cellCount = new int[gcols * grows];
        cells = new int[gcols * grows][];
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) {
                int c0 = cellX(l[i]), c1 = cellX(r[i]), r0 = cellY(t[i]), r1 = cellY(bt[i]);
                for (int rr = r0; rr <= r1; rr++) {
                    for (int cc = c0; cc <= c1; cc++) {
                        int o = rr * gcols + cc;
                        if (pass == 0) cellCount[o]++;
                        else cells[o][cellCount[o]++] = i;
                    }
                }
            }
            if (pass == 0) {
                for (int o = 0; o < cells.length; o++) {
                    cells[o] = new int[cellCount[o]];
                    cellCount[o] = 0;
                }
            }
        }
    }

    private int cellX(float x) {
        return M.clamp((int) ((x - gx0) / CELL), 0, gcols - 1);
    }

    private int cellY(float y) {
        return M.clamp((int) ((y - gy0) / CELL), 0, grows - 1);
    }

    private int[] stamp = new int[64];
    private int stampId = 1;

    /** Indices of items whose box overlaps the rectangle (each once), written to out; returns the count. */
    public int query(float l0, float t0, float r0, float b0, int[] out) {
        if (stamp.length < n) stamp = new int[Math.max(n, 64)];
        stampId++;
        if (stampId == Integer.MAX_VALUE) {
            java.util.Arrays.fill(stamp, 0);
            stampId = 1;
        }
        int cnt = 0;
        int c0 = cellX(l0), c1 = cellX(r0), rr0 = cellY(t0), rr1 = cellY(b0);
        for (int rr = rr0; rr <= rr1; rr++) {
            for (int cc = c0; cc <= c1; cc++) {
                int[] cell = cells[rr * gcols + cc];
                for (int k = 0; k < cell.length; k++) {
                    int i = cell[k];
                    if (stamp[i] == stampId) continue;
                    stamp[i] = stampId;
                    if (r[i] < l0 || l[i] > r0 || bt[i] < t0 || t[i] > b0) continue;
                    if (cnt < out.length) out[cnt++] = i;
                }
            }
        }
        return cnt;
    }

    public void draw(Gfx g, int i, float time) {
        switch (kind[i]) {
            case OBST:
                PropPainter.draw(g, (Obstacle) ref[i], time);
                break;
            case DECK:
                StructurePainter.deck(g, track, a[i], b[i]);
                break;
            case RAIL:
                StructurePainter.frontRailing(g, track, a[i], b[i]);
                break;
            case BARRIER:
                WallPainter.draw(g, (Track.Wall) ref[i], a[i], b[i]);
                break;
            case FRAME: {
                float[] cs = (float[]) ref[i];
                CritterPainter.frame(g, a[i], cs[1], cs[2], cs[3], beamSpan(track, cs));
                break;
            }
            default:
                break;
        }
    }
}
