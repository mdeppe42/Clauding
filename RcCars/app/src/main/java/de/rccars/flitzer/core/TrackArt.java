package de.rccars.flitzer.core;

/**
 * Pictures painted from a track on the processor: the overview for the menu and the editor, and the
 * flat things the ground textures of the 3D world are made of (borders, decals, tunnel floors, static
 * shadows). Also the lock of the shared scratch buffers of the painters.
 */
public final class TrackArt {
    /** Guards the shared scratch buffers of the 3D painters: hold it while drawing 3D things. */
    public static final Object LOCK = TrackArt.class;
    /** View position of the overview image's top left corner (for placing markers on it). */
    public static final float OVERVIEW_X0 = -30, OVERVIEW_Y0 = -150;
    private static final int[] QBUF = new int[4096];

    private TrackArt() {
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
    static void contactShadows(Gfx g, Track t, float l, float top, float r, float b) {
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
}
