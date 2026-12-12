package de.rccars.flitzer.core;

/**
 * The menu in steps, one screen each: first the mode (championship, single race, time trial), then
 * the car (with tuning and design), then the track with its options, or for the championship the
 * overview with the next race and the standings; then start.
 */
final class MenuScreen {
    static final int STEP_MODE = 0, STEP_CAR = 1, STEP_TRACK = 2;

    private static final int TRACK_PREV = 1, TRACK_NEXT = 2, CAR_PREV = 3, CAR_NEXT = 4;
    private static final int VARIANT = 11, WEATHER = 12, DIFF = 13, LAPS = 14, CUP_NEW = 15, CUP_TYPE = 16;
    private static final int START = 20, OPTIONS = 21, TUNING = 22, CHALLENGES = 23, EDITOR = 24, DESIGN = 25, NEXT = 26,
            BACK = 27;
    private static final int MODE_CARD = 30;
    private static final int COLOR = 100;
    /** The modes in the order of the cards on the first screen. */
    private static final int[] CARD_MODES = {Settings.MODE_CUP, Settings.MODE_RACE, Settings.MODE_TRIAL, Settings.MODE_MULTI};
    private static final String[] CARD_TITLE = {"Meisterschaft", "Einzelrennen", "Zeitfahren", "Mehrspieler"};
    private static final int[] CARD_COLOR = {0xFF6A1B9A, 0xFF1565C0, 0xFF00838F, 0xFFD84315};
    private static final float THUMB_W = 480, THUMB_H = 300;
    /** The menu picture is rendered this much sharper so the camera can fly close over the track. */
    static final float FLIGHT_ZOOM = 2f;
    /** Panels of the car and track steps. */
    private static final float TOP = 118, BOTTOM = 578;

    final Ui ui = new Ui();
    private final Game game;
    private float t;
    /** Time left to confirm "start a new championship". */
    private float confirmT;
    /** Current step (STEP_*). */
    int step;

    MenuScreen(Game game) {
        this.game = game;
    }

    void update(float dt) {
        t += dt;
        confirmT = Math.max(0, confirmT - dt);
    }

    void render(Gfx g) {
        game.ensureThumbs(Math.round(400 * FLIGHT_ZOOM * M.clamp(game.scale, 1f, 2f)));
        ui.beginFrame();
        Settings st = game.settings;
        float vw = game.vw, cx = vw / 2f;
        boolean cupView = st.mode == Settings.MODE_CUP && step == STEP_TRACK;
        game.backdrop.draw(g, vw, cupView ? Backdrop.STADIUM : Backdrop.TRACK,
                cupView ? 0f : (step == STEP_MODE ? 0f : (step == STEP_CAR ? 0.55f : 1.1f)), null);
        GarageScreen.coins(g, vw, st.coins);
        if (step == STEP_MODE) {
            modePage(g, st, cx);
            return;
        }
        Ui.backButton(g, ui, BACK);
        boolean cup = st.mode == Settings.MODE_CUP;
        String title = step == STEP_CAR ? "DEIN AUTO" : (cup ? "MEISTERSCHAFT" : "STRECKE");
        Ui.text(g, title, cx, 64, 40, Gfx.ALIGN_CENTER, 0xFFFFD740);
        crumbs(g, st, cx, 96);
        if (step == STEP_CAR) carPage(g, st, cx);
        else if (cup) cupPage(g, st, cx);
        else trackPage(g, st, cx);
    }

    /** Where the player is: mode, car, track (or championship). */
    private void crumbs(Gfx g, Settings st, float cx, float y) {
        String[] parts = {CARD_TITLE[cardOf(st.mode)], CarSpec.ALL[game.raceCar(st.mode)].name,
                st.mode == Settings.MODE_CUP ? "Rennen " + (Math.max(0, st.cupRace) + 1)
                        : st.mode == Settings.MODE_MULTI ? "Mitspieler" : "Strecke"};
        float w = 210, gap = 26;
        float x = cx - (w * 3 + gap * 2) / 2;
        for (int i = 0; i < 3; i++) {
            boolean cur = i == step, done = i < step;
            g.setColor(cur ? 0xFFFFD740 : (done ? 0x66FFFFFF : 0x33FFFFFF));
            g.fillRoundRect(x, y - 13, x + w, y + 13, 13);
            int tc = cur ? 0xFF263238 : (done ? 0xFF263238 : 0xCCFFFFFF);
            Ui.plainText(g, (i + 1) + "  " + parts[i], x + w / 2, y + 6, 15, Gfx.ALIGN_CENTER, tc, true);
            if (i < 2) {
                g.setColor(0x99FFFFFF);
                float ax = x + w + gap / 2;
                g.setStrokeWidth(2.4f);
                g.line(ax - 4, y - 6, ax + 3, y);
                g.line(ax + 3, y, ax - 4, y + 6);
            }
            x += w + gap;
        }
    }

    private static int cardOf(int mode) {
        for (int i = 0; i < CARD_MODES.length; i++) if (CARD_MODES[i] == mode) return i;
        return 1;
    }

    // ------------------------------------------------------------------ step 1: mode

    private void modePage(Gfx g, Settings st, float cx) {
        Ui.text(g, "RC FLITZER", cx, 70, 60, Gfx.ALIGN_CENTER, 0xFFFFD740);
        Ui.plainText(g, "Was willst du fahren?", cx, 106, 20, Gfx.ALIGN_CENTER, 0xFFE3F2FD, true);
        // four cards of 290 wide side by side; on narrow screens they shrink as a whole
        int n = CARD_MODES.length;
        float w = 290, gap = 20, top = 128, bottom = 570;
        float k = Math.min(1f, (game.vw - 40) / (w * n + gap * (n - 1)));
        float x = cx - (w * n + gap * (n - 1)) * k / 2;
        float y0 = top + (bottom - top) * (1f - k) / 2;
        for (int i = 0; i < n; i++) {
            ui.add(MODE_CARD + i, x, y0, x + w * k, y0 + (bottom - top) * k);
            g.save();
            g.translate(x, y0);
            g.scale(k, k);
            modeCard(g, st, i, 0, 0, w, bottom - top);
            g.restore();
            x += (w + gap) * k;
        }
        float by = 598, bh = 56, pw = 210, pg = 20;
        float px = cx - (pw * 3 + pg * 2) / 2;
        Ui.pill(g, ui, OPTIONS, px, by, px + pw, by + bh, "Optionen", 0xFF455A64, 0xFFFFFFFF, 21);
        px += pw + pg;
        int done = Challenges.doneCount(st);
        Ui.pill(g, ui, CHALLENGES, px, by, px + pw, by + bh, "Erfolge " + done + "/" + Challenges.COUNT, 0xFF1565C0, 0xFFFFFFFF,
                20);
        px += pw + pg;
        Ui.pill(g, ui, EDITOR, px, by, px + pw, by + bh, "Streckeneditor", 0xFF00897B, 0xFFFFFFFF, 20);
        Ui.plainText(g, "Preisgeld fürs Tuning gibt es in der Meisterschaft, Erfolge schalten Sonderdesigns frei.", cx, 700,
                16, Gfx.ALIGN_CENTER, 0xFF90A4AE, false);
    }

    private void modeCard(Gfx g, Settings st, int i, float l, float top, float r, float bottom) {
        int mode = CARD_MODES[i];
        int col = CARD_COLOR[i];
        boolean down = ui.pressed() == MODE_CARD + i;
        boolean sel = st.mode == mode;
        float o = down ? 4 : 0;
        float ccx = (l + r) / 2;
        g.setColor(0x40000000);
        g.fillRoundRect(l + 4, top + 7, r + 4, bottom + 7, 24);
        if (sel) {
            g.setColor(0xFFFFD740);
            g.fillRoundRect(l - 5, top - 5 + o, r + 5, bottom + 5 + o, 28);
        }
        g.setColor(0xF5F5F7FA);
        g.fillRoundRect(l, top + o, r, bottom + o, 24);
        float hb = top + 186 + o;
        g.linearGradient(0, top, M.mix(col, 0xFFFFFFFF, 0.3f), 0, hb, col);
        g.fillRoundRect(l, top + o, r, hb, 24);
        g.linearGradient(0, top, M.mix(col, 0xFFFFFFFF, 0.3f), 0, hb, col);
        g.fillRect(l, hb - 30, r, hb);
        float iy = top + 96 + o;
        if (mode == Settings.MODE_CUP) Ui.trophy(g, ccx, iy - 46, 0.78f, t);
        else if (mode == Settings.MODE_RACE) flag(g, ccx, iy);
        else if (mode == Settings.MODE_MULTI) waves(g, ccx, iy);
        else stopwatch(g, ccx, iy);
        Ui.plainText(g, CARD_TITLE[i], ccx, top + 232 + o, 29, Gfx.ALIGN_CENTER, 0xFF263238, true);
        String[] lines;
        if (mode == Settings.MODE_CUP) lines = new String[]{"Vier Meisterschaften zur Wahl.", "Platz 1–3 bringt Preisgeld", "fürs Tuning."};
        else if (mode == Settings.MODE_RACE) lines = new String[]{"Ein Rennen gegen drei Gegner.", "Strecke, Variante und Wetter", "frei wählbar."};
        else if (mode == Settings.MODE_MULTI) lines = new String[]{"Bis zu vier Handys", "im WLAN, ohne Router", "oder über einen Server."};
        else lines = new String[]{"Allein gegen die Uhr", "und gegen deinen Geist,", "der deine beste Runde fährt."};
        for (int k = 0; k < lines.length; k++) {
            Ui.plainText(g, lines[k], ccx, top + 266 + k * 24 + o, 17, Gfx.ALIGN_CENTER, 0xFF607D8B, false);
        }
        // status
        String s1, s2;
        if (mode == Settings.MODE_CUP) {
            if (st.cupRace > 0) {
                int me = st.cupPoints[3], rank = 1;
                for (int k = 0; k < 3; k++) if (st.cupPoints[k] > me) rank++;
                s1 = "Läuft: Rennen " + (st.cupRace + 1) + " von " + st.cupTracks.length;
                s2 = me + " P. · Platz " + rank + " · " + CarSpec.ALL[game.raceCar(mode)].name;
            } else {
                s1 = "Neue Meisterschaft";
                int best = st.stat("cup_best_" + st.difficulty);
                s2 = best > 0 ? "Bestes Ergebnis: Platz " + best : "Noch nicht gefahren";
            }
        } else if (mode == Settings.MODE_MULTI) {
            NetPlay np = game.net;
            if (np.inRoom) {
                s1 = "Im Spiel von " + np.hostName();
                s2 = np.peers.size() + " Spieler";
            } else {
                s1 = "Als " + np.playerName();
                s2 = "Tuning erlaubt der Gastgeber";
            }
        } else if (mode == Settings.MODE_RACE) {
            int won = 0;
            for (int k = 0; k < TrackDefs.count(); k++) if (st.wins(k) > 0) won++;
            s1 = "Gewonnen auf " + won + " von " + TrackDefs.count();
            s2 = "Strecken";
        } else {
            int ghosts = 0;
            for (int k = 0; k < TrackDefs.count(); k++) if (st.ghost(k, 0) != null) ghosts++;
            s1 = "Geister auf " + ghosts + " von " + TrackDefs.count();
            s2 = "Strecken";
        }
        g.setColor(M.alpha(col, 0.12f));
        g.fillRoundRect(l + 18, top + 350 + o, r - 18, top + 412 + o, 14);
        Ui.plainText(g, s1, ccx, top + 376 + o, 17, Gfx.ALIGN_CENTER, col, true);
        Ui.plainText(g, s2, ccx, top + 400 + o, 16, Gfx.ALIGN_CENTER, M.darker(col, 0.1f), false);
    }

    /** A waving checkered flag on a pole. */
    private void flag(Gfx g, float x, float y) {
        g.setColor(0xFFECEFF1);
        g.fillRoundRect(x - 52, y - 58, x - 46, y + 64, 3);
        int cols = 6, rows = 4;
        float cw = 17, ch = 15, fx = x - 46, fy = y - 56;
        float[] q = new float[8];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                float x0 = fx + c * cw, x1 = x0 + cw;
                float w0 = 7 * M.sin(t * 4f - c * 0.8f) * (c / (float) cols), w1 = 7 * M.sin(t * 4f - (c + 1) * 0.8f) * ((c + 1) / (float) cols);
                q[0] = x0;
                q[1] = fy + r * ch + w0;
                q[2] = x1;
                q[3] = fy + r * ch + w1;
                q[4] = x1;
                q[5] = fy + (r + 1) * ch + w1;
                q[6] = x0;
                q[7] = fy + (r + 1) * ch + w0;
                g.setColor(((r + c) & 1) == 0 ? 0xFFFFFFFF : 0xFF212121);
                g.fillPoly(q, 4);
            }
        }
    }

    private final float[] wavePts = new float[2 * 24];

    /** Two cars sending each other radio waves. */
    private void waves(Gfx g, float x, float y) {
        for (int side = -1; side <= 1; side += 2) {
            float cx = x + side * 66, cy = y + 30;
            g.setColor(0x33000000);
            g.fillOval(cx, cy + 22, 34, 8);
            g.setColor(side < 0 ? 0xFFFFD740 : 0xFF40C4FF);
            g.fillRoundRect(cx - 32, cy - 6, cx + 32, cy + 16, 8);
            g.fillRoundRect(cx - 18, cy - 20, cx + 14, cy - 2, 7);
            g.setColor(0xCC263238);
            g.fillRoundRect(cx - 13, cy - 16, cx + 9, cy - 5, 4);
            g.setColor(0xFF263238);
            g.fillCircle(cx - 19, cy + 17, 8);
            g.fillCircle(cx + 19, cy + 17, 8);
            g.setColor(0xFF90A4AE);
            g.fillCircle(cx - 19, cy + 17, 3);
            g.fillCircle(cx + 19, cy + 17, 3);
            // the antenna, and the waves going out from it
            float ax = cx + side * 20, ay = cy - 8;
            g.setColor(0xFF37474F);
            g.setStrokeWidth(2.4f);
            g.line(ax, ay, ax - side * 6, ay - 40);
            float ox = ax - side * 6, oy = ay - 40;
            g.setColor(0xFFFFFFFF);
            g.fillCircle(ox, oy, 4);
            for (int k = 0; k < 3; k++) {
                float ph = (t * 1.4f + k / 3f) % 1f;
                float rad = 10 + ph * 34;
                float from = side < 0 ? -0.8f : M.PI - 0.8f;
                int n = 12;
                for (int q = 0; q < n; q++) {
                    float a = from + 1.6f * q / (n - 1);
                    wavePts[q * 2] = ox + M.cos(a) * rad;
                    wavePts[q * 2 + 1] = oy + M.sin(a) * rad;
                }
                g.setColor(M.alpha(0xFFFFFFFF, (1f - ph) * 0.95f));
                g.setStrokeWidth(3.2f);
                g.strokePoly(wavePts, n, false);
            }
        }
    }

    /** A stopwatch whose hand goes round. */
    private void stopwatch(Gfx g, float x, float y) {
        g.setColor(0xFFCFD8DC);
        g.fillRoundRect(x - 9, y - 66, x + 9, y - 50, 4);
        g.fillRoundRect(x - 16, y - 72, x + 16, y - 62, 4);
        g.setColor(0xFF37474F);
        g.fillCircle(x, y, 52);
        g.setColor(0xFFFFFFFF);
        g.fillCircle(x, y, 44);
        g.setColor(0xFF546E7A);
        g.setStrokeWidth(3f);
        for (int k = 0; k < 12; k++) {
            float a = k * M.TAU / 12;
            g.line(x + M.cos(a) * 36, y + M.sin(a) * 36, x + M.cos(a) * 41, y + M.sin(a) * 41);
        }
        float a = t * 1.6f - M.PI / 2;
        g.setColor(0xFFE53935);
        g.setStrokeWidth(4f);
        g.line(x, y, x + M.cos(a) * 34, y + M.sin(a) * 34);
        g.setColor(0xFF263238);
        g.fillCircle(x, y, 5);
    }

    // ------------------------------------------------------------------ step 2: car

    private void carPage(Gfx g, Settings st, float cx) {
        float l = cx - 470, r = cx + 470;
        Ui.panel(g, l, TOP, r, BOTTOM, 0xE6F5F7FA);
        CarSpec base = CarSpec.ALL[st.car];
        boolean multi = st.mode == Settings.MODE_MULTI;
        CarSpec cs = multi ? game.multiTuned(st.car) : st.tunedCar(st.car);
        int color = CarSpec.COLORS[st.color];
        float tcx = cx - 220, carY = 330;
        float ang = t * 0.6f;
        Ui.turntable(g, tcx, carY + 34, 165, ang, t);
        g.save();
        g.translate(tcx, carY + 28);
        g.scale(3.2f, 3.2f);
        synchronized (TrackArt.LOCK) {
            G3.shadowRot(g, 3, 4, ang, cs.length * 0.62f, cs.width * 0.75f, 0.42f);
        }
        Car3D.still(g, cs.style, cs.length, cs.width, color, game.designs[st.car], 0, ang, 0.35f * M.sin(t * 1.7f), t * 6f, t);
        g.restore();
        Ui.arrowButton(g, ui, CAR_PREV, l + 44, carY, 30, false);
        Ui.arrowButton(g, ui, CAR_NEXT, cx + 4, carY, 30, true);
        Ui.plainText(g, (st.car + 1) + " / " + CarSpec.ALL.length, tcx, BOTTOM - 22, 16, Gfx.ALIGN_CENTER, 0xFF90A4AE, true);

        float ix = cx + 70, icx = cx + 250;
        Ui.plainText(g, cs.name, ix, 180, 34, Gfx.ALIGN_LEFT, 0xFF263238, true);
        Ui.plainText(g, cs.description, ix, 208, 17, Gfx.ALIGN_LEFT, 0xFF607D8B, false);
        statBar(g, "Tempo", base.statSpeed(), cs.statSpeed(), icx, 250);
        statBar(g, "Beschl.", base.statAccel(), cs.statAccel(), icx, 280);
        statBar(g, "Grip", base.statGrip(), cs.statGrip(), icx, 310);
        // tuning levels
        Ui.plainText(g, multi ? "Mehrspieler-Tuning" : "Tuning", ix, 356, 18, Gfx.ALIGN_LEFT, 0xFF455A64, true);
        int[] lv = {cs.tires, cs.motor, cs.battery, cs.charger};
        for (int k = 0; k < Settings.UP_KINDS; k++) {
            float y = 382 + k * 23;
            Ui.plainText(g, Settings.UP_NAMES[k], ix + 10, y + 5, 15, Gfx.ALIGN_LEFT, 0xFF607D8B, true);
            for (int j = 0; j < Settings.UP_MAX; j++) {
                g.setColor(j < lv[k] ? 0xFFEF6C00 : 0x33546E7A);
                g.fillRoundRect(ix + 90 + j * 34, y - 6, ix + 120 + j * 34, y + 6, 5);
            }
        }
        Ui.plainText(g, "Grundfarbe", ix, 482, 18, Gfx.ALIGN_LEFT, 0xFF455A64, true);
        int nc = CarSpec.COLORS.length;
        for (int i = 0; i < nc; i++) {
            float cxi = ix + 18 + i * 44f, y = 520;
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

        float by = 604, bh = 60;
        Ui.pill(g, ui, TUNING, cx - 380, by, cx - 170, by + bh, multi ? "Mein Tuning" : "Tuning", 0xFFEF6C00, 0xFFFFFFFF, 24);
        Ui.pill(g, ui, DESIGN, cx + 170, by, cx + 380, by + bh, "Gestalten", 0xFF8E24AA, 0xFFFFFFFF, 24);
        float pulse = 1f + 0.025f * M.sin(t * 4f);
        float bw = 130 * pulse;
        Ui.pill(g, ui, NEXT, cx - bw, 596, cx + bw, 672, "Weiter", 0xFF43A047, 0xFFFFFFFF, 34);
        Ui.plainText(g, multi ? "Dein freies Mehrspieler-Tuning zählt, wenn der Gastgeber es erlaubt – dein Design sehen alle."
                : "Tuning kostet Preisgeld aus der Meisterschaft – Gestalten ist frei.", cx, 702, 16, Gfx.ALIGN_CENTER,
                0xFF90A4AE, false);
    }

    private void statBar(Gfx g, String label, float before, float after, float ccx, float y) {
        before = M.clamp(before, 0.08f, 1f);
        after = M.clamp(after, 0.08f, 1.1f);
        Ui.plainText(g, label, ccx - 105, y + 5, 16, Gfx.ALIGN_RIGHT, 0xFF455A64, true);
        float l = ccx - 90, r = ccx + 180;
        g.setColor(0x22000000);
        g.fillRoundRect(l, y - 7, r, y + 7, 7);
        if (after > before) {
            g.setColor(0xFFEF6C00);
            g.fillRoundRect(l, y - 7, Math.min(r + 12, l + (r - l) * after), y + 7, 7);
        }
        g.setColor(M.mix(0xFFFFA000, 0xFF43A047, before));
        g.fillRoundRect(l, y - 7, l + (r - l) * before, y + 7, 7);
    }

    // ------------------------------------------------------------------ step 3: track (race, time trial)

    private void trackPage(Gfx g, Settings st, float cx) {
        float l = cx - 470, r = cx + 470;
        Ui.panel(g, l, TOP, r, BOTTOM, 0xE6F5F7FA);
        int ti = game.hasTrack(st.track) ? st.track : 0;
        TrackDef td = game.defs[ti];
        boolean trial = st.mode == Settings.MODE_TRIAL;
        float tcx = cx - 186;
        String head = game.isCustom(ti) ? "EIGENE STRECKE " + (ti - TrackDefs.count() + 1) + "/" + game.settings.lib.size()
                : "STRECKE " + (ti + 1) + "/" + TrackDefs.count();
        levelHeader(g, td, head, tcx, TOP + 28, 0xFF546E7A);
        float ty = TOP + 42;
        float[] box = thumbBox(ti, tcx, ty);
        trackPicture(g, ti, st.variant, st.weather, box);
        // the arrows sit on the edges of the picture, clear of the option rows on the right
        Ui.arrowButton(g, ui, TRACK_PREV, tcx - 248, ty + THUMB_H / 2, 28, false);
        Ui.arrowButton(g, ui, TRACK_NEXT, tcx + 248, ty + THUMB_H / 2, 28, true);
        Ui.plainText(g, td.name, tcx, ty + THUMB_H + 40, 28, Gfx.ALIGN_CENTER, 0xFF263238, true);
        if (td.custom) {
            // whose track it is: a tag, then what kind of ground
            String sub = Editor.THEME_NAMES[M.clamp(td.theme, 0, Editor.THEME_NAMES.length - 1)];
            float tw = Ui.ownerTagWidth(g, td.foreign, td.author, 14) + 10 + g.textWidth(sub, 16, false);
            float x0 = tcx - tw / 2;
            float w = Ui.ownerTag(g, td, x0, ty + THUMB_H + 68, 14, Gfx.ALIGN_LEFT);
            Ui.plainText(g, sub, x0 + w + 10, ty + THUMB_H + 67, 16, Gfx.ALIGN_LEFT, 0xFF607D8B, false);
        } else {
            Ui.plainText(g, td.subtitle, tcx, ty + THUMB_H + 66, 16, Gfx.ALIGN_CENTER, 0xFF607D8B, false);
        }

        // options and records
        float ol = cx + 110, or = r - 24;
        Ui.valueRow(g, ui, VARIANT, ol, TOP + 22, or, TOP + 74, "Variante", Settings.VARIANTS[st.variant], 0xFF546E7A);
        Ui.valueRow(g, ui, WEATHER, ol, TOP + 84, or, TOP + 136, "Wetter", Settings.WEATHER[st.weather],
                st.weather == Settings.RAIN ? 0xFF1E88E5 : (st.weather == Settings.EVENING ? 0xFFEF6C00 : 0xFFF9A825));
        Ui.valueRow(g, ui, DIFF, ol, TOP + 146, or, TOP + 198, "Gegner", trial ? "Keine" : Settings.DIFFICULTY[st.difficulty],
                trial ? 0xFFB0BEC5 : 0xFF6A1B9A);
        Ui.valueRow(g, ui, LAPS, ol, TOP + 208, or, TOP + 260, "Runden", String.valueOf(st.laps()), 0xFF00897B);
        int best = st.bestLap(ti, st.variant);
        float iy = TOP + 300;
        Ui.plainText(g, "Rundenrekord", ol + 10, iy, 16, Gfx.ALIGN_LEFT, 0xFF78909C, true);
        Ui.plainText(g, best > 0 ? M.time(best) : "--", or - 10, iy, 18, Gfx.ALIGN_RIGHT, 0xFF1565C0, true);
        if (trial) {
            Ui.plainText(g, "Geist", ol + 10, iy + 30, 16, Gfx.ALIGN_LEFT, 0xFF78909C, true);
            Ui.plainText(g, st.ghost(ti, st.variant) != null ? "bereit" : "noch keiner", or - 10, iy + 30, 18, Gfx.ALIGN_RIGHT,
                    0xFF1565C0, true);
        } else {
            Ui.plainText(g, "Siege hier", ol + 10, iy + 30, 16, Gfx.ALIGN_LEFT, 0xFF78909C, true);
            Ui.plainText(g, String.valueOf(st.wins(ti)), or - 10, iy + 30, 18, Gfx.ALIGN_RIGHT, 0xFF1565C0, true);
        }
        int bestRace = trial ? -1 : st.bestRace(ti, st.variant, st.laps());
        if (bestRace > 0) {
            Ui.plainText(g, "Bestzeit Rennen", ol + 10, iy + 60, 16, Gfx.ALIGN_LEFT, 0xFF78909C, true);
            Ui.plainText(g, M.time(bestRace), or - 10, iy + 60, 18, Gfx.ALIGN_RIGHT, 0xFF1565C0, true);
        }
        startButton(g, cx, "START");
        String hint = trial ? "Zeitfahren: allein gegen die Uhr und gegen deinen Geist (deine beste Runde)"
                : "Einzelrennen gegen drei Gegner – Extras einsammeln, Turbo aufladen, beides links auslösen";
        Ui.plainText(g, hint, cx, 702, 16, Gfx.ALIGN_CENTER, 0xFF90A4AE, false);
    }

    private void startButton(Gfx g, float cx, String label) {
        float pulse = 1f + 0.025f * M.sin(t * 4f);
        float bw = 140 * pulse;
        Ui.pill(g, ui, START, cx - bw, 596, cx + bw, 672, label, 0xFF43A047, 0xFFFFFFFF, 34);
    }

    private void levelHeader(Gfx g, TrackDef td, String head, float ccx, float y, int headColor) {
        Ui.plainText(g, head, ccx + 8, y + 2, 19, Gfx.ALIGN_RIGHT, headColor, true);
        int lc = TrackDef.levelColor(td.level);
        for (int k = 0; k < 8; k++) {
            float bx = ccx + 22 + k * 8.5f, bh = 5 + k * 1.9f;
            g.setColor(k < td.level ? lc : 0x33546E7A);
            g.fillRoundRect(bx, y - bh, bx + 6, y, 2);
        }
        Ui.plainText(g, TrackDef.levelName(td.level), ccx + 92, y + 2, 17, Gfx.ALIGN_LEFT, lc, true);
    }

    /** Where the picture of track ti goes: x, y, width, height (centered on ccx, below y). */
    private float[] thumbBox(int ti, float ccx, float y) {
        GImage th = game.thumb(ti);
        float aspect = th != null ? th.height() / (float) th.width() : 0.62f;
        float tw = Math.min(THUMB_W, THUMB_H / aspect), thh = tw * aspect;
        return new float[]{ccx - tw / 2, y + (THUMB_H - thh) / 2, tw, thh};
    }

    /** The track picture with the camera flight and the player's car, tinted for the weather. */
    private void trackPicture(Gfx g, int ti, int variant, int weather, float[] box) {
        float tx = box[0], ty = box[1], tw = box[2], thh = box[3];
        GImage th = game.thumb(ti);
        g.setColor(0x33000000);
        g.fillRoundRect(tx - 4, ty - 4, tx + tw + 4, ty + thh + 4, 10);
        if (th == null) {
            g.setColor(0xFF37474F);
            g.fillRect(tx, ty, tx + tw, ty + thh);
            float a = 0.4f + 0.3f * M.sin(t * 5f);
            Ui.plainText(g, "Bild wird gemalt ...", tx + tw / 2, ty + thh / 2 + 7, 20, Gfx.ALIGN_CENTER, M.alpha(0xFFFFFFFF, a),
                    false);
            return;
        }
        flight(g, th, ti, variant, tx, ty, tw, thh);
        if (weather == Settings.RAIN) {
            g.setColor(0x553C5A78);
            g.fillRect(tx, ty, tx + tw, ty + thh);
            g.setColor(0x66FFFFFF);
            for (int i = 0; i < 30; i++) {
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
            float bw = g.textWidth(b, 17, true) + 26;
            g.setColor(0xCC263238);
            g.fillRoundRect(tx + 8, ty + 8, tx + 8 + bw, ty + 36, 14);
            Ui.plainText(g, b, tx + 8 + bw / 2, ty + 28, 17, Gfx.ALIGN_CENTER, 0xFFFFFFFF, true);
        }
    }

    /**
     * Camera flight over the track picture: it alternates between the whole track and a close view
     * that follows the player's car (the real, pre-rendered one) around the lap.
     */
    private void flight(Gfx g, GImage th, int ti, int variant, float tx, float ty, float tw, float thh) {
        float iw = th.width(), ih = th.height();
        Track tr = game.hasTrack(ti) ? game.track(ti, 0) : null;
        boolean mirror = (variant & Variants.MIRROR) != 0, reverse = (variant & Variants.REVERSE) != 0;
        float period = 22f;
        float ph = (t % period) / period;
        float z = 1f + (FLIGHT_ZOOM - 0.25f - 1f) * (0.5f - 0.5f * M.cos(ph * M.TAU));
        float sw = iw / z, sh = ih / z;
        float cx = iw / 2, cy = ih / 2, mx = -1, my = -1, q = 1, a = 0;
        int k = 0;
        if (tr != null) {
            // the overview's view rectangle (see TrackArt.overview)
            q = iw / (tr.worldW + 60);
            float u = (t * 0.045f) % 1f;
            if (reverse) u = 1f - u;
            float f = u * tr.n;
            k = ((int) Math.floor(f) % tr.n + tr.n) % tr.n;
            int k2 = (k + 1) % tr.n;
            float fr = f - (float) Math.floor(f);
            float wx = M.lerp(tr.px[k], tr.px[k2], fr), wy = M.lerp(tr.py[k], tr.py[k2], fr);
            float wz = M.lerp(tr.zMain[k], tr.zMain[k2], fr);
            a = (float) Math.atan2(M.lerp(tr.ty[k], tr.ty[k2], fr), M.lerp(tr.tx[k], tr.tx[k2], fr));
            if (reverse) a += M.PI;
            mx = (wx + 30) * q;
            my = (Proj.vy(wy, wz) + 150) * q;
            float w = (z - 1f) / (FLIGHT_ZOOM - 1.25f);
            cx = M.lerp(cx, mx, M.clamp(w, 0f, 1f));
            cy = M.lerp(cy, my, M.clamp(w, 0f, 1f));
        }
        float sx = M.clamp(cx - sw / 2, 0, iw - sw), sy = M.clamp(cy - sh / 2, 0, ih - sh);
        g.save();
        if (mirror) {
            g.translate(tx * 2 + tw, 0);
            g.scale(-1, 1);
        }
        g.image(th, sx, sy, sw, sh, tx, ty, tw, thh);
        g.restore();
        if (tr == null || mx < 0 || inTunnel(tr, k)) return;
        float px = tx + (mx - sx) / sw * tw, py = ty + (my - sy) / sh * thh;
        if (mirror) {
            px = tx * 2 + tw - px;
            a = M.PI - a;
        }
        if (px < tx - 30 || px > tx + tw + 30 || py < ty - 30 || py > ty + thh + 30) return;
        Settings st = game.settings;
        int car = game.raceCar(st.mode);
        CarSpec cs = st.tunedCar(car);
        // the model a little larger than to scale, so it reads as a car
        float view = q / sw * tw;
        float s = Math.max(view, 40f / cs.length * (0.85f + 0.15f * z));
        g.save();
        g.clipRect(tx, ty, tx + tw, ty + thh);
        g.translate(px, py);
        g.scale(s, s);
        synchronized (TrackArt.LOCK) {
            G3.shadowRot(g, 3, 4, a, cs.length * 0.62f, cs.width * 0.75f, 0.45f);
        }
        Car3D.still(g, cs.style, cs.length, cs.width, CarSpec.COLORS[game.raceColor(st.mode)], game.raceDesign(st.mode), 0, a, 0f,
                t * 10f, t);
        g.restore();
    }

    private static boolean inTunnel(Track tr, int k) {
        for (int i = 0; i < tr.tunnelRanges.size(); i++) {
            int[] r = tr.tunnelRanges.get(i);
            if (((k - r[0]) % tr.n + tr.n) % tr.n < r[1]) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ step 3: championship

    private void cupPage(Gfx g, Settings st, float cx) {
        // next race
        float l = cx - 470, r = cx + 40;
        Ui.panel(g, l, TOP, r, BOTTOM, 0xE6F5F7FA);
        int race = Math.max(0, st.cupRace);
        int ti = st.cupTrack();
        if (!game.hasTrack(ti)) ti = 0;
        TrackDef td = game.defs[ti];
        int weather = Game.CUP_WEATHER[race % Game.CUP_WEATHER.length];
        float tcx = (l + r) / 2;
        levelHeader(g, td, "RENNEN " + (race + 1) + " VON " + st.cupTracks.length, tcx, TOP + 28, 0xFF6A1B9A);
        float ty = TOP + 42;
        float[] box = thumbBox(ti, tcx, ty);
        trackPicture(g, ti, 0, weather, box);
        Ui.plainText(g, td.name, tcx, ty + THUMB_H + 38, 28, Gfx.ALIGN_CENTER, 0xFF263238, true);
        cupProgress(g, st, tcx, ty + THUMB_H + 80);

        // standings
        float sl = cx + 64, sr = cx + 470, scx = (sl + sr) / 2;
        Ui.panel(g, sl, TOP, sr, BOTTOM, 0xE6F5F7FA);
        Ui.plainText(g, "WERTUNG", scx, TOP + 32, 19, Gfx.ALIGN_CENTER, 0xFF546E7A, true);
        // the difficulty is fixed once the first race is won
        boolean running = st.cupRace > 0;
        if (running) {
            String[] names = Race.rosterNames(st.cupSeed);
            Integer[] idx = {0, 1, 2, 3};
            final int[] pts = st.cupPoints;
            java.util.Arrays.sort(idx, new java.util.Comparator<Integer>() {
                @Override
                public int compare(Integer a, Integer b) {
                    return pts[b] - pts[a];
                }
            });
            for (int i = 0; i < 4; i++) {
                int s = idx[i];
                float y = TOP + 74 + i * 38;
                boolean me = s == 3;
                if (me) {
                    g.setColor(0x26FFB300);
                    g.fillRoundRect(sl + 14, y - 26, sr - 14, y + 10, 10);
                }
                int col = me ? 0xFF6A1B9A : 0xFF37474F;
                Ui.plainText(g, (i + 1) + ".  " + (me ? "Du" : names[s]), sl + 28, y, 19, Gfx.ALIGN_LEFT, col, me);
                Ui.plainText(g, pts[s] + " P.", sr - 28, y, 19, Gfx.ALIGN_RIGHT, col, true);
            }
            Ui.plainText(g, "Meisterschaft: " + Settings.CUPS[st.cupType], scx, TOP + 220, 15, Gfx.ALIGN_CENTER, 0xFF607D8B,
                    false);
        } else {
            Ui.plainText(g, "Vier Fahrer, " + st.cupTracks.length + " Rennen.", scx, TOP + 74, 18, Gfx.ALIGN_CENTER,
                    0xFF37474F, true);
            Ui.plainText(g, "Punkte pro Rennen: 10 · 6 · 4 · 2", scx, TOP + 102, 16, Gfx.ALIGN_CENTER, 0xFF607D8B, false);
            Ui.plainText(g, "Platz 1–3 schaltet das nächste Rennen frei.", scx, TOP + 126, 16, Gfx.ALIGN_CENTER,
                    0xFF607D8B, false);
            float rl0 = sl + 20, rr0 = sr - 20;
            Ui.valueRow(g, ui, CUP_TYPE, rl0, TOP + 170, rr0, TOP + 220, "Strecken", Settings.CUPS[st.cupType], 0xFF6A1B9A);
        }
        int d = running ? st.cupDifficulty : st.difficulty;
        float rl = sl + 20, rr = sr - 20;
        Ui.valueRow(g, ui, DIFF, rl, TOP + 238, rr, TOP + 288, "Gegner", Settings.DIFFICULTY[d],
                running ? 0xFFB0BEC5 : 0xFF6A1B9A);
        String nl = confirmT > 0 ? "Wirklich neu?" : "Neu beginnen";
        boolean started = st.cupRace >= 0;
        Ui.pill(g, ui, CUP_NEW, rl, TOP + 300, rr, TOP + 346, nl, started ? (confirmT > 0 ? 0xFFC62828 : 0xFF546E7A) : 0xFFB0BEC5,
                0xFFFFFFFF, 19);
        // prize money at this difficulty
        Ui.plainText(g, "Preisgeld", scx, TOP + 384, 17, Gfx.ALIGN_CENTER, 0xFF455A64, true);
        String perRace = "je Rennen: " + Game.racePrize(1, d) + " · " + Game.racePrize(2, d) + " · " + Game.racePrize(3, d);
        String fin = "Endstand: " + Game.finalPrize(1, d) + " · " + Game.finalPrize(2, d) + " · " + Game.finalPrize(3, d) + " · "
                + Game.finalPrize(4, d);
        Ui.plainText(g, perRace, scx, TOP + 408, 16, Gfx.ALIGN_CENTER, 0xFFEF6C00, true);
        Ui.plainText(g, fin, scx, TOP + 430, 16, Gfx.ALIGN_CENTER, 0xFFEF6C00, true);

        Ui.pill(g, ui, TUNING, cx - 390, 604, cx - 170, 664, "Werkstatt", 0xFFEF6C00, 0xFFFFFFFF, 24);
        startButton(g, cx, "Rennen " + (race + 1));
        String hint = game.cupLocked()
                ? "Auto und Design bleiben bis zum Ende der Meisterschaft – tunen kannst du in der Werkstatt."
                : "Zwischen den Rennen kannst du dein Preisgeld in der Werkstatt ins Tuning stecken.";
        Ui.plainText(g, hint, cx, 702, 16, Gfx.ALIGN_CENTER, 0xFF90A4AE, false);
    }

    /** One dot per race: races done, the current one and the ones still locked. */
    private void cupProgress(Gfx g, Settings st, float cx, float y) {
        int n = st.cupTracks.length;
        int cur = Math.max(0, st.cupRace);
        float sx = cx - (n - 1) * 19f;
        for (int i = 0; i < n; i++) {
            float x = sx + i * 38;
            if (i < cur) {
                g.setColor(0xFF43A047);
                g.fillCircle(x, y - 6, 11);
                g.setColor(0xFFFFFFFF);
                g.setStrokeWidth(2.4f);
                g.line(x - 4.5f, y - 6, x - 1, y - 2.5f);
                g.line(x - 1, y - 2.5f, x + 5, y - 10);
            } else if (i == cur) {
                float p = 1f + 0.12f * M.sin(t * 5f);
                g.setColor(0xFF6A1B9A);
                g.fillCircle(x, y - 6, 12 * p);
                Ui.plainText(g, String.valueOf(i + 1), x, y - 0.5f, 15, Gfx.ALIGN_CENTER, 0xFFFFFFFF, true);
            } else {
                g.setColor(0x33546E7A);
                g.fillCircle(x, y - 6, 11);
                g.setColor(0xFF78909C);
                g.setStrokeWidth(1.6f);
                g.strokeCircle(x, y - 8, 3);
                g.fillRoundRect(x - 4.5f, y - 7, x + 4.5f, y - 1, 1.5f);
            }
        }
    }

    // ------------------------------------------------------------------ input

    /** One step back; false on the first step. */
    boolean back() {
        if (step == STEP_MODE) return false;
        step--;
        if (step == STEP_CAR && carFixed()) step = STEP_MODE;
        confirmT = 0;
        game.sfx(Sfx.CLICK, 0.8f);
        return true;
    }

    /** In a running championship the car (with color and design) cannot be changed. */
    private boolean carFixed() {
        return game.settings.mode == Settings.MODE_CUP && game.cupLocked();
    }

    void click(int id) {
        Settings st = game.settings;
        boolean cup = st.mode == Settings.MODE_CUP;
        if (id >= MODE_CARD && id < MODE_CARD + CARD_MODES.length) {
            st.mode = CARD_MODES[id - MODE_CARD];
            confirmT = 0;
            step = carFixed() ? STEP_TRACK : STEP_CAR;
            st.save();
            game.sfx(Sfx.CLICK, 0.8f);
            return;
        }
        switch (id) {
            case BACK:
                back();
                return;
            case NEXT:
                if (st.mode == Settings.MODE_MULTI) {
                    // the race itself is set up in the room
                    st.save();
                    game.net.profileChanged();
                    game.show(Game.MULTI);
                    game.sfx(Sfx.CLICK, 0.8f);
                    return;
                }
                step = STEP_TRACK;
                break;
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
            case CUP_TYPE:
                if (st.cupRace > 0) {
                    game.sfx(Sfx.BUMP, 0.5f);
                    return;
                }
                st.setCupType((st.cupType + 1) % Settings.CUPS.length);
                break;
            case CUP_NEW:
                if (st.cupRace < 0) {
                    game.sfx(Sfx.BUMP, 0.5f);
                    return;
                }
                if (confirmT <= 0) {
                    confirmT = 3f;
                } else {
                    confirmT = 0;
                    st.cupRace = -1;
                    st.cupCar = -1;
                    st.setCupType(st.cupType);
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
            case TUNING:
                if (game.settings.mode == Settings.MODE_MULTI) {
                    game.multi.openTuning(true);
                    break;
                }
                game.garage.open(cup && game.cupLocked());
                game.show(Game.GARAGE);
                break;
            case DESIGN:
                game.design.open(Game.MENU);
                game.show(Game.DESIGN);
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
        Settings st = game.settings;
        switch (step) {
            case STEP_MODE: {
                int c = cardOf(st.mode);
                int n = CARD_MODES.length;
                if (code == Game.KEY_LEFT || code == Game.KEY_UP) st.mode = CARD_MODES[(c + n - 1) % n];
                else if (code == Game.KEY_RIGHT || code == Game.KEY_DOWN) st.mode = CARD_MODES[(c + 1) % n];
                else if (code == Game.KEY_ENTER) click(MODE_CARD + c);
                break;
            }
            case STEP_CAR:
                if (code == Game.KEY_LEFT || code == Game.KEY_UP) click(CAR_PREV);
                else if (code == Game.KEY_RIGHT || code == Game.KEY_DOWN) click(CAR_NEXT);
                else if (code == Game.KEY_ENTER) click(NEXT);
                break;
            default:
                if (code == Game.KEY_LEFT) click(TRACK_PREV);
                else if (code == Game.KEY_RIGHT) click(TRACK_NEXT);
                else if (code == Game.KEY_ENTER) click(START);
                break;
        }
    }
}
