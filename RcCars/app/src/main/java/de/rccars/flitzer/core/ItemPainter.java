package de.rccars.flitzer.core;

/** Drawing of the power-ups: symbols on the road, missiles, bombs, oil slicks, explosions, lightning and HUD icons. */
public final class ItemPainter {
    private static final float[] P = new float[96];

    private ItemPainter() {
    }

    // ------------------------------------------------------------------ symbols on the road

    /**
     * A power-up symbol floating above (x, y): a glass chip with a coloured rim showing the item, held
     * by a beam of light above a turning ring on the ground. pop 0..1 grows it back after it was taken.
     */
    public static void symbol(Gfx g, float x, float y, int kind, int i, float time, float pop) {
        float s = pop < 1f ? easeOut(pop) : 1f;
        if (s <= 0.02f) return;
        int col = Items.color(kind);
        float z = 15 + M.sin(time * 2.4f + i * 1.3f) * 3f;
        float gy = Proj.vy(y, 0), cy = Proj.vy(y, z);
        float R = 14.5f * s;
        // beam of light from the ground ring up to the chip
        g.linearGradient(x, gy, M.alpha(col, 0.42f * s), x, cy, M.alpha(col, 0f));
        g.fillRect(x - R * 0.55f, cy, x + R * 0.55f, gy);
        // halo
        g.radialGradient(x, cy, R * 1.9f, M.alpha(col, 0.5f), M.alpha(col, 0f));
        g.fillCircle(x, cy, R * 1.9f);
        // chip: dark glass so every symbol reads well, coloured rim, gloss
        float sway = 0.82f + 0.18f * M.cos(time * 1.9f + i * 0.7f);
        g.save();
        g.translate(x, cy);
        g.scale(sway, 1f);
        g.radialGradient(-R * 0.3f, -R * 0.4f, R * 1.4f, 0xF0384656, 0xF00E141C);
        g.fillCircle(0, 0, R);
        g.setStrokeWidth(3f * s);
        g.setColor(col);
        g.strokeCircle(0, 0, R - 1.2f * s);
        g.setStrokeWidth(1.2f);
        g.setColor(M.alpha(0xFFFFFFFF, 0.55f));
        g.strokeCircle(0, 0, R - 3.4f * s);
        icon(g, kind, 0, 0, R * 0.62f);
        g.setColor(0x55FFFFFF);
        g.fillOval(-R * 0.3f, -R * 0.55f, R * 0.42f, R * 0.17f);
        g.restore();
        // a spark circling the chip
        float a = time * 3.2f + i * 2.1f;
        float sx = x + M.cos(a) * R * 1.25f * sway, sy = cy + M.sin(a) * R * 0.5f;
        float tw = 0.6f + 0.4f * M.sin(time * 9f + i);
        g.setColor(M.alpha(0xFFFFFFFF, tw));
        g.fillCircle(sx, sy, 1.8f * s);
        g.setColor(M.alpha(col, tw * 0.6f));
        g.fillCircle(sx, sy, 3.2f * s);
    }

    /**
     * The flat parts of a power-up symbol for the 3D world, drawn on an upright plane on the face of the
     * modelled chip: the beam of light, the icon, the gloss and the circling spark.
     */
    public static void symbolFace(Gfx g, float x, float y, int kind, int i, float time, float pop) {
        float s = pop < 1f ? easeOut(pop) : 1f;
        if (s <= 0.02f) return;
        int col = Items.color(kind);
        float z = Crit3.chipZ(i, time);
        float gy = Proj.vy(y, 0), cy = Proj.vy(y, z);
        float R = Crit3.CHIP_R * s;
        g.linearGradient(x, gy, M.alpha(col, 0.42f * s), x, cy + R, M.alpha(col, 0f));
        g.fillRect(x - R * 0.55f, cy + R, x + R * 0.55f, gy);
        float sway = M.cos(Crit3.chipTurn(i, time));
        g.save();
        g.translate(x, cy);
        g.scale(sway, 1f);
        g.setStrokeWidth(1.2f);
        g.setColor(M.alpha(0xFFFFFFFF, 0.45f));
        g.strokeCircle(0, 0, R - 3.6f * s);
        icon(g, kind, 0, 0, R * 0.6f);
        g.setColor(0x44FFFFFF);
        g.fillOval(-R * 0.3f, -R * 0.55f, R * 0.42f, R * 0.17f);
        g.restore();
        float a = time * 3.2f + i * 2.1f;
        float sx = x + M.cos(a) * R * 1.25f * sway, sy = cy + M.sin(a) * R * 0.5f;
        float tw = 0.6f + 0.4f * M.sin(time * 9f + i);
        g.setColor(M.alpha(0xFFFFFFFF, tw));
        g.fillCircle(sx, sy, 1.8f * s);
        g.setColor(M.alpha(col, tw * 0.6f));
        g.fillCircle(sx, sy, 3.2f * s);
    }

    /** Glowing ring on the ground below a symbol (drawn with the shadows). */
    public static void symbolGlow(Gfx g, float x, float y, int kind, float pop, float time) {
        float s = pop < 1f ? easeOut(pop) : 1f;
        if (s <= 0.02f) return;
        int col = Items.color(kind);
        g.save();
        g.translate(x, y * Proj.K);
        g.scale(1, Proj.K);
        g.radialGradient(0, 0, 26 * s, M.alpha(col, 0.38f), M.alpha(col, 0f));
        g.fillCircle(0, 0, 26 * s);
        g.setColor(0x33000000);
        g.fillCircle(3, 4, 9 * s);
        g.setStrokeWidth(2.4f);
        g.setColor(M.alpha(col, 0.85f));
        float a0 = time * 1.6f, r = 19 * s;
        for (int k = 0; k < 3; k++) {
            int n = 8;
            for (int q = 0; q <= n; q++) {
                float a = a0 + k * M.TAU / 3 + 1.3f * q / n;
                P[q * 2] = M.cos(a) * r;
                P[q * 2 + 1] = M.sin(a) * r;
            }
            g.strokePoly(P, n + 1, false);
        }
        g.restore();
    }

    /** Pale glow and wisps around a car while the ghost power-up lasts. */
    public static void ghostAura(Gfx g, Car c, float time) {
        float fade = M.clamp(c.phantom / 0.8f, 0f, 1f);
        if (c.phantom < 1.5f && ((int) (time * 8)) % 2 == 0) fade *= 0.4f;
        float cx = c.x, cy = Proj.vy(c.y, c.z + 10);
        float r = c.spec.length * 0.8f;
        g.radialGradient(cx, cy, r, M.alpha(0xFFE3F2FD, 0.45f * fade), M.alpha(0xFFB3E5FC, 0f));
        g.fillOval(cx, cy, r, r * 0.8f);
        // wisps trailing behind
        float bx = -M.cos(c.a), by = -M.sin(c.a);
        for (int k = 0; k < 4; k++) {
            float u = ((time * 1.7f + k * 0.25f) % 1f);
            float d = c.spec.length * (0.35f + u * 0.9f);
            float wob = M.sin(time * 6f + k * 1.9f) * 6f;
            float wx = cx + bx * d - by * wob, wy = cy + (by * d + bx * wob) * Proj.K - u * 10f;
            g.setColor(M.alpha(0xFFFFFFFF, (1f - u) * 0.5f * fade));
            g.fillCircle(wx, wy, (1f - u) * 6f + 2f);
        }
    }

    static float easeOut(float t) {
        t = M.clamp(t, 0f, 1f);
        float u = 1f - t;
        return 1f - u * u * u + M.sin(t * M.PI) * 0.15f;
    }

    // ------------------------------------------------------------------ missiles and bombs

    public static void missile(Gfx g, float x, float y, float z, float a, float time) {
        float c = M.cos(a), s = M.sin(a);
        // flame
        float fx = x - c * 15, fy = y - s * 15;
        float fl = 1f + 0.25f * M.sin(time * 60f);
        float fvy = Proj.vy(fy, z);
        g.radialGradient(fx, fvy, 14 * fl, 0xAAFFE082, 0x00FF6D00);
        g.fillCircle(fx, fvy, 14 * fl);
        // fins
        g.setColor(0xFF263238);
        for (int k = -1; k <= 1; k += 2) {
            float rx = -s * k, ry = c * k;
            P[0] = x - c * 6;
            P[1] = Proj.vy(y - s * 6, z);
            P[2] = x - c * 13 + rx * 7;
            P[3] = Proj.vy(y - s * 13 + ry * 7, z);
            P[4] = x - c * 13;
            P[5] = Proj.vy(y - s * 13, z);
            g.fillPoly(P, 3);
        }
        P[0] = x - c * 7;
        P[1] = Proj.vy(y - s * 7, z);
        P[2] = x - c * 13;
        P[3] = Proj.vy(y - s * 13, z + 8);
        P[4] = x - c * 13;
        P[5] = Proj.vy(y - s * 13, z);
        g.fillPoly(P, 3);
        // body and nose
        G3.ellipsoidRot(g, x, y, z, a, 13, 3.6f, 3.6f, 0xFFE53935);
        G3.ellipsoidRot(g, x + c * 9, y + s * 9, z, a, 5, 3.0f, 3.0f, 0xFFECEFF1);
        float bx = x - c * 2, by = y - s * 2;
        g.setColor(0xCCFFFFFF);
        g.setStrokeWidth(1.6f);
        g.line(bx - s * 3.3f, Proj.vy(by + c * 3.3f, z + 1), bx + s * 3.3f, Proj.vy(by - c * 3.3f, z + 1));
    }

    /** Whether a bomb's warning light is lit: it blinks faster as the fuse burns down. */
    static boolean bombLampOn(float life, float time) {
        float period = life > 2f ? 0.5f : (life > 1f ? 0.25f : 0.12f);
        return (time % period) < period * 0.5f;
    }

    /** The glows of a modelled missile: its flame. */
    public static void missileFx(Gfx g, float x, float y, float z, float a, float time) {
        float c = M.cos(a), s = M.sin(a);
        float fx = x - c * 16, fy = y - s * 16;
        float fl = 1f + 0.25f * M.sin(time * 60f);
        float fvy = Proj.vy(fy, z);
        g.radialGradient(fx, fvy, 14 * fl, 0xAAFFE082, 0x00FF6D00);
        g.fillCircle(fx, fvy, 14 * fl);
        g.radialGradient(fx, fvy, 5 * fl, 0xEEFFFDE7, 0x00FFE082);
        g.fillCircle(fx, fvy, 5 * fl);
    }

    /** The glows of a modelled bomb: the burning fuse and the blinking light. */
    public static void bombFx(Gfx g, float x, float y, float z, float life, float time) {
        float cz = z + 9;
        float tx = x + 10, ty = Proj.vy(y - 1, cz + 14.5f);
        float sp = 0.7f + 0.3f * M.sin(time * 40f);
        g.radialGradient(tx, ty, 7 * sp, 0xFFFFF59D, 0x00FF9100);
        g.fillCircle(tx, ty, 7 * sp);
        if (bombLampOn(life, time)) {
            float lx = x + Crit3.LAMP_X, ly = Proj.vy(y + Crit3.LAMP_Y, cz + Crit3.LAMP_Z);
            g.radialGradient(lx, ly, 10, 0x88FF1744, 0x00FF1744);
            g.fillCircle(lx, ly, 10);
        }
    }

    public static void bomb(Gfx g, float x, float y, float z, float life, float time) {
        float r = 9f;
        float cy = Proj.vy(y, z + r);
        G3.sphere(g, x, y, z + r, r, 0xFF37474F);
        // cap and fuse
        G3.cylinder(g, x + 2, y - 1, z + r * 1.7f, 3f, 3f, 0xFF616161);
        float tx = x + 2, ty = Proj.vy(y - 1, z + r * 1.7f + 3);
        g.setColor(0xFF8D6E63);
        g.setStrokeWidth(1.4f);
        g.line(tx, ty, tx + 4, ty - 5);
        g.line(tx + 4, ty - 5, tx + 8, ty - 6);
        float sp = 0.7f + 0.3f * M.sin(time * 40f);
        g.radialGradient(tx + 8, ty - 6, 7 * sp, 0xFFFFF59D, 0x00FF9100);
        g.fillCircle(tx + 8, ty - 6, 7 * sp);
        // warning light blinking faster as the fuse burns down
        float period = life > 2f ? 0.5f : (life > 1f ? 0.25f : 0.12f);
        boolean on = (time % period) < period * 0.5f;
        g.setColor(on ? 0xFFFF1744 : 0xFF5D1010);
        g.fillCircle(x - 3, cy - 1, 2.2f);
        if (on) {
            g.radialGradient(x - 3, cy - 1, 10, 0x88FF1744, 0x00FF1744);
            g.fillCircle(x - 3, cy - 1, 10);
        }
        g.setColor(0x55FFFFFF);
        g.fillCircle(x - 3.5f, cy - 4.5f, 2.4f);
    }

    public static void shadow(Gfx g, float x, float y, float z, float r) {
        float h = Math.max(0, z);
        G3.shadow(g, x + h * Proj.SX * 0.5f + 3, y + h * Proj.SY * 0.5f + 3, r + h * 0.08f, r * 0.85f + h * 0.08f,
                M.clamp(0.36f - h * 0.003f, 0.08f, 0.36f));
    }

    // ------------------------------------------------------------------ decals on the ground

    /** A glossy oil slick; grow 0..1 while it spreads, alpha fades it out at the end. */
    public static void oil(Gfx g, float x, float y, float z, float r, float grow, float alpha, int seed, float time) {
        float rr = r * (0.3f + 0.7f * M.clamp(grow, 0f, 1f));
        float cy = Proj.vy(y, z);
        g.save();
        g.translate(x, cy);
        g.scale(1, Proj.K);
        // irregular puddle from a few blobs
        for (int k = 0; k < 5; k++) {
            float a = (seed * 37 + k * 71) % 360 * M.PI / 180f;
            float d = k == 0 ? 0 : rr * 0.42f;
            float br = k == 0 ? rr * 0.82f : rr * (0.42f + 0.1f * ((seed + k) % 3));
            g.radialGradient(M.cos(a) * d, M.sin(a) * d, br, M.alpha(0xFF0B0B0F, 0.92f * alpha), M.alpha(0xFF111118, 0.7f * alpha));
            g.fillCircle(M.cos(a) * d, M.sin(a) * d, br);
        }
        // rainbow sheen and sky reflection
        float sh = M.sin(time * 0.8f + seed) * rr * 0.1f;
        g.setStrokeWidth(rr * 0.12f);
        g.setColor(M.alpha(0xFF7E57C2, 0.32f * alpha));
        g.strokeCircle(sh, 0, rr * 0.5f);
        g.setColor(M.alpha(0xFF26A69A, 0.28f * alpha));
        g.strokeCircle(sh * 0.5f, 0, rr * 0.38f);
        g.setColor(M.alpha(0xFFFFCA28, 0.18f * alpha));
        g.strokeCircle(-sh, 0, rr * 0.62f);
        g.setColor(M.alpha(0xFFFFFFFF, 0.28f * alpha));
        g.fillOval(-rr * 0.25f, -rr * 0.25f, rr * 0.3f, rr * 0.1f);
        g.restore();
    }

    public static void scorch(Gfx g, float x, float y, float z, float alpha) {
        g.save();
        g.translate(x, Proj.vy(y, z));
        g.scale(1.25f, Proj.K * 1.1f);
        g.radialGradient(0, 0, 40, M.alpha(0xFF120C08, 0.7f * alpha), 0x00120C08);
        g.fillCircle(0, 0, 40);
        g.restore();
    }

    // ------------------------------------------------------------------ explosions and lightning

    /** Bright flash and shock ring of an explosion; t runs from 1 down to 0. */
    public static void explosion(Gfx g, float x, float y, float z, float t) {
        float k = 1f - t;
        float cy = Proj.vy(y, z + 10);
        float r = 26 + 70 * k;
        g.radialGradient(x, cy, r, M.alpha(0xFFFFF8E1, 0.9f * t), M.alpha(0xFFFF6D00, 0f));
        g.fillCircle(x, cy, r);
        g.save();
        g.translate(x, Proj.vy(y, 0));
        g.scale(1, Proj.K);
        g.setColor(M.alpha(0xFFFFFFFF, 0.55f * t));
        g.setStrokeWidth(6 * t + 1);
        g.strokeCircle(0, 0, 20 + 120 * k);
        g.restore();
    }

    /** A jagged lightning bolt from the sky down to (x, y, z); t runs from 1 down to 0. */
    public static void bolt(Gfx g, float x, float y, float z, int seed, float t, float time) {
        int seg = 11;
        float topX = x + 70, topY = Proj.vy(y, z) - 760;
        float botY = Proj.vy(y, z);
        int s = seed + (int) (time * 24f) * 7919;
        for (int i = 0; i <= seg; i++) {
            float f = i / (float) seg;
            float jx = i == 0 || i == seg ? 0 : (hash(s + i * 31) - 0.5f) * 46f * (1f - f * 0.5f);
            P[i * 2] = M.lerp(topX, x, f) + jx;
            P[i * 2 + 1] = M.lerp(topY, botY, f);
        }
        float a = M.clamp(t * 2.2f, 0f, 1f);
        g.setColor(M.alpha(0xFF80D8FF, 0.35f * a));
        g.setStrokeWidth(16f);
        g.strokePoly(P, seg + 1, false);
        g.setColor(M.alpha(0xFFB3E5FC, 0.8f * a));
        g.setStrokeWidth(5f);
        g.strokePoly(P, seg + 1, false);
        g.setColor(M.alpha(0xFFFFFFFF, a));
        g.setStrokeWidth(2f);
        g.strokePoly(P, seg + 1, false);
        // a side branch
        int b = 3 + (int) (hash(s + 5) * 5);
        float bx = P[b * 2], by = P[b * 2 + 1];
        g.setColor(M.alpha(0xFFE1F5FE, 0.7f * a));
        g.setStrokeWidth(1.6f);
        g.line(bx, by, bx + (hash(s + 9) - 0.3f) * 90, by + 60 + hash(s + 11) * 50);
        g.radialGradient(x, botY, 60, M.alpha(0xFFE1F5FE, 0.75f * a), 0x0080D8FF);
        g.fillCircle(x, botY, 60);
    }

    /** Little electric arcs around a car slowed down by lightning. */
    public static void shockArcs(Gfx g, Car c, float time) {
        int s = (int) (time * 20f) * 131 + c.number * 977;
        float cx = c.x, cy = Proj.vy(c.y, c.z + 10);
        g.radialGradient(cx, cy, 34, 0x4080D8FF, 0x0080D8FF);
        g.fillCircle(cx, cy, 34);
        g.setStrokeWidth(1.5f);
        for (int k = 0; k < 3; k++) {
            float a = hash(s + k * 13) * M.TAU;
            float r = 14 + hash(s + k * 17) * 10;
            float x0 = cx + M.cos(a) * r, y0 = cy + M.sin(a) * r * 0.7f;
            int n = 4;
            for (int i = 0; i <= n; i++) {
                float aa = a + i * 0.35f;
                float rr = r + (hash(s + k * 7 + i) - 0.5f) * 8;
                P[i * 2] = cx + M.cos(aa) * rr;
                P[i * 2 + 1] = cy + M.sin(aa) * rr * 0.7f;
            }
            g.setColor(k == 0 ? 0xFFFFFFFF : 0xFFB3E5FC);
            g.strokePoly(P, n + 1, false);
            g.fillCircle(x0, y0, 1.5f);
        }
    }

    /** Glassy bubble around a shielded car. */
    public static void shieldBubble(Gfx g, Car c, float time) {
        float cx = c.x, cy = Proj.vy(c.y, c.z + 14);
        float r = c.spec.length * 0.72f;
        float blink = c.shield < 1.5f && ((int) (time * 8)) % 2 == 0 ? 0.4f : 1f;
        g.radialGradient(cx - r * 0.3f, cy - r * 0.35f, r * 1.2f, M.alpha(0x6684FFFF, blink), M.alpha(0x2200BCD4, blink));
        g.fillOval(cx, cy, r, r * 0.82f);
        g.setStrokeWidth(2f);
        g.setColor(M.alpha(0xAAE0F7FA, blink));
        float a0 = time * 2.4f;
        int n = 12;
        for (int i = 0; i <= n; i++) {
            float a = a0 + M.PI * 0.8f * i / n;
            P[i * 2] = cx + M.cos(a) * r;
            P[i * 2 + 1] = cy + M.sin(a) * r * 0.82f;
        }
        g.strokePoly(P, n + 1, false);
        g.setColor(M.alpha(0xCCFFFFFF, blink));
        g.fillOval(cx - r * 0.42f, cy - r * 0.45f, r * 0.16f, r * 0.08f);
    }

    /** Wavy field lines between a magnet car and the car it pulls towards. */
    public static void magnetBeam(Gfx g, Car c, Car t, float time) {
        float x0 = c.x + M.cos(c.a) * c.spec.length * 0.4f, y0 = Proj.vy(c.y + M.sin(c.a) * c.spec.length * 0.4f, c.z + 14);
        float x1 = t.x, y1 = Proj.vy(t.y, t.z + 14);
        float dx = x1 - x0, dy = y1 - y0, l = Math.max(1f, M.len(dx, dy));
        float nx = -dy / l, ny = dx / l;
        int n = Math.min(46, Math.max(6, (int) (l / 18)));
        for (int w = 0; w < 2; w++) {
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n;
                float off = M.sin(u * 14f - time * 18f + w * M.PI) * 7f * M.sin(u * M.PI);
                P[i * 2] = x0 + dx * u + nx * off;
                P[i * 2 + 1] = y0 + dy * u + ny * off;
            }
            g.setStrokeWidth(w == 0 ? 3f : 1.6f);
            g.setColor(w == 0 ? 0x88EF5350 : 0xCCFFCDD2);
            g.strokePoly(P, n + 1, false);
        }
        // horseshoe glow on the car
        g.radialGradient(x0, y0, 22, 0x66FF5252, 0x00FF5252);
        g.fillCircle(x0, y0, 22);
    }

    /** Expanding ring of a jammer pulse and static sparks on jammed cars. */
    public static void jamRing(Gfx g, float x, float y, float t) {
        float u = 1f - t / 0.6f;
        float r = 40 + Items.JAMMER_R * u;
        g.setStrokeWidth(6f * (1f - u) + 1f);
        g.setColor(M.alpha(0xFFCE93D8, 0.7f * (1f - u)));
        int n = 40;
        for (int i = 0; i <= n; i++) {
            float a = M.TAU * i / n;
            P[i * 2] = x + M.cos(a) * r;
            P[i * 2 + 1] = y * Proj.K + M.sin(a) * r * Proj.K;
        }
        g.strokePoly(P, n + 1, false);
    }

    public static void jammedSparks(Gfx g, Car c, float time) {
        int s = (int) (time * 16f) * 97 + c.number * 541;
        float cx = c.x, cy = Proj.vy(c.y, c.z + 30);
        g.setStrokeWidth(1.6f);
        g.setColor(0xDDE1BEE7);
        for (int k = 0; k < 3; k++) {
            float a = hash(s + k * 11) * M.TAU;
            float r = 6 + hash(s + k * 5) * 10;
            g.line(cx + M.cos(a) * r, cy + M.sin(a) * r * 0.6f, cx + M.cos(a + 0.6f) * (r + 6), cy + M.sin(a + 0.6f) * (r + 6) * 0.6f);
        }
        // little question marks of confusion
        float bob = M.sin(time * 9f + c.number) * 3f;
        Ui.plainText(g, "?", cx + 14, cy - 10 + bob, 16, Gfx.ALIGN_CENTER, 0xFFE1BEE7, true);
    }

    private static float hash(int n) {
        n = (n << 13) ^ n;
        int v = (n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff;
        return v / 2147483648f;
    }

    // ------------------------------------------------------------------ HUD icons

    /** Item icon centered at (x, y) about 2*s wide. */
    public static void icon(Gfx g, int type, float x, float y, float s) {
        switch (type) {
            case Items.TURBO: {
                // flame-shaped arrow
                g.linearGradient(x, y - s, 0xFFFFEE58, x, y + s, 0xFFFF6D00);
                P[0] = x - s * 0.55f;
                P[1] = y + s * 0.85f;
                P[2] = x - s * 0.55f;
                P[3] = y - s * 0.05f;
                P[4] = x - s * 0.9f;
                P[5] = y - s * 0.05f;
                P[6] = x;
                P[7] = y - s * 0.95f;
                P[8] = x + s * 0.9f;
                P[9] = y - s * 0.05f;
                P[10] = x + s * 0.55f;
                P[11] = y - s * 0.05f;
                P[12] = x + s * 0.55f;
                P[13] = y + s * 0.85f;
                g.fillPoly(P, 7);
                g.setColor(0xFFFFFFFF);
                g.fillRoundRect(x - s * 0.22f, y - s * 0.05f, x + s * 0.22f, y + s * 0.6f, s * 0.1f);
                break;
            }
            case Items.MISSILE: {
                g.save();
                g.translate(x, y);
                g.rotate(-0.75f);
                g.setColor(0xFFFF9100);
                g.fillOval(-s * 0.95f, 0, s * 0.3f, s * 0.16f);
                g.setColor(0xFF263238);
                P[0] = -s * 0.45f;
                P[1] = 0;
                P[2] = -s * 0.8f;
                P[3] = -s * 0.42f;
                P[4] = -s * 0.8f;
                P[5] = s * 0.42f;
                g.fillPoly(P, 3);
                g.linearGradient(0, -s * 0.22f, 0xFFFF5252, 0, s * 0.22f, 0xFFB71C1C);
                g.fillRoundRect(-s * 0.7f, -s * 0.2f, s * 0.45f, s * 0.2f, s * 0.2f);
                g.setColor(0xFFECEFF1);
                P[0] = s * 0.42f;
                P[1] = -s * 0.2f;
                P[2] = s * 0.9f;
                P[3] = 0;
                P[4] = s * 0.42f;
                P[5] = s * 0.2f;
                g.fillPoly(P, 3);
                g.restore();
                break;
            }
            case Items.BOMB: {
                g.radialGradient(x - s * 0.25f, y - s * 0.1f, s * 1.1f, 0xFF78909C, 0xFF1C252B);
                g.fillCircle(x - s * 0.1f, y + s * 0.18f, s * 0.68f);
                g.setColor(0xFF616161);
                g.fillRoundRect(x + s * 0.12f, y - s * 0.62f, x + s * 0.5f, y - s * 0.3f, s * 0.06f);
                g.setColor(0xFF8D6E63);
                g.setStrokeWidth(s * 0.1f);
                g.line(x + s * 0.32f, y - s * 0.6f, x + s * 0.62f, y - s * 0.85f);
                g.radialGradient(x + s * 0.68f, y - s * 0.88f, s * 0.32f, 0xFFFFF59D, 0x00FF9100);
                g.fillCircle(x + s * 0.68f, y - s * 0.88f, s * 0.32f);
                g.setColor(0x66FFFFFF);
                g.fillCircle(x - s * 0.35f, y - s * 0.1f, s * 0.14f);
                break;
            }
            case Items.LIGHTNING: {
                g.radialGradient(x, y, s * 1.1f, 0x6680D8FF, 0x0080D8FF);
                g.fillCircle(x, y, s * 1.1f);
                float[] b = {0.15f, -1f, -0.55f, 0.1f, -0.05f, 0.1f, -0.25f, 1f, 0.6f, -0.2f, 0.08f, -0.2f};
                for (int k = 0; k < b.length; k += 2) {
                    P[k] = x + b[k] * s;
                    P[k + 1] = y + b[k + 1] * s;
                }
                g.linearGradient(x, y - s, 0xFFFFFDE7, x, y + s, 0xFFFFD600);
                g.fillPoly(P, b.length / 2);
                break;
            }
            case Items.OIL: {
                g.radialGradient(x, y + s * 0.4f, s * 0.95f, 0xFF16161C, 0xFF000000);
                g.fillOval(x, y + s * 0.45f, s * 0.95f, s * 0.42f);
                // drop
                P[0] = x;
                P[1] = y - s * 0.95f;
                P[2] = x + s * 0.42f;
                P[3] = y - s * 0.15f;
                P[4] = x - s * 0.42f;
                P[5] = y - s * 0.15f;
                g.setColor(0xFF1B1B22);
                g.fillPoly(P, 3);
                g.fillCircle(x, y - s * 0.1f, s * 0.43f);
                g.setColor(0x99FFFFFF);
                g.fillOval(x - s * 0.15f, y - s * 0.25f, s * 0.08f, s * 0.16f);
                g.setStrokeWidth(s * 0.08f);
                g.setColor(0x997E57C2);
                g.strokeCircle(x + s * 0.1f, y + s * 0.45f, s * 0.45f);
                g.setColor(0x7726A69A);
                g.strokeCircle(x + s * 0.1f, y + s * 0.45f, s * 0.3f);
                break;
            }
            case Items.SHIELD: {
                // blue-green crest with a shine
                P[0] = x;
                P[1] = y - s * 0.95f;
                P[2] = x + s * 0.8f;
                P[3] = y - s * 0.6f;
                P[4] = x + s * 0.7f;
                P[5] = y + s * 0.2f;
                P[6] = x;
                P[7] = y + s * 0.95f;
                P[8] = x - s * 0.7f;
                P[9] = y + s * 0.2f;
                P[10] = x - s * 0.8f;
                P[11] = y - s * 0.6f;
                g.linearGradient(x - s, y - s, 0xFF84FFFF, x + s, y + s, 0xFF00838F);
                g.fillPoly(P, 6);
                g.setColor(0xCCFFFFFF);
                g.setStrokeWidth(s * 0.1f);
                g.strokePoly(P, 6, true);
                g.setColor(0x88FFFFFF);
                g.fillOval(x - s * 0.3f, y - s * 0.4f, s * 0.18f, s * 0.32f);
                break;
            }
            case Items.MAGNET: {
                // red horseshoe with silver tips
                g.setStrokeWidth(s * 0.42f);
                g.setColor(0xFFE53935);
                float r = s * 0.5f;
                int n = 10;
                for (int i = 0; i <= n; i++) {
                    float a = M.PI * i / n;
                    P[i * 2] = x + M.cos(a) * r;
                    P[i * 2 + 1] = y + s * 0.05f + M.sin(a) * r;
                }
                g.strokePoly(P, n + 1, false);
                g.setColor(0xFFE53935);
                g.fillRect(x - r - s * 0.21f, y - s * 0.55f, x - r + s * 0.21f, y + s * 0.1f);
                g.fillRect(x + r - s * 0.21f, y - s * 0.55f, x + r + s * 0.21f, y + s * 0.1f);
                g.setColor(0xFFECEFF1);
                g.fillRect(x - r - s * 0.21f, y - s * 0.85f, x - r + s * 0.21f, y - s * 0.5f);
                g.fillRect(x + r - s * 0.21f, y - s * 0.85f, x + r + s * 0.21f, y - s * 0.5f);
                break;
            }
            case Items.SPRING: {
                // coil spring on a plate
                g.setColor(0xFF6D4C41);
                g.fillRoundRect(x - s * 0.7f, y + s * 0.62f, x + s * 0.7f, y + s * 0.88f, s * 0.08f);
                g.setStrokeWidth(s * 0.14f);
                g.setColor(0xFFB0BEC5);
                int n = 9;
                for (int i = 0; i <= n; i++) {
                    P[i * 2] = x + (i % 2 == 0 ? -s * 0.45f : s * 0.45f);
                    P[i * 2 + 1] = y + s * 0.55f - s * 1.25f * i / n;
                }
                g.strokePoly(P, n + 1, false);
                g.setColor(0xFF7CB342);
                g.fillRoundRect(x - s * 0.6f, y - s * 0.92f, x + s * 0.6f, y - s * 0.66f, s * 0.08f);
                break;
            }
            case Items.JAMMER: {
                // radio box with antenna and waves
                g.setColor(0xFF37474F);
                g.fillRoundRect(x - s * 0.55f, y - s * 0.15f, x + s * 0.55f, y + s * 0.8f, s * 0.12f);
                g.setColor(0xFFFFEB3B);
                g.fillCircle(x - s * 0.22f, y + s * 0.32f, s * 0.14f);
                g.setColor(0xFF90A4AE);
                g.fillRect(x + s * 0.05f, y + s * 0.18f, x + s * 0.4f, y + s * 0.26f);
                g.fillRect(x + s * 0.05f, y + s * 0.38f, x + s * 0.4f, y + s * 0.46f);
                g.setStrokeWidth(s * 0.09f);
                g.setColor(0xFFCFD8DC);
                g.line(x + s * 0.3f, y - s * 0.15f, x + s * 0.3f, y - s * 0.7f);
                g.setColor(0xFFCE93D8);
                for (int k = 1; k <= 2; k++) {
                    float r = s * 0.2f * k;
                    int n = 6;
                    for (int i = 0; i <= n; i++) {
                        float a = -M.PI * 0.85f + M.PI * 0.7f * i / n;
                        P[i * 2] = x + s * 0.3f + M.cos(a) * r;
                        P[i * 2 + 1] = y - s * 0.7f + M.sin(a) * r;
                    }
                    g.strokePoly(P, n + 1, false);
                }
                break;
            }
            case Items.GHOST: {
                // a friendly little ghost: round head, wavy hem, two eyes
                int n = 0;
                float r = s * 0.62f, top = y - s * 0.25f;
                for (int k = 0; k <= 10; k++) {
                    float a = M.PI + M.PI * k / 10f;
                    P[n++] = x + M.cos(a) * r;
                    P[n++] = top + M.sin(a) * r;
                }
                P[n++] = x + r;
                P[n++] = y + s * 0.7f;
                for (int k = 1; k <= 6; k++) {
                    P[n++] = x + r - 2 * r * k / 6f;
                    P[n++] = y + s * ((k & 1) == 1 ? 0.48f : 0.78f);
                }
                g.linearGradient(x, y - s, 0xFFFFFFFF, x, y + s, 0xFFB3E5FC);
                g.fillPoly(P, n / 2);
                g.setColor(0xFF263238);
                g.fillOval(x - s * 0.22f, y - s * 0.22f, s * 0.11f, s * 0.16f);
                g.fillOval(x + s * 0.22f, y - s * 0.22f, s * 0.11f, s * 0.16f);
                g.setColor(0x66F48FB1);
                g.fillOval(x - s * 0.36f, y + s * 0.02f, s * 0.1f, s * 0.06f);
                g.fillOval(x + s * 0.36f, y + s * 0.02f, s * 0.1f, s * 0.06f);
                break;
            }
            default: {
                // empty slot: a faint gift box
                g.setColor(0x44FFFFFF);
                g.fillRoundRect(x - s * 0.6f, y - s * 0.3f, x + s * 0.6f, y + s * 0.7f, s * 0.1f);
                g.setColor(0x33FFFFFF);
                g.fillRoundRect(x - s * 0.7f, y - s * 0.55f, x + s * 0.7f, y - s * 0.25f, s * 0.08f);
                g.setColor(0x55FFFFFF);
                g.fillRect(x - s * 0.1f, y - s * 0.55f, x + s * 0.1f, y + s * 0.7f);
                break;
            }
        }
        g.setColor(0xFF000000);
    }
}
