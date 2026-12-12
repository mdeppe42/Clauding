package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.Editor;
import de.rccars.flitzer.core.GImage;
import de.rccars.flitzer.core.Gfx;
import de.rccars.flitzer.core.M;
import de.rccars.flitzer.core.Obstacle;
import de.rccars.flitzer.core.Path;
import de.rccars.flitzer.core.Settings;
import de.rccars.flitzer.core.Track;
import de.rccars.flitzer.core.TrackDef;
import de.rccars.flitzer.core.TrackDefs;
import de.rccars.flitzer.core.TrackArt;
import de.rccars.flitzer.core.Variants;

import javax.imageio.ImageIO;
import java.io.File;

/**
 * Validates track geometry (curve radius, separation of track parts, shortcuts, obstacle placement)
 * and writes a plan and a rendered overview of every track. Exit code 1 if a check fails.
 * Usage: TrackCheck outDir [trackIndex] [plan]
 */
public final class TrackCheck {
    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : "build/preview");
        out.mkdirs();
        int only = args.length > 1 ? Integer.parseInt(args[1]) : -1;
        boolean planOnly = args.length > 2 && args[2].equals("plan");
        boolean ok = true;
        DesktopPlatform platform = new DesktopPlatform(new File(out, "check.properties"));
        for (int k = 0; k < TrackDefs.count(); k++) {
            if (only >= 0 && k != only) continue;
            for (int v = 0; v < 4; v++) {
                TrackDef d = Variants.make(TrackDefs.get(k), v);
                long t0 = System.nanoTime();
                Track t = new Track(d);
                long t1 = System.nanoTime();
                System.out.println("== " + d.name + " [" + Settings.VARIANTS[v] + "]: n=" + t.n + " length="
                        + Math.round(t.length) + " barriers=" + t.barriers.size() + " obstacles=" + t.obstacles.size()
                        + " build " + (t1 - t0) / 1000000 + " ms");
                ok &= check(t, d);
                plan(t, new File(out, v == 0 ? "plan" + k + ".png" : "plan" + k + "_" + v + ".png"));
                if (!planOnly && v == 0) {
                    long t2 = System.nanoTime();
                    GImage img = TrackArt.overview(platform, t, args.length > 3 ? Integer.parseInt(args[3]) : 1100);
                    System.out.println("   overview " + (System.nanoTime() - t2) / 1000000 + " ms");
                    ImageIO.write(((J2DImage) img).image(), "png", new File(out, "track" + k + ".png"));
                }
            }
        }
        // the editor's starting layout, built with every theme, must pass the same checks
        if (only < 0) {
            for (int th = 0; th < Editor.THEME_NAMES.length; th++) {
                Editor e = Editor.starter(th);
                String why = e.validate();
                if (why != null) {
                    System.out.println("== editor starter " + th + ": FAIL " + why);
                    ok = false;
                    continue;
                }
                for (int v = 0; v < 4; v++) {
                    TrackDef d = Variants.make(e.build("Start " + th, "", false), v);
                    Track t = new Track(d);
                    System.out.println("== editor starter, theme " + Editor.THEME_NAMES[th] + " [" + Settings.VARIANTS[v]
                            + "]: n=" + t.n + " obstacles=" + t.obstacles.size());
                    ok &= check(t, d);
                    if (v == 0) plan(t, new File(out, "plan_editor" + th + ".png"));
                }
            }
        }
        System.out.println(ok ? "ALL TRACK CHECKS PASSED" : "TRACK CHECKS FAILED");
        if (!ok) System.exit(1);
    }

    static boolean check(Track t, TrackDef d) {
        boolean ok = true;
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
        float minW = Float.MAX_VALUE, maxW = 0;
        for (int i = 0; i < t.n; i++) {
            minW = Math.min(minW, t.hwAt(i));
            maxW = Math.max(maxW, t.hwAt(i));
        }
        System.out.println("   min radius " + Math.round(minR) + " at " + pct(t, maxCi) + ", half width " + Math.round(minW)
                + ".." + Math.round(maxW));
        if (minR < t.hwAt(maxCi) + t.margin + 10) {
            System.out.println("   FAIL: curve too tight");
            ok = false;
        }
        // separation of distinct parts (crossings under bridges, over jumps and flat crossings are allowed)
        int skip = (int) (t.hw * 5 / t.spacing);
        boolean[] nearCross = new boolean[t.n];
        int crossings = 0;
        for (int i = 0; i < t.n; i++) {
            for (int j = i + skip; j < t.n; j++) {
                if (t.n - (j - i) < skip) continue;
                if (!segCross(t, i, j)) continue;
                if (Math.max(t.zMain[i], t.zMain[j]) > Track.DECK_CLEAR || t.gap[i] || t.gap[j]) continue;
                crossings++;
                System.out.println("   flat crossing at " + pct(t, i) + " / " + pct(t, j));
                int win = (int) ((t.hwAt(i) + t.hwAt(j)) * 2.2f / t.spacing) + 6;
                for (int k = -win; k <= win; k++) {
                    nearCross[t.wrap(i + k)] = true;
                    nearCross[t.wrap(j + k)] = true;
                }
            }
        }
        float minSep = Float.MAX_VALUE;
        int si = 0, sj = 0;
        for (int i = 0; i < t.n; i++) {
            for (int j = i + skip; j < t.n; j++) {
                if (t.n - (j - i) < skip) continue;
                if (Math.max(t.zMain[i], t.zMain[j]) > Track.DECK_CLEAR || t.gap[i] || t.gap[j]) continue;
                if (nearCross[i] && nearCross[j]) continue;
                float dd = M.len(t.px[i] - t.px[j], t.py[i] - t.py[j]) - t.hwAt(i) - t.hwAt(j);
                if (dd < minSep) {
                    minSep = dd;
                    si = i;
                    sj = j;
                }
            }
        }
        System.out.println("   min gap between road edges " + Math.round(minSep) + " between " + pct(t, si) + " and " + pct(t, sj));
        if (minSep < 2 * t.margin + 12) {
            System.out.println("   FAIL: track parts too close");
            ok = false;
        }
        for (int b = 0; b < t.branches.length; b++) {
            Track.Branch br = t.branches[b];
            Path p = br.path;
            float mainLen = br.span * t.spacing;
            System.out.println("   shortcut " + b + ": " + Math.round(p.length) + " vs main " + Math.round(mainLen) + " ("
                    + pct(t, br.from) + " -> " + pct(t, br.to) + ")");
            float pc = 0;
            for (int i = 1; i < p.n - 1; i++) pc = Math.max(pc, Math.abs(p.curv[i]));
            if (pc > 0 && 1f / pc < p.hw + t.margin + 10) {
                System.out.println("   FAIL: shortcut " + b + " too tight (r=" + Math.round(1f / pc) + ")");
                ok = false;
            }
            // shortcut interior must stay clear of unrelated parts of the main track
            for (int i = 4; i < p.n - 4; i++) {
                if (M.len(p.px[i] - p.px[0], p.py[i] - p.py[0]) < t.hw * 4f
                        || M.len(p.px[i] - p.px[p.n - 1], p.py[i] - p.py[p.n - 1]) < t.hw * 4f) continue;
                float best = 1e9f;
                int bi = 0;
                for (int j = 0; j < t.n; j++) {
                    int rel = t.wrap(j - br.from);
                    if (rel <= 16 || rel >= br.span - 16 && rel <= br.span + 12 || t.wrap(br.from - j) < 12) continue;
                    float dd = M.len(t.px[j] - p.px[i], t.py[j] - p.py[i]);
                    if (dd < best) {
                        best = dd;
                        bi = j;
                    }
                }
                if (best < t.hwAt(bi) + p.hw + 2 * t.margin + 12) {
                    System.out.println("   FAIL: shortcut " + b + " too close to main at " + pct(t, bi));
                    ok = false;
                    break;
                }
            }
        }
        for (int i = 0; i < t.n; i++) {
            float m = Math.min(Math.min(t.px[i], t.worldW - t.px[i]), Math.min(t.py[i], t.worldH - t.py[i]));
            if (m < t.hwAt(i) + t.margin + Track.WALL + 20) {
                System.out.println("   FAIL: too close to the border at " + pct(t, i) + " (" + Math.round(m) + ")");
                ok = false;
                break;
            }
        }
        for (int i = 0; i < t.obstacles.size(); i++) {
            Obstacle o = t.obstacles.get(i);
            if (o.mass > 0 || o.kind == Obstacle.PILLAR) continue;
            float dist;
            if (o.box) {
                dist = 1e9f;
                for (int a = 0; a <= 6; a++) {
                    for (int c = 0; c <= 6; c++) {
                        float qx = o.x - o.hw + o.hw * a / 3f, qy = o.y - o.hh + o.hh * c / 3f;
                        dist = Math.min(dist, t.wallDist(qx, qy));
                    }
                }
            } else {
                dist = t.wallDist(o.x, o.y) - o.extent();
            }
            if (dist < t.margin + 2) {
                int near = t.nearestGlobal(o.x, o.y);
                System.out.println("   FAIL: obstacle " + i + " kind " + o.kind + " inside the corridor (" + Math.round(dist)
                        + ") near " + pct(t, near));
                ok = false;
            }
        }
        for (int i = 0; i < t.pickupX.length; i++) {
            int s = t.surfaceAt(t.pickupX[i], t.pickupY[i]);
            if (s != Track.ROAD) {
                System.out.println("   FAIL: pickup " + i + " not on plain road (surface " + s + ")");
                ok = false;
            }
        }
        // the racing line must never cross deep water (except on bridges)
        for (int i = 0; i < t.n; i++) {
            if (t.zMain[i] > 2) continue;
            if (t.surfaceAt(t.px[i], t.py[i]) == Track.DEEP) {
                System.out.println("   FAIL: deep water on the road at " + pct(t, i));
                ok = false;
                break;
            }
        }
        float startC = t.maxCurvAhead(t.wrap(-24), 26);
        System.out.println("   start straightness: radius " + Math.round(1f / Math.max(startC, 1e-4f)));
        if (1f / Math.max(startC, 1e-4f) < 200) {
            System.out.println("   FAIL: start grid in a curve");
            ok = false;
        }
        return ok;
    }

    /** True if the main segments i..i+1 and j..j+1 intersect. */
    static boolean segCross(Track t, int i, int j) {
        int i2 = t.wrap(i + 1), j2 = t.wrap(j + 1);
        float ax = t.px[i], ay = t.py[i], bx = t.px[i2], by = t.py[i2];
        float cx = t.px[j], cy = t.py[j], dx = t.px[j2], dy = t.py[j2];
        float d = (bx - ax) * (dy - cy) - (by - ay) * (dx - cx);
        if (Math.abs(d) < 1e-6f) return false;
        float u = ((cx - ax) * (dy - cy) - (cy - ay) * (dx - cx)) / d;
        float v = ((cx - ax) * (by - ay) - (cy - ay) * (bx - ax)) / d;
        return u >= 0 && u <= 1 && v >= 0 && v <= 1;
    }

    static String pct(Track t, int i) {
        return Math.round(i * 1000f / t.n) / 10f + "% (" + Math.round(t.px[i]) + "," + Math.round(t.py[i]) + ")";
    }

    /** Top-down plan with markers every 5 %. */
    static void plan(Track t, File f) throws Exception {
        float s = 0.3f;
        J2DImage img = new J2DImage(Math.round(t.worldW * s), Math.round(t.worldH * s), true);
        Gfx g = img.graphics();
        g.setColor(0xFF2E4A26);
        g.fillRect(0, 0, t.worldW * s, t.worldH * s);
        g.scale(s, s);
        // zones
        for (int i = 0; i < t.zones.size(); i++) {
            TrackDef.Zone z = t.zones.get(i);
            int col;
            switch (z.type) {
                case Track.DEEP:
                    col = 0xFF1E5A8A;
                    break;
                case Track.WATER:
                    col = 0xFF5FA8D8;
                    break;
                case Track.MUD:
                    col = 0xFF5D4037;
                    break;
                case Track.SAND:
                    col = 0xFFE0C98F;
                    break;
                case Track.ICE:
                    col = 0xFF9CFF7A;
                    break;
                case Track.GRAVEL:
                    col = 0xFFB0A898;
                    break;
                default:
                    col = 0xFF888888;
            }
            g.save();
            g.translate(z.cx, z.cy);
            g.rotate(z.angle);
            g.setColor(col);
            g.fillOval(0, 0, z.rx, z.ry);
            g.restore();
        }
        g.setColor(0xFF9E9E9E);
        float[] quad = new float[8];
        for (int i = 0; i < t.n; i++) {
            int j = t.wrap(i + 1);
            float wi = t.hwAt(i) + 1, wj = t.hwAt(j) + 1;
            quad[0] = t.offX(i, -wi);
            quad[1] = t.offY(i, -wi);
            quad[2] = t.offX(j, -wj);
            quad[3] = t.offY(j, -wj);
            quad[4] = t.offX(j, wj);
            quad[5] = t.offY(j, wj);
            quad[6] = t.offX(i, wi);
            quad[7] = t.offY(i, wi);
            g.fillPoly(quad, 4);
        }
        for (int b = 0; b < t.branches.length; b++) {
            Path p = t.branches[b].path;
            float[] bp = new float[p.n * 2];
            for (int i = 0; i < p.n; i++) {
                bp[i * 2] = p.px[i];
                bp[i * 2 + 1] = p.py[i];
            }
            g.setColor(0xFFC8A060);
            g.setStrokeWidth(p.hw * 2);
            g.strokePoly(bp, p.n, false);
        }
        // bridges, tunnels
        for (int i = 0; i < t.n; i++) {
            if (t.zMain[i] > 1) {
                g.setColor(0xFFB07040);
                g.fillCircle(t.px[i], t.py[i], 20);
            }
            if (t.tunnelAt(i) >= 0) {
                g.setColor(0xFF303030);
                g.fillCircle(t.px[i], t.py[i], 24);
            }
        }
        for (int i = 0; i < t.ramps.length; i++) {
            g.setColor(0xFFFF9800);
            g.fillCircle(t.ramps[i].x + t.ramps[i].ux * t.ramps[i].len / 2, t.ramps[i].y + t.ramps[i].uy * t.ramps[i].len / 2, 26);
        }
        for (int i = 0; i < t.obstacles.size(); i++) {
            Obstacle o = t.obstacles.get(i);
            g.setColor(o.dynamic() ? 0xFFFFFFFF : 0xFF5D4037);
            if (o.box) g.fillRect(o.x - o.hw, o.y - o.hh, o.x + o.hw, o.y + o.hh);
            else g.fillCircle(o.x, o.y, o.r);
        }
        g.setStrokeWidth(4f);
        for (int b = 0; b < t.barriers.size(); b++) {
            float[] p = t.barriers.get(b).pts;
            g.setColor(0xFFE53935);
            g.strokePoly(p, p.length / 2, false);
        }
        for (int i = 0; i < t.critterSpawns.size(); i++) {
            float[] c = t.critterSpawns.get(i);
            g.setColor(0xFFFF00FF);
            g.fillCircle(c[1], c[2], 18);
        }
        g.setColor(0xFFFFFF00);
        for (int i = 0; i < t.pickupX.length; i++) g.fillCircle(t.pickupX[i], t.pickupY[i], 16);
        for (int p = 0; p < 20; p++) {
            int i = t.n * p / 20;
            g.setColor(0xFF000000);
            g.fillCircle(t.px[i], t.py[i], 30);
            g.setColor(0xFFFFFFFF);
            g.text(p * 5 + "", t.px[i], t.py[i] + 12, 34, Gfx.ALIGN_CENTER, true);
        }
        g.setColor(0xFFFFFFFF);
        for (int x = 0; x < t.worldW; x += 500) g.text(x + "", x + 4, 40, 30, Gfx.ALIGN_LEFT, false);
        for (int y = 500; y < t.worldH; y += 500) g.text(y + "", 4, y, 30, Gfx.ALIGN_LEFT, false);
        img.finishDrawing();
        ImageIO.write(img.image(), "png", f);
    }
}
