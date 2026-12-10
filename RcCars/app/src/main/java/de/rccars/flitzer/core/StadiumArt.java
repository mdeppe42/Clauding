package de.rccars.flitzer.core;

import java.util.Random;

/**
 * The evening stadium for the championship: stands full of people round a race track, floodlight
 * towers, and on the field a stage with a light wall and the podium of the award ceremony. All
 * shapes are own designs drawn in code.
 */
final class StadiumArt extends ScenePainter {
    /** Podium blocks: left edge, right edge and height above the stage, for places 1, 2 and 3. */
    static final float[][] PODIUM = {{-2.4f, 2.4f, 2.1f}, {-7.4f, -2.4f, 1.45f}, {2.4f, 7.4f, 0.95f}};
    static final float STAGE_Y = 0.5f, POD_Z0 = 14.2f, POD_Z1 = 17.2f;

    StadiumArt(int vw, int quality) {
        super(vw, quality);
    }

    static float[][] layers() {
        return new float[][]{{0.04f, 0, 340, 0.55f}, {0.13f, 110, 480, 0.8f}, {0.35f, 40, BOT, 0.85f},
                {0.7f, 400, BOT, 0.75f}, {1.3f, 470, BOT, 0.3f}};
    }

    private void stadiumCam() {
        cam(318, 760, 3.4f);
    }

    /**
     * Where a car stands on the podium (layer 2 coordinates): screen x and y of the middle of the
     * block's top and the size in pixels of one scene unit there.
     */
    void podiumSpot(int place, float[] out) {
        stadiumCam();
        float[] p = PODIUM[place];
        float z = (POD_Z0 + POD_Z1) / 2;
        out[0] = X((p[0] + p[1]) / 2, z);
        out[1] = Y(STAGE_Y + p[2], z);
        out[2] = f / z;
    }

    /** Screen position of the front top edge of a podium block (for names under the cars). */
    void podiumFront(int place, float[] out) {
        stadiumCam();
        float[] p = PODIUM[place];
        out[0] = X((p[0] + p[1]) / 2, POD_Z0);
        out[1] = Y(STAGE_Y + p[2], POD_Z0);
        out[2] = X(p[1], POD_Z0) - X(p[0], POD_Z0);
        out[3] = Y(STAGE_Y, POD_Z0);
    }

    void paint(int layer, Gfx g, float x0, float x1) {
        stadiumCam();
        switch (layer) {
            case 0:
                upperTier(g, x0, x1);
                break;
            case 1:
                lowerStands(g, x0, x1);
                break;
            case 2:
                field(g, x0, x1);
                stage(g);
                break;
            case 3:
                pit(g, x0, x1);
                break;
            default:
                crowdFront(g, x0, x1);
                break;
        }
    }

    // ------------------------------------------------------------------ stands

    /** People in rows: a seat colour, then shirts and heads, back rows first. */
    private void crowdRows(Gfx g, float xl, float xr, float zFront, float yFront, float dz, float dy, int rows,
                           long seed, float dim) {
        Random r = new Random(seed);
        for (int i = rows - 1; i >= 0; i--) {
            float z = zFront + i * dz, y = yFront + i * dy;
            g.setColor(M.mix(i % 2 == 0 ? 0xFF243A66 : 0xFF2A4577, 0xFF0A0D1A, dim));
            if (y < eye) level(g, y, xl, xr, z, z + dz);
            g.setColor(M.mix(0xFF3A3F55, 0xFF0A0D1A, dim));
            front(g, xl, xr, y - dy, y, z);
            float pz = z + dz * 0.45f, step = 0.55f;
            float bw = Math.max(1.1f, px(0.42f, pz)), hr = Math.max(0.7f, px(0.15f, pz));
            for (float x = xl + 0.3f; x < xr - 0.3f; x += step + r.nextFloat() * 0.2f) {
                if (r.nextFloat() < 0.08f) continue;
                int shirt = M.mix(BackdropArt.SHIRTS[r.nextInt(BackdropArt.SHIRTS.length)], 0xFF141028, dim);
                float bx = X(x, pz), top = Y(y + 0.8f, pz), bot = Y(y - 0.05f, pz);
                g.setColor(shirt);
                g.fillRect(bx, top, bx + bw, bot);
                int skin = M.mix(BackdropArt.SKIN[r.nextInt(BackdropArt.SKIN.length)], 0xFF1E1830, dim);
                g.setColor(skin);
                g.fillCircle(bx + bw / 2, top - hr * 0.8f, hr);
                if (r.nextFloat() < 0.16f) {
                    g.fillRect(bx + bw * 0.75f, top - hr * 3.4f, bx + bw * 0.75f + Math.max(0.8f, bw * 0.22f), top);
                }
                if (r.nextFloat() < 0.05f) {
                    // a flag or a scarf held up
                    g.setColor(M.mix(BackdropArt.BOARD_COLS[r.nextInt(BackdropArt.BOARD_COLS.length)], 0xFF141028, dim * 0.6f));
                    g.fillRect(bx - bw * 0.2f, top - hr * 4.5f, bx + bw * 1.6f, top - hr * 2.6f);
                }
            }
        }
    }

    private void upperTier(Gfx g, float x0, float x1) {
        float xl = wx(x0, 100) - 10, xr = wx(x1, 100) + 10;
        // back wall of the bowl and the upper rows
        g.setColor(0xFF1A1A2E);
        front(g, xl, xr, 16, 40, 124);
        crowdRows(g, xl, xr, 96, 20.5f, 1.9f, 1.25f, 13, 91, 0.45f);
        g.setColor(0xFF2B2D45);
        front(g, xl, xr, 18.5f, 20.5f, 95.9f);
        // the roof: a dark band with a light strip
        g.linearGradient(0, Y(44, 100), 0xFF101225, 0, Y(38.5f, 96), 0xFF262A44);
        quad(g, X(xl, 125), Y(45, 125), X(xr, 125), Y(45, 125), X(xr, 96), Y(38.5f, 96), X(xl, 96), Y(38.5f, 96));
        g.setColor(0xFFB9C4E6);
        front(g, xl, xr, 38.2f, 38.6f, 95.8f);
        g.setColor(0xFF3A3F5E);
        for (float x = (float) Math.floor(xl / 12f) * 12f; x < xr; x += 12f) front(g, x - 0.3f, x + 0.3f, 20.5f, 38.5f, 96);
        // floodlight towers
        for (int s = -1; s <= 1; s += 2) {
            float tx = s * 70, tz = 100;
            g.setColor(0xFF2A2D40);
            quad(g, X(tx - 1.4f, tz), Y(0, tz), X(tx + 1.4f, tz), Y(0, tz), X(tx + 0.6f, tz), Y(42, tz), X(tx - 0.6f, tz), Y(42, tz));
            g.setColor(0xFF34384F);
            front(g, tx - 6.5f, tx + 6.5f, 40, 47.5f, tz);
            for (int j = 0; j < 3; j++) {
                for (int i = 0; i < 6; i++) {
                    float lx = tx - 5.4f + i * 2.16f, ly = 41.3f + j * 2.2f;
                    g.setColor(0xFFFFF8E6);
                    g.fillCircle(X(lx, tz), Y(ly, tz), px(0.8f, tz));
                }
            }
        }
    }

    private void lowerStands(Gfx g, float x0, float x1) {
        float xl = wx(x0, 62) - 6, xr = wx(x1, 62) + 6;
        g.setColor(0xFF15172A);
        front(g, xl, xr, 0, 19, 88);
        crowdRows(g, xl, xr, 62, 2.2f, 1.7f, 1.12f, 13, 57, 0.3f);
        // front wall with boards
        g.setColor(0xFF22253A);
        front(g, xl, xr, 0, 2.2f, 61.9f);
        float bw = 9f;
        for (float x = (float) Math.floor(xl / bw) * bw; x < xr; x += bw) {
            int idx = M.clamp((int) Math.floor(x / bw), -1000, 1000);
            int n = BackdropArt.BOARD_COLS.length;
            int c = M.mix(BackdropArt.BOARD_COLS[((idx % n) + n) % n], 0xFF0E0C1C, 0.2f);
            g.setColor(c);
            front(g, x + 0.2f, x + bw - 0.2f, 0.3f, 1.9f, 61.8f);
            String s = BackdropArt.BOARDS[((idx % BackdropArt.BOARDS.length) + BackdropArt.BOARDS.length) % BackdropArt.BOARDS.length];
            float size = px(0.95f, 61.8f), avail = X(x + bw - 0.8f, 61.8f) - X(x + 0.8f, 61.8f);
            float tw = g.textWidth(s, size, true);
            if (tw > avail) size *= avail / tw;
            g.setColor(c == 0xFF212121 ? 0xFFFFD740 : 0xFFFFFFFF);
            g.text(s, X(x + bw / 2, 61.8f), Y(1.1f, 61.8f) + size * 0.36f, size, Gfx.ALIGN_CENTER, true);
        }
        // stands along both sides of the field
        for (int s = -1; s <= 1; s += 2) {
            Random r = new Random(s > 0 ? 7 : 8);
            for (int i = 10; i >= 0; i--) {
                float x = s * (34 + i * 1.6f), y = 1.6f + i * 1.15f;
                float za = 26, zb = 61.5f;
                g.setColor(i % 2 == 0 ? 0xFF243A66 : 0xFF2A4577);
                ground(g, y, x, zb, x + s * 1.6f, zb, x + s * 1.6f, za, x, za);
                g.setColor(0xFF3A3F55);
                side(g, x, za, zb, y - 1.15f, y);
                for (float z = za + 0.6f; z < zb; z += 0.6f + r.nextFloat() * 0.25f) {
                    if (r.nextFloat() < 0.1f) continue;
                    float pz = z, px0 = x + s * 0.8f;
                    float bx = X(px0, pz), pw = Math.max(1.1f, Math.abs(X(px0, pz + 0.45f) - bx) + 1f);
                    float top = Y(y + 0.8f, pz), bot = Y(y, pz);
                    g.setColor(M.mix(BackdropArt.SHIRTS[r.nextInt(BackdropArt.SHIRTS.length)], 0xFF141028, 0.3f));
                    g.fillRect(bx - pw / 2, top, bx + pw / 2, bot);
                    g.setColor(M.mix(BackdropArt.SKIN[r.nextInt(BackdropArt.SKIN.length)], 0xFF1E1830, 0.3f));
                    g.fillCircle(bx, top - px(0.12f, pz), Math.max(0.7f, px(0.15f, pz)));
                }
            }
            g.setColor(0xFF22253A);
            side(g, s * 33.9f, 26, 61.9f, 0, 2.2f);
        }
    }

    // ------------------------------------------------------------------ the field and the stage

    private void field(Gfx g, float x0, float x1) {
        float zFar = 61.5f;
        g.linearGradient(0, Y(0, zFar), 0xFF2F5A34, 0, BOT, 0xFF15301A);
        g.fillRect(x0, Y(0, zFar) - 1, x1, BOT);
        // mowing stripes across
        g.setColor(0x14FFFFFF);
        for (float z = 8; z < zFar; z += 6f) ground(g, 0, -60, z + 3, 60, z + 3, 60, z, -60, z);
        // the race track round the field
        float za = 38, zb = 48;
        g.linearGradient(0, Y(0, zb), 0xFF4A4C58, 0, Y(0, za), 0xFF3A3C46);
        ground(g, 0, -60, zb, 60, zb, 60, za, -60, za);
        g.setColor(0xFFE8E8EE);
        ground(g, 0, -60, zb - 0.3f, 60, zb - 0.3f, 60, zb - 0.5f, -60, zb - 0.5f);
        ground(g, 0, -60, za + 0.5f, 60, za + 0.5f, 60, za + 0.3f, -60, za + 0.3f);
        for (float x = -60; x < 60; x += 1.6f) {
            g.setColor(((int) Math.floor(x / 1.6f) & 1) == 0 ? 0xFFD32F2F : 0xFFF2F2F2);
            ground(g, 0, x, za + 0.3f, x + 1.6f, za + 0.3f, x + 1.6f, za - 0.6f, x, za - 0.6f);
        }
        // start / finish line
        for (int row = 0; row < 2; row++) {
            for (int c = 0; c < 10; c++) {
                g.setColor(((row + c) & 1) == 0 ? 0xFFF2F2F2 : 0xFF1B1B1B);
                float z = za + c * 1f, x = -0.7f + row * 0.7f;
                ground(g, 0, x, z + 1, x + 0.7f, z + 1, x + 0.7f, z, x, z);
            }
        }
        // red carpet from the front to the stage
        g.setColor(0xFF8E1B1B);
        ground(g, 0, -1.7f, 12.6f, 1.7f, 12.6f, 1.7f, 3f, -1.7f, 3f);
        g.setColor(0xFFC9A227);
        for (int s = -1; s <= 1; s += 2) ground(g, 0, s * 1.7f, 12.6f, s * 1.55f, 12.6f, s * 1.55f, 3f, s * 1.7f, 3f);
    }

    private void stage(Gfx g) {
        // truss and the light wall behind the podium
        float zw = 21f;
        g.linearGradient(0, Y(3f, zw), 0xFF2A1640, 0, Y(STAGE_Y, zw), 0xFF120A1E);
        front(g, -9.6f, 9.6f, STAGE_Y, 3f, zw + 0.1f);
        g.setColor(0x22000000);
        for (float x = -9.4f; x < 9.6f; x += 0.45f) front(g, x, x + 0.18f, STAGE_Y, 3f, zw + 0.09f);
        g.setColor(0xFF0B0C14);
        front(g, -9.2f, 9.2f, 2.85f, 8.0f, zw + 0.05f);
        truss(g, -10.2f, -9.4f, zw, 0.5f, 8.6f);
        truss(g, 9.4f, 10.2f, zw, 0.5f, 8.6f);
        g.setColor(0xFF6E7488);
        front(g, -10.2f, 10.2f, 7.8f, 8.6f, zw - 0.1f);
        g.setColor(0xFF2B2E3C);
        for (float x = -10f; x < 10f; x += 0.4f) {
            g.setStrokeWidth(1f);
            g.line(X(x, zw - 0.11f), Y(7.8f, zw), X(x + 0.4f, zw - 0.11f), Y(8.6f, zw));
        }
        // moving heads on the truss
        for (float x = -8.4f; x <= 8.41f; x += 2.8f) {
            g.setColor(0xFF1E2030);
            front(g, x - 0.3f, x + 0.3f, 7.25f, 7.8f, zw - 0.2f);
            g.setColor(0xFFE0E6FF);
            g.fillCircle(X(x, zw - 0.2f), Y(7.45f, zw - 0.2f), px(0.15f, zw));
        }
        // the stage
        float s0 = 12.5f, s1 = 22f;
        g.setColor(0xFF1C1F2B);
        level(g, STAGE_Y, -12.5f, 12.5f, s0, s1);
        g.setColor(0xFF2C3044);
        level(g, STAGE_Y + 0.001f, -12f, 12f, s0 + 0.3f, s1);
        g.setColor(0xFF10121A);
        front(g, -12.5f, 12.5f, 0, STAGE_Y, s0);
        g.setColor(0xFFFFD740);
        front(g, -12.5f, 12.5f, STAGE_Y - 0.06f, STAGE_Y, s0 - 0.01f);
        // steps up to the stage from the carpet
        g.setColor(0xFF8E1B1B);
        front(g, -1.7f, 1.7f, 0, 0.25f, s0 - 0.6f);
        level(g, 0.25f, -1.7f, 1.7f, s0 - 0.6f, s0);
        // speaker stacks
        for (int s = -1; s <= 1; s += 2) {
            float xa = s * 10.9f, xb = s * 12.0f, zs = 18.5f;
            for (int k = 0; k < 2; k++) {
                float y0 = STAGE_Y + k * 1.0f;
                box(g, Math.min(xa, xb), Math.max(xa, xb), zs, zs + 1.1f, y0, y0 + 0.96f, 0xFF1A1C26);
                float mx = (xa + xb) / 2;
                g.setColor(0xFF0A0B10);
                g.fillCircle(X(mx, zs - 0.01f), Y(y0 + 0.48f, zs), px(0.33f, zs));
                g.setColor(0xFF2A2D3A);
                g.fillCircle(X(mx, zs - 0.01f), Y(y0 + 0.48f, zs), px(0.12f, zs));
            }
        }
        // the podium: second, third, then the winner's block in the middle
        podiumBlock(g, 1, 0xFFC9D1D6);
        podiumBlock(g, 2, 0xFFC98A4B);
        podiumBlock(g, 0, 0xFFE8B931);
    }

    private void podiumBlock(Gfx g, int place, int plate) {
        float[] p = PODIUM[place];
        float y1 = STAGE_Y + p[2];
        box(g, p[0], p[1], POD_Z0, POD_Z1, STAGE_Y, y1, 0xFFF1F3F6);
        g.setColor(0xFFD9DEE4);
        level(g, y1 + 0.001f, p[0] + 0.15f, p[1] - 0.15f, POD_Z0 + 0.15f, POD_Z1 - 0.15f);
        g.setColor(0xFF7A1FA2);
        front(g, p[0], p[1], y1 - 0.18f, y1, POD_Z0 - 0.005f);
        float mx = (p[0] + p[1]) / 2, my = STAGE_Y + p[2] * 0.48f, r = Math.min(0.62f, p[2] * 0.36f);
        g.setColor(M.darker(plate, 0.25f));
        g.fillCircle(X(mx, POD_Z0 - 0.01f), Y(my, POD_Z0), px(r + 0.07f, POD_Z0));
        g.setColor(plate);
        g.fillCircle(X(mx, POD_Z0 - 0.01f), Y(my, POD_Z0), px(r, POD_Z0));
        float ts = px(r * 1.3f, POD_Z0);
        g.setColor(0xFFFFFFFF);
        g.text(String.valueOf(place + 1), X(mx, POD_Z0), Y(my, POD_Z0) + ts * 0.36f, ts, Gfx.ALIGN_CENTER, true);
    }

    private void truss(Gfx g, float x0, float x1, float z, float y0, float y1) {
        g.setColor(0xFF6E7488);
        front(g, x0, x0 + 0.08f, y0, y1, z);
        front(g, x1 - 0.08f, x1, y0, y1, z);
        g.setStrokeWidth(Math.max(1f, px(0.04f, z)));
        for (float y = y0; y < y1 - 0.4f; y += 0.8f) {
            g.line(X(x0, z), Y(y, z), X(x1, z), Y(y + 0.4f, z));
            g.line(X(x1, z), Y(y + 0.4f, z), X(x0, z), Y(y + 0.8f, z));
        }
    }

    // ------------------------------------------------------------------ in front

    /** Photographers at both sides and a low barrier across the field. */
    private void pit(Gfx g, float x0, float x1) {
        float zb = 8.6f;
        float xl = wx(x0, zb) - 1, xr = wx(x1, zb) + 1;
        g.setColor(0xFF8C93A8);
        g.setStrokeWidth(Math.max(1f, px(0.04f, zb)));
        g.line(X(xl, zb), Y(1.05f, zb), X(xr, zb), Y(1.05f, zb));
        g.line(X(xl, zb), Y(0.15f, zb), X(xr, zb), Y(0.15f, zb));
        for (float x = (float) Math.floor(xl / 0.25f) * 0.25f; x < xr; x += 0.25f) {
            if (Math.abs(x) < 1.8f) continue;
            g.line(X(x, zb), Y(0.15f, zb), X(x, zb), Y(1.05f, zb));
        }
        Random r = new Random(13);
        float[] xs = {-8.6f, -7.3f, -6.2f, 6.1f, 7.2f, 8.5f};
        for (int i = 0; i < xs.length; i++) {
            float x = xs[i], z = 7.2f + r.nextFloat() * 0.6f, h = 1.55f + r.nextFloat() * 0.25f;
            int body = i % 2 == 0 ? 0xFF1B1E2A : 0xFF252A3A;
            float l = X(x - 0.24f, z), rr = X(x + 0.24f, z);
            g.setColor(body);
            g.fillRoundRect(l, Y(h - 0.2f, z), rr, Y(0, z) + 20, px(0.1f, z));
            g.setColor(0xFF3A2E2A);
            g.fillCircle(X(x, z), Y(h, z), px(0.14f, z));
            // the camera held up
            float cxp = X(x + (x < 0 ? 0.12f : -0.12f), z), cy = Y(h + 0.05f, z);
            g.setColor(0xFF0E0F14);
            g.fillRoundRect(cxp - px(0.14f, z), cy - px(0.1f, z), cxp + px(0.14f, z), cy + px(0.1f, z), 3);
            g.setColor(0xFF33384A);
            g.fillCircle(cxp + (x < 0 ? 1 : -1) * px(0.1f, z), cy, px(0.07f, z));
        }
    }

    /** Raised hands and heads of the crowd right in front of the camera (soft, out of focus). */
    private void crowdFront(Gfx g, float x0, float x1) {
        Random r = new Random(19);
        float z = 2.35f;
        float[] spans = {x0 - 40, vw * 0.27f, vw * 0.73f, x1 + 40};
        for (int part = 0; part < 2; part++) {
            float a = spans[part * 2], b = spans[part * 2 + 1];
            for (float sx = a; sx < b; sx += 40 + r.nextFloat() * 50) {
                float x = wx(sx, z);
                float h = 2.0f + r.nextFloat() * 0.35f;
                int col = r.nextBoolean() ? 0xFF0B0B14 : 0xFF14121E;
                g.setColor(col);
                g.fillCircle(X(x, z), Y(h, z), px(0.13f, z));
                g.fillRoundRect(X(x - 0.25f, z), Y(h - 0.15f, z), X(x + 0.25f, z), BOT, px(0.12f, z));
                if (r.nextFloat() < 0.55f) {
                    float hx = x + (r.nextBoolean() ? 0.2f : -0.2f);
                    g.setStrokeWidth(px(0.07f, z));
                    g.line(X(hx, z), Y(h - 0.2f, z), X(hx + (r.nextFloat() - 0.5f) * 0.3f, z), Y(h + 0.5f, z));
                    if (r.nextFloat() < 0.4f) {
                        // a phone screen
                        float pxp = X(hx, z), py = Y(h + 0.55f, z);
                        g.setColor(0xFFDDE8FF);
                        g.fillRoundRect(pxp - px(0.04f, z), py - px(0.07f, z), pxp + px(0.04f, z), py + px(0.07f, z), 2);
                    }
                }
            }
        }
        // a small flag on a pole at each side, held up by a fan, waving towards the middle
        for (int s = -1; s <= 1; s += 2) {
            float sx = s < 0 ? vw * 0.07f : vw * 0.93f, x = wx(sx, z);
            float fx = X(x, z), ft = Y(2.7f, z), fw = px(0.36f, z), fh = px(0.23f, z);
            g.setColor(0xFF15151C);
            g.setStrokeWidth(px(0.022f, z));
            g.line(fx, BOT, fx, ft - px(0.025f, z));
            int ca = s < 0 ? 0xFFA8302C : 0xFF1D5299, cb = s < 0 ? 0xFFCFCFD6 : 0xFFCFA436;
            int n = 12;
            for (int c = 0; c < n; c++) {
                float u0 = c / (float) n, u1 = (c + 1) / (float) n, um = (u0 + u1) / 2;
                float w0 = M.sin(u0 * 5f + 0.6f) * fh * 0.18f * u0, w1 = M.sin(u1 * 5f + 0.6f) * fh * 0.18f * u1;
                float xa = fx - s * u0 * fw, xb = fx - s * u1 * fw;
                // folds catch the light or fall into shadow
                float sh = M.cos(um * 5f + 0.6f);
                int ta = sh > 0 ? M.lighter(ca, 0.12f * sh) : M.darker(ca, -0.22f * sh);
                int tb = sh > 0 ? M.lighter(cb, 0.12f * sh) : M.darker(cb, -0.22f * sh);
                float m0 = ft + w0 + fh / 2, m1 = ft + w1 + fh / 2;
                g.setColor(ta);
                quad(g, xa, ft + w0, xb, ft + w1, xb, m1 + 0.5f, xa, m0 + 0.5f);
                g.setColor(tb);
                quad(g, xa, m0, xb, m1, xb, ft + fh + w1, xa, ft + fh + w0);
            }
        }
    }

    // ------------------------------------------------------------------ live

    void sky(Gfx g, float vw, float t, float shift, float party) {
        g.linearGradient(0, 0, 0xFF070A1C, 0, 300, 0xFF2A1C4A);
        g.fillRect(0, 0, vw, Game.VH);
        Random r = new Random(77);
        for (int i = 0; i < 70; i++) {
            float x = r.nextFloat() * vw, y = r.nextFloat() * 140;
            float tw = 0.5f + 0.5f * M.sin(t * (1.5f + r.nextFloat() * 2) + i);
            g.setColor(M.alpha(0xFFFFFFFF, 0.2f + 0.5f * tw));
            g.fillCircle(x + shift, y, 1f + r.nextFloat());
        }
        // glow of the floodlights over the bowl
        g.radialGradient(vw / 2, 230, vw * 0.6f, 0x553A3A7A, 0x003A3A7A);
        g.fillRect(0, 0, vw, 340);
        if (party > 0) fireworks(g, vw, t, party);
    }

    private static final int[] FIRE = {0xFFFFD740, 0xFFFF5252, 0xFF40C4FF, 0xFF69F0AE, 0xFFE040FB, 0xFFFFFFFF};

    /** Rockets bursting into rings of sparks high above the stadium. */
    private void fireworks(Gfx g, float vw, float t, float party) {
        g.setBlend(Gfx.BLEND_LIGHT);
        for (int i = 0; i < 6; i++) {
            float period = 2.6f + i * 0.37f;
            float ph = (t + i * 0.91f) % period;
            int cycle = (int) ((t + i * 0.91f) / period);
            Random r = new Random(i * 131 + cycle * 7);
            float bx = vw * (0.1f + r.nextFloat() * 0.8f), by = 40 + r.nextFloat() * 110;
            int col = FIRE[r.nextInt(FIRE.length)];
            if (ph < 0.6f) {
                // the rocket going up
                float k = ph / 0.6f, y = 330 - (330 - by) * k;
                g.setColor(M.alpha(0xFFFFE0A0, party * 0.9f));
                g.fillCircle(bx, y, 2.2f);
                g.setColor(M.alpha(0xFFFFB060, party * 0.35f));
                g.fillRect(bx - 1, y, bx + 1, y + 28);
            } else {
                float k = (ph - 0.6f) / (period - 0.6f);
                if (k > 0.75f) continue;
                float a = (1f - k / 0.75f) * party;
                float rad = 20 + 110 * (float) Math.sqrt(k / 0.75f);
                if (k < 0.12f) {
                    g.radialGradient(bx, by, rad * 1.6f, M.alpha(col, 0.5f * a), M.alpha(col, 0f));
                    g.fillCircle(bx, by, rad * 1.6f);
                }
                int n = 22;
                for (int j = 0; j < n; j++) {
                    float ang = j * M.TAU / n + i;
                    float sx = bx + M.cos(ang) * rad, sy = by + M.sin(ang) * rad + 30 * k * k;
                    g.setColor(M.alpha(col, a));
                    g.fillCircle(sx, sy, 2.4f);
                    g.setColor(M.alpha(col, a * 0.4f));
                    g.fillCircle(bx + M.cos(ang) * rad * 0.8f, by + M.sin(ang) * rad * 0.8f + 24 * k * k, 1.6f);
                }
            }
        }
        g.setBlend(Gfx.BLEND_NORMAL);
    }

    void live(int layer, Gfx g, float t, Backdrop.Built b) {
        stadiumCam();
        if (layer == 0) {
            // glare of the floodlights
            g.setBlend(Gfx.BLEND_LIGHT);
            for (int s = -1; s <= 1; s += 2) {
                float lx = X(s * 70, 100), ly = Y(43.5f, 100);
                g.radialGradient(lx, ly, 150, 0x99FFF6DC, 0x00FFF6DC);
                g.fillCircle(lx, ly, 150);
                g.radialGradient(lx, ly, 40, 0xCCFFFFFF, 0x00FFFFFF);
                g.fillCircle(lx, ly, 40);
            }
            g.setBlend(Gfx.BLEND_NORMAL);
        } else if (layer == 1) {
            // camera flashes in the stands
            Random r = new Random((long) (t * 6));
            g.setBlend(Gfx.BLEND_LIGHT);
            for (int i = 0; i < 4; i++) {
                float x = b.x0[1] + r.nextFloat() * b.w[1], y = Y(2.5f + r.nextFloat() * 14, 63 + r.nextFloat() * 20);
                g.radialGradient(x, y, 8, 0xEEFFFFFF, 0x00FFFFFF);
                g.fillCircle(x, y, 8);
            }
            g.setBlend(Gfx.BLEND_NORMAL);
        } else if (layer == 2) {
            ledWall(g, t);
            beams(g, t);
        }
    }

    /** The light wall behind the podium: moving colour bands and the name of the championship. */
    private void ledWall(Gfx g, float t) {
        float zw = 21f;
        float l = X(-9f, zw), r = X(9f, zw), tp = Y(7.9f, zw), bt = Y(2.95f, zw);
        g.save();
        g.clipRect(l, tp, r, bt);
        g.linearGradient(l, tp, 0xFF2A0F5C, r, bt, 0xFF0E2A6E);
        g.fillRect(l, tp, r, bt);
        float w = r - l, h = bt - tp;
        for (int i = 0; i < 7; i++) {
            float x = l + ((t * 60f + i * w / 7f) % (w + h)) - h;
            g.setColor(i % 2 == 0 ? 0x223FC4FF : 0x22E040FB);
            P[0] = x;
            P[1] = bt;
            P[2] = x + w * 0.06f;
            P[3] = bt;
            P[4] = x + w * 0.06f + h;
            P[5] = tp;
            P[6] = x + h;
            P[7] = tp;
            g.fillPoly(P, 4);
        }
        // a big star turning slowly
        float cxs = (l + r) / 2, cys = tp + h * 0.33f, rs = h * 0.17f;
        for (int k = 0; k < 10; k++) {
            float a = t * 0.6f + k * M.TAU / 10 - M.PI / 2;
            float rr = k % 2 == 0 ? rs : rs * 0.45f;
            P[k * 2] = cxs + M.cos(a) * rr;
            P[k * 2 + 1] = cys + M.sin(a) * rr;
        }
        g.setColor(0xFFFFD740);
        g.fillPoly(P, 10);
        float pulse = 0.85f + 0.15f * M.sin(t * 3f);
        float ts = h * 0.2f;
        float tw = g.textWidth("MEISTERSCHAFT", ts, true);
        if (tw > w * 0.9f) ts *= w * 0.9f / tw;
        g.setColor(M.alpha(0xFFFFFFFF, pulse));
        g.text("MEISTERSCHAFT", cxs, tp + h * 0.72f + ts * 0.36f, ts, Gfx.ALIGN_CENTER, true);
        // pixel grid
        g.setColor(0x22000000);
        for (float y = tp; y < bt; y += 3) g.fillRect(l, y, r, y + 1);
        g.restore();
    }

    /** Beams of the moving heads sweeping over the sky. */
    private void beams(Gfx g, float t) {
        float zw = 20.8f;
        g.setBlend(Gfx.BLEND_LIGHT);
        int k = 0;
        for (float x = -8.4f; x <= 8.41f; x += 2.8f, k++) {
            float sx = X(x, zw), sy = Y(7.45f, zw);
            float a = -M.PI / 2 + 0.55f * M.sin(t * 0.7f + k * 1.3f) + (x < 0 ? -0.15f : 0.15f);
            float len = 520, w = 26;
            float ex = sx + M.cos(a) * len, ey = sy + M.sin(a) * len;
            float nx = -M.sin(a), ny = M.cos(a);
            P[0] = sx - nx * 3;
            P[1] = sy - ny * 3;
            P[2] = sx + nx * 3;
            P[3] = sy + ny * 3;
            P[4] = ex + nx * w;
            P[5] = ey + ny * w;
            P[6] = ex - nx * w;
            P[7] = ey - ny * w;
            int col = k % 3 == 0 ? 0xFF9FD8FF : (k % 3 == 1 ? 0xFFFFE3A6 : 0xFFE1B3FF);
            g.linearGradient(sx, sy, M.alpha(col, 0.35f), ex, ey, M.alpha(col, 0f));
            g.fillPoly(P, 4);
        }
        g.setBlend(Gfx.BLEND_NORMAL);
    }
}
