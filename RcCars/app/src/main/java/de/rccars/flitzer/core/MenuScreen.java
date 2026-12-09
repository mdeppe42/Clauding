package de.rccars.flitzer.core;

/** Main menu: mode, track (with variant and weather), car and color, then start. */
final class MenuScreen {
    private static final int TRACK_PREV = 1, TRACK_NEXT = 2, CAR_PREV = 3, CAR_NEXT = 4;
    private static final int MODE = 10, VARIANT = 11, WEATHER = 12, DIFF = 13, LAPS = 14, CUP_NEW = 15;
    private static final int START = 20, OPTIONS = 21, GARAGE = 22, CHALLENGES = 23, EDITOR = 24;
    private static final int COLOR = 100;
    private static final float THUMB_W = 400, THUMB_H = 250;
    /** The menu picture is rendered this much sharper so the camera can fly close over the track. */
    private static final float FLIGHT_ZOOM = 2f;

    final Ui ui = new Ui();
    private final Game game;
    private float t;
    /** Time left to confirm "start a new championship". */
    private float confirmT;

    MenuScreen(Game game) {
        this.game = game;
    }

    void update(float dt) {
        t += dt;
        confirmT = Math.max(0, confirmT - dt);
    }

    void render(Gfx g) {
        game.ensureThumbs(Math.round(THUMB_W * FLIGHT_ZOOM * M.clamp(game.scale, 1f, 2f)));
        ui.beginFrame();
        Settings st = game.settings;
        float vw = game.vw, cx = vw / 2f;
        Ui.menuBackground(g, vw, t);

        Ui.text(g, "RC FLITZER", cx, 74, 60, Gfx.ALIGN_CENTER, 0xFFFFD740);
        coins(g, vw);

        boolean cup = st.mode == Settings.MODE_CUP;
        float top = 96, bottom = 512;
        trackCard(g, st, cx - 450, top, cx - 10, bottom, cup);
        carCard(g, st, cx + 10, top, cx + 450, bottom);

        // ---- race setup
        float oy = 526, oh = 48, gap = 10;
        int on = 0xFF37474F, off = 0xFF90A4AE;
        if (cup) {
            float pw = 250;
            float ox = cx - (pw * 3 + gap * 2) / 2;
            Ui.pill(g, ui, MODE, ox, oy, ox + pw, oy + oh, Settings.MODES[st.mode], 0xFF6A1B9A, 0xFFFFFFFF, 19);
            ox += pw + gap;
            boolean running = st.cupRace > 0;
            int d = running ? st.cupDifficulty : st.difficulty;
            Ui.pill(g, ui, DIFF, ox, oy, ox + pw, oy + oh, "Gegner: " + Settings.DIFFICULTY[d], running ? off : on, 0xFFFFFFFF, 19);
            ox += pw + gap;
            String nl = confirmT > 0 ? "Wirklich neu?" : "Neu beginnen";
            Ui.pill(g, ui, CUP_NEW, ox, oy, ox + pw, oy + oh, nl, st.cupRace > 0 ? (confirmT > 0 ? 0xFFC62828 : on) : off,
                    0xFFFFFFFF, 19);
        } else {
            boolean trial = st.mode == Settings.MODE_TRIAL;
            float pw = 172;
            float ox = cx - (pw * 5 + gap * 4) / 2;
            Ui.pill(g, ui, MODE, ox, oy, ox + pw, oy + oh, Settings.MODES[st.mode], trial ? 0xFF00838F : on, 0xFFFFFFFF, 19);
            ox += pw + gap;
            Ui.pill(g, ui, VARIANT, ox, oy, ox + pw, oy + oh, Settings.VARIANTS[st.variant], on, 0xFFFFFFFF, 19);
            ox += pw + gap;
            Ui.pill(g, ui, WEATHER, ox, oy, ox + pw, oy + oh, Settings.WEATHER[st.weather], on, 0xFFFFFFFF, 19);
            ox += pw + gap;
            Ui.pill(g, ui, DIFF, ox, oy, ox + pw, oy + oh, trial ? "Ohne Gegner" : "Gegner: " + Settings.DIFFICULTY[st.difficulty],
                    trial ? off : on, 0xFFFFFFFF, 19);
            ox += pw + gap;
            Ui.pill(g, ui, LAPS, ox, oy, ox + pw, oy + oh, "Runden: " + st.laps(), on, 0xFFFFFFFF, 19);
        }

        // ---- bottom row
        float by = 611, bh = 56, sw = 150, sg = 14;
        float pulse = 1f + 0.025f * M.sin(t * 4f);
        float bw = 140 * pulse;
        Ui.pill(g, ui, START, cx - bw, 596, cx + bw, 672, "START", 0xFF43A047, 0xFFFFFFFF, 38);
        float lx = cx - 150 - sg;
        Ui.pill(g, ui, GARAGE, lx - sw, by, lx, by + bh, "Garage", 0xFFEF6C00, 0xFFFFFFFF, 21);
        Ui.pill(g, ui, OPTIONS, lx - sw * 2 - sg, by, lx - sw - sg, by + bh, "Optionen", 0xFF455A64, 0xFFFFFFFF, 21);
        float rx = cx + 150 + sg;
        int done = Challenges.doneCount(st);
        Ui.pill(g, ui, CHALLENGES, rx, by, rx + sw, by + bh, "Erfolge " + done + "/" + Challenges.COUNT, 0xFF1565C0,
                0xFFFFFFFF, 19);
        Ui.pill(g, ui, EDITOR, rx + sw + sg, by, rx + sw * 2 + sg, by + bh, "Editor", 0xFF00897B, 0xFFFFFFFF, 21);
        Ui.plainText(g, hint(st), cx, 702, 16, Gfx.ALIGN_CENTER, 0xFF90A4AE, false);
    }

    private String hint(Settings st) {
        if (st.mode == Settings.MODE_TRIAL) return "Zeitfahren: allein gegen die Uhr und gegen deinen Geist (deine beste Runde)";
        if (st.mode == Settings.MODE_CUP)
            return "Meisterschaft: 6 Rennen nacheinander – mindestens Platz 3 schaltet das nächste frei";
        return "Rennen gegen drei Gegner – Extras aus den Kisten mit dem Knopf links auslösen";
    }

    private void coins(Gfx g, float vw) {
        GarageScreen.coins(g, vw, game.settings.coins);
    }

    // ------------------------------------------------------------------ cards

    /**
     * Camera flight over the track picture: it alternates between the whole track and a close view
     * that follows the course around the lap, with a marker for the car.
     */
    private void flight(Gfx g, GImage th, int ti, float tx, float ty, float tw, float thh) {
        float iw = th.width(), ih = th.height();
        Track tr = game.hasTrack(ti) ? game.track(ti, 0) : null;
        float period = 22f;
        float ph = (t % period) / period;
        float z = 1f + (FLIGHT_ZOOM - 0.25f - 1f) * (0.5f - 0.5f * M.cos(ph * M.TAU));
        float sw = iw / z, sh = ih / z;
        float cx = iw / 2, cy = ih / 2, mx = -1, my = -1;
        if (tr != null) {
            // the overview's view rectangle (see TrackTiles.overview)
            float q = iw / (tr.worldW + 60);
            int k = (int) (((t * 0.045f) % 1f) * tr.n) % tr.n;
            float wx = tr.px[k], wy = tr.py[k];
            mx = (wx + 30) * q;
            my = (wy * Proj.K + 150) * q;
            float w = (z - 1f) / (FLIGHT_ZOOM - 1.25f);
            cx = M.lerp(cx, mx, M.clamp(w, 0f, 1f));
            cy = M.lerp(cy, my, M.clamp(w, 0f, 1f));
        }
        float sx = M.clamp(cx - sw / 2, 0, iw - sw), sy = M.clamp(cy - sh / 2, 0, ih - sh);
        g.image(th, sx, sy, sw, sh, tx, ty, tw, thh);
        if (mx >= 0) {
            float px = tx + (mx - sx) / sw * tw, py = ty + (my - sy) / sh * thh;
            if (px > tx && px < tx + tw && py > ty && py < ty + thh) {
                int col = CarSpec.COLORS[game.settings.color];
                float pulse = 1f + 0.2f * M.sin(t * 6f);
                g.setColor(0x66000000);
                g.fillCircle(px + 1.5f, py + 2f, 7f * pulse);
                g.setColor(0xFFFFFFFF);
                g.fillCircle(px, py, 7f * pulse);
                g.setColor(col);
                g.fillCircle(px, py, 5f * pulse);
            }
        }
    }

    private void trackCard(Gfx g, Settings st, float l, float top, float r, float bottom, boolean cup) {
        float ccx = (l + r) / 2;
        Ui.panel(g, l, top, r, bottom, 0xE6F5F7FA);
        int ti = cup ? Math.max(0, st.cupRace) : st.track;
        if (!game.hasTrack(ti)) ti = 0;
        TrackDef td = game.defs[ti];
        int variant = cup ? 0 : st.variant;
        int weather = cup ? Game.CUP_WEATHER[ti % Game.CUP_WEATHER.length] : st.weather;
        String head;
        if (cup) head = "RENNEN " + (ti + 1) + " VON " + TrackDefs.count();
        else if (game.isCustom(ti)) head = "EIGENE STRECKE " + (ti - TrackDefs.count() + 1);
        else head = "STRECKE " + (ti + 1) + "/" + TrackDefs.count();
        Ui.plainText(g, head, ccx + 8, top + 32, 21, Gfx.ALIGN_RIGHT, cup ? 0xFF6A1B9A : 0xFF546E7A, true);
        int lc = TrackDef.levelColor(td.level);
        for (int k = 0; k < 6; k++) {
            float bx = ccx + 22 + k * 11, bh = 6 + k * 2.4f;
            g.setColor(k < td.level ? lc : 0x33546E7A);
            g.fillRoundRect(bx, top + 30 - bh, bx + 7, top + 30, 2);
        }
        Ui.plainText(g, TrackDef.levelName(td.level), ccx + 92, top + 32, 19, Gfx.ALIGN_LEFT, lc, true);

        // picture: mirrored for the mirrored variants, tinted for the weather
        GImage th = game.thumb(ti);
        float aspect = th != null ? th.height() / (float) th.width() : 0.65f;
        float tw = Math.min(THUMB_W, THUMB_H / aspect), thh = tw * aspect;
        float tx = ccx - tw / 2, ty = top + 46 + (THUMB_H - thh) / 2;
        g.setColor(0x33000000);
        g.fillRoundRect(tx - 4, ty - 4, tx + tw + 4, ty + thh + 4, 10);
        if (th != null) {
            g.save();
            if ((variant & Variants.MIRROR) != 0) {
                g.translate(tx * 2 + tw, 0);
                g.scale(-1, 1);
            }
            flight(g, th, ti, tx, ty, tw, thh);
            g.restore();
            if (weather == Settings.RAIN) {
                g.setColor(0x553C5A78);
                g.fillRect(tx, ty, tx + tw, ty + thh);
                g.setColor(0x66FFFFFF);
                for (int i = 0; i < 26; i++) {
                    float rx = tx + ((i * 73 + t * 90) % tw), ry = ty + ((i * 41 + t * 260) % (thh - 14));
                    g.fillRect(rx, ry, rx + 1.5f, ry + 12);
                }
            } else if (weather == Settings.EVENING) {
                g.setColor(0x50FF7043);
                g.fillRect(tx, ty, tx + tw, ty + thh);
                g.setColor(0x40301040);
                g.fillRect(tx, ty + thh * 0.5f, tx + tw, ty + thh);
            }
            if (variant != 0 || weather != Settings.SUN) {
                String b = variant != 0 ? Settings.VARIANTS[variant] : "";
                if (weather != Settings.SUN) b += (b.length() > 0 ? " · " : "") + Settings.WEATHER[weather];
                float bw = b.length() * 9.6f + 24;
                g.setColor(0xCC263238);
                g.fillRoundRect(tx + 8, ty + 8, tx + 8 + bw, ty + 36, 14);
                Ui.plainText(g, b, tx + 8 + bw / 2, ty + 28, 17, Gfx.ALIGN_CENTER, 0xFFFFFFFF, true);
            }
        } else {
            g.setColor(0xFF37474F);
            g.fillRect(tx, ty, tx + tw, ty + thh);
            float a = 0.4f + 0.3f * M.sin(t * 5f);
            Ui.plainText(g, "Bild wird gemalt ...", ccx, ty + thh / 2 + 7, 20, Gfx.ALIGN_CENTER, M.alpha(0xFFFFFFFF, a), false);
        }
        if (!cup) {
            Ui.arrowButton(g, ui, TRACK_PREV, l + 30, top + 46 + THUMB_H / 2, 30, false);
            Ui.arrowButton(g, ui, TRACK_NEXT, r - 30, top + 46 + THUMB_H / 2, 30, true);
        }
        Ui.plainText(g, td.name, ccx, top + 334, 30, Gfx.ALIGN_CENTER, 0xFF263238, true);
        if (cup) {
            cupProgress(g, st, ccx, top + 368);
            int me = st.cupPoints[3];
            int rank = 1;
            for (int i = 0; i < 3; i++) if (st.cupPoints[i] > me) rank++;
            String s = st.cupRace < 0 ? "Neue Meisterschaft – Gegner: " + Settings.DIFFICULTY[st.difficulty]
                    : "Du: " + me + " Punkte  ·  Platz " + rank + " in der Wertung";
            int best = st.stat("cup_best_" + (st.cupRace < 0 ? st.difficulty : st.cupDifficulty));
            if (st.cupRace < 0 && best > 0) s += "  ·  Bestes: Platz " + best;
            Ui.plainText(g, s, ccx, top + 398, 18, Gfx.ALIGN_CENTER, 0xFF6A1B9A, true);
        } else {
            String sub = game.isCustom(ti) ? "Selbst gebaut im Streckeneditor" : td.subtitle;
            Ui.plainText(g, sub, ccx, top + 360, 18, Gfx.ALIGN_CENTER, 0xFF607D8B, false);
            int best = st.bestLap(ti, variant);
            String rec = "Rundenrekord: " + (best > 0 ? M.time(best) : "--");
            if (st.mode == Settings.MODE_TRIAL) rec += st.ghost(ti, variant) != null ? "   ·   Geist bereit" : "   ·   noch kein Geist";
            else rec += "    Siege: " + st.wins(ti);
            Ui.plainText(g, rec, ccx, top + 390, 18, Gfx.ALIGN_CENTER, 0xFF1565C0, true);
        }
    }

    /** Six dots: races done, the current one and the ones still locked. */
    private void cupProgress(Gfx g, Settings st, float cx, float y) {
        int n = TrackDefs.count();
        int cur = Math.max(0, st.cupRace);
        float sx = cx - (n - 1) * 17f;
        for (int i = 0; i < n; i++) {
            float x = sx + i * 34;
            if (i < cur) {
                g.setColor(0xFF43A047);
                g.fillCircle(x, y - 6, 10);
                g.setColor(0xFFFFFFFF);
                g.setStrokeWidth(2.4f);
                g.line(x - 4.5f, y - 6, x - 1, y - 2.5f);
                g.line(x - 1, y - 2.5f, x + 5, y - 10);
            } else if (i == cur) {
                float p = 1f + 0.12f * M.sin(t * 5f);
                g.setColor(0xFF6A1B9A);
                g.fillCircle(x, y - 6, 11 * p);
                Ui.plainText(g, String.valueOf(i + 1), x, y - 0.5f, 15, Gfx.ALIGN_CENTER, 0xFFFFFFFF, true);
            } else {
                g.setColor(0x33546E7A);
                g.fillCircle(x, y - 6, 10);
                // small padlock
                g.setColor(0xFF78909C);
                g.setStrokeWidth(1.6f);
                g.strokeCircle(x, y - 8, 3);
                g.fillRoundRect(x - 4.5f, y - 7, x + 4.5f, y - 1, 1.5f);
            }
        }
    }

    private void carCard(Gfx g, Settings st, float l, float top, float r, float bottom) {
        float ccx = (l + r) / 2;
        Ui.panel(g, l, top, r, bottom, 0xE6F5F7FA);
        Ui.plainText(g, "AUTO", ccx, top + 32, 21, Gfx.ALIGN_CENTER, 0xFF546E7A, true);
        CarSpec cs = st.tunedCar(st.car);
        int color = CarSpec.COLORS[st.color];
        float carY = top + 130;
        float ang = t * 0.6f;
        Ui.turntable(g, ccx, carY + 14, 112, ang, t);
        CarSprites sp = CarSprites.get(game.platform, cs.style, cs.length, cs.width, color, game.designs[st.car], 0, 96,
                2.8f * game.scale, 2, false, false);
        g.save();
        g.translate(ccx, carY + 10);
        g.scale(2.8f, 2.8f);
        synchronized (TrackTiles.LOCK) {
            G3.shadowRot(g, 3, 4, ang, cs.length * 0.62f, cs.width * 0.75f, 0.42f);
        }
        sp.drawStill(g, ang, 0.35f * M.sin(t * 1.7f), t * 6f, t, false);
        g.restore();
        Ui.arrowButton(g, ui, CAR_PREV, l + 40, carY, 30, false);
        Ui.arrowButton(g, ui, CAR_NEXT, r - 40, carY, 30, true);
        Ui.plainText(g, cs.name, ccx, top + 234, 30, Gfx.ALIGN_CENTER, 0xFF263238, true);
        Ui.plainText(g, cs.description, ccx, top + 258, 18, Gfx.ALIGN_CENTER, 0xFF607D8B, false);
        statBar(g, "Tempo", cs.statSpeed(), ccx, top + 284);
        statBar(g, "Beschl.", cs.statAccel(), ccx, top + 306);
        statBar(g, "Grip", cs.statGrip(), ccx, top + 328);
        // tuning levels
        int[] lv = {cs.tires, cs.motor, cs.battery};
        float x = ccx - 190;
        for (int k = 0; k < 3; k++) {
            Ui.plainText(g, Settings.UP_NAMES[k], x, top + 360, 16, Gfx.ALIGN_LEFT, 0xFF455A64, true);
            float dx = x + 76;
            for (int j = 0; j < Settings.UP_MAX; j++) {
                g.setColor(j < lv[k] ? 0xFFEF6C00 : 0x33546E7A);
                g.fillCircle(dx + j * 13, top + 354, 5);
            }
            x += 136;
        }
        int nc = CarSpec.COLORS.length;
        float sx = ccx - (nc - 1) * 22f;
        for (int i = 0; i < nc; i++) {
            float cxi = sx + i * 44f, y = top + 390;
            ui.add(COLOR + i, cxi - 18, y - 18, cxi + 18, y + 18);
            if (i == st.color) {
                g.setColor(0xFF263238);
                g.fillCircle(cxi, y, 18);
                g.setColor(0xFFFFFFFF);
                g.fillCircle(cxi, y, 15.5f);
            }
            g.setColor(CarSpec.COLORS[i]);
            g.fillCircle(cxi, y, 13);
        }
    }

    private void statBar(Gfx g, String label, float v, float ccx, float y) {
        v = M.clamp(v, 0.08f, 1f);
        Ui.plainText(g, label, ccx - 120, y + 5, 16, Gfx.ALIGN_RIGHT, 0xFF455A64, true);
        float l = ccx - 105, r = ccx + 175;
        g.setColor(0x22000000);
        g.fillRoundRect(l, y - 6, r, y + 6, 6);
        g.setColor(M.mix(0xFFFFA000, 0xFF43A047, v));
        g.fillRoundRect(l, y - 6, l + (r - l) * v, y + 6, 6);
    }

    // ------------------------------------------------------------------ input

    void click(int id) {
        Settings st = game.settings;
        boolean cup = st.mode == Settings.MODE_CUP;
        switch (id) {
            case TRACK_PREV:
                if (!cup) st.track = game.stepTrack(st.track, -1);
                break;
            case TRACK_NEXT:
                if (!cup) st.track = game.stepTrack(st.track, 1);
                break;
            case CAR_PREV:
                st.car = (st.car + CarSpec.ALL.length - 1) % CarSpec.ALL.length;
                break;
            case CAR_NEXT:
                st.car = (st.car + 1) % CarSpec.ALL.length;
                break;
            case MODE:
                st.mode = (st.mode + 1) % Settings.MODES.length;
                confirmT = 0;
                break;
            case VARIANT:
                st.variant = (st.variant + 1) % Settings.VARIANTS.length;
                break;
            case WEATHER:
                st.weather = (st.weather + 1) % Settings.WEATHER.length;
                break;
            case DIFF:
                if (st.mode == Settings.MODE_TRIAL || (cup && st.cupRace > 0)) {
                    game.sfx(Sfx.BUMP, 0.5f);
                    return;
                }
                st.difficulty = (st.difficulty + 1) % 3;
                if (cup) st.cupDifficulty = st.difficulty;
                break;
            case LAPS:
                st.lapOption = (st.lapOption + 1) % Settings.LAP_OPTIONS.length;
                break;
            case CUP_NEW:
                if (st.cupRace <= 0) {
                    game.sfx(Sfx.BUMP, 0.5f);
                    return;
                }
                if (confirmT <= 0) {
                    confirmT = 3f;
                } else {
                    confirmT = 0;
                    st.cupRace = -1;
                    java.util.Arrays.fill(st.cupPoints, 0);
                    st.saveCup();
                }
                break;
            case START:
                game.startRace();
                return;
            case OPTIONS:
                game.show(Game.OPTIONS);
                break;
            case GARAGE:
                game.garage.open();
                game.show(Game.GARAGE);
                break;
            case CHALLENGES:
                game.challenges.open();
                game.show(Game.CHALLENGES);
                break;
            case EDITOR:
                game.editor.open();
                game.show(Game.EDITOR);
                break;
            default:
                if (id >= COLOR && id < COLOR + CarSpec.COLORS.length) st.color = id - COLOR;
                break;
        }
        st.save();
        game.sfx(Sfx.CLICK, 0.8f);
    }

    void key(int code) {
        switch (code) {
            case Game.KEY_LEFT:
                click(TRACK_PREV);
                break;
            case Game.KEY_RIGHT:
                click(TRACK_NEXT);
                break;
            case Game.KEY_UP:
                click(CAR_PREV);
                break;
            case Game.KEY_DOWN:
                click(CAR_NEXT);
                break;
            case Game.KEY_ENTER:
                click(START);
                break;
            default:
                break;
        }
    }
}
