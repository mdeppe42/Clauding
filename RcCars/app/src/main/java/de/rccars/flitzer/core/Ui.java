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

    private static final float[] TRI = new float[6];
}
