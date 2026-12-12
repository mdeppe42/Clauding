package de.rccars.flitzer.core;

/**
 * Builds the variants of a track: driven backwards, mirrored (left and right swapped) or both.
 * Everything placed along the lap (fractions, sides, ranges) is carried over; for the reversed
 * direction a new start line is chosen on a straight.
 */
public final class Variants {
    public static final int NORMAL = 0, REVERSE = 1, MIRROR = 2;

    private Variants() {
    }

    public static TrackDef make(TrackDef d, int variant) {
        if (variant == NORMAL || d == null) return d;
        TrackDef t = (variant & MIRROR) != 0 ? mirror(d) : d;
        return (variant & REVERSE) != 0 ? reverse(t) : t;
    }

    private static void copyScalars(TrackDef s, TrackDef d) {
        d.hiddenShortcuts = s.hiddenShortcuts;
        d.offroadSpeed = s.offroadSpeed;
        d.offroadGrip = s.offroadGrip;
        d.offroadDrag = s.offroadDrag;
        d.roadGrip = s.roadGrip;
        d.wallMargin = s.wallMargin;
        d.branchWall = s.branchWall;
        d.level = s.level;
        d.aiPace = s.aiPace;
        d.wallSoft = s.wallSoft;
        d.custom = s.custom;
        d.author = s.author;
        d.foreign = s.foreign;
    }

    // ------------------------------------------------------------------ mirror

    static TrackDef mirror(TrackDef s) {
        final float w = s.worldW;
        float[] ctrl = s.ctrl.clone();
        for (int i = 0; i < ctrl.length; i += 2) ctrl[i] = w - ctrl[i];
        TrackDef d = new TrackDef(s.name, s.subtitle, s.theme, s.worldW, s.worldH, s.halfWidth, s.startFrac, ctrl);
        copyScalars(s, d);
        for (int i = 0; i < s.obstacles.size(); i++) {
            Obstacle o = s.obstacles.get(i).copy();
            o.x = w - o.x;
            d.obstacles.add(o);
        }
        for (int i = 0; i < s.relObstacles.size(); i++) {
            TrackDef.RelObstacle r = s.relObstacles.get(i);
            d.rel(r.kind, r.frac, -r.lateral, r.size, r.color, r.mass);
        }
        for (int i = 0; i < s.zones.size(); i++) d.zones.add(mirror(s.zones.get(i), w));
        for (int i = 0; i < s.openAreas.size(); i++) d.openAreas.add(mirror(s.openAreas.get(i), w));
        for (int i = 0; i < s.relZones.size(); i++) {
            float[] z = s.relZones.get(i).clone();
            z[2] = -z[2];
            d.relZones.add(z);
        }
        for (int i = 0; i < s.pickups.size(); i++) {
            float[] p = s.pickups.get(i);
            d.pickup(p[0], -p[1]);
        }
        for (int i = 0; i < s.branches.size(); i++) {
            TrackDef.BranchDef b = s.branches.get(i);
            float[] pts = b.pts.clone();
            for (int k = 0; k < pts.length; k += 2) pts[k] = w - pts[k];
            d.shortcut(b.fromFrac, b.toFrac, b.width, b.aiChance, pts);
        }
        for (int i = 0; i < s.bridges.size(); i++) d.bridges.add(s.bridges.get(i).clone());
        for (int i = 0; i < s.jumps.size(); i++) d.jumps.add(s.jumps.get(i).clone());
        for (int i = 0; i < s.widths.size(); i++) d.widths.add(s.widths.get(i).clone());
        for (int i = 0; i < s.tunnels.size(); i++) d.tunnels.add(s.tunnels.get(i).clone());
        for (int i = 0; i < s.ramps.size(); i++) {
            float[] r = s.ramps.get(i).clone();
            r[2] = -r[2];
            d.ramps.add(r);
        }
        for (int i = 0; i < s.critters.size(); i++) {
            TrackDef.CritterDef c = s.critters.get(i);
            if (c.frac >= 0) d.critter(c.type, c.frac, -c.lateral, c.a, c.b);
            else d.critterAt(c.type, w - c.x, c.y, c.a, c.b);
        }
        for (int i = 0; i < s.decor.size(); i++) {
            TrackDef.Decor e = s.decor.get(i);
            d.decor(e.type, w - e.x, e.y, e.w, e.h, -e.angle, e.color);
        }
        for (int i = 0; i < s.borderStyles.size(); i++) {
            float[] b = s.borderStyles.get(i).clone();
            b[2] = -b[2];
            d.borderStyles.add(b);
        }
        return d;
    }

    private static TrackDef.Zone mirror(TrackDef.Zone z, float w) {
        return new TrackDef.Zone(z.type, w - z.cx, z.cy, z.rx, z.ry, -z.angle);
    }

    // ------------------------------------------------------------------ reverse

    /** Maps lap fractions of the original direction to the reversed track. */
    private static final class Mapper {
        final float c, j;
        final int m;

        Mapper(float c, float j, int m) {
            this.c = c;
            this.j = j;
            this.m = m;
        }

        /** Sample of the reversed loop (sample 0 at the original control point order) for fraction f. */
        float raw(float f) {
            return mod(c - f * m, m);
        }

        float map(float f) {
            return mod(raw(f) - j, m) / m;
        }
    }

    private static float mod(float a, float b) {
        float r = a % b;
        return r < 0 ? r + b : r;
    }

    static TrackDef reverse(TrackDef s) {
        int nc = s.ctrl.length / 2;
        float[] rc = new float[s.ctrl.length];
        for (int i = 0; i < nc; i++) {
            rc[i * 2] = s.ctrl[(nc - 1 - i) * 2];
            rc[i * 2 + 1] = s.ctrl[(nc - 1 - i) * 2 + 1];
        }
        Path p = Path.loop(s.ctrl, s.startFrac, Track.SPACING, s.halfWidth);
        Path q = Path.loop(rc, 0f, Track.SPACING, s.halfWidth);
        int n = p.n, m = q.n;
        // the reversed loop runs the same curve backwards: sample k of q ~ c - i * m / n; find c by voting
        int[] votes = new int[m];
        int[] ks = new int[n];
        for (int i = 0; i < n; i++) {
            ks[i] = q.nearestGlobal(p.px[i], p.py[i]);
            votes[Math.round(mod(ks[i] + i * (float) m / n, m)) % m]++;
        }
        int mode = 0;
        for (int e = 1; e < m; e++) if (votes[e] > votes[mode]) mode = e;
        // refine to a fraction of a sample: average of the votes next to the mode, sub-sample by projection
        double sum = 0;
        int cnt = 0;
        for (int i = 0; i < n; i++) {
            float e = mod(ks[i] + i * (float) m / n, m);
            float dd = e - mode;
            if (dd > m / 2f) dd -= m;
            if (dd < -m / 2f) dd += m;
            if (Math.abs(dd) > 1.5f) continue;
            int k = ks[i];
            // position of p's sample between q's neighbours
            float along = (p.px[i] - q.px[k]) * q.tx[k] + (p.py[i] - q.py[k]) * q.ty[k];
            sum += dd + along / q.spacing;
            cnt++;
        }
        float bestC = mod(mode + (cnt > 0 ? (float) (sum / cnt) : 0f), m);
        Mapper raw = new Mapper(bestC, 0, m);
        int start = chooseStart(s, q, raw, p.length);
        Mapper mp = new Mapper(bestC, start, m);

        TrackDef d = new TrackDef(s.name, s.subtitle, s.theme, s.worldW, s.worldH, s.halfWidth, start / (float) m, rc);
        copyScalars(s, d);
        d.obstacles.addAll(s.obstacles);
        d.zones.addAll(s.zones);
        d.openAreas.addAll(s.openAreas);
        d.decor.addAll(s.decor);
        for (int i = 0; i < s.relObstacles.size(); i++) {
            TrackDef.RelObstacle r = s.relObstacles.get(i);
            d.rel(r.kind, mp.map(r.frac), -r.lateral, r.size, r.color, r.mass);
        }
        for (int i = 0; i < s.relZones.size(); i++) {
            float[] z = s.relZones.get(i).clone();
            z[1] = mp.map(z[1]);
            z[2] = -z[2];
            d.relZones.add(z);
        }
        for (int i = 0; i < s.pickups.size(); i++) {
            float[] pk = s.pickups.get(i);
            d.pickup(mp.map(pk[0]), -pk[1]);
        }
        for (int i = 0; i < s.branches.size(); i++) {
            TrackDef.BranchDef b = s.branches.get(i);
            int np = b.pts.length / 2;
            float[] pts = new float[b.pts.length];
            for (int k = 0; k < np; k++) {
                pts[k * 2] = b.pts[(np - 1 - k) * 2];
                pts[k * 2 + 1] = b.pts[(np - 1 - k) * 2 + 1];
            }
            d.shortcut(mp.map(b.toFrac), mp.map(b.fromFrac), b.width, b.aiChance, pts);
        }
        for (int i = 0; i < s.bridges.size(); i++) {
            float[] b = s.bridges.get(i);
            d.bridge(mp.map(b[1]), mp.map(b[0]), b[2], b[3]);
        }
        for (int i = 0; i < s.tunnels.size(); i++) {
            float[] t = s.tunnels.get(i);
            d.tunnel(mp.map(t[1]), mp.map(t[0]), (int) t[2]);
        }
        for (int i = 0; i < s.widths.size(); i++) {
            float[] wk = s.widths.get(i);
            d.width(mp.map(wk[0]), wk[1]);
        }
        for (int i = 0; i < s.jumps.size(); i++) {
            float[] j = s.jumps.get(i);
            // driven backwards the landing becomes the take-off
            d.jump(mp.map(j[3]), mp.map(j[2]), mp.map(j[1]), mp.map(j[0]), j[5], j[4]);
        }
        for (int i = 0; i < s.ramps.size(); i++) {
            float[] r = s.ramps.get(i).clone();
            // a ramp reaches forward from its fraction: the far end becomes the new beginning
            r[1] = mp.map(r[1] + r[3] / p.length);
            r[2] = -r[2];
            d.ramps.add(r);
        }
        for (int i = 0; i < s.critters.size(); i++) {
            TrackDef.CritterDef c = s.critters.get(i);
            if (c.frac < 0) {
                d.critterAt(c.type, c.x, c.y, c.a, c.b);
                continue;
            }
            float f = c.frac;
            if (c.type == Critter.WINDMILL) {
                // the rotor stands in front of the entrance of its building
                for (int t = 0; t < s.tunnels.size(); t++) {
                    float[] tu = s.tunnels.get(t);
                    if (Math.abs(tu[0] - f) < 0.01f) f = tu[1];
                }
            }
            d.critter(c.type, mp.map(f), -c.lateral, c.a, c.b);
        }
        for (int i = 0; i < s.borderStyles.size(); i++) {
            float[] b = s.borderStyles.get(i);
            d.border(mp.map(b[1]), mp.map(b[0]), -(int) b[2], (int) b[3]);
        }
        return d;
    }

    /**
     * Picks the start line of the reversed loop (a sample of q): the grid behind it and a little room
     * ahead must lie on a straight, clear of bridges, tunnels, ramps, hazards, water and shortcut joints.
     */
    private static int chooseStart(TrackDef s, Path q, Mapper mp, float length) {
        int m = q.n;
        boolean[] bad = new boolean[m];
        for (int i = 0; i < s.bridges.size(); i++) markRange(bad, mp, s.bridges.get(i)[1], s.bridges.get(i)[0], m, 4);
        for (int i = 0; i < s.tunnels.size(); i++) markRange(bad, mp, s.tunnels.get(i)[1], s.tunnels.get(i)[0], m, 4);
        for (int i = 0; i < s.jumps.size(); i++) markRange(bad, mp, s.jumps.get(i)[3], s.jumps.get(i)[0], m, 6);
        // no start grid in a bottleneck
        for (int i = 0; i < s.widths.size(); i++) {
            float[] wk = s.widths.get(i);
            if (wk[1] < 0.95f) markRange(bad, mp, wk[0], wk[0], m, 14);
        }
        for (int i = 0; i < s.ramps.size(); i++) {
            float[] r = s.ramps.get(i);
            markRange(bad, mp, r[1] + r[3] / length, r[1], m, 6);
        }
        for (int i = 0; i < s.critters.size(); i++) {
            TrackDef.CritterDef c = s.critters.get(i);
            if (c.frac >= 0) markRange(bad, mp, c.frac, c.frac, m, 10);
            else markNear(bad, q, c.x, c.y, 260);
        }
        for (int i = 0; i < s.branches.size(); i++) {
            TrackDef.BranchDef b = s.branches.get(i);
            markRange(bad, mp, b.fromFrac, b.fromFrac, m, 10);
            markRange(bad, mp, b.toFrac, b.toFrac, m, 10);
        }
        for (int i = 0; i < s.relZones.size(); i++) markRange(bad, mp, s.relZones.get(i)[1], s.relZones.get(i)[1], m, 6);
        for (int k = 0; k < m; k++) {
            for (int z = 0; z < s.zones.size(); z++) {
                if (s.zones.get(z).value(q.px[k], q.py[k]) > -0.35f) bad[k] = true;
            }
        }
        // close to another part of the loop (crossings, tight hairpins): keep the grid away
        float near = 2 * s.halfWidth + 40;
        for (int k = 0; k < m; k += 1) {
            for (int o = 0; o < m; o += 2) {
                int dd = Math.abs(o - k);
                dd = Math.min(dd, m - dd);
                if (dd < 40) continue;
                if (M.len(q.px[o] - q.px[k], q.py[o] - q.py[k]) < near) {
                    bad[k] = true;
                    break;
                }
            }
        }
        float origin = mp.raw(0);
        int best = Math.round(origin) % m;
        float bestScore = -1e9f;
        float[] limit = {1f / 240f, 1f / 200f, 1f / 160f};
        for (int pass = 0; pass < limit.length && bestScore < -1e8f; pass++) {
            for (int j = 0; j < m; j++) {
                boolean ok = true;
                float sum = 0;
                for (int k = -30; k <= 6 && ok; k++) {
                    int i = ((j + k) % m + m) % m;
                    if (Math.abs(q.curv[i]) > limit[pass] || pass < 2 && bad[i]) ok = false;
                    sum += Math.abs(q.curv[i]);
                }
                if (!ok) continue;
                float dist = Math.abs(j - origin);
                dist = Math.min(dist, m - dist);
                float score = -sum * 4000f - dist * 0.02f;
                if (score > bestScore) {
                    bestScore = score;
                    best = j;
                }
            }
        }
        return best;
    }

    private static void markRange(boolean[] bad, Mapper mp, float fromFrac, float toFrac, int m, int pad) {
        int a = Math.round(mp.raw(fromFrac)), b = Math.round(mp.raw(toFrac));
        int count = ((b - a) % m + m) % m;
        if (count > m / 2 && fromFrac == toFrac) count = 0;
        for (int k = -pad; k <= count + pad; k++) bad[((a + k) % m + m) % m] = true;
    }

    private static void markNear(boolean[] bad, Path q, float x, float y, float r) {
        for (int k = 0; k < q.n; k++) if (M.len(q.px[k] - x, q.py[k] - y) < r) bad[k] = true;
    }
}
