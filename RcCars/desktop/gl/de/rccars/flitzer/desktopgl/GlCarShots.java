package de.rccars.flitzer.desktopgl;

import de.rccars.flitzer.desktop.CarShots;
import de.rccars.flitzer.desktop.DesktopPlatform;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/** The car sheet of {@link CarShots} with the OpenGL models. */
public final class GlCarShots {
    private GlCarShots() {
    }

    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : "build/glshots/cars.png");
        out.getParentFile().mkdirs();
        float cell = args.length > 1 ? Float.parseFloat(args[1]) : 190, q = cell / 190f * 2.6f;
        int cols = 9;
        GlHarness h = new GlHarness();
        int[] sz = CarShots.size(cols, cell);
        long t0 = System.nanoTime();
        h.begin(sz[0], sz[1]);
        CarShots.draw(h.gfx(), new DesktopPlatform(null), cols, cell, q);
        BufferedImage img = h.end();
        System.out.println("rendered in " + (System.nanoTime() - t0) / 1000000 + " ms");
        ImageIO.write(img, "png", out);
        System.out.println("saved " + out);
    }
}
