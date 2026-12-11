package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.CarSpec;
import de.rccars.flitzer.core.CarSprites;
import de.rccars.flitzer.core.Design;
import de.rccars.flitzer.core.Gfx;
import de.rccars.flitzer.core.M;
import de.rccars.flitzer.core.Proj;

import javax.imageio.ImageIO;
import java.io.File;

/** Renders a sheet of the pre-rendered cars: every model at several angles and every paint pattern. */
public final class CarShots {
    private CarShots() {
    }

    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : "build/shots/cars.png");
        out.getParentFile().mkdirs();
        DesktopPlatform p = new DesktopPlatform(null);
        int cars = CarSpec.ALL.length;
        int cols = 9, rows = cars + 1;
        float cell = 190, q = 2.6f;
        J2DImage sheet = new J2DImage((int) (cols * cell), (int) (rows * cell), true);
        Gfx g = sheet.graphics();
        long t0 = System.nanoTime();
        draw(g, p, cols, cell, q);
        System.out.println("baked in " + (System.nanoTime() - t0) / 1000000 + " ms");
        sheet.finishDrawing();
        ImageIO.write(sheet.image(), "png", out);
        System.out.println("saved " + out);
    }

    /** Sheet size in pixels for the given columns and cell size. */
    public static int[] size(int cols, float cell) {
        return new int[]{(int) (cols * cell), (int) ((CarSpec.ALL.length + 1) * cell)};
    }

    /** Draws the sheet into g (Java2D sprites or the OpenGL models). */
    public static void draw(Gfx g, de.rccars.flitzer.core.Platform p, int cols, float cell, float q) {
        int cars = CarSpec.ALL.length;
        int rows = cars + 1;
        g.linearGradient(0, 0, 0xFF9CB27A, 0, rows * cell, 0xFF6F8A52);
        g.fillRect(0, 0, cols * cell, rows * cell);
        Proj.setSun(0, false);
        for (int r = 0; r < cars; r++) {
            CarSpec cs = CarSpec.ALL[r];
            for (int c = 0; c < cols; c++) {
                Design d = Design.defaults(r);
                d.pattern = c;
                d.accent = new int[]{0, 0, 4, 0, 1, 4, 6, 0, 0}[c];
                d.number = 3 + c * 9;
                d.tires = c % 4;
                d.rims = c % 6;
                d.spoiler = c % 4;
                d.antenna = c % Design.ANTENNAS.length;
                d.helmet = (c * 5) % 16;
                if (c == Design.P_PAINT) {
                    for (int y = 0; y < Design.GH; y++)
                        for (int x = 0; x < Design.GW; x++)
                            d.paint[y * Design.GW + x] = (byte) (((x / 3 + y / 3) & 1) == 0 ? 1 + ((x + y) % 16) : 0);
                }
                d.touch();
                int color = CarSpec.COLORS[(c + r * 3) % CarSpec.COLORS.length];
                CarSprites sp = CarSprites.get(p, cs.style, cs.length, cs.width, color, d, 0, 48, q, 2, r == cars - 1 && c > 5, false);
                g.save();
                g.translate(c * cell + cell / 2, r * cell + cell * 0.62f);
                g.scale(q, q);
                float a = -0.5f - c * 0.62f;
                sp.drawStill(g, a, 0.3f, 0f, c);
                g.restore();
            }
        }
        // the standard look of the opponents (number, sticker), with mud
        for (int c = 0; c < cols; c++) {
            CarSpec cs = CarSpec.ALL[c % cars];
            CarSprites sp = CarSprites.get(p, cs.style, cs.length, cs.width, CarSpec.COLORS[c % CarSpec.COLORS.length], null,
                    c + 1, 48, q, 2, false, true);
            g.save();
            g.translate(c * cell + cell / 2, cars * cell + cell * 0.62f);
            g.scale(q, q);
            float a = M.PI * 0.25f + c * 0.7f;
            if (g.gl() != null) sp.drawStill(g, a, 0f, 0f, c);
            else sp.drawBody(g, 0, 0, 0, a, 0, 0, c / (float) (cols - 1), true);
            g.restore();
        }
    }
}
