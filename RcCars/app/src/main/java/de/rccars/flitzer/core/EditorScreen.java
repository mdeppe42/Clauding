package de.rccars.flitzer.core;

/**
 * Track editor: a plan of the garden with the circles the road winds around. Tap to add a circle,
 * drag its middle to move it, drag its rim to resize it; the panel switches the turning direction,
 * the road width, the theme, how the power-ups are placed (automatically or by tapping on the road)
 * and the save slot, and starts a test drive.
 */
final class EditorScreen {
    private static final int BACK = 1, SLOT = 10, THEME = 20, R_MINUS = 21, R_PLUS = 22, DIR = 23, REMOVE = 24, SAVE = 25,
            DELETE = 26, TEST = 27, WIDTH = 28, ITEMS = 29;
    private static final int NONE = 0, MOVE = 1, RADIUS = 2, ADD = 3;

    final Ui ui = new Ui();
    private final Game game;
    private float t;
    private int slot;
    private Editor model;
    private int selected = -1;
    private boolean changed;
    private float[] ctrl;
    /** Centerline with widths, road edges (left then right reversed) for drawing, power-up spots. */
    private Path path;
    private float[] band, bandEdge, bandShadow;
    private java.util.ArrayList<float[]> spots = new java.util.ArrayList<float[]>();
    private String problem;
    private boolean dirty = true;
    private float validateT;
    private float confirmT, flashT, savedT;

    // world -> screen
    private float ox, oy, s;
    // dragging
    private int dragId = -1, dragMode = NONE;
    private float dragDx, dragDy, downX, downY;

    EditorScreen(Game game) {
        this.game = game;
    }

    void open() {
        slot = M.clamp(game.settings.getInt("editor_slot", 0), 0, Editor.SLOTS - 1);
        loadSlot();
    }

    private void loadSlot() {
        Editor e = Editor.load(game.settings, slot);
        model = e != null ? e : Editor.starter(slot % Editor.THEME_NAMES.length);
        selected = -1;
        changed = false;
        confirmT = 0;
        touch();
    }

    private void touch() {
        dirty = true;
        ctrl = null;
    }

    /** Rebuilds the drawing data of the road after a change. */
    private void rebuild() {
        ctrl = model.ctrl();
        path = model.path(ctrl, 0);
        band = band(path, 0);
        bandEdge = band(path, 6);
        bandShadow = band(path, 13);
        spots = model.itemSpots(path);
    }

    private static float[] band(Path p, float extra) {
        int n = p.n;
        float[] b = new float[(n + 1) * 4];
        int k = 0;
        for (int i = 0; i <= n; i++) {
            int j = i % n;
            float w = p.w[j] + extra;
            b[k++] = p.offX(j, -w);
            b[k++] = p.offY(j, -w);
        }
        for (int i = n; i >= 0; i--) {
            int j = i % n;
            float w = p.w[j] + extra;
            b[k++] = p.offX(j, w);
            b[k++] = p.offY(j, w);
        }
        return b;
    }

    private void edited() {
        changed = true;
        touch();
    }

    void update(float dt) {
        t += dt;
        validateT -= dt;
        confirmT = Math.max(0, confirmT - dt);
        flashT = Math.max(0, flashT - dt);
        savedT = Math.max(0, savedT - dt);
        if (dirty && validateT <= 0) {
            problem = model.validate();
            dirty = false;
            validateT = 0.12f;
        }
        if (ctrl == null) rebuild();
    }

    // ------------------------------------------------------------------ drawing

    void render(Gfx g) {
        ui.beginFrame();
        float vw = game.vw;
        g.setColor(0xFF1B2333);
        g.fillRect(0, 0, vw, Game.VH);
        Ui.backButton(g, ui, BACK);
        Ui.text(g, "STRECKENEDITOR", 100, 64, 34, Gfx.ALIGN_LEFT, 0xFFFFD740);

        float right = vw - 300;
        float aw = right - 24, ah = Game.VH - 96 - 34;
        s = Math.min(aw / Editor.W, ah / Editor.H);
        ox = 16 + (aw - Editor.W * s) / 2;
        oy = 96;
        plan(g);
        String help = model.autoItems ? "Tippen: Kreis setzen  ·  Mitte ziehen: verschieben  ·  Rand ziehen: Größe"
                : "Auf die Straße tippen: Power-up setzen oder entfernen  ·  daneben: Kreis setzen";
        Ui.plainText(g, help, ox + Editor.W * s / 2, Game.VH - 12, 16, Gfx.ALIGN_CENTER, 0xFF90A4AE, false);
        panel(g, vw - 286, vw - 16);
    }

    private void plan(Gfx g) {
        Theme th = Theme.of(model.theme);
        g.save();
        g.translate(ox, oy);
        g.scale(s, s);
        g.setColor(0x66000000);
        g.fillRoundRect(10 / s, 14 / s, Editor.W + 10 / s, Editor.H + 14 / s, 12 / s);
        g.setColor(th.g2);
        g.fillRect(0, 0, Editor.W, Editor.H);
        g.setColor(M.withAlpha(th.g1, 60));
        for (float x = 150; x < Editor.W; x += 150) g.fillRect(x - 1 / s, 0, x + 1 / s, Editor.H);
        for (float y = 150; y < Editor.H; y += 150) g.fillRect(0, y - 1 / s, Editor.W, y + 1 / s);
        g.setColor(th.border1);
        float b = Track.WALL;
        g.fillRect(0, 0, Editor.W, b);
        g.fillRect(0, Editor.H - b, Editor.W, Editor.H);
        g.fillRect(0, 0, b, Editor.H);
        g.fillRect(Editor.W - b, 0, Editor.W, Editor.H);

        float[] c = ctrl;
        if (c != null && c.length >= 6 && band != null) {
            int n = c.length / 2;
            g.setColor(0x40000000);
            g.fillPoly(bandShadow, bandShadow.length / 2);
            g.setColor(th.rEdge);
            g.fillPoly(bandEdge, bandEdge.length / 2);
            g.setColor(th.r2);
            g.fillPoly(band, band.length / 2);
            arrows(g, c, n);
            if (problem == null) startLine(g);
            // power-ups
            for (int i = 0; i < spots.size(); i++) {
                float[] it = spots.get(i);
                float pr = 15 / s;
                g.setColor(0x66000000);
                g.fillCircle(it[0] + 2 / s, it[1] + 3 / s, pr);
                g.setColor(model.autoItems ? 0xCCFFB300 : 0xFFFFB300);
                g.fillCircle(it[0], it[1], pr);
                g.setColor(0xFFFFFFFF);
                g.setStrokeWidth(2.5f / s);
                g.strokeCircle(it[0], it[1], pr);
                g.text("?", it[0], it[1] + 7 / s, 19 / s, Gfx.ALIGN_CENTER, true);
            }
            if (!model.autoItems) {
                // hand-set spots that are no longer on the road
                for (int i = 0; i < model.items.size(); i++) {
                    float[] it = model.items.get(i);
                    if (model.onRoad(path, it[0], it[1])) continue;
                    g.setColor(0xAAE53935);
                    g.fillCircle(it[0], it[1], 12 / s);
                }
            }
        }
        // circles
        for (int i = 0; i < model.circles.size(); i++) {
            float[] ci = model.circles.get(i);
            boolean sel = i == selected;
            int col = ci[2] > 0 ? 0xFF42A5F5 : 0xFFFFA726;
            float r = Math.abs(ci[2]);
            g.setColor(sel ? 0xFFFFFFFF : M.withAlpha(col, 200));
            g.setStrokeWidth((sel ? 4f : 2.5f) / s);
            g.strokeCircle(ci[0], ci[1], r);
            float hr = 17 / s;
            g.setColor(0x55000000);
            g.fillCircle(ci[0] + 2 / s, ci[1] + 3 / s, hr);
            g.setColor(col);
            g.fillCircle(ci[0], ci[1], hr);
            if (sel) {
                g.setColor(0xFFFFFFFF);
                g.setStrokeWidth(3 / s);
                g.strokeCircle(ci[0], ci[1], hr + 3 / s);
                // rim handle
                float hx = ci[0] + r * 0.7071f, hy = ci[1] - r * 0.7071f;
                g.setColor(0xFFFFFFFF);
                g.fillCircle(hx, hy, 9 / s);
                g.setColor(col);
                g.fillCircle(hx, hy, 6 / s);
            }
            g.setColor(0xFFFFFFFF);
            g.text(ci[2] > 0 ? "R" : "L", ci[0], ci[1] + 7 / s, 19 / s, Gfx.ALIGN_CENTER, true);
        }
        if (problem != null && !Float.isNaN(model.problemX)) {
            float p = 0.5f + 0.5f * M.sin(t * 7f);
            g.setColor(M.alpha(0xFFFF1744, 0.35f + 0.4f * p));
            g.setStrokeWidth(6 / s);
            g.strokeCircle(model.problemX, model.problemY, (40 + 14 * p) / s);
        }
        g.restore();
    }

    private static final float[] TRI = new float[6];

    /** Chevrons showing the driving direction. */
    private void arrows(Gfx g, float[] c, int n) {
        float acc = 0;
        g.setColor(0xCCFFFFFF);
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float dx = c[j * 2] - c[i * 2], dy = c[j * 2 + 1] - c[i * 2 + 1];
            float l = M.len(dx, dy);
            acc += l;
            if (acc < 360 || l < 1e-3f) continue;
            acc = 0;
            float ux = dx / l, uy = dy / l, x = c[i * 2], y = c[i * 2 + 1];
            float a = 26;
            TRI[0] = x + ux * a;
            TRI[1] = y + uy * a;
            TRI[2] = x - ux * a * 0.6f - uy * a * 0.8f;
            TRI[3] = y - uy * a * 0.6f + ux * a * 0.8f;
            TRI[4] = x - ux * a * 0.6f + uy * a * 0.8f;
            TRI[5] = y - uy * a * 0.6f - ux * a * 0.8f;
            g.fillPoly(TRI, 3);
        }
    }

    private void startLine(Gfx g) {
        // the start sits on the longest straight; show it as a checkered band
        int best = -1;
        float bl = -1;
        for (int i = 0; i < model.circles.size(); i++) {
            float l = model.straight(i)[4];
            if (l > bl) {
                bl = l;
                best = i;
            }
        }
        if (best < 0) return;
        float[] st = model.straight(best);
        float at = Math.min(st[4] - 40, Math.max(410, st[4] * 0.62f)) / Math.max(1, st[4]);
        float x = st[0] + (st[2] - st[0]) * at, y = st[1] + (st[3] - st[1]) * at;
        float ux = (st[2] - st[0]) / st[4], uy = (st[3] - st[1]) / st[4];
        float nx = -uy, ny = ux;
        int cells = 8;
        float cw = Editor.HW * 2 / cells, depth = 14;
        for (int row = 0; row < 2; row++) {
            for (int k = 0; k < cells; k++) {
                float a = -Editor.HW + k * cw, d0 = row * depth - depth;
                g.setColor(((k + row) & 1) == 0 ? 0xFFFFFFFF : 0xFF111111);
                Q[0] = x + nx * a + ux * d0;
                Q[1] = y + ny * a + uy * d0;
                Q[2] = x + nx * (a + cw) + ux * d0;
                Q[3] = y + ny * (a + cw) + uy * d0;
                Q[4] = x + nx * (a + cw) + ux * (d0 + depth);
                Q[5] = y + ny * (a + cw) + uy * (d0 + depth);
                Q[6] = x + nx * a + ux * (d0 + depth);
                Q[7] = y + ny * a + uy * (d0 + depth);
                g.fillPoly(Q, 4);
            }
        }
    }

    private static final float[] Q = new float[8];

    private void panel(Gfx g, float l, float r) {
        Ui.panel(g, l, 22, r, 704, 0xE6F5F7FA);
        float cx = (l + r) / 2, x0 = l + 14, x1 = r - 14;
        int dark = 0xFF37474F, off = 0xFFB0BEC5;
        Ui.plainText(g, "Speicherplatz", x0, 46, 16, Gfx.ALIGN_LEFT, 0xFF546E7A, true);
        float pw = (x1 - x0 - 16) / 3;
        for (int i = 0; i < Editor.SLOTS; i++) {
            float pl = x0 + i * (pw + 8);
            boolean has = game.hasTrack(TrackDefs.count() + i);
            Ui.pill(g, ui, SLOT + i, pl, 54, pl + pw, 92, String.valueOf(i + 1), i == slot ? 0xFF00897B : (has ? 0xFF607D8B : 0xFFB0BEC5),
                    0xFFFFFFFF, 20);
            if (has) {
                g.setColor(0xFFFFD740);
                g.fillCircle(pl + pw - 14, 66, 4.5f);
            }
        }
        Ui.plainText(g, "Thema", x0, 116, 16, Gfx.ALIGN_LEFT, 0xFF546E7A, true);
        Ui.pill(g, ui, THEME, x0, 124, x1, 162, Editor.THEME_NAMES[model.theme], dark, 0xFFFFFFFF, 19);

        boolean sel = selected >= 0 && selected < model.circles.size();
        Ui.plainText(g, sel ? "Kreis " + (selected + 1) : "Kreis antippen", x0, 188, 16, Gfx.ALIGN_LEFT,
                0xFF546E7A, true);
        float hw = (x1 - x0 - 8) / 2;
        int c1 = sel ? dark : off;
        Ui.pill(g, ui, R_MINUS, x0, 196, x0 + hw, 234, "Kleiner", c1, 0xFFFFFFFF, 18);
        Ui.pill(g, ui, R_PLUS, x1 - hw, 196, x1, 234, "Größer", c1, 0xFFFFFFFF, 18);
        String dir = sel ? (model.circles.get(selected)[2] > 0 ? "Rechts" : "Links") : "Richtung";
        int dc = sel ? (model.circles.get(selected)[2] > 0 ? 0xFF1E88E5 : 0xFFEF6C00) : off;
        Ui.pill(g, ui, DIR, x0, 242, x0 + hw, 280, dir, dc, 0xFFFFFFFF, 18);
        String wn = sel ? Editor.WIDTH_NAMES[model.widthStep(selected)] : "Breite";
        int wc = sel ? new int[]{0xFF8E24AA, 0xFF546E7A, 0xFF00897B}[model.widthStep(selected)] : off;
        Ui.pill(g, ui, WIDTH, x1 - hw, 242, x1, 280, wn, wc, 0xFFFFFFFF, 18);
        boolean canRemove = sel && model.circles.size() > Editor.MIN_CIRCLES;
        Ui.pill(g, ui, REMOVE, x0, 288, x1, 326, "Kreis entfernen", canRemove ? 0xFF8D6E63 : off, 0xFFFFFFFF, 18);

        Ui.plainText(g, "Power-ups", x0, 352, 16, Gfx.ALIGN_LEFT, 0xFF546E7A, true);
        String im = model.autoItems ? "Automatisch" : "Von Hand (" + model.items.size() + ")";
        Ui.pill(g, ui, ITEMS, x0, 360, x1, 398, im, model.autoItems ? 0xFFFF8F00 : 0xFF6D4C41, 0xFFFFFFFF, 18);

        // status
        float sy = 410;
        boolean ok = problem == null;
        int box = ok ? 0x2243A047 : (flashT > 0 && (int) (flashT * 8) % 2 == 0 ? 0x55E53935 : 0x22E53935);
        g.setColor(box);
        g.fillRoundRect(x0, sy, x1, sy + 82, 14);
        if (ok) {
            Ui.plainText(g, "Fahrbereit", cx, sy + 28, 21, Gfx.ALIGN_CENTER, 0xFF2E7D32, true);
            Ui.plainText(g, "Rundenlänge: " + Math.round(model.lapLength * 0.008f) + " m", cx, sy + 52, 15,
                    Gfx.ALIGN_CENTER, 0xFF455A64, false);
            String st = savedT > 0 ? "Gespeichert" : (changed ? "Noch nicht gespeichert" : "");
            Ui.plainText(g, st, cx, sy + 72, 15, Gfx.ALIGN_CENTER, 0xFF00897B, true);
        } else {
            Ui.plainText(g, "Noch nicht fahrbar", cx, sy + 28, 20, Gfx.ALIGN_CENTER, 0xFFC62828, true);
            wrap(g, problem, cx, sy + 52, 16, 0xFF455A64);
        }
        Ui.pill(g, ui, SAVE, x0, 504, x0 + hw, 546, "Speichern", ok ? 0xFF1565C0 : off, 0xFFFFFFFF, 19);
        Ui.pill(g, ui, DELETE, x1 - hw, 504, x1, 546, confirmT > 0 ? "Sicher?" : "Löschen", confirmT > 0 ? 0xFFC62828 : 0xFF78909C,
                0xFFFFFFFF, 19);
        Ui.pill(g, ui, TEST, x0, 558, x1, 620, "Testfahrt", ok ? 0xFF43A047 : off, 0xFFFFFFFF, 30);
        Ui.plainText(g, "Gespeicherte Strecken stehen", cx, 660, 14, Gfx.ALIGN_CENTER, 0xFF78909C, false);
        Ui.plainText(g, "im Menü nach den acht festen.", cx, 680, 14, Gfx.ALIGN_CENTER, 0xFF78909C, false);
    }

    /** Draws a message on up to two lines. */
    private static void wrap(Gfx g, String s, float cx, float y, float size, int color) {
        if (s.length() <= 26) {
            Ui.plainText(g, s, cx, y, size, Gfx.ALIGN_CENTER, color, false);
            return;
        }
        int cut = s.lastIndexOf(' ', 26);
        if (cut < 0) cut = 26;
        Ui.plainText(g, s.substring(0, cut), cx, y, size, Gfx.ALIGN_CENTER, color, false);
        Ui.plainText(g, s.substring(cut).trim(), cx, y + size + 4, size, Gfx.ALIGN_CENTER, color, false);
    }

    // ------------------------------------------------------------------ input

    void click(int id) {
        Settings st = game.settings;
        boolean sel = selected >= 0 && selected < model.circles.size();
        switch (id) {
            case BACK:
                back();
                return;
            case THEME:
                model.theme = (model.theme + 1) % Editor.THEME_NAMES.length;
                edited();
                break;
            case R_MINUS:
            case R_PLUS:
                if (!sel) {
                    deny();
                    return;
                }
                float[] c = model.circles.get(selected);
                float r = M.clamp(Math.abs(c[2]) + (id == R_PLUS ? 20 : -20), Editor.MIN_R, Editor.MAX_R);
                c[2] = c[2] < 0 ? -r : r;
                edited();
                break;
            case DIR:
                if (!sel) {
                    deny();
                    return;
                }
                model.circles.get(selected)[2] *= -1;
                edited();
                break;
            case WIDTH: {
                if (!sel) {
                    deny();
                    return;
                }
                int k = (model.widthStep(selected) + 1) % Editor.WIDTHS.length;
                model.circles.get(selected)[3] = Editor.WIDTHS[k];
                edited();
                break;
            }
            case ITEMS:
                model.autoItems = !model.autoItems;
                if (!model.autoItems && model.items.isEmpty() && path != null) {
                    // start from the automatic spots, so there is something to move around
                    java.util.ArrayList<float[]> auto = new Editor().itemSpotsOf(model, path);
                    for (int i = 0; i < auto.size(); i++) model.items.add(auto.get(i).clone());
                }
                edited();
                break;
            case REMOVE:
                if (!sel || model.circles.size() <= Editor.MIN_CIRCLES) {
                    deny();
                    return;
                }
                model.circles.remove(selected);
                selected = -1;
                edited();
                break;
            case SAVE:
                if (problem != null || dirty) {
                    if (dirty) problem = model.validate();
                    if (problem != null) {
                        deny();
                        return;
                    }
                }
                save(true);
                break;
            case DELETE:
                if (confirmT <= 0) {
                    confirmT = 3f;
                    break;
                }
                confirmT = 0;
                Editor.delete(st, slot);
                game.customChanged(slot);
                model = Editor.starter(model.theme);
                selected = -1;
                changed = false;
                touch();
                break;
            case TEST:
                if (dirty) {
                    problem = model.validate();
                    dirty = false;
                }
                if (problem != null) {
                    deny();
                    return;
                }
                save(false);
                game.startTestDrive(slot);
                return;
            default:
                if (id >= SLOT && id < SLOT + Editor.SLOTS) {
                    if (id - SLOT == slot) break;
                    saveIfChanged();
                    slot = id - SLOT;
                    st.putInt("editor_slot", slot);
                    loadSlot();
                }
                break;
        }
        game.sfx(Sfx.CLICK, 0.8f);
    }

    private void deny() {
        flashT = 0.8f;
        game.sfx(Sfx.BUMP, 0.5f);
    }

    /** Stores the layout; the menu's track list is rebuilt when a drivable track changed. */
    private void save(boolean feedback) {
        String old = game.settings.getString("editor_" + slot, "");
        model.save(game.settings, slot);
        boolean differs = !old.equals(model.encode());
        if (differs || !game.hasTrack(TrackDefs.count() + slot)) game.customChanged(slot);
        changed = false;
        if (feedback) {
            savedT = 2f;
            game.sfx(Sfx.GOT, 0.7f);
        }
    }

    private void saveIfChanged() {
        if (changed) save(false);
    }

    void key(int code) {
        if (code == Game.KEY_ENTER) click(TEST);
    }

    void back() {
        saveIfChanged();
        game.show(Game.MENU);
        game.sfx(Sfx.CLICK, 0.8f);
    }

    private float wx(float x) {
        return (x - ox) / s;
    }

    private float wy(float y) {
        return (y - oy) / s;
    }

    void pointerDown(int id, float x, float y) {
        if (dragId >= 0 || s <= 0) return;
        float px = wx(x), py = wy(y);
        if (px < -40 / s || py < -40 / s || px > Editor.W + 40 / s || py > Editor.H + 40 / s) return;
        dragId = id;
        downX = x;
        downY = y;
        dragMode = ADD;
        // handles first (the selected circle's rim handle, then centers), then rims
        if (selected >= 0 && selected < model.circles.size()) {
            float[] c = model.circles.get(selected);
            float r = Math.abs(c[2]);
            if (M.len(px - (c[0] + r * 0.7071f), py - (c[1] - r * 0.7071f)) < 26 / s) {
                dragMode = RADIUS;
                return;
            }
        }
        for (int i = model.circles.size() - 1; i >= 0; i--) {
            float[] c = model.circles.get(i);
            if (M.len(px - c[0], py - c[1]) < 30 / s) {
                selected = i;
                dragMode = MOVE;
                dragDx = c[0] - px;
                dragDy = c[1] - py;
                return;
            }
        }
        for (int i = model.circles.size() - 1; i >= 0; i--) {
            float[] c = model.circles.get(i);
            if (Math.abs(M.len(px - c[0], py - c[1]) - Math.abs(c[2])) < 16 / s) {
                selected = i;
                dragMode = RADIUS;
                return;
            }
        }
    }

    void pointerMove(int id, float x, float y) {
        if (id != dragId || selected < 0 || selected >= model.circles.size()) return;
        float px = wx(x), py = wy(y);
        float[] c = model.circles.get(selected);
        if (dragMode == MOVE) {
            c[0] = M.clamp(px + dragDx, 0, Editor.W);
            c[1] = M.clamp(py + dragDy, 0, Editor.H);
            edited();
        } else if (dragMode == RADIUS) {
            float r = M.clamp(M.len(px - c[0], py - c[1]), Editor.MIN_R, Editor.MAX_R);
            c[2] = c[2] < 0 ? -r : r;
            edited();
        }
    }

    void pointerUp(int id, float x, float y) {
        if (id != dragId) return;
        dragId = -1;
        int mode = dragMode;
        dragMode = NONE;
        if (mode != ADD || M.len(x - downX, y - downY) > 14) return;
        float px = wx(x), py = wy(y);
        if (px < 0 || py < 0 || px > Editor.W || py > Editor.H) {
            selected = -1;
            return;
        }
        if (!model.autoItems && path != null) {
            // power-ups by hand: a tap on a spot removes it, a tap on the road adds one
            int hit = model.itemNear(px, py, 28 / s);
            if (hit >= 0) {
                model.items.remove(hit);
                edited();
                game.sfx(Sfx.CLICK, 0.8f);
                return;
            }
            if (model.onRoad(path, px, py)) {
                if (model.items.size() >= Editor.MAX_ITEMS) {
                    deny();
                    return;
                }
                model.items.add(new float[]{px, py});
                edited();
                game.sfx(Sfx.GOT, 0.6f);
                return;
            }
        }
        if (selected >= 0) {
            // first tap on empty ground only deselects
            selected = -1;
            return;
        }
        if (model.circles.size() >= Editor.MAX_CIRCLES) {
            deny();
            return;
        }
        selected = model.insert(px, py);
        edited();
        game.sfx(Sfx.CLICK, 0.8f);
    }

    void cancelPointers() {
        dragId = -1;
        dragMode = NONE;
    }
}
