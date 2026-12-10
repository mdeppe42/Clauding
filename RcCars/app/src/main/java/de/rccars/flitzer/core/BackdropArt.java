package de.rccars.flitzer.core;

import java.util.Random;

/**
 * Paints the menu scenes of {@link Backdrop}: a race track by day and at dusk, a workshop, a paint
 * shop, a trophy room and an evening stadium. Each scene is seen through a simple perspective camera
 * (screen x = cx + f * x / z, screen y = hy + f * (eye - y) / z) and split into layers by depth. All
 * shapes are own designs drawn in code. One instance paints the layers (on the builder thread),
 * another draws the moving parts on screen, so they never share scratch arrays.
 */
final class BackdropArt extends ScenePainter {
    private RoomArt rooms;
    private StadiumArt stadium;
    /** Fireworks over the stadium (0 = none, 1 = full), set for the award ceremony. */
    float party;

    BackdropArt(int vw, int quality) {
        super(vw, quality);
    }

    RoomArt rooms() {
        if (rooms == null) rooms = new RoomArt(vw, quality);
        return rooms;
    }

    StadiumArt stadium() {
        if (stadium == null) stadium = new StadiumArt(vw, quality);
        return stadium;
    }

    /**
     * The layers of a scene, back to front: parallax factor, top, bottom (virtual pixels) and the
     * resolution of its picture (pixels per virtual pixel at scale 1; low means soft, like out of focus).
     */
    static float[][] layers(int scene) {
        switch (scene) {
            case Backdrop.TRACK:
            case Backdrop.TRACK_DUSK:
                return new float[][]{{0.05f, 120, 335, 0.5f}, {0.18f, 0, 345, 0.85f}, {0.4f, 300, BOT, 0.85f},
                        {0.72f, 330, BOT, 0.8f}, {1.3f, 260, BOT, 0.3f}};
            case Backdrop.WORKSHOP:
            case Backdrop.PAINTSHOP:
            case Backdrop.TROPHIES:
                return RoomArt.layers(scene);
            default:
                return StadiumArt.layers();
        }
    }

    // ------------------------------------------------------------------ painting the layers

    void paint(int scene, int layer, Gfx g, float x0, float x1) {
        switch (scene) {
            case Backdrop.TRACK:
            case Backdrop.TRACK_DUSK:
                track(g, layer, x0, x1, scene == Backdrop.TRACK_DUSK);
                break;
            case Backdrop.WORKSHOP:
            case Backdrop.PAINTSHOP:
            case Backdrop.TROPHIES:
                rooms().paint(scene, layer, g, x0, x1);
                break;
            default:
                stadium().paint(layer, g, x0, x1);
                break;
        }
    }

    // ================================================================== race track

    static final String[] BOARDS = {"RC FLITZER", "VOLLGAS", "TURBO", "BOXENSTOPP", "ZIELFLAGGE", "KURVENKÖNIG",
            "FUNKSTRECKE", "STARTAMPEL"};
    static final int[] BOARD_COLS = {0xFFE53935, 0xFF1E88E5, 0xFFFFB300, 0xFF43A047, 0xFF212121, 0xFF8E24AA,
            0xFFFB8C00, 0xFF00ACC1};
    static final int[] SHIRTS = {0xFFE53935, 0xFF1E88E5, 0xFFFDD835, 0xFF43A047, 0xFFFFFFFF, 0xFFFB8C00,
            0xFF8E24AA, 0xFF00897B, 0xFF263238, 0xFFEC407A, 0xFF90A4AE, 0xFF6D4C41};
    static final int[] SKIN = {0xFFF1C27D, 0xFFE0AC69, 0xFFC68642, 0xFF8D5524, 0xFFFFDBAC};

    /** Track camera: a little above the grass at the near straight, looking over the track at the stands. */
    private void trackCam() {
        cam(250, 700, 6);
    }

    private void track(Gfx g, int layer, float x0, float x1, boolean dusk) {
        trackCam();
        switch (layer) {
            case 0:
                hills(g, x0, x1, dusk);
                break;
            case 1:
                stands(g, x0, x1, dusk);
                break;
            case 2:
                trackGround(g, x0, x1, dusk);
                break;
            case 3:
                tireWall(g, x0, x1, dusk, 11.6f);
                break;
            default:
                trackFront(g, x0, x1, dusk);
                break;
        }
    }

    /** Two ranges of hazy hills, a line of trees, a village with a church and a wind turbine. */
    private void hills(Gfx g, float x0, float x1, boolean dusk) {
        ridge(g, x0, x1, hy + 6, 70, 0.0021f, 11, pick(dusk, 0xFFA8C6D0, 0xFF7A5D8A), hy + 90);
        ridge(g, x0, x1, hy + 8, 44, 0.0034f, 29, pick(dusk, 0xFF86AF95, 0xFF5B456E), hy + 90);
        // village on the near hills
        Random r = new Random(5);
        for (int i = 0; i < 9; i++) {
            float x = x0 + (x1 - x0) * (0.08f + 0.1f * i + r.nextFloat() * 0.05f);
            float base = hy + 4 - 18 * Noise.fbm(x * 0.0034f * 40f, 29 * 7.3f);
            float w = 12 + r.nextFloat() * 10, h = 8 + r.nextFloat() * 7;
            g.setColor(pick(dusk, 0xFFE9E1D3, 0xFF8C7A96));
            g.fillRect(x, base - h, x + w, base + 4);
            g.setColor(pick(dusk, 0xFFB5543C, 0xFF6A3A55));
            quad(g, x - 2, base - h, x + w + 2, base - h, x + w * 0.5f + 1, base - h - 7, x + w * 0.5f - 1, base - h - 7);
            if (dusk && r.nextBoolean()) {
                g.setColor(0xFFFFD27A);
                g.fillRect(x + 3, base - h + 3, x + 6, base - h + 6);
            }
        }
        // church tower
        float cxT = x0 + (x1 - x0) * 0.31f, cb = hy;
        g.setColor(pick(dusk, 0xFFDCD3C4, 0xFF85738F));
        g.fillRect(cxT - 5, cb - 40, cxT + 5, cb + 4);
        g.setColor(pick(dusk, 0xFF4F6E5E, 0xFF4A3550));
        quad(g, cxT - 6, cb - 40, cxT + 6, cb - 40, cxT + 1, cb - 62, cxT - 1, cb - 62);
        // wind turbine tower (the blades turn live)
        float tx = turbineX(x0, x1);
        g.setColor(pick(dusk, 0xFFF4F6F8, 0xFF9C8FB0));
        quad(g, tx - 2.2f, hy + 2, tx + 2.2f, hy + 2, tx + 1, hy - 88, tx - 1, hy - 88);
        // tree line along the horizon
        r = new Random(17);
        int tree = pick(dusk, 0xFF4E7F55, 0xFF3A3050), tree2 = pick(dusk, 0xFF3F6E48, 0xFF2D2640);
        for (float x = x0 - 10; x < x1 + 10; x += 7 + r.nextFloat() * 9) {
            float s = 5 + r.nextFloat() * 8;
            g.setColor(r.nextBoolean() ? tree : tree2);
            g.fillOval(x, hy + 8 - s * 0.6f, s, s * 0.9f);
            if (r.nextFloat() < 0.12f) {
                // a poplar
                g.fillOval(x + 3, hy + 2 - s * 1.6f, s * 0.45f, s * 1.8f);
            }
        }
        g.linearGradient(0, hy - 30, M.alpha(pick(dusk, 0xFFE3F1F6, 0xFFF3A06A), 0f), 0, hy + 12,
                M.alpha(pick(dusk, 0xFFE3F1F6, 0xFFF3A06A), 0.55f));
        g.fillRect(x0, hy - 30, x1, hy + 12);
    }

    float turbineX(float x0, float x1) {
        return x0 + (x1 - x0) * 0.83f;
    }

    private void ridge(Gfx g, float x0, float x1, float base, float amp, float freq, int seed, int col, float bottom) {
        int n = 0;
        float step = 14;
        P[n++] = x0 - 20;
        P[n++] = bottom;
        for (float x = x0 - 20; x <= x1 + 20 && n < P.length - 4; x += step) {
            P[n++] = x;
            P[n++] = base - amp * Noise.fbm(x * freq * 40f, seed * 7.3f);
        }
        P[n++] = x1 + 20;
        P[n++] = bottom;
        g.setColor(col);
        g.fillPoly(P, n / 2);
    }

    /** The main grandstand with its roof, the crowd, banners, floodlight masts and a big screen. */
    /** Left and right end of the grandstand (world x). */
    private float standL() {
        return wx(vw * 0.07f, 61.5f);
    }

    private float standR() {
        return wx(vw * 0.7f, 61.5f);
    }

    private void stands(Gfx g, float x0, float x1, boolean dusk) {
        float zWall = 53.5f, zFront = 61.5f;
        float xl = wx(x0, 90) - 4, xr = wx(x1, 90) + 4;
        float sL = standL(), sR = standR();
        // grass behind the pit wall and the paddock in front of the stand
        g.setColor(pick(dusk, 0xFF79A85E, 0xFF3D4A3E));
        g.fillRect(x0, Y(0, 90), x1, Y(0, zWall) + 2);
        g.setColor(pick(dusk, 0xFF9AA3A8, 0xFF4B4757));
        g.fillRect(x0, Y(0, zFront + 0.1f), x1, Y(0, zWall + 2.5f));
        // trees and the pit building beyond the paddock
        Random tr = new Random(41);
        for (float x = xl; x < xr; x += 3 + tr.nextFloat() * 4) {
            float z = 88 + tr.nextFloat() * 10, h = 5 + tr.nextFloat() * 6, w = 2.5f + tr.nextFloat() * 2.5f;
            g.setColor(pick(dusk, tr.nextBoolean() ? 0xFF5E8F5A : 0xFF4F7F4E, 0xFF2E2A40));
            g.fillOval(X(x, z), Y(h * 0.6f, z), f * w / z, f * h * 0.55f / z);
        }
        pits(g, sR + 2, xr, dusk);
        // back of the stand
        g.setColor(pick(dusk, 0xFFC5CDD3, 0xFF4E4760));
        front(g, sL, sR, 0, 16.5f, 78);
        g.setColor(pick(dusk, 0xFF9AA4AC, 0xFF3A3450));
        side(g, sR, 61.5f, 78, 0, 16.5f);
        // tiers with the crowd, back to front
        int rows = 9;
        Random r = new Random(23);
        for (int i = rows - 1; i >= 0; i--) {
            float zf = zFront + 0.5f + i * 1.65f, y = 2.4f + i * 1.15f;
            int seat = i % 2 == 0 ? pick(dusk, 0xFF1E5FA8, 0xFF243A66) : pick(dusk, 0xFF2471BF, 0xFF2A4577);
            if (y < eye) {
                g.setColor(seat);
                quad(g, X(sL, zf), Y(y, zf), X(sR, zf), Y(y, zf), X(sR, zf + 1.65f), Y(y, zf + 1.65f), X(sL, zf + 1.65f),
                        Y(y, zf + 1.65f));
            }
            g.setColor(pick(dusk, 0xFFB0B8BF, 0xFF4A4458));
            front(g, sL, sR, y - 1.15f, y, zf);
            // people
            float pz = zf + 0.7f, pw = 0.5f;
            float sxl = sL + 0.3f, sxr = sR - 0.6f;
            for (float x = sxl; x < sxr; x += pw + r.nextFloat() * 0.25f) {
                if (r.nextFloat() < 0.13f) continue;
                int shirt = SHIRTS[r.nextInt(SHIRTS.length)];
                if (dusk) shirt = M.mix(shirt, 0xFF2A2440, 0.45f);
                float bx = X(x, pz), bw = Math.max(1.2f, f * 0.42f / pz);
                float top = Y(y + 0.8f, pz), bot = Y(y - 0.05f, pz);
                g.setColor(shirt);
                g.fillRoundRect(bx, top, bx + bw, bot, bw * 0.3f);
                int skin = SKIN[r.nextInt(SKIN.length)];
                if (dusk) skin = M.mix(skin, 0xFF3A2E48, 0.45f);
                g.setColor(skin);
                float hr = Math.max(0.7f, f * 0.15f / pz);
                g.fillCircle(bx + bw / 2, top - hr * 0.8f, hr);
                if (r.nextFloat() < 0.1f) {
                    // an arm up
                    g.setColor(skin);
                    g.fillRect(bx + bw * 0.8f, top - hr * 3.2f, bx + bw * 0.8f + Math.max(0.8f, bw * 0.22f), top);
                }
            }
        }
        // front wall with banners
        float wz = zFront;
        g.setColor(pick(dusk, 0xFFECEFF1, 0xFF5A5470));
        front(g, sL, sR, 0, 2.45f, wz);
        float bw = 9.5f;
        int k = 0;
        for (float x = (float) Math.floor(sL / bw) * bw; x < sR - bw * 0.5f; x += bw, k++) {
            if (x < sL - 0.1f) continue;
            int idx = M.clamp((int) Math.floor(x / bw), -1000, 1000);
            int c = BOARD_COLS[((idx % BOARD_COLS.length) + BOARD_COLS.length) % BOARD_COLS.length];
            if (dusk) c = M.mix(c, 0xFF241C36, 0.35f);
            g.setColor(c);
            front(g, x + 0.2f, x + bw - 0.2f, 0.35f, 2.15f, wz);
            String s = BOARDS[((idx % BOARDS.length) + BOARDS.length) % BOARDS.length];
            float size = f * 1.0f / wz;
            float avail = (X(x + bw - 0.6f, wz) - X(x + 0.6f, wz));
            float tw = g.textWidth(s, size, true);
            if (tw > avail) size *= avail / tw;
            int tc = c == 0xFF212121 || dusk ? 0xFFFFD740 : 0xFFFFFFFF;
            g.setColor(tc);
            g.text(s, X(x + bw / 2, wz), Y(1.35f, wz) + size * 0.36f, size, Gfx.ALIGN_CENTER, true);
        }
        // roof: dark underside, light front edge, columns
        g.linearGradient(0, Y(15.5f, 60), pick(dusk, 0xFF59616B, 0xFF231E33), 0, Y(17.5f, 82), pick(dusk, 0xFF3A4048, 0xFF15121F));
        quad(g, X(sL - 1, 60), Y(15.5f, 60), X(sR + 1, 60), Y(15.5f, 60), X(sR + 1, 82), Y(17.5f, 82), X(sL - 1, 82),
                Y(17.5f, 82));
        g.setColor(pick(dusk, 0xFFF5F7F8, 0xFF6C6585));
        front(g, sL - 1, sR + 1, 15.4f, 17.1f, 60);
        g.setColor(pick(dusk, 0xFFE53935, 0xFF9B3550));
        front(g, sL - 1, sR + 1, 15.4f, 15.9f, 60);
        g.setColor(pick(dusk, 0xFF8D99A3, 0xFF3C3650));
        for (float x = sL + 0.5f; x < sR; x += (sR - sL - 1) / 4f) {
            front(g, x - 0.3f, x + 0.3f, 2.4f, 15.4f, 61);
        }
        // pit wall with a catch fence
        g.setColor(pick(dusk, 0xFFF2F4F5, 0xFF6E6A80));
        front(g, xl, xr, 0, 1.25f, zWall);
        g.setColor(pick(dusk, 0xFF1565C0, 0xFF2B3A6E));
        front(g, xl, xr, 0.45f, 0.75f, zWall);
        fence(g, x0, x1, zWall, 1.25f, 3.6f, 6f, pick(dusk, 0x40333B44, 0x40100C1C), pick(dusk, 0xFF8A949C, 0xFF3E3A50));
        // floodlight masts at both sides
        mast(g, x0 + (x1 - x0) * 0.035f, 70, dusk);
        mast(g, x0 + (x1 - x0) * 0.965f, 70, dusk);
        // big screen on the right
        float sl = scoreLeft(), sr = scoreRight();
        g.setColor(pick(dusk, 0xFF37474F, 0xFF1C1A28));
        g.fillRect(sl - 6, scoreTop() - 6, sr + 6, scoreBottom() + 6);
        g.fillRect((sl + sr) / 2 - 8, scoreBottom(), (sl + sr) / 2 + 8, Y(15, 84));
        g.setColor(0xFF0B0E12);
        g.fillRect(sl, scoreTop(), sr, scoreBottom());
        // a start light tower on the pit wall
        float lx = -26;
        g.setColor(pick(dusk, 0xFF455A64, 0xFF27243A));
        front(g, lx - 0.45f, lx + 0.45f, 1.25f, 7.5f, zWall - 0.2f);
        front(g, lx - 1.6f, lx + 1.6f, 6.4f, 7.8f, zWall - 0.2f);
    }

    float scoreLeft() {
        trackCam();
        return X(standR() + 4, 84);
    }

    float scoreRight() {
        trackCam();
        return X(standR() + 24, 84);
    }

    float scoreTop() {
        trackCam();
        return Y(26, 84);
    }

    float scoreBottom() {
        trackCam();
        return Y(18.5f, 84);
    }

    /** Garages of the pit lane: a low building with doors and a sign. */
    private void pits(Gfx g, float xl, float xr, boolean dusk) {
        float z = 66, h = 4.6f;
        g.setColor(pick(dusk, 0xFFE8ECEF, 0xFF5B5672));
        front(g, xl, xr, 0, h, z);
        g.setColor(pick(dusk, 0xFF37474F, 0xFF221F30));
        front(g, xl, xr, h, h + 0.5f, z);
        for (float x = xl + 1; x + 4 < xr; x += 5.5f) {
            g.setColor(pick(dusk, 0xFF90A4AE, 0xFF3C3852));
            front(g, x, x + 4, 0, 3.2f, z - 0.01f);
            g.setColor(pick(dusk, 0x22000000, 0x33000000));
            for (float y = 0.4f; y < 3.2f; y += 0.4f) front(g, x, x + 4, y, y + 0.07f, z - 0.02f);
            if (dusk) {
                g.setColor(0x66FFE0A0);
                front(g, x, x + 4, 0, 0.4f, z - 0.03f);
            }
        }
        g.setColor(pick(dusk, 0xFFE53935, 0xFF8E2C3E));
        front(g, xl, xr, h - 0.5f, h - 0.15f, z - 0.02f);
    }

    /** A floodlight mast with its lamp head, standing at screen x sx and depth z. */
    private void mast(Gfx g, float sx, float z, boolean dusk) {
        float x = wx(sx, z);
        int col = pick(dusk, 0xFF9AA5AE, 0xFF3D3852);
        g.setColor(col);
        quad(g, X(x - 0.7f, z), Y(0, z), X(x + 0.7f, z), Y(0, z), X(x + 0.3f, z), Y(28, z), X(x - 0.3f, z), Y(28, z));
        // lattice
        g.setColor(M.darker(col, 0.25f));
        g.setStrokeWidth(Math.max(1f, f * 0.08f / z));
        for (float y = 1; y < 27; y += 2.2f) {
            float w0 = 0.7f - 0.4f * y / 28f, w1 = 0.7f - 0.4f * (y + 2.2f) / 28f;
            g.line(X(x - w0, z), Y(y, z), X(x + w1, z), Y(y + 2.2f, z));
            g.line(X(x + w0, z), Y(y, z), X(x - w1, z), Y(y + 2.2f, z));
        }
        // head
        g.setColor(pick(dusk, 0xFF5F6B74, 0xFF2A2638));
        front(g, x - 3.6f, x + 3.6f, 27, 31.5f, z);
        for (int j = 0; j < 2; j++) {
            for (int i = 0; i < 4; i++) {
                float lx = x - 2.7f + i * 1.8f, ly = 28.2f + j * 2.1f;
                g.setColor(pick(dusk, 0xFFE8EEF2, 0xFFFFF6D8));
                g.fillCircle(X(lx, z), Y(ly, z), f * 0.72f / z);
            }
        }
    }

    /** A chain-link fence between posts along depth z. */
    private void fence(Gfx g, float x0, float x1, float z, float y0, float y1, float post, int mesh, int postCol) {
        float xl = wx(x0, z) - 1, xr = wx(x1, z) + 1;
        g.setColor(mesh);
        g.setStrokeWidth(Math.max(0.7f, f * 0.03f / z));
        float d = y1 - y0, step = 0.45f;
        for (float x = (float) Math.floor((xl - d) / step) * step; x < xr; x += step) {
            g.line(X(x, z), Y(y0, z), X(x + d, z), Y(y1, z));
            g.line(X(x + d, z), Y(y0, z), X(x, z), Y(y1, z));
        }
        g.setColor(postCol);
        g.setStrokeWidth(Math.max(1f, f * 0.1f / z));
        g.line(X(xl, z), Y(y1, z), X(xr, z), Y(y1, z));
        for (float x = (float) Math.floor(xl / post) * post; x < xr; x += post) {
            front(g, x - 0.08f, x + 0.08f, y0, y1 + 0.1f, z);
        }
    }

    // the course: main straight at z 41..51 (left to right), a hairpin round (18, 31) on the right,
    // the near straight at z 11..21 back to the left
    static final float HP_X = 18, HP_Z = 32, HP_R = 14, HALF = 5;

    private void trackGround(Gfx g, float x0, float x1, boolean dusk) {
        float zFar = 53.5f, zNear = 8.5f;
        float top = Y(0, zFar);
        g.linearGradient(0, top, pick(dusk, 0xFF89B86E, 0xFF3F5240), 0, Game.VH, pick(dusk, 0xFF4E8F3A, 0xFF27392A));
        g.fillRect(x0, top - 1, x1, BOT);
        // mowing stripes running towards the horizon
        float xa = wx(x0, zFar) - 6, xb = wx(x1, zFar) + 6;
        g.setColor(pick(dusk, 0x18FFFFFF, 0x10FFFFFF));
        for (float x = (float) Math.floor(xa / 6f) * 6f; x < xb; x += 6f) {
            ground(g, 0, x, zFar, x + 3, zFar, x + 3, zNear, x, zNear);
        }
        int asphalt = pick(dusk, 0xFF5C6068, 0xFF34333F), far = pick(dusk, 0xFF7D8288, 0xFF46424F);
        // gravel trap outside the hairpin
        ring(g, HP_R + HALF + 1.2f, HP_R + HALF + 8f, 0.25f, M.PI - 0.25f, pick(dusk, 0xFFD9C59A, 0xFF6A5A58), 18);
        // asphalt
        float zl = HP_Z + HP_R, xs = wx(x0, zl + HALF) - 8;
        g.linearGradient(0, Y(0, zl + HALF), far, 0, Y(0, zl - HALF), asphalt);
        ground(g, 0, xs, zl + HALF, HP_X, zl + HALF, HP_X, zl - HALF, xs, zl - HALF);
        g.setColor(asphalt);
        ring(g, HP_R - HALF, HP_R + HALF, 0, M.PI, asphalt, 28);
        float zn = HP_Z - HP_R, xn = wx(x0, zn - HALF) - 8;
        g.linearGradient(0, Y(0, zn + HALF), asphalt, 0, Y(0, zn - HALF), M.darker(asphalt, 0.08f));
        ground(g, 0, xn, zn + HALF, HP_X, zn + HALF, HP_X, zn - HALF, xn, zn - HALF);
        // rubber on the racing line
        g.setColor(0x16000000);
        ground(g, 0, xs, zl + 1.2f, HP_X, zl + 1.2f, HP_X, zl - 1.8f, xs, zl - 1.8f);
        ground(g, 0, xn, zn + 1.5f, HP_X, zn + 1.5f, HP_X, zn - 1.5f, xn, zn - 1.5f);
        // white edge lines
        int white = pick(dusk, 0xFFF4F4F4, 0xFFB9B4C8);
        g.setColor(white);
        for (int e = -1; e <= 1; e += 2) {
            float z = zl + e * (HALF - 0.15f);
            ground(g, 0, xs, z + 0.14f, HP_X, z + 0.14f, HP_X, z - 0.14f, xs, z - 0.14f);
            z = zn + e * (HALF - 0.15f);
            ground(g, 0, xn, z + 0.14f, HP_X, z + 0.14f, HP_X, z - 0.14f, xn, z - 0.14f);
        }
        // kerbs in the hairpin
        kerb(g, HP_R + HALF, HP_R + HALF + 1.2f, dusk);
        kerb(g, HP_R - HALF - 1.2f, HP_R - HALF, dusk);
        // start / finish line and grid boxes
        float sx = -16;
        for (int row = 0; row < 2; row++) {
            for (int c = 0; c < 10; c++) {
                g.setColor(((row + c) & 1) == 0 ? white : 0xFF1B1B1B);
                float za = zl - HALF + c * 1f, xa2 = sx + row * 0.7f;
                ground(g, 0, xa2, za + 1, xa2 + 0.7f, za + 1, xa2 + 0.7f, za, xa2, za);
            }
        }
        g.setColor(M.alpha(white, 0.85f));
        for (int i = 0; i < 4; i++) {
            float bx = sx - 6 - i * 6, bz = zl + (i % 2 == 0 ? 2.4f : -2.4f);
            ground(g, 0, bx, bz + 1.2f, bx + 0.2f, bz + 1.2f, bx + 0.2f, bz - 1.2f, bx, bz - 1.2f);
            ground(g, 0, bx, bz + 1.2f, bx + 1.6f, bz + 1.2f, bx + 1.6f, bz + 1.0f, bx, bz + 1.0f);
        }
        // skid marks into the hairpin
        g.setColor(0x26000000);
        g.setStrokeWidth(2f);
        for (int s = 0; s < 3; s++) {
            float r0 = HP_R + 1.5f - s * 1.4f;
            float pa = 0.15f + s * 0.1f;
            float lx2 = 0, ly2 = 0;
            for (int i = 0; i <= 10; i++) {
                float ph = pa + i * 0.06f;
                float x = HP_X + r0 * M.sin(ph), z = HP_Z + r0 * M.cos(ph);
                float px = X(x, z), py = Y(0, z);
                if (i > 0) g.line(lx2, ly2, px, py);
                lx2 = px;
                ly2 = py;
            }
        }
    }

    /** A ring segment on the ground round the hairpin center (angle 0 = the far side). */
    private void ring(Gfx g, float r0, float r1, float a0, float a1, int col, int seg) {
        g.setColor(col);
        for (int i = 0; i < seg; i++) {
            float pa = a0 + (a1 - a0) * i / seg, pb = a0 + (a1 - a0) * (i + 1) / seg;
            ground(g, 0, HP_X + r0 * M.sin(pa), HP_Z + r0 * M.cos(pa), HP_X + r1 * M.sin(pa), HP_Z + r1 * M.cos(pa),
                    HP_X + r1 * M.sin(pb) + 0.02f, HP_Z + r1 * M.cos(pb), HP_X + r0 * M.sin(pb) + 0.02f, HP_Z + r0 * M.cos(pb));
        }
    }

    private void kerb(Gfx g, float r0, float r1, boolean dusk) {
        int n = 22;
        for (int i = 0; i < n; i++) {
            int col = (i & 1) == 0 ? pick(dusk, 0xFFE53935, 0xFF8E2C3E) : pick(dusk, 0xFFF5F5F5, 0xFFB8B2C8);
            ring(g, r0, r1, M.PI * i / n, M.PI * (i + 1) / n, col, 1);
        }
    }

    /** A wall of stacked tires (painted red and white) at depth z, with a catch fence on top. */
    private void tireWall(Gfx g, float x0, float x1, boolean dusk, float z) {
        float xl = wx(x0, z) - 1, xr = wx(x1, z) + 1;
        // grass in front of the wall
        g.linearGradient(0, Y(0, z), pick(dusk, 0xFF4F8E3C, 0xFF29392B), 0, Game.VH, pick(dusk, 0xFF3F7A30, 0xFF1F2D21));
        g.fillRect(x0, Y(0, z) - 2, x1, BOT);
        float tw = 0.62f, th = 1.05f;
        int i = (int) Math.floor(xl / tw);
        for (float x = i * tw; x < xr; x += tw, i++) {
            boolean painted = ((i / 2) & 1) == 0;
            int body = painted ? pick(dusk, 0xFFC0453F, 0xFF62283A) : pick(dusk, 0xFFE4E6E8, 0xFF847F94);
            int rubber = pick(dusk, 0xFF1D1F22, 0xFF0E0D14);
            float l = X(x, z), r = X(x + tw, z), t = Y(th, z), b = Y(0, z);
            g.setColor(rubber);
            g.fillRoundRect(l, t, r + 0.5f, b, (r - l) * 0.2f);
            // the painted outer band of every tire
            int rows = 3;
            for (int k = 0; k < rows; k++) {
                float y0 = Y(th * (k + 0.18f) / rows, z), y1 = Y(th * (k + 0.82f) / rows, z);
                g.setColor(body);
                g.fillRoundRect(l + 1, y1, r - 0.5f, y0, (y0 - y1) * 0.4f);
                g.setColor(0x22000000);
                g.fillRect(l + 1, (y0 + y1) / 2, r - 0.5f, y0);
            }
            // top: the hole of the top tire
            float topY = t, ry = (Y(th, z + tw) - topY);
            g.setColor(rubber);
            g.fillOval((l + r) / 2, topY, (r - l) / 2, Math.abs(ry) * 0.5f + 1);
            g.setColor(0xFF050506);
            g.fillOval((l + r) / 2, topY, (r - l) * 0.22f, Math.abs(ry) * 0.22f + 0.5f);
        }
        fence(g, x0, x1, z, th, 2.6f, 5f, pick(dusk, 0x302B3036, 0x30100C1C), pick(dusk, 0xFF7F8A92, 0xFF34304A));
    }

    /** Close to the camera and out of focus: a stack of tires on the left, a flag pole on the right. */
    private void trackFront(Gfx g, float x0, float x1, boolean dusk) {
        float z = 6.4f;
        // tire stack at the left
        float lx = wx(20, z) - 0.9f;
        int rubber = pick(dusk, 0xFF222428, 0xFF100F17);
        for (int k = 0; k < 4; k++) {
            float y0 = k * 0.62f, y1 = y0 + 0.62f;
            float l = X(lx, z), r = X(lx + 1.9f, z);
            g.setColor(rubber);
            g.fillRoundRect(l, Y(y1, z), r, Y(y0, z), 18);
            g.setColor(0x33FFFFFF);
            g.fillRoundRect(l + 8, Y(y1, z) + 6, r - 8, Y(y1, z) + 14, 6);
        }
        float tl = X(lx, z), tr = X(lx + 1.9f, z), tt = Y(4 * 0.62f, z);
        g.setColor(M.lighter(rubber, 0.1f));
        g.fillOval((tl + tr) / 2, tt, (tr - tl) / 2, 18);
        g.setColor(0xFF050506);
        g.fillOval((tl + tr) / 2, tt, (tr - tl) * 0.24f, 8);
        // flag pole on the right with a checkered flag
        float px = wx(vw - 70, z);
        g.setColor(pick(dusk, 0xFFCFD8DC, 0xFF6B6680));
        front(g, px - 0.06f, px + 0.06f, 0, 6.2f, z);
        float fl = X(px + 0.06f, z), ft = Y(6.1f, z), cw = f * 0.34f / z;
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 5; c++) {
                g.setColor(((r + c) & 1) == 0 ? 0xFFF5F5F5 : 0xFF151515);
                float wave = 6 * M.sin(c * 0.9f);
                g.fillRect(fl + c * cw, ft + r * cw + wave, fl + (c + 1) * cw + 0.5f, ft + (r + 1) * cw + wave + 0.5f);
            }
        }
    }

    // ------------------------------------------------------------------ live: sky, moving things, finish

    /** The sky (or the far wall of a room) with its moving parts, behind all layers. */
    void sky(Gfx g, int scene, float vw, float t, float shift) {
        switch (scene) {
            case Backdrop.TRACK:
            case Backdrop.TRACK_DUSK: {
                boolean dusk = scene == Backdrop.TRACK_DUSK;
                if (dusk) {
                    g.linearGradient(0, 0, 0xFF1C2556, 0, 150, 0xFF6A3F7C);
                    g.fillRect(0, 0, vw, 150);
                    g.linearGradient(0, 149, 0xFF6A3F7C, 0, 290, 0xFFF3925A);
                    g.fillRect(0, 149, vw, Game.VH);
                    // low sun
                    float sx = vw * 0.2f + shift;
                    g.radialGradient(sx, 238, 260, 0x88FFB061, 0x00FFB061);
                    g.fillCircle(sx, 238, 260);
                    g.setColor(0xFFFFD08A);
                    g.fillCircle(sx, 238, 30);
                    stars(g, vw, t, 0, 120);
                } else {
                    g.linearGradient(0, 0, 0xFF2F7BD0, 0, 280, 0xFFC4E5F5);
                    g.fillRect(0, 0, vw, Game.VH);
                    float sx = vw * 0.16f + shift;
                    g.radialGradient(sx, 72, 190, 0x66FFF6D8, 0x00FFF6D8);
                    g.fillCircle(sx, 72, 190);
                    g.setColor(0xFFFFFBEA);
                    g.fillCircle(sx, 72, 26);
                }
                clouds(g, vw, t, shift, dusk);
                break;
            }
            case Backdrop.WORKSHOP:
            case Backdrop.PAINTSHOP:
            case Backdrop.TROPHIES:
                rooms().sky(g, scene, vw, t);
                break;
            default:
                stadium().sky(g, vw, t, shift, party);
                break;
        }
    }

    private void stars(Gfx g, float vw, float t, float y0, float y1) {
        Random r = new Random(77);
        for (int i = 0; i < 60; i++) {
            float x = r.nextFloat() * vw, y = y0 + r.nextFloat() * (y1 - y0);
            float tw = 0.5f + 0.5f * M.sin(t * (1.5f + r.nextFloat() * 2) + i);
            g.setColor(M.alpha(0xFFFFFFFF, 0.25f + 0.5f * tw * (1f - (y - y0) / (y1 - y0))));
            g.fillCircle(x, y, 1.1f + r.nextFloat());
        }
    }

    private void clouds(Gfx g, float vw, float t, float shift, boolean dusk) {
        Random r = new Random(31);
        float span = vw + 520;
        for (int i = 0; i < 6; i++) {
            float speed = 4 + r.nextFloat() * 6, y = 36 + r.nextFloat() * 150, s = 0.7f + r.nextFloat() * 0.8f;
            float x = ((r.nextFloat() * span + t * speed) % span) - 260 + shift * (1 + s);
            int top = dusk ? 0xFFF7B38A : 0xFFFFFFFF, bottom = dusk ? 0xFFA0587E : 0xFFD7E6F0;
            float a = dusk ? 0.75f : 0.92f;
            for (int k = 0; k < 6; k++) {
                float ox = (k - 2.5f) * 26 * s, oy = -M.sin(k * 0.55f + 0.3f) * 16 * s;
                float rad = (24 + ((k * 7 + i * 3) % 5) * 5) * s;
                g.linearGradient(0, y + oy - rad, M.alpha(top, a), 0, y + oy + rad, M.alpha(bottom, a));
                g.fillCircle(x + ox, y + oy, rad);
            }
        }
    }

    /** Moving things of a layer (drawn in the layer's coordinates). */
    void live(int scene, int layer, Gfx g, float t, Backdrop.Built b) {
        switch (scene) {
            case Backdrop.TRACK:
            case Backdrop.TRACK_DUSK:
                trackLive(g, layer, t, b, scene == Backdrop.TRACK_DUSK);
                break;
            case Backdrop.WORKSHOP:
            case Backdrop.PAINTSHOP:
            case Backdrop.TROPHIES:
                rooms().live(scene, layer, g, t, b);
                break;
            default:
                stadium().live(layer, g, t, b);
                break;
        }
    }

    private void trackLive(Gfx g, int layer, float t, Backdrop.Built b, boolean dusk) {
        trackCam();
        if (layer == 0) {
            // turning blades of the wind turbine
            float tx = turbineX(b.x0[0], b.x0[0] + b.w[0]), ty = hy - 88;
            g.setColor(dusk ? 0xFFA597BA : 0xFFFFFFFF);
            for (int k = 0; k < 3; k++) {
                float a = t * 1.3f + k * M.TAU / 3;
                quad(g, tx, ty - 1.5f, tx, ty + 1.5f, tx + M.cos(a) * 34 + M.sin(a) * 1.2f, ty + M.sin(a) * 34,
                        tx + M.cos(a) * 34 - M.sin(a) * 1.2f, ty + M.sin(a) * 34);
            }
            g.fillCircle(tx, ty, 2.6f);
        } else if (layer == 1) {
            // flags on the roof
            for (int i = -2; i <= 2; i++) flag(g, i * 26f, 60f, 17.1f, t, i);
            // big screen
            scoreboard(g, t, dusk);
            if (dusk) {
                floodGlow(g, b.x0[1] + b.w[1] * 0.035f, t);
                floodGlow(g, b.x0[1] + b.w[1] * 0.965f, t);
                // camera flashes in the crowd
                Random r = new Random((long) (t * 7));
                for (int i = 0; i < 3; i++) {
                    float x = b.x0[1] + r.nextFloat() * b.w[1], y = Y(2.4f + r.nextFloat() * 9, 64 + r.nextFloat() * 12);
                    g.radialGradient(x, y, 9, 0xEEFFFFFF, 0x00FFFFFF);
                    g.fillCircle(x, y, 9);
                }
            }
        } else if (layer == 2) {
            cars(g, t, b.cars, dusk);
        }
    }

    private void floodGlow(Gfx g, float sx, float t) {
        float z = 70, x = wx(sx, z);
        float lx = X(x, z), ly = Y(29.3f, z);
        g.setBlend(Gfx.BLEND_LIGHT);
        g.radialGradient(lx, ly, 120, 0x99FFF3C4, 0x00FFF3C4);
        g.fillCircle(lx, ly, 120);
        g.setBlend(Gfx.BLEND_NORMAL);
    }

    private static final int[] FLAG_COLS = {0xFFE53935, 0xFFFFC107, 0xFF1E88E5, 0xFF43A047, 0xFFFFFFFF};

    private void flag(Gfx g, float x, float z, float y, float t, int i) {
        float px = X(x, z), base = Y(y, z), top = Y(y + 4.6f, z);
        g.setColor(0xFFCFD8DC);
        g.setStrokeWidth(1.6f);
        g.line(px, base, px, top);
        int col = FLAG_COLS[(i + 5) % FLAG_COLS.length];
        float fw = f * 2.6f / z, fh = f * 1.5f / z;
        int n = 6;
        for (int k = 0; k < n; k++) {
            float a = k / (float) n, b = (k + 1) / (float) n;
            float wa = M.sin(t * 5f - a * 4f + i) * fh * 0.22f * a, wb = M.sin(t * 5f - b * 4f + i) * fh * 0.22f * b;
            g.setColor(k % 2 == 0 ? col : M.darker(col, 0.12f));
            quad(g, px + a * fw, top + wa, px + b * fw, top + wb, px + b * fw, top + fh + wb, px + a * fw, top + fh + wa);
        }
    }

    private void scoreboard(Gfx g, float t, boolean dusk) {
        float l = scoreLeft(), r = scoreRight(), tp = scoreTop(), bt = scoreBottom();
        float w = r - l, h = bt - tp;
        g.save();
        g.clipRect(l, tp, r, bt);
        g.linearGradient(l, tp, 0xFF0D2B55, l, bt, 0xFF06142A);
        g.fillRect(l, tp, r, bt);
        // a moving checkered band and the name
        float cs = h / 6f;
        float off = (t * 40f) % (cs * 2);
        for (int row = 0; row < 2; row++) {
            for (float x = l - cs * 2 + off; x < r; x += cs) {
                int k = (int) Math.floor((x - l + 1000 * cs) / cs) + row;
                g.setColor((k & 1) == 0 ? 0xFFFFFFFF : 0xFF111111);
                g.fillRect(x, bt - cs * (2 - row), x + cs, bt - cs * (1 - row));
            }
        }
        float pulse = 0.85f + 0.15f * M.sin(t * 3f);
        g.setColor(M.alpha(0xFFFFD740, pulse));
        g.text("RC FLITZER", (l + r) / 2, tp + h * 0.52f, h * 0.36f, Gfx.ALIGN_CENTER, true);
        g.restore();
        if (dusk) {
            g.setBlend(Gfx.BLEND_LIGHT);
            g.radialGradient((l + r) / 2, (tp + bt) / 2, w * 0.7f, 0x403F8CFF, 0x003F8CFF);
            g.fillCircle((l + r) / 2, (tp + bt) / 2, w * 0.7f);
            g.setBlend(Gfx.BLEND_NORMAL);
        }
    }

    // ------------------------------------------------------------------ cars on the track

    /** Pictures of a few cars from all sides, seen from a little above (for the race track scenes). */
    static final class Cars {
        static final int YAWS = 12;
        final GImage[][] img;
        final int[][][] org;
        final float q;
        final float[] len;

        Cars(int n, float q) {
            img = new GImage[n][YAWS];
            org = new int[n][YAWS][];
            len = new float[n];
            this.q = q;
        }

        void dispose() {
            for (int i = 0; i < img.length; i++) {
                for (int k = 0; k < YAWS; k++) {
                    if (img[i][k] != null) img[i][k].dispose();
                    img[i][k] = null;
                }
            }
        }
    }

    /** Scene units per game unit: a car about 50 game units long is 4 units long in the scenes. */
    static final float CAR_SCALE = 0.08f;

    Cars bakeCars(Game game, int scene) {
        if (scene != Backdrop.TRACK && scene != Backdrop.TRACK_DUSK) return null;
        Settings st = game.settings;
        int n = 3;
        float q = quality == 2 ? 3.1f : 2.2f;
        q *= Math.max(0.6f, Math.min(1.5f, game.scale)) / 1.5f;
        Cars c = new Cars(n, q);
        int[] o = new int[2];
        for (int i = 0; i < n; i++) {
            int car = (st.car + i) % CarSpec.ALL.length;
            CarSpec cs = st.tunedCar(car);
            int color = i == 0 ? CarSpec.COLORS[st.color] : CarSpec.COLORS[(st.color + 2 + i * 3) % CarSpec.COLORS.length];
            Design d = i == 0 ? game.designs[car] : null;
            c.len[i] = cs.length;
            for (int k = 0; k < Cars.YAWS; k++) {
                GImage img = CarBaker.still(game.platform, cs.style, cs.length, cs.width, color, d, 3 + i * 4,
                        k * M.TAU / Cars.YAWS, 15f, q, 2, o);
                c.img[i][k] = img;
                c.org[i][k] = new int[]{o[0], o[1]};
            }
        }
        return c;
    }

    private static final float LAP_A = 80f, LAP_C = 60f;
    private final float[] carZ = new float[3], carX = new float[3], carH = new float[3];
    private final int[] carYaw = new int[3], carOrder = new int[3];

    /** Three cars racing round the course: along the main straight, through the hairpin, back. */
    private void cars(Gfx g, float t, Cars c, boolean dusk) {
        if (c == null) return;
        float speed = 30f;
        float lapB = M.PI * HP_R, total = LAP_A + lapB + LAP_C + 40f;
        int n = c.img.length;
        float[] lane = {-1.8f, 1.6f, 0.2f};
        float[] gap = {0f, 8f, 105f};
        for (int i = 0; i < n; i++) {
            float s = ((t * speed - gap[i]) % total + total) % total;
            float x, z, hx, hz;
            float r = HP_R + lane[i];
            if (s < LAP_A) {
                x = HP_X - LAP_A + s;
                z = HP_Z + r;
                hx = 1;
                hz = 0;
            } else if (s < LAP_A + M.PI * r) {
                float ph = (s - LAP_A) / r;
                x = HP_X + r * M.sin(ph);
                z = HP_Z + r * M.cos(ph);
                hx = M.cos(ph);
                hz = -M.sin(ph);
            } else {
                float u = s - LAP_A - M.PI * r;
                x = HP_X - u;
                z = HP_Z - r;
                hx = -1;
                hz = 0;
            }
            carX[i] = x;
            carZ[i] = z;
            float yaw = (float) Math.atan2(-hz, hx) - (float) Math.atan2(x, z);
            int k = Math.round(yaw / (M.TAU / Cars.YAWS));
            carYaw[i] = ((k % Cars.YAWS) + Cars.YAWS) % Cars.YAWS;
            carH[i] = (float) Math.atan2(-hz, hx);
            carOrder[i] = i;
        }
        // far ones first
        for (int a = 1; a < n; a++) {
            int v = carOrder[a];
            int j = a - 1;
            while (j >= 0 && carZ[carOrder[j]] < carZ[v]) {
                carOrder[j + 1] = carOrder[j];
                j--;
            }
            carOrder[j + 1] = v;
        }
        for (int a = 0; a < n; a++) {
            int i = carOrder[a];
            GImage img = c.img[i][carYaw[i]];
            if (img == null) continue;
            float z = carZ[i], sx = X(carX[i], z), sy = Y(0, z);
            if (sx < -300 || sx > vw + 300) continue;
            float px = f / z * CAR_SCALE;
            float sc = px / c.q;
            int[] o = c.org[i][carYaw[i]];
            // shadow
            g.setColor(0x40000000);
            g.fillOval(sx, sy, c.len[i] * 0.55f * px, c.len[i] * 0.16f * px);
            g.image(img, 0, 0, img.width(), img.height(), sx - o[0] * sc, sy - o[1] * sc, img.width() * sc, img.height() * sc);
            if (dusk) {
                float hx = M.cos(carH[i]), hz = -M.sin(carH[i]);
                float lx = carX[i] + hx * 2.4f, lz = z + hz * 2.4f;
                if (lz > 1) {
                    g.setBlend(Gfx.BLEND_LIGHT);
                    float gx = X(lx + hx * 3f, lz + hz * 3f), gy = Y(0, lz + hz * 3f);
                    g.radialGradient(gx, gy, px * 60, 0x66FFF2C8, 0x00FFF2C8);
                    g.fillOval(gx, gy, px * 60, px * 14);
                    g.setBlend(Gfx.BLEND_NORMAL);
                }
            }
        }
    }

    // ------------------------------------------------------------------ on top

    /** Darkens the top and the bottom a little so titles and buttons stand out. */
    void finish(Gfx g, int scene, float vw, float t) {
        g.linearGradient(0, 0, 0x99081226, 0, 170, 0x00081226);
        g.fillRect(0, 0, vw, 170);
        g.linearGradient(0, 560, 0x00050A14, 0, Game.VH, 0x80050A14);
        g.fillRect(0, 560, vw, Game.VH);
        g.radialGradient(vw / 2, Game.VH * 0.5f, vw * 0.75f, 0x00000000, 0x55000000);
        g.fillRect(0, 0, vw, Game.VH);
    }
}
