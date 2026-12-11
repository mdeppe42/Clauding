package de.rccars.flitzer.core;

/**
 * The static part of a track (ground, decorations, shadows, ramps and all static 3D items)
 * pre-rendered in view space into a grid of images. Built tile by tile so a loading screen can
 * show progress.
 */
public final class TrackTiles {
    public static final float TILE = 400f;
    private static final int PAD = 2;
    private static final float BUDGET = 20_000_000f;
    /** Guards the shared scratch buffers of the 3D painters: hold it while drawing 3D things. */
    public static final Object LOCK = TrackTiles.class;

    private final Platform platform;
    private final Track track;
    private final Scenery scenery;
    private final GImage[] tiles;
    private final int cols, rows, px;
    private final float q, ox, oy;
    private final java.util.concurrent.atomic.AtomicInteger next = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger built = new java.util.concurrent.atomic.AtomicInteger();
    private volatile boolean cancelled;
    /** Weather of the race ({@link Settings#SUN} ...): rain makes the roads wet and glossy. */
    public int weather;

    public TrackTiles(Platform p, Track t, Scenery sc, float quality) {
        platform = p;
        track = t;
        scenery = sc;
        ox = -200;
        oy = -320;
        float w = t.worldW + 400, h = t.worldH * Proj.K + 520;
        cols = (int) Math.ceil(w / TILE);
        rows = (int) Math.ceil(h / TILE);
        float qq = Math.min(quality, M.sqrt(BUDGET / (cols * rows * TILE * TILE)));
        qq = M.clamp(qq, 0.4f, 2.2f);
        px = Math.round(TILE * qq);
        q = px / TILE;
        tiles = new GImage[cols * rows];
    }

    public float quality() {
        return q;
    }

    public boolean done() {
        return built.get() >= tiles.length;
    }

    public float progress() {
        return built.get() / (float) tiles.length;
    }

    /** Stops a build running in other threads; the finished tiles are released. */
    public void cancel() {
        cancelled = true;
    }

    public boolean cancelled() {
        return cancelled;
    }

    /** Renders tiles until none is left (or the build is cancelled). Can run in several threads at once. */
    public void work() {
        GroundPainter gp = new GroundPainter(track);
        gp.weather = weather;
        int size = px + 2 * PAD;
        int[] buf = new int[size * size];
        while (!cancelled) {
            int i = next.getAndIncrement();
            if (i >= tiles.length) break;
            int c = i % cols, r = i / cols;
            GImage img = platform.createImage(size, size, true);
            float vx0 = ox + c * TILE - PAD / q, vy0 = oy + r * TILE - PAD / q;
            render(img, track, scenery, gp, vx0, vy0, q, buf);
            tiles[i] = img;
            built.incrementAndGet();
        }
    }

    /** Builds all tiles with the given number of threads (the calling thread is one of them). */
    public void buildAll(int threads) {
        Thread[] helpers = new Thread[Math.max(0, threads - 1)];
        for (int k = 0; k < helpers.length; k++) {
            helpers[k] = new Thread(new Runnable() {
                @Override
                public void run() {
                    work();
                }
            }, "tiles-" + k);
            helpers[k].setPriority(Thread.NORM_PRIORITY - 1);
            helpers[k].start();
        }
        work();
        for (int k = 0; k < helpers.length; k++) {
            try {
                helpers[k].join();
            } catch (InterruptedException e) {
                cancelled = true;
                Thread.currentThread().interrupt();
            }
        }
    }

    public void buildAll() {
        buildAll(1);
    }

    /** Renders the view rectangle starting at (vx0, vy0) at q pixels per view unit into img. */
    public static void render(GImage img, Track t, Scenery sc, GroundPainter gp, float vx0, float vy0, float q, int[] buf) {
        int w = img.width(), h = img.height();
        if (buf == null || buf.length < w * h) buf = new int[w * h];
        Theme th = sc.theme;
        float inv = 1f / q;
        for (int y = 0; y < h; y++) {
            float vy = vy0 + (y + 0.5f) * inv;
            float wy = vy / Proj.K;
            int o = y * w;
            boolean rowOut = wy < 0 || wy > t.worldH;
            for (int x = 0; x < w; x++) {
                float wx = vx0 + (x + 0.5f) * inv;
                if (rowOut || wx < 0 || wx > t.worldW) {
                    buf[o + x] = th.background;
                    continue;
                }
                buf[o + x] = gp.shade(wx, wy, x + Math.round(vx0 * q), y + Math.round(vy0 * q));
            }
        }
        img.setPixels(buf, 0, 0, w, h);
        synchronized (LOCK) {
            renderStatics(img, t, sc, gp, vx0, vy0, q);
        }
    }

    private static void renderStatics(GImage img, Track t, Scenery sc, GroundPainter gp, float vx0, float vy0, float q) {
        int w = img.width(), h = img.height();
        float inv = 1f / q;
        Gfx g = img.graphics();
        g.save();
        g.scale(q, q);
        g.translate(-vx0, -vy0);
        float l = vx0, top = vy0, r = vx0 + w * inv, b = vy0 + h * inv;
        g.clipRect(l, top, r, b);
        paintStatic(g, t, sc, gp, l, top, r, b);
        g.restore();
        img.finishDrawing();
    }

    private static final int[] QBUF = new int[4096];

    /** Everything static over the ground pixels, for the view rectangle l..b. */
    public static void paintStatic(Gfx g, Track t, Scenery sc, GroundPainter gp, float l, float top, float r,
                                                float b) {
        StructurePainter.border(g, t, l, top, r, b);
        // flat decorations in ground coordinates
        g.save();
        g.scale(1, Proj.K);
        gp.decals(g, l - 50, top / Proj.K - 50, r + 50, b / Proj.K + 120);
        g.restore();
        // darkness under tunnels, shadows of bridges
        for (int k = 0; k < t.tunnelRanges.size(); k++) {
            int[] tr = t.tunnelRanges.get(k);
            StructurePainter.tunnelFloor(g, t, tr[0], tr[1]);
        }
        for (int k = 0; k < t.bridgeRanges.size(); k++) {
            int[] br = t.bridgeRanges.get(k);
            StructurePainter.deckShadow(g, t, br[0], br[1]);
        }
        // static shadows
        float m = 260;
        for (int i = 0; i < t.obstacles.size(); i++) {
            Obstacle o = t.obstacles.get(i);
            if (o.dynamic()) continue;
            float vy = o.y * Proj.K;
            if (o.x < l - m || o.x > r + m || vy < top - m || vy > b + m) continue;
            PropPainter.shadow(g, o);
        }
        contactShadows(g, t, l, top, r, b);
        // ramps, flat obstacles, mounds
        Theme th = sc.theme;
        for (int i = 0; i < t.ramps.length; i++) {
            Track.Ramp rp = t.ramps[i];
            float vy = rp.y * Proj.K;
            if (rp.x < l - 200 || rp.x > r + 200 || vy < top - 200 || vy > b + 200) continue;
            StructurePainter.ramp(g, rp, th.theme);
        }
        for (int i = 0; i < sc.flat.size(); i++) {
            Obstacle o = sc.flat.get(i);
            float vy = o.y * Proj.K;
            float e = o.extent() + 30;
            if (o.x < l - e || o.x > r + e || vy < top - e || vy > b + e) continue;
            PropPainter.draw(g, o, 0);
        }
        for (int i = 0; i < t.critterSpawns.size(); i++) {
            float[] cs = t.critterSpawns.get(i);
            int type = (int) cs[0];
            if (type == Critter.MOLE || type == Critter.HAND) CritterPainter.mound(g, type, cs[1], cs[2], 14);
        }
        // static 3D items in depth order
        int n = sc.query(l - 4, top - 4, r + 4, b + 4, QBUF);
        sortByKey(QBUF, n, sc.key);
        for (int k = 0; k < n; k++) {
            int i = QBUF[k];
            if (sc.live[i]) continue;
            sc.draw(g, i, 0);
        }
    }

    /**
     * Ambient occlusion baked into the ground: soft darkening where walls and props stand on it, so
     * nothing seems to float. Independent of the sun, so it also shows in rain and at night.
     */
    private static void contactShadows(Gfx g, Track t, float l, float top, float r, float b) {
        g.save();
        g.scale(1, Proj.K);
        float wt = top / Proj.K, wb = b / Proj.K;
        for (int i = 0; i < t.barriers.size(); i++) {
            Track.Wall w = t.barriers.get(i);
            float[] p = w.pts;
            int n = p.length / 2;
            float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
            for (int k = 0; k < n; k++) {
                x0 = Math.min(x0, p[k * 2]);
                x1 = Math.max(x1, p[k * 2]);
                y0 = Math.min(y0, p[k * 2 + 1]);
                y1 = Math.max(y1, p[k * 2 + 1]);
            }
            if (x1 < l - 40 || x0 > r + 40 || y1 < wt - 60 || y0 > wb + 60) continue;
            float half = WallPainter.half(w.style);
            for (int k = 0; k < 3; k++) {
                g.setStrokeWidth(half * 2f + 30f - k * 10f);
                g.setColor(M.withAlpha(0xFF000000, 14 + k * 7));
                g.strokePoly(p, n, false);
            }
        }
        g.restore();
        for (int i = 0; i < t.obstacles.size(); i++) {
            Obstacle o = t.obstacles.get(i);
            if (o.dynamic() || o.height < 4f) continue;
            float vy = o.y * Proj.K;
            float e = o.extent();
            if (o.x < l - e - 40 || o.x > r + e + 40 || vy < top - e - 40 || vy > b + e + 40) continue;
            switch (o.kind) {
                case Obstacle.TREE:
                case Obstacle.WILLOW:
                case Obstacle.DEADTREE:
                    G3.shadow(g, o.x, o.y, o.r * 1.9f, o.r * 1.7f, 0.3f);
                    break;
                case Obstacle.FLAG:
                case Obstacle.LANTERN:
                case Obstacle.SIGN:
                case Obstacle.REEDS:
                    G3.shadow(g, o.x, o.y, 9f, 7f, 0.25f);
                    break;
                default:
                    if (o.box) G3.shadow(g, o.x, o.y, o.hw + 12f, o.hh + 12f, 0.26f);
                    else G3.shadow(g, o.x, o.y, o.r * 1.35f + 6f, o.r * 1.3f + 6f, 0.26f);
                    break;
            }
        }
    }

    static void sortByKey(int[] idx, int n, float[] key) {
        for (int i = 1; i < n; i++) {
            int v = idx[i];
            float kv = key[v];
            int j = i - 1;
            while (j >= 0 && key[idx[j]] > kv) {
                idx[j + 1] = idx[j];
                j--;
            }
            idx[j + 1] = v;
        }
    }

    public void draw(Gfx g, float l, float t, float r, float b) {
        int c0 = Math.max(0, (int) Math.floor((l - ox) / TILE)), c1 = Math.min(cols - 1, (int) Math.floor((r - ox) / TILE));
        int r0 = Math.max(0, (int) Math.floor((t - oy) / TILE)), r1 = Math.min(rows - 1, (int) Math.floor((b - oy) / TILE));
        for (int rr = r0; rr <= r1; rr++) {
            for (int cc = c0; cc <= c1; cc++) {
                GImage img = tiles[rr * cols + cc];
                if (img == null) continue;
                g.image(img, PAD, PAD, px, px, ox + cc * TILE, oy + rr * TILE, TILE, TILE);
            }
        }
    }

    // ------------------------------------------------------------------ ground map for the shaders

    /** Pixels per view unit and origin of {@link #fxMask}. */
    public static final float MASK_Q = 0.5f, MASK_X0 = -100f, MASK_Y0 = -200f;
    /** Where the ground is water or road (see {@link GroundPainter#fxMask}); null until built. */
    public volatile GImage fxMask;

    /** Builds {@link #fxMask}: water and road, hidden where something stands on the ground. */
    public void buildFxMask() {
        if (cancelled || fxMask != null) return;
        Track t = track;
        GroundPainter gp = new GroundPainter(t);
        int w = Math.round((t.worldW - 2 * MASK_X0) * MASK_Q), h = Math.round((t.worldH * Proj.K - 2 * MASK_Y0) * MASK_Q);
        int[] buf = new int[w * h];
        for (int y = 0; y < h && !cancelled; y++) {
            float wy = (MASK_Y0 + (y + 0.5f) / MASK_Q) / Proj.K;
            for (int x = 0; x < w; x++) {
                float wx = MASK_X0 + (x + 0.5f) / MASK_Q;
                buf[y * w + x] = wx < 0 || wy < 0 || wx > t.worldW || wy > t.worldH ? 0xFF000000 : gp.fxMask(wx, wy);
            }
        }
        if (cancelled) return;
        // things standing on the ground hide it (their pixels must not ripple)
        GImage sil = platform.createImage(w, h, false);
        Gfx g = sil.graphics();
        g.scale(MASK_Q, MASK_Q);
        g.translate(-MASK_X0, -MASK_Y0);
        synchronized (LOCK) {
            Theme th = scenery.theme;
            for (int i = 0; i < t.ramps.length; i++) StructurePainter.ramp(g, t.ramps[i], th.theme);
            int[] idx = new int[Math.max(1, scenery.n)];
            int n = scenery.query(MASK_X0, MASK_Y0, t.worldW - MASK_X0, t.worldH * Proj.K - MASK_Y0, idx);
            sortByKey(idx, n, scenery.key);
            for (int k = 0; k < n; k++) if (!scenery.live[idx[k]]) scenery.draw(g, idx[k], 0);
        }
        sil.finishDrawing();
        int[] a = new int[w * h];
        sil.getPixels(a, 0, 0, w, h);
        sil.dispose();
        for (int i = 0; i < buf.length; i++) {
            float k = 1f - ((a[i] >>> 24) & 0xFF) / 255f;
            if (k >= 1f) continue;
            int c = buf[i];
            int r = Math.round(((c >> 16) & 0xFF) * k), bl = Math.round((c & 0xFF) * k);
            buf[i] = (c & 0xFF00FF00) | (r << 16) | bl;
        }
        GImage img = platform.createImage(w, h, false);
        img.setPixels(buf, 0, 0, w, h);
        img.finishDrawing();
        fxMask = img;
    }

    public void dispose() {
        if (fxMask != null) {
            fxMask.dispose();
            fxMask = null;
        }
        for (int i = 0; i < tiles.length; i++) {
            if (tiles[i] != null) tiles[i].dispose();
            tiles[i] = null;
        }
    }

    /** A small picture of the whole track (for the menu), widthPx pixels wide. */
    public static GImage overview(Platform p, Track t, int widthPx) {
        Scenery sc = new Scenery(t);
        GroundPainter gp = new GroundPainter(t);
        float vx0 = -30, vy0 = -150;
        float vw = t.worldW + 60, vh = t.worldH * Proj.K + 190;
        float q = widthPx / vw;
        int h = Math.round(vh * q);
        GImage img = p.createImage(widthPx, h, true);
        render(img, t, sc, gp, vx0, vy0, q, null);
        // tunnel roofs are dynamic in the race; the overview shows them closed
        synchronized (LOCK) {
            roofs(img, t, vx0, vy0, q);
        }
        return img;
    }

    private static void roofs(GImage img, Track t, float vx0, float vy0, float q) {
        Gfx g = img.graphics();
        g.save();
        g.scale(q, q);
        g.translate(-vx0, -vy0);
        int total = 0;
        for (int k = 0; k < t.tunnelRanges.size(); k++) total += (t.tunnelRanges.get(k)[1] + 1) / 2;
        float[] keys = new float[total];
        int[] codes = new int[total];
        int m = 0;
        for (int k = 0; k < t.tunnelRanges.size(); k++) {
            int[] tr = t.tunnelRanges.get(k);
            for (int c = 0; c < tr[1]; c += 2) {
                float maxY = -1e9f;
                for (int e = 0; e <= 2 && c + e <= tr[1]; e++) {
                    int j = t.wrap(tr[0] + c + e);
                    maxY = Math.max(maxY, Math.max(t.offY(j, t.hwAt(j) + 18), t.offY(j, -t.hwAt(j) - 18)));
                }
                keys[m] = Proj.depth(maxY, 8);
                codes[m++] = (k << 12) | c;
            }
        }
        for (int i = 1; i < m; i++) {
            for (int j = i; j > 0 && keys[j - 1] > keys[j]; j--) {
                float kf = keys[j];
                keys[j] = keys[j - 1];
                keys[j - 1] = kf;
                int kc = codes[j];
                codes[j] = codes[j - 1];
                codes[j - 1] = kc;
            }
        }
        for (int i = 0; i < m; i++) {
            int[] tr = t.tunnelRanges.get(codes[i] >> 12);
            int c = codes[i] & 0xFFF;
            StructurePainter.tunnelRoof(g, t, tr[0], tr[1], c, Math.min(tr[1] - 1, c + 1), tr[2], 1f, 0);
        }
        g.restore();
        img.finishDrawing();
    }

    /** View y offset of the overview image's top edge (for placing markers on it). */
    public static final float OVERVIEW_X0 = -30, OVERVIEW_Y0 = -150;
}
