package de.rccars.flitzer.core;

/**
 * Pre-rendered pictures of one car (body and wheels) at many angles (see {@link CarBaker}), plus a half
 * size mud layer. Drawing cross-fades the two pictures next to the angle and bends them with an affine
 * transform to the exact angle, slope and roll; only the swinging antenna is drawn live.
 */
public final class CarSprites {
    public final int angles;
    public final float q;
    private final int ss;
    private final int style, color, number;
    private final float len, wid;
    private final Design design;
    private final boolean rain, withMud;
    private final Platform platform;
    private final GImage[] body, mud;
    /** Where each (cropped) picture starts inside the full frame, in its own pixels. */
    private final int[] bodyX, bodyY, mudX, mudY;
    private final int w, h, ox, oy;
    private final String key;
    private int baked;
    private volatile boolean cancelled;

    private CarSprites(Platform p, int style, float len, float wid, int color, Design d, int number, int angles, float q,
                       int ss, boolean rain, boolean withMud, String key) {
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
        this.key = key;
        int[] fr = CarBaker.frame(len, wid, q);
        w = fr[0];
        h = fr[1];
        ox = fr[2];
        oy = fr[3];
        body = new GImage[angles];
        mud = new GImage[angles];
        bodyX = new int[angles];
        bodyY = new int[angles];
        mudX = new int[angles];
        mudY = new int[angles];
    }

    static String key(int style, float len, float wid, int color, Design d, int number, int angles, float q, int ss, boolean rain,
                      boolean withMud) {
        return style + "|" + len + "|" + wid + "|" + color + "|" + (d == null ? 0 : d.version) + "|" + number + "|" + angles + "|"
                + Math.round(q * 100) + "|" + ss + "|" + rain + "|" + withMud + "|" + Proj.sunKind();
    }

    // ------------------------------------------------------------------ cache

    private static final int CACHE = 9;
    /** Pixels the cached pictures may hold together (4 bytes each). */
    private static final long BUDGET = 12L << 20;
    private static final java.util.ArrayList<CarSprites> cache = new java.util.ArrayList<CarSprites>();

    /** The sprites of a car: from the cache, or new (not baked yet). */
    public static synchronized CarSprites get(Platform p, int style, float len, float wid, int color, Design d, int number,
                                              int angles, float q, int ss, boolean rain, boolean withMud) {
        String k = key(style, len, wid, color, d, number, angles, q, ss, rain, withMud);
        for (int i = 0; i < cache.size(); i++) {
            CarSprites cs = cache.get(i);
            if (cs.key.equals(k)) {
                cache.remove(i);
                cache.add(cs);
                return cs;
            }
        }
        CarSprites cs = new CarSprites(p, style, len, wid, color, d, number, angles, q, ss, rain, withMud, k);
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
        return get(p, c.spec.style, c.spec.length, c.spec.width, c.color, c.design, c.number, angles, q, ss, rain, withMud);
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
                        for (int k = 0; k < next.angles && !next.cancelled; k++) next.bakeAngle(baker, k);
                    }
                }
            }, "bake-preview");
            worker.setPriority(Thread.MIN_PRIORITY);
            worker.start();
        }
    }

    public synchronized boolean complete() {
        return baked >= angles;
    }

    public synchronized float progress() {
        return baked / (float) angles;
    }

    /** Bakes every angle that is still missing (call from a worker thread or while loading). */
    public void bakeAll() {
        CarBaker baker = new CarBaker();
        for (int k = 0; k < angles && !cancelled; k++) bakeAngle(baker, k);
    }

    private final Object bakeLock = new Object();

    private void bakeAngle(CarBaker baker, int k) {
        synchronized (bakeLock) {
            if (body[k] != null || cancelled) return;
            int[] px = new int[w * h];
            int mw = (w + 1) / 2, mh = (h + 1) / 2;
            int[] mp = withMud ? new int[mw * mh] : null;
            baker.bake(style, len, wid, color, design, number, k * M.TAU / angles, q, ss, rain, px, w, h, ox, oy, mp);
            int[] box = new int[4];
            GImage img = cropped(px, w, h, box);
            int[] mbox = new int[4];
            GImage mi = mp != null ? cropped(mp, mw, mh, mbox) : null;
            synchronized (this) {
                mud[k] = mi;
                mudX[k] = mbox[0];
                mudY[k] = mbox[1];
                body[k] = img;
                bodyX[k] = box[0];
                bodyY[k] = box[1];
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
                    body[i] = null;
                    mud[i] = null;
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
        float fa = a / (M.TAU / angles);
        int k0 = (int) Math.floor(fa);
        float t = fa - k0;
        k0 %= angles;
        if (k0 < 0) k0 += angles;
        int k1 = (k0 + 1) % angles;
        int near = t < 0.5f ? k0 : k1;
        GImage img = picture(near, bakeNow);
        if (img == null) return false;
        float zm = zMid();
        float alpha = g.alpha();
        // the nearer picture fully, the other one faded in on top: (1 - t) * k0 + t * k1 inside the car
        place(g, near, img, false, 1f, x, y, z, a, pitch, roll, zm, alpha);
        float other = Math.min(t, 1f - t);
        if (blend && other > 0.01f) {
            int ko = near == k0 ? k1 : k0;
            GImage io = picture(ko, bakeNow);
            if (io != null) place(g, ko, io, false, other, x, y, z, a, pitch, roll, zm, alpha);
        }
        if (dirt > 0.02f) {
            GImage mi;
            synchronized (this) {
                mi = mud[near];
            }
            if (mi != null) place(g, near, mi, true, M.clamp(dirt, 0f, 1f), x, y, z, a, pitch, roll, zm, alpha);
        }
        g.setAlpha(alpha);
        return true;
    }

    /**
     * Draws picture k (or its mud layer) bent from its own angle to the angle, slope and roll of the
     * car. The bend is exact for points at the middle height zm; above and below it is off by a
     * little (at most half a step of angle times the distance to zm).
     */
    private void place(Gfx g, int k, GImage img, boolean isMud, float opacity, float x, float y, float z, float a, float pitch,
                       float roll, float zm, float alpha) {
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
        if (isMud) {
            float inv = 2f / q;
            int x0, y0;
            synchronized (this) {
                x0 = mudX[k];
                y0 = mudY[k];
            }
            g.image(img, 0, 0, iw, ih, x0 * inv - ox / q, y0 * inv - oy / q, iw * inv, ih * inv);
        } else {
            float inv = 1f / q;
            int x0, y0;
            synchronized (this) {
                x0 = bodyX[k];
                y0 = bodyY[k];
            }
            g.image(img, 0, 0, iw, ih, (x0 - ox) * inv, (y0 - oy) * inv, iw * inv, ih * inv);
        }
        g.restore();
    }

    /** Draws a whole car of a race: the pre-rendered body with its wheels, then the antenna. */
    public void draw(Gfx g, Car c, float pitch, float roll, float time) {
        CarRenderer.antennaState(c.speed() / 600f, time + c.number * 0.37f);
        if (drawBody(g, c.x, c.y, c.z, c.a, pitch, roll, c.dirt, false)) {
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

    /** As above; without bakeNow a missing angle is drawn as a vector model and baked in the background. */
    public void drawStill(Gfx g, float a, float steer, float spin, float time, boolean bakeNow) {
        CarRenderer.antennaState(0.15f, time);
        int parts = CarRenderer.PART_ANTENNA;
        if (!drawBody(g, 0, 0, 0, a, 0, 0, 0, bakeNow)) {
            bakeLater(this);
            parts = CarRenderer.PART_ALL;
        }
        synchronized (TrackTiles.LOCK) {
            CarRenderer.build(style, len, wid, color, design, number, 0, 0, 0, a, 0, 0, steer, spin, parts);
            CarRenderer.renderBuilt(g);
        }
    }
}
