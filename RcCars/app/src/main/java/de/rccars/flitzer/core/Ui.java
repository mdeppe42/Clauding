package de.rccars.flitzer.core;

import java.util.ArrayList;

/** Simple immediate-mode UI helpers: buttons registered per frame, shadowed text, panels. */
public final class Ui {
    public static final class Button {
        public int id;
        public float l, t, r, b;

        boolean contains(float x, float y) {
            return x >= l && x <= r && y >= t && y <= b;
        }
    }

    private final ArrayList<Button> buttons = new ArrayList<Button>();
    private final ArrayList<Button> pool = new ArrayList<Button>();
    private int pressedId = -1;

    public void beginFrame() {
        pool.addAll(buttons);
        buttons.clear();
    }

    /** Where the screen draws its buttons: shifted by (ox, oy) and scaled by k (a screen drawn smaller to fit). */
    public float ox, oy, k = 1f;

    public Button add(int id, float l, float t, float r, float b) {
        Button bt = pool.isEmpty() ? new Button() : pool.remove(pool.size() - 1);
        bt.id = id;
        bt.l = ox + l * k;
        bt.t = oy + t * k;
        bt.r = ox + r * k;
        bt.b = oy + b * k;
        buttons.add(bt);
        return bt;
    }

    public int hit(float x, float y) {
        // a button that is really under the finger wins over the generous margin of a neighbour
        for (int i = buttons.size() - 1; i >= 0; i--) {
            Button bt = buttons.get(i);
            if (bt.contains(x, y)) return bt.id;
        }
        int best = -1;
        float bestD = 1e9f;
        for (int i = buttons.size() - 1; i >= 0; i--) {
            Button bt = buttons.get(i);
            float dx = Math.max(0, Math.max(bt.l - x, x - bt.r)), dy = Math.max(0, Math.max(bt.t - y, y - bt.b));
            float d = Math.max(dx, dy);
            if (d <= 8 && d < bestD) {
                bestD = d;
                best = bt.id;
            }
        }
        return best;
    }

    public void press(int id) {
        pressedId = id;
    }

    public int pressed() {
        return pressedId;
    }

    // ---------------------------------------------------------------- drawing helpers

    public static void text(Gfx g, String s, float x, float y, float size, int align, int color) {
        g.setColor(0x99000000);
        g.text(s, x + size * 0.05f + 1, y + size * 0.06f + 1, size, align, true);
        g.setColor(color);
        g.text(s, x, y, size, align, true);
    }

    public static void plainText(Gfx g, String s, float x, float y, float size, int align, int color, boolean bold) {
        g.setColor(color);
        g.text(s, x, y, size, align, bold);
    }

    /** Colours of the tag that says whose a custom track is. */
    public static final int OWN_TAG = 0xFF00897B, FOREIGN_TAG = 0xFFEF6C00;

    /**
     * A small tag for a custom track: "EIGENE" (green) or "VON <author>" (orange); nothing for a built-in
     * one. Drawn with its left end at x (or its right end with align right); returns its width.
     */
    public static float ownerTag(Gfx g, TrackDef td, float x, float y, float size, int align) {
        if (td == null || !td.custom) return 0;
        return ownerTag(g, td.foreign, td.author, x, y, size, align);
    }

    private static String ownerText(boolean foreign, String author) {
        return foreign ? "VON " + (author == null || author.length() == 0 ? "?" : author).toUpperCase() : "EIGENE";
    }

    /** Width of {@link #ownerTag}. */
    public static float ownerTagWidth(Gfx g, boolean foreign, String author, float size) {
        return g.textWidth(ownerText(foreign, author), size, true) + size * 1.3f;
    }

    public static float ownerTag(Gfx g, boolean foreign, String author, float x, float y, float size, int align) {
        String s = ownerText(foreign, author);
        float w = ownerTagWidth(g, foreign, author, size), h = size * 1.45f;
        float l = align == Gfx.ALIGN_RIGHT ? x - w : (align == Gfx.ALIGN_CENTER ? x - w / 2 : x);
        g.setColor(foreign ? FOREIGN_TAG : OWN_TAG);
        g.fillRoundRect(l, y - h * 0.78f, l + w, y + h * 0.22f, h / 2);
        g.setColor(0xFFFFFFFF);
        g.text(s, l + w / 2, y - h * 0.28f + size * 0.36f, size, Gfx.ALIGN_CENTER, true);
        return w;
    }

    public static void panel(Gfx g, float l, float t, float r, float b, int color) {
        g.setColor(0x40000000);
        g.fillRoundRect(l + 4, t + 6, r + 4, b + 6, 22);
        g.setColor(color);
        g.fillRoundRect(l, t, r, b, 22);
    }

    public static void pill(Gfx g, Ui ui, int id, float l, float t, float r, float b, String label, int color, int textColor, float size) {
        ui.add(id, l, t, r, b);
        boolean down = ui.pressedId == id;
        float o = down ? 3 : 0;
        float rad = (b - t) / 2f;
        g.setColor(0x50000000);
        g.fillRoundRect(l + 2, t + 5, r + 2, b + 5, rad);
        g.setColor(down ? M.darker(color, 0.15f) : color);
        g.fillRoundRect(l, t + o, r, b + o, rad);
        g.setColor(0x30FFFFFF);
        g.fillRoundRect(l + 6, t + o + 3, r - 6, t + o + (b - t) * 0.45f, rad * 0.7f);
        g.setColor(textColor);
        g.text(label, (l + r) / 2f, (t + b) / 2f + size * 0.36f + o, size, Gfx.ALIGN_CENTER, true);
    }

    public static void arrowButton(Gfx g, Ui ui, int id, float cx, float cy, float rad, boolean right) {
        ui.add(id, cx - rad, cy - rad, cx + rad, cy + rad);
        boolean down = ui.pressedId == id;
        g.setColor(down ? 0xEE263238 : 0xAA263238);
        g.fillCircle(cx, cy, rad);
        g.setColor(0xFFFFFFFF);
        float s = rad * 0.42f, d = right ? 1 : -1;
        TRI[0] = cx - s * 0.6f * d;
        TRI[1] = cy - s;
        TRI[2] = cx + s * 0.8f * d;
        TRI[3] = cy;
        TRI[4] = cx - s * 0.6f * d;
        TRI[5] = cy + s;
        g.fillPoly(TRI, 3);
    }

    /** A small gold coin (currency icon). */
    public static void coin(Gfx g, float x, float y, float r) {
        g.setColor(0x55000000);
        g.fillCircle(x + r * 0.12f, y + r * 0.18f, r);
        g.setColor(0xFFB8860B);
        g.fillCircle(x, y, r);
        g.setColor(0xFFFFC107);
        g.fillCircle(x - r * 0.06f, y - r * 0.06f, r * 0.84f);
        g.setColor(0xFFFFE082);
        g.fillCircle(x - r * 0.06f, y - r * 0.06f, r * 0.62f);
        g.setColor(0xFFE0A000);
        g.fillRect(x - r * 0.14f, y - r * 0.44f, x + r * 0.08f, y + r * 0.32f);
        g.setColor(0xAAFFFFFF);
        g.fillCircle(x - r * 0.38f, y - r * 0.4f, r * 0.16f);
    }

    /** A button-like toggle row used by the settings screens: label left, value pill right. */
    public static void valueRow(Gfx g, Ui ui, int id, float l, float t, float r, float b, String label, String value, int color) {
        ui.add(id, l, t, r, b);
        boolean down = ui.pressedId == id;
        g.setColor(down ? 0x30000000 : 0x18000000);
        g.fillRoundRect(l, t, r, b, (b - t) / 2f);
        float size = (b - t) * 0.4f;
        g.setColor(0xFF263238);
        g.text(label, l + 26, (t + b) / 2f + size * 0.36f, size, Gfx.ALIGN_LEFT, true);
        float pw = Math.max(170, value.length() * size * 0.62f + 40);
        float pl = r - 10 - pw;
        g.setColor(down ? M.darker(color, 0.15f) : color);
        g.fillRoundRect(pl, t + 7, r - 10, b - 7, (b - t - 14) / 2f);
        g.setColor(0xFFFFFFFF);
        g.text(value, (pl + r - 10) / 2f, (t + b) / 2f + size * 0.36f, size, Gfx.ALIGN_CENTER, true);
    }

    /** Back arrow button in the top left corner. */
    public static void backButton(Gfx g, Ui ui, int id) {
        arrowButton(g, ui, id, 52, 52, 32, false);
    }

    /** Shared background of the menu screens. */
    public static void menuBackground(Gfx g, float vw, float t) {
        g.setColor(0xFF15306B);
        g.fillRect(0, 0, vw, 720);
        for (int i = 0; i < 8; i++) {
            g.setColor(M.withAlpha(0xFF0A1A40, 20 + i * 14));
            g.fillRect(0, 720 * (0.55f + i * 0.06f), vw, 720);
        }
        g.setColor(0x10FFFFFF);
        float off = (t * 60f) % 160f;
        for (float x = -720 + off; x < vw + 160; x += 160) {
            Q[0] = x;
            Q[1] = 720;
            Q[2] = x + 60;
            Q[3] = 720;
            Q[4] = x + 60 + 720 * 0.7f;
            Q[5] = 0;
            Q[6] = x + 720 * 0.7f;
            Q[7] = 0;
            g.fillPoly(Q, 4);
        }
        float sq = 14;
        for (int row = 0; row < 2; row++) {
            for (float x = 0; x < vw; x += sq) {
                int k = (int) (x / sq) + row;
                g.setColor((k & 1) == 0 ? 0xFFFFFFFF : 0xFF111111);
                g.fillRect(x, row * sq, x + sq, row * sq + sq);
            }
        }
    }

    /**
     * A lit turntable for showing a car: a spotlight cone from above, a brushed metal disc with a
     * rim and marks that turn with the car (angle a), and a soft pool of light on top.
     */
    public static void turntable(Gfx g, float cx, float cy, float rx, float a, float t) {
        float ry = rx * 0.36f;
        // light cone from above
        Q[0] = cx - rx * 0.28f;
        Q[1] = cy - rx * 2.6f;
        Q[2] = cx + rx * 0.28f;
        Q[3] = cy - rx * 2.6f;
        Q[4] = cx + rx * 1.05f;
        Q[5] = cy;
        Q[6] = cx - rx * 1.05f;
        Q[7] = cy;
        g.linearGradient(0, cy - rx * 2.6f, 0x00FFF8E1, 0, cy, 0x26FFF8E1);
        g.fillPoly(Q, 4);
        // base
        g.setColor(0x40000000);
        g.fillOval(cx + 6, cy + 16, rx * 1.06f, ry * 1.1f);
        g.setColor(0xFF263238);
        g.fillOval(cx, cy + 10, rx, ry);
        g.fillRect(cx - rx, cy, cx + rx, cy + 10);
        g.linearGradient(cx - rx, 0, 0xFF607D8B, cx + rx, 0, 0xFFB0BEC5);
        g.fillOval(cx, cy, rx, ry);
        g.radialGradient(cx - rx * 0.15f, cy - ry * 0.25f, rx * 0.95f, 0xFFECEFF1, 0xFF78909C);
        g.fillOval(cx, cy, rx * 0.93f, ry * 0.93f);
        // turning marks
        g.setStrokeWidth(2f);
        for (int k = 0; k < 12; k++) {
            float ang = a + k * M.TAU / 12;
            float c = M.cos(ang), sn = M.sin(ang);
            g.setColor(sn > 0 ? 0x55263238 : 0x33263238);
            g.line(cx + c * rx * 0.8f, cy + sn * ry * 0.8f, cx + c * rx * 0.9f, cy + sn * ry * 0.9f);
        }
        // pool of light
        g.save();
        g.translate(cx, cy);
        g.scale(1f, ry / rx);
        float pulse = 0.85f + 0.15f * M.sin(t * 1.3f);
        g.radialGradient(0, 0, rx * 0.8f, M.alpha(0xFFFFFFFF, 0.35f * pulse), 0x00FFFFFF);
        g.fillCircle(0, 0, rx * 0.8f);
        g.restore();
        g.setColor(0xFF000000);
    }

    private static final float[] Q = new float[8];
    private static final float[] TRI = new float[6];

    /** A golden cup on a wooden foot, centered at x with the top of the cup near y; s scales it. */
    static void trophy(Gfx g, float x, float y, float s, float time) {
        g.save();
        g.translate(x, y);
        g.scale(s, s);
        // glow behind it
        g.radialGradient(0, 30, 110, 0x55FFD740, 0x00FFD740);
        g.fillCircle(0, 30, 110);
        // foot
        g.linearGradient(0, 78, 0xFF5D4037, 0, 104, 0xFF3E2723);
        g.fillRoundRect(-40, 78, 40, 104, 5);
        g.setColor(0xFFFFD740);
        g.fillRoundRect(-22, 86, 22, 96, 2);
        // stem
        g.linearGradient(-10, 0, 0xFFFFE082, 10, 0, 0xFFC79100);
        g.fillRect(-7, 48, 7, 80);
        g.fillOval(0, 50, 16, 6);
        g.fillOval(0, 76, 22, 6);
        // handles
        g.setColor(0xFFE0A800);
        g.setStrokeWidth(7f);
        g.strokeCircle(-40, 16, 16);
        g.strokeCircle(40, 16, 16);
        // bowl
        float[] p = TROPHY;
        int n = 0;
        for (int i = 0; i <= 12; i++) {
            float u = i / 12f;
            float a = M.PI * u;
            p[n++] = -38 * M.cos(a);
            p[n++] = 44 * M.sin(a) - 4;
        }
        p[n++] = 38;
        p[n++] = -10;
        p[n++] = -38;
        p[n++] = -10;
        g.linearGradient(-38, 0, 0xFFFFF59D, 38, 0, 0xFFB8860B);
        g.fillPoly(p, n / 2);
        g.setColor(0xFFFFE57F);
        g.fillOval(0, -10, 38, 7);
        g.setColor(0xFFB8860B);
        g.fillOval(0, -9, 32, 4.5f);
        // shine and a sparkle
        g.setColor(0x88FFFFFF);
        g.fillOval(-18, 12, 5, 16);
        float sp = 0.5f + 0.5f * M.sin(time * 4f);
        g.save();
        g.translate(24, -2);
        g.rotate(time * 1.5f);
        g.setColor(M.alpha(0xFFFFFFFF, sp));
        g.fillOval(0, 0, 11 * sp + 2, 1.6f);
        g.fillOval(0, 0, 1.6f, 11 * sp + 2);
        g.restore();
        g.restore();
        g.setColor(0xFF000000);
    }

    private static final float[] TROPHY = new float[60];

    private static final float[] PEN = new float[6];

    /** A small pencil (something can be renamed or typed in), centred at x, y; scale 1 is about 20 units long. */
    public static void pencil(Gfx g, float x, float y, float scale) {
        g.save();
        g.translate(x, y);
        g.rotate(-0.78f);
        g.scale(scale, scale);
        g.setColor(0xFF546E7A);
        g.fillRect(-9, -3, 6, 3);
        g.setColor(0xFFFFB300);
        g.fillRect(-9, -3, -6, 3);
        PEN[0] = 6;
        PEN[1] = -3;
        PEN[2] = 11;
        PEN[3] = 0;
        PEN[4] = 6;
        PEN[5] = 3;
        g.setColor(0xFF37474F);
        g.fillPoly(PEN, 3);
        g.restore();
    }
}
