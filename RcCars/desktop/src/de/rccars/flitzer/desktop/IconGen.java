package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.CarRenderer;
import de.rccars.flitzer.core.G3;
import de.rccars.flitzer.core.CarSpec;
import de.rccars.flitzer.core.Gfx;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Renders the launcher icon with the game's own car painter:
 * a legacy rounded icon (ic_launcher.png) and the two layers of an adaptive icon
 * (ic_launcher_background.png / ic_launcher_foreground.png, used from Android 8 on).
 * All artwork is designed in a 0..100 square.
 */
public final class IconGen {
    private static final String[] DIRS = {"mipmap-mdpi", "mipmap-hdpi", "mipmap-xhdpi", "mipmap-xxhdpi", "mipmap-xxxhdpi"};
    private static final float[] DENSITY = {1f, 1.5f, 2f, 3f, 4f};

    public static void main(String[] args) throws Exception {
        File res = new File(args.length > 0 ? args[0] : "app/src/main/res");
        for (int i = 0; i < DIRS.length; i++) {
            File d = new File(res, DIRS[i]);
            d.mkdirs();
            int legacy = Math.round(48 * DENSITY[i]);
            int layer = Math.round(108 * DENSITY[i]);
            ImageIO.write(legacy(legacy), "png", new File(d, "ic_launcher.png"));
            ImageIO.write(layer(layer, true), "png", new File(d, "ic_launcher_background.png"));
            ImageIO.write(layer(layer, false), "png", new File(d, "ic_launcher_foreground.png"));
        }
        File big = new File(args.length > 1 ? args[1] : "build/icon512.png");
        if (big.getParentFile() != null) big.getParentFile().mkdirs();
        ImageIO.write(legacy(512), "png", big);
    }

    /** Full-bleed art masked to a rounded square. */
    static BufferedImage legacy(int size) {
        J2DImage art = new J2DImage(size, size, false);
        Gfx g = art.graphics();
        g.scale(size / 100f, size / 100f);
        background(g);
        foreground(g);
        art.finishDrawing();

        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = out.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(Color.WHITE);
        float inset = size * 0.04f, side = size - 2 * inset, arc = size * 0.42f;
        g2.fill(new RoundRectangle2D.Float(inset, inset, side, side, arc, arc));
        g2.setComposite(AlphaComposite.SrcIn);
        g2.drawImage(art.image(), 0, 0, null);
        g2.dispose();
        return out;
    }

    /**
     * One adaptive icon layer (108dp). The launcher shows roughly the middle 72dp,
     * so the 0..100 design square is mapped onto that viewport.
     */
    static BufferedImage layer(int size, boolean back) {
        J2DImage img = new J2DImage(size, size, false);
        Gfx g = img.graphics();
        float dp = size / 108f;
        g.translate(18 * dp, 18 * dp);
        g.scale(0.72f * dp, 0.72f * dp);
        if (back) background(g);
        else foreground(g);
        img.finishDrawing();
        return img.image();
    }

    private static void background(Gfx g) {
        g.setColor(0xFF1E6FD9);
        g.fillRect(-40, -40, 140, 140);
        g.setColor(0xFF1559B8);
        g.fillRect(-40, 72, 140, 140);
    }

    private static void foreground(Gfx g) {
        // asphalt band with a checkered finish line
        g.save();
        g.translate(50, 56);
        g.rotate(-0.45f);
        g.setColor(0x33000000);
        g.fillRect(-90, -15, 90, 21);
        g.setColor(0xFF424750);
        g.fillRect(-90, -17, 90, 17);
        g.setColor(0xFFFFFFFF);
        g.fillRect(-90, -17, 90, -14.5f);
        g.fillRect(-90, 14.5f, 90, 17);
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 6; c++) {
                g.setColor(((r + c) & 1) == 0 ? 0xFFFFFFFF : 0xFF111111);
                float x = 22 + r * 4.8f, y = -14.5f + c * 4.84f;
                g.fillRect(x, y, x + 4.8f, y + 4.84f);
            }
        }
        g.restore();
        // the car, kept inside the safe zone
        g.save();
        g.translate(50, 56);
        g.rotate(-0.45f);
        g.translate(-5, 0);
        g.rotate(0.45f);
        g.scale(0.92f, 0.92f);
        CarSpec cs = CarSpec.ALL[0];
        G3.shadowRot(g, 3, 5, -0.45f, cs.length * 0.62f, cs.width * 0.75f, 0.5f);
        CarRenderer.draw(g, cs.style, cs.length, cs.width, 0xFFE53935, 0, 2, 0, -0.45f, 0, 0, 0.25f, 0.3f, true);
        g.restore();
    }
}
