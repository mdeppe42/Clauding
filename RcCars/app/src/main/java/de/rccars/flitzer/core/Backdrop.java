package de.rccars.flitzer.core;

import java.util.ArrayList;

/**
 * Painted scenes behind the menus, seen in perspective (not from above) and built from layers at
 * different depths: far hills, stands, the track, barriers and blurred things right in front of the
 * camera. The camera drifts slowly and pans between the steps of a menu, and the layers slide
 * against each other by their depth, which gives the scene its depth. The layers are painted once
 * into pictures in the background; small moving things (cars, flags, clouds, sparks) are drawn live.
 */
final class Backdrop {
    static final int TRACK = 0, TRACK_DUSK = 1, WORKSHOP = 2, PAINTSHOP = 3, TROPHIES = 4, STADIUM = 5, COUNT = 6;
    /** Largest sideways movement of the camera: pan between the menu steps plus the drift. */
    static final float PAN_MAX = 170f;
    /** Pan of one menu step. */
    static final float STEP = 110f;
    private static final float DRIFT = 34f;
    private static final int CACHE = 4;

    /** Draws extra things into a layer of a scene (in its coordinates, after the layer). */
    interface Hook {
        void live(int layer, Gfx g, float t);
    }

    /** A built scene: one picture per layer, and what the live drawing needs. */
    static final class Built {
        final int scene, vw, quality;
        final float[][] spec;
        final GImage[] img;
        final float[] x0, w;
        /** Pictures of cars for the scene (filled after the layers), see {@link BackdropArt#bakeCars}. */
        volatile BackdropArt.Cars cars;
        volatile boolean done;
        long used;

        Built(int scene, int vw, int quality) {
            this.scene = scene;
            this.vw = vw;
            this.quality = quality;
            spec = BackdropArt.layers(scene);
            img = new GImage[spec.length];
            x0 = new float[spec.length];
            w = new float[spec.length];
            for (int i = 0; i < spec.length; i++) {
                float m = PAN_MAX * spec[i][0] + 8f;
                x0[i] = -m;
                w[i] = vw + 2 * m;
            }
        }

        void dispose() {
            for (int i = 0; i < img.length; i++) {
                if (img[i] != null) img[i].dispose();
                img[i] = null;
            }
            BackdropArt.Cars c = cars;
            if (c != null) c.dispose();
            cars = null;
        }
    }

    private final Game game;
    private BackdropArt art;
    private final ArrayList<Built> cache = new ArrayList<Built>();
    private final ArrayList<Built> queue = new ArrayList<Built>();
    private Thread worker;
    private Built shown, fading;
    private float fadeT, camX, lastT = -1f;
    private boolean panSet;
    private long tick;
    /** Fireworks over the stadium for the award ceremony (0..1); reset after each draw. */
    float party;

    Backdrop(Game game) {
        this.game = game;
    }

    /** Starts building a scene (so it is ready when its menu opens). */
    void prepare(int scene, float vw) {
        request(scene, Math.round(vw));
    }

    /** Frees every built scene except the one on screen (before a race, to save memory). */
    synchronized void trim() {
        for (int i = cache.size() - 1; i >= 0; i--) {
            Built b = cache.get(i);
            if (b == shown || !b.done) continue;
            cache.remove(i);
            b.dispose();
        }
        if (fading != null && !cache.contains(fading)) fading = null;
    }

    private int quality() {
        return game.effectiveQuality();
    }

    private synchronized Built request(int scene, int vw) {
        int q = quality();
        for (int i = 0; i < cache.size(); i++) {
            Built b = cache.get(i);
            if (b.scene == scene && b.vw == vw && b.quality == q) {
                b.used = ++tick;
                return b;
            }
        }
        Built b = new Built(scene, vw, q);
        b.used = ++tick;
        cache.add(b);
        queue.add(b);
        // keep only a few scenes
        while (cache.size() > CACHE) {
            Built old = null;
            for (int i = 0; i < cache.size(); i++) {
                Built c = cache.get(i);
                if (c == b || c == shown || c == fading || !c.done) continue;
                if (old == null || c.used < old.used) old = c;
            }
            if (old == null) break;
            cache.remove(old);
            old.dispose();
        }
        startWorker();
        return b;
    }

    private void startWorker() {
        if (worker != null && worker.isAlive()) return;
        worker = new Thread(new Runnable() {
            @Override
            public void run() {
                while (true) {
                    Built b;
                    synchronized (Backdrop.this) {
                        if (queue.isEmpty()) {
                            worker = null;
                            return;
                        }
                        b = queue.remove(0);
                    }
                    build(b);
                }
            }
        }, "backdrop");
        worker.setPriority(Thread.MIN_PRIORITY);
        worker.start();
    }

    private void build(Built b) {
        BackdropArt painter = new BackdropArt(b.vw, b.quality);
        float qMul = b.quality == 2 ? 1f : (b.quality == 1 ? 0.8f : 0.6f);
        float scale = Math.max(0.5f, game.scale);
        for (int i = 0; i < b.spec.length; i++) {
            float[] s = b.spec[i];
            float res = Math.min(1.6f, s[3] * scale * qMul);
            int pw = Math.max(1, (int) Math.ceil(b.w[i] * res)), ph = Math.max(1, (int) Math.ceil((s[2] - s[1]) * res));
            GImage img = game.platform.createImage(pw, ph, false);
            Gfx g = img.graphics();
            g.save();
            g.scale(pw / b.w[i], ph / (s[2] - s[1]));
            g.translate(-b.x0[i], -s[1]);
            painter.paint(b.scene, i, g, b.x0[i], b.x0[i] + b.w[i]);
            g.restore();
            img.finishDrawing();
            b.img[i] = img;
        }
        synchronized (this) {
            b.done = true;
        }
        b.cars = painter.bakeCars(game, b.scene);
    }

    /**
     * Draws the scene behind a menu. pan is where the camera looks (in steps, -1 .. 1); hook may draw
     * extra things into the layers.
     */
    /** Forgets the scene on show: the next one comes in without a crossfade and the camera jumps. */
    synchronized void cut() {
        shown = null;
        fading = null;
        panSet = false;
    }

    /** Whether the scene is painted and on show. */
    synchronized boolean showing(int scene) {
        return shown != null && shown.scene == scene;
    }

    void draw(Gfx g, float vw, int scene, float pan, Hook hook) {
        float t = game.time;
        float dt = lastT < 0 ? 0f : M.clamp(t - lastT, 0f, 0.1f);
        lastT = t;
        Built want = request(scene, Math.round(vw));
        synchronized (this) {
            if (want.done && want != shown) {
                fading = shown;
                shown = want;
                fadeT = 0;
            }
        }
        float target = M.clamp(pan, -1.2f, 1.2f) * STEP;
        if (!panSet) {
            camX = target;
            panSet = true;
        }
        camX += (target - camX) * (1f - (float) Math.exp(-dt * 2.4f));
        fadeT += dt;
        float drift = DRIFT * (0.72f * M.sin(t * 0.23f) + 0.28f * M.sin(t * 0.53f + 1.3f));
        float cam = camX + drift, camY = 7f * M.sin(t * 0.19f + 0.6f);
        if (art == null || art.vw != Math.round(vw)) art = new BackdropArt(Math.round(vw), quality());
        art.party = party;
        party = 0f;
        Built s = shown, f = fading;
        if (s == null) {
            fallback(g, vw, t);
            return;
        }
        float a = M.clamp(fadeT / 0.5f, 0f, 1f);
        if (f != null && a < 1f && f.done && f.img[0] != null) {
            drawBuilt(g, f, vw, cam, camY, t, null);
            g.setAlpha(a);
            drawBuilt(g, s, vw, cam, camY, t, hook);
            g.setAlpha(1f);
        } else {
            fading = null;
            drawBuilt(g, s, vw, cam, camY, t, hook);
        }
        art.finish(g, s.scene, vw, t);
    }

    private void drawBuilt(Gfx g, Built b, float vw, float cam, float camY, float t, Hook hook) {
        art.sky(g, b.scene, vw, t, -cam * 0.02f);
        for (int i = 0; i < b.spec.length; i++) {
            float[] s = b.spec[i];
            GImage img = b.img[i];
            if (img == null) continue;
            float k = s[0], ox = -cam * k, oy = -camY * k * 0.5f;
            g.image(img, 0, 0, img.width(), img.height(), b.x0[i] + ox, s[1] + oy, b.w[i], s[2] - s[1]);
            g.save();
            g.translate(ox, oy);
            art.live(b.scene, i, g, t, b);
            if (hook != null) hook.live(i, g, t);
            g.restore();
        }
    }

    /** Until the first scene is ready: a plain dark blue gradient. */
    private static void fallback(Gfx g, float vw, float t) {
        g.linearGradient(0, 0, 0xFF1A3A78, 0, Game.VH, 0xFF0B1834);
        g.fillRect(0, 0, vw, Game.VH);
    }
}
