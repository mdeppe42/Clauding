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
    /** Deep loose gravel: very slow, a turbo carries a car through. */
    public static final int GRAVEL = 9;

    public static final float SPACING = 16f;
    public static final int GRID = 8;
    public static final int SECTORS = 8;
    /** Bridge decks above this height leave the ground corridor below free. */
    public static final float DECK_CLEAR = 18f;
    public static final float WALL = 24f;
    /** Range of the road distance field beyond the road edge. */
    public static final float FIELD = 160f;

    public final TrackDef def;
    public final Path main;
    public final int n;
    public final float[] px, py, tx, ty, curv;
    public final float spacing, length, hw;
    /** Half width of the main road at each sample (wide stretches and bottlenecks). */
    public final float[] hws;
    public final float worldW, worldH;

    /** Height of the road surface at each main sample (bridges). */
    public final float[] zMain;
    /** Samples with side walls (bridge railings, tunnel walls). */
    public final boolean[] walled;
    /** Bridge ranges: first sample, sample count, max height. */
    public final ArrayList<int[]> bridgeRanges = new ArrayList<int[]>();
    /** Tunnel ranges: first sample, sample count, style. */
    public final ArrayList<int[]> tunnelRanges = new ArrayList<int[]>();
    /** Samples in the open gap of a jump (no deck: the car flies over another road). */
    public final boolean[] gap;
    /** Samples on the solid earth ramps of a jump (no pillars, the sides reach down to the ground). */
    public final boolean[] solid;
    /** Height to fly at over each sample: the road surface, over a gap the line from lip to landing. */
    public final float[] zFly;
    /** Jumps: first sample, lip, landing top, last sample, lip height, landing height. */
    public final ArrayList<int[]> jumpRanges = new ArrayList<int[]>();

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
    /** Half width of the road each cell of the distance field belongs to. */
    public final float[] widthField;
    /** Nearest main sample of each cell when the main loop is the nearest road there, else -1. */
    public final int[] sampleField;
    /** Zone type and value (1 center, 0 rim, negative outside) per grid cell, for rendering. */
    public final byte[] zoneType;
    public final float[] zoneVal;

    /** A wall along a road edge: polyline, style and arc length at each point. */
    public static final class Wall {
        public final float[] pts, arc;
        public final int style;

        Wall(float[] pts, int style) {
            this.pts = pts;
            this.style = style;
            int np = pts.length / 2;
            arc = new float[np];
            for (int i = 1; i < np; i++) {
                arc[i] = arc[i - 1] + M.len(pts[i * 2] - pts[i * 2 - 2], pts[i * 2 + 1] - pts[i * 2 - 1]);
            }
        }
    }

    public final ArrayList<Wall> barriers = new ArrayList<Wall>();
    /** Distance of the wall faces beyond the road edge. */
    public final float margin;
    /** Distance to the edge of the drivable corridors (roads at ground level and open areas). */
    private final float[] wallField;

    public final float[] pickupX, pickupY;
    /** Distance to the main loop alone (hidden shortcuts are painted from the difference to the road field). */
    public final float[] mainField;
    public final ArrayList<TrackDef.Zone> zones = new ArrayList<TrackDef.Zone>();
    public final ArrayList<Obstacle> obstacles = new ArrayList<Obstacle>();
    /** Hazard spawns: type, x, y, track angle, a, b, main sample index. */
    public final ArrayList<float[]> critterSpawns = new ArrayList<float[]>();

    public Track(TrackDef d) {
        this.def = d;
        worldW = d.worldW;
        worldH = d.worldH;
        hw = d.halfWidth;
        margin = d.wallMargin;
        main = Path.loop(d.ctrl, d.startFrac, SPACING, hw);
        main.widths(d.widths);
        hws = main.w;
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
        gap = new boolean[n];
        solid = new boolean[n];
        for (int jp = 0; jp < d.jumps.size(); jp++) {
            float[] jd = d.jumps.get(jp);
            int i0 = wrap(Math.round(jd[0] * n));
            int lip = wrap(Math.round(jd[1] * n) - i0), land = wrap(Math.round(jd[2] * n) - i0);
            int count = wrap(Math.round(jd[3] * n) - i0);
            if (lip < 2 || land <= lip || count <= land + 1) continue;
            float lipZ = jd[4], landZ = jd[5];
            for (int k = 0; k <= count; k++) {
                int i = wrap(i0 + k);
                float z;
                if (k <= lip) {
                    // take-off: steepest at the lip, so the car leaves it climbing
                    float f = k / (float) lip;
                    z = lipZ * f * (0.45f + 0.55f * f);
                } else if (k < land) {
                    z = 0;
                    gap[i] = true;
                } else {
                    float f = (k - land) / (float) (count - land);
                    z = landZ * (1 - smooth(f));
                }
                zMain[i] = Math.max(zMain[i], z);
                solid[i] = true;
                if (zMain[i] > 1.5f) walled[i] = true;
            }
            bridgeRanges.add(new int[]{i0, count, Math.round(Math.max(lipZ, landZ))});
            jumpRanges.add(new int[]{i0, wrap(i0 + lip), wrap(i0 + land), wrap(i0 + count), Math.round(lipZ),
                    Math.round(landZ)});
        }
        zFly = zMain.clone();
        for (int k = 0; k < jumpRanges.size(); k++) {
            int[] jr = jumpRanges.get(k);
            int span = wrap(jr[2] - jr[1]);
            for (int q = 1; q < span; q++) zFly[wrap(jr[1] + q)] = M.lerp(jr[4], jr[5], q / (float) span);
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
            float halfW = rd[4] > 0 ? rd[4] * hws[i] / hw : hws[i] + 6;
            float rl = latAt(i, rd[2]);
            ramps[r] = new Ramp((int) rd[0], offX(i, rl), offY(i, rl), tx[i], ty[i], rd[3], halfW, rd[5]);
        }

        // zones
        zones.addAll(d.zones);
        for (int z = 0; z < d.relZones.size(); z++) {
            float[] rz = d.relZones.get(z);
            int idx = wrap(Math.round(rz[1] * n));
            float zl = latAt(idx, rz[2]);
            zones.add(new TrackDef.Zone((int) rz[0], offX(idx, zl), offY(idx, zl), rz[3], rz[4],
                    (float) Math.atan2(ty[idx], tx[idx])));
        }

        // distance field, zone field and surface grid
        gw = (int) Math.ceil(worldW / GRID) + 1;
        gh = (int) Math.ceil(worldH / GRID) + 1;
        grid = new byte[gw * gh];
        roadField = new float[gw * gh];
        widthField = new float[gw * gh];
        java.util.Arrays.fill(widthField, hw);
        sampleField = new int[gw * gh];
        java.util.Arrays.fill(sampleField, -1);
        zoneType = new byte[gw * gh];
        zoneVal = new float[gw * gh];
        java.util.Arrays.fill(roadField, FIELD);
        java.util.Arrays.fill(zoneVal, -100f);
        wallField = new float[gw * gh];
        java.util.Arrays.fill(wallField, FIELD);
        addPathToField(roadField, main, false);
        addPathToField(wallField, main, true);
        if (d.hiddenShortcuts && d.branches.size() > 0) {
            mainField = new float[gw * gh];
            java.util.Arrays.fill(mainField, FIELD);
            addPathToField(mainField, main, false);
        } else {
            mainField = null;
        }
        for (int b = 0; b < branches.length; b++) {
            addPathToField(roadField, branches[b].path, false);
            addPathToField(wallField, branches[b].path, false);
        }
        for (int a = 0; a < d.openAreas.size(); a++) addOpenArea(d.openAreas.get(a));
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
            float ol = latAt(idx, ro.lateral);
            float ox = offX(idx, ol), oy = offY(idx, ol);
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
                float cl = latAt(idx, cd.lateral);
                x = offX(idx, cl);
                y = offY(idx, cl);
                ang = (float) Math.atan2(ty[idx], tx[idx]);
            } else {
                idx = nearestGlobal(x, y);
                ang = (float) Math.atan2(ty[idx], tx[idx]);
            }
            float amp = cd.a;
            if (cd.type == Critter.SWING || cd.type == Critter.WRECKER || cd.type == Critter.SCYTHE) {
                // a pendulum sweeps the road where it hangs, not farther: narrow sections shorten the swing
                amp = Math.min(amp, hwAt(idx) + 10);
            }
            critterSpawns.add(new float[]{cd.type, x, y, ang, amp, cd.b, idx});
        }
        addStructurePosts();
        buildWalls();

        // pickups
        pickupX = new float[d.pickups.size()];
        pickupY = new float[d.pickups.size()];
        for (int i = 0; i < pickupX.length; i++) {
            float[] pk = d.pickups.get(i);
            int idx = wrap(Math.round(pk[0] * n));
            pickupX[i] = offX(idx, pk[1] * hws[idx] * 0.8f);
            pickupY[i] = offY(idx, pk[1] * hws[idx] * 0.8f);
        }

    }

    /** Posts for the beams of pendulum hazards and pillars under high bridge sections. */
    private void addStructurePosts() {
        int theme = def.theme;
        for (int i = 0; i < critterSpawns.size(); i++) {
            float[] cs = critterSpawns.get(i);
            int type = (int) cs[0];
            if (type != Critter.SWING && type != Critter.WRECKER && type != Critter.SCYTHE) continue;
            float span = Scenery.beamSpan(this, cs);
            float ax = -M.sin(cs[3]), ay = M.cos(cs[3]);
            int col = type == Critter.WRECKER ? 0xFFF9A825 : (type == Critter.SCYTHE ? 0xFF3B3029 : 0xFF7A5634);
            for (int s = -1; s <= 1; s += 2) {
                obstacles.add(Obstacle.boxH(Obstacle.PILLAR, cs[1] + ax * span * s, cs[2] + ay * span * s, 6, 6,
                        CritterPainter.BEAM_Z, col));
            }
        }
        int col = theme == TrackDef.THEME_POND || theme == TrackDef.THEME_FARM ? 0xFF6B4A30
                : (theme == TrackDef.THEME_HAUNT ? 0xFF4A3E34 : (theme == TrackDef.THEME_ARENA ? 0xFF5A4636 : 0xFFA8A49A));
        for (int b = 0; b < bridgeRanges.size(); b++) {
            int[] rg = bridgeRanges.get(b);
            for (int k = 3; k < rg[1] - 2; k += 5) {
                int i = wrap(rg[0] + k);
                if (zMain[i] < 26 || solid[i]) continue;
                for (int s = -1; s <= 1; s += 2) {
                    float lat = s * (hws[i] + 2);
                    float x = offX(i, lat), y = offY(i, lat);
                    if (distToOtherRoad(x, y, i, 24) < margin + 24) continue;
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
            best = Math.min(best, M.len(px[i] - x, py[i] - y) - hws[i]);
        }
        for (int b = 0; b < branches.length; b++) {
            Path p = branches[b].path;
            for (int i = 0; i < p.n; i++) best = Math.min(best, M.len(p.px[i] - x, p.py[i] - y) - p.w[i]);
        }
        return best;
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    private void addPathToField(float[] field, Path p, boolean skipDecks) {
        int segs = p.closed ? p.n : p.n - 1;
        float reach = p.maxW + FIELD;
        boolean road = field == roadField;
        for (int i = 0; i < segs; i++) {
            int j = p.idx(i + 1);
            if (skipDecks && (Math.max(zMain[i], zMain[j]) > DECK_CLEAR || gap[i] || gap[j])) continue;
            float x1 = p.px[i], y1 = p.py[i], x2 = p.px[j], y2 = p.py[j];
            float w = (p.w[i] + p.w[j]) * 0.5f;
            int c0 = Math.max(0, (int) ((Math.min(x1, x2) - reach) / GRID));
            int c1 = Math.min(gw - 1, (int) ((Math.max(x1, x2) + reach) / GRID) + 1);
            int r0 = Math.max(0, (int) ((Math.min(y1, y2) - reach) / GRID));
            int r1 = Math.min(gh - 1, (int) ((Math.max(y1, y2) + reach) / GRID) + 1);
            for (int r = r0; r <= r1; r++) {
                for (int c = c0; c <= c1; c++) {
                    float d = M.sqrt(segDistSq(c * GRID, r * GRID, x1, y1, x2, y2)) - w;
                    int o = r * gw + c;
                    if (d < field[o]) {
                        field[o] = d;
                        if (road) {
                            widthField[o] = w;
                            sampleField[o] = p == main ? i : -1;
                        }
                    }
                }
            }
        }
    }

    private void addOpenArea(TrackDef.Zone z) {
        float ext = Math.max(z.rx, z.ry) + FIELD;
        int c0 = Math.max(0, (int) ((z.cx - ext) / GRID)), c1 = Math.min(gw - 1, (int) ((z.cx + ext) / GRID) + 1);
        int r0 = Math.max(0, (int) ((z.cy - ext) / GRID)), r1 = Math.min(gh - 1, (int) ((z.cy + ext) / GRID) + 1);
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                float v = -z.dist(c * GRID, r * GRID);
                int o = r * gw + c;
                if (v < wallField[o]) wallField[o] = v;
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

    /** Wall style for sample i of path pi (0 = main loop) on side s. */
    private int wallStyle(int pi, int i, int s, int def0) {
        if (pi > 0) return def.branchWall >= 0 ? def.branchWall : def0;
        float f = i / (float) n;
        int st = def0;
        for (int k = 0; k < def.borderStyles.size(); k++) {
            float[] b = def.borderStyles.get(k);
            if (b[2] != 0 && b[2] != s) continue;
            float span = b[1] - b[0];
            if (span < 0) span += 1;
            float rel = f - b[0];
            if (rel < 0) rel += 1;
            if (rel <= span) st = (int) b[3];
        }
        return st;
    }

    /**
     * Walls on both sides of every road, with their face at the margin beyond the road edge. Parts that
     * would reach into another corridor are left out, and a wall that would double one already built
     * next to it is dropped.
     */
    private void buildWalls() {
        int def0 = Theme.of(def.theme).barrier;
        float[] placed = new float[256];
        int placedN = 0;
        for (int pi = 0; pi <= branches.length; pi++) {
            Path p = pi == 0 ? main : branches[pi - 1].path;
            for (int s = -1; s <= 1; s += 2) {
                ArrayList<float[]> runs = new ArrayList<float[]>();
                ArrayList<Integer> runStyles = new ArrayList<Integer>();
                ArrayList<Integer> runStart = new ArrayList<Integer>();
                FloatList run = new FloatList();
                int runSt = -1, first = -1;
                int mine0 = placedN;
                for (int i = 0; i < p.n; i++) {
                    int st = wallStyle(pi, i, s, def0);
                    float half = WallPainter.half(st);
                    float off = p.w[i] + margin + half;
                    float x = p.px[i] - p.ty[i] * off * s, y = p.py[i] + p.tx[i] * off * s;
                    boolean ok = pi > 0 || (!walled[i] && zMain[i] < 1f && !gap[i]);
                    if (ok) ok = x > WALL + half && y > WALL + half && x < worldW - WALL - half && y < worldH - WALL - half;
                    if (ok) ok = wallDist(x, y) >= margin + half - 1.5f;
                    if (ok) {
                        float lim = half * 1.8f + 2f;
                        for (int k = 0; k < mine0 && ok; k += 2) {
                            float dx = placed[k] - x, dy = placed[k + 1] - y;
                            if (dx * dx + dy * dy < lim * lim) ok = false;
                        }
                    }
                    if (!ok || st != runSt) {
                        if (run.size >= 4) {
                            runs.add(run.toArray());
                            runStyles.add(runSt);
                            runStart.add(first);
                        }
                        run.size = 0;
                        runSt = st;
                        first = i;
                    }
                    if (ok) {
                        if (run.size == 0) first = i;
                        run.add(x);
                        run.add(y);
                        if (placedN + 2 > placed.length) placed = java.util.Arrays.copyOf(placed, placed.length * 2);
                        placed[placedN++] = x;
                        placed[placedN++] = y;
                    }
                }
                int lastStart = first;
                float[] tail = run.size >= 4 ? run.toArray() : null;
                // a closed loop: join the last run onto the first when they meet at the start
                if (p.closed && tail != null && !runs.isEmpty() && runStart.get(0) == 0 && runStyles.get(0) == runSt
                        && lastStart + tail.length / 2 == p.n) {
                    float[] head = runs.get(0);
                    float[] joined = new float[tail.length + head.length];
                    System.arraycopy(tail, 0, joined, 0, tail.length);
                    System.arraycopy(head, 0, joined, tail.length, head.length);
                    runs.set(0, joined);
                    tail = null;
                } else if (p.closed && tail != null && runs.isEmpty() && tail.length / 2 == p.n) {
                    // the whole loop: close it
                    float[] closed = java.util.Arrays.copyOf(tail, tail.length + 2);
                    closed[tail.length] = tail[0];
                    closed[tail.length + 1] = tail[1];
                    tail = closed;
                }
                if (tail != null) {
                    runs.add(tail);
                    runStyles.add(runSt);
                }
                for (int r = 0; r < runs.size(); r++) barriers.add(new Wall(runs.get(r), runStyles.get(r)));
            }
        }
    }

    /** Small growable float list. */
    private static final class FloatList {
        float[] a = new float[64];
        int size;

        void add(float v) {
            if (size == a.length) a = java.util.Arrays.copyOf(a, size * 2);
            a[size++] = v;
        }

        float[] toArray() {
            return java.util.Arrays.copyOf(a, size);
        }
    }

    // ------------------------------------------------------------------ queries

    /** Start grid position (x, y, angle) of a slot; slot 0 is pole position. */
    public void gridSlot(int slot, float[] out) {
        float back = 70f + slot * 66f;
        int i = wrap(-Math.round(back / spacing));
        float lat = (slot % 2 == 0 ? -1f : 1f) * hws[i] * 0.42f;
        out[0] = px[i] - ty[i] * lat;
        out[1] = py[i] + tx[i] * lat;
        out[2] = (float) Math.atan2(ty[i], tx[i]);
    }

    public float offX(int i, float d) {
        return px[i] - ty[i] * d;
    }

    /** Widest half width of the main road from sample i0 over count samples. */
    public float maxHw(int i0, int count) {
        float m = 0;
        for (int k = 0; k <= count; k++) m = Math.max(m, hws[wrap(i0 + k)]);
        return m;
    }

    /** Half width of the main road at sample i. */
    public float hwAt(int i) {
        return hws[i];
    }

    /**
     * Turns a lateral offset given for the normal width into one for the local width at sample i:
     * inside the road it scales, beside the road it keeps its distance from the edge.
     */
    public float latAt(int i, float lat) {
        float w = hws[i];
        if (Math.abs(lat) <= hw) return lat * w / hw;
        return lat + Math.signum(lat) * (w - hw);
    }

    /** Nearest main sample to (x, y) if the main loop is the nearest road there, else -1. */
    public int sampleNear(float x, float y) {
        int c = M.clamp(Math.round(x / GRID), 0, gw - 1), r = M.clamp(Math.round(y / GRID), 0, gh - 1);
        return sampleField[r * gw + c];
    }

    /** Half width of the road nearest to (x, y) (from the distance field). */
    public float widthNear(float x, float y) {
        int c = M.clamp(Math.round(x / GRID), 0, gw - 1), r = M.clamp(Math.round(y / GRID), 0, gh - 1);
        return widthField[r * gw + c];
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

    /** Distance to the main loop's edge (only with hidden shortcuts, else the road distance). */
    public float mainDist(float x, float y) {
        return mainField == null ? roadDist(x, y) : bilinear(mainField, gw, gh, x, y, FIELD);
    }

    /** Distance to the edge of the drivable corridor at ground level (negative inside the roads). */
    public float wallDist(float x, float y) {
        return bilinear(wallField, gw, gh, x, y, FIELD);
    }

    /** Direction away from the corridor at (x, y), normalized, into out[0], out[1]. */
    public void wallNormal(float x, float y, float[] out) {
        float e = 3f;
        float gx = wallDist(x + e, y) - wallDist(x - e, y), gy = wallDist(x, y + e) - wallDist(x, y - e);
        float l = M.len(gx, gy);
        if (l < 1e-4f) {
            int i = nearestGlobal(x, y);
            gx = x - px[i];
            gy = y - py[i];
            l = Math.max(1e-4f, M.len(gx, gy));
        }
        out[0] = gx / l;
        out[1] = gy / l;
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
        if (gap[idx]) return 0;
        float a = along(idx, x, y);
        int j = wrap(idx + (a >= 0 ? 1 : -1));
        // the edge of a jump ramp is a sharp lip, not a slope down into the gap
        if (gap[j]) return z0;
        return M.lerp(z0, zMain[j], M.clamp(Math.abs(a) / spacing, 0, 1));
    }

    /** The jump whose ramps or gap contain main sample i, or -1. */
    public int jumpAt(int i) {
        for (int k = 0; k < jumpRanges.size(); k++) {
            int[] jr = jumpRanges.get(k);
            if (wrap(i - jr[0]) <= wrap(jr[3] - jr[0])) return k;
        }
        return -1;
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
