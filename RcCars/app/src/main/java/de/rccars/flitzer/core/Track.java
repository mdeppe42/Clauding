package de.rccars.flitzer.core;

import java.util.ArrayList;

/**
 * Built geometry of a track: main loop and shortcuts, height profile of bridges, ramps, tunnels,
 * surface grid and distance fields for rendering, corner barriers, pickups and hazard spawn points.
 */
public final class Track {
    public static final int GROUND = 0;
    public static final int ROAD = 1;
    public static final int OIL = 3;
    public static final int WATER = 4;
    public static final int MUD = 5;
    public static final int SAND = 6;
    public static final int ICE = 7;
    public static final int DEEP = 8;

    public static final float SPACING = 16f;
    public static final int GRID = 8;
    public static final int SECTORS = 8;
    public static final float BARRIER_GAP = 40f;
    public static final float BARRIER_R = 10f;
    public static final float WALL = 24f;
    /** Range of the road distance field beyond the road edge. */
    public static final float FIELD = 160f;

    public final TrackDef def;
    public final Path main;
    public final int n;
    public final float[] px, py, tx, ty, curv;
    public final float spacing, length, hw;
    public final float worldW, worldH;

    /** Height of the road surface at each main sample (bridges). */
    public final float[] zMain;
    /** Samples with side walls (bridge railings, tunnel walls). */
    public final boolean[] walled;
    /** Bridge ranges: first sample, sample count, max height. */
    public final ArrayList<int[]> bridgeRanges = new ArrayList<int[]>();
    /** Tunnel ranges: first sample, sample count, style. */
    public final ArrayList<int[]> tunnelRanges = new ArrayList<int[]>();

    public static final class Branch {
        public final Path path;
        public final int from, to, span;
        public final float aiChance;

        Branch(Path path, int from, int to, int span, float aiChance) {
            this.path = path;
            this.from = from;
            this.to = to;
            this.span = span;
            this.aiChance = aiChance;
        }
    }

    public final Branch[] branches;

    public static final class Ramp {
        public final int type;
        public final float x, y, ux, uy, len, halfW, height;

        Ramp(int type, float x, float y, float ux, float uy, float len, float halfW, float height) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.ux = ux;
            this.uy = uy;
            this.len = len;
            this.halfW = halfW;
            this.height = height;
        }

        public float heightAt(float qx, float qy) {
            float dx = qx - x, dy = qy - y;
            float u = dx * ux + dy * uy;
            if (u < 0 || u > len) return 0;
            float v = -dx * uy + dy * ux;
            if (Math.abs(v) > halfW) return 0;
            float f = u / len;
            if (type == TrackDef.RAMP_KICKER) return height * f * (0.55f + 0.45f * f);
            return height * (0.5f - 0.5f * M.cos(f * M.TAU));
        }
    }

    public final Ramp[] ramps;

    public final int gw, gh;
    private final byte[] grid;
    /** Signed distance to the nearest road edge (negative on the road), per grid cell. */
    public final float[] roadField;
    /** Zone type and value (1 center, 0 rim, negative outside) per grid cell, for rendering. */
    public final byte[] zoneType;
    public final float[] zoneVal;

    public final ArrayList<float[]> barriers = new ArrayList<float[]>();
    public final float[] barrierSegs;
    public final int barrierSegCount;

    public final float[] pickupX, pickupY;
    public final ArrayList<TrackDef.Zone> zones = new ArrayList<TrackDef.Zone>();
    public final ArrayList<Obstacle> obstacles = new ArrayList<Obstacle>();
    /** Hazard spawns: type, x, y, track angle, a, b, main sample index. */
    public final ArrayList<float[]> critterSpawns = new ArrayList<float[]>();

    public Track(TrackDef d) {
        this.def = d;
        worldW = d.worldW;
        worldH = d.worldH;
        hw = d.halfWidth;
        main = Path.loop(d.ctrl, d.startFrac, SPACING, hw);
        n = main.n;
        px = main.px;
        py = main.py;
        tx = main.tx;
        ty = main.ty;
        curv = main.curv;
        spacing = main.spacing;
        length = main.length;

        // shortcuts
        branches = new Branch[d.branches.size()];
        for (int b = 0; b < branches.length; b++) {
            TrackDef.BranchDef bd = d.branches.get(b);
            int from = wrap(Math.round(bd.fromFrac * n)), to = wrap(Math.round(bd.toFrac * n));
            float[] pts = new float[bd.pts.length + 8];
            pts[0] = px[wrap(from - 4)];
            pts[1] = py[wrap(from - 4)];
            pts[2] = px[from];
            pts[3] = py[from];
            System.arraycopy(bd.pts, 0, pts, 4, bd.pts.length);
            pts[pts.length - 4] = px[to];
            pts[pts.length - 3] = py[to];
            pts[pts.length - 2] = px[wrap(to + 4)];
            pts[pts.length - 1] = py[wrap(to + 4)];
            Path p = Path.open(pts, SPACING, hw * bd.width);
            branches[b] = new Branch(p, from, to, wrap(to - from), bd.aiChance);
        }

        // bridges and tunnels
        zMain = new float[n];
        walled = new boolean[n];
        for (int b = 0; b < d.bridges.size(); b++) {
            float[] br = d.bridges.get(b);
            int i0 = wrap(Math.round(br[0] * n)), count = wrap(Math.round(br[1] * n) - i0);
            float total = count * spacing, ramp = br[3];
            for (int k = 0; k <= count; k++) {
                float s = k * spacing;
                float up = smooth(M.clamp(s / ramp, 0, 1)), down = smooth(M.clamp((total - s) / ramp, 0, 1));
                int i = wrap(i0 + k);
                zMain[i] = Math.max(zMain[i], br[2] * up * down);
                if (zMain[i] > 1.5f) walled[i] = true;
            }
            bridgeRanges.add(new int[]{i0, count, Math.round(br[2])});
        }
        for (int t = 0; t < d.tunnels.size(); t++) {
            float[] tu = d.tunnels.get(t);
            int i0 = wrap(Math.round(tu[0] * n)), count = wrap(Math.round(tu[1] * n) - i0);
            for (int k = 0; k <= count; k++) walled[wrap(i0 + k)] = true;
            tunnelRanges.add(new int[]{i0, count, Math.round(tu[2])});
        }

        // ramps
        ramps = new Ramp[d.ramps.size()];
        for (int r = 0; r < ramps.length; r++) {
            float[] rd = d.ramps.get(r);
            int i = wrap(Math.round(rd[1] * n));
            float halfW = rd[4] > 0 ? rd[4] : hw + 6;
            ramps[r] = new Ramp((int) rd[0], offX(i, rd[2]), offY(i, rd[2]), tx[i], ty[i], rd[3], halfW, rd[5]);
        }

        // zones
        zones.addAll(d.zones);
        for (int z = 0; z < d.relZones.size(); z++) {
            float[] rz = d.relZones.get(z);
            int idx = wrap(Math.round(rz[1] * n));
            zones.add(new TrackDef.Zone((int) rz[0], offX(idx, rz[2]), offY(idx, rz[2]), rz[3], rz[4],
                    (float) Math.atan2(ty[idx], tx[idx])));
        }

        // distance field, zone field and surface grid
        gw = (int) Math.ceil(worldW / GRID) + 1;
        gh = (int) Math.ceil(worldH / GRID) + 1;
        grid = new byte[gw * gh];
        roadField = new float[gw * gh];
        zoneType = new byte[gw * gh];
        zoneVal = new float[gw * gh];
        java.util.Arrays.fill(roadField, FIELD);
        java.util.Arrays.fill(zoneVal, -100f);
        addPathToField(main);
        for (int b = 0; b < branches.length; b++) addPathToField(branches[b].path);
        for (int z = 0; z < zones.size(); z++) addZone(zones.get(z));
        for (int i = 0; i < grid.length; i++) {
            byte s = (byte) (roadField[i] < 0 ? ROAD : GROUND);
            if (zoneVal[i] > 0 && zoneType[i] != 0) s = zoneType[i];
            grid[i] = s;
        }

        // obstacles
        obstacles.addAll(d.obstacles);
        for (int i = 0; i < d.relObstacles.size(); i++) {
            TrackDef.RelObstacle ro = d.relObstacles.get(i);
            int idx = wrap(Math.round(ro.frac * n));
            float ox = offX(idx, ro.lateral), oy = offY(idx, ro.lateral);
            obstacles.add(ro.mass > 0 ? Obstacle.pushable(ro.kind, ox, oy, ro.size, ro.color, ro.mass)
                    : Obstacle.circle(ro.kind, ox, oy, ro.size, ro.color));
        }
        // hazards
        for (int i = 0; i < d.critters.size(); i++) {
            TrackDef.CritterDef cd = d.critters.get(i);
            float x = cd.x, y = cd.y, ang = 0;
            int idx = 0;
            if (cd.frac >= 0) {
                idx = wrap(Math.round(cd.frac * n));
                x = offX(idx, cd.lateral);
                y = offY(idx, cd.lateral);
                ang = (float) Math.atan2(ty[idx], tx[idx]);
            } else {
                idx = nearestGlobal(x, y);
                ang = (float) Math.atan2(ty[idx], tx[idx]);
            }
            critterSpawns.add(new float[]{cd.type, x, y, ang, cd.a, cd.b, idx});
        }
        addStructurePosts();
        if (d.autoBarriers) buildBarriers();
        int segCount = 0;
        for (int b = 0; b < barriers.size(); b++) segCount += barriers.get(b).length / 2 - 1;
        barrierSegCount = segCount;
        barrierSegs = new float[segCount * 4];
        int k = 0;
        for (int b = 0; b < barriers.size(); b++) {
            float[] p = barriers.get(b);
            for (int i = 0; i + 3 < p.length; i += 2) {
                barrierSegs[k++] = p[i];
                barrierSegs[k++] = p[i + 1];
                barrierSegs[k++] = p[i + 2];
                barrierSegs[k++] = p[i + 3];
            }
        }

        // pickups
        pickupX = new float[d.pickups.size()];
        pickupY = new float[d.pickups.size()];
        for (int i = 0; i < pickupX.length; i++) {
            float[] pk = d.pickups.get(i);
            int idx = wrap(Math.round(pk[0] * n));
            pickupX[i] = offX(idx, pk[1] * hw * 0.8f);
            pickupY[i] = offY(idx, pk[1] * hw * 0.8f);
        }

    }

    /** Posts for the beams of pendulum hazards and pillars under high bridge sections. */
    private void addStructurePosts() {
        int theme = def.theme;
        for (int i = 0; i < critterSpawns.size(); i++) {
            float[] cs = critterSpawns.get(i);
            int type = (int) cs[0];
            if (type != Critter.SWING && type != Critter.WRECKER && type != Critter.SCYTHE) continue;
            float span = Scenery.beamSpan(this);
            float ax = -M.sin(cs[3]), ay = M.cos(cs[3]);
            int col = type == Critter.WRECKER ? 0xFFF9A825 : (type == Critter.SCYTHE ? 0xFF3B3029 : 0xFF7A5634);
            for (int s = -1; s <= 1; s += 2) {
                obstacles.add(Obstacle.boxH(Obstacle.PILLAR, cs[1] + ax * span * s, cs[2] + ay * span * s, 6, 6,
                        CritterPainter.BEAM_Z, col));
            }
        }
        int col = theme == TrackDef.THEME_POND || theme == TrackDef.THEME_FARM ? 0xFF6B4A30
                : (theme == TrackDef.THEME_HAUNT ? 0xFF4A3E34 : 0xFFA8A49A);
        for (int b = 0; b < bridgeRanges.size(); b++) {
            int[] rg = bridgeRanges.get(b);
            for (int k = 3; k < rg[1] - 2; k += 5) {
                int i = wrap(rg[0] + k);
                if (zMain[i] < 26) continue;
                for (int s = -1; s <= 1; s += 2) {
                    float lat = s * (hw + 2);
                    float x = offX(i, lat), y = offY(i, lat);
                    if (distToOtherRoad(x, y, i, 24) < 16) continue;
                    obstacles.add(Obstacle.boxH(Obstacle.PILLAR, x, y, 7, 7, zMain[i] - 9, col));
                }
            }
        }
    }

    /** Distance from (x, y) to the edge of any road except the main track near sample skip. */
    public float distToOtherRoad(float x, float y, int skip, int window) {
        float best = 1e9f;
        for (int i = 0; i < n; i++) {
            int dd = Math.abs(i - skip);
            dd = Math.min(dd, n - dd);
            if (dd <= window) continue;
            best = Math.min(best, M.len(px[i] - x, py[i] - y) - hw);
        }
        for (int b = 0; b < branches.length; b++) {
            Path p = branches[b].path;
            for (int i = 0; i < p.n; i++) best = Math.min(best, M.len(p.px[i] - x, p.py[i] - y) - p.hw);
        }
        return best;
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    private void addPathToField(Path p) {
        int segs = p.closed ? p.n : p.n - 1;
        float reach = p.hw + FIELD;
        for (int i = 0; i < segs; i++) {
            int j = p.idx(i + 1);
            float x1 = p.px[i], y1 = p.py[i], x2 = p.px[j], y2 = p.py[j];
            int c0 = Math.max(0, (int) ((Math.min(x1, x2) - reach) / GRID));
            int c1 = Math.min(gw - 1, (int) ((Math.max(x1, x2) + reach) / GRID) + 1);
            int r0 = Math.max(0, (int) ((Math.min(y1, y2) - reach) / GRID));
            int r1 = Math.min(gh - 1, (int) ((Math.max(y1, y2) + reach) / GRID) + 1);
            for (int r = r0; r <= r1; r++) {
                for (int c = c0; c <= c1; c++) {
                    float d = M.sqrt(segDistSq(c * GRID, r * GRID, x1, y1, x2, y2)) - p.hw;
                    int o = r * gw + c;
                    if (d < roadField[o]) roadField[o] = d;
                }
            }
        }
    }

    private void addZone(TrackDef.Zone z) {
        float ext = Math.max(z.rx, z.ry) + 60;
        int c0 = Math.max(0, (int) ((z.cx - ext) / GRID)), c1 = Math.min(gw - 1, (int) ((z.cx + ext) / GRID) + 1);
        int r0 = Math.max(0, (int) ((z.cy - ext) / GRID)), r1 = Math.min(gh - 1, (int) ((z.cy + ext) / GRID) + 1);
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                float v = z.dist(c * GRID, r * GRID);
                if (v < -40f) continue;
                int o = r * gw + c;
                if (v > zoneVal[o]) {
                    zoneType[o] = (byte) z.type;
                    zoneVal[o] = v;
                }
            }
        }
    }

    private void buildBarriers() {
        float[] sm = new float[n];
        for (int i = 0; i < n; i++) {
            float s = 0;
            for (int k = -4; k <= 4; k++) s += curv[wrap(i + k)];
            sm[i] = s / 9f;
        }
        int[] side = new int[n];
        final float thresh = 1f / 520f;
        for (int i = 0; i < n; i++) {
            if (Math.abs(sm[i]) > thresh) side[i] = sm[i] > 0 ? -1 : 1;
        }
        int[] dil = new int[n];
        final int ext = 7;
        for (int i = 0; i < n; i++) {
            if (side[i] == 0) continue;
            for (int k = -ext; k <= ext; k++) {
                int j = wrap(i + k);
                if (dil[j] == 0) dil[j] = side[i];
            }
        }
        int start = -1;
        for (int i = 0; i < n; i++) {
            if (dil[i] == 0) {
                start = i;
                break;
            }
        }
        if (start < 0) return;
        float off = hw + BARRIER_GAP;
        ArrayList<Float> run = new ArrayList<Float>();
        int runSide = 0;
        for (int s = 1; s <= n; s++) {
            int i = wrap(start + s);
            int sd = dil[i];
            boolean ok = sd != 0 && !walled[i] && zMain[i] < 1f;
            float bx = 0, by = 0;
            if (ok) {
                bx = px[i] - ty[i] * off * sd;
                by = py[i] + tx[i] * off * sd;
                ok = barrierSpotFree(bx, by);
            }
            if (!ok || sd != runSide) {
                flushRun(run);
                runSide = ok ? sd : 0;
            }
            if (ok) {
                run.add(bx);
                run.add(by);
            }
        }
        flushRun(run);
    }

    private void flushRun(ArrayList<Float> run) {
        if (run.size() >= 8) {
            float[] p = new float[run.size()];
            for (int i = 0; i < p.length; i++) p[i] = run.get(i);
            barriers.add(p);
        }
        run.clear();
    }

    private boolean barrierSpotFree(float x, float y) {
        float clear = BARRIER_R + 28f;
        if (x < WALL + clear || y < WALL + clear || x > worldW - WALL - clear || y > worldH - WALL - clear) return false;
        if (roadDist(x, y) < clear) return false;
        for (float ox = -clear; ox <= clear; ox += GRID) {
            for (float oy = -clear; oy <= clear; oy += GRID) {
                if (ox * ox + oy * oy > clear * clear) continue;
                if (surfaceAt(x + ox, y + oy) != GROUND) return false;
            }
        }
        for (int i = 0; i < obstacles.size(); i++) {
            Obstacle o = obstacles.get(i);
            // posts of the swing frames stand just behind the barrier line: no gap to get stuck in
            if (o.kind == Obstacle.PILLAR && M.len(o.x - x, o.y - y) > o.extent() + BARRIER_R - 4f) continue;
            if (M.len(o.x - x, o.y - y) < o.extent() + clear) return false;
        }
        for (int i = 0; i < ramps.length; i++) {
            if (M.len(ramps[i].x - x, ramps[i].y - y) < ramps[i].len + 60) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ queries

    /** Start grid position (x, y, angle) of a slot; slot 0 is pole position. */
    public void gridSlot(int slot, float[] out) {
        float back = 70f + slot * 66f;
        float lat = (slot % 2 == 0 ? -1f : 1f) * hw * 0.42f;
        int i = wrap(-Math.round(back / spacing));
        out[0] = px[i] - ty[i] * lat;
        out[1] = py[i] + tx[i] * lat;
        out[2] = (float) Math.atan2(ty[i], tx[i]);
    }

    public float offX(int i, float d) {
        return px[i] - ty[i] * d;
    }

    public float offY(int i, float d) {
        return py[i] + tx[i] * d;
    }

    public int wrap(int i) {
        i %= n;
        return i < 0 ? i + n : i;
    }

    public int surfaceAt(float x, float y) {
        int c = Math.round(x / GRID), r = Math.round(y / GRID);
        if (c < 0 || r < 0 || c >= gw || r >= gh) return GROUND;
        return grid[r * gw + c];
    }

    private static float bilinear(float[] f, int gw, int gh, float x, float y, float outside) {
        float fx = x / GRID, fy = y / GRID;
        int c = (int) Math.floor(fx), r = (int) Math.floor(fy);
        if (c < 0 || r < 0 || c >= gw - 1 || r >= gh - 1) return outside;
        float ax = fx - c, ay = fy - r;
        int o = r * gw + c;
        float a = f[o] + (f[o + 1] - f[o]) * ax;
        float b = f[o + gw] + (f[o + gw + 1] - f[o + gw]) * ax;
        return a + (b - a) * ay;
    }

    /** Distance to the nearest road edge (negative on the road), smooth. */
    public float roadDist(float x, float y) {
        return bilinear(roadField, gw, gh, x, y, FIELD);
    }

    /** Height of the ramps at a point. */
    public float rampHeight(float x, float y) {
        float h = 0;
        for (int i = 0; i < ramps.length; i++) {
            Ramp r = ramps[i];
            if (Math.abs(x - r.x) > r.len + r.halfW || Math.abs(y - r.y) > r.len + r.halfW) continue;
            float v = r.heightAt(x, y);
            if (v > h) h = v;
        }
        return h;
    }

    /** Road surface height of the main track near sample idx (bridges). */
    public float bridgeHeight(int idx, float x, float y) {
        float z0 = zMain[idx];
        float a = along(idx, x, y);
        int j = wrap(idx + (a >= 0 ? 1 : -1));
        return M.lerp(z0, zMain[j], M.clamp(Math.abs(a) / spacing, 0, 1));
    }

    public int nearestLocal(float x, float y, int hint, int window) {
        return main.nearestLocal(x, y, hint, window);
    }

    public int nearestGlobal(float x, float y) {
        return main.nearestGlobal(x, y);
    }

    public float distSq(int i, float x, float y) {
        return main.distSq(i, x, y);
    }

    public float lateral(int i, float x, float y) {
        return main.lateral(i, x, y);
    }

    public float along(int i, float x, float y) {
        return main.along(i, x, y);
    }

    /** Main track index a shortcut sample corresponds to (for lap counting). */
    public int branchToMain(int b, int j) {
        Branch br = branches[b];
        return wrap(br.from + Math.round(br.span * j / (float) Math.max(1, br.path.n - 1)));
    }

    public int sectorStart(int k) {
        return (k % SECTORS) * n / SECTORS;
    }

    public int sectorOf(int idx) {
        return Math.min(SECTORS - 1, idx * SECTORS / n);
    }

    public static float segDistSq(float qx, float qy, float x1, float y1, float x2, float y2) {
        float vx = x2 - x1, vy = y2 - y1;
        float l2 = vx * vx + vy * vy;
        float t = l2 > 0 ? M.clamp(((qx - x1) * vx + (qy - y1) * vy) / l2, 0, 1) : 0;
        float cxp = x1 + vx * t - qx, cyp = y1 + vy * t - qy;
        return cxp * cxp + cyp * cyp;
    }

    public float maxCurvAhead(int from, int count) {
        float m = 0;
        for (int k = 0; k < count; k++) {
            float c = Math.abs(curv[wrap(from + k)]);
            if (c > m) m = c;
        }
        return m;
    }

    /** True if main sample i lies inside a tunnel. */
    public int tunnelAt(int i) {
        for (int t = 0; t < tunnelRanges.size(); t++) {
            int[] tr = tunnelRanges.get(t);
            if (wrap(i - tr[0]) <= tr[1]) return t;
        }
        return -1;
    }
}
