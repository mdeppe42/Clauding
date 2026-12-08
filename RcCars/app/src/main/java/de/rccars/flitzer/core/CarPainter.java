package de.rccars.flitzer.core;

/** Draws the cars from above. Local coordinates: car points along +x, centered at 0,0. */
public final class CarPainter {
    private static final float[] POLY = new float[32];

    private CarPainter() {
    }

    public static void drawShadow(Gfx g, CarSpec s, float x, float y, float a) {
        g.save();
        g.translate(x + 5, y + 7);
        g.rotate(a);
        g.setColor(0x40000000);
        float l = s.length * 0.5f + 2, w = s.width * 0.5f + 2;
        g.fillRoundRect(-l, -w, l, w, 9);
        g.restore();
    }

    /**
     * @param sway antenna sway (-1..1), time used for flame flicker
     */
    public static void draw(Gfx g, CarSpec s, int color, float x, float y, float a, float steer,
                            boolean braking, boolean turbo, float sway, float time) {
        g.save();
        g.translate(x, y);
        g.rotate(a);
        float L = s.length, W = s.width;
        float hl = L * 0.5f, hwid = W * 0.5f;
        int dark = M.darker(color, 0.35f);
        int light = M.lighter(color, 0.35f);

        if (turbo) drawFlame(g, -hl, time);

        switch (s.style) {
            case CarSpec.STYLE_BUGGY:
                drawWheels(g, L * 0.32f, hwid + 1f, 14, 8, steer, 0xFF1A1A1A);
                // chassis plate
                g.setColor(0xFF2B2B2B);
                g.fillRoundRect(-hl + 3, -hwid * 0.55f, hl - 2, hwid * 0.55f, 5);
                // front bumper
                g.setColor(0xFF555555);
                g.fillRoundRect(hl - 5, -hwid * 0.8f, hl + 1, hwid * 0.8f, 3);
                // body tub
                g.setColor(color);
                g.fillRoundRect(-hl * 0.55f, -hwid * 0.62f, hl * 0.75f, hwid * 0.62f, 7);
                g.setColor(light);
                g.fillRoundRect(-hl * 0.45f, -hwid * 0.25f, hl * 0.65f, -hwid * 0.08f, 3);
                // roll cage
                g.setColor(0xFF222222);
                g.setStrokeWidth(2.2f);
                g.strokeRoundRect(-hl * 0.45f, -hwid * 0.5f, hl * 0.25f, hwid * 0.5f, 4);
                // driver helmet
                g.setColor(0xFFFFFFFF);
                g.fillCircle(-hl * 0.1f, 0, W * 0.17f);
                g.setColor(dark);
                g.fillCircle(-hl * 0.06f, 0, W * 0.09f);
                // rear wing
                g.setColor(dark);
                g.fillRoundRect(-hl - 2, -hwid * 0.95f, -hl + 5, hwid * 0.95f, 3);
                if (braking) drawBrakeLights(g, -hl - 2, hwid * 0.7f);
                drawAntenna(g, -hl * 0.6f, -hwid * 0.45f, sway, L);
                break;
            case CarSpec.STYLE_TRUCK:
                drawWheels(g, L * 0.3f, hwid - 2f, 17, 10, steer, 0xFF141414);
                // frame
                g.setColor(0xFF333333);
                g.fillRect(-hl + 6, -hwid * 0.3f, hl - 6, hwid * 0.3f);
                // body
                g.setColor(dark);
                g.fillRoundRect(-hl + 1, -hwid * 0.78f, hl - 1, hwid * 0.78f, 7);
                g.setColor(color);
                g.fillRoundRect(-hl + 3, -hwid * 0.7f, hl - 3, hwid * 0.7f, 6);
                // cabin
                g.setColor(dark);
                g.fillRoundRect(-hl * 0.05f, -hwid * 0.58f, hl * 0.62f, hwid * 0.58f, 5);
                g.setColor(0xFF9FD3F0);
                g.fillRoundRect(hl * 0.36f, -hwid * 0.5f, hl * 0.56f, hwid * 0.5f, 3);
                g.setColor(light);
                g.fillRoundRect(hl * 0.02f, -hwid * 0.5f, hl * 0.32f, hwid * 0.5f, 4);
                // bed ribs
                g.setColor(dark);
                g.setStrokeWidth(2f);
                for (int i = 0; i < 3; i++) {
                    float bx = -hl * 0.85f + i * hl * 0.25f;
                    g.line(bx, -hwid * 0.55f, bx, hwid * 0.55f);
                }
                // light bar
                g.setColor(0xFFFFF59D);
                g.fillRect(hl * 0.6f, -hwid * 0.45f, hl * 0.66f, hwid * 0.45f);
                if (braking) drawBrakeLights(g, -hl + 1, hwid * 0.62f);
                drawAntenna(g, -hl * 0.7f, -hwid * 0.55f, sway, L);
                break;
            default: // racer
                drawWheels(g, L * 0.31f, hwid - 1f, 11, 6, steer, 0xFF1A1A1A);
                // body
                POLY[0] = -hl + 2;
                POLY[1] = -hwid + 2;
                POLY[2] = hl * 0.45f;
                POLY[3] = -hwid + 1;
                POLY[4] = hl;
                POLY[5] = -hwid * 0.45f;
                POLY[6] = hl;
                POLY[7] = hwid * 0.45f;
                POLY[8] = hl * 0.45f;
                POLY[9] = hwid - 1;
                POLY[10] = -hl + 2;
                POLY[11] = hwid - 2;
                g.setColor(dark);
                g.fillPoly(POLY, 6);
                g.save();
                g.scale(0.94f, 0.84f);
                g.setColor(color);
                g.fillPoly(POLY, 6);
                g.restore();
                // stripes
                g.setColor(0xFFFFFFFF);
                g.fillRect(-hl + 4, -2.5f, hl - 2, -0.8f);
                g.fillRect(-hl + 4, 0.8f, hl - 2, 2.5f);
                // cockpit
                g.setColor(0xFF1C2B3A);
                g.fillRoundRect(-hl * 0.2f, -hwid * 0.55f, hl * 0.35f, hwid * 0.55f, 6);
                g.setColor(0x6690CAF9);
                g.fillRoundRect(hl * 0.1f, -hwid * 0.45f, hl * 0.3f, hwid * 0.1f, 3);
                // spoiler
                g.setColor(dark);
                g.fillRoundRect(-hl - 3, -hwid - 1, -hl + 4, hwid + 1, 2);
                if (braking) drawBrakeLights(g, -hl - 3, hwid * 0.8f);
                drawAntenna(g, -hl * 0.55f, -hwid * 0.5f, sway, L);
                break;
        }
        g.restore();
    }

    private static void drawWheels(Gfx g, float ax, float ay, float wl, float ww, float steer, int col) {
        g.setColor(col);
        // rear
        g.fillRoundRect(-ax - wl / 2, -ay - ww / 2, -ax + wl / 2, -ay + ww / 2, 2.5f);
        g.fillRoundRect(-ax - wl / 2, ay - ww / 2, -ax + wl / 2, ay + ww / 2, 2.5f);
        // front, turned by steering
        float sa = steer * 0.45f;
        for (int side = -1; side <= 1; side += 2) {
            g.save();
            g.translate(ax, ay * side);
            g.rotate(sa);
            g.fillRoundRect(-wl / 2, -ww / 2, wl / 2, ww / 2, 2.5f);
            g.restore();
        }
    }

    private static void drawBrakeLights(Gfx g, float x, float y) {
        g.setColor(0xFFFF1744);
        g.fillRect(x - 1, -y - 2, x + 2, -y + 2);
        g.fillRect(x - 1, y - 2, x + 2, y + 2);
    }

    private static void drawAntenna(Gfx g, float x, float y, float sway, float L) {
        float len = L * 0.42f;
        float ang = M.PI + 0.55f + sway * 0.35f;
        float ex = x + M.cos(ang) * len, ey = y + M.sin(ang) * len;
        g.setColor(0xFF111111);
        g.setStrokeWidth(1.3f);
        g.line(x, y, ex, ey);
        g.setColor(0xFFFF5252);
        g.fillCircle(ex, ey, 2.4f);
    }

    private static void drawFlame(Gfx g, float x, float time) {
        float f = 0.75f + 0.25f * M.sin(time * 47f) + 0.1f * M.sin(time * 91f);
        POLY[0] = x;
        POLY[1] = -6;
        POLY[2] = x - 22 * f;
        POLY[3] = 0;
        POLY[4] = x;
        POLY[5] = 6;
        g.setColor(0xCCFF6D00);
        g.fillPoly(POLY, 3);
        POLY[0] = x;
        POLY[1] = -3.5f;
        POLY[2] = x - 13 * f;
        POLY[3] = 0;
        POLY[4] = x;
        POLY[5] = 3.5f;
        g.setColor(0xEEFFEA00);
        g.fillPoly(POLY, 3);
    }
}
