package de.rccars.flitzer.core;

import java.util.Random;

/**
 * Animated details drawn over the baked track every frame: glints and ripples on the water, blinking
 * warning lamps on the barricades, drifting fog banks at night and slow cloud shadows by day.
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
}
