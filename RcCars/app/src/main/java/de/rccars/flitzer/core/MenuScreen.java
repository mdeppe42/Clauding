package de.rccars.flitzer.core;

/** Main menu: choose track, car, color and options, then start. */
final class MenuScreen {
    private static final int TRACK_PREV = 1, TRACK_NEXT = 2, CAR_PREV = 3, CAR_NEXT = 4;
    private static final int DIFF = 10, LAPS = 11, SOUND = 12, STEER = 13, MUSIC = 14, START = 20, COLOR = 100;
    private static final float THUMB_W = 400, THUMB_H = 262;

    final Ui ui = new Ui();
    private final Game game;
    private float t;

    MenuScreen(Game game) {
        this.game = game;
    }

    void update(float dt) {
        t += dt;
    }

    void render(Gfx g) {
        game.ensureThumbs(Math.round(THUMB_W * M.clamp(game.scale, 1f, 2f)));
        ui.beginFrame();
        Settings st = game.settings;
        float vw = game.vw, cx = vw / 2f;
        background(g, vw);

        Ui.text(g, "RC FLITZER", cx, 86, 70, Gfx.ALIGN_CENTER, 0xFFFFD740);
        Ui.text(g, "Funkauto-Rennen in Haus und Garten", cx, 118, 22, Gfx.ALIGN_CENTER, 0xFFE3F2FD);

        float top = 138, bottom = 548;
        // ---- track card
        float l = cx - 450, r = cx - 10, ccx = (l + r) / 2;
        Ui.panel(g, l, top, r, bottom, 0xE6F5F7FA);
        TrackDef td = game.defs[st.track];
        Ui.plainText(g, "STRECKE " + (st.track + 1) + "/" + game.defs.length, ccx - 70, top + 32, 21, Gfx.ALIGN_CENTER, 0xFF546E7A, true);
        // difficulty: six bars and the level's name
        int lc = TrackDef.levelColor(td.level);
        for (int k = 0; k < 6; k++) {
            float bx = ccx + 22 + k * 11, bh = 6 + k * 2.4f;
            g.setColor(k < td.level ? lc : 0x33546E7A);
            g.fillRoundRect(bx, top + 30 - bh, bx + 7, top + 30, 2);
        }
        Ui.plainText(g, TrackDef.levelName(td.level), ccx + 92, top + 32, 19, Gfx.ALIGN_LEFT, lc, true);
        GImage th = game.thumb(st.track);
        float aspect = th != null ? th.height() / (float) th.width() : 0.65f;
        float tw = Math.min(THUMB_W, THUMB_H / aspect), thh = tw * aspect;
        float tx = ccx - tw / 2, ty = top + 46 + (THUMB_H - thh) / 2;
        g.setColor(0x33000000);
        g.fillRoundRect(tx - 4, ty - 4, tx + tw + 4, ty + thh + 4, 10);
        if (th != null) {
            g.image(th, 0, 0, th.width(), th.height(), tx, ty, tw, thh);
        } else {
            g.setColor(0xFF37474F);
            g.fillRect(tx, ty, tx + tw, ty + thh);
            float a = 0.4f + 0.3f * M.sin(t * 5f);
            Ui.plainText(g, "Bild wird gemalt ...", ccx, ty + thh / 2 + 7, 20, Gfx.ALIGN_CENTER, M.alpha(0xFFFFFFFF, a), false);
        }
        Ui.arrowButton(g, ui, TRACK_PREV, l + 30, top + 46 + THUMB_H / 2, 30, false);
        Ui.arrowButton(g, ui, TRACK_NEXT, r - 30, top + 46 + THUMB_H / 2, 30, true);
        TrackDef d = game.defs[st.track];
        Ui.plainText(g, d.name, ccx, top + 350, 32, Gfx.ALIGN_CENTER, 0xFF263238, true);
        Ui.plainText(g, d.subtitle, ccx, top + 376, 19, Gfx.ALIGN_CENTER, 0xFF607D8B, false);
        int best = st.bestLap(st.track);
        int wins = st.wins(st.track);
        String rec = "Rundenrekord: " + (best > 0 ? M.time(best) : "--") + "    Siege: " + wins;
        Ui.plainText(g, rec, ccx, top + 400, 18, Gfx.ALIGN_CENTER, 0xFF1565C0, true);

        // ---- car card
        l = cx + 10;
        r = cx + 450;
        ccx = (l + r) / 2;
        Ui.panel(g, l, top, r, bottom, 0xE6F5F7FA);
        Ui.plainText(g, "AUTO", ccx, top + 32, 21, Gfx.ALIGN_CENTER, 0xFF546E7A, true);
        CarSpec cs = CarSpec.ALL[st.car];
        int color = CarSpec.COLORS[st.color];
        float carY = top + 140;
        g.setColor(0x16000000);
        g.fillOval(ccx, carY + 22, 150, 46);
        g.save();
        g.translate(ccx, carY + 14);
        g.scale(3.2f, 3.2f);
        float ang = t * 0.6f;
        synchronized (TrackTiles.LOCK) {
            G3.shadowRot(g, 4, 5, ang, cs.length * 0.62f, cs.width * 0.75f, 0.45f);
            CarRenderer.draw(g, cs.style, cs.length, cs.width, color, 0, 0, 0, ang, 0, 0, 0.35f * M.sin(t * 1.7f), t * 6f,
                    false);
        }
        g.restore();
        Ui.arrowButton(g, ui, CAR_PREV, l + 40, carY, 30, false);
        Ui.arrowButton(g, ui, CAR_NEXT, r - 40, carY, 30, true);
        Ui.plainText(g, cs.name, ccx, top + 250, 32, Gfx.ALIGN_CENTER, 0xFF263238, true);
        Ui.plainText(g, cs.description, ccx, top + 276, 19, Gfx.ALIGN_CENTER, 0xFF607D8B, false);
        statBar(g, "Tempo", cs.statSpeed(), ccx, top + 304);
        statBar(g, "Beschl.", cs.statAccel(), ccx, top + 328);
        statBar(g, "Grip", cs.statGrip(), ccx, top + 352);
        int nc = CarSpec.COLORS.length;
        float sx = ccx - (nc - 1) * 22f;
        for (int i = 0; i < nc; i++) {
            float x = sx + i * 44f, y = top + 384;
            ui.add(COLOR + i, x - 18, y - 18, x + 18, y + 18);
            if (i == st.color) {
                g.setColor(0xFF263238);
                g.fillCircle(x, y, 19);
                g.setColor(0xFFFFFFFF);
                g.fillCircle(x, y, 16.5f);
            }
            g.setColor(CarSpec.COLORS[i]);
            g.fillCircle(x, y, 14);
        }

        // ---- options
        float pw = 178, gap = 10, oy = 564, oh = 50;
        float ox = cx - (pw * 5 + gap * 4) / 2;
        int optColor = 0xFF37474F;
        Ui.pill(g, ui, DIFF, ox, oy, ox + pw, oy + oh, "Gegner: " + Settings.DIFFICULTY[st.difficulty], optColor, 0xFFFFFFFF, 19);
        ox += pw + gap;
        Ui.pill(g, ui, LAPS, ox, oy, ox + pw, oy + oh, "Runden: " + st.laps(), optColor, 0xFFFFFFFF, 19);
        ox += pw + gap;
        Ui.pill(g, ui, SOUND, ox, oy, ox + pw, oy + oh, "Ton: " + (st.sound ? "An" : "Aus"), optColor, 0xFFFFFFFF, 19);
        ox += pw + gap;
        Ui.pill(g, ui, MUSIC, ox, oy, ox + pw, oy + oh, "Musik: " + (st.music ? "An" : "Aus"), optColor, 0xFFFFFFFF, 19);
        ox += pw + gap;
        Ui.pill(g, ui, STEER, ox, oy, ox + pw, oy + oh, "Lenken: " + (st.tilt ? "Neigen" : "Tasten"), optColor, 0xFFFFFFFF, 19);

        float pulse = 1f + 0.025f * M.sin(t * 4f);
        float bw = 170 * pulse;
        Ui.pill(g, ui, START, cx - bw, 630, cx + bw, 702, "START", 0xFF43A047, 0xFFFFFFFF, 38);
    }

    private void statBar(Gfx g, String label, float v, float ccx, float y) {
        v = M.clamp(v, 0.08f, 1f);
        Ui.plainText(g, label, ccx - 120, y + 5, 17, Gfx.ALIGN_RIGHT, 0xFF455A64, true);
        float l = ccx - 105, r = ccx + 175;
        g.setColor(0x22000000);
        g.fillRoundRect(l, y - 7, r, y + 7, 7);
        g.setColor(M.mix(0xFFFFA000, 0xFF43A047, v));
        g.fillRoundRect(l, y - 7, l + (r - l) * v, y + 7, 7);
    }

    private void background(Gfx g, float vw) {
        g.setColor(0xFF15306B);
        g.fillRect(0, 0, vw, Game.VH);
        for (int i = 0; i < 8; i++) {
            g.setColor(M.withAlpha(0xFF0A1A40, 20 + i * 14));
            g.fillRect(0, Game.VH * (0.55f + i * 0.06f), vw, Game.VH);
        }
        // diagonal speed stripes
        g.setColor(0x10FFFFFF);
        float off = (t * 60f) % 160f;
        for (float x = -Game.VH + off; x < vw + 160; x += 160) {
            Q[0] = x;
            Q[1] = Game.VH;
            Q[2] = x + 60;
            Q[3] = Game.VH;
            Q[4] = x + 60 + Game.VH * 0.7f;
            Q[5] = 0;
            Q[6] = x + Game.VH * 0.7f;
            Q[7] = 0;
            g.fillPoly(Q, 4);
        }
        // checkered band at the top
        float sq = 14;
        for (int row = 0; row < 2; row++) {
            for (float x = 0; x < vw; x += sq) {
                int k = (int) (x / sq) + row;
                g.setColor((k & 1) == 0 ? 0xFFFFFFFF : 0xFF111111);
                g.fillRect(x, row * sq, x + sq, row * sq + sq);
            }
        }
    }

    private static final float[] Q = new float[8];

    void click(int id) {
        Settings st = game.settings;
        int nt = game.defs.length;
        switch (id) {
            case TRACK_PREV:
                st.track = (st.track + nt - 1) % nt;
                break;
            case TRACK_NEXT:
                st.track = (st.track + 1) % nt;
                break;
            case CAR_PREV:
                st.car = (st.car + CarSpec.ALL.length - 1) % CarSpec.ALL.length;
                break;
            case CAR_NEXT:
                st.car = (st.car + 1) % CarSpec.ALL.length;
                break;
            case DIFF:
                st.difficulty = (st.difficulty + 1) % 3;
                break;
            case LAPS:
                st.lapOption = (st.lapOption + 1) % Settings.LAP_OPTIONS.length;
                break;
            case SOUND:
                game.setSound(!st.sound);
                break;
            case MUSIC:
                game.setMusic(!st.music);
                break;
            case STEER:
                st.tilt = !st.tilt;
                break;
            case START:
                game.startRace();
                return;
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
