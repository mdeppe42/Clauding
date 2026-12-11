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

/** Test sheets of the 3D critter models in typical poses, on a plain lawn. */
public final class CritGallery {
    private CritGallery() {
    }

    private static Critter crit(int type, float x, float y, float ang) {
        return new Critter(type, x, y, ang, 50, 2.6f, 7);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "build/crits");
        dir.mkdirs();
        int w = 1600, h = 900;
        float time = 1.3f;
        GlHarness hs = new GlHarness();
        for (int pg = 0; pg < 3; pg++) {
            ArrayList<Critter> list = new ArrayList<Critter>();
            float vh;
            if (pg == 0) {
                vh = 210;
                float[] xs = {0, 50, 100, 150, 200, 250, 300, 0, 50, 100, 150, 200, 250, 300};
                int[] types = {Critter.FROG, Critter.FROG, Critter.CHICKEN, Critter.CHICKEN, Critter.MOLE, Critter.HAND, Critter.DOG,
                        Critter.BIRD, Critter.BIRD, Critter.BAT, Critter.DUCK, Critter.DUCK, Critter.GOLFBALL, Critter.DOG};
                for (int i = 0; i < types.length; i++) {
                    float y = i < 7 ? 0 : 90;
                    Critter c = crit(types[i], xs[i], y, 0);
                    c.a = i % 3 == 0 ? 0.4f : (i % 3 == 1 ? 2.2f : 1.2f);
                    switch (i) {
                        case 1:
                            c.z = 10;
                            c.state = 1;
                            break;
                        case 3:
                            c.state = 2;
                            break;
                        case 4:
                        case 5:
                            c.val = 1;
                            c.t = 0.3f;
                            break;
                        case 6:
                            c.state = 1;
                            c.x += 20;
                            break;
                        case 8:
                            c.state = 1;
                            c.z = 14;
                            break;
                        case 9:
                            c.z = 26;
                            break;
                        case 11:
                            c.phase = 0.15f;
                            break;
                        case 12:
                            c.val = 0.8f;
                            break;
                        default:
                            break;
                    }
                    if (types[i] == Critter.DUCK && i == 10) c.phase = 0.0f;
                    list.add(c);
                }
            } else if (pg == 1) {
                vh = 300;
                float ang = M.PI * 0.5f;
                Critter sw = crit(Critter.SWING, 0, 0, ang);
                sw.val = 0.6f;
                float off = 50 * sw.val;
                sw.x = sw.hx + sw.ax * off;
                sw.y = sw.hy + sw.ay * off;
                sw.z = 8 + 8 * (1 - Math.abs(sw.val));
                list.add(sw);
                Critter wr = crit(Critter.WRECKER, 150, 0, ang);
                wr.val = -0.4f;
                off = 50 * wr.val;
                wr.x = wr.hx + wr.ax * off;
                wr.y = wr.hy + wr.ay * off;
                wr.z = 6 + 10 * (1 - Math.abs(wr.val));
                list.add(wr);
                Critter sc = crit(Critter.SCYTHE, 290, 0, ang);
                sc.val = 0.5f;
                off = 50 * sc.val;
                sc.x = sc.hx + sc.ax * off;
                sc.y = sc.hy + sc.ay * off;
                sc.z = 8 + 8 * (1 - Math.abs(sc.val));
                list.add(sc);
                Critter ro = crit(Critter.ROLLER, 0, 130, 0.3f);
                ro.val = 1.2f;
                list.add(ro);
                Critter p1 = crit(Critter.PIT, 140, 140, 0);
                p1.state = 2;
                p1.val = 1;
                list.add(p1);
                Critter p2 = crit(Critter.PIT, 140, 210, 0);
                list.add(p2);
                Critter gh = crit(Critter.GHOST, 300, 150, 0);
                gh.z = 26;
                gh.alpha = 0.85f;
                gh.a = 0.3f;
                list.add(gh);
            } else {
                vh = 330;
                Critter cat = crit(Critter.CAT, 0, 0, 0);
                cat.a = M.PI * 0.5f;
                cat.rdx = 0;
                cat.rdy = 1;
                cat.catLook = 0.35f;
                list.add(cat);
                Critter cat2 = crit(Critter.CAT, 190, -10, 0);
                cat2.a = M.PI * 0.35f;
                cat2.rdx = M.cos(cat2.a);
                cat2.rdy = M.sin(cat2.a);
                cat2.state = 1;
                cat2.val = 0.8f;
                cat2.pawSide = 1;
                float sx = -M.sin(cat2.a), sy = M.cos(cat2.a);
                cat2.pawX = cat2.hx + cat2.rdx * 85 + sx * 18;
                cat2.pawY = cat2.hy + cat2.rdy * 85 + sy * 18;
                cat2.pawZ = 14;
                list.add(cat2);
                Critter wm = crit(Critter.WINDMILL, 380, 40, M.PI * 0.5f);
                wm.phase = 0.4f;
                list.add(wm);
            }
            float x0 = 1e9f, x1 = -1e9f, y0 = 1e9f, y1 = -1e9f;
            for (int i = 0; i < list.size(); i++) {
                Critter c = list.get(i);
                x0 = Math.min(x0, c.hx - 40);
                x1 = Math.max(x1, c.hx + 40);
                y0 = Math.min(y0, c.hy - 40);
                y1 = Math.max(y1, c.hy + 40);
            }
            Mesh3 lawn = new Mesh3();
            lawn.paint(0xFF5E8F3A, Mesh3.MATTE, 0.05f);
            lawn.jitter(0.06f);
            for (float gx = -600; gx < 1200; gx += 20) {
                for (float gy = -600; gy < 900; gy += 20) lawn.face(gx, gy, 0, gx + 20, gy, 0, gx + 20, gy + 20, 0, gx, gy + 20, 0);
            }
            GlMesh ground = lawn.build();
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
            s.camera((x0 + x1) / 2, (y0 + y1) / 2 + 10, Math.max(vh, (x1 - x0) / (w / (float) h) + 40), w / (float) h);
            s.programs(g);
            s.fitShadow(200f);
            Crit3 c3 = new Crit3();
            if (s.beginShadow(g)) {
                GlProgram dp = s.depthProgram();
                for (int i = 0; i < list.size(); i++) c3.draw(g, dp, list.get(i), time, Crit3.SHADOW);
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
            for (int i = 0; i < list.size(); i++) c3.draw(g, mp, list.get(i), time, Crit3.SOLID);
            gl.enable(Gl.BLEND);
            gl.blendFunc(Gl.ONE, Gl.ONE_MINUS_SRC_ALPHA);
            for (int i = 0; i < list.size(); i++) c3.draw(g, mp, list.get(i), time, Crit3.GHOSTS);
            gl.disable(Gl.BLEND);
            gl.bindVertexArray(0);
            gl.disable(Gl.CULL_FACE);
            gl.disable(Gl.DEPTH_TEST);
            g.resetState();
            BufferedImage img = hs.end();
            File f = new File(dir, "crits" + pg + ".png");
            ImageIO.write(img, "png", f);
            System.out.println("saved " + f);
        }
    }
}
