package de.rccars.flitzer.core;

/**
 * Pre-rendered pictures of one car (body and wheels) at many angles (see {@link CarBaker}), plus a half
 * size mud layer and, for the light shader, a half size normal picture. Drawing cross-fades the two
 * pictures next to the angle and bends them with an affine transform to the exact angle, slope and
 * roll; only the swinging antenna is drawn live. With normal pictures, explosions, headlights and other
 * lights nearby brighten the pre-rendered car live (see {@link CarLights}).
 */
public final class CarSprites {
    public final int angles;
    public final float q;
    private final int ss;
    private final int style, color, number;
    private final float len, wid;
    private final Design design;
    private final boolean rain, withMud, withNormals;
    private final Platform platform;
    private final GImage[] body, mud, nrm;
    /** Where each (cropped) picture starts inside the full frame, in its own pixels. */
    private final int[] bodyX, bodyY, mudX, mudY, nrmX, nrmY;
    /** When the background baker finished each picture (System.nanoTime), 0 for pictures baked otherwise. */
    private final long[] born;
    private final int w, h, ox, oy;
    private final String key;
    private int baked;
    private volatile boolean cancelled;

    private CarSprites(Platform p, int style, float len, float wid, int color, Design d, int number, int angles, float q,
                       int ss, boolean rain, boolean withMud, boolean withNormals, String key) {
        platform = p;
        this.style = style;
        this.len = len;
        this.wid = wid;
        this.color = color;
        this.design = d == null ? null : d.copy();
        this.number = number;
        this.angles = angles;
        this.q = q;
        this.ss = ss;
        this.rain = rain;
        this.withMud = withMud;
        this.withNormals = withNormals;
        this.key = key;
        int[] fr = CarBaker.frame(len, wid, q);
        w = fr[0];
        h = fr[1];
        ox = fr[2];
        oy = fr[3];
        body = new GImage[angles];
        born = new long[angles];
        mud = new GImage[angles];
        bodyX = new int[angles];
        bodyY = new int[angles];
        mudX = new int[angles];
        mudY = new int[angles];
        nrm = new GImage[angles];
        nrmX = new int[angles];
        nrmY = new int[angles];
    }

    static String key(int style, float len, float wid, int color, Design d, int number, int angles, float q, int ss, boolean rain,
                      boolean withMud, boolean withNormals) {
        return style + "|" + len + "|" + wid + "|" + color + "|" + (d == null ? 0 : d.version) + "|" + number + "|" + angles + "|"
                + Math.round(q * 100) + "|" + ss + "|" + rain + "|" + withMud + "|" + withNormals + "|" + Proj.sunKind();
    }

    /** Whether the pictures come with normal pictures for the light shader. */
    public boolean lightable() {
        return withNormals;
    }

    // ------------------------------------------------------------------ cache

    private static final int CACHE = 9;
    /** Pixels the cached pictures may hold together (4 bytes each). */
    private static final long BUDGET = 12L << 20;
    private static final java.util.ArrayList<CarSprites> cache = new java.util.ArrayList<CarSprites>();

    /** The sprites of a car: from the cache, or new (not baked yet). */
    public static CarSprites get(Platform p, int style, float len, float wid, int color, Design d, int number, int angles,
                                 float q, int ss, boolean rain, boolean withMud) {
        return get(p, style, len, wid, color, d, number, angles, q, ss, rain, withMud, false);
    }

    /** As above; withNormals also bakes the normal pictures for the light shader. */
    public static synchronized CarSprites get(Platform p, int style, float len, float wid, int color, Design d, int number,
                                              int angles, float q, int ss, boolean rain, boolean withMud, boolean withNormals) {
        String k = key(style, len, wid, color, d, number, angles, q, ss, rain, withMud, withNormals);
        for (int i = 0; i < cache.size(); i++) {
            CarSprites cs = cache.get(i);
            if (cs.key.equals(k)) {
                cache.remove(i);
                cache.add(cs);
                return cs;
            }
        }
        CarSprites cs = new CarSprites(p, style, len, wid, color, d, number, angles, q, ss, rain, withMud, withNormals, k);
        cache.add(cs);
        long total = 0;
        for (int i = 0; i < cache.size(); i++) total += cache.get(i).pixels();
        while (cache.size() > CACHE || total > BUDGET && cache.size() > 1) {
            CarSprites old = cache.remove(0);
            total -= old.pixels();
            old.dispose();
        }
        return cs;
    }

    public static CarSprites forCar(Platform p, Car c, int angles, float q, int ss, boolean rain, boolean withMud) {
        return forCar(p, c, angles, q, ss, rain, withMud, false);
    }

    public static CarSprites forCar(Platform p, Car c, int angles, float q, int ss, boolean rain, boolean withMud,
                                    boolean withNormals) {
        return get(p, c.spec.style, c.spec.length, c.spec.width, c.color, c.design, c.number, angles, q, ss, rain, withMud,
                withNormals);
    }

    /** Drops all cached pictures (e.g. when the screen size or the quality changes). */
    public static synchronized void clearCache() {
        for (int i = 0; i < cache.size(); i++) cache.get(i).dispose();
        cache.clear();
    }

    // ------------------------------------------------------------------ baking

    private static final java.util.ArrayList<CarSprites> queue = new java.util.ArrayList<CarSprites>();
    private static Thread worker;

    /** Bakes the missing angles of cs in a low priority background thread (menu previews). */
    public static void bakeLater(CarSprites cs) {
        synchronized (queue) {
            if (cs.complete() || queue.contains(cs)) return;
            queue.add(cs);
            if (worker != null && worker.isAlive()) return;
            worker = new Thread(new Runnable() {
                @Override
                public void run() {
                    CarBaker baker = new CarBaker();
                    while (true) {
                        CarSprites next;
                        synchronized (queue) {
                            if (queue.isEmpty()) {
                                worker = null;
                                return;
                            }
                            next = queue.remove(queue.size() - 1);
                        }
                        next.bakeCoarseFirst(baker);
                    }
                }
            }, "bake-preview");
            // a little below normal: fast enough for the turning car, the screen still comes first
            worker.setPriority(Thread.NORM_PRIORITY - 1);
            worker.start();
        }
    }

    public synchronized boolean complete() {
        return baked >= angles;
    }

    public synchronized float progress() {
        return baked / (float) angles;
    }

    /**
     * Bakes the missing angles: first a coarse turn (about twelve pictures), so every angle has
     * pictures nearby to cross-fade, then the angles the car turns to next, a little ahead of the
     * one on the screen, so the exact pictures are ready when the car gets there.
     */
    private void bakeCoarseFirst(CarBaker baker) {
        int step = 1;
        while (angles / (step * 2) >= 12) step *= 2;
        int n = angles / step, c0, dir;
        synchronized (this) {
            // the coarse turn starts at the angle on the screen and runs the way the car turns
            dir = shownDir;
            c0 = shown == shown ? (dir > 0 ? (int) Math.ceil(shown / step) : (int) Math.floor(shown / step)) : 0;
        }
        for (int i = 0; i < n && !cancelled; i++) bakeAngle(baker, (((c0 + i * dir) % n + n) % n) * step, true);
        while (!cancelled) {
            int k = nextMissing();
            if (k < 0) break;
            bakeAngle(baker, k, true);
        }
    }

    /** Fractional picture index last drawn and the direction it moves in (for the bake order). */
    private float shown = Float.NaN;
    private int shownDir = 1;

    private synchronized void noteShown(float fa) {
        if (baked >= angles) return;
        if (shown == shown && Math.abs(fa - shown) > 1e-4f) shownDir = fa > shown ? 1 : -1;
        shown = fa;
    }

    /** The missing angle the car reaches next (two pictures ahead of the screen), or -1. */
    private synchronized int nextMissing() {
        if (baked >= angles) return -1;
        int start = shown == shown ? (int) Math.floor(shown) + (shownDir > 0 ? 2 : -1) : 0;
        for (int d = 0; d < angles; d++) {
            int k = ((start + d * shownDir) % angles + angles) % angles;
            if (body[k] == null) return k;
        }
        return -1;
    }

    /** Bakes every angle that is still missing (call from a worker thread or while loading). */
    public void bakeAll() {
        CarBaker baker = new CarBaker();
        for (int k = 0; k < angles && !cancelled; k++) bakeAngle(baker, k);
    }

    private final Object bakeLock = new Object();

    private void bakeAngle(CarBaker baker, int k) {
        bakeAngle(baker, k, false);
    }

    /** Bakes picture k; fadeIn marks it as new, so it is faded in instead of popping up. */
    private void bakeAngle(CarBaker baker, int k, boolean fadeIn) {
        synchronized (bakeLock) {
            if (body[k] != null || cancelled) return;
            int[] px = new int[w * h];
            int mw = (w + 1) / 2, mh = (h + 1) / 2;
            int[] mp = withMud ? new int[mw * mh] : null;
            int[] np = withNormals ? new int[mw * mh] : null;
            baker.bake(style, len, wid, color, design, number, k * M.TAU / angles, q, ss, rain, px, w, h, ox, oy, mp, np);
            int[] box = new int[4];
            GImage img = cropped(px, w, h, box);
            int[] mbox = new int[4];
            GImage mi = mp != null ? cropped(mp, mw, mh, mbox) : null;
            int[] nbox = new int[4];
            GImage ni = np != null ? cropped(np, mw, mh, nbox) : null;
            synchronized (this) {
                mud[k] = mi;
                mudX[k] = mbox[0];
                mudY[k] = mbox[1];
                nrm[k] = ni;
                nrmX[k] = nbox[0];
                nrmY[k] = nbox[1];
                body[k] = img;
                bodyX[k] = box[0];
                bodyY[k] = box[1];
                born[k] = fadeIn ? Math.max(1L, now()) : 0L;
                baked++;
            }
        }
    }

    /** A picture of only the used part of px (w x h); box receives its left and top edge. */
    private GImage cropped(int[] px, int w, int h, int[] box) {
        int x0 = w, y0 = h, x1 = -1, y1 = -1;
        for (int y = 0; y < h; y++) {
            int o = y * w;
            for (int x = 0; x < w; x++) {
                if ((px[o + x] >>> 24) == 0) continue;
                if (x < x0) x0 = x;
                if (x > x1) x1 = x;
                if (y < y0) y0 = y;
                y1 = y;
            }
        }
        if (x1 < 0) {
            x0 = y0 = 0;
            x1 = y1 = 0;
        }
        int cw = x1 - x0 + 1, ch = y1 - y0 + 1;
        int[] c = cw == w && ch == h ? px : new int[cw * ch];
        if (c != px) for (int y = 0; y < ch; y++) System.arraycopy(px, (y0 + y) * w + x0, c, y * cw, cw);
        GImage img = platform.createImage(cw, ch, false);
        img.setPixels(c, 0, 0, cw, ch);
        img.finishDrawing();
        box[0] = x0;
        box[1] = y0;
        return img;
    }

    /** Pixels held by the baked pictures (for tests). */
    public synchronized long pixels() {
        long n = 0;
        for (int i = 0; i < angles; i++) {
            if (body[i] != null) n += (long) body[i].width() * body[i].height();
            if (mud[i] != null) n += (long) mud[i].width() * mud[i].height();
            if (nrm[i] != null) n += (long) nrm[i].width() * nrm[i].height();
        }
        return n;
    }

    private CarBaker lazyBaker;

    private GImage picture(int k, boolean bakeNow) {
        GImage img;
        synchronized (this) {
            img = body[k];
        }
        if (img == null && bakeNow) {
            if (lazyBaker == null) lazyBaker = new CarBaker();
            bakeAngle(lazyBaker, k);
            synchronized (this) {
                img = body[k];
            }
        }
        return img;
    }

    public void dispose() {
        cancelled = true;
        synchronized (bakeLock) {
            synchronized (this) {
                for (int i = 0; i < angles; i++) {
                    if (body[i] != null) body[i].dispose();
                    if (mud[i] != null) mud[i].dispose();
                    if (nrm[i] != null) nrm[i].dispose();
                    body[i] = null;
                    mud[i] = null;
                    nrm[i] = null;
                }
                baked = 0;
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    /** Middle height of the car: the picture is bent to the exact angle around this height. */
    private float zMid = Float.NaN;

    private float zMid() {
        if (zMid == zMid) return zMid;
        float lo = 1e9f, hi = -1e9f;
        synchronized (TrackTiles.LOCK) {
            CarRenderer.antennaState(0, 0);
            CarRenderer.build(style, len, wid, color, design, number, 0, 0, 0, 0, 0, 0, 0, 0,
                    CarRenderer.PART_BODY | CarRenderer.PART_FAR | CarRenderer.PART_NEAR);
            for (int f = 0; f < CarRenderer.nf; f++) {
                int o = f * CarRenderer.MAXV;
                for (int k = 0; k < CarRenderer.FN[f]; k++) {
                    float z = CarRenderer.FZ[o + k];
                    if (z < lo) lo = z;
                    if (z > hi) hi = z;
                }
            }
            CarRenderer.nf = 0;
        }
        zMid = hi > lo ? (lo + hi) * 0.5f : 8f;
        return zMid;
    }

    /**
     * Draws the body at world position (x, y, z), yaw a, pitch and roll, with mud of the given amount.
     * Returns false if the picture for this angle is not there (and bakeNow is false).
     */
    public boolean drawBody(Gfx g, float x, float y, float z, float a, float pitch, float roll, float dirt, boolean bakeNow) {
        return drawBody(g, x, y, z, a, pitch, roll, dirt, bakeNow, true);
    }

    /**
     * As above. With blend the two pictures next to the angle are cross-faded, so a turning car moves
     * smoothly instead of snapping from one picture to the next.
     */
    public boolean drawBody(Gfx g, float x, float y, float z, float a, float pitch, float roll, float dirt, boolean bakeNow,
                            boolean blend) {
        return drawBody(g, x, y, z, a, pitch, roll, dirt, bakeNow, blend, null);
    }

    private final CarLights framed = new CarLights();

    /**
     * As above, lit by lights (positions relative to (x, y, z)) if there are any, this car has normal
     * pictures and the screen can run the light shader.
     */
    public boolean drawBody(Gfx g, float x, float y, float z, float a, float pitch, float roll, float dirt, boolean bakeNow,
                            boolean blend, CarLights lights) {
        if (lights != null && (lights.n == 0 || !withNormals)) lights = null;
        float fa = a / (M.TAU / angles);
        int k0 = (int) Math.floor(fa);
        float t = fa - k0;
        k0 %= angles;
        if (k0 < 0) k0 += angles;
        int k1 = (k0 + 1) % angles;
        noteShown(fa);
        if (bakeNow) {
            picture(t < 0.5f ? k0 : k1, true);
            if (blend) picture(t < 0.5f ? k1 : k0, true);
        }
        // the nearest finished picture at or before the angle and the one at or after it; while
        // baking these can be a few steps apart, they are cross-faded all the same, so the car
        // turns smoothly instead of jumping from one stand-in to the next
        long now = now();
        float fade = pair(k0, k1, t, now, false, pairB);
        if (fade < 0) return false;
        float zm = zMid();
        float alpha = g.alpha();
        int near;
        if (fade >= 1f || pair(k0, k1, t, now, true, pairA) < 0) {
            near = drawPair(g, pairB, 1f, blend, x, y, z, a, pitch, roll, zm, alpha, lights);
        } else {
            // a picture that was just baked is faded in over the pictures there were before
            int nearA = drawPair(g, pairA, 1f, blend, x, y, z, a, pitch, roll, zm, alpha, lights);
            int nearB = drawPair(g, pairB, fade, blend, x, y, z, a, pitch, roll, zm, alpha, lights);
            near = fade >= 0.5f ? nearB : nearA;
        }
        if (dirt > 0.02f) {
            GImage mi;
            synchronized (this) {
                mi = mud[near];
            }
            if (mi != null) place(g, near, mi, true, M.clamp(dirt, 0f, 1f), x, y, z, a, pitch, roll, zm, alpha, lights);
        }
        g.setAlpha(alpha);
        return true;
    }

    /** Clock for the fade-in; tests set testNow to run on simulated time. */
    static long testNow;

    private static long now() {
        return testNow != 0 ? testNow : System.nanoTime();
    }

    /** Seconds over which a picture from the background baker is faded in. */
    private static final float FADE_IN = 0.3f;
    // scratch for the two picture pairs of a frame: lo, hi (indices), dlo, dhi (steps away)
    private final float[] pairA = new float[4], pairB = new float[4];

    /**
     * The finished pictures around the angle (k0 + t steps): the nearest at or before it and the
     * nearest at or after it, into out. With matureOnly, pictures still fading in are skipped.
     * Returns how far the pair has faded in (1 = fully), or -1 if there is no picture.
     */
    private synchronized float pair(int k0, int k1, float t, long now, boolean matureOnly, float[] out) {
        long young = (long) (FADE_IN * 1e9f);
        int lo = -1, hi = -1;
        float dlo = 0, dhi = 0;
        for (int d = 0; d < angles; d++) {
            int k = (k0 - d + angles) % angles;
            if (body[k] != null && !(matureOnly && born[k] != 0 && now - born[k] < young)) {
                lo = k;
                dlo = t + d;
                break;
            }
        }
        for (int d = 0; d < angles; d++) {
            int k = (k1 + d) % angles;
            if (body[k] != null && !(matureOnly && born[k] != 0 && now - born[k] < young)) {
                hi = k;
                dhi = 1f - t + d;
                break;
            }
        }
        if (lo < 0 || hi < 0) return -1f;
        out[0] = lo;
        out[1] = hi;
        out[2] = dlo;
        out[3] = dhi;
        return Math.min(fadeOf(lo, now), fadeOf(hi, now));
    }

    private float fadeOf(int k, long now) {
        if (born[k] == 0) return 1f;
        return M.clamp((now - born[k]) / (FADE_IN * 1e9f), 0f, 1f);
    }

    /** Draws a pair from {@link #pair}: the nearer picture fully, the other faded in on top by its share. */
    private int drawPair(Gfx g, float[] pr, float opacity, boolean blend, float x, float y, float z, float a, float pitch,
                         float roll, float zm, float alpha, CarLights lights) {
        int lo = (int) pr[0], hi = (int) pr[1];
        float dlo = pr[2], dhi = pr[3];
        boolean loNear = dlo <= dhi;
        int near = loNear ? lo : hi, ko = loNear ? hi : lo;
        GImage in, io;
        synchronized (this) {
            in = body[near];
            io = body[ko];
        }
        if (in == null) return near;
        place(g, near, in, false, opacity, x, y, z, a, pitch, roll, zm, alpha, lights);
        float other = Math.min(dlo, dhi) / (dlo + dhi);
        if (blend && lo != hi && other > 0.01f && io != null)
            place(g, ko, io, false, opacity * other, x, y, z, a, pitch, roll, zm, alpha, lights);
        return near;
    }

    /**
     * Draws picture k (or its mud layer) bent from its own angle to the angle, slope and roll of the
     * car. The bend is exact for points at the middle height zm; above and below it is off by a
     * little (at most half a step of angle times the distance to zm).
     */
    private void place(Gfx g, int k, GImage img, boolean isMud, float opacity, float x, float y, float z, float a, float pitch,
                       float roll, float zm, float alpha, CarLights lights) {
        float ak = k * M.TAU / angles;
        // projected axes of the picture (flat at angle ak) and of the car (angle a, pitch, roll)
        float cak = M.cos(ak), sak = M.sin(ak);
        float fx = cak, fy = sak * Proj.K, sxv = -sak, syv = cak * Proj.K;
        float ca = M.cos(a), sa = M.sin(a), cp = M.cos(pitch), sp = M.sin(pitch), cr = M.cos(roll), sr = M.sin(roll);
        float f3x = cp * ca, f3y = cp * sa, f3z = sp;
        float wx = sr * sp * ca - cr * sa, wy = sr * sp * sa + cr * ca, wz = -sr * cp;
        float f2x = f3x, f2y = f3y * Proj.K - f3z * Proj.H;
        float s2x = wx, s2y = wy * Proj.K - wz * Proj.H;
        // inverse of [f s] (columns), det = K
        float det = fx * syv - sxv * fy;
        float i00 = syv / det, i01 = -sxv / det, i10 = -fy / det, i11 = fx / det;
        float m00 = f2x * i00 + s2x * i10, m01 = f2x * i01 + s2x * i11;
        float m10 = f2y * i00 + s2y * i10, m11 = f2y * i01 + s2y * i11;
        // the car's up axis (forward x side) on the screen, and where the bend takes the picture's up axis
        float ux = f3y * wz - f3z * wy, uy = f3z * wx - f3x * wz, uz = f3x * wy - f3y * wx;
        float upx = ux, upy = uy * Proj.K - uz * Proj.H;
        float bx = -m01 * Proj.H, by = -m11 * Proj.H;
        float shx = (upx - bx) * zm, shy = (upy - by) * zm;
        g.save();
        g.transform(m00, m10, m01, m11, x + shx, Proj.vy(y, z) + shy);
        g.setAlpha(alpha * opacity);
        int iw = img.width(), ih = img.height();
        float dx, dy, dw, dh;
        int x0, y0, nx0 = 0, ny0 = 0;
        GImage ni = null;
        synchronized (this) {
            x0 = isMud ? mudX[k] : bodyX[k];
            y0 = isMud ? mudY[k] : bodyY[k];
            if (lights != null) {
                ni = nrm[k];
                nx0 = nrmX[k];
                ny0 = nrmY[k];
            }
        }
        if (isMud) {
            float inv = 2f / q;
            dx = x0 * inv - ox / q;
            dy = y0 * inv - oy / q;
            dw = iw * inv;
            dh = ih * inv;
        } else {
            float inv = 1f / q;
            dx = (x0 - ox) * inv;
            dy = (y0 - oy) * inv;
            dw = iw * inv;
            dh = ih * inv;
        }
        boolean lit = false;
        if (ni != null) {
            // the normal picture has the size of the mud layer: half the pixels of the body
            float inv = 2f / q;
            lights.frame(ak, a, zm, framed);
            framed.shine = isMud ? 0.1f : 1f;
            lit = g.imageLit(img, dx, dy, dw, dh, ni, nx0 * inv - ox / q, ny0 * inv - oy / q, ni.width() * inv,
                    ni.height() * inv, framed);
        }
        if (!lit) g.image(img, 0, 0, iw, ih, dx, dy, dw, dh);
        g.restore();
    }

    /** Draws a whole car of a race: the pre-rendered body with its wheels, then the antenna. */
    public void draw(Gfx g, Car c, float pitch, float roll, float time) {
        draw(g, c, pitch, roll, time, null);
    }

    /** As above, lit by the lights around the car (see {@link CarLights}; null for none). */
    public void draw(Gfx g, Car c, float pitch, float roll, float time, CarLights lights) {
        CarRenderer.antennaState(c.speed() / 600f, time + c.number * 0.37f);
        if (drawBody(g, c.x, c.y, c.z, c.a, pitch, roll, c.dirt, false, true, lights)) {
            synchronized (TrackTiles.LOCK) {
                CarRenderer.drawParts(g, c, pitch, roll, CarRenderer.PART_ANTENNA);
            }
        } else {
            synchronized (TrackTiles.LOCK) {
                CarRenderer.drawParts(g, c, pitch, roll, CarRenderer.PART_ALL);
            }
        }
        if (c.turbo > 0) CarRenderer.turboGlow(g, c.x, c.y, c.z, c.a, c.spec.length * 0.5f);
    }

    /**
     * Draws a car standing on a turntable or podium (menu, garage, design screen) at view position
     * (0, 0) in the current transform, baking missing angles on the spot.
     */
    public void drawStill(Gfx g, float a, float steer, float spin, float time) {
        drawStill(g, a, steer, spin, time, true);
    }

    /**
     * As above. Without bakeNow the missing angles are baked in the background, coarse ones first;
     * meanwhile the nearest finished picture is shown, bent to the angle. Only the very first picture
     * is baked on the spot, so the car always shows its real paint and never a simpler stand-in.
     */
    public void drawStill(Gfx g, float a, float steer, float spin, float time, boolean bakeNow) {
        de.rccars.flitzer.core.gl.GlGfx gg = g.gl();
        if (gg != null) {
            // OpenGL: the real model, nothing to bake
            Car3D.drawStill(gg, CarModel.get(style, len, wid, color, design, number), a, steer, spin, time);
            return;
        }
        CarRenderer.antennaState(0.15f, time);
        if (!bakeNow && !complete()) bakeLater(this);
        if (!drawBody(g, 0, 0, 0, a, 0, 0, 0, bakeNow) && !drawBody(g, 0, 0, 0, a, 0, 0, 0, true)) return;
        synchronized (TrackTiles.LOCK) {
            CarRenderer.build(style, len, wid, color, design, number, 0, 0, 0, a, 0, 0, steer, spin, CarRenderer.PART_ANTENNA);
            CarRenderer.renderBuilt(g);
        }
    }
}
