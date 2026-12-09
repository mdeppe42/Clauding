package de.rccars.flitzer.core;

/**
 * Draws a running race: the pre-rendered track images, tire marks, shadows, then all moving things
 * and tunnel roofs sorted by depth (with static items drawn again where they hide something),
 * particles and the atmosphere (night, fog, light pools, vignette).
 */
public final class WorldRenderer {
    private static final int T_CAR = 1, T_CRIT = 2, T_DYN = 3, T_PICK = 4, T_LIVE = 5, T_STAT = 6, T_ROOF = 7, T_PROJ = 8;

    private final Race race;
    private final Track track;
    private final Theme th;
    public final Scenery scenery;
    private final TrackTiles tiles;
    private final float[] roofAlpha;
    private final Ambient ambient;

    private long[] items = new long[512];
    private int count;
    private final int[] qbuf = new int[512];
    private boolean[] marked;
    private final int[] markList;
    private int[] liveIdx;
    private float time;
    private float camVX, camVY;
    /** 0 low, 1 medium, 2 high: ambient animation, sunlight and vignette are left out at low quality. */
    public int quality = 2;
    private final boolean evening, rain;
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
    }

    private void add(int type, int idx, float key) {
        if (count == items.length) items = java.util.Arrays.copyOf(items, count * 2);
        long k = Float.floatToIntBits(key + 100000f);
        items[count++] = (k << 32) | ((long) type << 24) | (idx & 0xFFFFFF);
    }

    /** Ground height under a car (ramps and bridges). */
    private float groundAt(Car c, float x, float y) {
        float gz = track.rampHeight(x, y);
        if (c.level == 1) gz = Math.max(gz, track.bridgeHeight(c.idx, x, y));
        return gz;
    }

    public void draw(Gfx g, float sw, float sh, float dt) {
        time += dt;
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

        tiles.draw(g, l, t, r, b);

        // tire marks
        g.save();
        g.scale(1, Proj.K);
        race.skids.draw(g, l, t / Proj.K, r, b / Proj.K + 40, 3.4f);
        g.restore();
        if (quality > 0) ambient.under(g, l, t, r, b, time);
        decals(g, l, t, r, b);
        if (rain) puddles(g, l, t, r, b);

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
            ItemPainter.boxShadow(g, px, py, pop);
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

        // collect depth sorted items
        count = 0;
        java.util.Arrays.fill(marked, false);
        int nMarked = 0;
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (!carVisible(c)) continue;
            float key = c.level == 1 ? Proj.depth(c.y + 2 * track.hw + 40, c.z) : Proj.depth(c.y, c.z);
            add(T_CAR, i, key);
            float hl = c.spec.length * 0.62f + 6;
            nMarked = markOccluders(c.x - hl, Proj.vy(c.y - hl, c.z + 40), c.x + hl, Proj.vy(c.y + hl, c.z), key, nMarked);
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
            add(T_PICK, i, Proj.depth(py, 14));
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
                    ItemPainter.box(g, it.boxX[idx], it.boxY[idx], idx, time, boxPop(idx));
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
                default:
                    break;
            }
        }

        drawGhost(g);
        race.particles.draw(g, l, t, r, b);
        effects(g, l, t, r, b);
        if (quality > 0) ambient.over(g, l, t, r, b, time, race.cars);
        if (th.night && quality > 0) nightLights(g, l, t, r, b);
        g.restore();
        atmosphere(g, sw, sh);
    }

    private boolean carVisible(Car c) {
        if (c.respawn > 0 && c.respawn < 0.75f) return false;
        if (c.ghost > 0 && c.respawn <= 0 && ((int) (c.ghost * 12)) % 2 == 1) return false;
        return true;
    }

    private float critterKey(Critter c) {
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
        int n = scenery.query(l, t, r, b, qbuf);
        for (int q = 0; q < n; q++) {
            int i = qbuf[q];
            if (marked[i] || scenery.live[i] || scenery.key[i] <= key) continue;
            if (nMarked >= markList.length) break;
            marked[i] = true;
            markList[nMarked++] = i;
        }
        return nMarked;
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
        CarRenderer.draw(g, c, extraP, extraR);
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
                    maxY = Math.max(maxY, Math.max(track.offY(j, track.hw + 18), track.offY(j, -track.hw - 18)));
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

    /** 0 while a gift box is gone, rising to 1 when it pops back, 1 while it waits. */
    private float boxPop(int i) {
        float bt = race.items.boxT[i];
        if (bt <= 0) return 1f;
        return bt < 0.35f ? 1f - bt / 0.35f : 0f;
    }

    private void decals(Gfx g, float l, float t, float r, float b) {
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

    private void effects(Gfx g, float l, float t, float r, float b) {
        Items it = race.items;
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (!carVisible(c)) continue;
            if (c.shock > 0) ItemPainter.shockArcs(g, c, time);
            if (c.shield > 0) ItemPainter.shieldBubble(g, c, time);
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
    private void drawGhost(Gfx g) {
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

    private void puddles(Gfx g, float l, float t, float r, float b) {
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
    private void rainStreaks(Gfx g, float sw, float sh) {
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

    private void atmosphere(Gfx g, float sw, float sh) {
        float s = sh / race.viewH;
        float cx = camVX, cy = camVY;
        boolean dark = th.night || evening;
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
                float ca = M.cos(c.a), sa = M.sin(c.a);
                float hx = c.x + ca * 62, hy = c.y + sa * 62;
                float sx = (hx - cx) * s + sw / 2, sy = (Proj.vy(hy, c.z) - cy) * s + sh / 2;
                if (sx < -200 || sx > sw + 200 || sy < -200 || sy > sh + 200) continue;
                float rad = 58 * s * hl;
                g.radialGradient(sx, sy, rad, M.alpha(0xFFFFF8E1, 0.19f * hl), 0x00FFF8E1);
                g.fillCircle(sx, sy, rad);
                float tx = c.x - ca * c.spec.length * 0.5f, ty = c.y - sa * c.spec.length * 0.5f;
                float qx = (tx - cx) * s + sw / 2, qy = (Proj.vy(ty, c.z + 10) - cy) * s + sh / 2;
                float tr = 14 * s * (c.inBrake > 0 ? 1.6f : 1f);
                g.radialGradient(qx, qy, tr, c.inBrake > 0 ? 0x99FF1744 : 0x55FF1744, 0x00FF1744);
                g.fillCircle(qx, qy, tr);
            }
            if (race.ghostVisible) {
                Ghost.Sample gs = race.ghostNow;
                float sx = (gs.x - cx) * s + sw / 2, sy = (Proj.vy(gs.y, gs.z + 12) - cy) * s + sh / 2;
                g.radialGradient(sx, sy, 40 * s, 0x3080D8FF, 0x0080D8FF);
                g.fillCircle(sx, sy, 40 * s);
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
        if (!dark && !rain && quality > 0) {
            // warm sunlight from the upper left, slightly cooler shade towards the lower right
            g.linearGradient(0, 0, 0x1EFFE9C4, sw, sh, 0x140A1A33);
            g.fillRect(0, 0, sw, sh);
        }
        // vignette
        if (quality > 0) {
            float rad = Math.max(sw, sh) * 0.75f;
            g.radialGradient(sw / 2, sh / 2, rad, 0x00000000, dark ? 0x80000000 : 0x40000000);
            g.fillRect(0, 0, sw, sh);
        }
        g.setColor(0xFF000000);
    }
}
