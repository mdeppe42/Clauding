package de.rccars.flitzer.core;

/**
 * Design your car: paint pattern and colors, a start number, painting it yourself on a top view
 * grid, parts (tires, rims, spoiler, antenna, helmet, underglow, turbo flame, headlights) and the
 * special designs unlocked by challenges. Everything is purely visual and saved per car model.
 */
final class DesignScreen {
    private static final int BACK = 1, CAR_PREV = 2, CAR_NEXT = 3, TAB = 10, PATTERN = 20, ACCENT = 40, NUM_MINUS = 60,
            NUM_PLUS = 61, RANDOM = 62, BRUSH = 70, ERASER = 90, FILL = 91, CLEAR = 92, PART = 100, COLOR = 120,
            SPECIAL = 140;
    private static final String[] TABS = {"Lack", "Malen", "Teile", "Sonder"};
    private static final String[] PART_NAMES = {"Reifen", "Felgen", "Spoiler", "Antenne", "Helm (Buggy)", "Unterbodenlicht",
            "Turboflamme", "Scheinwerfer"};
    private static final float CELL = 22f;

    final Ui ui = new Ui();
    private final Game game;
    private float t;
    private int tab;
    private int brush = 3;      // palette index + 1, 0 = eraser
    private float ang = -0.6f;
    private float idle;
    private boolean dirty;
    // pointers: painting on the grid or turning the car
    private int paintId = -1, turnId = -1;
    private float lastX;
    private float gridL, gridT;
    private float prevL, prevR;

    DesignScreen(Game game) {
        this.game = game;
    }

    /** Screen the back button returns to (the garage or the menu). */
    private int backTo = Game.GARAGE;

    void open() {
        open(Game.GARAGE);
    }

    void open(int backTo) {
        this.backTo = backTo;
        paintId = -1;
        turnId = -1;
    }

    private Design design() {
        return game.designs[game.settings.car];
    }

    void update(float dt) {
        t += dt;
        idle += dt;
        if (turnId < 0 && idle > 1.5f) ang += dt * 0.35f;
    }

    void render(Gfx g) {
        ui.beginFrame();
        Settings st = game.settings;
        Design d = design();
        float vw = game.vw, cx = vw / 2;
        game.backdrop.draw(g, vw, Backdrop.PAINTSHOP, (tab - 1.5f) * 0.4f, null);
        Ui.backButton(g, ui, BACK);
        Ui.text(g, "DEIN FLITZER", cx, 74, 44, Gfx.ALIGN_CENTER, 0xFFFFD740);

        // ---- preview
        float l = cx - 610, r = cx - 130, pcx = (l + r) / 2;
        prevL = l;
        prevR = r;
        Ui.panel(g, l, 100, r, 664, 0xE6F5F7FA);
        CarSpec cs = CarSpec.ALL[st.car];
        Ui.arrowButton(g, ui, CAR_PREV, l + 40, 146, 26, false);
        Ui.arrowButton(g, ui, CAR_NEXT, r - 40, 146, 26, true);
        Ui.plainText(g, cs.name, pcx, 156, 28, Gfx.ALIGN_CENTER, 0xFF263238, true);
        float ty = 400;
        Ui.turntable(g, pcx, ty, 190, ang, t);
        CarSprites sp = CarSprites.get(game.platform, cs.style, cs.length, cs.width, CarSpec.COLORS[st.color], d, 0, 96,
                3.4f * game.scale, 1, false, false);
        g.save();
        g.translate(pcx, ty - 4);
        g.scale(3.4f, 3.4f);
        synchronized (TrackTiles.LOCK) {
            G3.shadowRot(g, 3, 4, ang, cs.length * 0.62f, cs.width * 0.75f, 0.4f);
        }
        sp.drawStill(g, ang, 0.25f * M.sin(t * 0.9f), t * 4f, t, true);
        g.restore();
        if (d.glow > 0) {
            g.save();
            g.translate(pcx, ty + 14);
            g.scale(1f, 0.38f);
            g.radialGradient(0, 0, 120, M.alpha(Design.GLOW_COLORS[d.glow], 0.45f), 0x00000000);
            g.fillCircle(0, 0, 120);
            g.restore();
        }
        Ui.plainText(g, "Ziehen zum Drehen", pcx, 548, 16, Gfx.ALIGN_CENTER, 0xFF78909C, false);
        int nc = CarSpec.COLORS.length;
        float sx = pcx - (nc - 1) * 25f;
        Ui.plainText(g, "Grundfarbe", pcx, 584, 17, Gfx.ALIGN_CENTER, 0xFF455A64, true);
        for (int i = 0; i < nc; i++) swatch(g, COLOR + i, sx + i * 50f, 620, 18, CarSpec.COLORS[i], i == st.color);

        // ---- editor
        l = cx - 110;
        r = cx + 610;
        Ui.panel(g, l, 100, r, 664, 0xE6F5F7FA);
        float tw = (r - l - 40) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            float tl = l + 20 + i * tw;
            Ui.pill(g, ui, TAB + i, tl + 4, 114, tl + tw - 4, 162, TABS[i], i == tab ? 0xFFEF6C00 : 0xFF90A4AE, 0xFFFFFFFF, 22);
        }
        if (tab == 0) paintTab(g, d, l, r);
        else if (tab == 1) drawTab(g, d, l, r);
        else if (tab == 2) partsTab(g, d, l, r);
        else specialTab(g, st, l, r);
    }

    /** The painted top view of design d (front to the right), cells of size cell, from (x, y). */
    static void topView(Gfx g, Design d, int base, float x, float y, float cell) {
        float w = Design.GW * cell, h = Design.GH * cell;
        g.setColor(0xFF37474F);
        g.fillRoundRect(x - cell * 0.6f, y - cell * 0.6f, x + w + cell * 0.6f, y + h + cell * 0.6f, h * 0.35f);
        for (int yy = 0; yy < Design.GH; yy++) {
            for (int xx = 0; xx < Design.GW; xx++) {
                float uf = (xx + 0.5f) / Design.GW * 2f - 1f, vf = (yy + 0.5f) / Design.GH * 2f - 1f;
                g.setColor(d.paint(base, uf * 26, vf * 14, 12, 26, 14, 6, 0));
                float cl = x + xx * cell, ct = y + yy * cell;
                g.fillRect(cl, ct, cl + cell + 0.3f, ct + cell + 0.3f);
            }
        }
        g.setColor(0x55102030);
        g.fillRoundRect(x + w * 0.36f, y + h * 0.16f, x + w * 0.58f, y + h * 0.84f, h * 0.12f);
    }

    private final Design[] specials = new Design[Challenges.COUNT];
    private int specialsCar = -1;

    /** The special designs: unlocked ones can be chosen, locked ones name their challenge. */
    private void specialTab(Gfx g, Settings st, float l, float r) {
        if (specialsCar != st.car) {
            for (int i = 0; i < specials.length; i++) specials[i] = SpecialDesigns.make(i, st.car);
            specialsCar = st.car;
        }
        float tw = (r - l - 40) / 5f, th = 140;
        for (int i = 0; i < Challenges.COUNT; i++) {
            float tl = l + 20 + (i % 5) * tw + 3, tt = 176 + (i / 5) * 150, tr = tl + tw - 6, tb = tt + th;
            float tcx = (tl + tr) / 2;
            boolean open = SpecialDesigns.unlocked(st, i);
            if (open) ui.add(SPECIAL + i, tl, tt, tr, tb);
            boolean down = ui.pressed() == SPECIAL + i;
            g.setColor(open ? (down ? 0x33EF6C00 : 0x14000000) : 0x0A000000);
            g.fillRoundRect(tl, tt, tr, tb, 14);
            float cell = 4.3f, vw = Design.GW * cell, vh = Design.GH * cell;
            float px = tcx - vw / 2, py = tt + 14;
            if (open) {
                topView(g, specials[i], CarSpec.COLORS[SpecialDesigns.BODY[i]], px, py, cell);
            } else {
                g.setColor(0x1A546E7A);
                g.fillRoundRect(px - 2, py - 2, px + vw + 2, py + vh + 2, 12);
                ChallengesScreen.lock(g, tcx, py + vh / 2);
            }
            float fit = tr - tl - 14;
            String name = SpecialDesigns.NAME[i], sub = open ? "anlegen" : Challenges.TITLE[i];
            float ns = Math.min(14.5f, 14.5f * fit / Math.max(1f, g.textWidth(name, 14.5f, true)));
            float ss = Math.min(12.5f, 12.5f * fit / Math.max(1f, g.textWidth(sub, 12.5f, !open)));
            Ui.plainText(g, name, tcx, py + vh + 32, ns, Gfx.ALIGN_CENTER, open ? 0xFF263238 : 0xFF90A4AE, true);
            Ui.plainText(g, sub, tcx, py + vh + 53, ss, Gfx.ALIGN_CENTER, open ? 0xFFEF6C00 : 0xFF8E24AA, !open);
        }
        Ui.plainText(g, "Jeder Erfolg schaltet ein passendes Design frei. Danach lässt es sich weiter verändern.",
                (l + r) / 2, 646, 15, Gfx.ALIGN_CENTER, 0xFF78909C, false);
    }

    private void swatch(Gfx g, int id, float x, float y, float rad, int color, boolean on) {
        ui.add(id, x - rad, y - rad, x + rad, y + rad);
        if (on) {
            g.setColor(0xFF263238);
            g.fillCircle(x, y, rad + 4);
            g.setColor(0xFFFFFFFF);
            g.fillCircle(x, y, rad + 1.5f);
        } else {
            g.setColor(0x33000000);
            g.fillCircle(x + 1, y + 2, rad);
        }
        g.setColor(color);
        g.fillCircle(x, y, rad - 2);
        g.setColor(0x40FFFFFF);
        g.fillCircle(x - rad * 0.3f, y - rad * 0.35f, rad * 0.3f);
    }

    private void paintTab(Gfx g, Design d, float l, float r) {
        Ui.plainText(g, "Muster", l + 24, 200, 19, Gfx.ALIGN_LEFT, 0xFF455A64, true);
        float pw = (r - l - 40) / 3f;
        for (int i = 0; i < Design.PATTERNS.length; i++) {
            float pl = l + 20 + (i % 3) * pw, pt = 212 + (i / 3) * 54;
            Ui.pill(g, ui, PATTERN + i, pl + 4, pt, pl + pw - 4, pt + 44, Design.PATTERNS[i],
                    i == d.pattern ? 0xFF1565C0 : 0xFFCFD8DC, i == d.pattern ? 0xFFFFFFFF : 0xFF37474F, 19);
        }
        Ui.plainText(g, "Akzentfarbe", l + 24, 400, 19, Gfx.ALIGN_LEFT, 0xFF455A64, true);
        float sx = l + 48;
        for (int i = 0; i < Design.PALETTE.length; i++) {
            swatch(g, ACCENT + i, sx + (i % 8) * 56f, 436 + (i / 8) * 50f, 19, Design.PALETTE[i], i == d.accent);
        }
        Ui.plainText(g, "Startnummer", l + 24, 552, 19, Gfx.ALIGN_LEFT, 0xFF455A64, true);
        Ui.pill(g, ui, NUM_MINUS, l + 200, 522, l + 260, 570, "-", 0xFF546E7A, 0xFFFFFFFF, 30);
        g.setColor(0xFFFFFFFF);
        g.fillCircle(l + 310, 546, 26);
        g.setColor(0xFF212121);
        g.strokeCircle(l + 310, 546, 24);
        Ui.plainText(g, d.number == 0 ? "-" : String.valueOf(d.number), l + 310, 555, 24, Gfx.ALIGN_CENTER, 0xFF212121, true);
        Ui.pill(g, ui, NUM_PLUS, l + 360, 522, l + 420, 570, "+", 0xFF546E7A, 0xFFFFFFFF, 30);
        Ui.pill(g, ui, RANDOM, r - 250, 522, r - 24, 570, "Zufall", 0xFF8E24AA, 0xFFFFFFFF, 22);
        Ui.plainText(g, "Nur fürs Aussehen: Fahrverhalten bleibt gleich.", (l + r) / 2, 628, 16, Gfx.ALIGN_CENTER, 0xFF78909C,
                false);
    }

    private void drawTab(Gfx g, Design d, float l, float r) {
        gridL = l + 24;
        gridT = 196;
        float gw = Design.GW * CELL, gh = Design.GH * CELL;
        // car outline seen from above, front to the right
        g.setColor(0xFF37474F);
        g.fillRoundRect(gridL - 8, gridT - 8, gridL + gw + 8, gridT + gh + 8, 40);
        int base = CarSpec.COLORS[game.settings.color];
        for (int y = 0; y < Design.GH; y++) {
            for (int x = 0; x < Design.GW; x++) {
                float uf = (x + 0.5f) / Design.GW * 2f - 1f, vf = (y + 0.5f) / Design.GH * 2f - 1f;
                int p = d.paint[y * Design.GW + x];
                int c = p > 0 ? Design.PALETTE[p - 1] : (d.pattern == Design.P_PAINT ? base
                        : d.paint(base, uf * 26, vf * 14, 12, 26, 14, 6, 0));
                g.setColor(c);
                float cl = gridL + x * CELL, ct = gridT + y * CELL;
                g.fillRect(cl, ct, cl + CELL - 1, ct + CELL - 1);
            }
        }
        // windows and nose for orientation
        g.setColor(0x55102030);
        g.fillRoundRect(gridL + gw * 0.36f, gridT + gh * 0.16f, gridL + gw * 0.58f, gridT + gh * 0.84f, 10);
        g.setColor(0xCCFFFFFF);
        Ui.plainText(g, "vorne", gridL + gw - 6, gridT + gh + 30, 17, Gfx.ALIGN_RIGHT, 0xFF455A64, true);
        Ui.plainText(g, "hinten", gridL + 6, gridT + gh + 30, 17, Gfx.ALIGN_LEFT, 0xFF455A64, true);
        // brushes
        float bx = gridL + gw + 44;
        for (int i = 0; i < Design.PALETTE.length; i++) {
            swatch(g, BRUSH + i, bx + (i % 2) * 44f, gridT + 12 + (i / 2) * 38f, 16, Design.PALETTE[i], brush == i + 1);
        }
        float ey = gridT + 12 + 8 * 38f + 4;
        ui.add(ERASER, bx - 18, ey - 18, bx + 62, ey + 18);
        g.setColor(brush == 0 ? 0xFF263238 : 0xFFB0BEC5);
        g.fillRoundRect(bx - 18, ey - 16, bx + 62, ey + 16, 16);
        Ui.plainText(g, "Radierer", bx + 22, ey + 6, 15, Gfx.ALIGN_CENTER, 0xFFFFFFFF, true);
        float by = gridT + gh + 52;
        Ui.pill(g, ui, FILL, gridL, by, gridL + 200, by + 48, "Alles füllen", 0xFF1565C0, 0xFFFFFFFF, 20);
        Ui.pill(g, ui, CLEAR, gridL + 216, by, gridL + 416, by + 48, "Leeren", 0xFF90A4AE, 0xFFFFFFFF, 20);
        Ui.plainText(g, "Wische über das Raster, um zu malen. Das Muster bleibt darunter.", (l + r) / 2, by + 92, 16, Gfx.ALIGN_CENTER, 0xFF78909C, false);
    }

    private void partsTab(Gfx g, Design d, float l, float r) {
        String[] values = {Design.TIRES[d.tires], Design.RIMS[d.rims], Design.SPOILERS[d.spoiler], Design.ANTENNAS[d.antenna],
                Design.COLOR_NAMES[d.helmet], Design.GLOWS[d.glow], Design.FLAMES[d.flame], Design.LIGHTS[d.lights]};
        int[] colors = {0xFF455A64, 0xFF78909C, 0xFF1565C0, 0xFF6D4C41, Design.PALETTE[d.helmet], d.glow > 0
                ? M.darker(Design.GLOW_COLORS[d.glow], 0.25f) : 0xFF90A4AE, Design.FLAME_COLORS[d.flame][0], 0xFFF9A825};
        for (int i = 0; i < PART_NAMES.length; i++) {
            float y = 180 + i * 58;
            int col = colors[i];
            if (i == 4 && (d.helmet == 0 || d.helmet == 4 || d.helmet == 12)) col = M.darker(col, 0.35f);
            Ui.valueRow(g, ui, PART + i, l + 20, y, r - 20, y + 50, PART_NAMES[i], values[i], col);
        }
    }

    // ------------------------------------------------------------------ input

    private void changed() {
        Design d = design();
        d.touch();
        d.save(game.settings, game.settings.car);
        idle = 0;
    }

    void click(int id) {
        Settings st = game.settings;
        Design d = design();
        if (id == BACK) {
            st.save();
            if (backTo == Game.GARAGE) game.garage.open();
            game.show(backTo);
            return;
        }
        if (id == CAR_PREV || id == CAR_NEXT) {
            st.car = (st.car + (id == CAR_NEXT ? 1 : CarSpec.ALL.length - 1)) % CarSpec.ALL.length;
            st.save();
        } else if (id >= TAB && id < TAB + TABS.length) {
            tab = id - TAB;
        } else if (id >= SPECIAL && id < SPECIAL + Challenges.COUNT) {
            if (!SpecialDesigns.unlocked(st, id - SPECIAL)) return;
            SpecialDesigns.apply(game, id - SPECIAL);
            idle = 0;
        } else if (id >= PATTERN && id < PATTERN + Design.PATTERNS.length) {
            d.pattern = id - PATTERN;
            changed();
        } else if (id >= ACCENT && id < ACCENT + Design.PALETTE.length) {
            d.accent = id - ACCENT;
            changed();
        } else if (id == NUM_MINUS || id == NUM_PLUS) {
            d.number = (d.number + (id == NUM_PLUS ? 1 : 99)) % 100;
            changed();
        } else if (id == RANDOM) {
            d.randomize(new java.util.Random());
            changed();
        } else if (id >= BRUSH && id < BRUSH + Design.PALETTE.length) {
            brush = id - BRUSH + 1;
        } else if (id == ERASER) {
            brush = 0;
        } else if (id == FILL) {
            java.util.Arrays.fill(d.paint, (byte) Math.max(1, brush));
            changed();
        } else if (id == CLEAR) {
            java.util.Arrays.fill(d.paint, (byte) 0);
            changed();
        } else if (id >= PART && id < PART + PART_NAMES.length) {
            switch (id - PART) {
                case 0:
                    d.tires = (d.tires + 1) % Design.TIRES.length;
                    break;
                case 1:
                    d.rims = (d.rims + 1) % Design.RIMS.length;
                    break;
                case 2:
                    d.spoiler = (d.spoiler + 1) % Design.SPOILERS.length;
                    break;
                case 3:
                    d.antenna = (d.antenna + 1) % Design.ANTENNAS.length;
                    break;
                case 4:
                    d.helmet = (d.helmet + 1) % Design.PALETTE.length;
                    break;
                case 5:
                    d.glow = (d.glow + 1) % Design.GLOWS.length;
                    break;
                case 6:
                    d.flame = (d.flame + 1) % Design.FLAMES.length;
                    break;
                default:
                    d.lights = (d.lights + 1) % Design.LIGHTS.length;
                    break;
            }
            changed();
        } else if (id >= COLOR && id < COLOR + CarSpec.COLORS.length) {
            st.color = id - COLOR;
            st.save();
        }
        game.sfx(Sfx.CLICK, 0.8f);
    }

    /** Cell of the last painting point of the current stroke. */
    private int lastGX, lastGY;

    /**
     * Paints the cell under (x, y). Within a stroke (more) every cell on the line from the previous
     * point is painted too, so a quick swipe leaves no gaps. The painting lies on top of the pattern.
     */
    private boolean paintAt(float x, float y, boolean more) {
        if (tab != 1) return false;
        int gx = (int) Math.floor((x - gridL) / CELL), gy = (int) Math.floor((y - gridT) / CELL);
        if (!more) {
            if (gx < 0 || gy < 0 || gx >= Design.GW || gy >= Design.GH) return false;
            setCell(gx, gy);
        } else {
            int dx = gx - lastGX, dy = gy - lastGY, n = Math.max(Math.abs(dx), Math.abs(dy));
            for (int i = 1; i <= n; i++) setCell(lastGX + Math.round(dx * i / (float) n), lastGY + Math.round(dy * i / (float) n));
        }
        lastGX = gx;
        lastGY = gy;
        return true;
    }

    private void setCell(int gx, int gy) {
        if (gx < 0 || gy < 0 || gx >= Design.GW || gy >= Design.GH) return;
        Design d = design();
        byte v = (byte) brush;
        int i = gy * Design.GW + gx;
        if (d.paint[i] != v) {
            d.paint[i] = v;
            d.touch();
            dirty = true;
        }
    }

    void pointerDown(int id, float x, float y) {
        if (paintId < 0 && paintAt(x, y, false)) {
            paintId = id;
            return;
        }
        if (turnId < 0 && x > prevL && x < prevR && y > 180 && y < 560) {
            turnId = id;
            lastX = x;
            idle = 0;
        }
    }

    void pointerMove(int id, float x, float y) {
        if (id == paintId) {
            paintAt(x, y, true);
        } else if (id == turnId) {
            ang -= (x - lastX) * 0.012f;
            lastX = x;
            idle = 0;
        }
    }

    void pointerUp(int id, float x, float y) {
        if (id == paintId) {
            paintId = -1;
            if (dirty) {
                dirty = false;
                changed();
            }
        }
        if (id == turnId) turnId = -1;
    }

    void cancelPointers() {
        pointerUp(paintId, 0, 0);
        turnId = -1;
    }

    void key(int code) {
        switch (code) {
            case Game.KEY_LEFT:
                tab = (tab + TABS.length - 1) % TABS.length;
                break;
            case Game.KEY_RIGHT:
                tab = (tab + 1) % TABS.length;
                break;
            case Game.KEY_BACK:
                click(BACK);
                break;
            default:
                break;
        }
    }
}
