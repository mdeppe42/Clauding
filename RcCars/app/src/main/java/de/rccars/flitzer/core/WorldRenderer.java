package de.rccars.flitzer.core;

/**
 * The view of a running race: holds the {@link World3D} that draws it on the graphics chip, the
 * screen effect settings and what the 3D world shares with the flat painters (tunnel roofs fading
 * around the camera car, puddles, decals, effects around the cars, falling rain, ambient life).
 */
public final class WorldRenderer {
    private final Race race;
    private final Track track;
    private final Theme th;
    final float[] roofAlpha;
    final Ambient ambient;
    float time;
    /** 0 low, 1 medium, 2 high: ambient animation, sunlight and vignette are left out at low quality. */
    public int quality = 2;
    /** Miniature look: blurred bands at the top and the bottom of the picture. */
    public boolean tiltShift;
    /** Programmable screen effects (quality high, setting on). */
    public boolean shaders;
    /** Screen effect settings of the current frame. */
    public final Fx fx = new Fx();
    final boolean evening, rain;
    private final float[] rainPts = new float[4 * 160];
    /** The 3D renderer of the race (null until the track's ground and models are loaded). */
    public World3D w3;

    public WorldRenderer(Race race) {
        this.race = race;
        this.track = race.track;
        this.th = Theme.of(track.def.theme);
        this.ambient = new Ambient(track, th);
        roofAlpha = new float[track.tunnelRanges.size()];
        java.util.Arrays.fill(roofAlpha, 1f);
        evening = race.weather == Settings.EVENING && !th.night;
        rain = race.weather == Settings.RAIN;
        ambient.weather = race.weather;
    }

    /** Ground height under a car (ramps and bridges). */
    float groundAt(Car c, float x, float y) {
        float gz = track.rampHeight(x, y);
        if (c.level == 1) gz = Math.max(gz, track.bridgeHeight(c.idx, x, y));
        return gz;
    }

    public void draw(Gfx g, float sw, float sh, float dt) {
        de.rccars.flitzer.core.gl.GlGfx gg = g.gl();
        if (w3 == null || gg == null) {
            // no OpenGL context (yet): an empty picture
            g.setColor(th.background);
            g.fillRect(0, 0, sw, sh);
            return;
        }
        w3.draw(g, gg, sw, sh, dt);
    }

    boolean carVisible(Car c) {
        if (c.respawn > 0 && c.respawn < 0.75f) return false;
        if (c.ghost > 0 && c.respawn <= 0 && ((int) (c.ghost * 12)) % 2 == 1) return false;
        return true;
    }

    float critterKey(Critter c) {
        switch (c.type) {
            case Critter.PIT:
                return Proj.depth(c.y - 120, 0);
            case Critter.MOLE:
            case Critter.HAND:
                return Proj.depth(c.hy, 0);
            case Critter.WINDMILL:
                return Proj.depth(c.hy + 8, 8);
            case Critter.DUCK:
                return Proj.depth(c.y, 0);
            default:
                return Proj.depth(c.y, c.z);
        }
    }

    /** 1 under the open sky, less under a tunnel roof (none under a closed one). */
    float openSky(Car c) {
        if (c.br >= 0 || c.level != 0 || roofAlpha.length == 0) return 1f;
        int k = track.tunnelAt(c.idx);
        return k < 0 ? 1f : 1f - roofAlpha[k];
    }

    /** Colored light from the underbody tubes, on the ground below the car (drawn before the car). */
    void underglow(Gfx g) {
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (c.design == null || c.design.glow <= 0 || !carVisible(c)) continue;
            int col = Design.GLOW_COLORS[c.design.glow];
            float pulse = 0.85f + 0.15f * M.sin(time * 5f + i);
            g.save();
            g.translate(c.x, Proj.vy(c.y, c.ground));
            g.scale(1f, Proj.K);
            g.rotate(c.a);
            float rx = c.spec.length * 0.7f, ry = c.spec.width * 0.85f;
            if (quality == 2) g.setBlend(Gfx.BLEND_LIGHT);
            g.radialGradient(0, 0, rx, M.alpha(col, (quality == 2 ? 0.8f : 0.5f) * pulse), M.alpha(col, 0f));
            g.fillOval(0, 0, rx, ry);
            g.setBlend(Gfx.BLEND_NORMAL);
            g.restore();
        }
    }

    /** Falling rain in screen space. */
    void rainStreaks(Gfx g, float sw, float sh) {
        int n = quality == 0 ? 50 : (quality == 1 ? 100 : 160);
        float len = sh * 0.035f;
        float[] p = rainPts;
        for (int i = 0; i < n; i++) {
            float hx = Noise.hash(i, 3), hy = Noise.hash(7, i), hs = Noise.hash(i, i + 11);
            float speed = sh * (1.3f + hs * 0.8f);
            float y = ((hy * (sh + 80) + time * speed) % (sh + 80)) - 40;
            float x = ((hx * (sw + 100) - time * speed * 0.18f) % (sw + 100) + sw + 100) % (sw + 100) - 50;
            float l = len * (0.7f + hs * 0.6f);
            p[i * 4] = x;
            p[i * 4 + 1] = y;
            p[i * 4 + 2] = x - l * 0.18f;
            p[i * 4 + 3] = y + l;
        }
        g.setStrokeWidth(Math.max(1f, sh / 600f));
        g.setColor(0x70D8E4EE);
        g.lines(p, n);
    }

    void puddles(Gfx g, float l, float t, float r, float b) {
        for (int i = 0; i < race.pdX.length; i++) {
            float x = race.pdX[i], y = race.pdY[i], rx = race.pdRx[i], ry = race.pdRy[i];
            if (x + rx < l || x - rx > r || (y + rx) * Proj.K < t || (y - rx) * Proj.K > b) continue;
            g.save();
            g.translate(x, y * Proj.K);
            g.scale(1, Proj.K);
            g.rotate(race.pdA[i]);
            g.radialGradient(-rx * 0.2f, -ry * 0.3f, rx * 1.1f, 0x7090A4B8, 0x50384858);
            g.fillOval(0, 0, rx, ry);
            g.setColor(0x40DDEEFF);
            g.fillOval(-rx * 0.25f, -ry * 0.35f, rx * 0.45f, ry * 0.18f);
            // rain rings
            g.setStrokeWidth(1.2f);
            for (int k = 0; k < 3; k++) {
                float ph = (time * 0.9f + k * 0.37f + i * 0.13f) % 1f;
                int cyc = (int) (time * 0.9f + k * 0.37f + i * 0.13f);
                float jx = (Noise.hash(cyc * 7 + k, i) - 0.5f) * rx * 1.1f;
                float jy = (Noise.hash(i, cyc * 5 + k) - 0.5f) * ry * 1.1f;
                g.setColor(M.withAlpha(0xFFE3F2FD, (int) ((1f - ph) * 140)));
                g.strokeCircle(jx, jy, 2f + ph * 10f);
            }
            g.restore();
        }
        // drops hitting the road around the camera
        if (quality == 0) return;
        g.setStrokeWidth(1f);
        float cell = 110f;
        int c0 = (int) (l / cell) - 1, c1 = (int) (r / cell) + 1;
        int r0 = (int) (t / Proj.K / cell) - 1, r1 = (int) (b / Proj.K / cell) + 1;
        for (int cr = r0; cr <= r1; cr++) {
            for (int cc = c0; cc <= c1; cc++) {
                float ph = (time * 1.6f + Noise.hash(cc, cr)) % 1f;
                int cyc = (int) (time * 1.6f + Noise.hash(cc, cr));
                float x = (cc + Noise.hash(cc + cyc * 13, cr)) * cell, y = (cr + Noise.hash(cc, cr + cyc * 17)) * cell;
                g.setColor(M.withAlpha(0xFFE8F0F8, (int) ((1f - ph) * 90)));
                g.save();
                g.translate(x, y * Proj.K);
                g.scale(1, Proj.K);
                g.strokeCircle(0, 0, 1.5f + ph * 7f);
                g.restore();
            }
        }
    }

    /** 0 while a symbol is gone, rising to 1 when it pops back, 1 while it waits. */
    float boxPop(int i) {
        float bt = race.items.boxT[i];
        if (bt <= 0) return 1f;
        return bt < 0.35f ? 1f - bt / 0.35f : 0f;
    }

    void decals(Gfx g, float l, float t, float r, float b) {
        Items it = race.items;
        for (int i = 0; i < Items.MAXS; i++) {
            if (it.sLife[i] <= 0) continue;
            float x = it.sX[i], y = it.sY[i];
            if (x < l - 60 || x > r + 60 || y * Proj.K < t - 60 || y * Proj.K > b + 60) continue;
            ItemPainter.scorch(g, x, y, it.sZ[i], M.clamp(it.sLife[i] / 3f, 0f, 1f));
        }
        for (int i = 0; i < Items.MAXO; i++) {
            if (it.oLife[i] <= 0) continue;
            float x = it.oX[i], y = it.oY[i];
            if (x < l - 60 || x > r + 60 || y * Proj.K < t - 60 || y * Proj.K > b + 60) continue;
            ItemPainter.oil(g, x, y, it.oZ[i], it.oR[i], it.oAge[i] * 2.5f, M.clamp(it.oLife[i] / 2f, 0f, 1f), i * 7 + 3, time);
        }
    }

    void effects(Gfx g, float l, float t, float r, float b) {
        Items it = race.items;
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (!carVisible(c)) continue;
            if (c.shock > 0) ItemPainter.shockArcs(g, c, time);
            if (c.shield > 0) ItemPainter.shieldBubble(g, c, time);
            if (c.phantom > 0) ItemPainter.ghostAura(g, c, time);
            if (c.magnetTarget != null && c.magnetPull > 0) ItemPainter.magnetBeam(g, c, c.magnetTarget, time);
            if (c.jammed > 0) ItemPainter.jammedSparks(g, c, time);
        }
        if (it.jamT > 0) ItemPainter.jamRing(g, it.jamX, it.jamY, it.jamT);
        for (int i = 0; i < Items.MAXE; i++) {
            if (it.eT[i] <= 0) continue;
            ItemPainter.explosion(g, it.eX[i], it.eY[i], it.eZ[i], it.eT[i] / 0.45f);
        }
        for (int i = 0; i < Items.MAXL; i++) {
            if (it.lT[i] <= 0) continue;
            ItemPainter.bolt(g, it.lX[i], it.lY[i], it.lZ[i], it.lSeed[i], it.lT[i] / 0.5f, time);
        }
    }

    /**
     * Sets the look of the whole picture for the scene shaders: glow, color mood per weather and time
     * of day, drops on the lens in the rain and a shock wave around each explosion. sw and sh are the
     * size of the picture in the coordinates of {@link #draw}.
     */
    public void sceneFx(float sw, float sh) {
        fx.time = time;
        fx.shaders = shaders;
        fx.clearShocks();
        Fx.tint(fx.shadowTint, 1f, 1f, 1f);
        Fx.tint(fx.lightTint, 1f, 1f, 1f);
        fx.lensRain = 0;
        if (th.night) {
            fx.saturation = 1.08f;
            fx.contrast = 0.2f;
            fx.vignette = 0.55f;
            fx.bloom = 0.9f;
            fx.bloomThreshold = 0.62f;
            Fx.tint(fx.shadowTint, 0.84f, 0.92f, 1.15f);
            Fx.tint(fx.lightTint, 1.06f, 1.0f, 0.9f);
        } else if (evening) {
            fx.saturation = 1.12f;
            fx.contrast = 0.22f;
            fx.vignette = 0.45f;
            fx.bloom = 0.75f;
            fx.bloomThreshold = 0.7f;
            Fx.tint(fx.shadowTint, 0.95f, 0.86f, 1.08f);
            Fx.tint(fx.lightTint, 1.08f, 0.98f, 0.86f);
        } else if (rain) {
            fx.saturation = 0.85f;
            fx.contrast = 0.15f;
            fx.vignette = 0.4f;
            fx.bloom = 0.3f;
            fx.bloomThreshold = 0.8f;
            Fx.tint(fx.shadowTint, 0.94f, 0.98f, 1.06f);
            fx.lensRain = 1f;
        } else {
            fx.saturation = 1.1f;
            fx.contrast = 0.25f;
            fx.vignette = 0.35f;
            fx.bloom = 0.35f;
            fx.bloomThreshold = 0.82f;
            Fx.tint(fx.shadowTint, 0.94f, 0.98f, 1.06f);
            Fx.tint(fx.lightTint, 1.04f, 1.01f, 0.95f);
        }
        // shock waves: a ring of displaced picture racing outwards from each explosion
        if (w3 != null) w3.shocks(fx, sw, sh);
    }
}
