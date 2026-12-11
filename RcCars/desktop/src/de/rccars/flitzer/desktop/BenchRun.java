package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.Game;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Runs the in-game performance test on the desktop in real time: Java2D draws the 2D run, the OpenGL
 * harness (-Dgl=1, LWJGL on the class path) the 3D run. Saves a picture every few seconds, the
 * results page and the results text. Arguments: outDir [width height]
 */
public final class BenchRun {
    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "build/bench");
        dir.mkdirs();
        int w = args.length > 2 ? Integer.parseInt(args[1]) : 1280;
        int h = args.length > 2 ? Integer.parseInt(args[2]) : 576;
        DesktopPlatform pf = new DesktopPlatform(null);
        FrameRenderer gl = System.getProperty("gl") != null ? FrameRenderer.openGl() : null;
        pf.switchable = gl != null;
        pf.gl3d = 0;
        pf.shareFile = new File(dir, "ergebnis.txt");
        Game game = new Game(pf);
        game.resize(w, h);
        game.update(1f / 60f);
        draw(game, pf, gl, w, h);
        game.startBenchmark();
        long t0 = System.nanoTime(), last = t0;
        float nextShot = 0;
        int shot = 0;
        while (!game.benchmarkDone()) {
            // the platform's view switch: the 2D picture is drawn without the OpenGL context
            if (pf.gl3d == 0 && game.usesGl()) game.glLost();
            long now = System.nanoTime();
            game.update((now - last) / 1e9f);
            last = now;
            BufferedImage frame = draw(game, pf, gl, w, h);
            float el = (now - t0) / 1e9f;
            if (el >= nextShot) {
                ImageIO.write(frame, "png", new File(dir, String.format("run_%03d.png", shot++)));
                nextShot += 4f;
            }
            if (el > 900) {
                System.err.println("benchmark did not finish");
                break;
            }
        }
        for (int i = 0; i < 3; i++) {
            game.update(1f / 60f);
            draw(game, pf, gl, w, h);
        }
        ImageIO.write(draw(game, pf, gl, w, h), "png", new File(dir, "ergebnis.png"));
        pf.share("RC Flitzer – Leistungstest", game.benchmarkText());
        System.out.println(game.benchmarkText());
        System.exit(0);
    }

    private static BufferedImage draw(Game game, DesktopPlatform pf, FrameRenderer gl, int w, int h) {
        if (pf.gl3d == 1 && gl != null) return gl.render(game, w, h);
        J2DImage f = new J2DImage(w, h, true);
        game.render(f.graphics(), w, h);
        f.finishDrawing();
        return f.image();
    }
}
