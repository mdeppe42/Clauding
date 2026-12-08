package de.rccars.flitzer.core;

/** In-race screen: touch controls, HUD, minimap, countdown, pause menu and results. */
final class RaceScreen {
    private static final int PAUSE = 1, RESUME = 2, RESTART = 3, MENU = 4, AGAIN = 5;

    final Ui ui = new Ui();
    private final Game game;
    boolean paused, results;
    private float resultsT;
    private boolean recordsChecked;
    private String recordText;
    private float[] mini;
    private int miniN;
    private float[][] miniBr;
    private float lastRender = -1;
    private boolean cLeft, cRight, cGas, cBrake, cItem, prevItem;

    RaceScreen(Game game) {
        this.game = game;
    }

    void begin() {
        paused = false;
        results = false;
        resultsT = 0;
        recordsChecked = false;
        recordText = null;
        mini = null;
        miniBr = null;
        lastRender = -1;
    }

    // ------------------------------------------------------------------ layout

    private float gasX() {
        return game.vw - 118;
    }

    private static final float GAS_Y = 598, GAS_R = 92;

    private float brakeX() {
        return game.settings.tilt ? 130 : game.vw - 302;
    }

    private float brakeY() {
        return game.settings.tilt ? 610 : 632;
    }

    private float brakeR() {
        return game.settings.tilt ? 82 : 66;
    }

    private static final float LEFT_X = 104, RIGHT_X = 280, STEER_Y = 610, STEER_R = 80;

    private float itemX() {
        return game.vw - 150;
    }

    private static final float ITEM_Y = 400, ITEM_R = 64;

    // ------------------------------------------------------------------ update

    void update(float dt) {
        Race r = game.race;
        readControls(r);
        if (!paused) r.update(dt);
        if (r.state == Race.PLAYER_DONE) {
            if (!recordsChecked) checkRecords(r);
            if (!results && r.stateTime > 2.8f) {
                results = true;
                resultsT = 0;
            }
        }
        if (results) resultsT += dt;
        sound(r);
    }

    private void readControls(Race r) {
        cLeft = cRight = cGas = cBrake = cItem = false;
        boolean tilt = game.settings.tilt;
        if (!paused && !results) {
            float vw = game.vw;
            for (int i = 0; i < Game.MAXP; i++) {
                if (!game.pDown[i] || game.pButton[i] >= 0) continue;
                float x = game.pX[i], y = game.pY[i];
                if (M.len(x - itemX(), y - ITEM_Y) < ITEM_R + 14) {
                    cItem = true;
                    continue;
                }
                if (y < 230) continue;
                if (x < vw * 0.42f) {
                    if (tilt) cBrake = true;
                    else if (x < (LEFT_X + RIGHT_X) / 2) cLeft = true;
                    else cRight = true;
                } else if (x > vw * 0.55f) {
                    float dg = M.len(x - gasX(), y - GAS_Y);
                    float db = tilt ? Float.MAX_VALUE : M.len(x - brakeX(), y - brakeY());
                    if (dg <= db) cGas = true;
                    else cBrake = true;
                }
            }
        }
        if (game.kLeft) cLeft = true;
        if (game.kRight) cRight = true;
        if (game.kUp) cGas = true;
        if (game.kDown) cBrake = true;
        if (cItem && !prevItem) r.fire = true;
        prevItem = cItem;
        float steer = (cRight ? 1f : 0f) - (cLeft ? 1f : 0f);
        if (tilt && steer == 0) steer = game.tilt;
        r.inSteer = M.clamp(steer, -1f, 1f);
        r.inThrottle = cGas ? 1f : 0f;
        r.inBrake = cBrake ? 1f : 0f;
    }

    private void sound(Race r) {
        Synth s = game.synth;
        Car p = r.player;
        s.setDuck(paused ? 0.4f : 1f);
        if (paused || p == null) {
            s.setEngine(0, 0, false);
            s.setSkid(0);
            s.setSurface(Track.ROAD, 0);
            s.setOther(0, 0, 0, 1);
            s.setOther(1, 0, 0, 1);
            return;
        }
        float ratio = p.speed() / p.spec.maxSpeed;
        float thr = r.state == Race.COUNTDOWN ? r.inThrottle : p.inThrottle;
        s.setEngine(ratio + (r.state == Race.COUNTDOWN ? thr * 0.35f : 0f), thr, p.respawn <= 0);
        boolean road = p.surface == Track.ROAD || p.surface == Track.OIL || p.surface == Track.ICE;
        s.setSkid(road && !p.air ? M.clamp((p.skid - 90f) / 260f, 0f, 0.8f) : 0f);
        s.setSurface(p.surface, p.air || p.respawn > 0 ? 0f : ratio);
        // the two nearest opponents, with a little Doppler shift
        float d0 = Float.MAX_VALUE, d1 = Float.MAX_VALUE;
        Car n0 = null, n1 = null;
        for (int i = 0; i < r.cars.length; i++) {
            Car c = r.cars[i];
            if (c == p || c.respawn > 0) continue;
            float d = M.len(c.x - p.x, c.y - p.y);
            if (d < d0) {
                d1 = d0;
                n1 = n0;
                d0 = d;
                n0 = c;
            } else if (d < d1) {
                d1 = d;
                n1 = c;
            }
        }
        other(s, 0, p, n0, d0);
        other(s, 1, p, n1, d1);
    }

    private static void other(Synth s, int slot, Car p, Car c, float d) {
        if (c == null) {
            s.setOther(slot, 0, 0, 1);
            return;
        }
        float dx = p.x - c.x, dy = p.y - c.y;
        float l = Math.max(1f, d);
        float closing = ((c.vx - p.vx) * dx + (c.vy - p.vy) * dy) / l;
        float pitch = M.clamp(1f + closing / 2600f, 0.85f, 1.15f);
        s.setOther(slot, c.speed() / c.spec.maxSpeed, M.clamp(1f - d / 650f, 0f, 1f), pitch);
    }

    private void checkRecords(Race r) {
        recordsChecked = true;
        Settings st = game.settings;
        Car p = r.player;
        StringBuilder sb = new StringBuilder();
        if (p.bestLapMs > 0) {
            int old = st.bestLap(st.track);
            if (old < 0 || p.bestLapMs < old) {
                st.setBestLap(st.track, p.bestLapMs);
                sb.append("Neuer Rundenrekord: ").append(M.time(p.bestLapMs)).append("!");
            }
        }
        if (p.finishMs > 0) {
            int old = st.bestRace(st.track, r.laps);
            if (old < 0 || p.finishMs < old) {
                st.setBestRace(st.track, r.laps, p.finishMs);
                if (sb.length() > 0) sb.append("   ");
                sb.append("Bestzeit Rennen!");
            }
        }
        if (p.place == 1) st.addWin(st.track);
        if (sb.length() > 0) {
            recordText = sb.toString();
            game.sfx(Sfx.RECORD, 1f);
        }
    }

    // ------------------------------------------------------------------ input

    void click(int id) {
        switch (id) {
            case PAUSE:
                if (!results) paused = true;
                break;
            case RESUME:
                paused = false;
                break;
            case RESTART:
            case AGAIN:
                game.restartRace();
                break;
            case MENU:
                game.toMenu();
                break;
            default:
                return;
        }
        game.sfx(Sfx.CLICK, 0.8f);
    }

    void key(int code) {
        if (code == Game.KEY_PAUSE || code == Game.KEY_BACK) back();
        else if (code == Game.KEY_ENTER) {
            if (results) click(AGAIN);
            else if (paused) click(RESUME);
            else if (game.race != null) game.race.fire = true;
        } else if (code == Game.KEY_FIRE && !paused && !results && game.race != null) {
            game.race.fire = true;
        }
    }

    void back() {
        if (results) game.toMenu();
        else paused = !paused;
    }

    void autoPause() {
        if (!results) paused = true;
    }

    // ------------------------------------------------------------------ drawing

    void render(Gfx g) {
        ui.beginFrame();
        Race r = game.race;
        float vw = game.vw, cx = vw / 2;
        float dt = lastRender < 0 ? 0 : M.clamp(game.time - lastRender, 0f, 0.1f);
        lastRender = game.time;
        synchronized (TrackTiles.LOCK) {
            game.world.draw(g, vw, Game.VH, paused ? 0 : dt);
        }

        if (!results) {
            hud(g, r, vw);
            if (!paused) drawControls(g);
            countdown(g, r, cx);
            Car p = r.player;
            if (r.bannerTime > 0 && r.banner != null) {
                float a = M.clamp(r.bannerTime * 3f, 0f, 1f);
                float sc = 1f + M.clamp((r.bannerTime - 0.8f) * 0.5f, 0f, 0.4f);
                Ui.text(g, r.banner, cx, 300, 62 * sc, Gfx.ALIGN_CENTER, M.alpha(r.bannerColor, a));
            }
            if (p != null && p.wrongWay > 0.8f && (int) (game.time * 3) % 2 == 0) {
                Ui.text(g, "FALSCHE RICHTUNG!", cx, 250, 46, Gfx.ALIGN_CENTER, 0xFFFF5252);
            }
            if (!paused) {
                // pause button
                float px = vw - 52, py = 52;
                ui.add(PAUSE, px - 40, py - 40, px + 40, py + 40);
                g.setColor(0x88000000);
                g.fillCircle(px, py, 36);
                g.setColor(0xFFFFFFFF);
                g.fillRoundRect(px - 13, py - 15, px - 4, py + 15, 2);
                g.fillRoundRect(px + 4, py - 15, px + 13, py + 15, 2);
            }
        }
        if (paused) pauseOverlay(g, vw, cx);
        if (results) resultsOverlay(g, r, vw, cx);
    }

    private void hud(Gfx g, Race r, float vw) {
        Car p = r.player;
        // place & lap
        g.setColor(0x8C000000);
        g.fillRoundRect(14, 14, 280, 116, 18);
        Ui.plainText(g, "PLATZ", 30, 40, 16, Gfx.ALIGN_LEFT, 0xFFB0BEC5, true);
        Ui.text(g, String.valueOf(p.place), 28, 100, 58, Gfx.ALIGN_LEFT, p.place == 1 ? 0xFFFFD740 : 0xFFFFFFFF);
        Ui.plainText(g, "/" + r.cars.length, 72, 100, 26, Gfx.ALIGN_LEFT, 0xFFCFD8DC, true);
        int lap = Math.min(r.laps, Math.max(1, p.laps + 1));
        Ui.plainText(g, "RUNDE", 150, 40, 16, Gfx.ALIGN_LEFT, 0xFFB0BEC5, true);
        Ui.text(g, lap + "/" + r.laps, 148, 96, 42, Gfx.ALIGN_LEFT, 0xFFFFFFFF);

        // standings
        float sy = 128;
        g.setColor(0x6E000000);
        g.fillRoundRect(14, sy, 230, sy + r.cars.length * 27 + 10, 14);
        for (int i = 0; i < r.order.length; i++) {
            Car c = r.order[i];
            float y = sy + 26 + i * 27;
            g.setColor(c.color);
            g.fillCircle(34, y - 6, 8);
            int col = c == p ? 0xFFFFD740 : 0xFFFFFFFF;
            Ui.plainText(g, (i + 1) + "  " + c.name, 50, y, 18, Gfx.ALIGN_LEFT, col, c == p);
        }

        // time
        float cx = vw / 2;
        g.setColor(0x8C000000);
        g.fillRoundRect(cx - 130, 14, cx + 130, 94, 18);
        int ms = r.state == Race.COUNTDOWN ? 0 : (p.finished ? p.finishMs : r.timeMs());
        Ui.text(g, M.time(ms), cx, 56, 36, Gfx.ALIGN_CENTER, 0xFFFFFFFF);
        String sub = p.bestLapMs > 0 ? "Beste Runde " + M.time(p.bestLapMs) : "Runde " + M.time(Math.max(0, ms - p.lapStartMs));
        Ui.plainText(g, sub, cx, 82, 17, Gfx.ALIGN_CENTER, 0xFFB0BEC5, true);

        // speed
        int kmh = Math.round(p.speed() * 0.1f);
        Ui.text(g, kmh + " km/h", cx, 700, 26, Gfx.ALIGN_CENTER, p.turbo > 0 ? 0xFFFFEB3B : 0xFFFFFFFF);

        minimap(g, r, vw);
    }

    private void minimap(Gfx g, Race r, float vw) {
        Track t = r.track;
        float mw = 220, ms = mw / t.worldW, mh = t.worldH * ms;
        float ml = vw - 112 - mw, mt = 14;
        if (mini == null) {
            miniN = t.n / 3;
            mini = new float[miniN * 2];
            for (int i = 0; i < miniN; i++) {
                int k = i * 3;
                mini[i * 2] = t.px[k];
                mini[i * 2 + 1] = t.py[k];
            }
            miniBr = new float[t.branches.length][];
            for (int b = 0; b < t.branches.length; b++) {
                Path p = t.branches[b].path;
                int n = (p.n + 2) / 3;
                float[] a = new float[n * 2];
                for (int i = 0; i < n; i++) {
                    int k = Math.min(p.n - 1, i * 3);
                    a[i * 2] = p.px[k];
                    a[i * 2 + 1] = p.py[k];
                }
                a[n * 2 - 2] = p.px[p.n - 1];
                a[n * 2 - 1] = p.py[p.n - 1];
                miniBr[b] = a;
            }
        }
        g.setColor(0x6E000000);
        g.fillRoundRect(ml - 8, mt, ml + mw + 8, mt + mh + 16, 14);
        g.save();
        g.translate(ml, mt + 8);
        g.scale(ms, ms);
        g.setColor(0x77FFFFFF);
        g.setStrokeWidth(t.hw * 0.8f);
        for (int b = 0; b < miniBr.length; b++) g.strokePoly(miniBr[b], miniBr[b].length / 2, false);
        g.setColor(0xAAFFFFFF);
        g.setStrokeWidth(t.hw * 1.2f);
        g.strokePoly(mini, miniN, true);
        g.setColor(0xFF111111);
        g.fillCircle(t.px[0], t.py[0], 50);
        for (int i = r.cars.length - 1; i >= 0; i--) {
            Car c = r.cars[i];
            if (c == r.player) continue;
            g.setColor(0xFF000000);
            g.fillCircle(c.x, c.y, 80);
            g.setColor(c.color);
            g.fillCircle(c.x, c.y, 62);
        }
        Car p = r.player;
        g.setColor(0xFFFFFFFF);
        g.fillCircle(p.x, p.y, 100);
        g.setColor(p.color);
        g.fillCircle(p.x, p.y, 72);
        g.restore();
    }

    private void drawControls(Gfx g) {
        boolean tilt = game.settings.tilt;
        if (!tilt) {
            roundButton(g, LEFT_X, STEER_Y, STEER_R, cLeft, 0);
            roundButton(g, RIGHT_X, STEER_Y, STEER_R, cRight, 1);
        }
        roundButton(g, brakeX(), brakeY(), brakeR(), cBrake, 2);
        roundButton(g, gasX(), GAS_Y, GAS_R, cGas, 3);
        itemButton(g);
    }

    private void itemButton(Gfx g) {
        Car p = game.race.player;
        if (p == null) return;
        float x = itemX(), y = ITEM_Y, rad = ITEM_R;
        boolean ready = p.item != Items.NONE && p.itemSpin <= 0;
        boolean spinning = p.itemSpin > 0;
        float pulse = ready ? 0.5f + 0.5f * M.sin(game.time * 7f) : 0f;
        if (ready) {
            g.radialGradient(x, y, rad + 26, M.alpha(0xFFFFD740, 0.35f + 0.25f * pulse), 0x00FFD740);
            g.fillCircle(x, y, rad + 26);
        }
        g.setColor(cItem ? 0x88FFFFFF : (ready ? 0x77263238 : 0x44000000));
        g.fillCircle(x, y, rad);
        g.setColor(ready ? M.mix(0xFFFFD740, 0xFFFFFFFF, pulse) : 0x66FFFFFF);
        g.setStrokeWidth(ready ? 5 : 4);
        g.strokeCircle(x, y, rad - 2);
        int type = p.item;
        if (spinning) type = 1 + ((int) (game.time * 14f)) % (Items.KINDS - 1);
        g.save();
        if (spinning) {
            g.clipRect(x - rad, y - rad, x + rad, y + rad);
            float off = (game.time * 14f % 1f) * 18f - 9f;
            g.translate(0, off);
        }
        ItemPainter.icon(g, type, x, y, rad * 0.5f);
        g.restore();
        if (ready) {
            Ui.plainText(g, Items.NAMES[p.item], x, y + rad + 26, 20, Gfx.ALIGN_CENTER, 0xFFFFFFFF, true);
        }
    }

    private static final float[] P = new float[8];

    private void roundButton(Gfx g, float x, float y, float rad, boolean down, int kind) {
        g.setColor(down ? 0x66FFFFFF : 0x33FFFFFF);
        g.fillCircle(x, y, rad);
        g.setColor(down ? 0xCCFFFFFF : 0x66FFFFFF);
        g.setStrokeWidth(4);
        g.strokeCircle(x, y, rad - 2);
        int ic = down ? 0xFFFFFFFF : 0xDDFFFFFF;
        g.setColor(ic);
        float s = rad * 0.38f;
        switch (kind) {
            case 0:
            case 1: {
                float d = kind == 1 ? 1 : -1;
                P[0] = x - s * 0.7f * d;
                P[1] = y - s;
                P[2] = x + s * 0.9f * d;
                P[3] = y;
                P[4] = x - s * 0.7f * d;
                P[5] = y + s;
                g.fillPoly(P, 3);
                break;
            }
            case 2:
                g.text("BREMSE", x, y + 7, rad * 0.27f, Gfx.ALIGN_CENTER, true);
                break;
            default:
                P[0] = x - s * 0.9f;
                P[1] = y + s * 0.5f;
                P[2] = x;
                P[3] = y - s * 0.9f;
                P[4] = x + s * 0.9f;
                P[5] = y + s * 0.5f;
                g.fillPoly(P, 3);
                g.text("GAS", x, y + s * 1.5f, rad * 0.26f, Gfx.ALIGN_CENTER, true);
                break;
        }
    }

    private void countdown(Gfx g, Race r, float cx) {
        boolean go = r.state == Race.RUNNING && r.stateTime < 1.0f;
        if (r.state != Race.COUNTDOWN && !go) return;
        if (r.state == Race.COUNTDOWN && r.countdown > 3.2f) return;
        int lit = r.state == Race.COUNTDOWN ? M.clamp(3 - (int) Math.ceil(r.countdown) + 1, 0, 3) : 3;
        float w = 230, top = 130;
        g.setColor(0xDD111111);
        g.fillRoundRect(cx - w / 2, top, cx + w / 2, top + 78, 20);
        for (int i = 0; i < 3; i++) {
            float x = cx - 70 + i * 70;
            int col = go ? 0xFF76FF03 : (i < lit ? 0xFFFF1744 : 0xFF3E2723);
            g.setColor(col);
            g.fillCircle(x, top + 39, 26);
            g.setColor(0x44FFFFFF);
            g.fillCircle(x - 8, top + 31, 8);
        }
        if (r.state == Race.COUNTDOWN && r.countdown <= 3f) {
            int n = (int) Math.ceil(r.countdown);
            float frac = r.countdown - (n - 1);
            Ui.text(g, String.valueOf(n), cx, 300, 80 + 40 * frac, Gfx.ALIGN_CENTER, M.alpha(0xFFFFFFFF, 0.4f + 0.6f * frac));
        }
    }

    private void pauseOverlay(Gfx g, float vw, float cx) {
        g.setColor(0x99000000);
        g.fillRect(0, 0, vw, Game.VH);
        Ui.panel(g, cx - 230, 150, cx + 230, 570, 0xF0263238);
        Ui.text(g, "PAUSE", cx, 230, 56, Gfx.ALIGN_CENTER, 0xFFFFFFFF);
        Ui.pill(g, ui, RESUME, cx - 160, 280, cx + 160, 346, "Weiter", 0xFF43A047, 0xFFFFFFFF, 30);
        Ui.pill(g, ui, RESTART, cx - 160, 368, cx + 160, 434, "Neustart", 0xFFFB8C00, 0xFFFFFFFF, 30);
        Ui.pill(g, ui, MENU, cx - 160, 456, cx + 160, 522, "Hauptmenü", 0xFF1E88E5, 0xFFFFFFFF, 30);
    }

    private void resultsOverlay(Gfx g, Race r, float vw, float cx) {
        float a = M.clamp(resultsT * 3f, 0f, 1f);
        g.setColor(M.withAlpha(0xFF000000, (int) (150 * a)));
        g.fillRect(0, 0, vw, Game.VH);
        float slide = (1f - a) * 60f;
        g.save();
        g.translate(0, slide);
        Ui.panel(g, cx - 400, 60, cx + 400, 660, 0xF5263238);
        Car p = r.player;
        String title = p.place == 1 ? "SIEG!" : "Platz " + p.place;
        Ui.text(g, title, cx, 132, 54, Gfx.ALIGN_CENTER, p.place == 1 ? 0xFFFFD740 : 0xFFFFFFFF);
        Ui.plainText(g, r.track.def.name + "  ·  " + r.laps + " Runden  ·  " + Settings.DIFFICULTY[game.settings.difficulty],
                cx, 168, 20, Gfx.ALIGN_CENTER, 0xFFB0BEC5, true);

        float c1 = cx - 350, c2 = cx - 290, c3 = cx + 120, c4 = cx + 340;
        float hy = 214;
        Ui.plainText(g, "Platz", c1, hy, 17, Gfx.ALIGN_LEFT, 0xFF90A4AE, true);
        Ui.plainText(g, "Fahrer", c2 + 30, hy, 17, Gfx.ALIGN_LEFT, 0xFF90A4AE, true);
        Ui.plainText(g, "Zeit", c3, hy, 17, Gfx.ALIGN_RIGHT, 0xFF90A4AE, true);
        Ui.plainText(g, "Beste Runde", c4, hy, 17, Gfx.ALIGN_RIGHT, 0xFF90A4AE, true);
        for (int i = 0; i < r.order.length; i++) {
            Car c = r.order[i];
            float y = 262 + i * 54;
            if (c == p) {
                g.setColor(0x33FFD740);
                g.fillRoundRect(c1 - 16, y - 36, c4 + 16, y + 14, 12);
            }
            int col = c == p ? 0xFFFFD740 : 0xFFFFFFFF;
            Ui.plainText(g, (i + 1) + ".", c1, y, 30, Gfx.ALIGN_LEFT, col, true);
            g.setColor(c.color);
            g.fillCircle(c2 + 10, y - 10, 11);
            Ui.plainText(g, c.name + "  (" + c.spec.name + ")", c2 + 30, y, 24, Gfx.ALIGN_LEFT, col, c == p);
            String time = c.finished ? M.time(c.finishMs) : "fährt noch ...";
            Ui.plainText(g, time, c3, y, 24, Gfx.ALIGN_RIGHT, col, false);
            Ui.plainText(g, c.bestLapMs > 0 ? M.time(c.bestLapMs) : "--", c4, y, 24, Gfx.ALIGN_RIGHT, col, false);
        }
        if (recordText != null) {
            float pulse = 1f + 0.04f * M.sin(game.time * 6f);
            Ui.text(g, recordText, cx, 506, 26 * pulse, Gfx.ALIGN_CENTER, 0xFFFFD740);
        } else {
            int best = game.settings.bestLap(game.settings.track);
            Ui.plainText(g, "Rundenrekord: " + (best > 0 ? M.time(best) : "--"), cx, 506, 21, Gfx.ALIGN_CENTER, 0xFFB0BEC5, true);
        }
        Ui.pill(g, ui, AGAIN, cx - 270, 560, cx - 20, 628, "Nochmal", 0xFF43A047, 0xFFFFFFFF, 30);
        Ui.pill(g, ui, MENU, cx + 20, 560, cx + 270, 628, "Hauptmenü", 0xFF1E88E5, 0xFFFFFFFF, 30);
        g.restore();
    }
}
