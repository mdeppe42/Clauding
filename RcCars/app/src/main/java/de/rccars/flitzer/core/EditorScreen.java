package de.rccars.flitzer.core;

/**
 * Track editor. First the list of the player's custom tracks (any number, each with a title; tracks saved
 * from other players are marked and can be driven or copied, not changed), then for one track a plan of
 * the garden with the circles the road winds around. Tap to add a circle, drag its middle to move it,
 * drag its rim to resize it; the panel switches the turning direction, the road width, the theme, how the
 * power-ups are placed (automatically or by tapping on the road), renames the track and starts a test drive.
 */
final class EditorScreen {
    private static final int BACK = 1, RENAME = 10, COPY = 11, THEME = 20, R_MINUS = 21, R_PLUS = 22, DIR = 23, REMOVE = 24,
            SAVE = 25, DELETE = 26, TEST = 27, WIDTH = 28, ITEMS = 29, NEW = 30, PAGE_PREV = 31, PAGE_NEXT = 32, ENTRY = 100;
    private static final int NONE = 0, MOVE = 1, RADIUS = 2, ADD = 3;
    /** Tracks on one page of the list. */
    private static final int PER_PAGE = 8;

    final Ui ui = new Ui();
    private final Game game;
    private float t;
    /** The list of tracks is shown (else the editor of one). */
    boolean listMode = true;
    private int page;
    /** The track being edited. */
    private TrackLib.Entry entry;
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
    /** A hint at the bottom of the plan (what cannot be done and why). */
    private String hint;
    private float hintT;
    private boolean hintOk;

    // world -> screen
    private float ox, oy, s;
    // dragging
    private int dragId = -1, dragMode = NONE;
    private float dragDx, dragDy, downX, downY;

    EditorScreen(Game game) {
        this.game = game;
    }

    void open() {
        listMode = true;
        ui.press(-1);
        TrackLib lib = game.settings.lib;
        TrackLib.Entry last = lib.byId(game.settings.getInt("editor_track", -1));
        page = last != null ? lib.indexOf(last) / PER_PAGE : 0;
        clampPage();
    }

    private int pages() {
        return Math.max(1, (game.settings.lib.size() + PER_PAGE - 1) / PER_PAGE);
    }

    private void clampPage() {
        page = M.clamp(page, 0, pages() - 1);
    }

    /** Opens a track of the library in the editor. */
    void edit(TrackLib.Entry e) {
        entry = e;
        Editor m = e.editor();
        model = m != null ? m : Editor.starter(0);
        selected = -1;
        changed = false;
        confirmT = 0;
        listMode = false;
        ui.press(-1);
        game.settings.putInt("editor_track", e.id);
        touch();
    }

    /** A track saved from somebody else: it can be driven and copied, not changed. */
    private boolean locked() {
        return entry != null && entry.foreign;
    }

    private void say(String s) {
        hint = s;
        hintT = 4f;
        hintOk = false;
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
        hintT = Math.max(0, hintT - dt);
        if (listMode || model == null) return;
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
        if (listMode || model == null) {
            list(g, vw);
            return;
        }
        Ui.text(g, "STRECKENEDITOR", 100, 64, 34, Gfx.ALIGN_LEFT, 0xFFFFD740);

        float right = vw - 300;
        float aw = right - 24, ah = Game.VH - 96 - 34;
        s = Math.min(aw / Editor.W, ah / Editor.H);
        ox = 16 + (aw - Editor.W * s) / 2;
        oy = 96;
        plan(g);
        String help = locked() ? "Strecke von " + entry.author + ": fahren und kopieren, nicht ändern"
                : model.autoItems ? "Tippen: Kreis setzen  ·  Mitte ziehen: verschieben  ·  Rand ziehen: Größe"
                : "Auf die Straße tippen: Power-up setzen oder entfernen  ·  daneben: Kreis setzen";
        if (hintT > 0) {
            float a = M.clamp(hintT * 2f, 0f, 1f), tw = g.textWidth(hint, 18, true) + 40, hx = ox + Editor.W * s / 2;
            g.setColor(M.alpha(hintOk ? 0xEE2E7D32 : 0xEEB71C1C, a));
            g.fillRoundRect(hx - tw / 2, Game.VH - 36, hx + tw / 2, Game.VH - 4, 16);
            Ui.plainText(g, hint, hx, Game.VH - 14, 18, Gfx.ALIGN_CENTER, M.alpha(0xFFFFFFFF, a), true);
        } else {
            Ui.plainText(g, help, ox + Editor.W * s / 2, Game.VH - 12, 16, Gfx.ALIGN_CENTER, 0xFF90A4AE, false);
        }
        panel(g, vw - 286, vw - 16);
    }

    // ------------------------------------------------------------------ the list of tracks

    private void list(Gfx g, float vw) {
        TrackLib lib = game.settings.lib;
        clampPage();
        float cx = vw / 2;
        Ui.text(g, "STRECKENEDITOR", cx, 64, 40, Gfx.ALIGN_CENTER, 0xFFFFD740);
        Ui.plainText(g, lib.size() == 0 ? "Noch keine eigene Strecke" : (lib.size() == 1 ? "1 Strecke" : lib.size() + " Strecken")
                + "  ·  antippen zum Bearbeiten", cx, 98, 18, Gfx.ALIGN_CENTER, 0xFFB0BEC5, true);
        float cw = 268, ch = 228, gap = 18;
        float x0 = cx - (cw * 4 + gap * 3) / 2, y0 = 120;
        if (lib.size() == 0) {
            Ui.panel(g, cx - 380, 200, cx + 380, 440, 0xE6F5F7FA);
            Ui.plainText(g, "Hier entstehen deine eigenen Strecken.", cx, 272, 24, Gfx.ALIGN_CENTER, 0xFF263238, true);
            Ui.plainText(g, "Tippe auf „Neue Strecke“, gib ihr einen Namen", cx, 318, 19, Gfx.ALIGN_CENTER, 0xFF546E7A, false);
            Ui.plainText(g, "und leg die Kurven fest. Es gibt keine Grenze.", cx, 346, 19, Gfx.ALIGN_CENTER, 0xFF546E7A, false);
            Ui.plainText(g, "Strecken anderer Spieler, die du im Mehrspieler", cx, 392, 16, Gfx.ALIGN_CENTER, 0xFF78909C, false);
            Ui.plainText(g, "speicherst, landen auch hier.", cx, 414, 16, Gfx.ALIGN_CENTER, 0xFF78909C, false);
        }
        for (int k = 0; k < PER_PAGE; k++) {
            int i = page * PER_PAGE + k;
            if (i >= lib.size()) break;
            TrackLib.Entry e = lib.get(i);
            float l = x0 + (k % 4) * (cw + gap), top = y0 + (k / 4) * (ch + gap);
            ui.add(ENTRY + i, l, top, l + cw, top + ch);
            boolean down = ui.pressed() == ENTRY + i;
            Ui.panel(g, l, top, l + cw, top + ch, down ? 0xFFDDE3EA : 0xF2F5F7FA);
            Editor m = e.editor();
            int theme = m != null ? m.theme : 0;
            TrackSketch.draw(g, e.layout, theme, l + 14, top + 12, l + cw - 14, top + 144);
            String title = e.title;
            float size = 21;
            while (size > 14 && g.textWidth(title, size, true) > cw - 28) size -= 1;
            Ui.plainText(g, title, l + 14, top + 172, size, Gfx.ALIGN_LEFT, 0xFF263238, true);
            float tw = Ui.ownerTag(g, e.foreign, e.author, l + 14, top + 204, 13, Gfx.ALIGN_LEFT);
            boolean ok = game.hasTrack(game.trackIndex(e));
            String sub = ok ? Editor.THEME_NAMES[theme] : "noch nicht fahrbar";
            Ui.plainText(g, sub, l + 24 + tw, top + 203, 15, Gfx.ALIGN_LEFT, ok ? 0xFF607D8B : 0xFFC62828, !ok);
        }
        float by = 610, bh = 64;
        if (pages() > 1) {
            Ui.arrowButton(g, ui, PAGE_PREV, cx - 470, by + bh / 2, 30, false);
            Ui.plainText(g, "Seite " + (page + 1) + "/" + pages(), cx - 410, by + 40, 20, Gfx.ALIGN_LEFT, 0xFFCFD8DC, true);
            Ui.arrowButton(g, ui, PAGE_NEXT, cx - 250, by + bh / 2, 30, true);
        }
        Ui.pill(g, ui, NEW, cx - 160, by, cx + 160, by + bh, "Neue Strecke", lib.full() ? 0xFFB0BEC5 : 0xFF43A047, 0xFFFFFFFF, 28);
        Ui.plainText(g, "Fertige Strecken stehen im Menü", cx + 330, by + 26, 15, Gfx.ALIGN_CENTER, 0xFF90A4AE, false);
        Ui.plainText(g, "nach den acht festen.", cx + 330, by + 46, 15, Gfx.ALIGN_CENTER, 0xFF90A4AE, false);
        if (hintT > 0) {
            float a = M.clamp(hintT * 2f, 0f, 1f), tw = g.textWidth(hint, 18, true) + 40;
            g.setColor(M.alpha(0xEEB71C1C, a));
            g.fillRoundRect(cx - tw / 2, 686, cx + tw / 2, 716, 15);
            Ui.plainText(g, hint, cx, 707, 18, Gfx.ALIGN_CENTER, M.alpha(0xFFFFFFFF, a), true);
        }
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
        // the track's title (tap to rename) and whose it is
        Ui.ownerTag(g, entry.foreign, entry.author, x1, 48, 13, Gfx.ALIGN_RIGHT);
        Ui.plainText(g, "Strecke", x0, 46, 16, Gfx.ALIGN_LEFT, 0xFF546E7A, true);
        if (!locked()) ui.add(RENAME, x0, 54, x1, 92);
        boolean rdown = ui.pressed() == RENAME;
        g.setColor(rdown ? 0x30000000 : 0x14000000);
        g.fillRoundRect(x0, 54, x1, 92, 19);
        String title = entry.title;
        float ts = 19;
        while (ts > 13 && g.textWidth(title, ts, true) > x1 - x0 - (locked() ? 24 : 60)) ts -= 1;
        Ui.plainText(g, title, x0 + 14, 80, ts, Gfx.ALIGN_LEFT, 0xFF263238, true);
        if (!locked()) Ui.pencil(g, x1 - 24, 73, 1f);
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
        if (locked()) Ui.pill(g, ui, COPY, x0, 504, x0 + hw, 546, "Kopie", 0xFF1565C0, 0xFFFFFFFF, 19);
        else Ui.pill(g, ui, SAVE, x0, 504, x0 + hw, 546, "Speichern", ok ? 0xFF1565C0 : off, 0xFFFFFFFF, 19);
        Ui.pill(g, ui, DELETE, x1 - hw, 504, x1, 546, confirmT > 0 ? "Sicher?" : "Löschen", confirmT > 0 ? 0xFFC62828 : 0xFF78909C,
                0xFFFFFFFF, 19);
        Ui.pill(g, ui, TEST, x0, 558, x1, 620, "Testfahrt", ok ? 0xFF43A047 : off, 0xFFFFFFFF, 30);
        if (locked()) {
            Ui.plainText(g, "Fremde Strecke: zum Ändern", cx, 660, 14, Gfx.ALIGN_CENTER, 0xFF78909C, false);
            Ui.plainText(g, "eine eigene Kopie anlegen.", cx, 680, 14, Gfx.ALIGN_CENTER, 0xFF78909C, false);
        } else {
            Ui.plainText(g, "Gespeicherte Strecken stehen", cx, 660, 14, Gfx.ALIGN_CENTER, 0xFF78909C, false);
            Ui.plainText(g, "im Menü nach den acht festen.", cx, 680, 14, Gfx.ALIGN_CENTER, 0xFF78909C, false);
        }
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
        if (id == BACK) {
            back();
            return;
        }
        if (listMode || model == null) {
            listClick(id);
            return;
        }
        boolean sel = selected >= 0 && selected < model.circles.size();
        if (locked() && id >= THEME && id <= ITEMS && id != SAVE && id != DELETE && id != TEST) {
            deny();
            say("Fremde Strecke: tippe auf „Kopie“, um sie zu ändern.");
            return;
        }
        switch (id) {
            case RENAME:
                rename();
                return;
            case COPY:
                copy();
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
                game.deleteCustom(entry);
                entry = null;
                model = null;
                listMode = true;
                clampPage();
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
                if (!game.hasTrack(game.trackIndex(entry))) {
                    deny();
                    return;
                }
                game.startTestDrive(entry);
                return;
            default:
                break;
        }
        game.sfx(Sfx.CLICK, 0.8f);
    }

    private void listClick(int id) {
        TrackLib lib = game.settings.lib;
        if (id == NEW) {
            newTrack();
            return;
        } else if (id == PAGE_PREV) {
            page = (page + pages() - 1) % pages();
        } else if (id == PAGE_NEXT) {
            page = (page + 1) % pages();
        } else if (id >= ENTRY && id - ENTRY < lib.size()) {
            edit(lib.get(id - ENTRY));
        } else {
            return;
        }
        game.sfx(Sfx.CLICK, 0.8f);
    }

    /** Asks for a title and opens a new track (a simple oval to start from). */
    private void newTrack() {
        final TrackLib lib = game.settings.lib;
        if (lib.full()) {
            deny();
            say("Die Liste ist voll (" + TrackLib.MAX + " Strecken). Lösche zuerst eine.");
            return;
        }
        game.sfx(Sfx.CLICK, 0.8f);
        game.platform.askText("Neue Strecke", "Wie soll die Strecke heißen?", lib.freeTitle("Meine Strecke"),
                new Platform.TextReply() {
                    @Override
                    public void text(String v) {
                        if (v == null) return;
                        String title = lib.freeTitle(v);
                        Editor start = Editor.starter(lib.size() % Editor.THEME_NAMES.length);
                        TrackLib.Entry e = lib.add(title, game.net.playerName(), false, start.encode());
                        if (e == null) return;
                        game.customChanged(e, true);
                        page = lib.indexOf(e) / PER_PAGE;
                        edit(e);
                    }
                });
    }

    private void rename() {
        if (locked() || entry == null) return;
        game.sfx(Sfx.CLICK, 0.8f);
        final TrackLib.Entry e = entry;
        game.platform.askText("Strecke umbenennen", "Neuer Titel (höchstens " + de.rccars.flitzer.core.net.Proto.MAX_TITLE
                + " Zeichen)", e.title, new Platform.TextReply() {
            @Override
            public void text(String v) {
                if (v == null || v.trim().length() == 0) return;
                String title = de.rccars.flitzer.core.net.Proto.cleanTitle(v);
                TrackLib lib = game.settings.lib;
                if (lib.titleUsed(title, e)) title = lib.freeTitle(title);
                e.title = title;
                lib.save(e);
                game.customChanged(e, false);
            }
        });
    }

    /** A foreign track becomes an own copy that can be changed. */
    private void copy() {
        TrackLib lib = game.settings.lib;
        if (entry == null) return;
        if (lib.full()) {
            deny();
            say("Die Liste ist voll. Lösche zuerst eine Strecke.");
            return;
        }
        TrackLib.Entry e = lib.add(lib.freeTitle(entry.title + " Kopie"), game.net.playerName(), false, entry.layout);
        if (e == null) return;
        game.customChanged(e, true);
        game.sfx(Sfx.GOT, 0.7f);
        edit(e);
        say("Kopie angelegt: jetzt kannst du sie ändern.");
        hintOk = true;
    }

    private void deny() {
        flashT = 0.8f;
        game.sfx(Sfx.BUMP, 0.5f);
    }

    /** Stores the layout; the menu's track list is rebuilt when the track changed. */
    private void save(boolean feedback) {
        if (locked() || entry == null) return;
        String layout = model.encode();
        boolean differs = !layout.equals(entry.layout);
        entry.layout = layout;
        game.settings.lib.save(entry);
        if (differs) game.customChanged(entry, true);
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
        if (code == Game.KEY_ENTER) click(listMode ? NEW : TEST);
    }

    void back() {
        game.sfx(Sfx.CLICK, 0.8f);
        if (!listMode && model != null) {
            saveIfChanged();
            listMode = true;
            ui.press(-1);
            clampPage();
            return;
        }
        game.show(Game.MENU);
    }

    private float wx(float x) {
        return (x - ox) / s;
    }

    private float wy(float y) {
        return (y - oy) / s;
    }

    void pointerDown(int id, float x, float y) {
        if (listMode || model == null || locked() || dragId >= 0 || s <= 0) return;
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
        if (listMode || model == null || id != dragId || selected < 0 || selected >= model.circles.size()) return;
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
