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

    public Button add(int id, float l, float t, float r, float b) {
        Button bt = pool.isEmpty() ? new Button() : pool.remove(pool.size() - 1);
        bt.id = id;
        bt.l = l;
        bt.t = t;
        bt.r = r;
        bt.b = b;
        buttons.add(bt);
        return bt;
    }

    public int hit(float x, float y) {
        for (int i = buttons.size() - 1; i >= 0; i--) {
            Button bt = buttons.get(i);
            // generous touch area
            if (x >= bt.l - 8 && x <= bt.r + 8 && y >= bt.t - 8 && y <= bt.b + 8) return bt.id;
        }
        return -1;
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

    private static final float[] Q = new float[8];
    private static final float[] TRI = new float[6];
}
