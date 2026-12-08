package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.Game;
import de.rccars.flitzer.core.Items;
import de.rccars.flitzer.core.Race;

import javax.imageio.ImageIO;
import java.io.File;

/** Drives the real game headlessly and saves screenshots of menu, race, pause and results. */
public final class Screens {
    private final Game game;
    private final int w, h;
    private final File dir;
    private J2DImage frame;

    private Screens(int w, int h, File dir) {
        this.w = w;
        this.h = h;
        this.dir = dir;
        game = new Game(new DesktopPlatform(null));
        game.resize(w, h);
    }

    private void frames(int n) {
        for (int i = 0; i < n; i++) game.update(1f / 60f);
        render();
    }

    private void render() {
        frame = new J2DImage(w, h, true);
        game.render(frame.graphics(), w, h);
        frame.finishDrawing();
    }

    private void shot(String name) throws Exception {
        render();
        ImageIO.write(frame.image(), "png", new File(dir, name));
        System.out.println("saved " + name);
    }

    /** Taps a point given in virtual coordinates. */
    private void tap(float vx, float vy) {
        float s = game.scale();
        render();
        game.touchDown(0, vx * s, vy * s);
        game.touchUp(0, vx * s, vy * s);
    }

    private void seconds(float s) {
        int n = Math.round(s * 60);
        for (int i = 0; i < n; i++) game.update(1f / 60f);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "build/shots");
        dir.mkdirs();
        int w = args.length > 1 ? Integer.parseInt(args[1]) : 2400;
        int h = args.length > 2 ? Integer.parseInt(args[2]) : 1080;
        Screens s = new Screens(w, h, dir);
        s.run(args.length > 3 && args[3].equals("all"));
    }

    private void waitLoading() throws InterruptedException {
        long t0 = System.nanoTime();
        while (game.isLoading()) {
            Thread.sleep(10);
            game.update(1f / 60f);
        }
        System.out.println("loading " + (System.nanoTime() - t0) / 1000000 + " ms");
    }

    private void waitThumbs() throws InterruptedException {
        while (!game.thumbsReady()) {
            Thread.sleep(10);
            game.update(1f / 60f);
        }
    }

    private void run(boolean allTracks) throws Exception {
        float vw = game.virtualWidth(), cx = vw / 2;
        frames(1);
        waitThumbs();
        shot("01_menu.png");
        tap(cx, 666); // START
        frames(2);
        shot("01b_loading.png");
        waitLoading();
        frames(2);
        Race r = game.race();
        r.autopilot = true;
        seconds(1.2f);
        shot("02_countdown.png");
        seconds(9f);
        shot("03_race.png");
        // power-ups
        r.player.item = Items.LIGHTNING;
        r.player.itemSpin = 0;
        r.player.aiItemWait = 99;
        seconds(0.5f);
        shot("03a_item.png");
        r.fire = true;
        seconds(0.1f);
        shot("03b_lightning.png");
        seconds(1.5f);
        r.player.item = Items.MISSILE;
        r.fire = true;
        seconds(0.3f);
        shot("03c_missile.png");
        seconds(1.2f);
        shot("03d_explosion.png");
        r.player.item = Items.OIL;
        r.fire = true;
        seconds(0.4f);
        r.player.item = Items.BOMB;
        r.fire = true;
        seconds(0.45f);
        shot("03e_oil_bomb.png");
        tap(vw - 52, 52); // pause
        shot("04_pause.png");
        tap(cx, 313); // resume
        int guard = 0;
        while (r.state != Race.PLAYER_DONE && guard++ < 60 * 400) game.update(1f / 60f);
        seconds(1.0f);
        shot("05_finish.png");
        seconds(3.5f);
        shot("06_results.png");
        if (!allTracks) return;
        for (int t = 1; t < 6; t++) {
            tap(cx + 145, 594); // Hauptmenue (results)
            frames(2);
            game.settings().track = t;
            game.settings().car = t % 3;
            game.settings().color = t + 1;
            frames(1);
            shot("07_menu_track" + t + ".png");
            tap(cx, 666);
            frames(2);
            waitLoading();
            frames(2);
            game.race().autopilot = true;
            r = game.race();
            for (int k = 0; k < 3; k++) {
                seconds(3.5f + 4f + t * 1.3f + k * 3f);
                shot("08_race_track" + t + "_" + k + ".png");
            }
            guard = 0;
            while (r.state != Race.PLAYER_DONE && guard++ < 60 * 400) game.update(1f / 60f);
            seconds(4.5f);
            render();
        }
    }
}
