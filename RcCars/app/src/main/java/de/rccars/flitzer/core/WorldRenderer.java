package de.rccars.flitzer.core;

/**
 * Draws a running race: the pre-rendered track images, tire marks, shadows, then all moving things
 * and tunnel roofs sorted by depth (with static items drawn again where they hide something),
 * particles and the atmosphere (night, fog, light pools, vignette).
 */
public final class WorldRenderer {
    private static final int T_CAR = 1, T_CRIT = 2, T_DYN = 3, T_PICK = 4, T_LIVE = 5, T_STAT = 6, T_ROOF = 7, T_PROJ = 8, T_GANTRY = 9;

    private final Race race;
    private final Track track;
    private final Theme th;
    public final Scenery scenery;
    private final TrackTiles tiles;
    final float[] roofAlpha;
    final Ambient ambient;

    private long[] items = new long[512];
    private int count;
    private final int[] qbuf = new int[512];
    private boolean[] marked;
    private final int[] markList;
    private int[] liveIdx;
    float time;
    private float camVX, camVY;
    /** 0 low, 1 medium, 2 high: ambient animation, sunlight and vignette are left out at low quality. */
    public int quality = 2;
    /** Miniature look: blurred bands at the top and the bottom of the picture. */
    public boolean tiltShift;
    /** Programmable screen effects (quality high, setting on). */
    public boolean shaders;
    /** Screen effect settings of the current frame. */
    public final Fx fx = new Fx();
    /** Pre-rendered car bodies (same order as the race's cars); null entries are drawn as vectors. */
    public CarSprites[] sprites;
    final boolean evening, rain;
    private final float[] rainPts = new float[4 * 160];

    // per car slope for drawing
    private final float[] lastPitch, lastRoll;

    public WorldRenderer(Race race, Scenery sc, TrackTiles tiles) {
        this.race = race;
        this.track = race.track;
        this.th = Theme.of(track.def.theme);
        this.scenery = sc;
        this.tiles = tiles;
        this.ambient = new Ambient(track, th);
        roofAlpha = new float[track.tunnelRanges.size()];
        java.util.Arrays.fill(roofAlpha, 1f);
        marked = new boolean[sc.n];
        markList = new int[Math.max(64, sc.n)];
        int nl = 0;
        for (int i = 0; i < sc.n; i++) if (sc.live[i]) nl++;
        liveIdx = new int[nl];
        nl = 0;
        for (int i = 0; i < sc.n; i++) if (sc.live[i]) liveIdx[nl++] = i;
        lastPitch = new float[race.cars.length];
        lastRoll = new float[race.cars.length];
        evening = race.weather == Settings.EVENING && !th.night;
        rain = race.weather == Settings.RAIN;
        ambient.weather = race.weather;
    }

    private void add(int type, int idx, float key) {
        if (count == items.length) items = java.util.Arrays.copyOf(items, count * 2);
        long k = Float.floatToIntBits(key + 100000f);
        items[count++] = (k << 32) | ((long) type << 24) | (idx & 0xFFFFFF);
    }

    /** Ground height under a car (ramps and bridges). */
    float groundAt(Car c, float x, float y) {
        float gz = track.rampHeight(x, y);
        if (c.level == 1) gz = Math.max(gz, track.bridgeHeight(c.idx, x, y));
        return gz;
    }

    /** The 3D renderer that draws the race instead while OpenGL is on (null: pictures). */
    public World3D w3;
    /** The last picture came from the 3D renderer. */
    private boolean drew3;

    public void draw(Gfx g, float sw, float sh, float dt) {
        de.rccars.flitzer.core.gl.GlGfx gg = g.gl();
        drew3 = w3 != null && gg != null;
        if (drew3) {
            w3.draw(g, gg, sw, sh, dt);
            return;
        }
        time += dt;
        if (shaders) gatherLights();
        float s = sh / race.viewH;
        float cx = race.camX + race.shakeX, cy = race.camY * Proj.K + race.shakeY;
        // keep the view inside the world
        float hw = sw / 2 / s, hh = sh / 2 / s;
        if (track.worldW + 40 > 2 * hw) cx = M.clamp(cx, hw - 20, track.worldW + 20 - hw);
        float vTop = -70, vBot = track.worldH * Proj.K + 20;
        if (vBot - vTop > 2 * hh) cy = M.clamp(cy, vTop + hh, vBot - hh);
        camVX = cx;
        camVY = cy;
        float l = cx - hw, r = cx + hw, t = cy - hh, b = cy + hh;
        g.setColor(th.background);
        g.fillRect(0, 0, sw, sh);
        g.save();
        g.translate(sw / 2, sh / 2);
        g.scale(s, s);
        g.translate(-cx, -cy);

        // the ground (with tire marks, wakes and what swims below the surface) goes through the water
        // and rain shader when it is on
        GImage mask = tiles != null ? tiles.fxMask : null;
        boolean groundFx = shaders && mask != null && g.beginFx(Fx.GROUND);
        if (tiles != null) tiles.draw(g, l, t, r, b);

        // tire marks
        g.save();
        g.scale(1, Proj.K);
        race.skids.draw(g, l, t / Proj.K, r, b / Proj.K + 40, 3.4f);
        g.restore();
        race.wakes.draw(g, l, t, r, b);
        if (quality > 0) ambient.under(g, l, t, r, b, time);
        if (groundFx) {
            groundFx(mask);
            g.endFx(Fx.GROUND, fx);
        }
        decals(g, l, t, r, b);
        if (rain) puddles(g, l, t, r, b);
        if (rain && quality == 2) wetReflections(g);

        float ml = l - 120, mr = r + 120, mt = t - 160, mb = b + 160;
        // shadows of moving things
        for (int i = 0; i < race.critters.length; i++) {
            Critter c = race.critters[i];
            float vy = c.y * Proj.K;
            if (c.x < ml || c.x > mr || vy < mt || vy > mb) continue;
            CritterPainter.shadow(g, c);
        }
        for (int i = 0; i < race.dynamics.size(); i++) {
            Obstacle o = race.dynamics.get(i);
            float vy = o.y * Proj.K;
            if (o.x < ml || o.x > mr || vy < mt || vy > mb) continue;
            PropPainter.shadow(g, o);
        }
        Items it = race.items;
        for (int i = 0; i < it.boxX.length; i++) {
            float pop = boxPop(i);
            if (pop <= 0) continue;
            float px = it.boxX[i], py = it.boxY[i];
            if (px < ml || px > mr || py * Proj.K < mt || py * Proj.K > mb) continue;
            ItemPainter.symbolGlow(g, px, py, it.boxKind[i], pop, time);
        }
        for (int i = 0; i < Items.MAXP; i++) {
            if (it.pType[i] == Items.NONE) continue;
            float px = it.pX[i], py = it.pY[i];
            if (px < ml || px > mr || py * Proj.K < mt || py * Proj.K > mb) continue;
            float gz = it.pLevel[i] == 1 ? 0 : track.rampHeight(px, py);
            ItemPainter.shadow(g, px, py, it.pZ[i] - gz, it.pType[i] == Items.BOMB ? 9f : 7f);
        }
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (!carVisible(c)) continue;
            CarRenderer.shadow(g, c, groundAt(c, c.x, c.y));
        }
        underglow(g);

        // collect depth sorted items
        count = 0;
        java.util.Arrays.fill(marked, false);
        int nMarked = 0;
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (!carVisible(c)) continue;
            int deck = deckRange(c);
            float key = c.level == 1 || deck >= 0 ? Proj.depth(c.y + 2 * track.hwAt(c.idx) + 40, c.z) : Proj.depth(c.y, c.z);
            add(T_CAR, i, key);
            float hl = c.spec.length * 0.62f + 6;
            nMarked = markOccluders(c.x - hl, Proj.vy(c.y - hl, c.z + 40), c.x + hl, Proj.vy(c.y + hl, c.z), key, nMarked, deck);
        }
        for (int i = 0; i < race.critters.length; i++) {
            Critter c = race.critters[i];
            float vy = c.y * Proj.K;
            float e = CritterPainter.extent(c);
            if (c.x + e < ml || c.x - e > mr || vy < mt || vy - CritterPainter.top(c) * Proj.H > mb + 200) continue;
            float key = critterKey(c);
            add(T_CRIT, i, key);
            if (c.type == Critter.PIT || c.type == Critter.BAT) continue;
            nMarked = markOccluders(c.x - e, Proj.vy(c.y - e, CritterPainter.top(c)), c.x + e, Proj.vy(c.y + e, 0), key, nMarked);
        }
        for (int i = 0; i < race.dynamics.size(); i++) {
            Obstacle o = race.dynamics.get(i);
            float vy = o.y * Proj.K;
            if (o.x < ml || o.x > mr || vy < mt || vy > mb) continue;
            float key = Proj.depth(o.y, 0);
            add(T_DYN, i, key);
            float e = o.r + 6;
            nMarked = markOccluders(o.x - e, Proj.vy(o.y - e, o.height + 6), o.x + e, Proj.vy(o.y + e, 0), key, nMarked);
        }
        for (int i = 0; i < it.boxX.length; i++) {
            if (boxPop(i) <= 0) continue;
            float px = it.boxX[i], py = it.boxY[i];
            if (px < ml || px > mr || py * Proj.K < mt || py * Proj.K > mb) continue;
            add(T_PICK, i, Proj.depth(py, 16));
        }
        for (int i = 0; i < Items.MAXP; i++) {
            if (it.pType[i] == Items.NONE) continue;
            float px = it.pX[i], py = it.pY[i];
            if (px < ml || px > mr || py * Proj.K < mt || py * Proj.K > mb) continue;
            float key = Proj.depth(py, it.pZ[i]);
            add(T_PROJ, i, key);
            nMarked = markOccluders(px - 16, Proj.vy(py - 16, it.pZ[i] + 20), px + 16, Proj.vy(py + 16, 0), key, nMarked);
        }
        for (int k = 0; k < liveIdx.length; k++) {
            int i = liveIdx[k];
            if (scenery.r[i] < ml || scenery.l[i] > mr || scenery.bt[i] < mt || scenery.t[i] > mb) continue;
            add(T_LIVE, i, scenery.key[i]);
        }
        // anything static in front of a marked item that overlaps it must be drawn again too
        for (int k = 0; k < nMarked; k++) {
            int i = markList[k];
            int n = scenery.query(scenery.l[i], scenery.t[i], scenery.r[i], scenery.bt[i], qbuf);
            for (int q = 0; q < n; q++) {
                int j = qbuf[q];
                if (marked[j] || scenery.live[j] || scenery.key[j] <= scenery.key[i]) continue;
                if (nMarked >= markList.length) break;
                marked[j] = true;
                markList[nMarked++] = j;
            }
        }
        for (int k = 0; k < nMarked; k++) add(T_STAT, markList[k], scenery.key[markList[k]]);
        addRoofs(ml, mr, mt, mb, dt);
        if (gantryVisible(ml, mr, mt, mb)) add(T_GANTRY, 0, Proj.depth(gantryFrontY(), 0));

        PropPainter.setPushers(race.cars);
        java.util.Arrays.sort(items, 0, count);
        for (int k = 0; k < count; k++) {
            long item = items[k];
            int type = (int) ((item >>> 24) & 0xFF), idx = (int) (item & 0xFFFFFF);
            switch (type) {
                case T_CAR:
                    drawCar(g, idx);
                    break;
                case T_CRIT:
                    CritterPainter.draw(g, race.critters[idx], time);
                    break;
                case T_DYN:
                    PropPainter.draw(g, race.dynamics.get(idx), time);
                    break;
                case T_PICK:
                    ItemPainter.symbol(g, it.boxX[idx], it.boxY[idx], it.boxKind[idx], idx, time, boxPop(idx));
                    break;
                case T_PROJ:
                    if (it.pType[idx] == Items.MISSILE) ItemPainter.missile(g, it.pX[idx], it.pY[idx], it.pZ[idx], it.pA[idx], time);
                    else ItemPainter.bomb(g, it.pX[idx], it.pY[idx], it.pZ[idx], it.pLife[idx], time);
                    break;
                case T_LIVE:
                case T_STAT:
                    scenery.draw(g, idx, time);
                    break;
                case T_ROOF:
                    drawRoof(g, idx);
                    break;
                case T_GANTRY:
                    drawGantry(g);
                    break;
                default:
                    break;
            }
        }

        drawGhost(g);
        race.particles.draw(g, l, t, r, b);
        effects(g, l, t, r, b);
        if (quality > 0) {
            ambient.over(g, l, t, r, b, time, race.cars);
            ambient.quality = quality;
            ambient.life(g, l, t, r, b, time, race.cars);
        }
        if (th.night && quality > 0) nightLights(g, l, t, r, b);
        g.restore();
        atmosphere(g, sw, sh);
        missileMarks(g, sw, sh);
    }

    // ------------------------------------------------------------------ missile crosshairs

    private final float[] arc = new float[18];

    /**
     * A red crosshair on every car a missile is after (tighter once the missile has locked on), and a
     * lighter one on the car the player's own missile would chase.
     */
    private void missileMarks(Gfx g, float sw, float sh) {
        Items it = race.items;
        float s = sh / race.viewH;
        for (int i = 0; i < Items.MAXP; i++) {
            Car tg = it.missileTarget(i);
            if (tg == null || !carVisible(tg) || tg.finished) continue;
            float in = M.clamp(it.pAge[i] / 0.25f, 0f, 1f);
            crosshair(g, tg, s, sw, sh, it.missileLocked(i) ? 1f : 0.5f, in, true);
        }
        Car p = race.player;
        if (p != null && p.item == Items.MISSILE && !p.finished && race.state == Race.RUNNING) {
            Car tg = it.aimFor(p);
            if (tg != null && carVisible(tg)) crosshair(g, tg, s, sw, sh, 0f, 1f, false);
        }
    }

    private void crosshair(Gfx g, Car c, float s, float sw, float sh, float lock, float in, boolean live) {
        float px = (c.x - camVX) * s + sw / 2, py = (Proj.vy(c.y, c.z + 10) - camVY) * s + sh / 2;
        float base = c.spec.length * 0.62f * s;
        if (px < -base * 2 || px > sw + base * 2 || py < -base * 2 || py > sh + base * 2) return;
        // zooms in when it appears, breathes while the missile searches, sits tight once locked
        float r = base * (1f + 1.4f * (1f - in)) * (1f + (live ? 0.14f * (1f - lock) * M.sin(time * 12f) : 0.06f * M.sin(time * 4f)));
        r *= 1f - 0.18f * lock;
        int col = live ? 0xFFFF3B30 : 0xFFFFF3E0;
        float a = live ? in : 0.75f;
        float spin = time * (live ? 2.6f + 3f * lock : 1.2f);
        float w = Math.max(1.5f, (live ? 3.2f : 2.2f) * s);
        for (int pass = 0; pass < 2; pass++) {
            g.setStrokeWidth(pass == 0 ? w + 2.4f * s : w);
            g.setColor(pass == 0 ? M.alpha(0x99000000, a) : M.alpha(col, a));
            // four turning ring segments
            for (int q = 0; q < 4; q++) {
                float a0 = spin + q * M.PI / 2 + 0.22f;
                for (int k = 0; k < 9; k++) {
                    float t = a0 + k * (M.PI / 2 - 0.44f) / 8f;
                    arc[k * 2] = px + M.cos(t) * r;
                    arc[k * 2 + 1] = py + M.sin(t) * r;
                }
                g.strokePoly(arc, 9, false);
            }
            // ticks pointing at the car
            float t1 = r * 1.28f, t2 = r * 0.62f;
            g.line(px - t1, py, px - t2, py);
            g.line(px + t2, py, px + t1, py);
            g.line(px, py - t1, px, py - t2);
            g.line(px, py + t2, px, py + t1);
        }
        g.setColor(M.alpha(col, a * (live ? 0.9f : 0.6f)));
        g.fillCircle(px, py, Math.max(2f, 3f * s));
        if (live && lock > 0.9f) {
            g.setColor(M.alpha(col, 0.22f + 0.12f * M.sin(time * 20f)));
            g.fillCircle(px, py, r * 0.55f);
        }
        g.setStrokeWidth(1f);
    }

    // ------------------------------------------------------------------ light on the cars

    /** Per scene light: x, y, z, reach, red, green, blue, strength, direction x, y (0, 0: all round), owner car. */
    private static final int SL = 11, MAXSL = 48;
    private final float[] sceneLights = new float[MAXSL * SL];
    private int nSceneLights;
    private final CarLights carLights = new CarLights();

    private void sceneLight(float x, float y, float z, float reach, float r, float gr, float b, float strength, float dx, float dy,
                            int owner) {
        if (nSceneLights >= MAXSL || strength <= 0.01f) return;
        int o = nSceneLights++ * SL;
        float[] a = sceneLights;
        a[o] = x;
        a[o + 1] = y;
        a[o + 2] = z;
        a[o + 3] = reach;
        a[o + 4] = r;
        a[o + 5] = gr;
        a[o + 6] = b;
        a[o + 7] = strength;
        a[o + 8] = dx;
        a[o + 9] = dy;
        a[o + 10] = owner;
    }

    /**
     * Collects what shines on the cars this frame: explosions, lightning, missile flames and turbo
     * flames always; at dusk and at night also headlights, tail and brake lights, lanterns and
     * pumpkins. The light shader brightens the pre-rendered cars with the strongest of them.
     */
    private void gatherLights() {
        nSceneLights = 0;
        Items it = race.items;
        for (int i = 0; i < Items.MAXE; i++) {
            if (it.eT[i] <= 0) continue;
            float k = M.clamp(it.eT[i] / 0.45f, 0f, 1f);
            sceneLight(it.eX[i], it.eY[i], it.eZ[i] + 16, 125f, 1f, 0.6f, 0.24f, 2.6f * (float) Math.pow(k, 1.2), 0, 0, -1);
        }
        for (int i = 0; i < Items.MAXL; i++) {
            if (it.lT[i] <= 0) continue;
            float k = M.clamp(it.lT[i] / 0.5f, 0f, 1f);
            float flick = 0.75f + 0.25f * M.sin(time * 47 + i * 3);
            sceneLight(it.lX[i], it.lY[i], it.lZ[i] + 30, 135f, 0.62f, 0.78f, 1f, 2.3f * k * flick, 0, 0, -1);
        }
        for (int i = 0; i < Items.MAXP; i++) {
            if (it.pType[i] != Items.MISSILE) continue;
            float ca = M.cos(it.pA[i]), sa = M.sin(it.pA[i]);
            sceneLight(it.pX[i] - ca * 10, it.pY[i] - sa * 10, it.pZ[i] + 4, 55f, 1f, 0.55f, 0.2f, 1.3f, 0, 0, -1);
        }
        boolean dark = th.night || evening;
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (!carVisible(c)) continue;
            float ca = M.cos(c.a), sa = M.sin(c.a), half = c.spec.length * 0.5f;
            if (c.turbo > 0) {
                sceneLight(c.x - ca * (half + 8), c.y - sa * (half + 8), c.z + 8, 55f, 1f, 0.58f, 0.25f, dark ? 1.3f : 0.7f, 0, 0,
                        i);
            }
            if (!dark || openSky(c) < 0.5f) continue;
            float head = th.night ? 1.3f : 0.8f;
            sceneLight(c.x + ca * (half + 4), c.y + sa * (half + 4), c.z + 8, 85f, 1f, 0.95f, 0.82f, head, ca, sa, i);
            boolean brake = c.inBrake > 0 && !c.finished;
            sceneLight(c.x - ca * half, c.y - sa * half, c.z + 9, 32f, 1f, 0.12f, 0.1f, brake ? 1.4f : 0.45f, -ca, -sa, i);
        }
        if (th.night) {
            for (int i = 0; i < race.statics.size(); i++) {
                Obstacle o = race.statics.get(i);
                if (o.kind != Obstacle.LANTERN) continue;
                float flick = 0.88f + 0.12f * M.sin(time * 11 + i) * M.sin(time * 6.3f + i * 2);
                sceneLight(o.x, o.y, o.height, 130f, 1f, 0.8f, 0.5f, 1.25f * flick, 0, 0, -1);
            }
            for (int i = 0; i < race.dynamics.size(); i++) {
                Obstacle o = race.dynamics.get(i);
                if (o.kind != Obstacle.PUMPKIN) continue;
                sceneLight(o.x, o.y, o.r, 65f, 1f, 0.55f, 0.15f, 0.9f, 0, 0, -1);
            }
        }
    }

    /** The strongest lights on car i (relative to it), or null if none reaches it. */
    private CarLights lightsFor(int i) {
        Car c = race.cars[i];
        CarLights l = carLights;
        l.clear();
        float[] a = sceneLights;
        for (int k = 0; k < nSceneLights; k++) {
            int o = k * SL;
            if ((int) a[o + 10] == i) continue;
            float dx = a[o] - c.x, dy = a[o + 1] - c.y, dz = a[o + 2] - c.z;
            float reach = a[o + 3];
            if (dx * dx + dy * dy > 36f * reach * reach) continue;
            float strength = a[o + 7];
            float ux = a[o + 8], uy = a[o + 9];
            if (ux != 0 || uy != 0) {
                // a lamp that shines one way: only what lies in front of it
                float d = M.sqrt(dx * dx + dy * dy) + 1e-3f;
                float facing = -(dx * ux + dy * uy) / d;
                strength *= M.clamp((facing + 0.25f) / 0.75f, 0f, 1f);
            }
            l.offer(dx, dy, dz, reach, a[o + 4], a[o + 5], a[o + 6], strength);
        }
        return l.n > 0 ? l : null;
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

    private int markOccluders(float l, float t, float r, float b, float key, int nMarked) {
        return markOccluders(l, t, r, b, key, nMarked, -1);
    }

    /**
     * Marks the static items in front of something so they are drawn again over it. A car that rides
     * on a bridge or its ramps (deck: the bridge's index) lies on that deck, so the deck and its
     * railings never cover it; their depth keys (one per chunk) would hide it on the slopes.
     */
    private int markOccluders(float l, float t, float r, float b, float key, int nMarked, int deck) {
        int n = scenery.query(l, t, r, b, qbuf);
        int d0 = 0, dn = -1;
        if (deck >= 0) {
            int[] rg = track.bridgeRanges.get(deck);
            d0 = track.wrap(rg[0] - 2);
            dn = rg[1] + 4;
        }
        for (int q = 0; q < n; q++) {
            int i = qbuf[q];
            if (marked[i] || scenery.live[i] || scenery.key[i] <= key) continue;
            if (dn >= 0 && (scenery.kind[i] == Scenery.DECK || scenery.kind[i] == Scenery.RAIL)
                    && track.wrap(scenery.a[i] - d0) <= dn) continue;
            if (nMarked >= markList.length) break;
            marked[i] = true;
            markList[nMarked++] = i;
        }
        return nMarked;
    }

    /**
     * The bridge a car is driving on, ramps included (also at the foot of a ramp, where it still
     * counts as on the ground), or -1 (on the ground, on a shortcut or under a bridge).
     */
    int deckRange(Car c) {
        if (c.br >= 0 || c.respawn > 0 || track.bridgeRanges.isEmpty()) return -1;
        if (Math.abs(track.lateral(c.idx, c.x, c.y)) > track.hwAt(c.idx) + 26) return -1;
        for (int k = 0; k < track.bridgeRanges.size(); k++) {
            int[] rg = track.bridgeRanges.get(k);
            if (track.wrap(c.idx - rg[0]) > rg[1] + 1 && track.wrap(rg[0] - c.idx) > 1) continue;
            if (c.level == 1 || c.z >= track.bridgeHeight(c.idx, c.x, c.y) - 14f) return k;
        }
        return -1;
    }

    private void drawCar(Gfx g, int i) {
        Car c = race.cars[i];
        float extraP = 0, extraR = 0;
        if (!c.air) {
            float ca = M.cos(c.a), sa = M.sin(c.a);
            float L = c.spec.length * 0.36f, W = c.spec.width * 0.4f;
            float gf = groundAt(c, c.x + ca * L, c.y + sa * L), gb = groundAt(c, c.x - ca * L, c.y - sa * L);
            float gl = groundAt(c, c.x + sa * W, c.y - ca * W), gr = groundAt(c, c.x - sa * W, c.y + ca * W);
            extraP = (float) Math.atan2(gf - gb, 2 * L);
            extraR = (float) Math.atan2(gl - gr, 2 * W);
            lastPitch[i] = extraP;
            lastRoll[i] = extraR;
        } else {
            lastPitch[i] *= 0.96f;
            lastRoll[i] *= 0.9f;
            extraP = lastPitch[i];
            extraR = lastRoll[i];
        }
        CarSprites sp = sprites != null && i < sprites.length ? sprites[i] : null;
        // a ghost car is see-through
        float ga = c.phantom > 0 ? 0.42f + 0.1f * M.sin(time * 5f) + 0.5f * M.clamp(1f - c.phantom / 0.5f, 0f, 1f) : 1f;
        if (ga < 1f) g.setAlpha(ga);
        if (sp != null) sp.draw(g, c, c.pitch + extraP, c.roll + extraR, time, shaders ? lightsFor(i) : null);
        else CarRenderer.draw(g, c, extraP, extraR);
        if (ga < 1f) g.setAlpha(1f);
        if (c == race.player && race.player != null && race.cars.length > 1) {
            // small marker above the player's car
            float mx = c.x, my = Proj.vy(c.y, c.z + 42);
            g.setColor(0xCCFFFFFF);
            float bob = M.sin(time * 4) * 2;
            float[] p = TRI;
            p[0] = mx - 6;
            p[1] = my - 8 + bob;
            p[2] = mx + 6;
            p[3] = my - 8 + bob;
            p[4] = mx;
            p[5] = my + bob;
            if (race.state == Race.COUNTDOWN || race.stateTime < 4f && race.state == Race.RUNNING) g.fillPoly(p, 3);
        }
    }

    private static final float[] TRI = new float[6];

    // ------------------------------------------------------------------ start gantry with lights

    private static final float GANTRY_Z = 74f;
    private final float[] gq = new float[8];

    private boolean gantryVisible(float ml, float mr, float mt, float mb) {
        float x = track.px[0], y = track.py[0] * Proj.K;
        return x > ml - 150 && x < mr + 150 && y > mt - 150 && y < mb + 200;
    }

    private float gantryFrontY() {
        float ny = track.tx[0], w = track.hwAt(0) + 18;
        return track.py[0] + Math.abs(ny * w);
    }

    /**
     * A bridge over the start line with three lamps: they light up red one by one during the countdown,
     * turn green at the start and go dark a few seconds later.
     */
    void drawGantry(Gfx g) {
        float x0 = track.px[0], y0 = track.py[0], tx = track.tx[0], ty = track.ty[0];
        float nx = -ty, ny = tx, w = track.hwAt(0) + 18;
        float ax = x0 + nx * w, ay = y0 + ny * w, bx = x0 - nx * w, by = y0 - ny * w;
        // posts, the one further back first
        boolean aBack = ay < by;
        post(g, aBack ? ax : bx, aBack ? ay : by);
        float z0 = GANTRY_Z, z1 = GANTRY_Z + 13, th = 4f;
        // top of the beam
        gq[0] = ax - tx * th;
        gq[1] = Proj.vy(ay - ty * th, z1);
        gq[2] = bx - tx * th;
        gq[3] = Proj.vy(by - ty * th, z1);
        gq[4] = bx + tx * th;
        gq[5] = Proj.vy(by + ty * th, z1);
        gq[6] = ax + tx * th;
        gq[7] = Proj.vy(ay + ty * th, z1);
        g.setColor(0xFF90A4AE);
        g.fillPoly(gq, 4);
        // the face turned to the camera, checkered
        float sgn = ty >= 0 ? 1f : -1f;
        int cells = 14;
        for (int k = 0; k < cells; k++) {
            float u0 = k / (float) cells, u1 = (k + 1) / (float) cells;
            for (int row = 0; row < 2; row++) {
                float za = z0 + row * (z1 - z0) / 2, zb = za + (z1 - z0) / 2;
                float px0 = M.lerp(ax, bx, u0) + tx * th * sgn, py0 = M.lerp(ay, by, u0) + ty * th * sgn;
                float px1 = M.lerp(ax, bx, u1) + tx * th * sgn, py1 = M.lerp(ay, by, u1) + ty * th * sgn;
                gq[0] = px0;
                gq[1] = Proj.vy(py0, zb);
                gq[2] = px1;
                gq[3] = Proj.vy(py1, zb);
                gq[4] = px1;
                gq[5] = Proj.vy(py1, za);
                gq[6] = px0;
                gq[7] = Proj.vy(py0, za);
                g.setColor(((k + row) & 1) == 0 ? 0xFFF5F5F5 : 0xFF263238);
                g.fillStrokePoly(gq, 4);
            }
        }
        // lamps hanging below the middle of the beam
        int lit = 0;
        boolean go = false, on = true;
        if (race.state == Race.COUNTDOWN) {
            lit = race.countdown > 3.2f ? 0 : M.clamp(3 - (int) Math.ceil(race.countdown) + 1, 0, 3);
        } else if (race.stateTime < 3f && race.state == Race.RUNNING) {
            go = true;
        } else {
            on = false;
        }
        for (int k = 0; k < 3; k++) {
            float u = 0.5f + (k - 1) * 0.11f;
            float lx = M.lerp(ax, bx, u) + tx * th * sgn, ly = M.lerp(ay, by, u) + ty * th * sgn;
            float sx = lx, sy = Proj.vy(ly, z0 - 7);
            g.setColor(0xFF1C1C1C);
            g.fillRoundRect(sx - 8, sy - 9, sx + 8, sy + 9, 4);
            int col = go ? 0xFF76FF03 : (on && k < lit ? 0xFFFF1744 : 0xFF3A2020);
            g.setColor(col);
            g.fillCircle(sx, sy, 5.5f);
            if (go || (on && k < lit)) {
                if (quality == 2) g.setBlend(Gfx.BLEND_LIGHT);
                g.radialGradient(sx, sy, 22, M.alpha(col, 0.75f), M.alpha(col, 0f));
                g.fillCircle(sx, sy, 22);
                g.setBlend(Gfx.BLEND_NORMAL);
                g.setColor(0xAAFFFFFF);
                g.fillCircle(sx - 1.5f, sy - 1.5f, 1.8f);
            }
        }
        post(g, aBack ? bx : ax, aBack ? by : ay);
        g.setColor(0xFF000000);
    }

    void post(Gfx g, float x, float y) {
        G3.cylinder(g, x, y, 0, 3.2f, GANTRY_Z + 13, 0xFF78909C);
        G3.box(g, x, y, 0, 6, 6, 4, 0xFF546E7A);
    }

    // ------------------------------------------------------------------ tunnels

    private void addRoofs(float ml, float mr, float mt, float mb, float dt) {
        Car f = race.focus();
        for (int k = 0; k < track.tunnelRanges.size(); k++) {
            int[] tr = track.tunnelRanges.get(k);
            boolean inside = false;
            if (f.br < 0) {
                int rel = track.wrap(f.idx - tr[0]);
                inside = rel <= tr[1] + 1 || track.wrap(tr[0] - f.idx) <= 1;
            }
            float target = inside ? 0.28f : 1f;
            roofAlpha[k] = M.approach(roofAlpha[k], target, dt * 3f);
            for (int c = 0; c < tr[1]; c += 2) {
                int i = track.wrap(tr[0] + c);
                float x = track.px[i], y = track.py[i];
                if (x < ml - 150 || x > mr + 150 || y * Proj.K < mt - 150 || y * Proj.K > mb + 200) continue;
                float maxY = -1e9f;
                for (int e = 0; e <= 2 && c + e <= tr[1]; e++) {
                    int j = track.wrap(tr[0] + c + e);
                    maxY = Math.max(maxY, Math.max(track.offY(j, track.hwAt(j) + 18), track.offY(j, -track.hwAt(j) - 18)));
                }
                add(T_ROOF, (k << 12) | c, Proj.depth(maxY, 8));
            }
        }
    }

    private void drawRoof(Gfx g, int code) {
        int k = code >> 12, c = code & 0xFFF;
        int[] tr = track.tunnelRanges.get(k);
        int last = Math.min(tr[1] - 1, c + 1);
        StructurePainter.tunnelRoof(g, track, tr[0], tr[1], c, last, tr[2], roofAlpha[k], time);
    }

    // ------------------------------------------------------------------ power-ups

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

    // ------------------------------------------------------------------ ghost & weather

    /** The best lap as a see-through car. */
    void drawGhost(Gfx g) {
        if (!race.ghostVisible || race.player == null) return;
        Ghost.Sample s = race.ghostNow;
        Car p = race.player;
        float d = M.len(s.x - p.x, s.y - p.y);
        float a = 0.42f * M.clamp((d - 20f) / 60f, 0.25f, 1f);
        g.setAlpha(a);
        synchronized (TrackTiles.LOCK) {
            CarRenderer.draw(g, p.spec.style, p.spec.length, p.spec.width, 0xFFB3E5FC, s.x, s.y, s.z, s.a, 0, 0, 0, time * 20f,
                    false);
        }
        g.setAlpha(1f);
    }

    // ------------------------------------------------------------------ screen shaders

    private void groundFx(GImage mask) {
        fx.time = time;
        fx.mask = mask;
        fx.maskX0 = TrackTiles.MASK_X0;
        fx.maskY0 = TrackTiles.MASK_Y0;
        fx.maskQ = TrackTiles.MASK_Q;
        fx.rain = rain ? 1f : 0f;
        fx.sky = th.night ? 0xFF243048 : (rain ? 0xFF8A96A2 : (evening ? 0xFFF0A070 : 0xFFCFE6F5));
        float sl = Math.max(0.2f, M.sqrt(Proj.LX * Proj.LX + Proj.LY * Proj.LY));
        fx.sunX = Proj.LX / sl;
        fx.sunY = Proj.LY / sl;
        fx.night = th.night ? 1f : (evening ? 0.4f : (rain ? 0.6f : 0f));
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
        if (drew3) {
            w3.shocks(fx, sw, sh);
            return;
        }
        float s = sh / race.viewH;
        Items it = race.items;
        for (int i = 0; i < Items.MAXE && fx.shocks < 4; i++) {
            if (it.eT[i] <= 0) continue;
            float age = 1f - it.eT[i] / 0.45f;
            float sx = (it.eX[i] - camVX) * s + sw / 2, sy = (Proj.vy(it.eY[i], it.eZ[i]) - camVY) * s + sh / 2;
            float k = 1f - age;
            fx.addShock(sx, sy, (12f + age * 150f) * s, 7f * s * k * k);
        }
    }

    /** Rain: the cars are mirrored faintly in the wet road. */
    private void wetReflections(Gfx g) {
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (!carVisible(c) || c.level != 0 || (c.surface != Track.ROAD && !c.puddle)) continue;
            CarSprites sp = sprites != null && i < sprites.length ? sprites[i] : null;
            if (sp == null) continue;
            float gl = Proj.vy(c.y, c.ground);
            g.save();
            g.translate(0, 2 * gl);
            g.scale(1, -1);
            g.setAlpha(c.puddle ? 0.3f : 0.17f);
            sp.draw(g, c, -c.pitch, -c.roll, time);
            g.setAlpha(1f);
            g.restore();
        }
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

    // ------------------------------------------------------------------ atmosphere

    private void nightLights(Gfx g, float l, float t, float r, float b) {
        // darkness is drawn in screen space; here: drifting fog banks in the world
        for (int k = 0; k < 7; k++) {
            float fx = (k * 523 + time * (14 + k * 3)) % (track.worldW + 600) - 300;
            float fy = ((k * 389) % (track.worldH * Proj.K)) + M.sin(time * 0.2f + k) * 40;
            if (fx < l - 400 || fx > r + 400 || fy < t - 300 || fy > b + 300) continue;
            g.save();
            g.translate(fx, fy);
            g.scale(2.6f, 1f);
            g.radialGradient(0, 0, 150, 0x30C8D8E0, 0x00C8D8E0);
            g.fillCircle(0, 0, 150);
            g.restore();
        }
    }

    // ------------------------------------------------------------------ light map (quality "high")

    private final float[] cone = new float[8];

    private float scrX(float x, float s, float cx, float sw) {
        return (x - cx) * s + sw / 2;
    }

    private float scrY(float y, float z, float s, float cy, float sh) {
        return (Proj.vy(y, z) - cy) * s + sh / 2;
    }

    /**
     * Puts the light cone of a car's headlights on the ground (screen coordinates) into {@link #cone};
     * false if off screen. The cone follows ramps and starts beyond the part of the ground the car
     * hides from the camera (driving up the screen or in the air), so it never shines on the car.
     */
    private boolean headCone(Car c, float reach, float s, float cx, float cy, float sw, float sh) {
        float ca = M.cos(c.a), sa = M.sin(c.a);
        float fl = c.spec.length * 0.48f, hw = c.spec.width * 0.36f, spread = reach * 0.5f;
        // the ground just ahead of the car is hidden behind its body when it faces away from the
        // camera; in the air the beams land further ahead
        float air = Math.max(0f, c.z - c.ground);
        float away = M.clamp(-sa, 0f, 1f);
        float lift = air * Proj.H + 18f * Proj.H;
        float hidden = away > 0.05f ? Math.min(reach * 0.4f, lift / (Proj.K * away)) * M.clamp(away * 3f, 0f, 1f) : 0f;
        float t0 = M.clamp((hidden + air * 1.6f) / reach, 0f, 0.6f);
        float nw = hw + (spread - hw) * t0;
        float ox = c.x + ca * fl, oy = c.y + sa * fl;
        coneO[0] = scrX(ox, s, cx, sw);
        coneO[1] = scrY(oy, groundAt(c, ox, oy), s, cy, sh);
        float fx = ox + ca * reach * t0, fy = oy + sa * reach * t0;
        float ex = ox + ca * reach, ey = oy + sa * reach;
        float ax = fx - sa * nw, ay = fy + ca * nw, bx = fx + sa * nw, by = fy - ca * nw;
        float px = ex - sa * spread, py = ey + ca * spread, qx = ex + sa * spread, qy = ey - ca * spread;
        cone[0] = scrX(ax, s, cx, sw);
        cone[1] = scrY(ay, groundAt(c, ax, ay), s, cy, sh);
        cone[2] = scrX(px, s, cx, sw);
        cone[3] = scrY(py, groundAt(c, px, py), s, cy, sh);
        cone[4] = scrX(qx, s, cx, sw);
        cone[5] = scrY(qy, groundAt(c, qx, qy), s, cy, sh);
        cone[6] = scrX(bx, s, cx, sw);
        cone[7] = scrY(by, groundAt(c, bx, by), s, cy, sh);
        float m = reach * s;
        return !(cone[0] < -m || cone[0] > sw + m || cone[1] < -m || cone[1] > sh + m);
    }

    private final float[] lamp = new float[4];
    /** Where the cone in {@link #cone} starts at the car (screen), the center of its gradient. */
    private final float[] coneO = new float[2];

    /**
     * Screen positions of a car's two head lamps (front = true) or tail lamps in {@link #lamp}: at
     * their real height on the body, tilted with it on ramps and in the air.
     */
    private void lamps(int i, boolean front, float s, float cx, float cy, float sw, float sh) {
        Car c = race.cars[i];
        float ca = M.cos(c.a), sa = M.sin(c.a);
        float p = c.pitch + (i < lastPitch.length ? lastPitch[i] : 0f);
        float along = (front ? 0.48f : -0.5f) * c.spec.length, hw = c.spec.width * (front ? 0.34f : 0.3f);
        float fwd = along * M.cos(p), up = along * M.sin(p);
        float z = c.z + (front ? 7f : 9f) + up;
        for (int k = 0; k < 2; k++) {
            float side = k == 0 ? -hw : hw;
            float x = c.x + ca * fwd - sa * side, y = c.y + sa * fwd + ca * side;
            lamp[k * 2] = scrX(x, s, cx, sw);
            lamp[k * 2 + 1] = scrY(y, z, s, cy, sh);
        }
    }

    /**
     * How much of a car's head lamps (front) or tail lamps the camera sees: none when they face away
     * from it (the body is in the way).
     */
    private static float lampFacing(Car c, boolean front) {
        float sa = M.sin(c.a) * (front ? 1f : -1f);
        return M.clamp((sa + 0.42f) / 0.5f, 0f, 1f);
    }

    /** 1 under the open sky, less under a tunnel roof (none under a closed one). */
    float openSky(Car c) {
        if (c.br >= 0 || c.level != 0 || roofAlpha.length == 0) return 1f;
        int k = track.tunnelAt(c.idx);
        return k < 0 ? 1f : 1f - roofAlpha[k];
    }

    /**
     * Evening and night: a darkness layer with light cut out of it where lamps, headlights, flames and
     * explosions shine (the ground in the cones shows its real colors), then colored glows on top.
     */
    private void lightMap(Gfx g, float sw, float sh, float s, float cx, float cy) {
        float flash = race.items.flash;
        g.beginLayer();
        g.setColor(th.night ? 0xA8040A1E : 0x70060A22);
        g.fillRect(0, 0, sw, sh);
        g.setBlend(Gfx.BLEND_ERASE);
        if (flash > 0) {
            g.setColor(M.alpha(0xFFFFFFFF, Math.min(1f, flash * 1.6f)));
            g.fillRect(0, 0, sw, sh);
        }
        for (int i = 0; i < race.statics.size(); i++) {
            Obstacle o = race.statics.get(i);
            if (o.kind != Obstacle.LANTERN) continue;
            float px = scrX(o.x, s, cx, sw), gy = scrY(o.y, 0, s, cy, sh), hy = scrY(o.y, o.height, s, cy, sh);
            if (px < -300 || px > sw + 300 || gy < -300 || hy > sh + 300) continue;
            float flick = 0.88f + 0.12f * M.sin(time * 11 + i) * M.sin(time * 6.3f + i * 2);
            g.save();
            g.translate(px, gy);
            g.scale(1f, Proj.K);
            g.radialGradient(0, 0, 150 * s, M.alpha(0xFFFFFFFF, 0.92f * flick), 0x00FFFFFF);
            g.fillCircle(0, 0, 150 * s);
            g.restore();
            g.radialGradient(px, hy, 46 * s, M.alpha(0xFFFFFFFF, 0.9f * flick), 0x00FFFFFF);
            g.fillCircle(px, hy, 46 * s);
        }
        for (int i = 0; i < race.dynamics.size(); i++) {
            Obstacle o = race.dynamics.get(i);
            if (o.kind != Obstacle.PUMPKIN) continue;
            float px = scrX(o.x, s, cx, sw), py = scrY(o.y, o.r, s, cy, sh);
            if (px < -200 || px > sw + 200 || py < -200 || py > sh + 200) continue;
            g.radialGradient(px, py, 70 * s, 0xB0FFFFFF, 0x00FFFFFF);
            g.fillCircle(px, py, 70 * s);
        }
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (!carVisible(c)) continue;
            float open = openSky(c);
            if (open <= 0.02f) continue;
            float reach = evening ? 260f : 230f;
            float px = scrX(c.x, s, cx, sw), py = scrY(c.y, c.z + 8, s, cy, sh);
            if (px < -400 || px > sw + 400 || py < -400 || py > sh + 400) continue;
            // the car itself stays visible in the dark
            g.radialGradient(px, py, c.spec.length * 0.95f * s, M.alpha(0xFFFFFFFF, 0.55f * Math.min(1f, open / 0.7f)),
                    0x00FFFFFF);
            g.fillCircle(px, py, c.spec.length * 0.95f * s);
            if (headCone(c, reach, s, cx, cy, sw, sh)) {
                float high = M.clamp(1f - (c.z - c.ground) / 140f, 0.35f, 1f);
                g.radialGradient(coneO[0], coneO[1], reach * s, M.alpha(0xFFFFFFFF, 0.95f * open * high), 0x00FFFFFF);
                g.fillPoly(cone, 4);
            }
            if (open < 0.9f) continue;
            if (c.design != null && c.design.glow > 0) {
                g.save();
                g.translate(px, scrY(c.y, c.ground, s, cy, sh));
                g.scale(1f, Proj.K);
                g.rotate(c.a);
                g.radialGradient(0, 0, c.spec.length * 0.8f * s, 0xA0FFFFFF, 0x00FFFFFF);
                g.fillOval(0, 0, c.spec.length * 0.8f * s, c.spec.width * 0.9f * s);
                g.restore();
            }
            if (c.turbo > 0) {
                float ca = M.cos(c.a), sa = M.sin(c.a), bl = c.spec.length * 0.55f;
                float tx = scrX(c.x - ca * bl, s, cx, sw), ty = scrY(c.y - sa * bl, c.z + 8, s, cy, sh);
                g.radialGradient(tx, ty, 80 * s, 0xC0FFFFFF, 0x00FFFFFF);
                g.fillCircle(tx, ty, 80 * s);
            }
        }
        Items it = race.items;
        for (int i = 0; i < Items.MAXE; i++) {
            if (it.eT[i] <= 0) continue;
            float f = M.clamp(it.eT[i] / 0.45f, 0f, 1f);
            float px = scrX(it.eX[i], s, cx, sw), py = scrY(it.eY[i], it.eZ[i], s, cy, sh);
            g.radialGradient(px, py, 190 * s, M.alpha(0xFFFFFFFF, f), 0x00FFFFFF);
            g.fillCircle(px, py, 190 * s);
        }
        for (int i = 0; i < Items.MAXL; i++) {
            if (it.lT[i] <= 0) continue;
            float f = M.clamp(it.lT[i] / 0.5f, 0f, 1f);
            float px = scrX(it.lX[i], s, cx, sw), py = scrY(it.lY[i], it.lZ[i], s, cy, sh);
            g.radialGradient(px, py, 220 * s, M.alpha(0xFFFFFFFF, f), 0x00FFFFFF);
            g.fillCircle(px, py, 220 * s);
        }
        g.setBlend(Gfx.BLEND_NORMAL);
        g.endLayer();

        // colored light on top
        g.setBlend(Gfx.BLEND_LIGHT);
        for (int i = 0; i < race.statics.size(); i++) {
            Obstacle o = race.statics.get(i);
            if (o.kind != Obstacle.LANTERN) continue;
            float px = scrX(o.x, s, cx, sw), gy = scrY(o.y, 0, s, cy, sh), hy = scrY(o.y, o.height, s, cy, sh);
            if (px < -300 || px > sw + 300 || gy < -300 || hy > sh + 300) continue;
            float flick = 0.85f + 0.15f * M.sin(time * 11 + i) * M.sin(time * 6.3f + i * 2);
            g.save();
            g.translate(px, gy);
            g.scale(1f, Proj.K);
            g.radialGradient(0, 0, 120 * s, M.alpha(0xFFFFB74D, 0.32f * flick), 0x00FFB74D);
            g.fillCircle(0, 0, 120 * s);
            g.restore();
            g.radialGradient(px, hy, 34 * s, M.alpha(0xFFFFE0A0, 0.85f * flick), 0x00FFC870);
            g.fillCircle(px, hy, 34 * s);
        }
        for (int i = 0; i < race.dynamics.size(); i++) {
            Obstacle o = race.dynamics.get(i);
            if (o.kind != Obstacle.PUMPKIN) continue;
            float px = scrX(o.x, s, cx, sw), py = scrY(o.y, o.r, s, cy, sh);
            if (px < -200 || px > sw + 200 || py < -200 || py > sh + 200) continue;
            float flick = 0.8f + 0.2f * M.sin(time * 9 + i * 3);
            g.radialGradient(px, py, 56 * s, M.alpha(0xFFFF9800, 0.5f * flick), 0x00FF9800);
            g.fillCircle(px, py, 56 * s);
        }
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (!carVisible(c)) continue;
            float open = openSky(c);
            if (open <= 0.02f) continue;
            float reach = evening ? 260f : 230f;
            int lc = Design.LIGHT_COLORS[c.design != null ? c.design.lights : 0];
            if (headCone(c, reach, s, cx, cy, sw, sh)) {
                float high = M.clamp(1f - (c.z - c.ground) / 140f, 0.35f, 1f);
                g.radialGradient(coneO[0], coneO[1], reach * s, M.alpha(lc, 0.2f * open * high), M.alpha(lc, 0f));
                g.fillPoly(cone, 4);
            }
            // the bulbs, where they sit on the body, only from where they can be seen
            float face = lampFacing(c, true) * open;
            if (face > 0.02f) {
                lamps(i, true, s, cx, cy, sw, sh);
                for (int k = 0; k < 2; k++) {
                    float bx = lamp[k * 2], by = lamp[k * 2 + 1];
                    g.radialGradient(bx, by, 11 * s, M.alpha(lc, 0.95f * face), M.alpha(lc, 0f));
                    g.fillCircle(bx, by, 11 * s);
                }
            }
            if (open >= 0.9f && c.design != null && c.design.glow > 0) underglowLight(g, c, s, cx, cy, sw, sh);
        }
        tailLights(g, sw, sh, s, cx, cy, true);
        if (rain) wetLightReflections(g, sw, sh, s, cx, cy);
        for (int i = 0; i < Items.MAXE; i++) {
            if (it.eT[i] <= 0) continue;
            float f = M.clamp(it.eT[i] / 0.45f, 0f, 1f);
            float px = scrX(it.eX[i], s, cx, sw), py = scrY(it.eY[i], it.eZ[i], s, cy, sh);
            g.radialGradient(px, py, 150 * s, M.alpha(0xFFFF8F00, 0.7f * f), 0x00FF6D00);
            g.fillCircle(px, py, 150 * s);
        }
        if (race.ghostVisible) {
            Ghost.Sample gs = race.ghostNow;
            float px = scrX(gs.x, s, cx, sw), py = scrY(gs.y, gs.z + 12, s, cy, sh);
            g.radialGradient(px, py, 44 * s, 0x5080D8FF, 0x0080D8FF);
            g.fillCircle(px, py, 44 * s);
        }
        g.setBlend(Gfx.BLEND_NORMAL);
    }

    /** Lamps and headlights mirrored as long streaks in the wet road. */
    private void wetLightReflections(Gfx g, float sw, float sh, float s, float cx, float cy) {
        for (int i = 0; i < race.statics.size(); i++) {
            Obstacle o = race.statics.get(i);
            if (o.kind != Obstacle.LANTERN) continue;
            float px = scrX(o.x, s, cx, sw), gy = scrY(o.y, 0, s, cy, sh), hy = scrY(o.y, o.height, s, cy, sh);
            if (px < -100 || px > sw + 100 || gy < -300 || gy > sh + 300) continue;
            float ry = (gy - hy) * 0.9f;
            g.save();
            g.translate(px, gy + ry * 0.7f);
            g.scale(0.22f, 1f);
            g.radialGradient(0, 0, ry, 0x60FFC870, 0x00FFC870);
            g.fillCircle(0, 0, ry);
            g.restore();
        }
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (!carVisible(c) || c.level != 0 || openSky(c) < 0.5f) continue;
            float ca = M.cos(c.a), sa = M.sin(c.a);
            float fx = c.x + ca * c.spec.length * 0.5f, fy = c.y + sa * c.spec.length * 0.5f;
            float px = scrX(fx, s, cx, sw), py = scrY(fy, c.ground, s, cy, sh);
            if (px < -100 || px > sw + 100 || py < -100 || py > sh + 100) continue;
            float ry = 30 * s;
            g.save();
            g.translate(px, py + ry * 0.6f);
            g.scale(0.3f, 1f);
            g.radialGradient(0, 0, ry, 0x50FFF8E1, 0x00FFF8E1);
            g.fillCircle(0, 0, ry);
            g.restore();
        }
    }

    private void underglowLight(Gfx g, Car c, float s, float cx, float cy, float sw, float sh) {
        int col = Design.GLOW_COLORS[c.design.glow];
        float px = scrX(c.x, s, cx, sw), py = scrY(c.y, c.ground, s, cy, sh);
        g.save();
        g.translate(px, py);
        g.scale(1f, Proj.K);
        g.rotate(c.a);
        float rx = c.spec.length * 0.85f * s;
        g.radialGradient(0, 0, rx, M.alpha(col, 0.75f), M.alpha(col, 0f));
        g.fillOval(0, 0, rx, c.spec.width * 1.0f * s);
        g.restore();
    }

    /** Red tail lights; brighter while braking. In daylight only the brake lights show. */
    private void tailLights(Gfx g, float sw, float sh, float s, float cx, float cy, boolean dark) {
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (!carVisible(c)) continue;
            boolean brake = c.inBrake > 0 && !c.finished;
            if (!dark && !brake) continue;
            float vis = lampFacing(c, false) * openSky(c);
            if (vis <= 0.02f) continue;
            float r = (brake ? 15f : 9f) * s;
            int col = M.alpha(brake ? 0xE6FF1744 : 0x99FF1744, vis);
            lamps(i, false, s, cx, cy, sw, sh);
            for (int k = 0; k < 2; k++) {
                float px = lamp[k * 2], py = lamp[k * 2 + 1];
                if (px < -50 || px > sw + 50 || py < -50 || py > sh + 50) continue;
                g.radialGradient(px, py, r, col, 0x00FF1744);
                g.fillCircle(px, py, r);
            }
        }
    }

    private void brakeLights(Gfx g, float sw, float sh, float s, float cx, float cy) {
        if (quality == 2) g.setBlend(Gfx.BLEND_LIGHT);
        tailLights(g, sw, sh, s, cx, cy, false);
        g.setBlend(Gfx.BLEND_NORMAL);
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

    private void atmosphere(Gfx g, float sw, float sh) {
        float s = sh / race.viewH;
        float cx = camVX, cy = camVY;
        boolean dark = th.night || evening;
        if (dark && quality == 2) {
            if (evening) {
                g.linearGradient(0, 0, 0x40FF8A3D, 0, sh, 0x5C221440);
                g.fillRect(0, 0, sw, sh);
            }
            lightMap(g, sw, sh, s, cx, cy);
        } else {
            if (th.night) {
                // moonlit darkness with warm pools around lanterns and pumpkins
                g.setColor(0x50060A1C);
                g.fillRect(0, 0, sw, sh);
                for (int i = 0; i < race.statics.size(); i++) {
                    Obstacle o = race.statics.get(i);
                    if (o.kind != Obstacle.LANTERN) continue;
                    float sx = (o.x - cx) * s + sw / 2, sy = (Proj.vy(o.y, o.height) - cy) * s + sh / 2;
                    if (sx < -300 || sx > sw + 300 || sy < -300 || sy > sh + 300) continue;
                    float flick = 0.85f + 0.15f * M.sin(time * 11 + i) * M.sin(time * 6.3f + i * 2);
                    float rad = 120 * s;
                    g.radialGradient(sx, sy + 20 * s, rad, M.alpha(0xFFFFC870, 0.32f * flick), 0x00FFC870);
                    g.fillCircle(sx, sy + 20 * s, rad);
                }
                for (int i = 0; i < race.dynamics.size(); i++) {
                    Obstacle o = race.dynamics.get(i);
                    if (o.kind != Obstacle.PUMPKIN) continue;
                    float sx = (o.x - cx) * s + sw / 2, sy = (Proj.vy(o.y, o.r) - cy) * s + sh / 2;
                    if (sx < -200 || sx > sw + 200 || sy < -200 || sy > sh + 200) continue;
                    float rad = 60 * s;
                    g.radialGradient(sx, sy, rad, 0x40FF9800, 0x00FF9800);
                    g.fillCircle(sx, sy, rad);
                }
            }
            if (evening) {
                // dusk: warm low sun at the top, blue-violet shade below
                g.linearGradient(0, 0, 0x46FF8A3D, 0, sh, 0x68221440);
                g.fillRect(0, 0, sw, sh);
                g.setColor(0x34000814);
                g.fillRect(0, 0, sw, sh);
            }
            if (dark) {
                // headlights and tail lights of the cars
                float hl = evening ? 1.6f : 1f;
                for (int i = 0; i < race.cars.length; i++) {
                    Car c = race.cars[i];
                    if (!carVisible(c)) continue;
                    float open = openSky(c);
                    if (open <= 0.02f) continue;
                    float ca = M.cos(c.a), sa = M.sin(c.a);
                    float hx = c.x + ca * 62, hy = c.y + sa * 62;
                    float sx = (hx - cx) * s + sw / 2, sy = (Proj.vy(hy, groundAt(c, hx, hy)) - cy) * s + sh / 2;
                    if (sx < -200 || sx > sw + 200 || sy < -200 || sy > sh + 200) continue;
                    float rad = 58 * s * hl;
                    g.radialGradient(sx, sy, rad, M.alpha(0xFFFFF8E1, 0.19f * hl * open), 0x00FFF8E1);
                    g.fillCircle(sx, sy, rad);
                    float vis = lampFacing(c, false) * open;
                    if (vis <= 0.02f) continue;
                    lamps(i, false, s, cx, cy, sw, sh);
                    float qx = (lamp[0] + lamp[2]) / 2, qy = (lamp[1] + lamp[3]) / 2;
                    float tr = 14 * s * (c.inBrake > 0 ? 1.6f : 1f);
                    g.radialGradient(qx, qy, tr, M.alpha(c.inBrake > 0 ? 0x99FF1744 : 0x55FF1744, vis), 0x00FF1744);
                    g.fillCircle(qx, qy, tr);
                }
                if (race.ghostVisible) {
                    Ghost.Sample gs = race.ghostNow;
                    float sx = (gs.x - cx) * s + sw / 2, sy = (Proj.vy(gs.y, gs.z + 12) - cy) * s + sh / 2;
                    g.radialGradient(sx, sy, 40 * s, 0x3080D8FF, 0x0080D8FF);
                    g.fillCircle(sx, sy, 40 * s);
                }
            }
        }
        if (rain) {
            g.setColor(0x2E2A3848);
            g.fillRect(0, 0, sw, sh);
            rainStreaks(g, sw, sh);
        }
        if (race.items.flash > 0) {
            g.setColor(M.alpha(0xFFE3F2FD, 0.45f * race.items.flash));
            g.fillRect(0, 0, sw, sh);
        }
        if (!dark && quality > 0) brakeLights(g, sw, sh, s, cx, cy);
        if (!dark && !rain && quality > 0) {
            // warm sunlight from the upper left, slightly cooler shade towards the lower right
            g.linearGradient(0, 0, 0x1EFFE9C4, sw, sh, 0x140A1A33);
            g.fillRect(0, 0, sw, sh);
        }
        // vignette (the scene shader draws its own)
        if (quality > 0 && !shaders) {
            float rad = Math.max(sw, sh) * 0.75f;
            g.radialGradient(sw / 2, sh / 2, rad, 0x00000000, dark ? 0x80000000 : 0x40000000);
            g.fillRect(0, 0, sw, sh);
        }
        g.setColor(0xFF000000);
    }
}
