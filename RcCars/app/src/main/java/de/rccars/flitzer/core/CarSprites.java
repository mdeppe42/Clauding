package de.rccars.flitzer.core;

/**
 * Pre-rendered pictures of one car body at many angles (see {@link CarBaker}), plus a half size mud
 * layer. Drawing picks the nearest angle and bends the picture with an affine transform to the exact
 * angle, slope and roll; the wheels (steering, spinning) and the antenna are drawn live around it.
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
    }

    static String key(int style, float len, float wid, int color, Design d, int number, int angles, float q, int ss, boolean rain,
                      boolean withMud) {
        return style + "|" + len + "|" + wid + "|" + color + "|" + (d == null ? 0 : d.version) + "|" + number + "|" + angles + "|"
                + Math.round(q * 100) + "|" + ss + "|" + rain + "|" + withMud + "|" + Proj.sunKind();
    }

    // ------------------------------------------------------------------ cache

    private static final int CACHE = 7;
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
        while (cache.size() > CACHE) {
            CarSprites old = cache.remove(0);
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
            GImage img = platform.createImage(w, h, false);
            img.setPixels(px, 0, 0, w, h);
            img.finishDrawing();
            GImage mi = null;
            if (mp != null) {
                mi = platform.createImage(mw, mh, false);
                mi.setPixels(mp, 0, 0, mw, mh);
                mi.finishDrawing();
            }
            synchronized (this) {
                mud[k] = mi;
                body[k] = img;
                baked++;
            }
        }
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

    /**
     * Draws the body at world position (x, y, z), yaw a, pitch and roll, with mud of the given amount.
     * Returns false if the picture for this angle is not there (and bakeNow is false).
     */
    public boolean drawBody(Gfx g, float x, float y, float z, float a, float pitch, float roll, float dirt, boolean bakeNow) {
        float step = M.TAU / angles;
        int k = Math.round(a / step) % angles;
        if (k < 0) k += angles;
        GImage img = picture(k, bakeNow);
        if (img == null) return false;
        float ak = k * step;
        // projected axes of the picture (flat at angle ak) and of the car (angle a, pitch, roll)
        float cak = M.cos(ak), sak = M.sin(ak);
        float fx = cak, fy = sak * Proj.K, sxv = -sak, syv = cak * Proj.K;
        float ca = M.cos(a), sa = M.sin(a), cp = M.cos(pitch), sp = M.sin(pitch), cr = M.cos(roll), sr = M.sin(roll);
        float f2x = cp * ca, f2y = cp * sa * Proj.K - sp * Proj.H;
        float wx = sr * sp * ca - cr * sa, wy = sr * sp * sa + cr * ca, wz = -sr * cp;
        float s2x = wx, s2y = wy * Proj.K - wz * Proj.H;
        // inverse of [f s] (columns), det = K
        float det = fx * syv - sxv * fy;
        float i00 = syv / det, i01 = -sxv / det, i10 = -fy / det, i11 = fx / det;
        float m00 = f2x * i00 + s2x * i10, m01 = f2x * i01 + s2x * i11;
        float m10 = f2y * i00 + s2y * i10, m11 = f2y * i01 + s2y * i11;
        g.save();
        g.transform(m00, m10, m01, m11, x, Proj.vy(y, z));
        float inv = 1f / q;
        g.image(img, 0, 0, w, h, -ox * inv, -oy * inv, w * inv, h * inv);
        if (dirt > 0.02f) {
            GImage mi;
            synchronized (this) {
                mi = mud[k];
            }
            if (mi != null) {
                g.setAlpha(M.clamp(dirt, 0f, 1f));
                g.image(mi, 0, 0, mi.width(), mi.height(), -ox * inv, -oy * inv, mi.width() * 2 * inv, mi.height() * 2 * inv);
                g.setAlpha(1f);
            }
        }
        g.restore();
        return true;
    }

    /** Draws a whole car of a race: far wheels, the pre-rendered body, near wheels and antenna. */
    public void draw(Gfx g, Car c, float pitch, float roll, float time) {
        CarRenderer.antennaState(c.speed() / 600f, time + c.number * 0.37f);
        synchronized (TrackTiles.LOCK) {
            CarRenderer.drawParts(g, c, pitch, roll, CarRenderer.PART_FAR);
        }
        if (!drawBody(g, c.x, c.y, c.z, c.a, pitch, roll, c.dirt, false)) {
            synchronized (TrackTiles.LOCK) {
                CarRenderer.drawParts(g, c, pitch, roll, CarRenderer.PART_BODY);
            }
        }
        synchronized (TrackTiles.LOCK) {
            CarRenderer.drawParts(g, c, pitch, roll, CarRenderer.PART_NEAR | CarRenderer.PART_ANTENNA);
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
        synchronized (TrackTiles.LOCK) {
            CarRenderer.build(style, len, wid, color, design, number, 0, 0, 0, a, 0, 0, steer, spin, CarRenderer.PART_FAR);
            CarRenderer.renderBuilt(g);
        }
        if (!drawBody(g, 0, 0, 0, a, 0, 0, 0, bakeNow)) {
            bakeLater(this);
            synchronized (TrackTiles.LOCK) {
                CarRenderer.build(style, len, wid, color, design, number, 0, 0, 0, a, 0, 0, steer, spin, CarRenderer.PART_BODY);
                CarRenderer.renderBuilt(g);
            }
        }
        synchronized (TrackTiles.LOCK) {
            CarRenderer.build(style, len, wid, color, design, number, 0, 0, 0, a, 0, 0, steer, spin,
                    CarRenderer.PART_NEAR | CarRenderer.PART_ANTENNA);
            CarRenderer.renderBuilt(g);
        }
    }
}
