package de.rccars.flitzer.core;

import java.util.ArrayList;

/**
 * In-race screen: touch controls (buttons, thumb stick or tilt; the item button on the left), HUD,
 * minimap, countdown, pause menu, results with championship points, prize money and challenges, and the replay.
 */
final class RaceScreen {
    private static final int PAUSE = 1, RESUME = 2, RESTART = 3, MENU = 4, AGAIN = 5, REPLAY = 6, NEXT = 7, SKIP = 8, PODIUM = 9,
            LOBBY = 10;
    /** Award ceremony before the result table (not in time trials). */
    private boolean podium;
    private float podiumT;

    final Ui ui = new Ui();
    private final Game game;
    boolean paused, results;
    private float resultsT;
    private boolean finishDone;
    private String recordText;
    private float[] mini;
    private int miniN;
    private float[][] miniBr;
    private float lastRender = -1;
    private boolean cLeft, cRight, cGas, cBrake, cItem, prevItem, cTurbo, prevTurbo;

    // thumb stick
    private int stickId = -1;
    private float stickOX, stickOY, stickX, stickY, stickSteer;

    // results
    private int coinsWon;
    private final ArrayList<Integer> newChallenges = new ArrayList<Integer>();
    private boolean cupAdvanced, cupFinished;
    /** Number of this race in the championship and how many races it has, for the results. */
    private int cupRaceNo, cupRaceCount;
    private int cupFinalRank;
    private final int[] cupGain = new int[4];
    private int lastLaps;
    private int refLapMs = -1;
    private boolean beatGhost;

    RaceScreen(Game game) {
        this.game = game;
    }

    void begin() {
        paused = false;
        results = false;
        resultsT = 0;
        podium = false;
        podiumT = 0;
        rowY = null;
        rowInit = false;
        shownPlace = 0;
        placeFrom = 0;
        placeT = 9f;
        finishDone = false;
        recordText = null;
        mini = null;
        miniBr = null;
        lastRender = -1;
        stickId = -1;
        coinsWon = 0;
        newChallenges.clear();
        cupAdvanced = cupFinished = false;
        cupRaceNo = Math.max(0, game.settings.cupRace) + 1;
        cupRaceCount = game.settings.cupTracks.length;
        lastLaps = 0;
        beatGhost = false;
        Race r = game.race;
        refLapMs = r != null && r.ghost != null ? r.ghost.lapMs : game.settings.bestLap(game.curTrack, game.curVariant);
    }

    private boolean trial() {
        return game.curMode == Settings.MODE_TRIAL;
    }

    private boolean cup() {
        return game.curMode == Settings.MODE_CUP && !game.testDrive;
    }

    /** A race with other players: it never stops for one of them, and there is no restart. */
    private boolean multi() {
        return game.curMode == Settings.MODE_MULTI;
    }

    // ------------------------------------------------------------------ layout

    private float gasX() {
        return game.vw - 118;
    }

    private static final float GAS_Y = 598, GAS_R = 92;

    private float brakeX() {
        return game.settings.tilt() ? 130 : game.vw - 302;
    }

    private float brakeY() {
        return game.settings.tilt() ? 610 : 632;
    }

    private float brakeR() {
        return game.settings.tilt() ? 82 : 66;
    }

    private static final float LEFT_X = 104, RIGHT_X = 280, STEER_Y = 610, STEER_R = 80;
    /** The item button sits on the left, above the steering. */
    private static final float ITEM_X = 192, ITEM_Y = 418, ITEM_R = 62;
    private static final float STICK_X = 190, STICK_Y = 596, STICK_R = 86;
    /** The turbo button sits on the left next to the item button; its ring is the turbo meter. */
    private static final float TURBO_X = 346, TURBO_Y = 430, TURBO_R = 56;

    private float turboX() {
        return TURBO_X;
    }

    // ------------------------------------------------------------------ update

    void update(float dt) {
        Race r = game.race;
        if (r.replaying) {
            r.update(dt);
            sound(r);
            return;
        }
        readControls(r);
        if (paused && multi()) {
            // the others drive on: this car rolls out
            r.inSteer = 0;
            r.inThrottle = 0;
            r.inBrake = 0;
            r.fire = false;
            r.turboFire = false;
        }
        if (!paused || multi()) r.update(dt);
        Car p = r.player;
        if (p != null && p.laps > lastLaps && p.laps >= 1) {
            lapFeedback(r, p);
            lastLaps = p.laps;
        }
        if (r.state == Race.PLAYER_DONE) {
            if (!finishDone) finish(r);
            if (!results && r.stateTime > 2.8f) {
                results = true;
                resultsT = 0;
                // with other players the order is not final yet when this phone's player is in
                podium = !trial() && !multi() && r.cars.length >= 2;
                podiumT = 0;
            }
        }
        if (podium) {
            podiumT += dt;
            if (podiumT > 6f) endPodium();
        } else if (results) {
            resultsT += dt;
        }
        sound(r);
    }

    /** Time trial: how the lap compares with the best one. */
    private void lapFeedback(Race r, Car p) {
        if (!trial() || p.lastLapMs <= 0) return;
        int lap = p.lastLapMs;
        if (refLapMs <= 0 || lap < refLapMs) {
            if (refLapMs > 0) beatGhost = true;
            r.showBanner(refLapMs > 0 ? "Bestzeit!  −" + secs(refLapMs - lap) : "Runde " + M.time(lap), 1.8f, 0xFF76FF03);
            refLapMs = lap;
        } else {
            r.showBanner("+" + secs(lap - refLapMs), 1.6f, 0xFFFF8A80);
        }
    }

    private static String secs(int ms) {
        int cs = Math.round(ms / 10f);
        return cs / 100 + "," + (cs % 100 < 10 ? "0" : "") + cs % 100 + " s";
    }

    private void readControls(Race r) {
        cLeft = cRight = cGas = cBrake = cItem = cTurbo = false;
        int mode = game.settings.steer;
        boolean tilt = mode == Settings.STEER_TILT;
        boolean stick = mode == Settings.STEER_STICK;
        if (stickId >= 0 && (!game.pDown[stickId] || paused || results)) stickId = -1;
        boolean stickHeld = false;
        if (!paused && !results) {
            float vw = game.vw;
            for (int i = 0; i < Game.MAXP; i++) {
                if (!game.pDown[i] || game.pButton[i] >= 0) continue;
                float x = game.pX[i], y = game.pY[i];
                if (i != stickId && r.items.enabled && M.len(x - ITEM_X, y - ITEM_Y) < ITEM_R + 14) {
                    cItem = true;
                    continue;
                }
                if (i != stickId && M.len(x - turboX(), y - TURBO_Y) < TURBO_R + 14) {
                    cTurbo = true;
                    continue;
                }
                if (y < 230 && i != stickId) continue;
                if (x < vw * 0.42f || i == stickId) {
                    if (tilt) cBrake = true;
                    else if (stick) {
                        if (stickId < 0) {
                            stickId = i;
                            stickOX = x;
                            stickOY = y;
                        }
                        if (i == stickId) {
                            stickX = x;
                            stickY = y;
                            stickHeld = true;
                        }
                    } else if (x < (LEFT_X + RIGHT_X) / 2) cLeft = true;
                    else cRight = true;
                } else if (x > vw * 0.55f) {
                    float dg = M.len(x - gasX(), y - GAS_Y);
                    float db = tilt ? Float.MAX_VALUE : M.len(x - brakeX(), y - brakeY());
                    if (dg <= db) cGas = true;
                    else cBrake = true;
                }
            }
        }
        stickSteer = 0;
        if (stickHeld) {
            float dx = stickX - stickOX;
            // the stick follows a thumb that slides too far
            if (Math.abs(dx) > STICK_R) {
                stickOX = stickX - Math.signum(dx) * STICK_R;
                dx = stickX - stickOX;
            }
            float v = dx / (STICK_R * 0.8f);
            float a = Math.abs(v);
            stickSteer = a < 0.08f ? 0f : Math.signum(v) * Math.min(1f, (a - 0.08f) / 0.92f);
        }
        if (game.kLeft) cLeft = true;
        if (game.kRight) cRight = true;
        if (game.kUp) cGas = true;
        if (game.kDown) cBrake = true;
        if (cItem && !prevItem) r.fire = true;
        prevItem = cItem;
        if (game.kTurbo) cTurbo = true;
        if (cTurbo && !prevTurbo) r.turboFire = true;
        prevTurbo = cTurbo;
        float steer = (cRight ? 1f : 0f) - (cLeft ? 1f : 0f);
        if (steer == 0 && stickHeld) steer = stickSteer;
        if (tilt && steer == 0) steer = game.tilt;
        r.inSteer = M.clamp(steer, -1f, 1f);
        r.inThrottle = cGas ? 1f : 0f;
        r.inBrake = cBrake ? 1f : 0f;
    }

    private void sound(Race r) {
        Synth s = game.synth;
        Car p = r.player;
        s.setDuck(paused ? 0.4f : 1f);
        if (paused || p == null || r.replaying) {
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
        s.setSurface(p.puddle ? Track.WATER : p.surface, p.air || p.respawn > 0 ? 0f : ratio);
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

    // ------------------------------------------------------------------ the finish: records, coins, points, challenges

    private void finish(Race r) {
        finishDone = true;
        Settings st = game.settings;
        Car p = r.player;
        int ti = game.curTrack, va = game.curVariant;
        StringBuilder sb = new StringBuilder();
        boolean record = false;
        if (multi()) {
            // against friends: no prize money and no challenges, only the own lap record counts
            game.net.finishedRace();
            if (p.bestLapMs > 0) {
                int old = st.bestLap(ti, va);
                if (old < 0 || p.bestLapMs < old) {
                    st.setBestLap(ti, va, p.bestLapMs);
                    recordText = "Neuer Rundenrekord: " + M.time(p.bestLapMs) + "!";
                    game.sfx(Sfx.RECORD, 1f);
                }
            }
            st.save();
            return;
        }
        if (p.bestLapMs > 0) {
            int old = st.bestLap(ti, va);
            if (old < 0 || p.bestLapMs < old) {
                st.setBestLap(ti, va, p.bestLapMs);
                sb.append("Neuer Rundenrekord: ").append(M.time(p.bestLapMs)).append("!");
                record = true;
            }
        }
        if (p.finishMs > 0 && !trial()) {
            int old = st.bestRace(ti, va, r.laps);
            if (old < 0 || p.finishMs < old) {
                st.setBestRace(ti, va, r.laps, p.finishMs);
                if (sb.length() > 0) sb.append("   ");
                sb.append("Bestzeit Rennen!");
                record = true;
            }
        }
        // the ghost of the best time trial lap
        if (trial() && r.sessionBest != null) {
            Ghost saved = Ghost.decode(st.ghost(ti, va));
            if (saved == null || r.sessionBest.lapMs < saved.lapMs) {
                if (saved != null) beatGhost = true;
                st.setGhost(ti, va, r.sessionBest.encode());
            }
        }
        if (p.place == 1 && !trial() && !game.isCustom(ti)) st.addWin(ti);
        if (record) game.sfx(Sfx.RECORD, 1f);
        if (sb.length() > 0) recordText = sb.toString();

        // championship: points, and prize money for the place in each race and for the final standing
        int coins = 0;
        if (cup()) {
            cupResult(r, st);
            if (cupAdvanced) coins += Game.racePrize(p.place, game.curDifficulty);
            if (cupFinished) coins += Game.finalPrize(cupFinalRank, game.curDifficulty);
        }
        st.addCoins(coins);
        coinsWon = coins;

        Challenges.Result cr = new Challenges.Result();
        cr.mode = game.curMode;
        cr.trackIdx = ti;
        cr.variant = va;
        cr.weather = game.curWeather;
        cr.difficulty = game.curDifficulty;
        cr.assist = st.assist;
        cr.place = p.place;
        cr.finished = p.finished;
        cr.custom = game.isCustom(ti);
        cr.beatGhost = beatGhost;
        cr.cupWon = cupFinished && cupFinalRank == 1;
        cr.race = r;
        newChallenges.addAll(Challenges.check(st, cr));
        if (coins > 0 || !newChallenges.isEmpty()) game.sfx(Sfx.COIN, 0.9f);
        st.save();
    }

    private void cupResult(Race r, Settings st) {
        java.util.Arrays.fill(cupGain, 0);
        if (r.player.place > 3) return;
        for (int i = 0; i < r.order.length; i++) {
            Car c = r.order[i];
            int slot = indexOf(r, c);
            if (slot < 0 || slot >= 4) continue;
            cupGain[slot] = Game.CUP_POINTS[Math.min(i, Game.CUP_POINTS.length - 1)];
            st.cupPoints[slot] += cupGain[slot];
        }
        cupAdvanced = true;
        st.cupRace++;
        if (st.cupRace >= st.cupTracks.length) {
            cupFinished = true;
            int me = st.cupPoints[3];
            int rank = 1;
            for (int i = 0; i < 3; i++) if (st.cupPoints[i] > me) rank++;
            cupFinalRank = rank;
            String key = "cup_best_" + st.cupDifficulty;
            int best = st.stat(key);
            if (best == 0 || rank < best) st.setStat(key, rank);
            st.cupRace = -1;
            st.setCupType(st.cupType);
        }
        st.saveCup();
    }

    private static int indexOf(Race r, Car c) {
        for (int i = 0; i < r.cars.length; i++) if (r.cars[i] == c) return i;
        return -1;
    }

    // ------------------------------------------------------------------ input

    private void endPodium() {
        podium = false;
        resultsT = 0;
    }

    void click(int id) {
        Race r = game.race;
        switch (id) {
            case PODIUM:
                if (podiumT > 0.5f) endPodium();
                break;
            case PAUSE:
                if (!results) paused = true;
                break;
            case RESUME:
                paused = false;
                break;
            case RESTART:
            case AGAIN:
                if (multi()) return;
                if (r != null) r.stopReplay();
                game.restartRace();
                break;
            case MENU:
                if (r != null) r.stopReplay();
                if (multi()) {
                    game.net.leaveRoom();
                    game.toMainMenu();
                } else {
                    game.toMainMenu();
                }
                break;
            case LOBBY:
                game.toLobby();
                break;
            case REPLAY:
                if (multi()) return;
                if (r != null) r.startReplay();
                break;
            case SKIP:
                if (r != null) r.stopReplay();
                break;
            case NEXT:
                if (cupFinished) game.toCeremony(cupFinalRank, coinsWon);
                else game.toCupOverview();
                break;
            default:
                return;
        }
        game.sfx(Sfx.CLICK, 0.8f);
    }

    void key(int code) {
        Race r = game.race;
        if (r != null && r.replaying) {
            if (code == Game.KEY_PAUSE || code == Game.KEY_BACK || code == Game.KEY_ENTER) r.stopReplay();
            return;
        }
        if (code == Game.KEY_PAUSE || code == Game.KEY_BACK) back();
        else if (code == Game.KEY_ENTER) {
            if (results) click(multi() ? LOBBY : cup() && cupAdvanced ? NEXT : AGAIN);
            else if (paused) click(RESUME);
            else if (r != null) r.fire = true;
        } else if (code == Game.KEY_FIRE && !paused && !results && r != null) {
            r.fire = true;
        }
    }

    void back() {
        Race r = game.race;
        if (r != null && r.replaying) r.stopReplay();
        else if (results) {
            if (multi()) game.toLobby();
            else if (cup() && cupAdvanced && !cupFinished) game.toCupOverview();
            else game.toMainMenu();
        }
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
        // miniature look: the world is captured and blurred at the top and the bottom (not the HUD)
        WorldRenderer world = game.world;
        Fx fx = world.fx;
        world.shaders = game.shadersWanted() && g.fxLevel() >= Gfx.FX_SHADERS;
        fx.tiltBand = game.settings.tiltShift && game.effectiveQuality() == 2 ? 0.3f : 0f;
        fx.tiltRadius = 0.011f;
        boolean scene = (fx.tiltBand > 0 || world.shaders) && g.beginFx(Fx.SCENE);
        if (!scene) world.shaders = false;
        synchronized (TrackArt.LOCK) {
            world.draw(g, vw, Game.VH, paused ? 0 : dt);
        }
        if (scene) {
            world.sceneFx(vw, Game.VH);
            g.endFx(Fx.SCENE, fx);
        }
        if (r.replaying) {
            replayOverlay(g, r, vw, cx);
            return;
        }

        hudDt = dt;
        if (!results) {
            hud(g, r, vw);
            if (!paused) drawControls(g);
            countdown(g, r, cx);
            if (multi()) netLine(g, r, cx);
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
        if (results && podium) {
            podiumOverlay(g, r, vw, cx);
        } else if (results) {
            resultsOverlay(g, r, vw, cx);
        }
    }

    private void hud(Gfx g, Race r, float vw) {
        Car p = r.player;
        boolean tt = trial();
        g.setColor(0x8C000000);
        int lap = Math.min(r.laps, Math.max(1, p.laps + 1));
        if (!tt) {
            // place & lap
            g.fillRoundRect(14, 14, 280, 116, 18);
            Ui.plainText(g, "PLATZ", 30, 40, 16, Gfx.ALIGN_LEFT, 0xFFB0BEC5, true);
            placeNumber(g, r, p);
            Ui.plainText(g, "/" + r.cars.length, 72, 100, 26, Gfx.ALIGN_LEFT, 0xFFCFD8DC, true);
            Ui.plainText(g, "RUNDE", 150, 40, 16, Gfx.ALIGN_LEFT, 0xFFB0BEC5, true);
            Ui.text(g, lap + "/" + r.laps, 148, 96, 42, Gfx.ALIGN_LEFT, 0xFFFFFFFF);

            // standings
            float sy = 128;
            // a full multiplayer field (up to eight cars) gets narrower rows, clear of the item button
            float rh = Math.min(27f, 176f / Math.max(1, r.cars.length));
            float fs = rh >= 24 ? 18 : 16;
            g.setColor(0x6E000000);
            g.fillRoundRect(14, sy, 230, sy + r.cars.length * rh + 10, 14);
            if (rowY == null || rowY.length != r.cars.length) rowY = new float[r.cars.length];
            float k = 1f - M.exp(-9f * hudDt);
            for (int i = 0; i < r.order.length; i++) {
                Car c = r.order[i];
                int ci = indexInCars(r, c);
                float target = i * rh;
                if (!rowInit) rowY[ci] = target;
                rowY[ci] += (target - rowY[ci]) * k;
                float y = sy + rh - 1 + rowY[ci];
                g.setColor(c.color);
                g.fillCircle(34, y - 6, rh >= 24 ? 8 : 7);
                int col = c == p ? 0xFFFFD740 : 0xFFFFFFFF;
                Ui.plainText(g, (i + 1) + "  " + c.name, 50, y, fs, Gfx.ALIGN_LEFT, col, c == p);
            }
            rowInit = true;
        } else {
            g.fillRoundRect(14, 14, 250, 116, 18);
            Ui.plainText(g, "ZEITFAHREN", 30, 40, 16, Gfx.ALIGN_LEFT, 0xFFB0BEC5, true);
            Ui.text(g, "Runde " + lap + "/" + r.laps, 28, 92, 38, Gfx.ALIGN_LEFT, 0xFFFFFFFF);
            float sy = 128;
            g.setColor(0x6E000000);
            g.fillRoundRect(14, sy, 250, sy + 70, 14);
            Ui.plainText(g, "Geist: " + (r.ghost != null ? M.time(r.ghost.lapMs) : "noch keiner"), 30, sy + 28, 18,
                    Gfx.ALIGN_LEFT, 0xFFB3E5FC, true);
            Ui.plainText(g, "Letzte: " + (p.lastLapMs > 0 ? M.time(p.lastLapMs) : "--"), 30, sy + 54, 18, Gfx.ALIGN_LEFT,
                    0xFFFFFFFF, false);
        }

        // time
        float cx = vw / 2;
        g.setColor(0x8C000000);
        g.fillRoundRect(cx - 130, 14, cx + 130, 94, 18);
        int ms = r.state == Race.COUNTDOWN ? 0 : (p.finished ? p.finishMs : r.timeMs());
        Ui.text(g, M.time(ms), cx, 56, 36, Gfx.ALIGN_CENTER, 0xFFFFFFFF);
        String sub = p.bestLapMs > 0 ? "Beste Runde " + M.time(p.bestLapMs) : "Runde " + M.time(Math.max(0, ms - p.lapStartMs));
        Ui.plainText(g, sub, cx, 82, 17, Gfx.ALIGN_CENTER, 0xFFB0BEC5, true);
        if (cup()) {
            Ui.plainText(g, "Meisterschaft · Rennen " + (game.curTrack + 1) + "/6", cx, 116, 17, Gfx.ALIGN_CENTER, 0xFFFFE082, true);
        }

        // speed and active effects
        speedometer(g, p, cx, Game.VH - 18);
        String eff = p.shield > 0 ? "Schild" : (p.magnetPull > 0 ? "Magnet" : (p.jammed > 0 ? "Funkstörung" : null));
        if (eff != null) Ui.plainText(g, eff, cx, Game.VH - 112, 18, Gfx.ALIGN_CENTER, 0xFFB2EBF2, true);

        minimap(g, r, vw);
    }

    private float[] rowY;
    private boolean rowInit;
    private float hudDt;
    private int shownPlace;
    private float placeT = 9f;
    private int placeFrom;

    /** The big place number; a change slides the new number in, green when gained, red when lost. */
    private void placeNumber(Gfx g, Race r, Car p) {
        // before the first step of the race the order is not known yet
        if (p.place == 0) return;
        if (shownPlace == 0) shownPlace = p.place;
        if (p.place != shownPlace) {
            placeFrom = shownPlace;
            shownPlace = p.place;
            placeT = 0;
        }
        placeT += hudDt;
        float u = M.clamp(placeT / 0.35f, 0f, 1f);
        int base = p.place == 1 ? 0xFFFFD740 : 0xFFFFFFFF;
        if (u < 1f && placeFrom != 0) {
            float e = u * u * (3 - 2 * u);
            boolean gained = shownPlace < placeFrom;
            float dir = gained ? 1f : -1f;
            g.save();
            g.clipRect(18, 44, 72, 112);
            Ui.text(g, String.valueOf(placeFrom), 28, 100 - dir * e * 60f, 58, Gfx.ALIGN_LEFT, M.alpha(0xFFFFFFFF, 1f - e));
            Ui.text(g, String.valueOf(shownPlace), 28, 100 + dir * (1f - e) * 60f, 58, Gfx.ALIGN_LEFT,
                    gained ? 0xFF69F0AE : 0xFFFF5252);
            g.restore();
            return;
        }
        float flash = M.clamp(1f - (placeT - 0.35f) / 0.6f, 0f, 1f);
        int col = placeFrom == 0 ? base : M.mix(base, shownPlace < placeFrom ? 0xFF69F0AE : 0xFFFF5252, flash);
        float pop = 1f + 0.18f * flash;
        Ui.text(g, String.valueOf(shownPlace), 28, 100, 58 * pop, Gfx.ALIGN_LEFT, col);
    }

    private final float[] arcPts = new float[2 * 40];

    /** Round speedometer: a half dial with a colored scale, needle and the speed in km/h. */
    private void speedometer(Gfx g, Car p, float cx, float cy) {
        float rad = 62f;
        float maxK = Math.max(40f, (float) Math.ceil(p.spec.maxSpeed * 0.1f * 1.35f / 10f) * 10f);
        float kmh = p.speed() * 0.1f;
        float f = M.clamp(kmh / maxK, 0f, 1f);
        g.radialGradient(cx, cy, rad + 12, 0xB0000000, 0x60000000);
        g.fillCircle(cx, cy, rad + 12);
        float a0 = M.PI * 1.08f, a1 = M.PI * 1.92f;
        // scale: dim track, then the lit part up to the speed
        g.setStrokeWidth(7f);
        g.setColor(0x40FFFFFF);
        arc(g, cx, cy, rad - 4, a0, a1);
        int col = p.turbo > 0 ? 0xFFFFEB3B : (f < 0.6f ? 0xFF69F0AE : (f < 0.85f ? 0xFFFFD740 : 0xFFFF5252));
        g.setColor(col);
        if (f > 0.01f) arc(g, cx, cy, rad - 4, a0, a0 + (a1 - a0) * f);
        g.setStrokeWidth(2f);
        g.setColor(0xB0FFFFFF);
        for (int i = 0; i <= 8; i++) {
            float a = a0 + (a1 - a0) * i / 8f;
            float c = M.cos(a), sn = M.sin(a);
            float r0 = i % 2 == 0 ? rad - 18 : rad - 14;
            g.line(cx + c * r0, cy + sn * r0, cx + c * (rad - 10), cy + sn * (rad - 10));
        }
        // needle
        float an = a0 + (a1 - a0) * f;
        g.setStrokeWidth(3.5f);
        g.setColor(0xFFFF7043);
        g.line(cx, cy, cx + M.cos(an) * (rad - 12), cy + M.sin(an) * (rad - 12));
        g.setColor(0xFF263238);
        g.fillCircle(cx, cy, 6);
        Ui.text(g, String.valueOf(Math.round(kmh)), cx, cy - 18, 26, Gfx.ALIGN_CENTER, p.turbo > 0 ? 0xFFFFEB3B : 0xFFFFFFFF);
        Ui.plainText(g, "km/h", cx, cy - 2, 13, Gfx.ALIGN_CENTER, 0xFFB0BEC5, true);
    }

    private void arc(Gfx g, float cx, float cy, float r, float from, float to) {
        int n = Math.max(2, Math.min(40, (int) (Math.abs(to - from) / 0.08f) + 2));
        for (int i = 0; i < n; i++) {
            float a = from + (to - from) * i / (n - 1);
            arcPts[i * 2] = cx + M.cos(a) * r;
            arcPts[i * 2 + 1] = cy + M.sin(a) * r;
        }
        g.strokePoly(arcPts, n, false);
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
        // a little map in the colors of the track: ground, water and the road with its edge
        Theme th = Theme.of(t.def.theme);
        g.setColor(0x80000000);
        g.fillRoundRect(ml - 10, mt - 2, ml + mw + 10, mt + mh + 18, 16);
        g.setColor(M.withAlpha(M.darker(th.g1, th.night ? 0.1f : 0.25f), 0xC8));
        g.fillRoundRect(ml - 6, mt + 2, ml + mw + 6, mt + mh + 14, 12);
        g.save();
        g.translate(ml, mt + 8);
        g.scale(ms, ms);
        for (int i = 0; i < t.zones.size(); i++) {
            TrackDef.Zone z = t.zones.get(i);
            int zc;
            if (z.type == Track.WATER) zc = th.shallow;
            else if (z.type == Track.DEEP) zc = th.deep;
            else if (z.type == Track.MUD) zc = th.mud1;
            else if (z.type == Track.SAND) zc = th.sand1;
            else if (z.type == Track.GRAVEL) zc = 0xFF9A958B;
            else continue;
            g.save();
            g.translate(z.cx, z.cy);
            g.rotate(z.angle);
            g.setColor(M.withAlpha(zc, 0xD0));
            g.fillOval(0, 0, z.rx, z.ry);
            g.restore();
        }
        g.setColor(M.withAlpha(M.darker(th.rEdge, 0.35f), 0xE0));
        g.setStrokeWidth(t.hw * 1.25f);
        boolean showBr = !t.def.hiddenShortcuts;
        if (showBr) for (int b = 0; b < miniBr.length; b++) g.strokePoly(miniBr[b], miniBr[b].length / 2, false);
        g.setStrokeWidth(t.hw * 1.75f);
        g.strokePoly(mini, miniN, true);
        int road = M.mix(th.r1, 0xFFFFFFFF, 0.25f);
        g.setColor(M.withAlpha(road, 0xC0));
        g.setStrokeWidth(t.hw * 0.8f);
        if (showBr) for (int b = 0; b < miniBr.length; b++) g.strokePoly(miniBr[b], miniBr[b].length / 2, false);
        g.setColor(road);
        g.setStrokeWidth(t.hw * 1.2f);
        g.strokePoly(mini, miniN, true);
        // start line
        float sx = t.px[0], sy = t.py[0], nx = -t.ty[0] * t.hw * 0.9f, ny = t.tx[0] * t.hw * 0.9f;
        g.setStrokeWidth(28f);
        g.setColor(0xFFFFFFFF);
        g.line(sx - nx, sy - ny, sx + nx, sy + ny);
        g.setStrokeWidth(14f);
        g.setColor(0xFF111111);
        g.line(sx - nx, sy - ny, sx + nx, sy + ny);
        if (r.ghostVisible) {
            g.setColor(0xAAB3E5FC);
            g.fillCircle(r.ghostNow.x, r.ghostNow.y, 70);
        }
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
        int mode = game.settings.steer;
        if (mode == Settings.STEER_KEYS) {
            roundButton(g, LEFT_X, STEER_Y, STEER_R, cLeft, 0);
            roundButton(g, RIGHT_X, STEER_Y, STEER_R, cRight, 1);
        } else if (mode == Settings.STEER_STICK) {
            stickControl(g);
        }
        roundButton(g, brakeX(), brakeY(), brakeR(), cBrake, 2);
        roundButton(g, gasX(), GAS_Y, GAS_R, cGas, 3);
        if (game.race.items.enabled) itemButton(g);
        turboButton(g);
    }

    /** Turbo button with the meter as a ring around it: it glows when full and drains while it burns. */
    private void turboButton(Gfx g) {
        Car p = game.race.player;
        if (p == null) return;
        float x = turboX(), y = TURBO_Y, rad = TURBO_R;
        float f = M.clamp(p.turboCharge, 0, 1);
        boolean full = f >= 1f && p.turbo <= 0;
        boolean burning = p.turbo > 0;
        float pulse = full ? 0.5f + 0.5f * M.sin(game.time * 8f) : 0f;
        if (full || burning) {
            g.radialGradient(x, y, rad + 30, M.alpha(burning ? 0xFFFF6D00 : 0xFFFFEB3B, 0.35f + 0.25f * pulse), 0x00FFD740);
            g.fillCircle(x, y, rad + 30);
        }
        g.setColor(cTurbo ? 0x88FFFFFF : (full ? 0x88263238 : 0x44000000));
        g.fillCircle(x, y, rad);
        // the meter: an empty track and the filled part from the top, clockwise
        g.setColor(0x44FFFFFF);
        g.setStrokeWidth(8f);
        g.strokeCircle(x, y, rad - 5);
        if (f > 0.005f) {
            int n = Math.max(2, (int) (48 * f) + 1);
            float[] pts = new float[n * 2];
            for (int k = 0; k < n; k++) {
                float a = -M.PI / 2 + M.TAU * f * k / (n - 1);
                pts[k * 2] = x + M.cos(a) * (rad - 5);
                pts[k * 2 + 1] = y + M.sin(a) * (rad - 5);
            }
            int col = burning ? 0xFFFF6D00 : (full ? M.mix(0xFFFFEB3B, 0xFFFFFFFF, pulse) : M.mix(0xFF29B6F6, 0xFF00E5FF, f));
            g.setColor(col);
            g.setStrokeWidth(8f);
            g.strokePoly(pts, n, false);
        }
        // flame icon
        int ic = full || burning ? 0xFFFFFFFF : 0x99FFFFFF;
        float s = rad * 0.34f;
        P[0] = x;
        P[1] = y - s * 1.3f;
        P[2] = x + s * 0.8f;
        P[3] = y + s * 0.2f;
        P[4] = x;
        P[5] = y + s * 0.9f;
        P[6] = x - s * 0.8f;
        P[7] = y + s * 0.2f;
        g.setColor(full || burning ? 0xFFFF9100 : 0x88FFB74D);
        g.fillPoly(P, 4);
        g.setColor(full || burning ? 0xFFFFEB3B : 0x66FFF59D);
        g.fillCircle(x, y + s * 0.25f, s * 0.42f);
        g.setColor(ic);
        g.text("TURBO", x, y + rad * 0.62f, rad * 0.24f, Gfx.ALIGN_CENTER, true);
        if (full) Ui.plainText(g, "Turbo bereit!", x, y - rad - 14, 19, Gfx.ALIGN_CENTER, 0xFFFFEB3B, true);
    }

    private void stickControl(Gfx g) {
        boolean held = stickId >= 0;
        float bx = held ? stickOX : STICK_X, by = held ? stickOY : STICK_Y;
        g.setColor(held ? 0x40FFFFFF : 0x26FFFFFF);
        g.fillCircle(bx, by, STICK_R);
        g.setColor(held ? 0x99FFFFFF : 0x55FFFFFF);
        g.setStrokeWidth(4);
        g.strokeCircle(bx, by, STICK_R - 2);
        // left / right marks
        g.setColor(0x66FFFFFF);
        for (int s = -1; s <= 1; s += 2) {
            P[0] = bx + s * (STICK_R - 14);
            P[1] = by;
            P[2] = bx + s * (STICK_R - 30);
            P[3] = by - 12;
            P[4] = bx + s * (STICK_R - 30);
            P[5] = by + 12;
            g.fillPoly(P, 3);
        }
        float kx = held ? M.clamp(stickX, bx - STICK_R, bx + STICK_R) : bx;
        float ky = held ? by + M.clamp(stickY - by, -STICK_R * 0.4f, STICK_R * 0.4f) : by;
        g.radialGradient(kx - 10, ky - 12, 50, held ? 0xEEFFFFFF : 0xAAFFFFFF, held ? 0xAAB0BEC5 : 0x66B0BEC5);
        g.fillCircle(kx, ky, 40);
        g.setColor(0x55000000);
        g.setStrokeWidth(2);
        g.strokeCircle(kx, ky, 40);
    }

    private void itemButton(Gfx g) {
        Car p = game.race.player;
        if (p == null) return;
        float x = ITEM_X, y = ITEM_Y, rad = ITEM_R;
        boolean ready = p.item != Items.NONE;
        int col = ready ? Items.color(p.item) : 0xFFFFD740;
        float pulse = ready ? 0.5f + 0.5f * M.sin(game.time * 7f) : 0f;
        if (ready) {
            g.radialGradient(x, y, rad + 26, M.alpha(col, 0.35f + 0.25f * pulse), M.alpha(col, 0f));
            g.fillCircle(x, y, rad + 26);
        }
        // the stack: one disc behind the button for every extra item
        for (int k = Math.min(p.itemCount, Items.MAX_STACK) - 1; k >= 1; k--) {
            float ox = x + k * 9f, oy = y - k * 9f;
            g.setColor(0x66263238);
            g.fillCircle(ox, oy, rad);
            g.setColor(M.alpha(col, 0.7f));
            g.setStrokeWidth(3);
            g.strokeCircle(ox, oy, rad - 2);
        }
        g.setColor(cItem ? 0x88FFFFFF : (ready ? 0x99263238 : 0x44000000));
        g.fillCircle(x, y, rad);
        g.setColor(ready ? M.mix(col, 0xFFFFFFFF, pulse * 0.6f) : 0x66FFFFFF);
        g.setStrokeWidth(ready ? 5 : 4);
        g.strokeCircle(x, y, rad - 2);
        // a short pop when an item was taken
        float pop = p.itemPop > 0 ? 1f + 0.35f * M.sin(p.itemPop / 0.35f * M.PI) : 1f;
        ItemPainter.icon(g, p.item, x, y, rad * 0.5f * pop);
        if (ready) {
            Ui.plainText(g, Items.NAMES[p.item], x, y - rad - 14, 20, Gfx.ALIGN_CENTER, 0xFFFFFFFF, true);
            if (p.itemCount > 1) {
                float bx = x + rad * 0.72f, by = y + rad * 0.66f;
                g.setColor(0xFF263238);
                g.fillCircle(bx, by, 17);
                g.setColor(col);
                g.setStrokeWidth(3);
                g.strokeCircle(bx, by, 16);
                Ui.plainText(g, "x" + p.itemCount, bx, by + 7, 19, Gfx.ALIGN_CENTER, 0xFFFFFFFF, false);
            }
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

    /** Multiplayer: waiting for the others before the start, or the connection is gone. */
    private void netLine(Gfx g, Race r, float cx) {
        NetPlay n = game.net;
        String t = null;
        int col = 0xFFFFFFFF;
        if (n.client == null) {
            t = "Keine Verbindung mehr – du fährst allein weiter";
            col = 0xFFFF8A80;
        } else if (r.state == Race.COUNTDOWN && r.hold) {
            t = n.waitText();
            if ((int) (game.time * 2f) % 2 == 0) t += " ...";
        }
        if (t == null) return;
        float w = g.textWidth(t, 24, true) + 48;
        g.setColor(0xB0000000);
        g.fillRoundRect(cx - w / 2, 226, cx + w / 2, 272, 23);
        Ui.plainText(g, t, cx, 258, 24, Gfx.ALIGN_CENTER, col, true);
    }

    private void pauseOverlay(Gfx g, float vw, float cx) {
        if (multi()) {
            g.setColor(0x80000000);
            g.fillRect(0, 0, vw, Game.VH);
            Ui.panel(g, cx - 250, 130, cx + 250, 590, 0xF0263238);
            Ui.text(g, "PAUSE", cx, 206, 52, Gfx.ALIGN_CENTER, 0xFFFFFFFF);
            Ui.plainText(g, "Die anderen fahren weiter!", cx, 244, 22, Gfx.ALIGN_CENTER, 0xFFFFCC80, true);
            Ui.pill(g, ui, RESUME, cx - 170, 284, cx + 170, 350, "Weiter", 0xFF43A047, 0xFFFFFFFF, 30);
            Ui.pill(g, ui, LOBBY, cx - 170, 372, cx + 170, 438, "Aufgeben", 0xFFFB8C00, 0xFFFFFFFF, 30);
            Ui.pill(g, ui, MENU, cx - 170, 460, cx + 170, 526, "Spiel verlassen", 0xFF1E88E5, 0xFFFFFFFF, 28);
            return;
        }
        g.setColor(0x99000000);
        g.fillRect(0, 0, vw, Game.VH);
        Ui.panel(g, cx - 230, 150, cx + 230, 570, 0xF0263238);
        Ui.text(g, "PAUSE", cx, 230, 56, Gfx.ALIGN_CENTER, 0xFFFFFFFF);
        Ui.pill(g, ui, RESUME, cx - 160, 280, cx + 160, 346, "Weiter", 0xFF43A047, 0xFFFFFFFF, 30);
        Ui.pill(g, ui, RESTART, cx - 160, 368, cx + 160, 434, "Neustart", 0xFFFB8C00, 0xFFFFFFFF, 30);
        Ui.pill(g, ui, MENU, cx - 160, 456, cx + 160, 522, game.testDrive ? "Zum Editor" : "Hauptmenü", 0xFF1E88E5,
                0xFFFFFFFF, 30);
    }

    private void replayOverlay(Gfx g, Race r, float vw, float cx) {
        g.setColor(0x66000000);
        g.fillRect(0, 0, vw, 70);
        g.fillRect(0, Game.VH - 64, vw, Game.VH);
        boolean blink = ((int) (game.time * 2)) % 2 == 0;
        g.setColor(blink ? 0xFFFF1744 : 0x55FF1744);
        g.fillCircle(cx - 150, 36, 10);
        Ui.text(g, "WIEDERHOLUNG", cx + 14, 48, 34, Gfx.ALIGN_CENTER, 0xFFFFFFFF);
        float w = vw - 420;
        g.setColor(0x44FFFFFF);
        g.fillRoundRect(40, Game.VH - 38, 40 + w, Game.VH - 26, 6);
        g.setColor(0xFFFFC107);
        g.fillRoundRect(40, Game.VH - 38, 40 + Math.max(12, w * r.replay.progress()), Game.VH - 26, 6);
        Ui.pill(g, ui, SKIP, vw - 330, Game.VH - 58, vw - 30, Game.VH - 8, "Beenden", 0xFF1E88E5, 0xFFFFFFFF, 24);
    }

    // ------------------------------------------------------------------ award ceremony

    private static final int[] PODIUM_PLACE = {1, 0, 2};
    private static final float[] PODIUM_H = {104, 150, 78};
    private static final int[] PODIUM_COL = {0xFFB0BEC5, 0xFFFFC107, 0xFFD08A52};

    /** The first three on a podium in a spotlight, a trophy for the winner and confetti. */
    private void podiumOverlay(Gfx g, Race r, float vw, float cx) {
        float t = podiumT;
        float a = M.clamp(t * 2.5f, 0f, 1f);
        ui.add(PODIUM, 0, 0, vw, Game.VH);
        g.setColor(M.withAlpha(0xFF05070C, (int) (175 * a)));
        g.fillRect(0, 0, vw, Game.VH);
        // spotlight from above
        float base = 560;
        g.radialGradient(cx, base - 60, 470, M.alpha(0xFFFFF3D6, 0.26f * a), 0x00FFF3D6);
        g.fillOval(cx, base - 60, 520, 330);
        g.radialGradient(cx, base + 6, 330, M.alpha(0xFFFFFFFF, 0.18f * a), 0x00FFFFFF);
        g.fillOval(cx, base + 6, 360, 50);
        Ui.text(g, "SIEGEREHRUNG", cx, 86, 48, Gfx.ALIGN_CENTER, M.alpha(0xFFFFD740, a));
        float bw = 104;
        for (int k = 0; k < 3; k++) {
            int place = PODIUM_PLACE[k];
            if (place >= r.order.length) continue;
            float x = cx + (k - 1) * 228;
            float rise = M.clamp((t - 0.12f * k) / 0.5f, 0f, 1f);
            rise = 1f - (1f - rise) * (1f - rise);
            float h = PODIUM_H[k] * rise;
            int col = PODIUM_COL[k];
            // top and front of the block
            float[] q = PODIUM_POLY;
            q[0] = x - bw;
            q[1] = base - h;
            q[2] = x + bw;
            q[3] = base - h;
            q[4] = x + bw - 12;
            q[5] = base - h - 24;
            q[6] = x - bw + 12;
            q[7] = base - h - 24;
            g.setColor(Proj.lit(col, 1.12f));
            g.fillPoly(q, 4);
            g.linearGradient(0, base - h, Proj.lit(col, 0.92f), 0, base, Proj.lit(col, 0.6f));
            g.fillRect(x - bw, base - h, x + bw, base);
            g.setColor(0x33FFFFFF);
            g.fillRect(x - bw, base - h, x + bw, base - h + 3);
            if (h > 60) Ui.text(g, String.valueOf(place + 1), x, base - h + 66, 56, Gfx.ALIGN_CENTER, 0xFFFFFFFF);
            Car c = r.order[place];
            Ui.plainText(g, c.name, x, base + 36, 22, Gfx.ALIGN_CENTER, c == r.player ? 0xFFFFD740 : 0xFFFFFFFF, true);
            // the car drops onto its block: third first, the winner last
            float t0 = 0.65f + (2 - place) * 0.3f;
            float d = M.clamp((t - t0) / 0.38f, 0f, 1f);
            if (d <= 0) continue;
            float drop = (1f - d) * (1f - d) * 260f;
            float bounce = d >= 1f ? Math.max(0f, M.sin((t - t0 - 0.38f) * 9f)) * 6f * M.exp(-(t - t0 - 0.38f) * 4f) : 0f;
            float cy = base - h - 30 - drop - bounce;
            float ang = place == 0 ? 1.2f + M.sin(t * 0.7f) * 0.5f : (k == 0 ? 0.75f : 2.4f);
            float sc = 1.9f;
            g.save();
            g.translate(x, cy);
            g.scale(sc, sc);
            synchronized (TrackArt.LOCK) {
                G3.shadowRot(g, 2, 3 + drop / sc * 0.1f, ang, c.spec.length * 0.6f, c.spec.width * 0.7f, 0.45f * d);
            }
            g.setAlpha(Math.min(1f, d * 3f));
            Car3D.still(g, c.spec.style, c.spec.length, c.spec.width, c.color, c.design, c.number, ang, 0f, 0f, game.time);
            g.setAlpha(1f);
            g.restore();
        }
        // trophy above the winner
        float tt = t - 1.75f;
        if (tt > 0) {
            float pop = tt < 0.35f ? M.sin(tt / 0.35f * M.PI * 0.5f) * 1.15f : 1f + 0.15f * M.exp(-(tt - 0.35f) * 5f) * M.cos((tt - 0.35f) * 14f);
            Ui.trophy(g, cx, base - PODIUM_H[1] - 245, 1.15f * Math.min(1.15f, pop), game.time);
            confetti(g, vw, tt);
        }
        Car p = r.player;
        if (p != null && p.place > 3) {
            Ui.plainText(g, "Du: Platz " + p.place, cx, base + 84, 24, Gfx.ALIGN_CENTER, 0xFFFFD740, true);
        }
        if (t > 1.2f && ((int) (game.time * 1.6f)) % 2 == 0) {
            Ui.plainText(g, "Tippen zum Weiter", cx, Game.VH - 34, 20, Gfx.ALIGN_CENTER, 0xB0FFFFFF, false);
        }
    }

    private static final float[] PODIUM_POLY = new float[8];
    private static final int[] CONFETTI = {0xFFFF5252, 0xFFFFD740, 0xFF40C4FF, 0xFF69F0AE, 0xFFE040FB, 0xFFFFFFFF};

    private static int indexInCars(Race r, Car c) {
        for (int i = 0; i < r.cars.length; i++) if (r.cars[i] == c) return i;
        return -1;
    }

    private void confetti(Gfx g, float vw, float t) {
        for (int i = 0; i < 90; i++) {
            float hx = Noise.hash(i, 17), hy = Noise.hash(31, i), hs = Noise.hash(i, i + 5);
            float fall = 90f + hs * 120f;
            float y = -30 + (hy * 300f + t * fall) % (Game.VH + 60);
            if (t * fall < -hy * 300f + 0) continue;
            float x = hx * vw + M.sin(t * (1.5f + hs * 2f) + i) * 26f;
            float spin = t * (4f + hs * 6f) + i;
            g.save();
            g.translate(x, y);
            g.rotate(spin * 0.4f);
            g.setColor(CONFETTI[i % CONFETTI.length]);
            float w = 5f * Math.abs(M.cos(spin));
            g.fillRect(-w, -3f, w + 0.5f, 3f);
            g.restore();
        }
    }

    /** Row height of the results table: more than four cars (multiplayer) need closer rows, eight still fit. */
    private static float resultRow(int cars) {
        return cars <= 4 ? 48 : Math.max(32, 48 - (cars - 4) * 4);
    }

    private void resultsOverlay(Gfx g, Race r, float vw, float cx) {
        float a = M.clamp(resultsT * 3f, 0f, 1f);
        g.setColor(M.withAlpha(0xFF000000, (int) (150 * a)));
        g.fillRect(0, 0, vw, Game.VH);
        float slide = (1f - a) * 60f;
        g.save();
        g.translate(0, slide);
        Ui.panel(g, cx - 420, 40, cx + 420, 680, 0xF5263238);
        Car p = r.player;
        boolean tt = trial();
        String title = tt ? "Zeitfahren" : (p.place == 1 ? "SIEG!" : "Platz " + p.place);
        Ui.text(g, title, cx, 108, 52, Gfx.ALIGN_CENTER, p.place == 1 && !tt ? 0xFFFFD740 : 0xFFFFFFFF);
        StringBuilder sub = new StringBuilder(r.track.def.name);
        if (game.curVariant != 0) sub.append("  ·  ").append(Settings.VARIANTS[game.curVariant]);
        sub.append("  ·  ").append(r.laps).append(" Runden");
        if (!tt) sub.append("  ·  ").append(Settings.DIFFICULTY[game.curDifficulty]);
        if (game.curWeather != Settings.SUN) sub.append("  ·  ").append(Settings.WEATHER[game.curWeather]);
        if (cup()) sub.insert(0, "Meisterschaft, Rennen " + cupRaceNo + "/" + cupRaceCount + "  ·  ");
        if (multi()) sub.insert(0, "Mehrspieler  ·  ");
        Ui.plainText(g, sub.toString(), cx, 144, 19, Gfx.ALIGN_CENTER, 0xFFB0BEC5, true);

        float c1 = cx - 370, c2 = cx - 310, c3 = cx + 90, c4 = cx + 250, c5 = cx + 380;
        float hy = 186;
        if (!tt) {
            Ui.plainText(g, "Platz", c1, hy, 17, Gfx.ALIGN_LEFT, 0xFF90A4AE, true);
            Ui.plainText(g, "Fahrer", c2 + 30, hy, 17, Gfx.ALIGN_LEFT, 0xFF90A4AE, true);
            Ui.plainText(g, "Zeit", c3, hy, 17, Gfx.ALIGN_RIGHT, 0xFF90A4AE, true);
            Ui.plainText(g, "Beste Runde", c4, hy, 17, Gfx.ALIGN_RIGHT, 0xFF90A4AE, true);
            if (cup()) Ui.plainText(g, "Punkte", c5, hy, 17, Gfx.ALIGN_RIGHT, 0xFF90A4AE, true);
            int nr = r.order.length;
            float rowH = resultRow(nr);
            float fs = rowH >= 44 ? 22 : rowH >= 36 ? 20 : 19;
            for (int i = 0; i < nr; i++) {
                Car c = r.order[i];
                float y = 230 + i * rowH;
                if (c == p) {
                    g.setColor(0x33FFD740);
                    g.fillRoundRect(c1 - 16, y - rowH * 0.69f, cx + 396, y + rowH * 0.27f, 12);
                }
                int col = c == p ? 0xFFFFD740 : 0xFFFFFFFF;
                Ui.plainText(g, (i + 1) + ".", c1, y, fs + 6, Gfx.ALIGN_LEFT, col, true);
                g.setColor(c.color);
                g.fillCircle(c2 + 10, y - 9 * fs / 22, rowH >= 44 ? 10 : 8);
                String who = c.name + "  (" + c.spec.name + ")";
                // long names (driver plus car model) shrink so they stay clear of the time column
                float ws = fs, room = c3 - 90 - (c2 + 30);
                while (ws > 15 && g.textWidth(who, ws, c == p) > room) ws -= 1;
                Ui.plainText(g, who, c2 + 30, y, ws, Gfx.ALIGN_LEFT, col, c == p);
                String time = c.finished ? M.time(c.finishMs) : c.netGone ? "ausgeschieden" : "fährt noch ...";
                Ui.plainText(g, time, c3, y, fs, Gfx.ALIGN_RIGHT, col, false);
                Ui.plainText(g, c.bestLapMs > 0 ? M.time(c.bestLapMs) : "--", c4, y, fs, Gfx.ALIGN_RIGHT, col, false);
                if (cup()) {
                    int slot = indexOf(r, c);
                    int pts = slot >= 0 && slot < 4 ? game.settings.cupPoints[slot] : 0;
                    int gain = slot >= 0 && slot < 4 ? cupGain[slot] : 0;
                    Ui.plainText(g, pts + (gain > 0 ? " (+" + gain + ")" : ""), c5, y, 22, Gfx.ALIGN_RIGHT, col, c == p);
                }
            }
        } else {
            Ui.plainText(g, "Rundenzeiten", cx, hy, 18, Gfx.ALIGN_CENTER, 0xFF90A4AE, true);
            Ui.text(g, "Beste Runde  " + (p.bestLapMs > 0 ? M.time(p.bestLapMs) : "--"), cx, 240, 34, Gfx.ALIGN_CENTER,
                    0xFFFFD740);
            Ui.plainText(g, "Gesamt  " + M.time(p.finishMs), cx, 284, 22, Gfx.ALIGN_CENTER, 0xFFFFFFFF, false);
            int saved = game.settings.bestLap(game.curTrack, game.curVariant);
            Ui.plainText(g, "Rekord auf dieser Strecke: " + (saved > 0 ? M.time(saved) : "--"), cx, 320, 20,
                    Gfx.ALIGN_CENTER, 0xFFB0BEC5, false);
            Ui.plainText(g, "Der Geist fährt ab jetzt deine beste Runde nach.", cx, 352, 18, Gfx.ALIGN_CENTER, 0xFFB3E5FC,
                    false);
        }

        // records, coins, challenges, championship info
        float iy = tt ? 438 : Math.max(438, 230 + (r.order.length - 1) * resultRow(r.order.length) + 52);
        if (recordText != null) {
            float pulse = 1f + 0.04f * M.sin(game.time * 6f);
            Ui.text(g, recordText, cx, iy, 24 * pulse, Gfx.ALIGN_CENTER, 0xFFFFD740);
        } else if (!tt) {
            int best = game.settings.bestLap(game.curTrack, game.curVariant);
            Ui.plainText(g, "Rundenrekord: " + (best > 0 ? M.time(best) : "--"), cx, iy, 20, Gfx.ALIGN_CENTER, 0xFFB0BEC5, true);
        }
        float cyCoins = iy + 40;
        float ny = cyCoins;
        if (cup()) {
            if (coinsWon > 0) {
                String m = "+" + coinsWon + " Münzen Preisgeld";
                float w = g.textWidth(m, 22, true);
                Ui.coin(g, cx - w / 2 - 22, cyCoins - 8, 13);
                Ui.plainText(g, m, cx - w / 2, cyCoins, 22, Gfx.ALIGN_LEFT, 0xFFFFE082, true);
            } else {
                Ui.plainText(g, "Kein Preisgeld – nur die ersten drei bekommen welches.", cx, cyCoins, 19, Gfx.ALIGN_CENTER,
                        0xFFB0BEC5, true);
            }
            ny += 34;
        }
        for (int i = 0; i < newChallenges.size() && i < 2; i++) {
            int id = newChallenges.get(i);
            Ui.plainText(g, "Erfolg: " + Challenges.TITLE[id] + "  –  neues Design „" + SpecialDesigns.NAME[id] + "“", cx, ny,
                    20, Gfx.ALIGN_CENTER, 0xFF80E27E, true);
            ny += 26;
        }
        if (cup() && !cupAdvanced && p.place > 3) {
            Ui.plainText(g, "Für das nächste Rennen musst du unter die ersten drei.", cx, ny, 19, Gfx.ALIGN_CENTER,
                    0xFFFF8A80, true);
        }

        float by = 590, bh = 66;
        boolean next = cup() && cupAdvanced;
        if (multi()) {
            if (!r.allFinished()) {
                Ui.plainText(g, "Die Liste ändert sich noch, bis alle im Ziel sind.", cx, by - 24, 18, Gfx.ALIGN_CENTER,
                        0xFF90A4AE, false);
            }
            Ui.pill(g, ui, LOBBY, cx - 330, by, cx - 20, by + bh, "Zur Lobby", 0xFF43A047, 0xFFFFFFFF, 28);
            Ui.pill(g, ui, MENU, cx + 20, by, cx + 330, by + bh, "Spiel verlassen", 0xFF1E88E5, 0xFFFFFFFF, 26);
            g.restore();
            return;
        }
        if (next) {
            Ui.pill(g, ui, NEXT, cx - 390, by, cx - 140, by + bh, cupFinished ? "Siegerehrung" : "Weiter", 0xFF43A047, 0xFFFFFFFF, 28);
        } else {
            Ui.pill(g, ui, AGAIN, cx - 390, by, cx - 140, by + bh, "Nochmal", 0xFF43A047, 0xFFFFFFFF, 28);
        }
        Ui.pill(g, ui, REPLAY, cx - 125, by, cx + 125, by + bh, "Wiederholung", 0xFF8E24AA, 0xFFFFFFFF, 26);
        Ui.pill(g, ui, MENU, cx + 140, by, cx + 390, by + bh, game.testDrive ? "Zum Editor" : "Hauptmenü", 0xFF1E88E5,
                0xFFFFFFFF, 28);
        g.restore();
    }

    /** A cup with handles on a plinth. */
    static void trophy(Gfx g, float x, float y, int col) {
        int dark = M.mix(col, 0xFF000000, 0.35f);
        g.setColor(0xFF5D4037);
        g.fillRoundRect(x - 46, y + 56, x + 46, y + 80, 6);
        g.setColor(dark);
        g.fillRect(x - 10, y + 22, x + 10, y + 58);
        g.fillRoundRect(x - 30, y + 46, x + 30, y + 60, 5);
        g.setStrokeWidth(9);
        g.setColor(dark);
        g.strokeCircle(x - 46, y - 18, 18);
        g.strokeCircle(x + 46, y - 18, 18);
        g.linearGradient(x - 50, y - 60, M.mix(col, 0xFFFFFFFF, 0.4f), x + 50, y + 20, dark);
        P[0] = x - 52;
        P[1] = y - 52;
        P[2] = x + 52;
        P[3] = y - 52;
        P[4] = x + 30;
        P[5] = y + 18;
        P[6] = x - 30;
        P[7] = y + 18;
        g.fillPoly(P, 4);
        g.fillOval(x, y + 18, 30, 10);
        g.setColor(0x66FFFFFF);
        g.fillOval(x - 24, y - 30, 7, 18);
    }
}
