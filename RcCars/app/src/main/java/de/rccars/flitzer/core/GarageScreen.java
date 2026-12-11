package de.rccars.flitzer.core;

import java.util.ArrayList;

/**
 * Garage: spend the prize money of the championship on better tires, motor and battery for each car.
 * Reached from the car choice and between the races of a championship.
 */
final class GarageScreen {
    private static final int BACK = 1, CAR_PREV = 2, CAR_NEXT = 3, BUY = 10, DONE = 20, DESIGN = 21;
    private static final String[] HELP = {"Mehr Grip, bessere Lenkung", "Höheres Spitzentempo",
            "Beschleunigung, längerer Turbo", "Stärkerer Turbo-Schub"};

    final Ui ui = new Ui();
    private final Game game;
    private float t;
    private String banner;
    private float bannerT;
    private int flash = -1;
    private float flashT;

    GarageScreen(Game game) {
        this.game = game;
    }

    /** Between the races of a championship: only its own car, no other car and no new design. */
    private boolean locked;

    void open() {
        open(false);
    }

    void open(boolean cupLocked) {
        locked = cupLocked;
        banner = null;
        bannerT = 0;
        flash = -1;
    }

    void update(float dt) {
        t += dt;
        bannerT = Math.max(0, bannerT - dt);
        flashT = Math.max(0, flashT - dt);
    }

    void render(Gfx g) {
        ui.beginFrame();
        Settings st = game.settings;
        float vw = game.vw, cx = vw / 2;
        game.backdrop.draw(g, vw, Backdrop.WORKSHOP, 0f, null);
        Ui.backButton(g, ui, BACK);
        Ui.text(g, "WERKSTATT", cx, 74, 48, Gfx.ALIGN_CENTER, 0xFFFFD740);
        coins(g, vw, st.coins);

        // ---- car
        float l = cx - 470, r = cx - 40, ccx = (l + r) / 2;
        Ui.panel(g, l, 100, r, 604, 0xE6F5F7FA);
        int car = car();
        CarSpec base = CarSpec.ALL[car];
        CarSpec cs = st.tunedCar(car);
        float carY = 250;
        float ang = t * 0.5f;
        Ui.turntable(g, ccx, carY + 34, 150, ang, t);
        int mode = locked ? Settings.MODE_CUP : Settings.MODE_RACE;
        CarSprites sp = CarSprites.get(game.platform, cs.style, cs.length, cs.width, CarSpec.COLORS[game.raceColor(mode)],
                locked ? game.raceDesign(mode) : game.designs[car], 0, 96, 3.2f * game.scale, 2, false, false);
        g.save();
        g.translate(ccx, carY + 28);
        g.scale(3.2f, 3.2f);
        synchronized (TrackTiles.LOCK) {
            G3.shadowRot(g, 3, 4, ang, cs.length * 0.62f, cs.width * 0.75f, 0.42f);
        }
        sp.drawStill(g, ang, 0.3f * M.sin(t * 1.7f), t * 6f, t, false);
        g.restore();
        if (!locked) {
            Ui.arrowButton(g, ui, CAR_PREV, l + 40, carY, 30, false);
            Ui.arrowButton(g, ui, CAR_NEXT, r - 40, carY, 30, true);
        }
        Ui.plainText(g, cs.name, ccx, 400, 32, Gfx.ALIGN_CENTER, 0xFF263238, true);
        Ui.plainText(g, cs.description, ccx, 426, 18, Gfx.ALIGN_CENTER, 0xFF607D8B, false);
        statBar(g, "Tempo", base.statSpeed(), cs.statSpeed(), ccx, 466);
        statBar(g, "Beschl.", base.statAccel(), cs.statAccel(), ccx, 496);
        statBar(g, "Grip", base.statGrip(), cs.statGrip(), ccx, 526);
        Ui.plainText(g, "Turbo: " + Math.round(cs.turboTime() * 10) / 10f + " s  ·  Schub +"
                + Math.round((cs.turboBoost() - 1f) * 100) + " %", ccx, 572, 17, Gfx.ALIGN_CENTER, 0xFF455A64, true);

        // ---- parts
        l = cx - 20;
        r = cx + 470;
        Ui.panel(g, l, 100, r, 604, 0xE6F5F7FA);
        Ui.plainText(g, "TUNING", (l + r) / 2, 136, 21, Gfx.ALIGN_CENTER, 0xFF546E7A, true);
        int[] lv = {cs.tires, cs.motor, cs.battery, cs.charger};
        for (int k = 0; k < Settings.UP_KINDS; k++) part(g, st, k, lv[k], l + 18, 150 + k * 102, r - 18);
        Ui.plainText(g, "Geld gibt es nur in der Meisterschaft:", (l + r) / 2, 574, 15, Gfx.ALIGN_CENTER, 0xFF6A1B9A, true);
        Ui.plainText(g, "für Platz 1–3 in jedem Rennen und für den Endstand.", (l + r) / 2, 594, 15, Gfx.ALIGN_CENTER,
                0xFF6A1B9A, false);

        if (locked) {
            Ui.pill(g, ui, DONE, cx - 135, 626, cx + 135, 690, "Fertig", 0xFF43A047, 0xFFFFFFFF, 30);
            Ui.plainText(g, "Meisterschaft läuft: Auto und Design bleiben bis zum Ende gleich.", cx, 712, 15,
                    Gfx.ALIGN_CENTER, 0xFFB0BEC5, false);
        } else {
            Ui.pill(g, ui, DESIGN, cx - 290, 626, cx - 20, 690, "Gestalten", 0xFF8E24AA, 0xFFFFFFFF, 28);
            Ui.pill(g, ui, DONE, cx + 20, 626, cx + 290, 690, "Fertig", 0xFF43A047, 0xFFFFFFFF, 30);
        }
        if (bannerT > 0 && banner != null) {
            float a = Math.min(1, bannerT * 2);
            g.setColor(M.alpha(0xEE1B5E20, a));
            g.fillRoundRect(cx - 300, 300, cx + 300, 372, 20);
            Ui.plainText(g, banner, cx, 346, 24, Gfx.ALIGN_CENTER, M.alpha(0xFFFFFFFF, a), true);
        }
    }

    /** The car being tuned: the championship's while one runs, else the chosen one. */
    private int car() {
        return locked ? game.raceCar(Settings.MODE_CUP) : game.settings.car;
    }

    private void part(Gfx g, Settings st, int k, int level, float l, float y, float r) {
        float b = y + 96;
        g.setColor(flash == k && flashT > 0 ? 0x33E53935 : 0x12000000);
        g.fillRoundRect(l, y, r, b, 18);
        Ui.plainText(g, Settings.UP_NAMES[k], l + 22, y + 30, 24, Gfx.ALIGN_LEFT, 0xFF263238, true);
        Ui.plainText(g, HELP[k], l + 22, y + 52, 15, Gfx.ALIGN_LEFT, 0xFF607D8B, false);
        for (int j = 0; j < Settings.UP_MAX; j++) {
            float x = l + 34 + j * 52, yy = y + 76;
            g.setColor(0x22000000);
            g.fillRoundRect(x - 20, yy - 10, x + 20, yy + 10, 6);
            if (j < level) {
                g.setColor(0xFFEF6C00);
                g.fillRoundRect(x - 20, yy - 10, x + 20, yy + 10, 6);
                g.setColor(0x44FFFFFF);
                g.fillRoundRect(x - 18, yy - 8, x + 18, yy - 1, 4);
            }
        }
        Ui.plainText(g, "Stufe " + level + "/" + Settings.UP_MAX, l + 200, y + 82, 17, Gfx.ALIGN_LEFT, 0xFF455A64, true);
        float pl = r - 190, pr = r - 18, pt = y + 16, pb = y + 80;
        if (level >= Settings.UP_MAX) {
            g.setColor(0xFF2E7D32);
            g.fillRoundRect(pl, pt, pr, pb, 34);
            Ui.plainText(g, "Voll", (pl + pr) / 2, (pt + pb) / 2 + 9, 24, Gfx.ALIGN_CENTER, 0xFFFFFFFF, true);
            return;
        }
        int cost = Settings.UP_COST[level];
        boolean can = st.coins >= cost;
        Ui.pill(g, ui, BUY + k, pl, pt, pr, pb, "", can ? 0xFFEF6C00 : 0xFF90A4AE, 0xFFFFFFFF, 20);
        boolean down = ui.pressed() == BUY + k;
        float o = down ? 3 : 0;
        Ui.plainText(g, "Kaufen", (pl + pr) / 2, pt + 28 + o, 19, Gfx.ALIGN_CENTER, 0xFFFFFFFF, true);
        Ui.coin(g, (pl + pr) / 2 - 26, pt + 46 + o, 9);
        Ui.plainText(g, String.valueOf(cost), (pl + pr) / 2 - 12, pt + 53 + o, 19, Gfx.ALIGN_LEFT, 0xFFFFFFFF, true);
    }

    private void statBar(Gfx g, String label, float before, float after, float ccx, float y) {
        before = M.clamp(before, 0.08f, 1f);
        after = M.clamp(after, 0.08f, 1.1f);
        Ui.plainText(g, label, ccx - 120, y + 5, 17, Gfx.ALIGN_RIGHT, 0xFF455A64, true);
        float l = ccx - 105, r = ccx + 165;
        g.setColor(0x22000000);
        g.fillRoundRect(l, y - 7, r, y + 7, 7);
        if (after > before) {
            g.setColor(0xFFEF6C00);
            g.fillRoundRect(l, y - 7, Math.min(r + 12, l + (r - l) * after), y + 7, 7);
        }
        g.setColor(M.mix(0xFFFFA000, 0xFF43A047, before));
        g.fillRoundRect(l, y - 7, l + (r - l) * before, y + 7, 7);
    }

    static void coins(Gfx g, float vw, int coins) {
        String s = String.valueOf(coins);
        float w = 70 + s.length() * 14;
        float r = vw - 24, l = r - w;
        g.setColor(0x66000000);
        g.fillRoundRect(l, 34, r, 74, 20);
        Ui.coin(g, l + 24, 54, 13);
        Ui.plainText(g, s, l + 46, 62, 24, Gfx.ALIGN_LEFT, 0xFFFFE082, true);
    }

    void click(int id) {
        Settings st = game.settings;
        switch (id) {
            case BACK:
            case DONE:
                st.save();
                game.show(Game.MENU);
                break;
            case DESIGN:
                if (locked) return;
                st.save();
                game.design.open();
                game.show(Game.DESIGN);
                game.sfx(Sfx.CLICK, 0.8f);
                return;
            case CAR_PREV:
                if (locked) return;
                st.car = (st.car + CarSpec.ALL.length - 1) % CarSpec.ALL.length;
                break;
            case CAR_NEXT:
                if (locked) return;
                st.car = (st.car + 1) % CarSpec.ALL.length;
                break;
            default:
                if (id >= BUY && id < BUY + Settings.UP_KINDS) {
                    buy(id - BUY);
                    return;
                }
                break;
        }
        st.save();
        game.sfx(Sfx.CLICK, 0.8f);
    }

    private void buy(int k) {
        Settings st = game.settings;
        int car = car();
        int level = st.upgrade(car, k);
        if (level >= Settings.UP_MAX) return;
        int cost = Settings.UP_COST[level];
        if (st.coins < cost) {
            flash = k;
            flashT = 0.6f;
            banner = "Noch " + (cost - st.coins) + " Münzen – fahr Meisterschaft!";
            bannerT = 1.6f;
            game.sfx(Sfx.BUMP, 0.5f);
            return;
        }
        st.addCoins(-cost);
        st.setUpgrade(car, k, level + 1);
        game.sfx(Sfx.COIN, 0.9f);
        banner = Settings.UP_NAMES[k] + " auf Stufe " + (level + 1) + "!";
        bannerT = 1.4f;
        ArrayList<Integer> got = Challenges.checkGarage(st);
        if (!got.isEmpty()) {
            int id = got.get(0);
            banner = "Erfolg! Neues Design „" + SpecialDesigns.NAME[id] + "“";
            bannerT = 2.4f;
        }
        st.save();
    }

    void key(int code) {
        switch (code) {
            case Game.KEY_LEFT:
                click(CAR_PREV);
                break;
            case Game.KEY_RIGHT:
                click(CAR_NEXT);
                break;
            case Game.KEY_ENTER:
                click(DONE);
                break;
            default:
                break;
        }
    }
}
