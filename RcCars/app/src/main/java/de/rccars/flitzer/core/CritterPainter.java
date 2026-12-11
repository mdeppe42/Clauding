package de.rccars.flitzer.core;

/** Draws animals and moving hazards in view space. */
public final class CritterPainter {
    private static final float[] P = new float[32];
    /** Height of the beam that pendulum hazards hang from. */
    public static final float BEAM_Z = 118f;
    /** Hub height and blade length of the windmill rotor. */
    public static final float HUB_Z = 82f, BLADE = 76f;

    private CritterPainter() {
    }

    /** Height of the critter's top for sorting / bounding boxes. */
    public static float top(Critter c) {
        switch (c.type) {
            case Critter.SWING:
            case Critter.WRECKER:
            case Critter.SCYTHE:
                return BEAM_Z;
            case Critter.WINDMILL:
                return HUB_Z + BLADE;
            case Critter.ROLLER:
                return 60;
            case Critter.GHOST:
                return c.z + 50;
            case Critter.CAT:
                return 150;
            default:
                return c.z + 30;
        }
    }

    public static float extent(Critter c) {
        switch (c.type) {
            case Critter.WINDMILL:
                return BLADE + 10;
            case Critter.DOG:
                return 40;
            case Critter.ROLLER:
                return 60;
            case Critter.PIT:
                return c.r * 2.8f;
            case Critter.CAT:
                return Critter.CAT_REACH + 40;
            default:
                return c.r + 14;
        }
    }

    public static void shadow(Gfx g, Critter c) {
        switch (c.type) {
            case Critter.WINDMILL:
            case Critter.PIT:
                return;
            case Critter.BIRD:
                if (c.state == 2) return;
                G3.castShadow(g, c.x + c.z * Proj.SX, c.y + c.z * Proj.SY, 5, 4, 0.35f * c.alpha);
                return;
            case Critter.BAT:
                G3.shadow(g, c.x + c.z * Proj.SX, c.y + c.z * Proj.SY, 10, 6, 0.18f);
                return;
            case Critter.GHOST:
                G3.shadow(g, c.x + c.z * Proj.SX * 0.5f, c.y + c.z * Proj.SY * 0.5f, 22, 16, 0.22f * c.alpha);
                return;
            case Critter.MOLE:
            case Critter.HAND:
                return;
            case Critter.DUCK:
                return;
            case Critter.CAT:
                G3.shadow(g, c.hx + 60 * Proj.SX - c.rdx * 4, c.hy + 60 * Proj.SY - c.rdy * 4, 46, 40, 0.4f);
                if (c.state == 1) G3.shadow(g, c.pawX + c.pawZ * Proj.SX, c.pawY + c.pawZ * Proj.SY, 12, 10, 0.3f);
                return;
            case Critter.ROLLER:
                G3.shadowRot(g, c.x + 20, c.y + 22, c.trackAng, 46, 38, 0.45f);
                return;
            case Critter.SWING:
            case Critter.WRECKER:
            case Critter.SCYTHE: {
                float d = Math.max(0.3f, 1f - c.z / 200f);
                G3.shadow(g, c.x + (c.z + 10) * Proj.SX, c.y + (c.z + 10) * Proj.SY, c.r * 1.15f, c.r, 0.4f * d);
                return;
            }
            default: {
                float h = c.z;
                float s = Math.max(0.4f, 1f - h / 120f);
                G3.shadow(g, c.x + (h + 4) * Proj.SX, c.y + (h + 4) * Proj.SY, c.r * 1.1f * (2 - s), c.r * 0.85f * (2 - s),
                        0.38f * s);
            }
        }
    }

    public static void draw(Gfx g, Critter c, float time) {
        switch (c.type) {
            case Critter.FROG:
                frog(g, c);
                break;
            case Critter.CHICKEN:
                chicken(g, c, time);
                break;
            case Critter.MOLE:
                mole(g, c);
                break;
            case Critter.DOG:
                dog(g, c, time);
                break;
            case Critter.SWING:
                swing(g, c);
                break;
            case Critter.WRECKER:
                wrecker(g, c);
                break;
            case Critter.SCYTHE:
                scythe(g, c);
                break;
            case Critter.ROLLER:
                roller(g, c);
                break;
            case Critter.GOLFBALL:
                golfBall(g, c);
                break;
            case Critter.WINDMILL:
                rotor(g, c);
                break;
            case Critter.GHOST:
                ghost(g, c, time);
                break;
            case Critter.HAND:
                hand(g, c);
                break;
            case Critter.PIT:
                pit(g, c, time);
                break;
            case Critter.CAT:
                cat(g, c, time);
                break;
            case Critter.BIRD:
                bird(g, c, time);
                break;
            case Critter.BAT:
                bat(g, c, time);
                break;
            case Critter.DUCK:
                duck(g, c, time);
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------------ static parts (baked)

    /** Frames that pendulum hazards hang from (posts are obstacles of their own). */
    public static void frame(Gfx g, int type, float hx, float hy, float trackAng, float span) {
        float ax = -M.sin(trackAng), ay = M.cos(trackAng);
        int col = type == Critter.WRECKER ? 0xFFF9A825 : (type == Critter.SCYTHE ? 0xFF3B3029 : 0xFF7A5634);
        float x1 = hx - ax * span, y1 = hy - ay * span, x2 = hx + ax * span, y2 = hy + ay * span;
        // beam as a thick line with a lit top
        float z = BEAM_Z;
        g.setColor(Proj.lit(col, 0.62f));
        g.setStrokeWidth(10f);
        g.line(x1, G3.vy(y1, z - 3), x2, G3.vy(y2, z - 3));
        g.setColor(Proj.lit(col, 1.0f));
        g.setStrokeWidth(5f);
        g.line(x1, G3.vy(y1, z + 1), x2, G3.vy(y2, z + 1));
        if (type == Critter.WRECKER) {
            g.setColor(0x88000000);
            g.setStrokeWidth(1f);
            int n = (int) (span * 2 / 14);
            for (int i = 0; i <= n; i++) {
                float f = i / (float) n;
                float px = M.lerp(x1, x2, f), py = M.lerp(y1, y2, f);
                g.line(px, G3.vy(py, z - 7), px + ax * 7, G3.vy(py + ay * 7, z + 1));
            }
        }
        if (type == Critter.SCYTHE) {
            // a crow sitting on the beam
            float px = M.lerp(x1, x2, 0.2f), py = M.lerp(y1, y2, 0.2f);
            G3.ellipsoid(g, px, py, z + 9, 5, 4, 6, 0xFF1A1A1A);
            G3.sphere(g, px + 3, py, z + 16, 3.2f, 0xFF1A1A1A);
            g.setColor(0xFFFFC107);
            g.fillCircle(px + 4.5f, G3.vy(py, z + 17), 0.9f);
        }
    }

    /** Molehill / grave dirt that stays on the ground. */
    public static void mound(Gfx g, int type, float x, float y, float r) {
        if (type == Critter.MOLE) {
            G3.ellipsoid(g, x, y, 0, r * 1.25f, r * 1.1f, 7, 0xFF5D4632);
            g.setColor(0x553E2C1E);
            for (int i = 0; i < 6; i++) {
                float a = i * 1.1f;
                g.fillCircle(x + M.cos(a) * r * 0.7f, G3.vy(y + M.sin(a) * r * 0.6f, 3), 2.2f);
            }
            g.setColor(0xFF2A1D12);
            g.fillOval(x, G3.vy(y, 5), r * 0.55f, r * 0.35f);
        } else if (type == Critter.HAND) {
            G3.ellipsoid(g, x, y, 0, r * 1.3f, r * 1.1f, 5, 0xFF3E3226);
            g.setColor(0xFF1C140E);
            g.fillOval(x, G3.vy(y, 3), r * 0.6f, r * 0.38f);
        }
    }

    // ------------------------------------------------------------------ animals

    private static void legs(Gfx g, float x, float y, float z, float a, float spread, float len, float phase, int col,
                             float w) {
        float c = M.cos(a), s = M.sin(a);
        g.setColor(col);
        g.setStrokeWidth(w);
        for (int i = 0; i < 4; i++) {
            float fu = (i < 2 ? 1 : -1) * spread, fv = (i % 2 == 0 ? 1 : -1) * spread * 0.6f;
            float swing = M.sin(phase + i * M.PI) * spread * 0.5f;
            float px = x + (fu) * c - fv * s, py = y + fu * s + fv * c;
            float fx = x + (fu + swing) * c - fv * s, fy = y + (fu + swing) * s + fv * c;
            g.line(px, G3.vy(py, z + len), fx, G3.vy(fy, Math.max(0, z - 0.5f)));
        }
    }

    private static void frog(Gfx g, Critter c) {
        float x = c.x, y = c.y, z = c.z, a = c.a;
        float ca = M.cos(a), sa = M.sin(a);
        boolean jump = z > 1.5f || c.state == 2;
        int skin = 0xFF5D9C2E, belly = 0xFFCDDC39;
        // hind legs
        for (int s = -1; s <= 1; s += 2) {
            float lx = x - ca * 6 - sa * s * 6, ly = y - sa * 6 + ca * s * 6;
            if (jump) {
                float ex = x - ca * 16 - sa * s * 4, ey = y - sa * 16 + ca * s * 4;
                g.setColor(Proj.lit(skin, 0.8f));
                g.setStrokeWidth(3.5f);
                g.line(lx, G3.vy(ly, z + 3), ex, G3.vy(ey, z + 1));
            } else {
                G3.ellipsoidRot(g, lx, ly, z + 2.5f, a, 5.5f, 3.2f, 2.5f, Proj.lit(skin, 0.9f));
            }
        }
        G3.ellipsoidRot(g, x, y, z + 4.5f, a, 8.5f, 6.5f, 4.5f, skin);
        G3.ellipsoidRot(g, x + ca * 1.5f, y + sa * 1.5f, z + 3.2f, a, 6f, 4.5f, 2.5f, belly);
        // eyes
        for (int s = -1; s <= 1; s += 2) {
            float ex = x + ca * 5 - sa * s * 3.2f, ey = y + sa * 5 + ca * s * 3.2f;
            G3.sphere(g, ex, ey, z + 8.5f, 2.3f, 0xFF7CB342);
            g.setColor(0xFF111111);
            g.fillCircle(ex + ca * 0.6f, G3.vy(ey + sa * 0.6f, z + 9), 1.1f);
        }
    }

    private static void chicken(Gfx g, Critter c, float time) {
        float x = c.x, y = c.y, z = c.z, a = c.a;
        float ca = M.cos(a), sa = M.sin(a);
        boolean run = c.state == 2;
        float ph = time * (run ? 26 : 9);
        // legs
        g.setColor(0xFFFFB300);
        g.setStrokeWidth(1.6f);
        for (int s = -1; s <= 1; s += 2) {
            float sw = run ? M.sin(ph + (s > 0 ? M.PI : 0)) * 4 : 0;
            float lx = x - sa * s * 3, ly = y + ca * s * 3;
            g.line(lx, G3.vy(ly, z + 8), lx + ca * sw, G3.vy(ly + sa * sw, z));
        }
        int body = 0xFFF5F0E6;
        // tail
        G3.ellipsoidRot(g, x - ca * 7, y - sa * 7, z + 15, a, 4f, 3.5f, 5f, Proj.lit(body, 0.92f));
        G3.ellipsoidRot(g, x, y, z + 12, a, 9f, 6.5f, 6.5f, body);
        // wings flapping when fleeing
        if (run) {
            float f = M.sin(time * 30) * 5;
            for (int s = -1; s <= 1; s += 2) {
                float wx = x - sa * s * 7, wy = y + ca * s * 7;
                g.setColor(Proj.lit(body, 0.85f));
                P[0] = x - sa * s * 3;
                P[1] = G3.vy(y + ca * s * 3, z + 14);
                P[2] = wx - ca * 5;
                P[3] = G3.vy(wy - sa * 5, z + 16 + f);
                P[4] = wx + ca * 4;
                P[5] = G3.vy(wy + sa * 4, z + 15 + f);
                g.fillPoly(P, 3);
            }
        }
        float hx = x + ca * 7, hy = y + sa * 7;
        float peck = c.state == 0 ? Math.max(0, M.sin(time * 5 + c.phase)) * 6 : 0;
        G3.sphere(g, hx, hy, z + 21 - peck, 4.2f, body);
        // comb, beak, wattle
        g.setColor(0xFFD32F2F);
        g.fillOval(hx - ca * 0.5f, G3.vy(hy, z + 25.5f - peck), 2.6f, 2f);
        g.fillCircle(hx + ca * 3, G3.vy(hy + sa * 3, z + 18 - peck), 1.2f);
        g.setColor(0xFFFFA000);
        P[0] = hx + ca * 3.5f - sa * 1.2f;
        P[1] = G3.vy(hy + sa * 3.5f + ca * 1.2f, z + 21 - peck);
        P[2] = hx + ca * 3.5f + sa * 1.2f;
        P[3] = G3.vy(hy + sa * 3.5f - ca * 1.2f, z + 21 - peck);
        P[4] = hx + ca * 7;
        P[5] = G3.vy(hy + sa * 7, z + 20 - peck);
        g.fillPoly(P, 3);
        g.setColor(0xFF111111);
        g.fillCircle(hx + ca * 1.5f - sa * 2.2f, G3.vy(hy + sa * 1.5f + ca * 2.2f, z + 22.5f - peck), 0.8f);
    }

    private static void mole(Gfx g, Critter c) {
        float v = c.val;
        if (v <= 0.02f) return;
        float x = c.hx, y = c.hy;
        float z = -10 + 18 * v;
        int fur = 0xFF3E3A36;
        g.save();
        float clipY = G3.vy(y + 6, 4);
        g.clipRect(x - 30, clipY - 60, x + 30, clipY);
        G3.ellipsoid(g, x, y, z + 6, 8, 7, 11, fur);
        // snout and nose
        G3.ellipsoid(g, x, y + 5, z + 8, 3.5f, 4, 3, 0xFFB08A7A);
        g.setColor(0xFFF48FB1);
        g.fillCircle(x, G3.vy(y + 9, z + 8.5f), 2f);
        // tiny eyes
        g.setColor(0xFF111111);
        g.fillCircle(x - 3, G3.vy(y + 5, z + 12.5f), 0.9f);
        g.fillCircle(x + 3, G3.vy(y + 5, z + 12.5f), 0.9f);
        // digging claws
        g.setColor(0xFFE8C9B6);
        g.fillOval(x - 7, G3.vy(y + 6, z + 5), 3.2f, 2f);
        g.fillOval(x + 7, G3.vy(y + 6, z + 5), 3.2f, 2f);
        g.restore();
        // soil crumbs
        if (c.state == 1) {
            g.setColor(0xFF5D4632);
            for (int i = 0; i < 5; i++) {
                float a = i * 1.3f;
                g.fillCircle(x + M.cos(a) * 9 * v, G3.vy(y + M.sin(a) * 6, 8 + 10 * v * (i % 2)), 1.6f);
            }
        }
    }

    private static void dog(Gfx g, Critter c, float time) {
        float x = c.x, y = c.y, z = c.z, a = c.a;
        float ca = M.cos(a), sa = M.sin(a);
        // chain from the anchor next to the dog house
        g.setColor(0xFF9E9E9E);
        g.setStrokeWidth(1.3f);
        float sag = 6;
        float mx = (c.hx + x) / 2, my = (c.hy + y) / 2;
        g.line(c.hx, G3.vy(c.hy, 2), mx, G3.vy(my, Math.max(0, 6 - sag)));
        g.line(mx, G3.vy(my, Math.max(0, 6 - sag)), x - ca * 2, G3.vy(y - sa * 2, z + 16));
        g.setColor(0xFF616161);
        g.fillCircle(c.hx, G3.vy(c.hy, 2), 2.5f);
        boolean run = c.state == 1;
        float ph = time * (run ? 20 : 6);
        int fur = 0xFF8D5A2B, dark = 0xFF4E3018;
        legs(g, x, y, z, a, 8, 10, run ? ph : 0, dark, 3f);
        // tail wagging
        float wag = M.sin(time * (run ? 18 : 8)) * 0.6f;
        float tx = x - ca * 12, ty = y - sa * 12;
        g.setColor(fur);
        g.setStrokeWidth(3f);
        g.line(tx, G3.vy(ty, z + 18), tx - M.cos(a + wag) * 9, G3.vy(ty - M.sin(a + wag) * 9, z + 26));
        G3.ellipsoidRot(g, x, y, z + 16, a, 14, 7.5f, 7.5f, fur);
        G3.ellipsoidRot(g, x + ca * 4, y + sa * 4, z + 14, a, 8, 6, 5, 0xFFD7B48A);
        // head
        float hx = x + ca * 15, hy = y + sa * 15;
        G3.sphere(g, hx, hy, z + 26, 7f, fur);
        G3.ellipsoidRot(g, hx + ca * 6, hy + sa * 6, z + 23.5f, a, 5.5f, 3.6f, 3.2f, 0xFFC4996A);
        g.setColor(0xFF111111);
        g.fillCircle(hx + ca * 10.5f, G3.vy(hy + sa * 10.5f, z + 25), 1.8f);
        g.fillCircle(hx + ca * 3.5f - sa * 3, G3.vy(hy + sa * 3.5f + ca * 3, z + 29), 1.1f);
        g.fillCircle(hx + ca * 3.5f + sa * 3, G3.vy(hy + sa * 3.5f - ca * 3, z + 29), 1.1f);
        // ears
        for (int s = -1; s <= 1; s += 2) {
            G3.ellipsoidRot(g, hx - sa * s * 6, hy + ca * s * 6, z + 28, a, 2.8f, 2.5f, 5f, dark);
        }
        if (run && M.sin(time * 11) > 0) {
            // open mouth with teeth when barking
            g.setColor(0xFFC62828);
            g.fillOval(hx + ca * 9, G3.vy(hy + sa * 9, z + 21), 3, 2);
            g.setColor(0xFFFFFFFF);
            g.fillCircle(hx + ca * 9.5f - 1.5f, G3.vy(hy + sa * 9.5f, z + 22), 0.7f);
            g.fillCircle(hx + ca * 9.5f + 1.5f, G3.vy(hy + sa * 9.5f, z + 22), 0.7f);
        }
        // red collar
        g.setColor(0xFFD32F2F);
        g.setStrokeWidth(2.2f);
        g.line(hx - ca * 4 - sa * 5, G3.vy(hy - sa * 4 + ca * 5, z + 21), hx - ca * 4 + sa * 5, G3.vy(hy - sa * 4 - ca * 5, z + 21));
    }

    /**
     * The big garden cat, sitting upright and facing the road: ginger tabby with a white chest, muzzle and
     * paws; the head follows the cars, the tail swishes, one front leg strikes.
     */
    private static void cat(Gfx g, Critter c, float time) {
        float x = c.hx, y = c.hy, a = c.a;
        float ca = M.cos(a), sa = M.sin(a);
        float sx = -sa, sy = ca;
        int fur = 0xFFD9893A, dark = 0xFFA45A20, white = 0xFFF5EDE0, pink = 0xFFF2A0A8;
        boolean back = sa < -0.3f; // seen from behind: the tail is in front
        if (!back) catTail(g, c, x, y, ca, sa, sx, sy, time, fur, dark);
        // haunches and hind paws
        for (int s = -1; s <= 1; s += 2) G3.ellipsoidRot(g, x - ca * 6 + sx * s * 22, y - sa * 6 + sy * s * 22, 8, a, 16, 7, 7, white);
        G3.ellipsoidRot(g, x - ca * 12, y - sa * 12, 26, a, 32, 30, 26, fur);
        g.setColor(0x55000000 | (dark & 0xFFFFFF));
        g.setStrokeWidth(3.5f);
        for (int k = -1; k <= 1; k++) {
            float px = x - ca * (12 + k * 10), py = y - sa * (12 + k * 10);
            g.line(px - sx * 24, G3.vy(py - sy * 24, 30), px - sx * 8, G3.vy(py - sy * 8, 46));
            g.line(px + sx * 24, G3.vy(py + sy * 24, 30), px + sx * 8, G3.vy(py + sy * 8, 46));
        }
        // upright chest
        G3.ellipsoidRot(g, x + ca * 8, y + sa * 8, 58, a, 20, 22, 34, fur);
        G3.ellipsoidRot(g, x + ca * 20, y + sa * 20, 56, a, 8, 13, 24, white);
        // front legs: one strikes
        for (int s = -1; s <= 1; s += 2) {
            float shx = x + ca * 18 + sx * s * 11, shy = y + sa * 18 + sy * s * 11;
            float fx, fy, fz;
            if (c.state == 1 && s == c.pawSide) {
                fx = c.pawX;
                fy = c.pawY;
                fz = c.pawZ;
            } else {
                fx = x + ca * 32 + sx * s * 11;
                fy = y + sa * 32 + sy * s * 11;
                fz = 0;
            }
            g.setColor(fur);
            g.setStrokeWidth(12f);
            g.line(shx, G3.vy(shy, 62), fx, G3.vy(fy, fz + 6));
            G3.ellipsoidRot(g, fx, fy, fz + 5, a, 9, 8, 5, white);
            if (c.state == 1 && s == c.pawSide && c.val > 0.4f) {
                // claws out
                g.setColor(0xFFFFFFFF);
                g.setStrokeWidth(1.6f);
                for (int k = -1; k <= 1; k++) {
                    float bx = fx + ca * 8 + sx * k * 4, by = fy + sa * 8 + sy * k * 4;
                    g.line(bx, G3.vy(by, fz + 5), bx + ca * 5, G3.vy(by + sa * 5, fz + 3));
                }
            }
        }
        // head
        float ha = a + c.catLook;
        float hca = M.cos(ha), hsa = M.sin(ha), hsx = -hsa, hsy = hca;
        float hx = x + ca * 16, hy = y + sa * 16, hz = 104;
        boolean face = hsa > -0.35f;
        for (int s = -1; s <= 1; s += 2) {
            // ears
            float ex = hx + hsx * s * 12 - hca * 3, ey = hy + hsy * s * 12 - hsa * 3;
            P[0] = ex - hsx * s * 8;
            P[1] = G3.vy(ey - hsy * s * 8, hz + 12);
            P[2] = ex + hsx * s * 7;
            P[3] = G3.vy(ey + hsy * s * 7, hz + 10);
            P[4] = ex + hsx * s * 2;
            P[5] = G3.vy(ey + hsy * s * 2, hz + 34);
            g.setColor(fur);
            g.fillPoly(P, 3);
            if (face) {
                P[0] = ex - hsx * s * 4 + hca * 1.5f;
                P[1] = G3.vy(ey - hsy * s * 4 + hsa * 1.5f, hz + 14);
                P[2] = ex + hsx * s * 4 + hca * 1.5f;
                P[3] = G3.vy(ey + hsy * s * 4 + hsa * 1.5f, hz + 13);
                P[4] = ex + hsx * s * 1.5f + hca * 1.5f;
                P[5] = G3.vy(ey + hsy * s * 1.5f + hsa * 1.5f, hz + 28);
                g.setColor(pink);
                g.fillPoly(P, 3);
            }
        }
        G3.sphere(g, hx, hy, hz, 21, fur);
        // forehead stripes
        g.setColor(0x88000000 | (dark & 0xFFFFFF));
        g.setStrokeWidth(2.5f);
        for (int k = -1; k <= 1; k++) {
            float bx = hx + hsx * k * 6 + hca * 6, by = hy + hsy * k * 6 + hsa * 6;
            g.line(bx, G3.vy(by, hz + 18), bx - hca * 4, G3.vy(by - hsa * 4, hz + 10));
        }
        if (face) {
            float mx = hx + hca * 15, my = hy + hsa * 15;
            G3.ellipsoidRot(g, mx, my, hz - 7, ha, 8, 11, 7, white);
            for (int s = -1; s <= 1; s += 2) {
                float ex = hx + hca * 14 + hsx * s * 8, ey = hy + hsa * 14 + hsy * s * 8;
                float evy = G3.vy(ey, hz + 4);
                g.setColor(0xFF9CCC3C);
                g.fillOval(ex, evy, 4.2f, 3.6f);
                g.setColor(0xFF1B1B1B);
                g.fillOval(ex + hca * 0.8f, evy, 1.1f, 3.2f);
                g.setColor(0xCCFFFFFF);
                g.fillCircle(ex - 1.2f, evy - 1.2f, 0.9f);
                // whiskers
                g.setColor(0xCCFFFFFF);
                g.setStrokeWidth(0.9f);
                for (int k = 0; k < 3; k++) {
                    float wx = mx + hsx * s * 5, wy = my + hsy * s * 5;
                    g.line(wx, G3.vy(wy, hz - 6), wx + hsx * s * 18 + hca * 3, G3.vy(wy + hsy * s * 18 + hsa * 3, hz - 3 - k * 3));
                }
            }
            g.setColor(pink);
            g.fillCircle(mx + hca * 6, G3.vy(my + hsa * 6, hz - 2), 2.6f);
            if (c.state == 1) {
                // hissing: an open mouth
                g.setColor(0xFF5A1F24);
                g.fillOval(mx + hca * 6, G3.vy(my + hsa * 6, hz - 10), 4f, 2.6f);
            }
        }
        if (back) catTail(g, c, x, y, ca, sa, sx, sy, time, fur, dark);
    }

    private static void catTail(Gfx g, Critter c, float x, float y, float ca, float sa, float sx, float sy, float time,
                                int fur, int dark) {
        float sw = M.sin(time * (c.state == 1 ? 9f : 2.4f) + c.phase) * (c.state == 0 ? 0.6f : 1.1f);
        float px = x - ca * 38, py = y - sa * 38, pz = 8;
        g.setStrokeWidth(10f);
        for (int k = 1; k <= 8; k++) {
            float f = k / 8f;
            float ang = sw * f * 1.6f;
            float nx = x - ca * (38 + 30 * f) + sx * M.sin(ang) * 34 * f;
            float ny = y - sa * (38 + 30 * f) + sy * M.sin(ang) * 34 * f;
            float nz = 8 + 34 * f * f;
            g.setColor(k > 6 ? dark : fur);
            g.line(px, G3.vy(py, pz), nx, G3.vy(ny, nz));
            px = nx;
            py = ny;
            pz = nz;
        }
    }

    private static void smallCat(Gfx g, Critter c, float time) {
        float x = c.x, y = c.y, z = c.z, a = c.a;
        float ca = M.cos(a), sa = M.sin(a);
        boolean walk = c.state == 1 || c.state == 3;
        int fur = 0xFF8A8580, dark = 0xFF57524D;
        legs(g, x, y, z, a, 6, 8, walk ? time * 16 : 0, dark, 2.4f);
        float tw = M.sin(time * 3 + c.phase) * 0.5f;
        float tx = x - ca * 10, ty = y - sa * 10;
        g.setColor(fur);
        g.setStrokeWidth(2.6f);
        float ex = tx - M.cos(a + tw) * 6, ey = ty - M.sin(a + tw) * 6;
        g.line(tx, G3.vy(ty, z + 12), ex, G3.vy(ey, z + 20));
        g.line(ex, G3.vy(ey, z + 20), ex - M.cos(a - 0.6f) * 4, G3.vy(ey - M.sin(a - 0.6f) * 4, z + 24));
        G3.ellipsoidRot(g, x, y, z + 12, a, 11, 5.5f, 5.5f, fur);
        // tabby stripes
        g.setColor(0x55302C28);
        g.setStrokeWidth(1.4f);
        for (int i = -1; i <= 1; i++) {
            float px = x + ca * i * 4, py = y + sa * i * 4;
            g.line(px - sa * 4, G3.vy(py + ca * 4, z + 15), px + sa * 4, G3.vy(py - ca * 4, z + 15));
        }
        float hx = x + ca * 11, hy = y + sa * 11;
        G3.sphere(g, hx, hy, z + 19, 5f, fur);
        for (int s = -1; s <= 1; s += 2) {
            float ex2 = hx - sa * s * 3.2f, ey2 = hy + ca * s * 3.2f;
            P[0] = ex2 - 2;
            P[1] = G3.vy(ey2, z + 22);
            P[2] = ex2 + 2;
            P[3] = G3.vy(ey2, z + 22);
            P[4] = ex2;
            P[5] = G3.vy(ey2, z + 28);
            g.setColor(dark);
            g.fillPoly(P, 3);
            g.setColor(0xFFC6FF00);
            g.fillCircle(hx + ca * 3.5f - sa * s * 2, G3.vy(hy + sa * 3.5f + ca * s * 2, z + 20), 1.1f);
        }
    }

    private static void bird(Gfx g, Critter c, float time) {
        if (c.state == 2 || c.alpha <= 0.02f) return;
        float x = c.x, y = c.y, z = c.z, a = c.a;
        float ca = M.cos(a), sa = M.sin(a);
        int col = 0xFF4E4036;
        if (c.state == 1) {
            float flap = M.sin(time * 34) * 9;
            g.setColor(M.alpha(col, c.alpha));
            for (int s = -1; s <= 1; s += 2) {
                P[0] = x - ca * 2;
                P[1] = G3.vy(y - sa * 2, z + 3);
                P[2] = x + ca * 3;
                P[3] = G3.vy(y + sa * 3, z + 3);
                P[4] = x - sa * s * 11;
                P[5] = G3.vy(y + ca * s * 11, z + 3 + flap);
                g.fillPoly(P, 3);
            }
        }
        G3.ellipsoidRot(g, x, y, z + 4, a, 5, 3, 3, col);
        G3.sphere(g, x + ca * 4.5f, y + sa * 4.5f, z + 6.5f, 2.4f, col);
        g.setColor(0xFFFFA000);
        g.fillCircle(x + ca * 7, G3.vy(y + sa * 7, z + 6.2f), 1f);
    }

    private static void bat(Gfx g, Critter c, float time) {
        float x = c.x, y = c.y, z = c.z, a = c.a;
        float ca = M.cos(a), sa = M.sin(a);
        float flap = M.sin(time * 22 + c.phase);
        int col = 0xFF1B1720;
        g.setColor(col);
        for (int s = -1; s <= 1; s += 2) {
            float wx = -sa * s, wy = ca * s;
            float tipZ = z + flap * 10;
            P[0] = x + ca * 3;
            P[1] = G3.vy(y + sa * 3, z);
            P[2] = x + wx * 10 + ca * 3;
            P[3] = G3.vy(y + wy * 10 + sa * 3, (z + tipZ) / 2 + 3);
            P[4] = x + wx * 18;
            P[5] = G3.vy(y + wy * 18, tipZ);
            P[6] = x + wx * 12 - ca * 4;
            P[7] = G3.vy(y + wy * 12 - sa * 4, (z + tipZ) / 2 - 2);
            P[8] = x + wx * 6 - ca * 2;
            P[9] = G3.vy(y + wy * 6 - sa * 2, z - 1);
            P[10] = x - ca * 3;
            P[11] = G3.vy(y - sa * 3, z);
            g.fillPoly(P, 6);
        }
        G3.ellipsoidRot(g, x, y, z, a, 4.5f, 3f, 3f, 0xFF2A2430);
        g.setColor(0xFFFF5252);
        g.fillCircle(x + ca * 3 - sa * 1.2f, G3.vy(y + sa * 3 + ca * 1.2f, z + 1.5f), 0.7f);
        g.fillCircle(x + ca * 3 + sa * 1.2f, G3.vy(y + sa * 3 - ca * 1.2f, z + 1.5f), 0.7f);
    }

    /** The ring spreading on the water behind a swimming duck. */
    public static void ripple(Gfx g, Critter c, float time) {
        float ca = M.cos(c.a), sa = M.sin(c.a);
        g.setColor(0x44FFFFFF);
        g.setStrokeWidth(1.2f);
        float rp = (time * 0.8f + c.phase) % 1f;
        g.save();
        g.translate(c.x - ca * 8, c.y * Proj.K - sa * 8 * Proj.K);
        g.scale(1, Proj.K);
        g.strokeCircle(0, 0, 10 + rp * 16);
        g.restore();
    }

    private static void duck(Gfx g, Critter c, float time) {
        float x = c.x, y = c.y, a = c.a;
        float ca = M.cos(a), sa = M.sin(a);
        float bob = M.sin(time * 2.5f + c.phase) * 0.8f;
        ripple(g, c, time);
        boolean male = ((int) (c.phase * 10)) % 2 == 0;
        int body = male ? 0xFF9E9A8E : 0xFF8D6E4F;
        G3.ellipsoidRot(g, x, y, 3 + bob, a, 11, 6.5f, 5f, body);
        G3.ellipsoidRot(g, x - ca * 6, y - sa * 6, 6 + bob, a, 4, 4, 3, Proj.lit(body, 0.7f));
        float hx = x + ca * 8, hy = y + sa * 8;
        G3.sphere(g, hx, hy, 12 + bob, 4f, male ? 0xFF1B5E20 : 0xFF7A5A3A);
        if (male) {
            g.setColor(0xFFFFFFFF);
            g.setStrokeWidth(1.2f);
            g.line(hx - ca * 3 - sa * 3, G3.vy(hy - sa * 3 + ca * 3, 8.5f + bob), hx - ca * 3 + sa * 3, G3.vy(hy - sa * 3 - ca * 3, 8.5f + bob));
        }
        g.setColor(0xFFFFB300);
        g.fillOval(hx + ca * 4.5f, G3.vy(hy + sa * 4.5f, 11 + bob), 2.6f, 1.4f);
        g.setColor(0xFF111111);
        g.fillCircle(hx + ca * 1.5f - sa * 2, G3.vy(hy + sa * 1.5f + ca * 2, 13.5f + bob), 0.8f);
    }

    // ------------------------------------------------------------------ hazards

    private static void rope(Gfx g, Critter c, float endZ, int col, float w) {
        g.setColor(col);
        g.setStrokeWidth(w);
        g.line(c.hx, G3.vy(c.hy, BEAM_Z - 4), c.x, G3.vy(c.y, endZ));
    }

    private static void swing(Gfx g, Critter c) {
        float r = c.r;
        float tz = c.z + r;
        rope(g, c, tz + r * 0.6f, 0xFFC8B48A, 2f);
        // tire hanging vertically, its plane along the swing direction
        // seen from the camera, the ring's width depends on its facing
        float face = Math.abs(M.sin(c.trackAng));
        float rx = Math.max(r * 0.35f, r * (0.35f + 0.65f * face));
        float cy = G3.vy(c.y, tz);
        float ry = r * 0.95f;
        g.setColor(0xFF1E1E1E);
        g.fillOval(c.x, cy, rx, ry);
        g.setColor(0xFF353535);
        g.fillOval(c.x - rx * 0.12f, cy - ry * 0.1f, rx * 0.8f, ry * 0.8f);
        // hole
        g.setColor(0xFF6E5A3A);
        g.fillOval(c.x, cy, rx * 0.5f, ry * 0.52f);
        g.setColor(0x55FFFFFF);
        g.setStrokeWidth(1.2f);
        g.line(c.x - rx * 0.6f, cy - ry * 0.75f, c.x - rx * 0.1f, cy - ry * 0.92f);
    }

    private static void wrecker(Gfx g, Critter c) {
        float r = c.r;
        float bz = c.z + r;
        rope(g, c, bz + r, 0xFF424242, 2.4f);
        g.setColor(0xFF616161);
        g.fillRect(c.x - 3, G3.vy(c.y, bz + r + 6), c.x + 3, G3.vy(c.y, bz + r - 1));
        G3.sphere(g, c.x, c.y, bz, r, 0xFF3A3A3A);
        g.setColor(0x22FFFFFF);
        g.fillCircle(c.x - r * 0.3f, G3.vy(c.y, bz) - r * 0.35f, r * 0.3f);
    }

    private static void scythe(Gfx g, Critter c) {
        float tz = c.z + 10;
        rope(g, c, tz + 18, 0xFF5D5D5D, 1.8f);
        // swinging blade
        float tilt = -c.val * 0.5f;
        float ax = c.ax, ay = c.ay;
        float hx = c.x, hy = c.y, hz = tz + 18;
        float ex = hx + ax * M.sin(tilt) * 24, ey = hy + ay * M.sin(tilt) * 24, ez = hz - M.cos(tilt) * 24;
        g.setColor(0xFF5D4632);
        g.setStrokeWidth(3f);
        g.line(hx, G3.vy(hy, hz), ex, G3.vy(ey, ez));
        float dir = c.val >= 0 ? 1 : -1;
        float bx = ex + ax * 26 * dir, by = ey + ay * 26 * dir;
        P[0] = ex;
        P[1] = G3.vy(ey, ez + 3);
        P[2] = (ex + bx) / 2;
        P[3] = G3.vy((ey + by) / 2, ez + 10);
        P[4] = bx;
        P[5] = G3.vy(by, ez - 4);
        P[6] = (ex + bx) / 2;
        P[7] = G3.vy((ey + by) / 2, ez + 2);
        P[8] = ex;
        P[9] = G3.vy(ey, ez - 3);
        g.linearGradient(ex, 0, 0xFFB0BEC5, bx, 0, 0xFFECEFF1);
        g.fillPoly(P, 5);
        g.setColor(0x88FFFFFF);
        g.setStrokeWidth(1f);
        g.line(ex, G3.vy(ey, ez - 2.5f), bx, G3.vy(by, ez - 3.5f));
    }

    private static void roller(Gfx g, Critter c) {
        // road roller driving across the road (heading along the across vector)
        float dirX = c.vx, dirY = c.vy;
        float heading = (float) Math.atan2(c.ay, c.ax);
        if (dirX * c.ax + dirY * c.ay < -1) heading += M.PI;
        CarRenderer.beginModel(c.x, c.y, 0, heading);
        float spin = c.val;
        CarRenderer.modelBox(0xFF303030, false, 0, 0, 6, 26, 14, 8);
        CarRenderer.modelWheel(24, 0, 17, 17, 26, 0xFF8D8D8D, spin);
        CarRenderer.modelWheel(-22, -24, 14, 14, 5, 0xFFFFC107, spin);
        CarRenderer.modelWheel(-22, 24, 14, 14, 5, 0xFFFFC107, spin);
        CarRenderer.modelBox(0xFFF9A825, true, -6, 0, 14, 24, 21, 14);
        CarRenderer.modelBox(0xFFF9A825, true, 12, 0, 26, 9, 24, 4);
        CarRenderer.modelBox(0xFF263238, false, -14, 0, 28, 10, 16, 18);
        CarRenderer.modelBox(0xFFF9A825, true, -14, 0, 46, 13, 19, 3);
        CarRenderer.modelLight(0xFFFF9800, -14, 0, 49, 2.2f);
        CarRenderer.modelTube(0xFF212121, 2.5f, -24, -12, 28, -24, -12, 42);
        CarRenderer.endModel(g);
    }

    private static void golfBall(Gfx g, Critter c) {
        float r = c.r;
        G3.sphere(g, c.x, c.y, r, r, 0xFFF7F7F7);
        float cy = G3.vy(c.y, r);
        g.setColor(0x26000000);
        float rot = c.val;
        for (int i = 0; i < 7; i++) {
            float a = i * 0.9f + rot;
            float px = M.cos(a) * r * 0.6f, py = M.sin(a * 1.3f) * r * 0.5f;
            g.fillCircle(c.x + px, cy + py, r * 0.1f);
        }
        g.setColor(0xFFE53935);
        g.setStrokeWidth(1.6f);
        float w = M.cos(rot) * r * 0.75f;
        g.line(c.x + w, cy - r * 0.6f, c.x + w * 0.6f, cy + r * 0.6f);
    }

    private static void rotor(Gfx g, Critter c) {
        float hz = HUB_Z;
        float ax = c.ax, ay = c.ay;
        // hub slightly in front of the building face (towards the camera)
        float hx = c.hx, hy = c.hy;
        for (int k = 0; k < 4; k++) {
            float ang = c.phase + k * M.PI / 2;
            float s = M.sin(ang), co = M.cos(ang);
            float tx = hx + ax * s * BLADE, ty = hy + ay * s * BLADE, tz = hz - co * BLADE;
            float nx = -co, nz = -s; // perpendicular in the rotor plane (lateral, up)
            float w0 = 3f, w1 = 13f;
            float bx0 = hx + ax * s * 16, by0 = hy + ay * s * 16, bz0 = hz - co * 16;
            // lattice sail
            P[0] = bx0 + ax * nx * w0;
            P[1] = G3.vy(by0 + ay * nx * w0, bz0 + nz * w0);
            P[2] = tx + ax * nx * w1;
            P[3] = G3.vy(ty + ay * nx * w1, tz + nz * w1);
            P[4] = tx;
            P[5] = G3.vy(ty, tz);
            P[6] = bx0;
            P[7] = G3.vy(by0, bz0);
            g.setColor(0xFFF5F0E6);
            g.fillPoly(P, 4);
            g.setColor(0x66A1887F);
            g.setStrokeWidth(0.9f);
            for (float f = 0.25f; f < 1f; f += 0.25f) {
                float px = M.lerp(bx0, tx, f), py = M.lerp(by0, ty, f), pz = M.lerp(bz0, tz, f);
                float w = M.lerp(w0, w1, f);
                g.line(px, G3.vy(py, pz), px + ax * nx * w, G3.vy(py + ay * nx * w, pz + nz * w));
            }
            g.setColor(0xFF6D4C33);
            g.setStrokeWidth(2.6f);
            g.line(hx, G3.vy(hy, hz), tx, G3.vy(ty, tz));
        }
        G3.sphere(g, hx, hy, hz, 6, 0xFF5D4037);
    }

    private static void ghost(Gfx g, Critter c, float time) {
        float a = c.alpha;
        if (a <= 0.02f) return;
        float x = c.x, y = c.y, z = c.z;
        float cy = G3.vy(y, z);
        float sway = M.sin(time * 3 + c.phase) * 3;
        // glow
        g.radialGradient(x, cy, 46, M.alpha(0xFFB2FFF0, 0.25f * a), 0x00B2FFF0);
        g.fillCircle(x, cy, 46);
        // sheet body with a wavy hem
        int n = 0;
        P[n++] = x - 17;
        P[n++] = cy + 2;
        P[n++] = x - 15;
        P[n++] = cy - 20;
        P[n++] = x - 8;
        P[n++] = cy - 33;
        P[n++] = x + 8;
        P[n++] = cy - 33;
        P[n++] = x + 15;
        P[n++] = cy - 20;
        P[n++] = x + 17;
        P[n++] = cy + 2;
        for (int i = 0; i < 4; i++) {
            float fx = x + 17 - (i + 0.5f) * 8.5f;
            P[n++] = fx + sway * 0.3f;
            P[n++] = cy + 2 + ((i % 2 == 0) ? 9 : 2) + M.sin(time * 8 + i) * 2;
        }
        g.linearGradient(x - 17, 0, M.alpha(0xFFFFFFFF, 0.9f * a), x + 17, 0, M.alpha(0xFFB0C4C8, 0.85f * a));
        g.fillPoly(P, n / 2);
        g.setColor(M.alpha(0xFFFFFFFF, 0.9f * a));
        g.fillCircle(x, cy - 22, 12);
        g.setColor(M.alpha(0xFF101418, a));
        g.fillOval(x - 4.5f, cy - 23, 2.6f, 4f);
        g.fillOval(x + 4.5f, cy - 23, 2.6f, 4f);
        g.fillOval(x, cy - 13.5f, 3.5f, 4.5f);
    }

    private static void hand(Gfx g, Critter c) {
        float v = c.val;
        if (v <= 0.02f) return;
        float x = c.hx, y = c.hy;
        float h = 30 * v;
        g.save();
        float clipY = G3.vy(y + 4, 2);
        g.clipRect(x - 30, clipY - 80, x + 30, clipY);
        int skin = 0xFF7E9474;
        float base = -8;
        // forearm with torn sleeve
        g.setColor(Proj.lit(skin, 0.75f));
        g.setStrokeWidth(7f);
        g.line(x, G3.vy(y, base), x + 2, G3.vy(y, base + h));
        g.setColor(0xFF4A3B2E);
        g.setStrokeWidth(9f);
        g.line(x, G3.vy(y, base), x + 1, G3.vy(y, base + h * 0.45f));
        // palm and grasping fingers
        float pz = base + h + 3;
        G3.ellipsoid(g, x + 2, y, pz, 6, 4, 5, skin);
        g.setColor(skin);
        g.setStrokeWidth(2.2f);
        float grab = M.sin(c.t * 9) * 2;
        for (int i = 0; i < 4; i++) {
            float fx = x - 3 + i * 3;
            g.line(fx + 2, G3.vy(y, pz + 3), fx + 1 + grab * 0.3f, G3.vy(y, pz + 11 - Math.abs(i - 1.5f)));
        }
        g.line(x + 7, G3.vy(y, pz), x + 11, G3.vy(y, pz + 6));
        g.restore();
    }

    private static void pit(Gfx g, Critter c, float time) {
        float x = c.x, y = c.y, r = c.r;
        float open = c.state == 2 || c.state == 3 ? c.val : 0;
        float shake = c.state == 1 ? c.val * 30 : 0;
        // the hole
        float cy = y * Proj.K;
        g.radialGradient(x, cy, r, 0xFF050505, 0xFF241B14);
        g.fillOval(x, cy, r * 0.95f, r * 0.62f * Proj.K / 0.8f);
        if (open > 0.3f) {
            float glow = 0.5f + 0.5f * M.sin(time * 6);
            g.setColor(M.alpha(0xFF76FF03, 0.25f * open * glow));
            g.fillOval(x, cy, r * 0.6f, r * 0.3f);
            g.setColor(M.alpha(0xFFFF1744, open));
            g.fillCircle(x - 5, cy - 1, 1.6f);
            g.fillCircle(x + 5, cy - 1, 1.6f);
        }
        // stone lid sliding sideways
        float off = open * r * 1.7f;
        float lx = x + off + shake, ly = y;
        float lw = r * 1.05f, lh = r * 0.7f;
        G3.box(g, lx, ly, 0, lw, lh, 5, 0xFF77746E);
        g.setColor(0x55303030);
        g.setStrokeWidth(1.3f);
        float ty = G3.vy(ly, 5);
        g.line(lx - lw * 0.6f, ty, lx + lw * 0.6f, ty);
        g.line(lx, ty - lh * 0.6f * Proj.K, lx, ty + lh * 0.6f * Proj.K);
        g.setColor(0x334E6B2E);
        g.fillOval(lx - lw * 0.5f, ty + lh * 0.3f, lw * 0.3f, 2.5f);
    }
}
