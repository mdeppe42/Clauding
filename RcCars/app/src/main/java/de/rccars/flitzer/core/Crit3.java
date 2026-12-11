package de.rccars.flitzer.core;

import de.rccars.flitzer.core.gl.GlGfx;
import de.rccars.flitzer.core.gl.GlMesh;
import de.rccars.flitzer.core.gl.GlProgram;
import de.rccars.flitzer.core.gl.Mat4;

/**
 * Animals and moving hazards as 3D models. Every critter is made of rigid parts (built once, in their
 * own local frame) that are posed each frame by model matrices: heads turn, legs and wings swing,
 * pendulums tilt, drums and rotors turn.
 */
final class Crit3 {
    private static final int FROG_SIT = 0, FROG_JUMP = 1, CHICK_BODY = 2, CHICK_HEAD = 3, CHICK_LEG = 4, CHICK_WING_L = 5,
            CHICK_WING_R = 6, MOLE = 7, MOUND_MOLE = 8, MOUND_HAND = 9, DOG_BODY = 10, DOG_LEG = 11, DOG_TAIL = 12, ROPE = 13,
            CABLE = 14, CHAIN = 15, PEG = 16, SWING_TIRE = 17, WRECK_BALL = 18, SCYTHE = 19, ROLLER_BODY = 20, ROLLER_DRUM = 21,
            ROLLER_WHEEL = 22, GOLFBALL = 23, ROTOR = 24, GHOST_BODY = 25, GHOST_FACE = 26, HAND_ARM = 27, HAND_FINGER = 28,
            PIT_HOLE = 29, PIT_EYES = 30, PIT_LID = 31, CAT_BODY = 32, CAT_HEAD = 33, CAT_MOUTH = 34, CAT_LEG = 35, CAT_PAW = 36,
            CAT_CLAWS = 37, CAT_TAIL = 38, CAT_TIP = 39, CAT_JOINT = 40, CAT_TIPJ = 41, BIRD_BODY = 42, BIRD_WING_L = 43,
            BIRD_WING_R = 44, BAT_BODY = 45, BAT_WING_L = 46, BAT_WING_R = 47, DUCK_M = 48, DUCK_F = 49, CHIP_BODY = 50,
            CHIP_RIM = 51, MISSILE = 51 + Items.KINDS, BOMB = MISSILE + 1, BOMB_ON = BOMB + 1, BOMB_OFF = BOMB + 2, NP = BOMB + 3;

    /** Draw passes: shadow depth, solid models, see-through ghosts. */
    static final int SHADOW = 0, SOLID = 1, GHOSTS = 2;

    private final GlMesh[] parts = new GlMesh[NP];
    private final boolean[] built = new boolean[NP];
    private final Mesh3 mb = new Mesh3();
    private final float[] m = new float[16], base = new float[16];
    private GlGfx g;
    private GlProgram p;

    /** Whether the critter is drawn as a model (all kinds are). */
    static boolean has(Critter c) {
        return c.type >= Critter.FROG && c.type <= Critter.GOLFBALL;
    }

    // ------------------------------------------------------------------ drawing

    void draw(GlGfx gg, GlProgram prog, Critter c, float time, int pass) {
        g = gg;
        p = prog;
        if (pass == GHOSTS) {
            if (c.type == Critter.GHOST) ghost(c, time);
            return;
        }
        boolean shadow = pass == SHADOW;
        switch (c.type) {
            case Critter.FROG:
                frog(c);
                break;
            case Critter.CHICKEN:
                chicken(c, time);
                break;
            case Critter.MOLE:
                mole(c);
                break;
            case Critter.HAND:
                hand(c);
                break;
            case Critter.DOG:
                dog(c, time);
                break;
            case Critter.SWING:
            case Critter.WRECKER:
            case Critter.SCYTHE:
                pendulum(c);
                break;
            case Critter.ROLLER:
                roller(c);
                break;
            case Critter.GOLFBALL:
                begin(c.x, c.y, c.r, c.trackAng);
                Mat4.rotate(m, -c.val, 1, 0, 0);
                part(GOLFBALL);
                break;
            case Critter.WINDMILL:
                begin(c.hx, c.hy, CritterPainter.HUB_Z, c.trackAng);
                Mat4.rotate(m, c.phase, 1, 0, 0);
                part(ROTOR);
                break;
            case Critter.PIT:
                pit(c, time, shadow);
                break;
            case Critter.CAT:
                cat(c, time);
                break;
            case Critter.BIRD:
                bird(c, time);
                break;
            case Critter.BAT:
                bat(c, time);
                break;
            case Critter.DUCK: {
                float bob = M.sin(time * 2.5f + c.phase) * 0.8f;
                begin(c.x, c.y, bob, c.a);
                Mat4.rotate(m, 0.05f * M.sin(time * 1.7f + c.phase), 1, 0, 0);
                part(((int) (c.phase * 10)) % 2 == 0 ? DUCK_M : DUCK_F);
                break;
            }
            default:
                break;
        }
    }

    private void part(int id) {
        GlMesh mesh = mesh(id);
        if (mesh != null) Scene3.draw(g, p, mesh, m);
    }

    private void begin(float x, float y, float z, float a) {
        Mat4.identity(m);
        Mat4.translate(m, x, y, z);
        Mat4.rotate(m, a, 0, 0, 1);
    }

    private void save() {
        System.arraycopy(m, 0, base, 0, 16);
    }

    private void restore() {
        System.arraycopy(base, 0, m, 0, 16);
    }

    /** m maps the unit rod (x from 0 to 1, radius 1) onto the segment a to b with radius r. */
    private void rod(float ax, float ay, float az, float bx, float by, float bz, float r) {
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (l < 1e-3f) {
            dx = 1e-3f;
            l = 1e-3f;
        }
        float wx = dx / l, wy = dy / l, wz = dz / l;
        float px, py, pz;
        if (Math.abs(wz) < 0.9f) {
            px = -wy;
            py = wx;
            pz = 0;
        } else {
            px = 1;
            py = 0;
            pz = 0;
        }
        float pl = (float) Math.sqrt(px * px + py * py + pz * pz);
        px /= pl;
        py /= pl;
        pz /= pl;
        float qx = wy * pz - wz * py, qy = wz * px - wx * pz, qz = wx * py - wy * px;
        m[0] = dx;
        m[1] = dy;
        m[2] = dz;
        m[3] = 0;
        m[4] = px * r;
        m[5] = py * r;
        m[6] = pz * r;
        m[7] = 0;
        m[8] = qx * r;
        m[9] = qy * r;
        m[10] = qz * r;
        m[11] = 0;
        m[12] = ax;
        m[13] = ay;
        m[14] = az;
        m[15] = 1;
    }

    // ------------------------------------------------------------------ animals

    private void frog(Critter c) {
        boolean air = c.z > 1.5f || c.state == 2;
        begin(c.x, c.y, c.z, c.a);
        if (c.state == 2) Mat4.rotate(m, c.t * 13f, 1, 0, 0);
        else if (air) Mat4.rotate(m, -0.35f, 0, 1, 0);
        part(air ? FROG_JUMP : FROG_SIT);
    }

    private void chicken(Critter c, float time) {
        boolean run = c.state == 2 || c.state == 3;
        float ph = time * (run ? 26 : 9);
        begin(c.x, c.y, c.z, c.a);
        save();
        part(CHICK_BODY);
        for (int s = -1; s <= 1; s += 2) {
            restore();
            Mat4.translate(m, 0, s * 3f, 8f);
            if (run) Mat4.rotate(m, 0.55f * M.sin(ph + (s > 0 ? M.PI : 0)), 0, 1, 0);
            part(CHICK_LEG);
            restore();
            Mat4.translate(m, 0, s * 5.5f, 13f);
            float flap = run ? 0.25f + 0.65f * (0.5f + 0.5f * M.sin(time * 30)) : 0.05f;
            Mat4.rotate(m, s * flap, 1, 0, 0);
            part(s > 0 ? CHICK_WING_L : CHICK_WING_R);
        }
        restore();
        float peck = c.state == 0 ? Math.max(0, M.sin(time * 5 + c.phase)) : 0;
        Mat4.translate(m, 6, 0, 15);
        Mat4.rotate(m, peck * 0.95f, 0, 1, 0);
        part(CHICK_HEAD);
    }

    private void mole(Critter c) {
        begin(c.hx, c.hy, 0, M.PI * 0.5f);
        part(MOUND_MOLE);
        if (c.val <= 0.02f) return;
        Mat4.translate(m, 0, 0, -10 + 18 * c.val);
        part(MOLE);
    }

    private void hand(Critter c) {
        begin(c.hx, c.hy, 0, M.PI * 0.5f);
        part(MOUND_HAND);
        if (c.val <= 0.02f) return;
        Mat4.translate(m, 0, 0, -30 * (1 - c.val));
        Mat4.rotate(m, 0.08f * M.sin(c.t * 3f), 1, 0, 0);
        save();
        part(HAND_ARM);
        float grab = 0.45f + 0.45f * M.sin(c.t * 9);
        for (int i = 0; i < 4; i++) {
            restore();
            Mat4.translate(m, 2.2f, -4.2f + i * 2.8f, 27.5f);
            Mat4.rotate(m, grab * (0.8f + 0.1f * i), 0, 1, 0);
            float k = 1f - Math.abs(i - 1.5f) * 0.1f;
            Mat4.scale(m, k, k, k);
            part(HAND_FINGER);
        }
    }

    private void dog(Critter c, float time) {
        boolean run = c.state == 1;
        float ca = M.cos(c.a), sa = M.sin(c.a);
        // chain from the peg to the collar, sagging between
        float ax = c.hx, ay = c.hy, az = 1.5f;
        float bx = c.x + ca * 11, by = c.y + sa * 11, bz = c.z + 20;
        float dist = M.len(bx - ax, by - ay);
        float sag = Math.max(2f, 22f - dist * 0.12f);
        float px = ax, py = ay, pz = az;
        for (int k = 1; k <= 6; k++) {
            float f = k / 6f;
            float nx = M.lerp(ax, bx, f), ny = M.lerp(ay, by, f), nz = Math.max(0.6f, M.lerp(az, bz, f) - sag * 4 * f * (1 - f));
            rod(px, py, pz, nx, ny, nz, 0.75f);
            part(CHAIN);
            px = nx;
            py = ny;
            pz = nz;
        }
        Mat4.identity(m);
        Mat4.translate(m, c.hx, c.hy, 0);
        part(PEG);
        begin(c.x, c.y, c.z, c.a);
        save();
        part(DOG_BODY);
        float ph = time * (run ? 20 : 6);
        for (int i = 0; i < 4; i++) {
            boolean front = i < 2;
            int s = i % 2 == 0 ? 1 : -1;
            restore();
            Mat4.translate(m, front ? 8 : -8, s * 4.8f, 11);
            if (run) Mat4.rotate(m, 0.5f * M.sin(ph + (front ? 0 : M.PI) + (s > 0 ? 0 : M.PI)), 0, 1, 0);
            part(DOG_LEG);
        }
        restore();
        Mat4.translate(m, -12, 0, 18);
        Mat4.rotate(m, M.sin(time * (run ? 18 : 8)) * 0.6f, 0, 0, 1);
        part(DOG_TAIL);
    }

    private void cat(Critter c, float time) {
        float x = c.hx, y = c.hy, a = c.a;
        float ca = M.cos(a), sa = M.sin(a), sx = -sa, sy = ca;
        begin(x, y, 0, a);
        save();
        part(CAT_BODY);
        Mat4.translate(m, 16, 0, 104);
        Mat4.rotate(m, c.catLook, 0, 0, 1);
        if (c.state == 1) Mat4.rotate(m, 0.12f * c.val, 0, 1, 0);
        part(CAT_HEAD);
        if (c.state == 1) part(CAT_MOUTH);
        for (int s = -1; s <= 1; s += 2) {
            float shx = x + ca * 18 + sx * s * 11, shy = y + sa * 18 + sy * s * 11;
            float fx, fy, fz;
            boolean strike = c.state == 1 && s == c.pawSide;
            if (strike) {
                fx = c.pawX;
                fy = c.pawY;
                fz = c.pawZ;
            } else {
                fx = x + ca * 32 + sx * s * 11;
                fy = y + sa * 32 + sy * s * 11;
                fz = 0;
            }
            rod(shx, shy, 62, fx, fy, fz + 6, 8f);
            part(CAT_LEG);
            begin(fx, fy, fz + 5, a);
            part(CAT_PAW);
            if (strike && c.val > 0.4f) part(CAT_CLAWS);
        }
        // the tail lying behind and curling up, swishing
        float sw = M.sin(time * (c.state == 1 ? 9f : 2.4f) + c.phase) * (c.state == 0 ? 0.6f : 1.1f);
        float px = x - ca * 38, py = y - sa * 38, pz = 8;
        for (int k = 1; k <= 8; k++) {
            float f = k / 8f;
            float ang = sw * f * 1.6f;
            float nx = x - ca * (38 + 30 * f) + sx * M.sin(ang) * 34 * f;
            float ny = y - sa * (38 + 30 * f) + sy * M.sin(ang) * 34 * f;
            float nz = 8 + 34 * f * f;
            float r = 5.2f - 0.9f * f;
            rod(px, py, pz, nx, ny, nz, r);
            part(k > 6 ? CAT_TIP : CAT_TAIL);
            Mat4.identity(m);
            Mat4.translate(m, nx, ny, nz);
            Mat4.scale(m, r, r, r);
            part(k > 5 ? CAT_TIPJ : CAT_JOINT);
            px = nx;
            py = ny;
            pz = nz;
        }
    }

    private void bird(Critter c, float time) {
        if (c.state == 2 || c.alpha < 0.45f) return;
        begin(c.x, c.y, c.z, c.a);
        if (c.state == 0) Mat4.rotate(m, 0.45f * Math.max(0, M.sin(time * 5 + c.phase * 3)), 0, 1, 0);
        save();
        part(BIRD_BODY);
        if (c.state != 1) return;
        float flap = 0.9f * M.sin(time * 34);
        for (int s = -1; s <= 1; s += 2) {
            restore();
            Mat4.translate(m, 0, s * 1.5f, 5f);
            Mat4.rotate(m, s * flap, 1, 0, 0);
            part(s > 0 ? BIRD_WING_L : BIRD_WING_R);
        }
    }

    private void bat(Critter c, float time) {
        begin(c.x, c.y, c.z, c.a);
        save();
        part(BAT_BODY);
        float flap = 0.75f * M.sin(time * 22 + c.phase);
        for (int s = -1; s <= 1; s += 2) {
            restore();
            Mat4.translate(m, 0, s * 1.5f, 0.5f);
            Mat4.rotate(m, s * flap, 1, 0, 0);
            part(s > 0 ? BAT_WING_L : BAT_WING_R);
        }
    }

    private void ghost(Critter c, float time) {
        float a = c.alpha;
        if (a <= 0.02f) return;
        g.gl.uniform1f(p.loc("uAlpha"), a);
        float z = c.z + 4;
        begin(c.x, c.y, z, time * 0.8f + c.phase);
        part(GHOST_BODY);
        // the face looks mostly towards the camera, turning with the drift
        float face = (float) Math.atan2(M.sin(c.a) + 1.4f, M.cos(c.a));
        begin(c.x, c.y, z, face);
        Mat4.rotate(m, 0.12f * M.sin(time * 3 + c.phase), 1, 0, 0);
        part(GHOST_FACE);
        g.gl.uniform1f(p.loc("uAlpha"), 1f);
    }

    // ------------------------------------------------------------------ hazards

    private void pendulum(Critter c) {
        float r = c.r;
        float oz;
        float attach;
        int bob, rope;
        float ropeR;
        switch (c.type) {
            case Critter.SWING:
                oz = c.z + r;
                attach = r - 1f;
                bob = SWING_TIRE;
                rope = ROPE;
                ropeR = 1.2f;
                break;
            case Critter.WRECKER:
                oz = c.z + r;
                attach = r + 5f;
                bob = WRECK_BALL;
                rope = CABLE;
                ropeR = 1.4f;
                break;
            default:
                oz = c.z + 28;
                attach = 0;
                bob = SCYTHE;
                rope = CABLE;
                ropeR = 0.9f;
                break;
        }
        float pxv = c.hx, pyv = c.hy, pzv = CritterPainter.BEAM_Z - 4;
        float ux = pxv - c.x, uy = pyv - c.y, uz = pzv - oz;
        float ul = Math.max(1e-3f, (float) Math.sqrt(ux * ux + uy * uy + uz * uz));
        ux /= ul;
        uy /= ul;
        uz /= ul;
        rod(c.x + ux * attach, c.y + uy * attach, oz + uz * attach, pxv, pyv, pzv, ropeR);
        part(rope);
        float side = ux * c.ax + uy * c.ay;
        begin(c.x, c.y, oz, c.trackAng);
        Mat4.rotate(m, (float) Math.atan2(-side, uz), 1, 0, 0);
        part(bob);
    }

    private void roller(Critter c) {
        float heading = (float) Math.atan2(c.ay, c.ax);
        begin(c.x, c.y, 0, heading);
        save();
        part(ROLLER_BODY);
        Mat4.translate(m, 24, 0, 17);
        Mat4.rotate(m, c.val * c.r / 17f, 0, 1, 0);
        part(ROLLER_DRUM);
        for (int s = -1; s <= 1; s += 2) {
            restore();
            Mat4.translate(m, -22, s * 24, 14);
            Mat4.rotate(m, c.val * c.r / 14f, 0, 1, 0);
            part(ROLLER_WHEEL);
        }
    }

    private void pit(Critter c, float time, boolean shadow) {
        float r = c.r;
        float open = c.state == 2 || c.state == 3 ? c.val : 0;
        float shake = c.state == 1 ? c.val * 30 : 0;
        if (!shadow) {
            Mat4.identity(m);
            Mat4.translate(m, c.x, c.y, 0);
            Mat4.scale(m, r, r, 1);
            part(PIT_HOLE);
            if (open > 0.3f && M.sin(time * 6) > -0.6f) part(PIT_EYES);
        }
        Mat4.identity(m);
        Mat4.translate(m, c.x + open * r * 1.7f + shake, c.y, 0);
        Mat4.rotate(m, open * 0.25f, 0, 0, 1);
        Mat4.scale(m, r, r, 1);
        part(PIT_LID);
    }

    // ------------------------------------------------------------------ power-ups and projectiles

    /** Radius of a power-up chip and where its lamp sits on a bomb (from the bomb's center). */
    static final float CHIP_R = 14.5f, LAMP_X = -3f, LAMP_Y = 8.1f, LAMP_Z = 2.3f;

    /** Height of a floating power-up chip. */
    static float chipZ(int i, float time) {
        return 15 + M.sin(time * 2.4f + i * 1.3f) * 3f;
    }

    /** The chip's turn about the vertical (its face rocks a little towards the camera). */
    static float chipTurn(int i, float time) {
        float ph = time * 1.9f + i * 0.7f;
        float sway = 0.82f + 0.18f * M.cos(ph);
        return (float) Math.acos(M.clamp(sway, -1f, 1f)) * (M.sin(ph) >= 0 ? 1 : -1);
    }

    void chip(GlGfx gg, GlProgram prog, float x, float y, int kind, int i, float time, float pop) {
        float s = ItemPainter.easeOut(pop);
        if (s <= 0.02f) return;
        g = gg;
        p = prog;
        begin(x, y, chipZ(i, time), chipTurn(i, time));
        Mat4.scale(m, s, s, s);
        part(CHIP_BODY);
        part(CHIP_RIM + M.clamp(kind, 0, Items.KINDS - 1));
    }

    void missile(GlGfx gg, GlProgram prog, float x, float y, float z, float a, float time) {
        g = gg;
        p = prog;
        begin(x, y, z, a);
        Mat4.rotate(m, time * 9f, 1, 0, 0);
        part(MISSILE);
    }

    void bomb(GlGfx gg, GlProgram prog, float x, float y, float z, float life, float time) {
        g = gg;
        p = prog;
        Mat4.identity(m);
        Mat4.translate(m, x, y, z + 9);
        part(BOMB);
        part(ItemPainter.bombLampOn(life, time) ? BOMB_ON : BOMB_OFF);
    }

    // ------------------------------------------------------------------ building

    /** Frees the GPU buffers of the models built so far (they are uploaded again when drawn). */
    void release(GlGfx gg) {
        for (int i = 0; i < NP; i++) if (parts[i] != null) parts[i].release(gg.gl, gg.generation);
    }

    private GlMesh mesh(int id) {
        if (!built[id]) {
            built[id] = true;
            mb.clear();
            build(id);
            parts[id] = mb.build();
        }
        return parts[id];
    }

    private void build(int id) {
        if (id >= CHIP_RIM && id < CHIP_RIM + Items.KINDS) {
            // a glowing torus around the chip's edge, in the item's colour
            mb.push();
            mb.rotX(-M.PI * 0.5f);
            mb.paint(Items.color(id - CHIP_RIM), Mesh3.GLOW, 0.5f);
            int n = 8;
            float[] prof = new float[(n + 1) * 2];
            for (int k = 0; k <= n; k++) {
                float a = -M.PI * 0.5f - k * M.TAU / n;
                prof[k * 2] = CHIP_R - 1.6f + M.cos(a) * 2.1f;
                prof[k * 2 + 1] = M.sin(a) * 2.5f;
            }
            mb.lathe(0, 0, 0, prof, n + 1, 28, true);
            mb.pop();
            return;
        }
        switch (id) {
            case FROG_SIT:
            case FROG_JUMP:
                buildFrog(id == FROG_JUMP);
                break;
            case CHICK_BODY: {
                int body = 0xFFF5F0E6;
                mb.paint(body, Mesh3.MATTE, 0.15f);
                mb.ellipsoid(0, 0, 12, 9, 6.5f, 6.5f, 12, 7, -1);
                mb.tube(4, 0, 14, 7, 0, 19, 3.6f, 3f, 8, false);
                mb.push();
                mb.translate(-7, 0, 15);
                mb.rotY(-0.5f);
                mb.ellipsoid(0, 0, 0, 3.5f, 2.4f, 5.5f, 8, 5, -1);
                mb.pop();
                break;
            }
            case CHICK_HEAD:
                mb.paint(0xFFF5F0E6, Mesh3.MATTE, 0.15f);
                mb.ellipsoid(1, 0, 6, 4.2f, 4f, 4.2f, 10, 6, -1);
                mb.paint(0xFFD32F2F, Mesh3.GLOSSY, 0.3f);
                mb.ellipsoid(0.5f, 0, 10.4f, 3f, 0.9f, 2f, 8, 4, -1);
                mb.ellipsoid(4f, 0, 2.8f, 1.2f, 0.8f, 1.6f, 6, 3, -1);
                mb.paint(0xFFFFA000, Mesh3.GLOSSY, 0.4f);
                mb.tube(4.5f, 0, 6, 8, 0, 5.4f, 1.3f, 0.15f, 6, true);
                mb.paint(0xFF111111, Mesh3.LAMP, 0);
                for (int s = -1; s <= 1; s += 2) mb.ellipsoid(3f, s * 2.9f, 7.3f, 0.75f, 0.75f, 0.75f, 6, 3, -1);
                break;
            case CHICK_LEG:
                mb.paint(0xFFFFB300, Mesh3.MATTE, 0.2f);
                mb.tube(0, 0, 0, 0, 0, -8, 0.8f, 0.7f, 5, false);
                mb.tube(0, 0, -8, 3, 0.9f, -8, 0.5f, 0.35f, 4, true);
                mb.tube(0, 0, -8, 3, -0.9f, -8, 0.5f, 0.35f, 4, true);
                mb.tube(0, 0, -8, -1.5f, 0, -8, 0.5f, 0.35f, 4, true);
                break;
            case CHICK_WING_L:
            case CHICK_WING_R: {
                int s = id == CHICK_WING_L ? 1 : -1;
                mb.paint(0xFFE6DFD2, Mesh3.MATTE, 0.15f);
                mb.ellipsoid(-2, s * 1.6f, -1, 6, 1.4f, 3.6f, 10, 5, -1);
                break;
            }
            case MOLE:
                buildMole();
                break;
            case MOUND_MOLE:
                buildMound(0xFF5D4632, new float[] {19, 0, 16, 3.8f, 12, 7, 9, 6, 7.5f, 0}, 7.6f, true);
                break;
            case MOUND_HAND:
                buildMound(0xFF3E3226, new float[] {18, 0, 15, 3f, 11, 5, 8, 4, 6.5f, 0}, 6.6f, false);
                break;
            case DOG_BODY:
                buildDog();
                break;
            case DOG_LEG:
                mb.paint(0xFF7A4D24, Mesh3.MATTE, 0.12f);
                mb.tube(0, 0, 0, 0, 0, -10, 2.4f, 2f, 6, false);
                mb.paint(0xFF4E3018, Mesh3.MATTE, 0.1f);
                mb.ellipsoid(1, 0, -10.2f, 2.8f, 2.2f, 1.4f, 8, 4, -1);
                break;
            case DOG_TAIL:
                mb.paint(0xFF8D5A2B, Mesh3.MATTE, 0.12f);
                mb.tube(0, 0, 0, -6, 0, 6, 1.8f, 1.4f, 6, false);
                mb.tube(-6, 0, 6, -8, 0, 11, 1.4f, 0.7f, 6, true);
                mb.ellipsoid(-6, 0, 6, 1.4f, 1.4f, 1.4f, 6, 3, -1);
                break;
            case ROPE:
                mb.paint(0xFFC8B48A, Mesh3.MATTE, 0.1f);
                mb.tube(0, 0, 0, 1, 0, 0, 1, 1, 6, false);
                break;
            case CABLE:
                mb.paint(0xFF424242, Mesh3.METAL, 0.5f);
                mb.tube(0, 0, 0, 1, 0, 0, 1, 1, 6, false);
                break;
            case CHAIN:
                mb.paint(0xFFA0A0A0, Mesh3.METAL, 0.7f);
                mb.tube(0, 0, 0, 1, 0, 0, 1, 1, 5, false);
                break;
            case PEG:
                mb.paint(0xFF616161, Mesh3.METAL, 0.5f);
                mb.cylinder(0, 0, 0, 2.6f, 1.6f, 10);
                mb.tube(-1.5f, 0, 1.6f, 1.5f, 0, 1.6f, 0.7f, 0.7f, 5, true);
                break;
            case SWING_TIRE: {
                float k = 19f / 7.2f;
                float[] prof = {3.4f, 0.8f, 4.6f, 0, 6.4f, 0, 7.2f, 0.9f, 7.2f, 4.1f, 6.4f, 5f, 4.6f, 5f, 3.4f, 4.2f, 3.4f, 0.8f};
                for (int i = 0; i < prof.length; i++) prof[i] *= k;
                mb.push();
                mb.rotY(M.PI * 0.5f);
                mb.paint(0xFF1E1E1E, Mesh3.MATTE, 0.25f);
                mb.lathe(0, 0, -2.5f * k, prof, 9, 18, true);
                mb.pop();
                break;
            }
            case WRECK_BALL: {
                float r = 28;
                mb.paint(0xFF3A3A3A, Mesh3.METAL, 0.65f);
                mb.ellipsoid(0, 0, 0, r, r, r, 18, 12, -1);
                mb.paint(0xFF2A2A2A, Mesh3.METAL, 0.4f);
                mb.lathe(0, 0, -0.7f, new float[] {r + 0.4f, 0, r + 0.4f, 1.4f}, 2, 18, false);
                mb.paint(0xFF616161, Mesh3.METAL, 0.5f);
                mb.boxC(0, 0, r - 2, 4, 2.5f, 7);
                mb.tube(0, -4, r + 4, 0, 4, r + 4, 1.6f, 1.6f, 6, true);
                break;
            }
            case SCYTHE:
                buildScythe();
                break;
            case ROLLER_BODY:
                buildRoller();
                break;
            case ROLLER_DRUM:
                drum(17, 24, 20, 0xFF9A9A9A, 0xFF6E6E6E, true);
                break;
            case ROLLER_WHEEL:
                drum(14, 5, 16, 0xFF242424, 0xFF242424, false);
                break;
            case GOLFBALL:
                buildGolfBall(13);
                break;
            case ROTOR:
                buildRotor();
                break;
            case GHOST_BODY:
                buildGhost();
                break;
            case GHOST_FACE:
                mb.paint(0xFFF2F7F7, Mesh3.GLOW, 0.2f);
                for (int s = -1; s <= 1; s += 2) {
                    mb.push();
                    mb.translate(1, s * 13.5f, -1);
                    mb.rotX(s * 0.6f);
                    mb.ellipsoid(0, 0, 0, 3.5f, 5f, 3f, 8, 4, -1);
                    mb.pop();
                }
                mb.paint(0xFF101418, Mesh3.LAMP, 0);
                for (int s = -1; s <= 1; s += 2) mb.ellipsoid(11.2f, s * 4.6f, 11, 1.3f, 2f, 3f, 8, 4, -1);
                mb.ellipsoid(13.1f, 0, 3.5f, 1.4f, 2.6f, 3.4f, 8, 4, -1);
                break;
            case HAND_ARM:
                mb.paint(0xFF7E9474, Mesh3.MATTE, 0.15f);
                mb.tube(0, 0, -34, 1.5f, 0, 20, 3.6f, 3.2f, 8, true);
                mb.ellipsoid(2, 0, 24, 3f, 5.5f, 4.5f, 10, 6, -1);
                mb.tube(2.5f, 4.5f, 22, 4, 8.5f, 27, 1.3f, 1.1f, 6, true);
                mb.paint(0xFF4A3B2E, Mesh3.MATTE, 0.05f);
                mb.jitter(0.15f);
                mb.tube(0, 0, -34, 0.9f, 0, 9, 4.9f, 4.6f, 9, true);
                for (int k = 0; k < 3; k++) {
                    float an = k * 2.1f + 0.4f;
                    mb.tube(0.9f + M.cos(an) * 4.4f, M.sin(an) * 4.4f, 9.5f, 0.9f + M.cos(an) * 4.9f, M.sin(an) * 4.9f, 3, 1.6f, 0.4f, 4, true);
                }
                break;
            case HAND_FINGER:
                mb.paint(0xFF7E9474, Mesh3.MATTE, 0.15f);
                mb.tube(0, 0, 0, 0, 0, 7, 1.15f, 1f, 6, true);
                mb.paint(0xFF5F6F55, Mesh3.MATTE, 0.2f);
                mb.ellipsoid(0.5f, 0, 7, 0.9f, 1f, 1f, 6, 3, -1);
                break;
            case PIT_HOLE:
                mb.paint(0xFF070605, Mesh3.LAMP, 0);
                mb.face(-0.92f, -0.6f, 0.3f, 0.92f, -0.6f, 0.3f, 0.92f, 0.6f, 0.3f, -0.92f, 0.6f, 0.3f);
                mb.paint(0xFF4A3B2E, Mesh3.MATTE, 0.05f);
                mb.jitter(0.15f);
                mb.box(-1.05f, -0.72f, 0, 1.05f, -0.6f, 1.6f, false);
                mb.box(-1.05f, 0.6f, 0, 1.05f, 0.72f, 1.6f, false);
                mb.box(-1.05f, -0.6f, 0, -0.92f, 0.6f, 1.6f, false);
                mb.box(0.92f, -0.6f, 0, 1.05f, 0.6f, 1.6f, false);
                break;
            case PIT_EYES:
                mb.paint(0xFF14280A, Mesh3.LAMP, 0);
                mb.push();
                mb.scale(0.6f, 0.32f, 1);
                mb.disc(0, 0, 0.4f, 1, 14, true);
                mb.pop();
                mb.paint(0xFFFF1744, Mesh3.LAMP, 0);
                for (int s = -1; s <= 1; s += 2) mb.ellipsoid(s * 0.15f, -0.03f, 0.9f, 0.05f, 0.05f, 1.2f, 8, 4, -1);
                break;
            case PIT_LID:
                mb.paint(0xFF77746E, Mesh3.MATTE, 0.1f);
                mb.jitter(0.08f);
                mb.box(-1.05f, -0.7f, 0, 1.05f, 0.7f, 4.2f, false);
                mb.box(-1f, -0.66f, 4.2f, 1f, 0.66f, 5f, false);
                mb.jitter(0);
                mb.paint(0xFF55534D, Mesh3.MATTE, 0.05f);
                mb.box(-0.6f, -0.045f, 5f, 0.6f, 0.045f, 5.3f, false);
                mb.box(0.22f, -0.32f, 5f, 0.32f, 0.32f, 5.3f, false);
                mb.paint(0xFF4E6B2E, Mesh3.MATTE, 0.05f);
                mb.ellipsoid(-0.55f, 0.4f, 5f, 0.25f, 0.12f, 0.5f, 8, 3, 0f);
                break;
            case CAT_BODY:
                buildCatBody();
                break;
            case CAT_HEAD:
                buildCatHead();
                break;
            case CAT_MOUTH:
                mb.paint(0xFF5A1F24, Mesh3.LAMP, 0);
                mb.ellipsoid(19.5f, 0, -10.5f, 2.5f, 4f, 2.6f, 10, 5, -1);
                mb.paint(0xFFFFFFFF, Mesh3.LAMP, 0);
                for (int s = -1; s <= 1; s += 2) mb.tube(21f, s * 2.4f, -8.6f, 21.2f, s * 2.4f, -11f, 0.6f, 0.05f, 4, true);
                break;
            case CAT_LEG:
                mb.paint(0xFFD9893A, Mesh3.MATTE, 0.12f);
                mb.tube(0, 0, 0, 1, 0, 0, 1, 0.85f, 10, false);
                break;
            case CAT_PAW:
                mb.paint(0xFFF5EDE0, Mesh3.MATTE, 0.12f);
                mb.ellipsoid(0, 0, 0, 9, 8, 5, 12, 6, -1);
                mb.paint(0xFFE0D6C8, Mesh3.MATTE, 0.1f);
                for (int k = -1; k <= 1; k++) mb.ellipsoid(7.5f, k * 3.6f, 1.2f, 2.2f, 1.8f, 2f, 6, 3, -1);
                break;
            case CAT_CLAWS:
                mb.paint(0xFFFFFFFF, Mesh3.GLOSSY, 0.6f);
                for (int k = -1; k <= 1; k++) mb.tube(8, k * 3.6f, 0.5f, 13.5f, k * 4.2f, -2.5f, 0.8f, 0.08f, 4, true);
                break;
            case CAT_TAIL:
                mb.paint(0xFFD9893A, Mesh3.MATTE, 0.12f);
                mb.tube(0, 0, 0, 1, 0, 0, 1, 1, 8, false);
                break;
            case CAT_TIP:
                mb.paint(0xFFA45A20, Mesh3.MATTE, 0.12f);
                mb.tube(0, 0, 0, 1, 0, 0, 1, 1, 8, false);
                break;
            case CAT_JOINT:
                mb.paint(0xFFD9893A, Mesh3.MATTE, 0.12f);
                mb.ellipsoid(0, 0, 0, 1, 1, 1, 8, 5, -1);
                break;
            case CAT_TIPJ:
                mb.paint(0xFFA45A20, Mesh3.MATTE, 0.12f);
                mb.ellipsoid(0, 0, 0, 1, 1, 1, 8, 5, -1);
                break;
            case BIRD_BODY: {
                int col = 0xFF4E4036;
                mb.paint(col, Mesh3.MATTE, 0.15f);
                mb.ellipsoid(0, 0, 4, 5, 3, 3, 8, 5, -1);
                mb.ellipsoid(4.5f, 0, 6.5f, 2.4f, 2.3f, 2.4f, 8, 4, -1);
                mb.paint(0xFF3A3029, Mesh3.MATTE, 0.15f);
                for (int s = -1; s <= 1; s += 2) mb.ellipsoid(-1, s * 2.4f, 4.8f, 4f, 1.1f, 2f, 6, 3, -1);
                mb.push();
                mb.translate(-5, 0, 4.6f);
                mb.rotY(-0.25f);
                mb.ellipsoid(0, 0, 0, 3f, 1.8f, 0.7f, 6, 3, -1);
                mb.pop();
                mb.paint(0xFFFFA000, Mesh3.GLOSSY, 0.3f);
                mb.tube(6.4f, 0, 6.3f, 8.8f, 0, 5.9f, 0.8f, 0.1f, 5, true);
                break;
            }
            case BIRD_WING_L:
            case BIRD_WING_R: {
                int s = id == BIRD_WING_L ? 1 : -1;
                mb.paint(0xFF3A3029, Mesh3.MATTE, 0.15f);
                mb.ellipsoid(-1, s * 5.5f, 0, 3.2f, 5.5f, 0.6f, 8, 4, -1);
                break;
            }
            case BAT_BODY:
                mb.paint(0xFF2A2430, Mesh3.MATTE, 0.2f);
                mb.ellipsoid(0, 0, 0, 4.5f, 3f, 3f, 8, 5, -1);
                mb.ellipsoid(3.6f, 0, 0.9f, 2.2f, 2.1f, 2.1f, 8, 4, -1);
                for (int s = -1; s <= 1; s += 2) mb.tube(3.4f, s * 1.1f, 2.4f, 3.2f, s * 1.6f, 4.8f, 0.8f, 0.1f, 4, true);
                mb.paint(0xFFFF5252, Mesh3.LAMP, 0);
                for (int s = -1; s <= 1; s += 2) mb.ellipsoid(5.4f, s * 1.1f, 1.4f, 0.5f, 0.5f, 0.5f, 5, 3, -1);
                break;
            case BAT_WING_L:
            case BAT_WING_R:
                buildBatWing(id == BAT_WING_L ? 1 : -1);
                break;
            case DUCK_M:
            case DUCK_F:
                buildDuck(id == DUCK_M);
                break;
            case CHIP_BODY:
                mb.paint(0xFF2C3C4E, Mesh3.GLOSSY, 0.95f);
                mb.tube(0, -1.5f, 0, 0, 1.5f, 0, CHIP_R - 1.4f, CHIP_R - 1.4f, 24, true);
                break;
            case MISSILE:
                buildMissile();
                break;
            case BOMB:
                mb.paint(0xFF37474F, Mesh3.GLOSSY, 0.55f);
                mb.ellipsoid(0, 0, 0, 9, 9, 9, 14, 9, -1);
                mb.paint(0xFF616161, Mesh3.METAL, 0.5f);
                mb.cylinder(2, -1, 5.8f, 3, 3.5f, 10);
                mb.paint(0xFF8D6E63, Mesh3.MATTE, 0.1f);
                mb.tube(2, -1, 9.3f, 6, -1, 13, 0.7f, 0.7f, 5, false);
                mb.ellipsoid(6, -1, 13, 0.7f, 0.7f, 0.7f, 5, 3, -1);
                mb.tube(6, -1, 13, 10, -1, 14.5f, 0.7f, 0.55f, 5, true);
                break;
            case BOMB_ON:
            case BOMB_OFF:
                mb.paint(id == BOMB_ON ? 0xFFFF1744 : 0xFF5D1010, Mesh3.LAMP, 0);
                mb.ellipsoid(LAMP_X, LAMP_Y, LAMP_Z, 1.7f, 1.7f, 1.7f, 8, 5, -1);
                break;
            default:
                break;
        }
    }

    private void buildMissile() {
        mb.paint(0xFFE53935, Mesh3.GLOSSY, 0.6f);
        mb.ellipsoid(0, 0, 0, 13, 3.6f, 3.6f, 12, 10, -1);
        mb.paint(0xFFECEFF1, Mesh3.GLOSSY, 0.6f);
        mb.ellipsoid(9, 0, 0, 5, 3.05f, 3.05f, 12, 8, -1);
        mb.tube(-3, 0, 0, -1.4f, 0, 0, 3.66f, 3.66f, 12, false);
        mb.paint(0xFF37474F, Mesh3.METAL, 0.5f);
        mb.tube(-11, 0, 0, -14.5f, 0, 0, 2.5f, 2.1f, 10, true);
        mb.paint(0xFF263238, Mesh3.GLOSSY, 0.4f);
        for (int k = 0; k < 4; k++) {
            float a = k * M.PI * 0.5f + M.PI * 0.25f, dy = M.cos(a), dz = M.sin(a), ty = -dz * 0.35f, tz = dy * 0.35f;
            float ax = -5.5f, bx = -13.5f, r0 = 2.6f, r1 = 9f;
            for (int sd = -1; sd <= 1; sd += 2) {
                float oy = ty * sd, oz = tz * sd;
                tri(ax, dy * r0 + oy, dz * r0 + oz, bx, dy * r0 + oy, dz * r0 + oz, bx, dy * r1 + oy, dz * r1 + oz,
                        -9, dy * 5 - oy * 4, dz * 5 - oz * 4);
            }
        }
    }

    /** A triangle wound so that its face points away from the point (ix, iy, iz). */
    private void tri(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float ix, float iy,
                     float iz) {
        float ux = bx - ax, uy = by - ay, uz = bz - az, wx = cx - ax, wy = cy - ay, wz = cz - az;
        float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
        if (nx * (ax - ix) + ny * (ay - iy) + nz * (az - iz) >= 0) mb.face3(ax, ay, az, bx, by, bz, cx, cy, cz);
        else mb.face3(ax, ay, az, cx, cy, cz, bx, by, bz);
    }

    private void buildFrog(boolean jump) {
        int skin = 0xFF5D9C2E, dark = 0xFF4A7F24, belly = 0xFFCDDC39;
        mb.paint(skin, Mesh3.GLOSSY, 0.35f);
        mb.ellipsoid(0, 0, 4.5f, 8.5f, 6.5f, 4.5f, 12, 7, -1);
        mb.paint(belly, Mesh3.MATTE, 0.1f);
        mb.ellipsoid(1.5f, 0, 3.2f, 6.5f, 5f, 2.6f, 10, 5, -1);
        for (int s = -1; s <= 1; s += 2) {
            mb.paint(dark, Mesh3.GLOSSY, 0.3f);
            if (jump) {
                mb.tube(-5, s * 5, 3.5f, -12, s * 5, 2.5f, 2.6f, 1.8f, 6, true);
                mb.tube(-12, s * 5, 2.5f, -18, s * 3.5f, 1.5f, 1.6f, 1.1f, 6, true);
                mb.ellipsoid(-20, s * 3.5f, 1.2f, 3f, 2f, 0.8f, 6, 3, -1);
                mb.tube(4, s * 3.5f, 3, 10, s * 4.5f, 1.2f, 1.1f, 0.9f, 5, true);
            } else {
                mb.ellipsoid(-5.5f, s * 6f, 2.6f, 5.5f, 3.2f, 2.6f, 8, 5, -1);
                mb.ellipsoid(-1.5f, s * 8.5f, 0.6f, 3.5f, 1.8f, 0.7f, 6, 3, -1);
                mb.tube(4, s * 4, 3, 6.5f, s * 6, 0.3f, 1.2f, 1f, 5, true);
            }
            mb.paint(0xFF7CB342, Mesh3.GLOSSY, 0.6f);
            mb.ellipsoid(4.5f, s * 3.4f, 8f, 2.4f, 2.4f, 2.4f, 8, 5, -1);
            mb.paint(0xFF111111, Mesh3.LAMP, 0);
            mb.ellipsoid(6.3f, s * 3.6f, 8.6f, 0.9f, 1.1f, 1.1f, 6, 3, -1);
        }
    }

    private void buildMole() {
        mb.paint(0xFF3E3A36, Mesh3.MATTE, 0.2f);
        mb.jitter(0.06f);
        mb.ellipsoid(0, 0, 6, 8, 7.5f, 11, 12, 7, -1);
        mb.jitter(0);
        mb.paint(0xFFB08A7A, Mesh3.MATTE, 0.15f);
        mb.ellipsoid(6, 0, 8, 4.5f, 3.5f, 3f, 8, 4, -1);
        mb.paint(0xFFF48FB1, Mesh3.GLOSSY, 0.5f);
        mb.ellipsoid(10.2f, 0, 8.5f, 1.6f, 2.2f, 1.8f, 6, 4, -1);
        mb.paint(0xFF111111, Mesh3.LAMP, 0);
        for (int s = -1; s <= 1; s += 2) mb.ellipsoid(6.8f, s * 3.2f, 12.3f, 0.8f, 0.8f, 0.8f, 5, 3, -1);
        for (int s = -1; s <= 1; s += 2) {
            mb.paint(0xFFE8C9B6, Mesh3.MATTE, 0.15f);
            mb.ellipsoid(6, s * 7, 5, 2.2f, 3.4f, 1.3f, 8, 4, -1);
            for (int k = -1; k <= 1; k++) {
                float yy = s * (7 + k * 1.2f);
                mb.tube(7.5f, yy, 5, 10, yy, 4.4f, 0.45f, 0.12f, 4, true);
            }
        }
    }

    private void buildMound(int col, float[] prof, float hole, boolean crumbs) {
        mb.paint(col, Mesh3.MATTE, 0.04f);
        mb.jitter(0.14f);
        mb.lathe(0, 0, 0, prof, prof.length / 2, 16, true);
        if (crumbs) {
            for (int i = 0; i < 7; i++) {
                float a = i * 1.1f + 0.3f, rr = 14 + (i % 3) * 4;
                mb.ellipsoid(M.cos(a) * rr, M.sin(a) * rr, 1f, 2.2f, 2f, 1.6f, 6, 3, -1);
            }
        }
        mb.jitter(0);
        mb.paint(0xFF1C140C, Mesh3.LAMP, 0);
        mb.disc(0, 0, 0.4f, hole, 12, true);
    }

    private void buildDog() {
        int fur = 0xFF8D5A2B, dark = 0xFF4E3018;
        mb.paint(fur, Mesh3.MATTE, 0.15f);
        mb.jitter(0.06f);
        mb.ellipsoid(0, 0, 16, 14, 7.5f, 7.5f, 12, 7, -1);
        mb.tube(9, 0, 18, 14, 0, 24, 5f, 4.2f, 8, false);
        mb.ellipsoid(15, 0, 26, 7, 6.5f, 6.5f, 12, 7, -1);
        mb.jitter(0);
        mb.paint(0xFFD7B48A, Mesh3.MATTE, 0.12f);
        mb.ellipsoid(5, 0, 14, 8, 6, 5.5f, 10, 5, -1);
        mb.paint(0xFFC4996A, Mesh3.MATTE, 0.15f);
        mb.ellipsoid(21, 0, 23.5f, 5.5f, 3.6f, 3.2f, 10, 5, -1);
        mb.paint(0xFF111111, Mesh3.LAMP, 0);
        mb.ellipsoid(26.2f, 0, 24.8f, 1.4f, 1.8f, 1.4f, 6, 3, -1);
        for (int s = -1; s <= 1; s += 2) mb.ellipsoid(20.2f, s * 3f, 28.4f, 1.1f, 1.1f, 1.1f, 6, 3, -1);
        mb.paint(dark, Mesh3.MATTE, 0.1f);
        for (int s = -1; s <= 1; s += 2) {
            mb.push();
            mb.translate(14, s * 6.4f, 26);
            mb.rotX(-s * 0.35f);
            mb.ellipsoid(0, 0, 0, 2.8f, 1.2f, 4.6f, 8, 4, -1);
            mb.pop();
        }
        mb.paint(0xFFD32F2F, Mesh3.GLOSSY, 0.3f);
        mb.tube(10.5f, 0, 19.8f, 11.5f, 0, 21f, 5.5f, 5.3f, 10, true);
        mb.paint(0xFFFFC107, Mesh3.METAL, 0.7f);
        mb.ellipsoid(13.6f, 0, 17.8f, 0.6f, 1.2f, 1.2f, 6, 3, -1);
    }

    private void buildScythe() {
        mb.paint(0xFF5D4632, Mesh3.MATTE, 0.1f);
        mb.tube(0, 0, 0, 0, 0, -27, 1.6f, 1.4f, 6, true);
        mb.paint(0xFF455A64, Mesh3.METAL, 0.5f);
        mb.tube(0, 0, -24.5f, 0, 0, -29, 2.4f, 2.4f, 8, true);
        // crescent blade in the swing plane (y, z), the edge at the bottom
        int n = 14;
        float ro = 26, z0 = -8, tmax = 1.08f;
        float[] oy = new float[n + 1], oz = new float[n + 1], ey = new float[n + 1], ez = new float[n + 1], iy = new float[n + 1],
                iz = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float t = -tmax + 2 * tmax * i / n;
            float st = M.sin(t), ct = M.cos(t);
            oy[i] = ro * st;
            oz[i] = z0 - ro * ct;
            float w = 8.5f * M.cos(t / tmax * M.PI * 0.5f);
            float e = Math.min(w, 2.4f);
            ey[i] = oy[i] - st * e;
            ez[i] = oz[i] + ct * e;
            iy[i] = oy[i] - st * w;
            iz[i] = oz[i] + ct * w;
        }
        float xe = 0.15f, xb = 0.6f;
        for (int i = 0; i < n; i++) {
            int j = i + 1;
            mb.paint(0xFFECEFF1, Mesh3.METAL, 0.9f);
            mb.face(xe, oy[i], oz[i], xe, oy[j], oz[j], xb, ey[j], ez[j], xb, ey[i], ez[i]);
            mb.face(-xe, oy[j], oz[j], -xe, oy[i], oz[i], -xb, ey[i], ez[i], -xb, ey[j], ez[j]);
            mb.face(-xe, oy[i], oz[i], -xe, oy[j], oz[j], xe, oy[j], oz[j], xe, oy[i], oz[i]);
            mb.paint(0xFF90A4AE, Mesh3.METAL, 0.7f);
            mb.face(xb, ey[i], ez[i], xb, ey[j], ez[j], xb, iy[j], iz[j], xb, iy[i], iz[i]);
            mb.face(-xb, ey[j], ez[j], -xb, ey[i], ez[i], -xb, iy[i], iz[i], -xb, iy[j], iz[j]);
            mb.face(xb, iy[i], iz[i], xb, iy[j], iz[j], -xb, iy[j], iz[j], -xb, iy[i], iz[i]);
        }
    }

    private void buildRoller() {
        int yel = 0xFFF9A825;
        mb.paint(0xFF303030, Mesh3.MATTE, 0.2f);
        mb.box(-26, -14, 6, 26, 14, 14, false);
        mb.paint(yel, Mesh3.GLOSSY, 0.5f);
        mb.box(-30, -21, 14, 18, 21, 28, false);
        mb.box(3, -24, 26, 21, 24, 30, false);
        for (int s = -1; s <= 1; s += 2) mb.box(16, s > 0 ? 25.5f : -27.5f, 8, 32, s > 0 ? 27.5f : -25.5f, 30, false);
        // black and yellow warning stripes on the front frame
        mb.paint(0xFF1A1A1A, Mesh3.GLOSSY, 0.4f);
        for (int k = -3; k <= 3; k += 2) mb.box(21, k * 6 - 2.5f, 26.5f, 21.4f, k * 6 + 2.5f, 29.5f, false);
        mb.paint(0xFF263238, Mesh3.GLOSSY, 0.85f);
        mb.box(-23.5f, -15.5f, 28, -4.5f, 15.5f, 46, false);
        mb.paint(yel, Mesh3.GLOSSY, 0.5f);
        for (int s = -1; s <= 1; s += 2) {
            float y0 = s > 0 ? 14.5f : -16.5f, y1 = y0 + 2f;
            mb.box(-25, y0, 28, -23, y1, 46, false);
            mb.box(-5, y0, 28, -3, y1, 46, false);
        }
        mb.box(-27, -19, 46, -1, 19, 49, false);
        mb.paint(0xFFFF9800, Mesh3.LAMP, 0);
        mb.boxC(-14, 0, 49, 2.2f, 2.2f, 4);
        mb.paint(0xFFFFF8E1, Mesh3.LAMP, 0);
        for (int s = -1; s <= 1; s += 2) mb.box(18, s * 15 - 2, 22, 18.6f, s * 15 + 2, 25, false);
        mb.paint(0xFF212121, Mesh3.METAL, 0.4f);
        mb.tube(-26, -12, 28, -26, -12, 44, 1.4f, 1.4f, 6, true);
        mb.paint(0xFF1B1B1B, Mesh3.MATTE, 0.2f);
        mb.cylinder(-14, 0, 28, 3, 6, 8);
    }

    /** A drum or wheel turning about local y: radius r, half width hw, every fourth stripe darker. */
    private void drum(float r, float hw, int seg, int col, int stripe, boolean big) {
        mb.paint(col, Mesh3.METAL, big ? 0.55f : 0.2f);
        for (int k = 0; k < seg; k++) {
            float a0 = k * M.TAU / seg, a1 = (k + 1) * M.TAU / seg;
            int cc = k % 4 == 0 ? stripe : col;
            float c0 = M.cos(a0), s0 = M.sin(a0), c1 = M.cos(a1), s1 = M.sin(a1);
            int v0 = mb.vertexC(c0 * r, -hw, s0 * r, c0, 0, s0, cc), v1 = mb.vertexC(c0 * r, hw, s0 * r, c0, 0, s0, cc);
            int v2 = mb.vertexC(c1 * r, hw, s1 * r, c1, 0, s1, cc), v3 = mb.vertexC(c1 * r, -hw, s1 * r, c1, 0, s1, cc);
            mb.quad(v0, v1, v2, v3);
        }
        for (int s = -1; s <= 1; s += 2) {
            mb.push();
            mb.translate(0, s * hw, 0);
            mb.rotX(-s * M.PI * 0.5f);
            mb.paint(big ? 0xFFF9A825 : 0xFFFFC107, Mesh3.GLOSSY, 0.5f);
            mb.disc(0, 0, 0, r * (big ? 0.97f : 0.72f), seg, true);
            mb.paint(0xFF333333, Mesh3.METAL, 0.4f);
            mb.box(-r * 0.75f, -1.4f, 0, r * 0.75f, 1.4f, 0.8f, false);
            mb.box(-1.4f, -r * 0.75f, 0, 1.4f, r * 0.75f, 0.8f, false);
            mb.cylinder(0, 0, 0, r * 0.18f, 1.6f, 8);
            if (!big) {
                mb.paint(0xFF242424, Mesh3.MATTE, 0.2f);
                mb.lathe(0, 0, -0.01f, new float[] {r, 0, r * 0.7f, 0}, 2, seg, false);
            }
            mb.pop();
        }
    }

    private void buildGolfBall(float r) {
        // a tilted printed line shows the ball rolling; small brightness changes hint at dimples
        float bx = 0.45f, by = 0.35f, bz = 0.82f;
        float bl = (float) Math.sqrt(bx * bx + by * by + bz * bz);
        bx /= bl;
        by /= bl;
        bz /= bl;
        mb.paint(0xFFF7F7F7, Mesh3.GLOSSY, 0.55f);
        int seg = 20, rings = 14;
        int first = mb.vertexCount();
        for (int i = 0; i <= rings; i++) {
            float t = M.PI * i / rings, st = M.sin(t), ct = M.cos(t);
            for (int k = 0; k <= seg; k++) {
                float a = k * M.TAU / seg, nx = st * M.cos(a), ny = st * M.sin(a), nz = ct;
                float d = Math.abs(nx * bx + ny * by + nz * bz);
                int col = d < 0.09f ? 0xFFE53935 : ((i + k) % 2 == 0 ? 0xFFF7F7F7 : 0xFFE9E9E9);
                mb.vertexC(nx * r, ny * r, nz * r, nx, ny, nz, col);
            }
        }
        int row = seg + 1;
        for (int i = 0; i < rings; i++) {
            for (int k = 0; k < seg; k++) {
                int a = first + i * row + k, b = a + row;
                mb.quad(a, b, b + 1, a + 1);
            }
        }
    }

    private void buildRotor() {
        float bl = CritterPainter.BLADE;
        mb.paint(0xFF5D4037, Mesh3.MATTE, 0.2f);
        mb.ellipsoid(0, 0, 0, 6, 6, 6, 10, 6, -1);
        mb.tube(-14, 0, 0, 4, 0, 0, 3, 3, 8, true);
        for (int k = 0; k < 4; k++) {
            float an = k * M.PI * 0.5f;
            float dy = M.sin(an), dz = -M.cos(an), ny = -M.cos(an), nz = -M.sin(an);
            mb.paint(0xFF6D4C33, Mesh3.MATTE, 0.1f);
            mb.tube(1.2f, 0, 0, 1.2f, dy * bl, dz * bl, 1.9f, 1.2f, 6, true);
            float ay = dy * 16 + ny * 3, az = dz * 16 + nz * 3;
            float by = dy * bl + ny * 13, bz = dz * bl + nz * 13;
            float cy = dy * bl, cz = dz * bl, ddy = dy * 16, ddz = dz * 16;
            mb.paint(0xFFF5F0E6, Mesh3.MATTE, 0.08f);
            mb.face(0.5f, ay, az, 0.5f, by, bz, 0.5f, cy, cz, 0.5f, ddy, ddz);
            mb.face(-0.5f, ddy, ddz, -0.5f, cy, cz, -0.5f, by, bz, -0.5f, ay, az);
            mb.paint(0xFF8D6E4F, Mesh3.MATTE, 0.1f);
            mb.tube(1.1f, ay, az, 1.1f, by, bz, 0.6f, 0.6f, 4, true);
            mb.tube(1.1f, by, bz, 1.1f, cy, cz, 0.6f, 0.6f, 4, true);
            for (int j = 1; j <= 4; j++) {
                float f = j / 5f, w = M.lerp(3, 13, f), d = M.lerp(16, bl, f);
                mb.tube(1.1f, dy * d, dz * d, 1.1f, dy * d + ny * w, dz * d + nz * w, 0.45f, 0.45f, 4, false);
            }
        }
    }

    private void buildGhost() {
        // a sheet: a round head over a flaring skirt with a wavy hem
        mb.paint(0xFFF2F7F7, Mesh3.GLOW, 0.25f);
        int seg = 20, rings = 9;
        float[] pr = new float[rings + 1], pz = new float[rings + 1];
        for (int i = 0; i <= 4; i++) {
            float t = i / 4f * M.PI * 0.5f;
            pr[i] = 12 * M.sin(t);
            pz[i] = 8 + 12 * M.cos(t);
        }
        for (int i = 5; i <= rings; i++) {
            float f = (i - 4) / 5f;
            pr[i] = 12 + 5 * f + 1.2f * M.sin(f * M.PI);
            pz[i] = 8 - 22 * f;
        }
        int first = mb.vertexCount();
        for (int i = 0; i <= rings; i++) {
            int i0 = Math.max(0, i - 1), i1 = Math.min(rings, i + 1);
            float dr = pr[i1] - pr[i0], dz = pz[i1] - pz[i0];
            float nl = Math.max(1e-4f, M.len(dr, dz));
            float nr = -dz / nl, nzz = dr / nl;
            for (int k = 0; k <= seg; k++) {
                float a = k * M.TAU / seg, c = M.cos(a), s = M.sin(a);
                float r = pr[i], z = pz[i];
                if (i == rings) {
                    z += 3.2f * M.sin(a * 5);
                    r += 1.2f * M.sin(a * 5 + 1);
                }
                int col = i >= 7 ? 0xFFD8E6E8 : 0xFFF2F7F7;
                mb.vertexC(c * r, s * r, z, c * nr, s * nr, nzz, col);
            }
        }
        int row = seg + 1;
        for (int i = 0; i < rings; i++) {
            for (int k = 0; k < seg; k++) {
                int a = first + i * row + k, b = a + row;
                mb.quad(a, b, b + 1, a + 1);
            }
        }
    }

    private void buildCatBody() {
        int fur = 0xFFD9893A, dark = 0xFFA45A20, white = 0xFFF5EDE0;
        mb.paint(fur, Mesh3.MATTE, 0.12f);
        mb.stripes(dark, 0.42f, 1f, 0f, 0.35f);
        mb.ellipsoid(-12, 0, 26, 32, 30, 26, 18, 10, -1);
        for (int s = -1; s <= 1; s += 2) mb.ellipsoid(-12, s * 20, 20, 20, 11, 17, 14, 8, -1);
        mb.ellipsoid(8, 0, 58, 20, 22, 34, 16, 10, -1);
        mb.ellipsoid(12, 0, 84, 15, 17, 15, 14, 8, -1);
        mb.stripes(0, 0, 0, 0, 0);
        mb.paint(white, Mesh3.MATTE, 0.12f);
        mb.ellipsoid(22, 0, 56, 9, 13, 25, 12, 8, -1);
        for (int s = -1; s <= 1; s += 2) mb.ellipsoid(6, s * 22, 4, 10, 6.5f, 4.5f, 10, 5, -1);
    }

    private void buildCatHead() {
        int fur = 0xFFD9893A, dark = 0xFFA45A20, white = 0xFFF5EDE0, pink = 0xFFF2A0A8;
        mb.paint(fur, Mesh3.MATTE, 0.12f);
        mb.stripes(dark, 0.9f, 0f, 1f, 0f);
        mb.ellipsoid(0, 0, 0, 19, 21, 18, 18, 10, -1);
        mb.stripes(0, 0, 0, 0, 0);
        for (int s = -1; s <= 1; s += 2) mb.ellipsoid(5, s * 10, -6, 11, 10, 8, 10, 6, -1);
        // ears: pink inside, fur behind
        for (int s = -1; s <= 1; s += 2) {
            float b1x = -1, b1y = s * 4, b1z = 14, b2x = -1, b2y = s * 18, b2z = 8, b3x = -8, b3y = s * 12, b3z = 12;
            float tx = -2, ty = s * 14, tz = 32;
            float ix = -4, iy = s * 12, iz = 16;
            mb.paint(pink, Mesh3.MATTE, 0.1f);
            tri(b1x, b1y, b1z, b2x, b2y, b2z, tx, ty, tz, ix, iy, iz);
            mb.paint(fur, Mesh3.MATTE, 0.12f);
            tri(b2x, b2y, b2z, b3x, b3y, b3z, tx, ty, tz, ix, iy, iz);
            tri(b3x, b3y, b3z, b1x, b1y, b1z, tx, ty, tz, ix, iy, iz);
        }
        mb.paint(white, Mesh3.MATTE, 0.12f);
        mb.ellipsoid(15, 0, -7, 8, 11, 7, 12, 6, -1);
        mb.ellipsoid(12, 0, -13, 6, 7, 4, 8, 4, -1);
        mb.paint(pink, Mesh3.GLOSSY, 0.5f);
        mb.ellipsoid(21.5f, 0, -3.5f, 2.2f, 3.2f, 2f, 8, 4, -1);
        for (int s = -1; s <= 1; s += 2) {
            mb.paint(0xFF9CCC3C, Mesh3.GLOSSY, 0.85f);
            mb.ellipsoid(16.5f, s * 8, 4, 3f, 4.2f, 3.6f, 10, 6, -1);
            mb.paint(0xFF1B1B1B, Mesh3.LAMP, 0);
            mb.ellipsoid(19.2f, s * 8, 4, 0.8f, 1f, 3.1f, 6, 4, -1);
            mb.paint(0xFFFFFFFF, Mesh3.LAMP, 0);
            mb.ellipsoid(19.4f, s * 7f, 5.6f, 0.6f, 0.6f, 0.6f, 5, 3, -1);
            mb.paint(0xFFF5F5F5, Mesh3.MATTE, 0.2f);
            for (int k = 0; k < 3; k++) mb.tube(19, s * 6, -6, 23 + k, s * 25, -3 - k * 3, 0.35f, 0.2f, 3, false);
        }
    }

    private void buildBatWing(int s) {
        float[] px = {3, 3, 0, -4, -2, -3}, py = {0, 10, 18, 12, 6, 0}, pz = {0, 2, 0, -1, -0.5f, 0};
        mb.paint(0xFF1B1720, Mesh3.MATTE, 0.15f);
        // fan from the root, both faces
        for (int i = 1; i < 5; i++) {
            float ax = px[0], ay = s * py[0], az = pz[0], bx = px[i], by = s * py[i], bz = pz[i], cx = px[i + 1], cy = s * py[i + 1],
                    cz = pz[i + 1];
            mb.face3(ax, ay, az, bx, by, bz, cx, cy, cz);
            mb.face3(ax, ay, az, cx, cy, cz, bx, by, bz);
        }
        mb.paint(0xFF2A2430, Mesh3.MATTE, 0.15f);
        mb.tube(3, 0, 0.2f, 3, s * 10, 2.2f, 0.45f, 0.35f, 4, true);
        mb.tube(3, s * 10, 2.2f, 0, s * 18, 0.2f, 0.35f, 0.15f, 4, true);
    }

    private void buildDuck(boolean male) {
        int body = male ? 0xFF9E9A8E : 0xFF8D6E4F;
        mb.paint(body, Mesh3.MATTE, 0.2f);
        mb.ellipsoid(0, 0, 3, 11, 6.5f, 5, 12, 7, -1);
        mb.push();
        mb.translate(-7, 0, 6);
        mb.rotY(-0.5f);
        mb.paint(male ? 0xFF3A3A3A : 0xFF6B5138, Mesh3.MATTE, 0.2f);
        mb.ellipsoid(0, 0, 0, 4, 3.5f, 2.6f, 8, 4, -1);
        mb.pop();
        if (male) {
            mb.paint(0xFF6D3B2A, Mesh3.MATTE, 0.2f);
            mb.ellipsoid(6, 0, 4.5f, 4.5f, 5f, 4f, 8, 5, -1);
        }
        mb.paint(0xFF3F51B5, Mesh3.GLOSSY, 0.5f);
        for (int s = -1; s <= 1; s += 2) mb.ellipsoid(-3, s * 5.3f, 4.8f, 3, 1f, 1f, 6, 3, -1);
        mb.paint(body, Mesh3.MATTE, 0.2f);
        mb.tube(6, 0, 5, 8, 0, 10, 3f, 2.6f, 8, false);
        mb.paint(male ? 0xFF1B5E20 : 0xFF7A5A3A, Mesh3.GLOSSY, male ? 0.7f : 0.2f);
        mb.ellipsoid(8, 0, 12, 4, 3.8f, 4, 10, 6, -1);
        if (male) {
            mb.paint(0xFFFFFFFF, Mesh3.MATTE, 0.2f);
            mb.tube(7.3f, 0, 8.2f, 7.6f, 0, 9f, 3.1f, 3f, 10, false);
        }
        mb.paint(0xFFFFB300, Mesh3.GLOSSY, 0.3f);
        mb.ellipsoid(12.3f, 0, 11, 2.8f, 1.5f, 0.9f, 8, 4, -1);
        mb.paint(0xFF111111, Mesh3.LAMP, 0);
        for (int s = -1; s <= 1; s += 2) mb.ellipsoid(10f, s * 2.6f, 13.3f, 0.7f, 0.7f, 0.7f, 5, 3, -1);
    }
}
