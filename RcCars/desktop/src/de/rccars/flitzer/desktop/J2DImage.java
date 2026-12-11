package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.GImage;
import de.rccars.flitzer.core.Gfx;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** BufferedImage backed {@link GImage}. */
public final class J2DImage implements GImage {
    final BufferedImage image;
    private Graphics2D g2;
    private volatile int version;

    public J2DImage(int w, int h, boolean opaque) {
        image = new BufferedImage(w, h, opaque ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB);
    }

    public BufferedImage image() {
        return image;
    }

    @Override
    public int width() {
        return image.getWidth();
    }

    @Override
    public int height() {
        return image.getHeight();
    }

    @Override
    public Gfx graphics() {
        if (g2 != null) g2.dispose();
        version++;
        g2 = image.createGraphics();
        return new J2DGfx(g2, image.getWidth(), image.getHeight());
    }

    @Override
    public void setPixels(int[] argb, int x, int y, int w, int h) {
        image.setRGB(x, y, w, h, argb, 0, w);
        version++;
    }

    @Override
    public void getPixels(int[] argb, int x, int y, int w, int h) {
        image.getRGB(x, y, w, h, argb, 0, w);
    }

    @Override
    public void finishDrawing() {
        if (g2 != null) {
            g2.dispose();
            g2 = null;
        }
        version++;
    }

    @Override
    public int version() {
        return version;
    }

    @Override
    public void dispose() {
        finishDrawing();
    }
}
