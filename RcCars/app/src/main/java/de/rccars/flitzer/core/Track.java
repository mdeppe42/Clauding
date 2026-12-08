package de.rccars.flitzer.core;

import java.util.ArrayList;

/**
 * Built geometry of a track: the centerline resampled at even spacing, a coarse
 * surface grid, barrier walls on the outside of corners and pickup positions.
 */
public final class Track {
    public static final int GROUND = 0;
    public static final int ROAD = 1;
    public static final int OIL = 3;
    public static final int WATER = 4;

    public static final float SPACING = 16f;
    public static final int GRID = 8;
    public static final int SECTORS = 8;
    /** Distance of the corner barriers from the road edge. */
    public static final float BARRIER_GAP = 46f;
    public static final float BARRIER_R = 9f;
    /** Thickness of the room walls at the world border. */
    public static final float WALL = 24f;

    public final TrackDef def;
    public final int n;
    public final float[] px, py, tx, ty, curv;
    public final float spacing, length, hw;
    public final float worldW, worldH;

    public final int gw, gh;
    private final byte[] grid;

    /** Barrier polylines (x,y pairs) on the outside of corners. */
    public final ArrayList<float[]> barriers = new ArrayList<float[]>();
    /** Flat list of barrier segments x1,y1,x2,y2 for collisions. */
    public final float[] barrierSegs;
    public final int barrierSegCount;

    public final float[] pickupX, pickupY;
    /** All surface zones (type, cx, cy, rx, ry), absolute and track-relative ones. */
    public final ArrayList<float[]> zones = new ArrayList<float[]>();
    /** All obstacles: absolute ones from the definition plus those placed relative to the track. */
    public final ArrayList<Obstacle> obstacles = new ArrayList<Obstacle>();

    public Track(TrackDef d) {
        this.def = d;
        this.worldW = d.worldW;
        this.worldH = d.worldH;
        this.hw = d.halfWidth;

        // 1) densely sample a closed centripetal Catmull-Rom spline
        int nc = d.ctrl.length / 2;
        final int sub = 48;
        int dn = nc * sub;
        float[] dx = new float[dn + 1], dy = new float[dn + 1];
        for (int i = 0; i < nc; i++) {
            float x0 = cx(d, i - 1), y0 = cy(d, i - 1), x1 = cx(d, i), y1 = cy(d, i);
            float x2 = cx(d, i + 1), y2 = cy(d, i + 1), x3 = cx(d, i + 2), y3 = cy(d, i + 2);
            float t0 = 0;
            float t1 = t0 + (float) Math.pow(M.len(x1 - x0, y1 - y0), 0.5);
            float t2 = t1 + (float) Math.pow(M.len(x2 - x1, y2 - y1), 0.5);
            float t3 = t2 + (float) Math.pow(M.len(x3 - x2, y3 - y2), 0.5);
            for (int k = 0; k < sub; k++) {
                float t = t1 + (t2 - t1) * k / sub;
                float a1x = ((t1 - t) * x0 + (t - t0) * x1) / (t1 - t0), a1y = ((t1 - t) * y0 + (t - t0) * y1) / (t1 - t0);
                float a2x = ((t2 - t) * x1 + (t - t1) * x2) / (t2 - t1), a2y = ((t2 - t) * y1 + (t - t1) * y2) / (t2 - t1);
                float a3x = ((t3 - t) * x2 + (t - t2) * x3) / (t3 - t2), a3y = ((t3 - t) * y2 + (t - t2) * y3) / (t3 - t2);
                float b1x = ((t2 - t) * a1x + (t - t0) * a2x) / (t2 - t0), b1y = ((t2 - t) * a1y + (t - t0) * a2y) / (t2 - t0);
                float b2x = ((t3 - t) * a2x + (t - t1) * a3x) / (t3 - t1), b2y = ((t3 - t) * a2y + (t - t1) * a3y) / (t3 - t1);
                dx[i * sub + k] = ((t2 - t) * b1x + (t - t1) * b2x) / (t2 - t1);
                dy[i * sub + k] = ((t2 - t) * b1y + (t - t1) * b2y) / (t2 - t1);
            }
        }
        dx[dn] = dx[0];
        dy[dn] = dy[0];
        float[] cum = new float[dn + 1];
        for (int i = 1; i <= dn; i++) cum[i] = cum[i - 1] + M.len(dx[i] - dx[i - 1], dy[i] - dy[i - 1]);
        float total = cum[dn];

        // 2) resample at even spacing, starting at the start line
        n = Math.max(16, Math.round(total / SPACING));
        spacing = total / n;
        length = total;
        px = new float[n];
        py = new float[n];
        int seg = 0;
        float start = d.startFrac * total;
        for (int i = 0; i < n; i++) {
            float s = (start + i * spacing) % total;
            if (i == 0 || s < cum[seg]) seg = 0;
            while (seg < dn - 1 && cum[seg + 1] < s) seg++;
            float segLen = cum[seg + 1] - cum[seg];
            float f = segLen > 0 ? (s - cum[seg]) / segLen : 0;
            px[i] = M.lerp(dx[seg], dx[seg + 1], f);
            py[i] = M.lerp(dy[seg], dy[seg + 1], f);
        }

        // 3) tangents and signed curvature (positive = right turn on screen)
        tx = new float[n];
        ty = new float[n];
        curv = new float[n];
        for (int i = 0; i < n; i++) {
            float ax = px[wrap(i + 1)] - px[wrap(i - 1)], ay = py[wrap(i + 1)] - py[wrap(i - 1)];
            float l = M.len(ax, ay);
            tx[i] = ax / l;
            ty[i] = ay / l;
        }
        for (int i = 0; i < n; i++) {
            float a0 = (float) Math.atan2(ty[wrap(i - 1)], tx[wrap(i - 1)]);
            float a1 = (float) Math.atan2(ty[wrap(i + 1)], tx[wrap(i + 1)]);
            curv[i] = M.wrapAngle(a1 - a0) / (2 * spacing);
        }

        // 4) surface grid
        gw = (int) Math.ceil(worldW / GRID);
        gh = (int) Math.ceil(worldH / GRID);
        grid = new byte[gw * gh];
        float reach = hw;
        for (int i = 0; i < n; i++) {
            int j = wrap(i + 1);
            float x1 = px[i], y1 = py[i], x2 = px[j], y2 = py[j];
            int c0 = Math.max(0, (int) ((Math.min(x1, x2) - reach) / GRID));
            int c1 = Math.min(gw - 1, (int) ((Math.max(x1, x2) + reach) / GRID));
            int r0 = Math.max(0, (int) ((Math.min(y1, y2) - reach) / GRID));
            int r1 = Math.min(gh - 1, (int) ((Math.max(y1, y2) + reach) / GRID));
            for (int r = r0; r <= r1; r++) {
                for (int c = c0; c <= c1; c++) {
                    float qx = (c + 0.5f) * GRID, qy = (r + 0.5f) * GRID;
                    if (segDistSq(qx, qy, x1, y1, x2, y2) <= reach * reach) grid[r * gw + c] = ROAD;
                }
            }
        }
        zones.addAll(d.zones);
        for (int z = 0; z < d.relZones.size(); z++) {
            float[] rz = d.relZones.get(z);
            int idx = wrap(Math.round(rz[1] * n));
            zones.add(new float[]{rz[0], offX(idx, rz[2]), offY(idx, rz[2]), rz[3], rz[4]});
        }
        for (int z = 0; z < zones.size(); z++) {
            float[] zn = zones.get(z);
            int type = (int) zn[0];
            float zx = zn[1], zy = zn[2], rx = zn[3], ry = zn[4];
            for (int r = Math.max(0, (int) ((zy - ry) / GRID)); r <= Math.min(gh - 1, (int) ((zy + ry) / GRID)); r++) {
                for (int c = Math.max(0, (int) ((zx - rx) / GRID)); c <= Math.min(gw - 1, (int) ((zx + rx) / GRID)); c++) {
                    float ex = ((c + 0.5f) * GRID - zx) / rx, ey = ((r + 0.5f) * GRID - zy) / ry;
                    if (ex * ex + ey * ey <= 1f) grid[r * gw + c] = (byte) type;
                }
            }
        }

        // 5) obstacles placed relative to the track, then barriers on the outside of corners
        obstacles.addAll(d.obstacles);
        for (int i = 0; i < d.relObstacles.size(); i++) {
            TrackDef.RelObstacle ro = d.relObstacles.get(i);
            int idx = wrap(Math.round(ro.frac * n));
            float ox = offX(idx, ro.lateral), oy = offY(idx, ro.lateral);
            obstacles.add(ro.mass > 0 ? Obstacle.pushable(ro.kind, ox, oy, ro.size, ro.color, ro.mass)
                    : Obstacle.circle(ro.kind, ox, oy, ro.size, ro.color));
        }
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

        // 6) pickups
        pickupX = new float[d.pickups.size()];
        pickupY = new float[d.pickups.size()];
        for (int i = 0; i < pickupX.length; i++) {
            float[] pk = d.pickups.get(i);
            int idx = wrap(Math.round(pk[0] * n));
            pickupX[i] = px[idx] - ty[idx] * pk[1] * hw * 0.8f;
            pickupY[i] = py[idx] + tx[idx] * pk[1] * hw * 0.8f;
        }
    }

    private static float cx(TrackDef d, int i) {
        int nc = d.ctrl.length / 2;
        return d.ctrl[((i % nc) + nc) % nc * 2];
    }

    private static float cy(TrackDef d, int i) {
        int nc = d.ctrl.length / 2;
        return d.ctrl[((i % nc) + nc) % nc * 2 + 1];
    }

    private void buildBarriers() {
        // smoothed curvature
        float[] sm = new float[n];
        for (int i = 0; i < n; i++) {
            float s = 0;
            for (int k = -4; k <= 4; k++) s += curv[wrap(i + k)];
            sm[i] = s / 9f;
        }
        int[] side = new int[n];
        final float thresh = 1f / 520f;
        for (int i = 0; i < n; i++) {
            if (Math.abs(sm[i]) > thresh) side[i] = sm[i] > 0 ? -1 : 1; // outside of the turn
        }
        // dilate marked samples so barriers extend before and after the corner
        int[] dil = new int[n];
        final int ext = 7;
        for (int i = 0; i < n; i++) {
            if (side[i] == 0) continue;
            for (int k = -ext; k <= ext; k++) {
                int j = wrap(i + k);
                if (dil[j] == 0) dil[j] = side[i];
            }
        }
        // find a sample not in a run to start from (so runs do not wrap awkwardly)
        int start = -1;
        for (int i = 0; i < n; i++) {
            if (dil[i] == 0) {
                start = i;
                break;
            }
        }
        if (start < 0) return; // completely curved track: no barriers
        float off = hw + BARRIER_GAP;
        ArrayList<Float> run = new ArrayList<Float>();
        int runSide = 0;
        for (int s = 1; s <= n; s++) {
            int i = wrap(start + s);
            int sd = dil[i];
            boolean ok = sd != 0;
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

    /** A barrier may only stand where no road, zone or obstacle is close by. */
    private boolean barrierSpotFree(float x, float y) {
        float clear = BARRIER_R + 30f;
        if (x < WALL + clear || y < WALL + clear || x > worldW - WALL - clear || y > worldH - WALL - clear) return false;
        for (float ox = -clear; ox <= clear; ox += GRID) {
            for (float oy = -clear; oy <= clear; oy += GRID) {
                if (ox * ox + oy * oy > clear * clear) continue;
                if (surfaceAt(x + ox, y + oy) != GROUND) return false;
            }
        }
        for (int i = 0; i < obstacles.size(); i++) {
            Obstacle o = obstacles.get(i);
            if (M.len(o.x - x, o.y - y) < o.extent() + clear) return false;
        }
        return true;
    }

    /** Start grid position (x, y, angle) of a slot; slot 0 is pole position. */
    public void gridSlot(int slot, float[] out) {
        float back = 70f + slot * 66f;
        float lat = (slot % 2 == 0 ? -1f : 1f) * hw * 0.42f;
        int i = wrap(-Math.round(back / spacing));
        out[0] = px[i] - ty[i] * lat;
        out[1] = py[i] + tx[i] * lat;
        out[2] = (float) Math.atan2(ty[i], tx[i]);
    }

    /** Point at lateral offset d (positive = right of driving direction) at sample i. */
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
        int c = (int) (x / GRID), r = (int) (y / GRID);
        if (c < 0 || r < 0 || c >= gw || r >= gh) return GROUND;
        return grid[r * gw + c];
    }

    public int nearestLocal(float x, float y, int hint, int window) {
        int best = hint;
        float bd = Float.MAX_VALUE;
        for (int k = -window; k <= window; k++) {
            int i = wrap(hint + k);
            float ddx = px[i] - x, ddy = py[i] - y;
            float dd = ddx * ddx + ddy * ddy;
            if (dd < bd) {
                bd = dd;
                best = i;
            }
        }
        return best;
    }

    public int nearestGlobal(float x, float y) {
        int best = 0;
        float bd = Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            float ddx = px[i] - x, ddy = py[i] - y;
            float dd = ddx * ddx + ddy * ddy;
            if (dd < bd) {
                bd = dd;
                best = i;
            }
        }
        return best;
    }

    public float distSq(int i, float x, float y) {
        float ddx = px[i] - x, ddy = py[i] - y;
        return ddx * ddx + ddy * ddy;
    }

    /** Signed lateral offset of a point from the centerline at sample i (positive = right). */
    public float lateral(int i, float x, float y) {
        return (x - px[i]) * -ty[i] + (y - py[i]) * tx[i];
    }

    /** Along-track offset of a point relative to sample i. */
    public float along(int i, float x, float y) {
        return (x - px[i]) * tx[i] + (y - py[i]) * ty[i];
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

    /** Max absolute curvature in the samples [from, from+count). */
    public float maxCurvAhead(int from, int count) {
        float m = 0;
        for (int k = 0; k < count; k++) {
            float c = Math.abs(curv[wrap(from + k)]);
            if (c > m) m = c;
        }
        return m;
    }
}
