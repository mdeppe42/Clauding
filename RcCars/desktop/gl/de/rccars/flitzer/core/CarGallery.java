package de.rccars.flitzer.core;

import de.rccars.flitzer.core.gl.Gl;
import de.rccars.flitzer.core.gl.GlGfx;
import de.rccars.flitzer.core.gl.GlMesh;
import de.rccars.flitzer.core.gl.GlProgram;
import de.rccars.flitzer.core.gl.Mat4;
import de.rccars.flitzer.desktopgl.GlHarness;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/** Test sheet of the 3D cars: clean, muddy and wet (rows), the four models (columns). */
public final class CarGallery {
    private CarGallery() {
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "build/cars");
        dir.mkdirs();
        int w = 1600, h = 1000;
        GlHarness hs = new GlHarness();
        Mesh3 lot = new Mesh3();
        lot.paint(0xFF8E8A82, Mesh3.MATTE, 0.05f);
        lot.jitter(0.05f);
        for (float gx = -200; gx < 500; gx += 20) {
            for (float gy = -200; gy < 400; gy += 20) lot.face(gx, gy, 0, gx + 20, gy, 0, gx + 20, gy + 20, 0, gx, gy + 20, 0);
        }
        GlMesh ground = lot.build();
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
        s.fog[3] = 0.05f;
        s.shadowStrength = Proj.shadowStrength;
        s.shadowMode = 2;
        s.shadowSize = 2048;
        s.camera(135, 100, 260, w / (float) h);
        s.programs(g);
        s.fitShadow(200f);
        float[] m = new float[16];
        int n = CarSpec.ALL.length;
        CarModel[] models = new CarModel[n];
        for (int i = 0; i < n; i++) {
            CarSpec sp = CarSpec.ALL[i];
            models[i] = CarModel.get(sp.style, sp.length, sp.width, CarSpec.COLORS[i * 2 % CarSpec.COLORS.length], null, i + 3);
        }
        if (s.beginShadow(g)) {
            GlProgram dp = s.depthProgram();
            for (int row = 0; row < 3; row++) {
                for (int i = 0; i < n; i++) {
                    place(m, i, row);
                    Car3D.drawDepth(g, dp, models[i], m, 0.25f, 1.1f);
                }
            }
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
        for (int row = 0; row < 3; row++) {
            for (int i = 0; i < n; i++) {
                place(m, i, row);
                Car3D.dirt = row == 1 ? 1f : 0f;
                Car3D.draw(g, models[i], m, s.vp, s.eyeX, s.eyeY, s.eyeZ, 0, 0, 1f, 0.25f, 1.1f, 0f, 0f, 1f, row == 2 ? 1f : 0f, s);
            }
        }
        Car3D.dirt = 0f;
        gl.bindVertexArray(0);
        gl.disable(Gl.CULL_FACE);
        gl.disable(Gl.DEPTH_TEST);
        g.resetState();
        BufferedImage img = hs.end();
        File f = new File(dir, "cars.png");
        ImageIO.write(img, "png", f);
        System.out.println("saved " + f);
        System.exit(0);
    }

    private static void place(float[] m, int i, int row) {
        Mat4.identity(m);
        Mat4.translate(m, i * 90f, row * 75f, 0f);
        Mat4.rotate(m, -0.5f + 0.15f * i, 0, 0, 1);
    }
}
