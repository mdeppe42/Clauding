package de.rccars.flitzer.core;

import de.rccars.flitzer.core.gl.Gl;
import de.rccars.flitzer.core.gl.GlGfx;
import de.rccars.flitzer.core.gl.GlMesh;
import de.rccars.flitzer.core.gl.GlProgram;
import de.rccars.flitzer.desktopgl.GlHarness;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;

/** Test sheets of the 3D obstacle models on a plain lawn, lit like a sunny track. */
public final class PropGallery {
    private PropGallery() {
    }

    private static Obstacle make(int kind, int v) {
        float x = v * 0.37f, y = 0;
        switch (kind) {
            case Obstacle.LOG: return Obstacle.box(kind, x, y, 30, 8, 0);
            case Obstacle.FENCE: return Obstacle.box(kind, x, y, 40, 3, 0);
            case Obstacle.HAY: return Obstacle.box(kind, x, y, 18, 12, 0);
            case Obstacle.CRATE: return Obstacle.box(kind, x, y, 14, 14, 0);
            case Obstacle.BARRICADE: return Obstacle.box(kind, x, y, 30, 4, 0);
            case Obstacle.BRICKS: return Obstacle.box(kind, x, y, 16, 12, 0);
            case Obstacle.EXCAVATOR: return Obstacle.box(kind, x, y, 60, 30, 0);
            case Obstacle.CONTAINER: return Obstacle.box(kind, x, y, 60, 22, 0);
            case Obstacle.PIPES: return Obstacle.box(kind, x, y, 40, 18, 0);
            case Obstacle.TRACTOR: return Obstacle.box(kind, x, y, 45, 22, 0);
            case Obstacle.TROUGH: return Obstacle.box(kind, x, y, 26, 10, 0);
            case Obstacle.BARN: return Obstacle.box(kind, x, y, 90, 60, 0);
            case Obstacle.DOGHOUSE: return Obstacle.box(kind, x, y, 24, 20, 0);
            case Obstacle.SHED: return Obstacle.box(kind, x, y, 50, 40, 0);
            case Obstacle.HEDGE: return Obstacle.box(kind, x, y, 50, 12, 0);
            case Obstacle.CHAIR: return Obstacle.box(kind, x, y, 12, 12, 0);
            case Obstacle.GOLFBLOCK: return Obstacle.box(kind, x, y, 30, 10, 0);
            case Obstacle.BENCH: return Obstacle.box(kind, x, y, 30, 8, 0);
            case Obstacle.GRAVE: return Obstacle.box(kind, x, y, 14, 5, 0);
            case Obstacle.TOMB: return Obstacle.box(kind, x, y, 30, 16, 0);
            case Obstacle.IRONFENCE: return Obstacle.box(kind, x, y, 40, 2, 0);
            case Obstacle.GRANDSTAND: return Obstacle.box(kind, x, y, 120, 50, 0);
            case Obstacle.BILLBOARD: return Obstacle.box(kind, x, y, 60, 4, 0);
            default:
                break;
        }
        float r;
        switch (kind) {
            case Obstacle.ROCK: r = 16; break;
            case Obstacle.BUSH: r = 16; break;
            case Obstacle.TREE: r = 17; break;
            case Obstacle.WILLOW: r = 16; break;
            case Obstacle.DEADTREE: r = 14; break;
            case Obstacle.STUMP: r = 12; break;
            case Obstacle.HAYROLL: r = 18; break;
            case Obstacle.BARREL: r = 10; break;
            case Obstacle.CONE: r = 9; break;
            case Obstacle.BALL: r = 10; break;
            case Obstacle.GOLFBALL: r = 5; break;
            case Obstacle.REEDS: r = 18; break;
            case Obstacle.MIXER: r = 40; break;
            case Obstacle.CRANE: r = 30; break;
            case Obstacle.SIGN: r = 6; break;
            case Obstacle.SCARECROW: r = 8; break;
            case Obstacle.MILKCAN: r = 7; break;
            case Obstacle.WELL: r = 20; break;
            case Obstacle.GNOME: r = 9; break;
            case Obstacle.POT: r = 12; break;
            case Obstacle.BIRDBATH: r = 14; break;
            case Obstacle.GRILL: r = 14; break;
            case Obstacle.POOL: r = 40; break;
            case Obstacle.TABLE_LEG: r = 7; break;
            case Obstacle.FLAG: r = 4; break;
            case Obstacle.LIGHTHOUSE: r = 20; break;
            case Obstacle.CROSS: r = 6; break;
            case Obstacle.OBELISK: r = 10; break;
            case Obstacle.PUMPKIN: r = 12; break;
            case Obstacle.LANTERN: r = 5; break;
            case Obstacle.PILLAR: r = 10; break;
            case Obstacle.TIRESTACK: r = 14; break;
            case Obstacle.FLOODLIGHT: r = 8; break;
            case Obstacle.MERMAID: r = 24; break;
            default: r = 12; break;
        }
        return Obstacle.circle(kind, x, y, r, kind == Obstacle.TIRESTACK ? 0xFFE53935 : 0);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "build/props");
        dir.mkdirs();
        int w = 1600, h = 900;
        int[][] pages = {
                {Obstacle.ROCK, Obstacle.BUSH, Obstacle.TREE, Obstacle.STUMP, Obstacle.LOG, Obstacle.FENCE, Obstacle.HAY, Obstacle.HAYROLL,
                        Obstacle.BARREL, Obstacle.CONE},
                {Obstacle.BALL, Obstacle.CRATE, Obstacle.REEDS, Obstacle.WILLOW, Obstacle.BARRICADE, Obstacle.BRICKS, Obstacle.GOLFBALL,
                        Obstacle.SIGN, Obstacle.MILKCAN},
                {Obstacle.EXCAVATOR, Obstacle.MIXER, Obstacle.CONTAINER, Obstacle.PIPES, Obstacle.TRACTOR},
                {Obstacle.CRANE, Obstacle.BARN, Obstacle.TROUGH, Obstacle.SCARECROW, Obstacle.WELL},
                {Obstacle.GNOME, Obstacle.DOGHOUSE, Obstacle.POT, Obstacle.BIRDBATH, Obstacle.SHED, Obstacle.HEDGE, Obstacle.GRILL,
                        Obstacle.POOL, Obstacle.CHAIR, Obstacle.TABLE_LEG},
                {Obstacle.FLAG, Obstacle.GOLFBLOCK, Obstacle.BENCH, Obstacle.LIGHTHOUSE, Obstacle.GRAVE, Obstacle.CROSS, Obstacle.OBELISK,
                        Obstacle.TOMB, Obstacle.IRONFENCE, Obstacle.PUMPKIN, Obstacle.LANTERN},
                {Obstacle.DEADTREE, Obstacle.PILLAR, Obstacle.TIRESTACK, Obstacle.FLOODLIGHT, Obstacle.GRANDSTAND, Obstacle.BILLBOARD,
                        Obstacle.MERMAID},
        };
        GlHarness hs = new GlHarness();
        for (int pg = 0; pg < pages.length; pg++) {
            // lay the models out in rows
            ArrayList<Obstacle> list = new ArrayList<Obstacle>();
            float cx = 0, cy = 0, rowH = 0, maxW = 440, x0 = 1e9f, x1 = -1e9f, y0 = 1e9f, y1 = -1e9f;
            Mesh3 mb = new Mesh3();
            for (int k = 0; k < pages[pg].length; k++) {
                Obstacle o = make(pages[pg][k], k);
                float ew = Math.max(PropPainter.visualRadius(o), o.box ? o.hw : o.r) + 14;
                float eh = Math.max(PropPainter.visualRadius(o) * 0.8f, o.box ? o.hh : o.r) + 22;
                if (cx + 2 * ew > maxW && cx > 0) {
                    cx = 0;
                    cy += rowH;
                    rowH = 0;
                }
                float px = cx + ew, py = cy + eh;
                Obj3.build(mb, o, px, py);
                list.add(o);
                cx += 2 * ew;
                rowH = Math.max(rowH, 2 * eh);
                x0 = Math.min(x0, px - ew);
                x1 = Math.max(x1, px + ew);
                y0 = Math.min(y0, py - eh);
                y1 = Math.max(y1, py + eh);
            }
            Mesh3 lawn = new Mesh3();
            lawn.paint(0xFF5E8F3A, Mesh3.MATTE, 0.05f);
            lawn.jitter(0.06f);
            for (float gx = -800; gx < 1600; gx += 20) {
                for (float gy = -800; gy < 1400; gy += 20) lawn.face(gx, gy, 0, gx + 20, gy, 0, gx + 20, gy + 20, 0, gx, gy + 20, 0);
            }
            GlMesh props = mb.build(), ground = lawn.build();
            GlGfx g = hs.gfx();
            hs.begin(w, h);
            Gl gl = g.gl;
            Scene3 s = new Scene3();
            s.lx = Proj.LX;
            s.ly = Proj.LY;
            s.lz = Proj.LZ;
            Scene3.rgb(Proj.sunColor, 0.55f, s.sun);
            Scene3.rgb(0xFFF2F6FF, 0.53f, s.sky);
            Scene3.rgb(0xFFD8D2C0, 0.53f * 0.85f, s.bounce);
            Scene3.rgb(0xFFDCE8F2, 1f, s.fog);
            s.fog[3] = 0.1f;
            s.shadowStrength = Proj.shadowStrength;
            s.shadowMode = 2;
            s.shadowSize = 2048;
            float vh = Math.max((y1 - y0) * Proj.K + 200, (x1 - x0) / (w / (float) h) + 30);
            s.camera((x0 + x1) / 2, (y0 + y1) / 2 - 40, vh, w / (float) h);
            s.programs(g);
            s.fitShadow(200f);
            if (s.beginShadow(g)) {
                GlProgram dp = s.depthProgram();
                Scene3.draw(g, dp, props, null);
                s.endShadow(g);
            }
            gl.clearColor(0.8f, 0.85f, 0.9f, 1f);
            gl.clearDepthf(1f);
            gl.clear(Gl.COLOR_BUFFER_BIT | Gl.DEPTH_BUFFER_BIT);
            gl.enable(Gl.DEPTH_TEST);
            gl.depthFunc(Gl.LEQUAL);
            gl.depthMask(true);
            gl.disable(Gl.BLEND);
            GlProgram mp = s.beginMeshes(g);
            Scene3.draw(g, mp, ground, null);
            Scene3.draw(g, mp, props, null);
            gl.bindVertexArray(0);
            gl.disable(Gl.CULL_FACE);
            gl.disable(Gl.DEPTH_TEST);
            g.resetState();
            BufferedImage img = hs.end();
            File f = new File(dir, "props" + pg + ".png");
            ImageIO.write(img, "png", f);
            System.out.println("saved " + f + "  verts " + mb.vertexCount());
        }
    }
}
