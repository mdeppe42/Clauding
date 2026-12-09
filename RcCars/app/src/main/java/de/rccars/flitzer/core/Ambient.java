package de.rccars.flitzer.core;

import java.util.Random;

/**
 * Animated details drawn over the baked track every frame: glints and ripples on the water, blinking
 * warning lamps on the barricades, drifting fog banks at night and slow cloud shadows by day, and small
 * life: butterflies over the grass, dragonflies over the water, fireflies at night and falling leaves.
 */
final class Ambient {
    private final Track t;
    private final Theme th;
    // water spots
    private float[] wx = new float[64], wy = new float[64], wp = new float[64];
    private int wn;
    // warning lamps on walls: x, y, height, phase
    private float[] lx = new float[64], ly = new float[64], lz = new float[64], lp = new float[64];
    private int ln;
    private final float[] fogX, fogY, fogS;
    /** Weather of the race: no insects in the rain, fireflies in the dark. */
    int weather;
    /** 2 = high quality: lights glow additively. */
    int quality = 2;
    // insect anchors: x, y, phase, kind
    private final float[] bx, by, bp;
    private final int[] bk;
    private final int bn;
    private static final int BUTTERFLY = 0, DRAGONFLY = 1, FIREFLY = 2;
    private static final int[] WING = {0xFFFFFFFF, 0xFFFFE082, 0xFFFFA726, 0xFF64B5F6, 0xFFE1BEE7};
    // trees that drop leaves: x, y, crown height, crown radius
    private final float[] tx, ty, tz, tr;
    private final int tn;

    Ambient(Track t, Theme th) {
        this.t = t;
        this.th = th;
        Random r = new Random(t.def.name.hashCode() * 7L + 3);
        for (int i = 0; i < t.zones.size(); i++) {
            TrackDef.Zone z = t.zones.get(i);
            if (z.type != Track.WATER && z.type != Track.DEEP) continue;
            int count = M.clamp(Math.round(z.rx * z.ry / 5000f), 1, 14);
            for (int k = 0; k < count; k++) {
                float a = r.nextFloat() * M.TAU, d = M.sqrt(r.nextFloat()) * 0.8f;
                float u = M.cos(a) * d * z.rx, v = M.sin(a) * d * z.ry;
                float c = M.cos(z.angle), s = M.sin(z.angle);
                addWater(z.cx + u * c - v * s, z.cy + u * s + v * c, r.nextFloat() * 10f);
            }
        }
        for (int w = 0; w < t.barriers.size(); w++) {
            Track.Wall wall = t.barriers.get(w);
            if (wall.style != Theme.BARRIER_BARRICADE && wall.style != Theme.BARRIER_JERSEY) continue;
            float step = wall.style == Theme.BARRIER_BARRICADE ? 68f : 90f;
            int np = wall.pts.length / 2;
            float total = wall.arc[np - 1];
            for (float s = step * 0.5f; s < total; s += step) {
                int seg = 0;
                while (seg < np - 2 && wall.arc[seg + 1] < s) seg++;
                float sl = Math.max(1e-3f, wall.arc[seg + 1] - wall.arc[seg]), u = (s - wall.arc[seg]) / sl;
                float x = M.lerp(wall.pts[seg * 2], wall.pts[seg * 2 + 2], u);
                float y = M.lerp(wall.pts[seg * 2 + 1], wall.pts[seg * 2 + 3], u);
                addLamp(x, y, WallPainter.height(wall.style) + 3f, r.nextFloat() * 6f);
            }
        }
        // insects: butterflies over grass away from the roads, dragonflies over water, fireflies at night
        int max = 40;
        bx = new float[max];
        by = new float[max];
        bp = new float[max];
        bk = new int[max];
        int n = 0;
        for (int tries = 0; tries < 400 && n < (th.night ? 26 : 14); tries++) {
            float x = 80 + r.nextFloat() * (t.worldW - 160), y = 80 + r.nextFloat() * (t.worldH - 160);
            if (t.roadDist(x, y) < 26f) continue;
            if (!th.night && !th.grass) continue;
            bx[n] = x;
            by[n] = y;
            bp[n] = r.nextFloat() * 50f;
            bk[n] = th.night ? FIREFLY : BUTTERFLY;
            n++;
        }
        if (!th.night) {
            for (int i = 0; i < wn && n < max; i += 2) {
                bx[n] = wx[i];
                by[n] = wy[i];
                bp[n] = r.nextFloat() * 50f;
                bk[n] = DRAGONFLY;
                n++;
            }
        }
        bn = n;
        int nt = 0;
        for (int i = 0; i < t.obstacles.size(); i++) {
            int k = t.obstacles.get(i).kind;
            if (k == Obstacle.TREE || k == Obstacle.WILLOW || k == Obstacle.DEADTREE) nt++;
        }
        tx = new float[nt];
        ty = new float[nt];
        tz = new float[nt];
        tr = new float[nt];
        nt = 0;
        for (int i = 0; i < t.obstacles.size(); i++) {
            Obstacle o = t.obstacles.get(i);
            if (o.kind != Obstacle.TREE && o.kind != Obstacle.WILLOW && o.kind != Obstacle.DEADTREE) continue;
            tx[nt] = o.x;
            ty[nt] = o.y;
            tz[nt] = o.height * 0.7f;
            tr[nt] = o.r * (o.kind == Obstacle.DEADTREE ? 2.2f : 1.6f);
            nt++;
        }
        tn = nt;
        int fogs = th.night ? 7 : 0;
        fogX = new float[fogs];
        fogY = new float[fogs];
        fogS = new float[fogs];
        for (int i = 0; i < fogs; i++) {
            fogX[i] = r.nextFloat() * t.worldW;
            fogY[i] = 150 + r.nextFloat() * (t.worldH - 300);
            fogS[i] = 0.7f + r.nextFloat() * 0.6f;
        }
    }

    private void addWater(float x, float y, float p) {
        if (wn == wx.length) {
            wx = java.util.Arrays.copyOf(wx, wn * 2);
            wy = java.util.Arrays.copyOf(wy, wn * 2);
            wp = java.util.Arrays.copyOf(wp, wn * 2);
        }
        wx[wn] = x;
        wy[wn] = y;
        wp[wn++] = p;
    }

    private void addLamp(float x, float y, float z, float p) {
        if (ln == lx.length) {
            lx = java.util.Arrays.copyOf(lx, ln * 2);
            ly = java.util.Arrays.copyOf(ly, ln * 2);
            lz = java.util.Arrays.copyOf(lz, ln * 2);
            lp = java.util.Arrays.copyOf(lp, ln * 2);
        }
        lx[ln] = x;
        ly[ln] = y;
        lz[ln] = z;
        lp[ln++] = p;
    }

    /** On the ground, under everything that moves (view space; l..b is the visible rectangle). */
    void under(Gfx g, float l, float top, float r, float b, float time) {
        g.setStrokeWidth(1.3f);
        for (int i = 0; i < wn; i++) {
            float x = wx[i], y = wy[i], vy = y * Proj.K;
            if (x < l - 40 || x > r + 40 || vy < top - 40 || vy > b + 40) continue;
            float p = wp[i];
            // glints drifting with the waves
            float a = 0.5f + 0.5f * M.sin(time * 2.1f + p * 3f);
            float drift = M.sin(time * 0.6f + p) * 5f;
            g.setColor(M.withAlpha(0xFFFFFFFF, (int) (a * a * 150)));
            g.line(x - 9 + drift, vy - 3, x + 3 + drift, vy - 3);
            g.line(x - 2 - drift, vy + 4, x + 9 - drift, vy + 4);
            // an expanding ripple ring
            float period = 2.8f + (p % 1f);
            float u = ((time + p * 2.3f) / period) % 1f;
            int cycle = (int) ((time + p * 2.3f) / period);
            float jx = (Noise.hash(cycle, (int) (p * 100)) - 0.5f) * 30f, jy = (Noise.hash((int) (p * 100), cycle) - 0.5f) * 20f;
            float rad = 3f + u * 17f;
            g.setColor(M.withAlpha(0xFFE8F4FF, (int) ((1f - u) * 120)));
            g.save();
            g.translate(x + jx, (y + jy) * Proj.K);
            g.scale(1, Proj.K);
            g.strokeCircle(0, 0, rad);
            if (u > 0.25f) g.strokeCircle(0, 0, rad * 0.55f);
            g.restore();
        }
    }

    /** Over everything: lamps, fog and cloud shadows. */
    void over(Gfx g, float l, float top, float r, float b, float time, Car[] cars) {
        for (int i = 0; i < ln; i++) {
            float x = lx[i], y = ly[i], vy = G3.vy(y, lz[i]);
            if (x < l - 20 || x > r + 20 || vy < top - 20 || vy > b + 20) continue;
            // hidden behind a car in front of the lamp
            boolean hidden = false;
            for (int k = 0; k < cars.length && !hidden; k++) {
                Car c = cars[k];
                if (c.y > y && c.y - y < 46 && Math.abs(c.x - x) < 34) hidden = true;
            }
            if (hidden) continue;
            boolean on = M.sin(time * 5.5f + lp[i]) > 0.2f;
            if (on) {
                g.radialGradient(x, vy, 11, 0xB0FFC107, 0x00FFC107);
                g.fillCircle(x, vy, 11);
                g.setColor(0xFFFFF59D);
            } else {
                g.setColor(0xFF9A7A10);
            }
            g.fillCircle(x, vy, 2.4f);
        }
        if (th.night) {
            for (int i = 0; i < fogX.length; i++) {
                float span = t.worldW + 900;
                float x = ((fogX[i] + time * 9f * fogS[i]) % span + span) % span - 450;
                float y = fogY[i] + M.sin(time * 0.15f + i) * 40f;
                float rx = 260 * fogS[i], ry = 95 * fogS[i];
                float vy = y * Proj.K;
                if (x + rx < l || x - rx > r || vy + ry < top || vy - ry > b) continue;
                g.save();
                g.translate(x, vy);
                g.scale(rx, ry);
                g.radialGradient(0, 0, 1, 0x34B4C6DC, 0x00B4C6DC);
                g.fillCircle(0, 0, 1);
                g.restore();
            }
        } else {
            for (int i = 0; i < 3; i++) {
                float span = t.worldW + 1400;
                float x = ((i * 1100f + time * 16f) % span) - 700;
                float y = (i * 530f + 260f) % t.worldH;
                float rx = 420 + i * 60, ry = (300 + i * 40) * Proj.K;
                float vy = y * Proj.K;
                if (x + rx < l || x - rx > r || vy + ry < top || vy - ry > b) continue;
                g.save();
                g.translate(x, vy);
                g.scale(rx, ry);
                g.radialGradient(0, 0, 1, 0x26000000, 0x00000000);
                g.fillCircle(0, 0, 1);
                g.restore();
            }
        }
        g.setColor(0xFF000000);
    }

    // ------------------------------------------------------------------ small life

    /** Flying insects and falling leaves; insects flee from cars that come close. */
    void life(Gfx g, float l, float top, float r, float b, float time, Car[] cars) {
        boolean rain = weather == Settings.RAIN;
        if (!rain) {
            for (int i = 0; i < bn; i++) {
                float ax = bx[i], ay = by[i], p = bp[i];
                if (ax < l - 150 || ax > r + 150 || ay * Proj.K < top - 150 || ay * Proj.K > b + 150) continue;
                switch (bk[i]) {
                    case BUTTERFLY:
                        butterfly(g, ax, ay, p, i, time, cars);
                        break;
                    case DRAGONFLY:
                        dragonfly(g, ax, ay, p, time, cars);
                        break;
                    default:
                        firefly(g, ax, ay, p, time);
                        break;
                }
            }
        }
        leaves(g, l, top, r, b, time);
    }

    private float fleeX, fleeY, fleeZ;

    /** Offset away from the nearest close car (into fleeX/Y/Z). */
    private void flee(float x, float y, Car[] cars, float reach) {
        fleeX = fleeY = fleeZ = 0;
        for (int k = 0; k < cars.length; k++) {
            float dx = x - cars[k].x, dy = y - cars[k].y;
            float d2 = dx * dx + dy * dy;
            if (d2 > reach * reach || d2 < 1e-3f) continue;
            float d = M.sqrt(d2), f = 1f - d / reach;
            fleeX += dx / d * f * 70f;
            fleeY += dy / d * f * 70f;
            fleeZ += f * 40f;
        }
    }

    private void butterfly(Gfx g, float ax, float ay, float p, int i, float time, Car[] cars) {
        float x = ax + M.sin(time * 0.53f + p) * 46f + M.sin(time * 1.9f + p * 2f) * 12f;
        float y = ay + M.cos(time * 0.41f + p * 1.3f) * 34f + M.sin(time * 2.3f + p) * 8f;
        flee(x, y, cars, 110f);
        x += fleeX;
        y += fleeY;
        float z = 16f + M.sin(time * 2.7f + p) * 6f + fleeZ;
        float flap = Math.abs(M.sin(time * 17f + p * 5f));
        G3.shadow(g, x + z * Proj.SX * 0.4f, y + z * Proj.SY * 0.4f, 4f, 3f, 0.18f);
        float sx = x, sy = G3.vy(y, z);
        int col = WING[i % WING.length];
        float w = 2.2f + 3.6f * flap;
        g.setColor(Proj.lit(col, 0.85f));
        g.fillOval(sx - w * 0.6f, sy - 1.2f, w * 0.6f, 2.8f);
        g.fillOval(sx + w * 0.6f, sy - 1.2f, w * 0.6f, 2.8f);
        g.setColor(col);
        g.fillOval(sx - w * 0.55f, sy + 1.6f, w * 0.45f, 2f);
        g.fillOval(sx + w * 0.55f, sy + 1.6f, w * 0.45f, 2f);
        g.setColor(0xFF3E2723);
        g.setStrokeWidth(1.1f);
        g.line(sx, sy - 2.6f, sx, sy + 2.8f);
    }

    private void dragonfly(Gfx g, float ax, float ay, float p, float time, Car[] cars) {
        // darts from one hovering spot to the next
        float period = 1.7f + (p % 1f) * 0.6f;
        float ph = (time + p) / period;
        int cyc = (int) Math.floor(ph);
        float u = ph - cyc;
        float x0 = ax + (Noise.hash(cyc, (int) p) - 0.5f) * 120f, y0 = ay + (Noise.hash((int) p, cyc) - 0.5f) * 80f;
        float x1 = ax + (Noise.hash(cyc + 1, (int) p) - 0.5f) * 120f, y1 = ay + (Noise.hash((int) p, cyc + 1) - 0.5f) * 80f;
        float m = M.clamp(u / 0.22f, 0f, 1f);
        m = m * m * (3 - 2 * m);
        float x = M.lerp(x0, x1, m) + M.sin(time * 9f + p) * 1.2f, y = M.lerp(y0, y1, m) + M.cos(time * 7f + p) * 1.2f;
        flee(x, y, cars, 90f);
        x += fleeX;
        y += fleeY;
        float z = 12f + M.sin(time * 1.3f + p) * 3f + fleeZ;
        float a = (float) Math.atan2((y1 - y0) * Proj.K, x1 - x0);
        float sx = x, sy = G3.vy(y, z);
        G3.shadow(g, x + 4, y + 4, 6f, 3f, 0.15f);
        float ca = M.cos(a), sa = M.sin(a);
        // wings: a shimmering blur
        int wa = 90 + (int) (60 * Math.abs(M.sin(time * 40f + p)));
        g.setColor(M.withAlpha(0xFFE0F7FA, wa));
        for (int k = -1; k <= 1; k += 2) {
            float wx0 = sx + ca * 1.5f, wy0 = sy + sa * 1.5f;
            g.line(wx0, wy0, wx0 - sa * 7f * k + ca * 1f, wy0 + ca * 7f * k + sa * 1f);
            g.line(wx0 - ca * 2.5f, wy0 - sa * 2.5f, wx0 - ca * 2.5f - sa * 6f * k - ca * 1f, wy0 - sa * 2.5f + ca * 6f * k - sa * 1f);
        }
        g.setStrokeWidth(1.8f);
        g.setColor(0xFF00838F);
        g.line(sx + ca * 4f, sy + sa * 4f, sx - ca * 9f, sy - sa * 9f);
        g.setColor(0xFF1A237E);
        g.fillCircle(sx + ca * 4.5f, sy + sa * 4.5f, 1.8f);
        g.setStrokeWidth(1.2f);
    }

    private void firefly(Gfx g, float ax, float ay, float p, float time) {
        float x = ax + M.sin(time * 0.31f + p) * 60f + M.sin(time * 1.1f + p * 3f) * 10f;
        float y = ay + M.cos(time * 0.27f + p * 1.7f) * 40f;
        float z = 14f + M.sin(time * 0.8f + p) * 8f;
        float pulse = M.sin(time * 2.2f + p * 4f);
        if (pulse < 0) return;
        float sx = x, sy = G3.vy(y, z);
        if (quality == 2) g.setBlend(Gfx.BLEND_LIGHT);
        g.radialGradient(sx, sy, 9f, M.alpha(0xFFDCFF70, 0.75f * pulse), 0x00DCFF70);
        g.fillCircle(sx, sy, 9f);
        g.setBlend(Gfx.BLEND_NORMAL);
        g.setColor(M.alpha(0xFFF9FFD0, pulse));
        g.fillCircle(sx, sy, 1.4f);
    }

    private static final int LEAVES = 36;

    /** Leaves let go of the trees and flutter down, swaying and spinning. */
    private void leaves(Gfx g, float l, float top, float r, float b, float time) {
        if (tn == 0) return;
        boolean autumn = th.night;
        for (int i = 0; i < LEAVES; i++) {
            float life = 5.5f + (i % 5) * 0.6f;
            float ph = (time + i * 1.37f) / life;
            int cyc = (int) Math.floor(ph);
            float u = ph - cyc;
            int ti = (int) (Noise.hash(cyc * 31 + i, i * 7) * tn) % tn;
            float x0 = tx[ti], y0 = ty[ti];
            if (x0 < l - 200 || x0 > r + 200 || y0 * Proj.K < top - 250 || y0 * Proj.K > b + 200) continue;
            float hx = Noise.hash(cyc, i * 3 + 1) - 0.5f, hy = Noise.hash(i * 5 + 2, cyc) - 0.5f;
            float sec = u * life;
            float z = tz[ti] - sec * 13f;
            if (z < 0) continue;
            float x = x0 + hx * tr[ti] * 2f + M.sin(sec * 2.4f + i) * 9f + sec * 4f;
            float y = y0 + hy * tr[ti] * 1.4f + sec * 2.5f;
            float spin = sec * (3f + (i % 3)) + i;
            float sx = x, sy = G3.vy(y, z);
            if (sx < l - 20 || sx > r + 20 || sy < top - 20 || sy > b + 20) continue;
            float fade = Math.min(1f, z / 6f) * Math.min(1f, sec * 2f);
            int col = autumn ? ((i % 3 == 0) ? 0xFF6D4C2E : 0xFF8D6E3F)
                    : ((i % 4 == 0) ? 0xFFD9A43A : ((i % 4 == 1) ? 0xFFB5652A : 0xFF7FA03A));
            G3.shadow(g, x + z * Proj.SX * 0.5f, y + z * Proj.SY * 0.5f, 3f, 2f, 0.16f * fade);
            g.save();
            g.translate(sx, sy);
            g.rotate(spin);
            g.setColor(M.alpha(col, fade));
            g.fillOval(0, 0, 3.4f, 1.3f + Math.abs(M.sin(spin * 1.3f)) * 1.3f);
            g.restore();
        }
    }
}
