package de.rccars.flitzer.core;

/** List of the challenges with their reward; drag to scroll. */
final class ChallengesScreen {
    private static final int BACK = 1, DONE = 2;
    private static final float TOP = 104, BOTTOM = 604, ROW = 70;

    final Ui ui = new Ui();
    private final Game game;
    private float t, scroll, lastY, vel;
    private boolean dragging;

    ChallengesScreen(Game game) {
        this.game = game;
    }

    void open() {
        scroll = 0;
        vel = 0;
    }

    private float maxScroll() {
        return Math.max(0, Challenges.COUNT * ROW + 16 - (BOTTOM - TOP));
    }

    void update(float dt) {
        t += dt;
        if (!dragging && Math.abs(vel) > 1) {
            scroll += vel * dt;
            vel *= (float) Math.exp(-4 * dt);
        }
        // released: stop the drag once no finger moves it any more
        boolean any = false;
        for (int i = 0; i < Game.MAXP; i++) if (game.pDown[i] && game.pButton[i] < 0) any = true;
        if (!any) dragging = false;
        scroll = M.clamp(scroll, 0, maxScroll());
    }

    void render(Gfx g) {
        ui.beginFrame();
        Settings st = game.settings;
        float vw = game.vw, cx = vw / 2;
        Ui.menuBackground(g, vw, t);
        Ui.backButton(g, ui, BACK);
        int done = Challenges.doneCount(st);
        Ui.text(g, "ERFOLGE  " + done + "/" + Challenges.COUNT, cx, 74, 44, Gfx.ALIGN_CENTER, 0xFFFFD740);
        GarageScreen.coins(g, vw, st.coins);
        float l = cx - 440, r = cx + 440;
        Ui.panel(g, l, TOP - 8, r, BOTTOM + 8, 0xE6F5F7FA);
        g.save();
        g.clipRect(l, TOP, r, BOTTOM);
        for (int i = 0; i < Challenges.COUNT; i++) {
            float y = TOP + 8 + i * ROW - scroll;
            if (y + ROW < TOP || y > BOTTOM) continue;
            boolean ok = st.challengeDone(i);
            g.setColor(ok ? 0x1A43A047 : 0x10000000);
            g.fillRoundRect(l + 14, y, r - 14, y + ROW - 8, 16);
            float bx = l + 50, by = y + (ROW - 8) / 2;
            if (ok) {
                g.setColor(0xFF43A047);
                g.fillCircle(bx, by, 20);
                g.setColor(0xFFFFFFFF);
                g.setStrokeWidth(4.5f);
                g.line(bx - 9, by, bx - 2, by + 7);
                g.line(bx - 2, by + 7, bx + 10, by - 7);
            } else {
                g.setColor(0x33546E7A);
                g.fillCircle(bx, by, 20);
                g.setColor(0xFFFFFFFF);
                g.fillCircle(bx, by, 14);
                Ui.plainText(g, String.valueOf(i + 1), bx, by + 6, 16, Gfx.ALIGN_CENTER, 0xFF78909C, true);
            }
            Ui.plainText(g, Challenges.TITLE[i], l + 88, y + 27, 21, Gfx.ALIGN_LEFT, ok ? 0xFF2E7D32 : 0xFF263238, true);
            Ui.plainText(g, Challenges.TEXT[i], l + 88, y + 51, 16, Gfx.ALIGN_LEFT, 0xFF607D8B, false);
            if (ok) {
                Ui.plainText(g, "erledigt", r - 40, by + 6, 17, Gfx.ALIGN_RIGHT, 0xFF2E7D32, true);
            } else {
                Ui.coin(g, r - 108, by, 11);
                Ui.plainText(g, "+" + Challenges.REWARD[i], r - 92, by + 7, 20, Gfx.ALIGN_LEFT, 0xFFEF6C00, true);
            }
        }
        g.restore();
        // scroll hint
        float ms = maxScroll();
        if (ms > 0) {
            float h = (BOTTOM - TOP) * (BOTTOM - TOP) / (BOTTOM - TOP + ms);
            float y = TOP + (BOTTOM - TOP - h) * scroll / ms;
            g.setColor(0x44263238);
            g.fillRoundRect(r - 9, y, r - 4, y + h, 3);
        }
        Ui.pill(g, ui, DONE, cx - 130, 626, cx + 130, 690, "Fertig", 0xFF43A047, 0xFFFFFFFF, 30);
    }

    void pointerDown(float x, float y) {
        dragging = true;
        lastY = y;
        vel = 0;
    }

    void pointerMove(float x, float y) {
        float dy = y - lastY;
        lastY = y;
        scroll -= dy;
        vel = -dy * 60;
        scroll = M.clamp(scroll, 0, maxScroll());
    }

    void click(int id) {
        if (id == BACK || id == DONE) {
            game.show(Game.MENU);
            game.sfx(Sfx.CLICK, 0.8f);
        }
    }

    void key(int code) {
        switch (code) {
            case Game.KEY_UP:
                scroll = M.clamp(scroll - ROW, 0, maxScroll());
                break;
            case Game.KEY_DOWN:
                scroll = M.clamp(scroll + ROW, 0, maxScroll());
                break;
            case Game.KEY_ENTER:
                click(DONE);
                break;
            default:
                break;
        }
    }
}
