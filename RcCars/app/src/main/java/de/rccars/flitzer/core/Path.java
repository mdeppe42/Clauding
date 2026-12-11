package de.rccars.flitzer.core;

/**
 * A centerline resampled at even spacing from a centripetal Catmull-Rom spline.
 * Closed paths are the main loops, open paths the shortcuts.
 */
public final class Path {
    public final boolean closed;
    public final int n;
    public final float[] px, py, tx, ty, curv;
    public final float spacing, length;
    /** Base half width, and the half width at every sample (wide stretches and bottlenecks). */
    public final float hw;
    public final float[] w;
    /** Largest half width along the path. */
    public float maxW;

    private Path(boolean closed, float[] dx, float[] dy, int dn, float startFrac, float target, float hw) {
        this.closed = closed;
        this.hw = hw;
        maxW = hw;
        float[] cum = new float[dn + 1];
        for (int i = 1; i <= dn; i++) cum[i] = cum[i - 1] + M.len(dx[i] - dx[i - 1], dy[i] - dy[i - 1]);
        float total = cum[dn];
        length = total;
        if (closed) {
            n = Math.max(16, Math.round(total / target));
            spacing = total / n;
        } else {
            n = Math.max(3, Math.round(total / target) + 1);
            spacing = total / (n - 1);
        }
        px = new float[n];
        py = new float[n];
        float start = closed ? startFrac * total : 0;
        int seg = 0;
        for (int i = 0; i < n; i++) {
            float s = start + i * spacing;
            if (closed) s %= total;
            else s = Math.min(s, total);
            if (i == 0 || s < cum[seg]) seg = 0;
            while (seg < dn - 1 && cum[seg + 1] < s) seg++;
            float segLen = cum[seg + 1] - cum[seg];
            float f = segLen > 0 ? M.clamp((s - cum[seg]) / segLen, 0, 1) : 0;
            px[i] = M.lerp(dx[seg], dx[seg + 1], f);
            py[i] = M.lerp(dy[seg], dy[seg + 1], f);
        }
        w = new float[n];
        java.util.Arrays.fill(w, hw);
        tx = new float[n];
        ty = new float[n];
        curv = new float[n];
        for (int i = 0; i < n; i++) {
            int a = idx(i - 1), b = idx(i + 1);
            float ax = px[b] - px[a], ay = py[b] - py[a];
            float l = Math.max(1e-4f, M.len(ax, ay));
            tx[i] = ax / l;
            ty[i] = ay / l;
        }
        for (int i = 0; i < n; i++) {
            float a0 = (float) Math.atan2(ty[idx(i - 1)], tx[idx(i - 1)]);
            float a1 = (float) Math.atan2(ty[idx(i + 1)], tx[idx(i + 1)]);
            curv[i] = M.wrapAngle(a1 - a0) / (2 * spacing);
        }
    }

    /** Closed loop through the control points; sample 0 sits at startFrac of the loop. */
    public static Path loop(float[] ctrl, float startFrac, float spacing, float hw) {
        int nc = ctrl.length / 2;
        final int sub = 48;
        int dn = nc * sub;
        float[] dx = new float[dn + 1], dy = new float[dn + 1];
        for (int i = 0; i < nc; i++) segment(ctrl, nc, true, i, sub, dx, dy, i * sub);
        dx[dn] = dx[0];
        dy[dn] = dy[0];
        return new Path(true, dx, dy, dn, startFrac, spacing, hw);
    }

    /**
     * Open path through pts; the first and the last point only shape the tangents at the ends
     * (the path runs from pts[1] to pts[count-2]).
     */
    public static Path open(float[] pts, float spacing, float hw) {
        int nc = pts.length / 2;
        final int sub = 32;
        int segs = nc - 3;
        int dn = segs * sub;
        float[] dx = new float[dn + 1], dy = new float[dn + 1];
        for (int i = 0; i < segs; i++) segment(pts, nc, false, i + 1, sub, dx, dy, i * sub);
        dx[dn] = pts[(nc - 2) * 2];
        dy[dn] = pts[(nc - 2) * 2 + 1];
        return new Path(false, dx, dy, dn, 0, spacing, hw);
    }

    private static float cx(float[] c, int nc, boolean closed, int i) {
        i = closed ? ((i % nc) + nc) % nc : Math.max(0, Math.min(nc - 1, i));
        return c[i * 2];
    }

    private static float cy(float[] c, int nc, boolean closed, int i) {
        i = closed ? ((i % nc) + nc) % nc : Math.max(0, Math.min(nc - 1, i));
        return c[i * 2 + 1];
    }

    private static void segment(float[] c, int nc, boolean closed, int i, int sub, float[] dx, float[] dy, int off) {
        float x0 = cx(c, nc, closed, i - 1), y0 = cy(c, nc, closed, i - 1), x1 = cx(c, nc, closed, i), y1 = cy(c, nc, closed, i);
        float x2 = cx(c, nc, closed, i + 1), y2 = cy(c, nc, closed, i + 1), x3 = cx(c, nc, closed, i + 2), y3 = cy(c, nc, closed, i + 2);
        float t0 = 0;
        float t1 = t0 + Math.max(1e-3f, (float) Math.pow(M.len(x1 - x0, y1 - y0), 0.5));
        float t2 = t1 + Math.max(1e-3f, (float) Math.pow(M.len(x2 - x1, y2 - y1), 0.5));
        float t3 = t2 + Math.max(1e-3f, (float) Math.pow(M.len(x3 - x2, y3 - y2), 0.5));
        for (int k = 0; k < sub; k++) {
            float t = t1 + (t2 - t1) * k / sub;
            float a1x = ((t1 - t) * x0 + (t - t0) * x1) / (t1 - t0), a1y = ((t1 - t) * y0 + (t - t0) * y1) / (t1 - t0);
            float a2x = ((t2 - t) * x1 + (t - t1) * x2) / (t2 - t1), a2y = ((t2 - t) * y1 + (t - t1) * y2) / (t2 - t1);
            float a3x = ((t3 - t) * x2 + (t - t2) * x3) / (t3 - t2), a3y = ((t3 - t) * y2 + (t - t2) * y3) / (t3 - t2);
            float b1x = ((t2 - t) * a1x + (t - t0) * a2x) / (t2 - t0), b1y = ((t2 - t) * a1y + (t - t0) * a2y) / (t2 - t0);
            float b2x = ((t3 - t) * a2x + (t - t1) * a3x) / (t3 - t1), b2y = ((t3 - t) * a2y + (t - t1) * a3y) / (t3 - t1);
            dx[off + k] = ((t2 - t) * b1x + (t - t1) * b2x) / (t2 - t1);
            dy[off + k] = ((t2 - t) * b1y + (t - t1) * b2y) / (t2 - t1);
        }
    }

    /**
     * Varies the width of a closed path: keys are (fraction of the lap, factor of the base half width)
     * pairs, joined by smooth steps and wrapping around the start.
     */
    public void widths(java.util.List<float[]> keys) {
        if (keys == null || keys.isEmpty() || !closed) return;
        int m = keys.size();
        float[][] k = keys.toArray(new float[0][]);
        java.util.Arrays.sort(k, new java.util.Comparator<float[]>() {
            @Override
            public int compare(float[] a, float[] b) {
                return Float.compare(a[0], b[0]);
            }
        });
        maxW = 0;
        for (int i = 0; i < n; i++) {
            float f = i / (float) n;
            int j = 0;
            while (j < m && k[j][0] <= f) j++;
            float[] a = k[(j - 1 + m) % m], b = k[j % m];
            float fa = a[0], fb = b[0];
            if (fb <= fa) fb += 1f;
            float ff = f < fa ? f + 1f : f;
            float u = fb > fa ? M.clamp((ff - fa) / (fb - fa), 0f, 1f) : 0f;
            u = u * u * (3 - 2 * u);
            w[i] = hw * (a[1] + (b[1] - a[1]) * u);
            maxW = Math.max(maxW, w[i]);
        }
    }

    /** Wraps (closed) or clamps (open) a sample index. */
    public int idx(int i) {
        if (closed) {
            i %= n;
            return i < 0 ? i + n : i;
        }
        return i < 0 ? 0 : (i >= n ? n - 1 : i);
    }

    public int nearestLocal(float x, float y, int hint, int window) {
        int best = idx(hint);
        float bd = Float.MAX_VALUE;
        for (int k = -window; k <= window; k++) {
            int raw = hint + k;
            if (!closed && (raw < 0 || raw >= n)) continue;
            int i = idx(raw);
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

    /** Signed lateral offset from the centerline at sample i (positive = right of the driving direction). */
    public float lateral(int i, float x, float y) {
        return (x - px[i]) * -ty[i] + (y - py[i]) * tx[i];
    }

    public float along(int i, float x, float y) {
        return (x - px[i]) * tx[i] + (y - py[i]) * ty[i];
    }

    public float offX(int i, float d) {
        return px[i] - ty[i] * d;
    }

    public float offY(int i, float d) {
        return py[i] + tx[i] * d;
    }
}
