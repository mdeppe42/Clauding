package de.rccars.flitzer.core;

import java.util.Random;

/**
 * The indoor menu scenes, seen from inside the room towards its back wall: the workshop (tuning),
 * the paint shop (design) and the trophy hall (challenges). The side walls, the ceiling and the floor
 * show at the edges of the screen around the menu panels, so most of the detail sits there. All
 * shapes are own designs drawn in code.
 */
final class RoomArt extends ScenePainter {
    /** Half width, back wall depth and ceiling height of the current room. */
    private float rw, rzb, rh;

    RoomArt(int vw, int quality) {
        super(vw, quality);
    }

    static float[][] layers(int scene) {
        switch (scene) {
            case Backdrop.WORKSHOP:
                return new float[][]{{0.08f, 0, BOT, 0.65f}, {0.26f, 60, BOT, 0.85f}, {0.5f, 0, 360, 0.8f},
                        {1.25f, 300, BOT, 0.3f}};
            case Backdrop.PAINTSHOP:
                return new float[][]{{0.08f, 0, BOT, 0.65f}, {0.26f, 60, BOT, 0.85f}, {0.5f, 0, 330, 0.8f},
                        {1.3f, 300, BOT, 0.3f}};
            default:
                return new float[][]{{0.08f, 0, BOT, 0.65f}, {0.28f, 0, BOT, 0.85f}, {1.25f, 280, BOT, 0.3f}};
        }
    }

    private void room(float hy, float f, float eye, float w, float zb, float h) {
        cam(hy, f, eye);
        rw = w;
        rzb = zb;
        rh = h;
    }

    /** Depth at which a side wall reaches screen x sx. */
    private float wallZ(float sx) {
        return Math.max(0.35f, f * rw / Math.max(1f, Math.abs(sx - cx)));
    }

    void paint(int scene, int layer, Gfx g, float x0, float x1) {
        switch (scene) {
            case Backdrop.WORKSHOP:
                workshopCam();
                if (layer == 0) workshopShell(g, x0, x1);
                else if (layer == 1) workshopFurniture(g);
                else if (layer == 2) workshopCeiling(g);
                else workshopFront(g);
                break;
            case Backdrop.PAINTSHOP:
                paintCam();
                if (layer == 0) paintShell(g, x0, x1);
                else if (layer == 1) paintFurniture(g);
                else if (layer == 2) paintCeiling(g);
                else paintFront(g);
                break;
            default:
                hallCam();
                if (layer == 0) hallShell(g, x0, x1);
                else if (layer == 1) hallCabinets(g);
                else hallFront(g);
                break;
        }
    }

    void sky(Gfx g, int scene, float vw, float t) {
        int col = scene == Backdrop.WORKSHOP ? 0xFF2A3038 : (scene == Backdrop.PAINTSHOP ? 0xFFD9E0E5 : 0xFF1E1510);
        g.setColor(col);
        g.fillRect(0, 0, vw, Game.VH);
    }

    void live(int scene, int layer, Gfx g, float t, Backdrop.Built b) {
        switch (scene) {
            case Backdrop.WORKSHOP:
                workshopCam();
                workshopLive(g, layer, t);
                break;
            case Backdrop.PAINTSHOP:
                paintCam();
                paintLive(g, layer, t);
                break;
            default:
                hallCam();
                hallLive(g, layer, t);
                break;
        }
    }

    // ------------------------------------------------------------------ the room itself

    /** Ceiling, floor, both side walls and the back wall, with soft light falling off to the front. */
    private void shell(Gfx g, float x0, float x1, int back, int wallNear, int wallFar, int floorFar, int floorNear,
                       int ceilNear, int ceilFar) {
        float zl = wallZ(x0 - 40), zr = wallZ(x1 + 40);
        float ct = Y(rh, rzb), fb = Y(0, rzb);
        g.linearGradient(0, -20, ceilNear, 0, ct, ceilFar);
        g.fillRect(x0, -20, x1, ct + 1);
        g.linearGradient(0, fb, floorFar, 0, BOT, floorNear);
        g.fillRect(x0, fb - 1, x1, BOT);
        float bl = X(-rw, rzb), br = X(rw, rzb);
        g.linearGradient(X(-rw, zl), 0, wallNear, bl, 0, wallFar);
        side(g, -rw, zl, rzb, 0, rh);
        g.linearGradient(X(rw, zr), 0, wallNear, br, 0, wallFar);
        side(g, rw, zr, rzb, 0, rh);
        g.setColor(back);
        front(g, -rw, rw, 0, rh, rzb);
    }

    /** A band along both side walls (and the back wall) between heights y0 and y1. */
    private void band(Gfx g, float x0, float x1, float y0, float y1, int near, int far) {
        float zl = wallZ(x0 - 40), zr = wallZ(x1 + 40);
        g.linearGradient(X(-rw, zl), 0, near, X(-rw, rzb), 0, far);
        side(g, -rw, zl, rzb, y0, y1);
        g.linearGradient(X(rw, zr), 0, near, X(rw, rzb), 0, far);
        side(g, rw, zr, rzb, y0, y1);
        g.setColor(far);
        front(g, -rw, rw, y0, y1, rzb);
    }

    /** Soft dark edges where the walls meet the floor and the ceiling. */
    private void corners(Gfx g, float x0, float x1, int shade) {
        float zl = wallZ(x0 - 40), zr = wallZ(x1 + 40);
        g.setColor(shade);
        for (int k = 0; k < 3; k++) {
            float h = 0.08f + k * 0.12f;
            side(g, -rw, zl, rzb, 0, h);
            side(g, rw, zr, rzb, 0, h);
            ground(g, 0, -rw, zl, -rw + h * 1.4f, zl, -rw + h * 1.4f, rzb, -rw, rzb);
            ground(g, 0, rw - h * 1.4f, zr, rw, zr, rw, rzb, rw - h * 1.4f, rzb);
            front(g, -rw, rw, 0, h, rzb);
            side(g, -rw, zl, rzb, rh - h, rh);
            side(g, rw, zr, rzb, rh - h, rh);
        }
    }

    /** Thin lines on the floor: joints along and across the room. */
    private void floorJoints(Gfx g, float x0, float x1, float stepX, float stepZ, float zNear, int col, float w) {
        g.setColor(col);
        g.setStrokeWidth(w);
        for (float x = -rw + stepX; x < rw - 0.01f; x += stepX) g.line(X(x, rzb), Y(0, rzb), X(x, zNear), Y(0, zNear));
        for (float z = rzb - stepZ; z > zNear; z -= stepZ) g.line(X(-rw, z), Y(0, z), X(rw, z), Y(0, z));
    }

    /** A standing can or bucket (a short cylinder) with a label band. */
    private void can(Gfx g, float x, float y0, float z, float r, float h, int col, int band) {
        float l = X(x - r, z), rr = X(x + r, z), t = Y(y0 + h, z), b = Y(y0, z);
        float ry = Math.max(0.6f, Math.abs(Y(y0, z - r) - Y(y0, z + r)) / 2f);
        float ryt = Math.max(0.6f, Math.abs(Y(y0 + h, z - r) - Y(y0 + h, z + r)) / 2f);
        float mx = (l + rr) / 2, w = (rr - l) / 2;
        g.setColor(M.darker(col, 0.2f));
        g.fillOval(mx, b, w, ry);
        g.linearGradient(l, 0, M.darker(col, 0.25f), rr, 0, M.lighter(col, 0.15f));
        g.fillRect(l, t, rr, b);
        if (band != 0) {
            g.setColor(band);
            g.fillRect(l, t + (b - t) * 0.35f, rr, t + (b - t) * 0.75f);
        }
        g.setColor(0x33FFFFFF);
        g.fillRect(l + w * 0.45f, t, l + w * 0.7f, b);
        if (eye > y0 + h) {
            g.setColor(M.lighter(col, 0.25f));
            g.fillOval(mx, t, w, ryt);
            g.setColor(M.darker(col, 0.1f));
            g.fillOval(mx, t, w * 0.8f, ryt * 0.8f);
        }
    }

    /** A tire standing upright on the plane (seen from the side). */
    private void tireOnPlane(Gfx g, float u, float v, float r, int hub) {
        g.setColor(0xFF1B1D20);
        poval(g, u, v, r, r);
        g.setColor(0xFF2C2F33);
        poval(g, u, v, r * 0.82f, r * 0.82f);
        g.setColor(hub);
        poval(g, u, v, r * 0.5f, r * 0.5f);
        g.setColor(M.darker(hub, 0.3f));
        poval(g, u, v, r * 0.16f, r * 0.16f);
    }

    // ================================================================== workshop

    private void workshopCam() {
        room(300, 620, 1.55f, 6.5f, 14f, 4.4f);
    }

    private void workshopShell(Gfx g, float x0, float x1) {
        shell(g, x0, x1, 0xFF6C7A86, 0xFF4F5A64, 0xFF8C98A1, 0xFF7C8389, 0xFF474C52, 0xFF15181C, 0xFF333940);
        // block wall: mortar lines on the upper part
        g.setStrokeWidth(1f);
        g.setColor(0x22000000);
        float zl = wallZ(x0 - 40), zr = wallZ(x1 + 40);
        for (float y = 1.25f; y < rh; y += 0.4f) {
            g.line(X(-rw, zl), Y(y, zl), X(-rw, rzb), Y(y, rzb));
            g.line(X(rw, zr), Y(y, zr), X(rw, rzb), Y(y, rzb));
            g.line(X(-rw, rzb), Y(y, rzb), X(rw, rzb), Y(y, rzb));
            int row = Math.round((y - 1.25f) / 0.4f);
            for (float z = 4f + (row & 1) * 0.4f; z < rzb; z += 0.8f) {
                g.line(X(-rw, z), Y(y, z), X(-rw, z), Y(Math.min(rh, y + 0.4f), z));
                g.line(X(rw, z), Y(y, z), X(rw, z), Y(Math.min(rh, y + 0.4f), z));
            }
        }
        // lower walls painted petrol with a red stripe
        band(g, x0, x1, 0, 1.15f, 0xFF1D3038, 0xFF35535E);
        band(g, x0, x1, 1.15f, 1.25f, 0xFF8E2020, 0xFFC0392B);
        // roller door in the back wall, half open to the yard at dusk
        g.setColor(0xFF2B3238);
        front(g, -2.7f, 2.7f, 0, 3.5f, rzb - 0.01f);
        g.linearGradient(0, Y(1.1f, rzb), 0xFFF0A868, 0, Y(0, rzb), 0xFF5E4A5A);
        front(g, -2.5f, 2.5f, 0, 1.1f, rzb - 0.02f);
        g.setColor(0xFF9AA5AD);
        front(g, -2.5f, 2.5f, 1.1f, 3.35f, rzb - 0.02f);
        g.setColor(0x33000000);
        for (float y = 1.2f; y < 3.35f; y += 0.16f) front(g, -2.5f, 2.5f, y, y + 0.04f, rzb - 0.03f);
        g.setColor(0xFFF2C14E);
        front(g, -2.5f, 2.5f, 1.05f, 1.12f, rzb - 0.03f);
        // team banner above the door
        g.setColor(0xFFC62828);
        front(g, -2.2f, 2.2f, 3.6f, 4.15f, rzb - 0.02f);
        g.setColor(0xFFFFFFFF);
        float ts = px(0.38f, rzb);
        g.text("RC FLITZER TEAM", X(0, rzb), Y(3.875f, rzb) + ts * 0.36f, ts, Gfx.ALIGN_CENTER, true);
        corners(g, x0, x1, 0x14000000);

        // floor: joints, yellow lines along the walls, oil stains
        floorJoints(g, x0, x1, 2.2f, 2f, 1.2f, 0x1C000000, 1.2f);
        g.setColor(0xFFE0B12B);
        for (int s = -1; s <= 1; s += 2) {
            float x = s * 4.75f;
            ground(g, 0, x - 0.07f, rzb, x + 0.07f, rzb, x + 0.07f, 1.4f, x - 0.07f, 1.4f);
        }
        plane(0, 0, 0, 1, 0, 0, 0, 0, 1);
        Random r = new Random(9);
        for (int i = 0; i < 9; i++) {
            float x = -4 + r.nextFloat() * 8, z = 3 + r.nextFloat() * 9;
            g.setColor(0x1E000000);
            poval(g, x, z, 0.3f + r.nextFloat() * 0.5f, 0.2f + r.nextFloat() * 0.3f);
        }
        // light from the high windows on the floor (warm, with the shadows of the window bars)
        g.setColor(0x1CFFC46A);
        for (int k = 0; k < 3; k++) {
            float u0 = 5.6f + k * 1.45f, u1 = u0 + 1.25f;
            float xa = rw - 2.7f, xb = rw - 3.9f;
            ground(g, 0, xa, u0 - 0.6f, xa, u1 - 0.6f, xb, u1 - 0.9f, xb, u0 - 0.9f);
        }

        // left wall: shadow board with tools, a shelf above
        wallPlane(-rw);
        g.setColor(0xFF7A5A36);
        prect(g, 4.5f, 1.25f, 9.9f, 3.0f);
        g.setColor(0xFFC89E66);
        prect(g, 4.58f, 1.32f, 9.82f, 2.93f);
        g.setColor(0x55583A1C);
        for (float u = 4.7f; u < 9.8f; u += 0.2f) {
            for (float v = 1.42f; v < 2.9f; v += 0.2f) {
                pp(u, v);
                g.fillCircle(SX, SY, Math.max(0.8f, px(0.022f, u)));
            }
        }
        tools(g, true);
        tools(g, false);
        // shelf with boxes above the board
        plane(-rw, 0, 0, 0, 0, 1, 0, 1, 0);
        g.setColor(0xFF5D4A36);
        level(g, 3.28f, -rw, -rw + 0.5f, 4.2f, 10.2f);
        plane(-rw + 0.48f, 0, 0, 0, 0, 1, 0, 1, 0);
        g.setColor(0xFF8B6B4A);
        prect(g, 4.2f, 3.22f, 10.2f, 3.28f);
        r = new Random(4);
        for (float u = 4.4f; u < 9.9f; ) {
            float w = 0.5f + r.nextFloat() * 0.45f, h = 0.32f + r.nextFloat() * 0.3f;
            int kind = r.nextInt(4);
            if (kind == 3) {
                tireOnPlane(g, u + 0.22f, 3.28f + 0.22f, 0.22f, 0xFFFFC107);
                tireOnPlane(g, u + 0.5f, 3.28f + 0.22f, 0.22f, 0xFFFFC107);
                u += 0.85f;
                continue;
            }
            int col = kind == 0 ? 0xFFB98A55 : (kind == 1 ? 0xFF1E88E5 : 0xFFC62828);
            g.setColor(col);
            prect(g, u, 3.28f, u + w, 3.28f + h);
            g.setColor(0x33000000);
            prect(g, u + w * 0.82f, 3.28f, u + w, 3.28f + h);
            g.setColor(kind == 0 ? 0xFF6D4C2F : 0xCCFFFFFF);
            prect(g, u + w * 0.2f, 3.28f + h * 0.45f, u + w * 0.62f, 3.28f + h * 0.62f);
            u += w + 0.08f;
        }

        // right wall: high windows with dusk outside
        wallPlane(rw);
        for (int k = 0; k < 3; k++) {
            float u0 = 5.4f + k * 1.45f, u1 = u0 + 1.25f;
            g.setColor(0xFF2E353B);
            prect(g, u0 - 0.08f, 2.42f, u1 + 0.08f, 3.98f);
            pp(0, 0);
            float top = Y(3.9f, u0), bot = Y(2.5f, u0);
            g.linearGradient(0, top, 0xFF5B6FA6, 0, bot, 0xFFF4A261);
            prect(g, u0, 2.5f, u1, 3.9f);
            // a roof and a tree outside
            g.setColor(0xFF3B3146);
            pquad(g, u0, 2.5f, u1, 2.5f, u1, 2.78f, u0, 2.62f);
            g.setColor(0xFF2F3A2E);
            if (k == 1) poval(g, u0 + 0.75f, 3.05f, 0.42f, 0.4f);
            g.setColor(0xFF2E353B);
            prect(g, (u0 + u1) / 2 - 0.035f, 2.5f, (u0 + u1) / 2 + 0.035f, 3.9f);
            prect(g, u0, 3.17f, u1, 3.23f);
            g.setColor(0x22FFFFFF);
            pquad(g, u0 + 0.1f, 2.5f, u0 + 0.35f, 2.5f, u0 + 0.6f, 3.9f, u0 + 0.35f, 3.9f);
        }
        // poster on the right wall
        g.setColor(0xFF1565C0);
        prect(g, 9.7f, 1.6f, 10.9f, 3.1f);
        g.setColor(0xFFFFD740);
        poval(g, 10.3f, 2.5f, 0.32f, 0.32f);
        g.setColor(0xFF1565C0);
        poval(g, 10.3f, 2.5f, 0.2f, 0.2f);
        g.setColor(0xFFFFFFFF);
        prect(g, 9.85f, 1.75f, 10.75f, 1.95f);
    }

    private static final int[] HANDLES = {0xFFE53935, 0xFFFFC107, 0xFF1E88E5, 0xFF43A047, 0xFFFB8C00};

    /** Tools on the shadow board (once as painted outlines, once the tools themselves). */
    private void tools(Gfx g, boolean outline) {
        float du = outline ? 0.035f : 0, dv = outline ? -0.035f : 0;
        int steel = outline ? 0x55402810 : 0xFFB0BEC5, dark = outline ? 0x55402810 : 0xFF546E7A;
        // wrenches of three sizes
        for (int i = 0; i < 3; i++) {
            float u = 4.85f + i * 0.2f + du, top = 2.75f + dv, len = 0.7f + i * 0.15f;
            g.setColor(steel);
            pbar(g, u, top, u, top - len, 0.06f + i * 0.01f);
            poval(g, u, top, 0.075f + i * 0.01f, 0.075f + i * 0.01f);
            poval(g, u, top - len, 0.06f + i * 0.01f, 0.06f + i * 0.01f);
            if (!outline) {
                g.setColor(0xFFC8A060);
                poval(g, u, top, 0.035f, 0.035f);
            }
        }
        // screwdrivers
        for (int i = 0; i < 5; i++) {
            float u = 5.65f + i * 0.17f + du, v = 2.72f + dv;
            g.setColor(outline ? steel : HANDLES[i]);
            prect(g, u - 0.045f, v - 0.28f, u + 0.045f, v);
            g.setColor(steel);
            pbar(g, u, v - 0.28f, u, v - 0.62f - (i % 2) * 0.12f, 0.022f);
        }
        // pliers
        float pu = 6.75f + du, pv = 2.7f + dv;
        g.setColor(steel);
        pbar(g, pu - 0.02f, pv, pu + 0.03f, pv - 0.25f, 0.05f);
        pbar(g, pu + 0.08f, pv, pu + 0.03f, pv - 0.25f, 0.05f);
        g.setColor(outline ? steel : 0xFFD32F2F);
        pbar(g, pu + 0.03f, pv - 0.25f, pu - 0.1f, pv - 0.75f, 0.07f);
        pbar(g, pu + 0.03f, pv - 0.25f, pu + 0.16f, pv - 0.75f, 0.07f);
        // hammer
        float hu = 7.25f + du, hv = 2.78f + dv;
        g.setColor(outline ? steel : 0xFFB5824F);
        pbar(g, hu, hv - 0.05f, hu, hv - 0.85f, 0.065f);
        g.setColor(dark);
        prect(g, hu - 0.18f, hv - 0.1f, hu + 0.16f, hv + 0.03f);
        // spare wheels
        for (int i = 0; i < 4; i++) {
            float u = 7.8f + (i % 2) * 0.38f + du, v = 2.55f - (i / 2) * 0.4f + dv;
            if (outline) {
                g.setColor(steel);
                poval(g, u, v, 0.16f, 0.16f);
            } else {
                tireOnPlane(g, u, v, 0.16f, i < 2 ? 0xFFFFC107 : 0xFFE0E0E0);
            }
        }
        // a coiled charging cable
        float cu = 8.85f + du, cv = 2.25f + dv;
        g.setColor(outline ? steel : 0xFFFF7043);
        pring(g, cu, cv, 0.26f, pscale(cu, cv) * 0.035f);
        pring(g, cu + 0.03f, cv - 0.02f, 0.21f, pscale(cu, cv) * 0.035f);
        g.setColor(outline ? steel : 0xFF263238);
        prect(g, cu - 0.05f, cv + 0.24f, cu + 0.05f, cv + 0.34f);
        // hex keys
        for (int i = 0; i < 5; i++) {
            float u = 9.35f + i * 0.08f + du, v = 2.75f + dv;
            g.setColor(steel);
            pbar(g, u, v, u, v - 0.3f - i * 0.07f, 0.025f);
            pbar(g, u, v, u + 0.08f, v, 0.025f);
        }
        // a soldering iron on its hook
        g.setColor(outline ? steel : 0xFF37474F);
        pbar(g, 9.45f + du, 1.95f + dv, 9.45f + du, 1.55f + dv, 0.07f);
        g.setColor(steel);
        pbar(g, 9.45f + du, 1.55f + dv, 9.45f + du, 1.38f + dv, 0.02f);
    }

    private void workshopFurniture(Gfx g) {
        // workbench along the left wall
        float bx0 = -rw, bx1 = -rw + 0.85f;
        g.setColor(0xFF3A434B);
        box(g, bx0, bx1 - 0.06f, 4.3f, 10.6f, 0, 0.86f, 0xFF46515B);
        wallPlane(bx1 - 0.06f);
        for (int k = 0; k < 4; k++) {
            float u0 = 4.4f + k * 1.55f, u1 = u0 + 1.45f;
            for (int d = 0; d < 3; d++) {
                float v0 = 0.08f + d * 0.25f, v1 = v0 + 0.22f;
                g.setColor(0xFF56626D);
                prect(g, u0, v0, u1, v1);
                g.setColor(0xFFB0BEC5);
                prect(g, (u0 + u1) / 2 - 0.2f, v1 - 0.07f, (u0 + u1) / 2 + 0.2f, v1 - 0.04f);
            }
        }
        box(g, bx0, bx1, 4.2f, 10.7f, 0.86f, 0.96f, 0xFFB07A44);
        g.setColor(0x22000000);
        level(g, 0.961f, bx0, bx1, 4.2f, 10.7f);
        // on the bench: a vise, a body shell, a battery, a grinder and a transmitter
        box(g, bx1 - 0.35f, bx1 - 0.08f, 4.6f, 4.85f, 0.96f, 1.12f, 0xFF455A64);
        box(g, bx1 - 0.3f, bx1 - 0.12f, 4.5f, 4.95f, 1.12f, 1.2f, 0xFF607D8B);
        // a car body being painted: rounded shell
        float sx = bx1 - 0.42f, sz = 5.6f;
        box(g, sx - 0.22f, sx + 0.22f, sz, sz + 0.9f, 0.96f, 1.08f, 0xFFD84315);
        box(g, sx - 0.17f, sx + 0.17f, sz + 0.2f, sz + 0.6f, 1.08f, 1.2f, 0xFFE64A19);
        g.setColor(0xFF263238);
        front(g, sx - 0.15f, sx + 0.15f, 1.09f, 1.18f, sz + 0.199f);
        can(g, bx1 - 0.25f, 0.96f, 6.9f, 0.07f, 0.24f, 0xFFF5F5F5, 0xFFE53935);
        can(g, bx1 - 0.45f, 0.96f, 7.05f, 0.07f, 0.24f, 0xFF212121, 0xFFFFC107);
        // battery pack
        box(g, bx1 - 0.5f, bx1 - 0.18f, 7.5f, 7.75f, 0.96f, 1.06f, 0xFF1565C0);
        // bench grinder
        float gx = bx1 - 0.4f, gz = 8.6f;
        box(g, gx - 0.15f, gx + 0.15f, gz - 0.12f, gz + 0.12f, 0.96f, 1.02f, 0xFF37474F);
        box(g, gx - 0.11f, gx + 0.11f, gz - 0.1f, gz + 0.1f, 1.02f, 1.22f, 0xFF2E7D32);
        for (int s = -1; s <= 1; s += 2) {
            float wz = gz + s * 0.2f;
            g.setColor(0xFF9E9E9E);
            g.fillCircle(X(gx, wz), Y(1.12f, wz), px(0.13f, wz));
            g.setColor(0xFF616161);
            g.fillCircle(X(gx, wz), Y(1.12f, wz), px(0.05f, wz));
        }
        // transmitter with antenna
        float tx = bx1 - 0.45f, tz = 9.7f;
        box(g, tx - 0.12f, tx + 0.12f, tz, tz + 0.2f, 0.96f, 1.22f, 0xFF263238);
        g.setColor(0xFFB0BEC5);
        g.setStrokeWidth(Math.max(1f, px(0.015f, tz)));
        g.line(X(tx + 0.08f, tz), Y(1.22f, tz), X(tx + 0.16f, tz), Y(1.85f, tz));
        g.setColor(0xFF90A4AE);
        g.fillCircle(X(tx - 0.03f, tz), Y(1.12f, tz), px(0.04f, tz));
        // a stool in front of the bench
        float stx = -rw + 1.35f, stz = 6.3f;
        g.setColor(0xFF263238);
        for (int s = -1; s <= 1; s += 2) {
            g.setStrokeWidth(Math.max(1.5f, px(0.04f, stz)));
            g.line(X(stx + s * 0.22f, stz), Y(0, stz), X(stx + s * 0.1f, stz), Y(0.6f, stz));
        }
        g.setColor(0xFFC62828);
        g.fillOval(X(stx, stz), Y(0.62f, stz), px(0.26f, stz), px(0.08f, stz));

        // tool chest on the right
        float cx0 = rw - 1.05f;
        box(g, cx0, rw, 4.1f, 5.6f, 0.08f, 1.15f, 0xFFC62828);
        wallPlane(cx0);
        float[] dv = {0.2f, 0.36f, 0.5f, 0.63f, 0.76f, 0.88f, 1.0f};
        for (int i = 0; i < dv.length - 1; i++) {
            g.setColor(0x44000000);
            prect(g, 4.15f, dv[i] - 0.012f, 5.55f, dv[i] + 0.012f);
            g.setColor(0xFFCFD8DC);
            prect(g, 4.4f, dv[i + 1] - 0.05f, 5.3f, dv[i + 1] - 0.03f);
        }
        g.setColor(0xFF212121);
        for (int s = 0; s < 2; s++) {
            float z = s == 0 ? 4.2f : 5.5f;
            g.fillCircle(X(cx0 + 0.15f, z), Y(0.05f, z), px(0.06f, z));
        }
        box(g, cx0 + 0.1f, rw, 4.2f, 5.5f, 1.15f, 1.5f, 0xFFB71C1C);
        wallPlane(cx0 + 0.1f);
        g.setColor(0x44000000);
        prect(g, 4.25f, 1.32f, 5.45f, 1.34f);
        // charger on top of the chest
        box(g, cx0 + 0.25f, cx0 + 0.65f, 4.5f, 4.9f, 1.5f, 1.66f, 0xFF263238);
        // shelf rack along the right wall
        float sx0 = rw - 0.75f;
        g.setColor(0xFF37474F);
        for (int k = 0; k <= 2; k++) {
            float z = 6.0f + k * 1.6f;
            front(g, sx0 - 0.03f, sx0 + 0.03f, 0, 2.45f, z);
        }
        float[] shelves = {0.12f, 0.85f, 1.6f, 2.35f};
        for (int i = shelves.length - 1; i >= 0; i--) {
            float y = shelves[i];
            g.setColor(0xFF78909C);
            level(g, y, sx0, rw, 6.0f, 9.2f);
            wallPlane(sx0);
            g.setColor(0xFF546E7A);
            prect(g, 6.0f, y - 0.05f, 9.2f, y);
        }
        // tires and boxes on the shelves
        wallPlane(sx0 + 0.2f);
        for (int i = 0; i < 5; i++) tireOnPlane(g, 6.3f + i * 0.6f, 0.12f + 0.3f, 0.28f, i % 2 == 0 ? 0xFFB0BEC5 : 0xFFFFC107);
        Random r = new Random(12);
        for (float u = 6.15f; u < 9.0f; ) {
            float w = 0.45f + r.nextFloat() * 0.35f, h = 0.3f + r.nextFloat() * 0.3f;
            int col = r.nextInt(3) == 0 ? 0xFF1E88E5 : 0xFFB98A55;
            g.setColor(col);
            prect(g, u, 0.85f, Math.min(9.1f, u + w), 0.85f + h);
            g.setColor(0x30000000);
            prect(g, u + w * 0.85f, 0.85f, Math.min(9.1f, u + w), 0.85f + h);
            u += w + 0.06f;
        }
        for (int i = 0; i < 7; i++) {
            float z = 6.2f + i * 0.42f;
            can(g, sx0 + 0.35f, 1.6f, z, 0.13f, 0.28f, i % 3 == 0 ? 0xFFE53935 : (i % 3 == 1 ? 0xFF1E88E5 : 0xFFFDD835), 0xFFECEFF1);
        }
        wallPlane(sx0 + 0.2f);
        for (int i = 0; i < 3; i++) {
            float u = 6.3f + i * 1.0f;
            g.setColor(0xFFECEFF1);
            prect(g, u, 2.35f, u + 0.8f, 2.65f);
            g.setColor(0xFFE53935);
            prect(g, u + 0.1f, 2.45f, u + 0.5f, 2.52f);
        }
    }

    private void workshopCeiling(Gfx g) {
        // steel beams across the room
        for (float z = 5f; z < rzb; z += 2.2f) {
            g.setColor(0xFF22272C);
            front(g, -rw, rw, rh - 0.34f, rh, z);
            g.setColor(0xFF3C444C);
            front(g, -rw, rw, rh - 0.34f, rh - 0.29f, z);
        }
        // cable tray
        g.setColor(0xFF4A535B);
        level(g, rh - 0.6f, -rw + 0.4f, -rw + 0.9f, 4.4f, rzb);
        // fluorescent lamps on chains
        for (int s = -1; s <= 1; s += 2) {
            for (int k = 0; k < 2; k++) {
                float x = s * 3.0f, z = 6.6f + k * 4f;
                g.setColor(0xFF555B60);
                g.setStrokeWidth(Math.max(1f, px(0.015f, z)));
                g.line(X(x - 0.7f, z), Y(rh - 0.34f, z), X(x - 0.7f, z), Y(3.56f, z));
                g.line(X(x + 0.7f, z), Y(rh - 0.34f, z), X(x + 0.7f, z), Y(3.56f, z));
                box(g, x - 0.95f, x + 0.95f, z - 0.16f, z + 0.16f, 3.42f, 3.56f, 0xFF5E676E);
                g.setColor(0xFFFFF6DC);
                level(g, 3.419f, x - 0.88f, x + 0.88f, z - 0.11f, z + 0.11f);
            }
        }
        // a cable reel hanging on the right
        float rx = 4.6f, rz = 5.4f;
        g.setColor(0xFF555B60);
        g.setStrokeWidth(Math.max(1f, px(0.02f, rz)));
        g.line(X(rx, rz), Y(rh, rz), X(rx, rz), Y(3.3f, rz));
        g.setColor(0xFFFBC02D);
        g.fillCircle(X(rx, rz), Y(3.1f, rz), px(0.24f, rz));
        g.setColor(0xFF212121);
        g.fillCircle(X(rx, rz), Y(3.1f, rz), px(0.15f, rz));
        g.setColor(0xFFF57F17);
        g.fillCircle(X(rx, rz), Y(3.1f, rz), px(0.06f, rz));
    }

    private void workshopFront(Gfx g) {
        // a stack of tires on the left
        float tx = -2.35f, tz = 2.2f, tr = 0.46f;
        for (int k = 0; k < 3; k++) {
            float h0 = k * 0.27f, h1 = h0 + 0.27f;
            float l = X(tx - tr, tz), r = X(tx + tr, tz);
            g.setColor(0xFF1C1E21);
            g.fillRoundRect(l, Y(h1, tz), r, Y(h0, tz), 30);
            g.setColor(0x22FFFFFF);
            g.fillRoundRect(l + 20, Y(h1, tz) + 12, r - 20, Y(h1, tz) + 26, 8);
        }
        float top = Y(0.81f, tz), ry = Math.abs(Y(0.81f, tz - tr) - Y(0.81f, tz + tr)) / 2;
        g.setColor(0xFF2A2D31);
        g.fillOval(X(tx, tz), top, X(tx + tr, tz) - X(tx, tz), ry);
        g.setColor(0xFF0B0C0E);
        g.fillOval(X(tx, tz), top, (X(tx + tr, tz) - X(tx, tz)) * 0.5f, ry * 0.5f);
        // a rolling tool cart on the right
        float c0 = 2.45f, c1 = 3.25f, cz = 2.3f;
        box(g, c0, c1, cz, cz + 0.45f, 0.2f, 0.9f, 0xFFD32F2F);
        g.setColor(0x44000000);
        front(g, c0 + 0.05f, c1 - 0.05f, 0.52f, 0.55f, cz - 0.001f);
        g.setColor(0xFFCFD8DC);
        front(g, c0 + 0.3f, c1 - 0.3f, 0.7f, 0.74f, cz - 0.002f);
        front(g, c0 + 0.3f, c1 - 0.3f, 0.36f, 0.4f, cz - 0.002f);
        g.setColor(0xFF212121);
        g.fillCircle(X(c0 + 0.1f, cz), Y(0.1f, cz), px(0.1f, cz));
        g.fillCircle(X(c1 - 0.1f, cz), Y(0.1f, cz), px(0.1f, cz));
        box(g, c0 + 0.1f, c0 + 0.55f, cz + 0.05f, cz + 0.3f, 0.9f, 1.05f, 0xFF455A64);
        // coiled air hose on the floor
        plane(0, 0, 0, 1, 0, 0, 0, 0, 1);
        g.setColor(0xFFFBC02D);
        for (int i = 0; i < 3; i++) pring(g, -0.6f + i * 0.04f, 2.75f, 0.4f - i * 0.05f, 9f);
    }

    private void workshopLive(Gfx g, int layer, float t) {
        if (layer == 0) {
            // dust in the window light
            g.setColor(0x55FFE0B0);
            Random r = new Random(3);
            for (int i = 0; i < 26; i++) {
                float z = 5.4f + r.nextFloat() * 4.2f, y = 0.4f + r.nextFloat() * 3.2f;
                float x = rw - 2.7f - (3.9f - y) * 0.2f + M.sin(t * 0.3f + i) * 0.3f;
                y += M.sin(t * 0.2f + i * 1.7f) * 0.2f;
                float a = 0.5f + 0.5f * M.sin(t * 0.8f + i * 2.1f);
                g.setColor(M.alpha(0xFFFFE6BE, 0.15f + 0.35f * a));
                g.fillCircle(X(x, z), Y(y, z), px(0.025f, z) + 0.8f);
            }
        } else if (layer == 1) {
            // sparks from the grinder now and then
            float bx1 = -rw + 0.85f, gx = bx1 - 0.4f, gz = 8.6f;
            float cyc = t % 5f;
            if (cyc < 1.6f) {
                float sx = X(gx + 0.1f, gz - 0.2f), sy = Y(1.05f, gz - 0.2f);
                g.setBlend(Gfx.BLEND_LIGHT);
                g.radialGradient(sx, sy, 26, 0x88FFB74D, 0x00FFB74D);
                g.fillCircle(sx, sy, 26);
                Random r = new Random((long) (t * 30));
                g.setStrokeWidth(1.6f);
                for (int i = 0; i < 9; i++) {
                    float a = -0.4f + r.nextFloat() * 1.3f, sp = 20 + r.nextFloat() * 45;
                    float l = 4 + r.nextFloat() * 8;
                    float ex = sx + M.cos(a) * sp, ey = sy - M.sin(a) * sp * 0.6f + sp * 0.35f;
                    g.setColor(r.nextBoolean() ? 0xFFFFD54F : 0xFFFF8A65);
                    g.line(ex, ey, ex - M.cos(a) * l, ey + M.sin(a) * l * 0.6f);
                }
                g.setBlend(Gfx.BLEND_NORMAL);
            }
            // charger lights
            float cx0 = rw - 1.05f;
            for (int i = 0; i < 3; i++) {
                float z = 4.55f + i * 0.13f;
                boolean on = ((int) (t * 2f + i * 0.7f) & 1) == 0 || i == 0;
                int col = i == 0 ? 0xFF66FF66 : (on ? 0xFFFF5252 : 0xFF5D1A1A);
                float lx = X(cx0 + 0.25f, z), ly = Y(1.6f, z);
                g.setColor(col);
                g.fillCircle(lx, ly, 2.2f);
                if (on) {
                    g.setBlend(Gfx.BLEND_LIGHT);
                    g.radialGradient(lx, ly, 9, M.alpha(col, 0.6f), M.alpha(col, 0f));
                    g.fillCircle(lx, ly, 9);
                    g.setBlend(Gfx.BLEND_NORMAL);
                }
            }
        } else if (layer == 2) {
            // glow of the lamps, a slight flicker on one of them
            g.setBlend(Gfx.BLEND_LIGHT);
            for (int s = -1; s <= 1; s += 2) {
                for (int k = 0; k < 2; k++) {
                    float x = s * 3.0f, z = 6.6f + k * 4f;
                    float fl = s > 0 && k == 1 ? (M.sin(t * 23f) > 0.85f ? 0.4f : 1f) : 1f;
                    float lx = X(x, z), ly = Y(3.42f, z), rad = px(2.2f, z);
                    g.radialGradient(lx, ly, rad, M.alpha(0xFFFFF1D0, 0.42f * fl), 0x00FFF1D0);
                    g.fillOval(lx, ly, rad, rad * 0.55f);
                }
            }
            // a work lamp swinging a little on its cord
            float ax = -4.2f, az = 4.9f;
            float sw = M.sin(t * 1.1f) * 0.12f;
            float topX = X(ax, az), topY = Y(rh, az);
            float lx = X(ax + M.sin(sw) * 1.2f, az), ly = Y(rh - 1.25f * M.cos(sw), az);
            g.setColor(0xFF2B2F33);
            g.setStrokeWidth(1.5f);
            g.line(topX, topY, lx, ly);
            float rs = px(0.28f, az);
            P[0] = lx - rs * 0.35f;
            P[1] = ly;
            P[2] = lx + rs * 0.35f;
            P[3] = ly;
            P[4] = lx + rs;
            P[5] = ly + rs * 0.8f;
            P[6] = lx - rs;
            P[7] = ly + rs * 0.8f;
            g.setColor(0xFF2E7D32);
            g.fillPoly(P, 4);
            g.setColor(0xFFFFF3D6);
            g.fillOval(lx, ly + rs * 0.8f, rs * 0.85f, rs * 0.18f);
            g.radialGradient(lx, ly + rs, rs * 4f, 0x66FFE9B8, 0x00FFE9B8);
            g.fillCircle(lx, ly + rs, rs * 4f);
            g.setBlend(Gfx.BLEND_NORMAL);
        }
    }

    // ================================================================== paint shop

    private void paintCam() {
        room(305, 600, 1.6f, 6f, 13f, 4.2f);
    }

    private void paintShell(Gfx g, float x0, float x1) {
        shell(g, x0, x1, 0xFFD3DBE0, 0xFFAEB9C1, 0xFFE2E8EC, 0xFF9AA3AA, 0xFF5E666D, 0xFFBFC9D0, 0xFFE4EAEE);
        band(g, x0, x1, 0, 0.9f, 0xFF7E8B95, 0xFFB4BEC5);
        // wall panel seams
        float zl = wallZ(x0 - 40), zr = wallZ(x1 + 40);
        g.setColor(0x26000000);
        g.setStrokeWidth(1.2f);
        for (float z = 4f; z < rzb; z += 1.3f) {
            g.line(X(-rw, z), Y(0.9f, z), X(-rw, z), Y(rh, z));
            g.line(X(rw, z), Y(0.9f, z), X(rw, z), Y(rh, z));
        }
        g.line(X(-rw, zl), Y(0.9f, zl), X(-rw, rzb), Y(0.9f, rzb));
        g.line(X(rw, zr), Y(0.9f, zr), X(rw, rzb), Y(0.9f, rzb));
        // filter wall at the back
        g.setColor(0xFFE9DFC4);
        front(g, -rw + 0.4f, rw - 0.4f, 0.5f, 3.8f, rzb - 0.01f);
        g.setColor(0x30000000);
        for (float x = -rw + 0.4f; x <= rw - 0.39f; x += 0.9f) front(g, x - 0.02f, x + 0.02f, 0.5f, 3.8f, rzb - 0.02f);
        for (float y = 0.5f; y <= 3.81f; y += 0.825f) front(g, -rw + 0.4f, rw - 0.4f, y - 0.02f, y + 0.02f, rzb - 0.02f);
        // light panels in the ceiling
        for (int i = 0; i < 3; i++) {
            float xa = -4.3f + i * 2.95f, xb = xa + 2.6f;
            for (int k = 0; k < 4; k++) {
                float za = 4.2f + k * 2.15f, zb = za + 1.8f;
                g.setColor(0xFF97A2AA);
                level(g, rh - 0.001f, xa - 0.08f, xb + 0.08f, za - 0.08f, zb + 0.08f);
                g.setColor(0xFFF8FBFF);
                level(g, rh - 0.002f, xa, xb, za, zb);
                g.setColor(0x18000000);
                level(g, rh - 0.003f, (xa + xb) / 2 - 0.02f, (xa + xb) / 2 + 0.02f, za, zb);
            }
        }
        // tall lamps on the side walls
        for (int s = -1; s <= 1; s += 2) {
            wallPlane(s * rw);
            for (int k = 0; k < 3; k++) {
                float u = 5.6f + k * 2.6f;
                g.setColor(0x40FFFFFF);
                prect(g, u - 0.32f, 0.85f, u + 0.32f, 3.75f);
                g.setColor(0xFF7D8A94);
                prect(g, u - 0.2f, 1.0f, u + 0.2f, 3.6f);
                g.setColor(0xFFFDFEFF);
                prect(g, u - 0.15f, 1.05f, u + 0.15f, 3.55f);
            }
        }
        // floor: a steel grating along the middle, paint specks on the concrete
        float zn = 1.6f;
        g.setColor(0xFF4A5157);
        ground(g, 0, -3.1f, rzb, 3.1f, rzb, 3.1f, zn, -3.1f, zn);
        g.setColor(0xFF2E3337);
        g.setStrokeWidth(1f);
        for (float x = -3.1f; x <= 3.11f; x += 0.3f) g.line(X(x, rzb), Y(0, rzb), X(x, zn), Y(0, zn));
        for (float z = rzb; z > zn; z -= 0.3f) g.line(X(-3.1f, z), Y(0, z), X(3.1f, z), Y(0, z));
        g.setColor(0xFF8E979E);
        for (int s = -1; s <= 1; s += 2) ground(g, 0, s * 3.1f - 0.06f, rzb, s * 3.1f + 0.06f, rzb, s * 3.1f + 0.06f, zn, s * 3.1f - 0.06f, zn);
        plane(0, 0, 0, 1, 0, 0, 0, 0, 1);
        Random r = new Random(21);
        for (int i = 0; i < 140; i++) {
            float x = (r.nextBoolean() ? 1 : -1) * (3.3f + r.nextFloat() * 2.5f), z = 2f + r.nextFloat() * 10f;
            g.setColor(M.alpha(PAINTS[r.nextInt(PAINTS.length)], 0.35f + r.nextFloat() * 0.3f));
            poval(g, x, z, 0.03f + r.nextFloat() * 0.07f, 0.03f + r.nextFloat() * 0.05f);
        }
        // overspray haze on the floor
        g.setColor(0x16E53935);
        poval(g, -4.6f, 5.2f, 1.2f, 0.9f);
        g.setColor(0x161E88E5);
        poval(g, 4.4f, 7.5f, 1.3f, 1.1f);
        // colour chart and a fan on the walls
        wallPlane(rw);
        g.setColor(0xFFFAFAFA);
        prect(g, 4.3f, 1.5f, 5.3f, 2.75f);
        for (int i = 0; i < 5; i++) {
            for (int j = 0; j < 4; j++) {
                g.setColor(PAINTS[(i * 4 + j) % PAINTS.length]);
                prect(g, 4.38f + i * 0.18f, 1.6f + j * 0.28f, 4.52f + i * 0.18f, 1.82f + j * 0.28f);
            }
        }
        wallPlane(-rw);
        g.setColor(0xFF78858E);
        poval(g, 5.0f, 3.45f, 0.5f, 0.5f);
        g.setColor(0xFF39424A);
        poval(g, 5.0f, 3.45f, 0.42f, 0.42f);
    }

    private static final int[] PAINTS = {0xFFE53935, 0xFF1E88E5, 0xFFFDD835, 0xFF43A047, 0xFFFB8C00, 0xFF8E24AA,
            0xFF00ACC1, 0xFFEC407A, 0xFF212121, 0xFFF5F5F5, 0xFF6D4C41, 0xFF7CB342};

    private void paintFurniture(Gfx g) {
        // paint rack on the left with buckets, tins and spray cans
        float x0 = -rw, x1 = -rw + 0.7f, z0 = 4.0f, z1 = 7.2f;
        float[] ys = {0.1f, 0.78f, 1.46f, 2.14f, 2.82f};
        Random r = new Random(5);
        g.setColor(0xFF455A64);
        for (int i = ys.length - 1; i >= 0; i--) {
            float y = ys[i];
            // cans on this shelf, far ones first
            if (i < ys.length - 1) {
                float rr = i == 0 ? 0.17f : (i == 1 ? 0.12f : 0.06f), h = i == 0 ? 0.32f : (i == 1 ? 0.22f : 0.3f);
                for (float z = z1 - rr - 0.05f; z > z0 + rr; z -= rr * 2.3f) {
                    for (int row = 1; row >= 0; row--) {
                        float x = x0 + 0.2f + row * 0.28f;
                        if (rr > 0.15f && row == 0) continue;
                        int col = PAINTS[r.nextInt(PAINTS.length)];
                        can(g, rr > 0.15f ? x0 + 0.35f : x, y + 0.03f, z, rr, h, rr < 0.07f ? col : 0xFFCFD8DC, rr < 0.07f ? 0x55FFFFFF : col);
                        if (rr < 0.07f) {
                            g.setColor(0xFFECEFF1);
                            float cxp = X(x, z);
                            g.fillRect(cxp - px(0.03f, z), Y(y + 0.03f + h + 0.06f, z), cxp + px(0.03f, z), Y(y + 0.03f + h, z));
                        }
                    }
                }
            }
            // the shelf board
            g.setColor(0xFF90A4AE);
            level(g, y, x0, x1, z0, z1);
            g.setColor(0xFF607D8B);
            wallPlane(x1);
            prect(g, z0, y - 0.06f, z1, y);
            front(g, x0, x1, y - 0.06f, y, z0);
        }
        g.setColor(0xFF37474F);
        front(g, x1 - 0.06f, x1, 0, 2.9f, z0);
        wallPlane(x1);
        prect(g, z1 - 0.06f, 0, z1, 2.9f);
        // mixing table on the right with a scale and cups
        float tx0 = rw - 1.0f;
        box(g, tx0, rw, 4.4f, 6.4f, 0.86f, 0.94f, 0xFFB0BEC5);
        g.setColor(0xFF607D8B);
        front(g, tx0 + 0.04f, tx0 + 0.1f, 0, 0.86f, 4.42f);
        wallPlane(tx0);
        prect(g, 6.3f, 0, 6.36f, 0.86f);
        box(g, tx0 + 0.25f, tx0 + 0.65f, 4.7f, 5.05f, 0.94f, 1.02f, 0xFF263238);
        g.setColor(0xFF69F0AE);
        front(g, tx0 + 0.32f, tx0 + 0.58f, 0.95f, 1.0f, 4.699f);
        for (int i = 0; i < 4; i++) {
            can(g, tx0 + 0.3f + (i % 2) * 0.3f, 0.94f, 5.4f + i * 0.22f, 0.07f, 0.14f, 0xFFF5F5F5, PAINTS[i * 2]);
        }
        // spray gun hanging on a hook, hose coiled on a reel
        wallPlane(rw - 0.02f);
        g.setColor(0xFF263238);
        poval(g, 7.2f, 2.3f, 0.34f, 0.34f);
        g.setColor(0xFF37474F);
        poval(g, 7.2f, 2.3f, 0.26f, 0.26f);
        g.setColor(0xFF1565C0);
        pring(g, 7.2f, 2.3f, 0.3f, pscale(7.2f, 2.3f) * 0.05f);
        pring(g, 7.2f, 2.3f, 0.22f, pscale(7.2f, 2.3f) * 0.05f);
        g.setColor(0xFF90A4AE);
        pbar(g, 6.35f, 2.2f, 6.35f, 1.75f, 0.05f);
        prect(g, 6.2f, 2.15f, 6.55f, 2.3f);
        g.setColor(0xFF424242);
        pbar(g, 6.42f, 1.75f, 6.5f, 1.45f, 0.06f);
        g.setColor(0xFFE0E0E0);
        poval(g, 6.25f, 2.42f, 0.1f, 0.1f);
        // a stand with a painted body shell drying, far on the right
        float bx = rw - 1.4f, bz = 8.0f;
        g.setColor(0xFF546E7A);
        front(g, bx - 0.03f, bx + 0.03f, 0, 1.0f, bz);
        box(g, bx - 0.4f, bx + 0.4f, bz - 0.2f, bz + 0.6f, 1.0f, 1.12f, 0xFF1E88E5);
        box(g, bx - 0.28f, bx + 0.28f, bz, bz + 0.35f, 1.12f, 1.3f, 0xFF1976D2);
        g.setColor(0xFFFFFFFF);
        front(g, bx - 0.4f, bx + 0.4f, 1.04f, 1.07f, bz - 0.201f);
    }

    private void paintCeiling(Gfx g) {
        // an air duct along the right of the ceiling
        float dx = 4.3f, dy = 3.75f, dr = 0.3f, z0 = 3.2f, z1 = rzb;
        g.linearGradient(0, Y(dy + dr, 6), 0xFFE6EBEE, 0, Y(dy - dr, 6), 0xFF8E9AA3);
        quad(g, X(dx - dr, z0), Y(dy + dr, z0), X(dx - dr, z1), Y(dy + dr, z1), X(dx - dr, z1), Y(dy - dr, z1), X(dx - dr, z0),
                Y(dy - dr, z0));
        g.setColor(0xFFA5B1B9);
        quad(g, X(dx - dr, z0), Y(dy - dr, z0), X(dx - dr, z1), Y(dy - dr, z1), X(dx + dr, z1), Y(dy - dr, z1), X(dx + dr, z0),
                Y(dy - dr, z0));
        g.setColor(0x33000000);
        for (float z = z0 + 1.2f; z < z1; z += 1.5f) {
            g.setStrokeWidth(Math.max(1f, px(0.04f, z)));
            g.line(X(dx - dr, z), Y(dy + dr, z), X(dx - dr, z), Y(dy - dr, z));
            g.line(X(dx - dr, z), Y(dy - dr, z), X(dx + dr, z), Y(dy - dr, z));
        }
        // hoses hanging from reels in the ceiling
        for (int s = -1; s <= 1; s += 2) {
            float hx = s * 3.6f, hz = 5.2f;
            g.setColor(0xFF37474F);
            g.fillCircle(X(hx, hz), Y(rh - 0.2f, hz), px(0.22f, hz));
            g.setColor(s < 0 ? 0xFFE53935 : 0xFF1E88E5);
            g.setStrokeWidth(Math.max(1.5f, px(0.04f, hz)));
            for (int i = 0; i < 10; i++) {
                float a = i / 10f, b = (i + 1) / 10f;
                float xa = hx + M.sin(a * 3f) * 0.15f * s, xb = hx + M.sin(b * 3f) * 0.15f * s;
                g.line(X(xa, hz), Y(rh - 0.2f - a * 1.4f, hz), X(xb, hz), Y(rh - 0.2f - b * 1.4f, hz));
            }
            g.setColor(0xFF263238);
            float ex = X(hx + M.sin(3f) * 0.15f * s, hz), ey = Y(rh - 1.6f, hz);
            g.fillRoundRect(ex - px(0.06f, hz), ey, ex + px(0.06f, hz), ey + px(0.22f, hz), 3);
        }
    }

    private void paintFront(Gfx g) {
        // a stool with spray cans on the left
        float sx = -2.3f, sz = 1.95f;
        g.setColor(0xFF37474F);
        g.setStrokeWidth(px(0.04f, sz));
        g.line(X(sx - 0.25f, sz), Y(0, sz), X(sx - 0.15f, sz), Y(0.55f, sz));
        g.line(X(sx + 0.25f, sz), Y(0, sz), X(sx + 0.15f, sz), Y(0.55f, sz));
        box(g, sx - 0.32f, sx + 0.32f, sz - 0.2f, sz + 0.2f, 0.52f, 0.58f, 0xFF607D8B);
        can(g, sx - 0.12f, 0.58f, sz + 0.05f, 0.07f, 0.3f, 0xFFE53935, 0xFFFFFFFF);
        can(g, sx + 0.1f, 0.58f, sz - 0.05f, 0.07f, 0.26f, 0xFF1E88E5, 0xFFFFFFFF);
        // a roll of masking paper on its stand on the right
        float px0 = 2.0f, pz = 2.1f;
        box(g, px0, px0 + 0.75f, pz, pz + 0.4f, 0.08f, 0.78f, 0xFF78909C);
        g.setColor(0xFFE8D9B5);
        front(g, px0 - 0.05f, px0 + 0.8f, 0.8f, 1.02f, pz - 0.05f);
        g.setColor(0xFFD7C49A);
        g.fillOval(X(px0 - 0.05f, pz - 0.05f), Y(0.91f, pz - 0.05f), px(0.04f, pz), px(0.11f, pz));
        g.setColor(0xFF455A64);
        g.fillCircle(X(px0 + 0.1f, pz), Y(0.04f, pz), px(0.07f, pz));
        g.fillCircle(X(px0 + 0.65f, pz), Y(0.04f, pz), px(0.07f, pz));
    }

    private void paintLive(Gfx g, int layer, float t) {
        if (layer == 0) {
            // the fan in the left wall
            wallPlane(-rw + 0.01f);
            g.setColor(0xFFB0BEC5);
            float a0 = t * 4f;
            for (int k = 0; k < 4; k++) {
                float a = a0 + k * M.TAU / 4;
                float cu = 5.0f, cv = 3.45f, r = 0.38f;
                pquad(g, cu + M.cos(a) * 0.06f, cv + M.sin(a) * 0.06f, cu + M.cos(a + 0.5f) * r, cv + M.sin(a + 0.5f) * r,
                        cu + M.cos(a + 0.9f) * r, cv + M.sin(a + 0.9f) * r, cu + M.cos(a + 1.2f) * 0.08f, cv + M.sin(a + 1.2f) * 0.08f);
            }
            g.setColor(0xFF546E7A);
            poval(g, 5.0f, 3.45f, 0.08f, 0.08f);
        } else if (layer == 1) {
            // soft clouds of paint mist drifting through the booth
            Random r = new Random(8);
            for (int i = 0; i < 7; i++) {
                float sp = 0.15f + r.nextFloat() * 0.2f, ph = r.nextFloat() * 10f;
                float z = 4.5f + r.nextFloat() * 5f;
                float x = -rw + 0.8f + ((t * sp + ph) % 1f) * 2.4f * (i % 2 == 0 ? 1 : 1);
                if (i % 2 == 1) x = rw - 0.8f - ((t * sp + ph) % 1f) * 2.4f;
                float y = 1.1f + r.nextFloat() * 1.8f + M.sin(t * 0.5f + i) * 0.2f;
                float life = (t * sp + ph) % 1f;
                float a = M.sin(life * M.PI) * 0.32f;
                int col = PAINTS[(i * 5) % 8];
                float rad = px(0.5f + life * 0.6f, z);
                g.radialGradient(X(x, z), Y(y, z), rad, M.alpha(col, a), M.alpha(col, 0f));
                g.fillCircle(X(x, z), Y(y, z), rad);
            }
        } else if (layer == 2) {
            // light from the ceiling panels
            g.setBlend(Gfx.BLEND_LIGHT);
            g.linearGradient(0, 0, 0x30FFFFFF, 0, 140, 0x00FFFFFF);
            g.fillRect(-200, 0, vw + 200, 140);
            g.setBlend(Gfx.BLEND_NORMAL);
        }
    }

    // ================================================================== trophy hall

    private void hallCam() {
        room(300, 640, 1.6f, 7f, 16f, 4.6f);
    }

    private void hallShell(Gfx g, float x0, float x1) {
        shell(g, x0, x1, 0xFF2D4A40, 0xFF0F1F1A, 0xFF27463C, 0xFF5B3B26, 0xFF24160D, 0xFF0D0907, 0xFF2A1D15);
        // wallpaper pattern: small diamonds
        float zl = wallZ(x0 - 40), zr = wallZ(x1 + 40);
        for (int s = -1; s <= 1; s += 2) {
            wallPlane(s * rw);
            g.setColor(0x14D4AF37);
            for (float u = 4.4f; u < rzb; u += 0.5f) {
                for (float v = 1.3f; v < rh - 0.4f; v += 0.5f) {
                    float o = ((int) ((v - 1.3f) / 0.5f) & 1) * 0.25f;
                    pquad(g, u + o, v - 0.08f, u + o + 0.07f, v, u + o, v + 0.08f, u + o - 0.07f, v);
                }
            }
        }
        // wood panelling below, gold rail, crown moulding
        band(g, x0, x1, 0, 1.05f, 0xFF2A180C, 0xFF5A3720);
        for (int s = -1; s <= 1; s += 2) {
            wallPlane(s * rw);
            g.setColor(0x33000000);
            for (float u = 4.2f; u < rzb; u += 1.2f) prect(g, u + 0.12f, 0.18f, u + 1.08f, 0.88f);
        }
        band(g, x0, x1, 1.05f, 1.12f, 0xFF8A6A1E, 0xFFD4AF37);
        band(g, x0, x1, rh - 0.3f, rh - 0.24f, 0xFF8A6A1E, 0xFFD4AF37);
        band(g, x0, x1, rh - 0.24f, rh, 0xFF1A100A, 0xFF3B2618);
        // pictures in gold frames above the cabinets
        for (int s = -1; s <= 1; s += 2) {
            wallPlane(s * rw);
            for (int k = 0; k < 3; k++) {
                float u0 = 6.0f + k * 2.6f, u1 = u0 + 1.4f, v0 = 2.95f, v1 = 3.95f;
                g.setColor(0xFFB8902C);
                prect(g, u0 - 0.08f, v0 - 0.08f, u1 + 0.08f, v1 + 0.08f);
                int sceneCol = k == 0 ? 0xFF2E5E8C : (k == 1 ? 0xFF3E6B3A : 0xFF6B3A3A);
                g.setColor(sceneCol);
                prect(g, u0, v0, u1, v1);
                if (k == 0) {
                    // a checkered flag
                    for (int i = 0; i < 6; i++) {
                        for (int j = 0; j < 4; j++) {
                            g.setColor(((i + j) & 1) == 0 ? 0xFFF5F5F5 : 0xFF151515);
                            prect(g, u0 + 0.25f + i * 0.15f, v0 + 0.2f + j * 0.15f, u0 + 0.4f + i * 0.15f, v0 + 0.35f + j * 0.15f);
                        }
                    }
                } else if (k == 1) {
                    // a little car seen from the side
                    g.setColor(0xFFE53935);
                    prect(g, u0 + 0.3f, v0 + 0.3f, u1 - 0.3f, v0 + 0.5f);
                    prect(g, u0 + 0.5f, v0 + 0.5f, u1 - 0.55f, v0 + 0.65f);
                    g.setColor(0xFF111111);
                    poval(g, u0 + 0.45f, v0 + 0.3f, 0.1f, 0.1f);
                    poval(g, u1 - 0.45f, v0 + 0.3f, 0.1f, 0.1f);
                } else {
                    // a cup
                    g.setColor(0xFFE0B23A);
                    pquad(g, u0 + 0.45f, v1 - 0.25f, u1 - 0.45f, v1 - 0.25f, u0 + 0.78f, v0 + 0.45f, u0 + 0.62f, v0 + 0.45f);
                    prect(g, u0 + 0.66f, v0 + 0.25f, u0 + 0.74f, v0 + 0.45f);
                    prect(g, u0 + 0.5f, v0 + 0.15f, u0 + 0.9f, v0 + 0.25f);
                }
                g.setColor(0x22FFFFFF);
                pquad(g, u0, v1, u0 + 0.35f, v1, u0 + 0.05f, v0, u0, v0);
            }
        }
        // ceiling coffers with spots
        g.setColor(0xFF3A281C);
        for (float x = -4.6f; x <= 4.61f; x += 2.3f) level(g, rh - 0.001f, x - 0.14f, x + 0.14f, 4f, rzb);
        for (float z = 6f; z < rzb; z += 2f) level(g, rh - 0.002f, -rw, rw, z - 0.12f, z + 0.12f);
        for (int i = -2; i <= 1; i++) {
            float x = -3.45f + (i + 2) * 2.3f;
            for (float z = 7f; z < rzb; z += 2f) {
                float sx = X(x, z), sy = Y(rh, z);
                g.setColor(0xFF6B5A44);
                g.fillOval(sx, sy, px(0.16f, z), px(0.05f, z));
                g.setColor(0xFFFFF4D6);
                g.fillOval(sx, sy, px(0.1f, z), px(0.03f, z));
            }
        }
        // parquet floor, shining a little, with a red carpet to the back
        g.setColor(0x22000000);
        g.setStrokeWidth(1f);
        for (float x = -rw + 0.3f; x < rw; x += 0.3f) g.line(X(x, rzb), Y(0, rzb), X(x, 1.2f), Y(0, 1.2f));
        g.setColor(0x14FFD9A0);
        ground(g, 0, -rw, rzb, -rw + 1.6f, rzb, -rw + 1.6f, 2f, -rw, 2f);
        ground(g, 0, rw - 1.6f, rzb, rw, rzb, rw, 2f, rw - 1.6f, 2f);
        g.setColor(0xFF7B1418);
        ground(g, 0, -1.5f, rzb - 0.5f, 1.5f, rzb - 0.5f, 1.5f, 1.2f, -1.5f, 1.2f);
        g.setColor(0xFFC9A227);
        for (int s = -1; s <= 1; s += 2) {
            ground(g, 0, s * 1.5f, rzb - 0.5f, s * 1.36f, rzb - 0.5f, s * 1.36f, 1.2f, s * 1.5f, 1.2f);
        }
        // back wall: a laurel and the big cup on its pedestal
        g.setColor(0xFFC9A227);
        float ts = px(0.42f, rzb);
        g.text("RUHMESHALLE", X(0, rzb), Y(3.85f, rzb) + ts * 0.36f, ts, Gfx.ALIGN_CENTER, true);
        box(g, -0.8f, 0.8f, rzb - 1.2f, rzb - 0.3f, 0, 1.1f, 0xFF3B2618);
        cup(g, X(0, rzb - 1.2f), Y(1.1f, rzb - 1.2f), px(1.4f, rzb - 1.2f), 0xFFE0B23A);
    }

    /** A cup (front view): base at sx, sy, s pixels per unit height. */
    private void cup(Gfx g, float sx, float sy, float s, int metal) {
        g.setColor(0xFF2B1B10);
        g.fillRect(sx - s * 0.26f, sy - s * 0.14f, sx + s * 0.26f, sy);
        g.setColor(0xFF3E2A1A);
        g.fillRect(sx - s * 0.2f, sy - s * 0.2f, sx + s * 0.2f, sy - s * 0.14f);
        int lite = M.lighter(metal, 0.35f), dark = M.darker(metal, 0.3f);
        g.setColor(metal);
        g.fillRect(sx - s * 0.05f, sy - s * 0.45f, sx + s * 0.05f, sy - s * 0.2f);
        g.fillOval(sx, sy - s * 0.45f, s * 0.09f, s * 0.04f);
        // handles
        g.setColor(dark);
        g.setStrokeWidth(Math.max(1f, s * 0.035f));
        g.strokeCircle(sx - s * 0.24f, sy - s * 0.72f, s * 0.09f);
        g.strokeCircle(sx + s * 0.24f, sy - s * 0.72f, s * 0.09f);
        // bowl
        P[0] = sx - s * 0.26f;
        P[1] = sy - s * 0.92f;
        P[2] = sx + s * 0.26f;
        P[3] = sy - s * 0.92f;
        P[4] = sx + s * 0.2f;
        P[5] = sy - s * 0.62f;
        P[6] = sx + s * 0.07f;
        P[7] = sy - s * 0.48f;
        P[8] = sx - s * 0.07f;
        P[9] = sy - s * 0.48f;
        P[10] = sx - s * 0.2f;
        P[11] = sy - s * 0.62f;
        g.linearGradient(sx - s * 0.26f, 0, dark, sx + s * 0.26f, 0, lite);
        g.fillPoly(P, 6);
        g.setColor(M.alpha(0xFFFFFFFF, 0.5f));
        g.fillRect(sx - s * 0.13f, sy - s * 0.88f, sx - s * 0.08f, sy - s * 0.6f);
        g.setColor(lite);
        g.fillOval(sx, sy - s * 0.92f, s * 0.26f, s * 0.04f);
    }

    private static final int GOLD = 0xFFE0B23A, SILVER = 0xFFC9D1D6, BRONZE = 0xFFC07A45;

    /** Glass cabinets along both walls, full of cups, two pedestals with big trophies. */
    private void hallCabinets(Gfx g) {
        for (int s = -1; s <= 1; s += 2) {
            for (int k = 1; k >= 0; k--) cabinet(g, s, 5.8f + k * 3.4f, 5.8f + k * 3.4f + 2.6f, s * 7 + k * 3);
        }
        // pedestals with the biggest trophies
        for (int s = -1; s <= 1; s += 2) {
            float x = s * 4.9f, z = 5.4f;
            box(g, x - 0.35f, x + 0.35f, z - 0.35f, z + 0.35f, 0, 1.05f, 0xFF2B1B10);
            box(g, x - 0.42f, x + 0.42f, z - 0.42f, z + 0.42f, 1.05f, 1.13f, 0xFF4A3220);
            g.setColor(0xFFC9A227);
            front(g, x - 0.2f, x + 0.2f, 0.55f, 0.7f, z - 0.351f);
            cup(g, X(x, z), Y(1.13f, z), px(1.05f, z), s < 0 ? GOLD : SILVER);
        }
        // garlands of pennants near the ceiling, at both sides
        for (int s = -1; s <= 1; s += 2) {
            float z = 5.3f;
            float xa = s * rw, xb = s * 3.0f;
            int n = 9;
            g.setColor(0xFF8D7B5E);
            g.setStrokeWidth(Math.max(1f, px(0.012f, z)));
            float lx = 0, ly = 0;
            for (int i = 0; i <= n; i++) {
                float a = i / (float) n;
                float x = xa + (xb - xa) * a, y = rh - 0.25f - M.sin(a * M.PI) * 0.45f;
                float sx = X(x, z), sy = Y(y, z);
                if (i > 0) g.line(lx, ly, sx, sy);
                if (i > 0) {
                    int col = HANDLES[(i + (s > 0 ? 2 : 0)) % HANDLES.length];
                    g.setColor(col);
                    P[0] = lx;
                    P[1] = ly;
                    P[2] = sx;
                    P[3] = sy;
                    P[4] = (lx + sx) / 2;
                    P[5] = (ly + sy) / 2 + px(0.36f, z);
                    g.fillPoly(P, 3);
                    g.setColor(0xFF8D7B5E);
                }
                lx = sx;
                ly = sy;
            }
        }
    }

    /** One glass cabinet against the wall on side s (-1 left, 1 right) from depth z0 to z1. */
    private void cabinet(Gfx g, int s, float z0, float z1, int seed) {
        float xw = s * rw, xf = s * (rw - 0.72f);
        float xa = Math.min(xw, xf), xb = Math.max(xw, xf);
        // base and top
        box(g, xa, xb, z0, z1, 0, 0.6f, 0xFF3B2414);
        // lit inside
        wallPlane(xw - s * 0.01f);
        pp(z0, 2.45f);
        float top = SY;
        pp(z0, 0.6f);
        g.linearGradient(0, top, 0xFFF3DDAE, 0, SY, 0xFF8C6A3E);
        prect(g, z0, 0.6f, z1, 2.45f);
        // shelves and cups, far ones first
        Random r = new Random(seed);
        float[] shelf = {0.6f, 1.22f, 1.84f};
        for (int i = 0; i < shelf.length; i++) {
            float y = shelf[i];
            if (i > 0) {
                g.setColor(0x66E8F4F8);
                level(g, y, xa + 0.04f, xb - 0.04f, z0 + 0.05f, z1 - 0.05f);
                wallPlane(xf);
                g.setColor(0xCCEAF6FA);
                prect(g, z0 + 0.05f, y - 0.015f, z1 - 0.05f, y + 0.015f);
            }
            float x = (xw + xf) / 2;
            for (float z = z1 - 0.3f; z > z0 + 0.2f; z -= 0.42f + r.nextFloat() * 0.12f) {
                int m = r.nextInt(5);
                int metal = m < 2 ? GOLD : (m < 4 ? SILVER : BRONZE);
                float size = 0.32f + r.nextFloat() * 0.22f;
                if (r.nextFloat() < 0.25f) {
                    // a plaque instead of a cup
                    g.setColor(0xFF4A2E1C);
                    g.fillRect(X(x, z) - px(0.13f, z), Y(y + 0.32f, z), X(x, z) + px(0.13f, z), Y(y, z));
                    g.setColor(metal);
                    g.fillRect(X(x, z) - px(0.09f, z), Y(y + 0.27f, z), X(x, z) + px(0.09f, z), Y(y + 0.06f, z));
                } else {
                    cup(g, X(x, z), Y(y, z), px(size, z), metal);
                }
            }
        }
        // glass front with reflections, frame
        wallPlane(xf);
        g.setColor(0x16FFFFFF);
        prect(g, z0, 0.6f, z1, 2.45f);
        g.setColor(0x26FFFFFF);
        pquad(g, z0 + 0.3f, 0.6f, z0 + 0.7f, 0.6f, z0 + 1.3f, 2.45f, z0 + 0.9f, 2.45f);
        pquad(g, z0 + 1.0f, 0.6f, z0 + 1.15f, 0.6f, z0 + 1.75f, 2.45f, z0 + 1.6f, 2.45f);
        g.setColor(0xFF5A3A20);
        prect(g, z0, 0.6f, z0 + 0.06f, 2.45f);
        prect(g, z1 - 0.06f, 0.6f, z1, 2.45f);
        prect(g, (z0 + z1) / 2 - 0.03f, 0.6f, (z0 + z1) / 2 + 0.03f, 2.45f);
        box(g, xa, xb, z0 - 0.05f, z1 + 0.05f, 2.45f, 2.68f, 0xFF4A2E1C);
        g.setColor(0xFFC9A227);
        wallPlane(xf);
        prect(g, z0, 2.47f, z1, 2.5f);
    }

    private void hallFront(Gfx g) {
        // velvet rope between two brass posts
        float z = 2.25f;
        for (int s = -1; s <= 1; s += 2) {
            float x = s * 2.55f;
            float l = X(x - 0.06f, z), r = X(x + 0.06f, z);
            g.linearGradient(l, 0, 0xFF8A6A1E, r, 0, 0xFFF1D27A);
            g.fillRect(l, Y(1.0f, z), r, Y(0, z) + 40);
            g.setColor(0xFFE8C766);
            g.fillCircle(X(x, z), Y(1.04f, z), px(0.09f, z));
            g.setColor(0x66FFFFFF);
            g.fillCircle(X(x, z) - px(0.03f, z), Y(1.07f, z), px(0.03f, z));
        }
        g.setColor(0xFF9E1B22);
        g.setStrokeWidth(px(0.05f, z));
        float lx = 0, ly = 0;
        for (int i = 0; i <= 16; i++) {
            float a = i / 16f;
            float x = -2.55f + 5.1f * a, y = 0.92f - M.sin(a * M.PI) * 0.32f;
            float sx = X(x, z), sy = Y(y, z);
            if (i > 0) g.line(lx, ly, sx, sy);
            lx = sx;
            ly = sy;
        }
    }

    private void hallLive(Gfx g, int layer, float t) {
        if (layer == 0) {
            // faint cones of light from the spots onto the cabinets
            g.setBlend(Gfx.BLEND_LIGHT);
            for (int s = -1; s <= 1; s += 2) {
                for (int k = 0; k < 2; k++) {
                    float x = s * 5.75f, z = 7f + k * 3.4f;
                    float sx = X(x, z), sy = Y(rh, z), ex = X(s * 6.4f, z), ey = Y(1.0f, z);
                    float w0 = px(0.08f, z), w1 = px(0.7f, z);
                    P[0] = sx - w0;
                    P[1] = sy;
                    P[2] = sx + w0;
                    P[3] = sy;
                    P[4] = ex + w1;
                    P[5] = ey;
                    P[6] = ex - w1;
                    P[7] = ey;
                    g.linearGradient(0, sy, 0x30FFF1C8, 0, ey, 0x00FFF1C8);
                    g.fillPoly(P, 4);
                }
            }
            g.setBlend(Gfx.BLEND_NORMAL);
        } else if (layer == 1) {
            // sparkles on the cups
            Random r = new Random(44);
            g.setBlend(Gfx.BLEND_LIGHT);
            for (int i = 0; i < 14; i++) {
                int s = r.nextBoolean() ? 1 : -1;
                float z = 5.9f + r.nextFloat() * 5.8f, y = 0.9f + r.nextFloat() * 1.4f;
                float x = s * (rw - 0.36f);
                if (i < 2) {
                    x = (i == 0 ? -1 : 1) * 4.9f;
                    z = 5.4f;
                    y = 1.13f + 0.8f;
                }
                float ph = (t * (0.35f + r.nextFloat() * 0.3f) + r.nextFloat()) % 1f;
                float a = ph < 0.2f ? M.sin(ph / 0.2f * M.PI) : 0f;
                if (a <= 0.01f) continue;
                float sx = X(x, z), sy = Y(y, z), l = 4 + 10 * a;
                g.setColor(M.alpha(0xFFFFFFFF, a));
                g.setStrokeWidth(1.5f);
                g.line(sx - l, sy, sx + l, sy);
                g.line(sx, sy - l, sx, sy + l);
                g.radialGradient(sx, sy, l, M.alpha(0xFFFFF4C0, 0.8f * a), 0x00FFF4C0);
                g.fillCircle(sx, sy, l);
            }
            g.setBlend(Gfx.BLEND_NORMAL);
        }
    }
}
