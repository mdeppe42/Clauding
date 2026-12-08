package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.Gfx;
import de.rccars.flitzer.core.M;
import de.rccars.flitzer.core.Obstacle;
import de.rccars.flitzer.core.Track;
import de.rccars.flitzer.core.TrackDef;
import de.rccars.flitzer.core.TrackDefs;
import de.rccars.flitzer.core.TrackPainter;

import javax.imageio.ImageIO;
import java.io.File;

/**
 * Validates track geometry (curve radius, separation of track parts, obstacle placement)
 * and renders an overview image of every track. Exit code 1 if a check fails.
 */
public final class TrackCheck {
    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : "build/preview");
        out.mkdirs();
        boolean ok = true;
        TrackDef[] defs = TrackDefs.all();
        for (int k = 0; k < defs.length; k++) {
            TrackDef d = defs[k];
            Track t = new Track(d);
            System.out.println("== " + d.name + ": n=" + t.n + " length=" + Math.round(t.length)
                    + " barriers=" + t.barriers.size() + " obstacles=" + t.obstacles.size());
            // minimum curve radius
            float maxC = 0;
            int maxCi = 0;
            for (int i = 0; i < t.n; i++) {
                float c = (Math.abs(t.curv[t.wrap(i - 1)]) + Math.abs(t.curv[i]) + Math.abs(t.curv[t.wrap(i + 1)])) / 3f;
                if (c > maxC) {
                    maxC = c;
                    maxCi = i;
                }
            }
            float minR = 1f / maxC;
            System.out.println("   min radius " + Math.round(minR) + " at " + pct(t, maxCi));
            if (minR < t.hw * 1.35f) {
                System.out.println("   FAIL: curve too tight");
                ok = false;
            }
            // separation of distinct parts of the track
            float minSep = Float.MAX_VALUE;
            int si = 0, sj = 0;
            int skip = (int) (t.hw * 5 / t.spacing);
            for (int i = 0; i < t.n; i++) {
                for (int j = i + skip; j < t.n; j++) {
                    if (t.n - (j - i) < skip) continue;
                    float dd = M.len(t.px[i] - t.px[j], t.py[i] - t.py[j]);
                    if (dd < minSep) {
                        minSep = dd;
                        si = i;
                        sj = j;
                    }
                }
            }
            System.out.println("   min separation " + Math.round(minSep) + " between " + pct(t, si) + " and " + pct(t, sj));
            boolean crossing = d.theme == TrackDef.THEME_GARAGE;
            if (!crossing && minSep < t.hw * 2 + 90) {
                System.out.println("   FAIL: track parts too close");
                ok = false;
            }
            // world margin
            for (int i = 0; i < t.n; i++) {
                float m = Math.min(Math.min(t.px[i], t.worldW - t.px[i]), Math.min(t.py[i], t.worldH - t.py[i]));
                if (m < t.hw + Track.WALL + 40) {
                    System.out.println("   FAIL: too close to wall at " + pct(t, i) + " (" + Math.round(m) + ")");
                    ok = false;
                    break;
                }
            }
            // obstacles must not sit on the road unless placed relative to it on purpose
            for (int i = 0; i < d.obstacles.size(); i++) {
                Obstacle o = d.obstacles.get(i);
                int near = t.nearestGlobal(o.x, o.y);
                float dist = M.len(t.px[near] - o.x, t.py[near] - o.y) - o.extent();
                if (dist < t.hw + 25) {
                    System.out.println("   FAIL: obstacle " + i + " kind " + o.kind + " too close to road (" + Math.round(dist) + ") at " + pct(t, near));
                    ok = false;
                }
            }
            for (int i = 0; i < t.pickupX.length; i++) {
                if (t.surfaceAt(t.pickupX[i], t.pickupY[i]) != Track.ROAD) {
                    System.out.println("   FAIL: pickup " + i + " not on road");
                    ok = false;
                }
            }
            // start grid must be on a reasonably straight piece
            float startC = t.maxCurvAhead(t.wrap(-20), 26);
            System.out.println("   start straightness: radius " + Math.round(1f / Math.max(startC, 1e-4f)));

            render(t, new File(out, "track" + k + ".png"));
        }
        System.out.println(ok ? "ALL TRACK CHECKS PASSED" : "TRACK CHECKS FAILED");
        if (!ok) System.exit(1);
    }

    static String pct(Track t, int i) {
        return Math.round(i * 100f / t.n) + "% (" + Math.round(t.px[i]) + "," + Math.round(t.py[i]) + ")";
    }

    static void render(Track t, File f) throws Exception {
        float s = 0.32f;
        J2DImage img = new J2DImage(Math.round(t.worldW * s), Math.round(t.worldH * s), true);
        Gfx g = img.graphics();
        g.scale(s, s);
        TrackPainter.paint(g, t, 0, 0, t.worldW, t.worldH, true);
        for (int i = 0; i < t.obstacles.size(); i++) {
            Obstacle o = t.obstacles.get(i);
            if (o.dynamic()) de.rccars.flitzer.core.ObstaclePainter.draw(g, o);
        }
        g.setColor(0xFFFFFF00);
        for (int i = 0; i < t.pickupX.length; i++) g.fillCircle(t.pickupX[i], t.pickupY[i], 16);
        // percentage markers
        for (int p = 0; p < 10; p++) {
            int i = t.n * p / 10;
            g.setColor(0xFF000000);
            g.fillCircle(t.px[i], t.py[i], 26);
            g.setColor(0xFFFFFFFF);
            g.text(p * 10 + "", t.px[i], t.py[i] + 12, 34, Gfx.ALIGN_CENTER, true);
        }
        img.finishDrawing();
        ImageIO.write(img.image(), "png", f);
    }
}
