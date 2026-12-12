package de.rccars.flitzer.core;

import de.rccars.flitzer.desktop.DesktopPlatform;
import de.rccars.flitzer.desktop.FrameRenderer;
import de.rccars.flitzer.desktop.Screens;

import javax.imageio.ImageIO;
import java.io.File;

/**
 * Screenshots of the multiplayer: the menu card, the first page, the lobby of the host and of a guest, the
 * page for sharing tracks, the lobby with a shared track, the own tuning, a race on the shared track with
 * the name tags over the other player's car, the waiting before the start and the results.
 * Two games run in this process: Anna is drawn, Ben plays along without a screen.
 */
public final class NetShots {
    private final Game a, b;
    private final int w, h;
    private final File dir;
    private final FrameRenderer gl = FrameRenderer.openGl();
    private long last = System.nanoTime();

    private NetShots(int w, int h, File dir) {
        this.w = w;
        this.h = h;
        this.dir = dir;
        a = game("Anna", 0, 0);
        b = game("Ben", 3, 1);
    }

    private Game game(String name, int car, int color) {
        Game g = new Game(new DesktopPlatform(null));
        g.resize(w, h);
        g.settings.netName = name;
        g.settings.nameSet = true;
        g.show(Game.MENU);
        g.settings.car = car;
        g.settings.color = color;
        g.settings.mode = Settings.MODE_RACE;
        return g;
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "build/shots");
        dir.mkdirs();
        int w = args.length > 1 ? Integer.parseInt(args[1]) : 1600;
        int h = args.length > 2 ? Integer.parseInt(args[2]) : 720;
        new NetShots(w, h, dir).run();
        System.exit(0);
    }

    private interface Until {
        boolean done();
    }

    /** Both games in real time (the race clock follows the relay's clock). */
    private void run(float seconds, Until until) throws InterruptedException {
        long end = System.nanoTime() + (long) (seconds * 1e9);
        int n = 0;
        while (System.nanoTime() < end && (until == null || !until.done())) {
            long now = System.nanoTime();
            float dt = Math.min(0.05f, (now - last) / 1e9f);
            last = now;
            for (Game g : new Game[]{a, b}) {
                if (g.race != null) g.race.autopilot = true;
                g.update(dt);
            }
            // drawing keeps the pictures and models of Anna's screen ready
            if (n++ % 6 == 0) gl.render(a, w, h);
            Thread.sleep(4);
        }
    }

    private void shot(String name) throws Exception {
        ImageIO.write(gl.render(a, w, h), "png", new File(dir, name));
        System.out.println("saved " + name);
    }

    private void tap(Game g, float vx, float vy) {
        gl.render(g, w, h);
        float s = g.scale();
        g.touchDown(0, vx * s, vy * s);
        g.touchUp(0, vx * s, vy * s);
    }

    private void run() throws Exception {
        run(1.5f, null);
        while (!a.thumbsReady()) run(0.1f, null);
        // the menu with the fourth card
        a.settings.mode = Settings.MODE_MULTI;
        run(0.5f, null);
        shot("20_menu_multi.png");
        tap(a, Screens.modeX(a.vw, Settings.MODE_MULTI), 350); // to the car
        run(0.5f, null);
        shot("20b_multi_car.png");
        tap(a, a.vw / 2, 634); // Weiter: the multiplayer page
        run(1f, null);
        // Ben opens a game, Anna's search finds it
        b.show(Game.MULTI);
        b.net.hostLan();
        run(6f, () -> !a.net.lanGames().isEmpty() && b.net.inRoom);
        run(0.5f, null);
        shot("21_multi_home.png");
        // Anna joins, Ben sets up the race
        java.util.List<de.rccars.flitzer.core.net.Discovery.Found> f = a.net.lanGames();
        if (!f.isEmpty()) a.net.joinLan(f.get(0).host, f.get(0).port);
        run(5f, () -> a.net.inRoom && b.net.peers.size() == 2);
        b.net.setup.track = 3;
        b.net.setup.weather = Settings.EVENING;
        b.net.setup.laps = 2;
        b.net.setup.ai = 1;
        b.net.setupChanged();
        run(2f, null);
        shot("22_multi_lobby_guest.png");
        // the same lobby as the host sees it (its pictures are made when it is drawn the first times)
        Game keep = a;
        b.ensureThumbs(Math.round(400 * MenuScreen.FLIGHT_ZOOM * M.clamp(b.scale, 1f, 2f)));
        for (int i = 0; i < 40 && !b.thumbsReady(); i++) run(0.1f, null);
        for (int i = 0; i < 6; i++) {
            gl.render(b, w, h);
            run(0.25f, null);
        }
        ImageIO.write(gl.render(b, w, h), "png", new File(dir, "22b_multi_lobby_host.png"));
        System.out.println("saved 22b_multi_lobby_host.png");

        // custom tracks: Ben shares one and lets the others keep it, Anna shares hers on her page
        Editor be = Editor.starter(3);
        be.circles.get(3)[1] = 960;
        TrackLib.Entry bk = b.settings.lib.add("Bens Gartenrunde", "Ben", false, be.encode());
        b.customChanged(bk, true);
        String[] mine = {"Annas Teichkurs", "Baustellen-Acht", "Abendrunde"};
        for (int i = 0; i < mine.length; i++) {
            Editor e = Editor.starter(i == 0 ? 0 : (i == 1 ? 1 : 5));
            e.circles.get(1)[2] -= i * 10;
            TrackLib.Entry ae = a.settings.lib.add(mine[i], "Anna", false, e.encode());
            a.customChanged(ae, true);
        }
        b.net.setShared(bk, true, true);
        a.multi.click(MultiScreen.SHARE_PAGE);
        run(0.5f, null);
        a.multi.click(MultiScreen.OWN_SHARE);
        run(2f, () -> b.net.shares.size() == 2 && a.net.shares.size() == 2);
        run(0.5f, null);
        shot("22c_multi_share.png");
        a.multi.click(MultiScreen.DONE);
        // the host picks Ben's track and allows tuning; Anna has tuned her car
        int k = TrackDefs.count();
        while (b.net.chosenShare() == null || b.net.chosenShare().owner != b.net.myId()) b.net.chooseTrack(k++);
        b.net.setup.tuning = true;
        b.net.setupChanged();
        a.settings.setMpUpgrade(a.settings.car, Settings.UP_MOTOR, 3);
        a.settings.setMpUpgrade(a.settings.car, Settings.UP_TIRES, 2);
        a.settings.setMpUpgrade(a.settings.car, Settings.UP_BATTERY, 1);
        a.net.profileChanged();
        run(1.5f, () -> a.net.setup.shareOwner == b.net.myId() && a.net.setup.tuning);
        run(0.5f, null);
        shot("22d_multi_lobby_shared.png");
        a.multi.click(MultiScreen.TUNE_PAGE);
        run(0.5f, null);
        shot("22e_multi_tuning.png");
        a.multi.click(MultiScreen.DONE);
        run(0.3f, null);
        b.net.hostStart();
        run(30f, () -> a.screen == Game.RACE && b.screen == Game.RACE);
        // a slow software renderer draws the first frame before the race moved: give it a few frames
        run(0.4f, null);
        shot("23_multi_waiting.png");
        run(30f, () -> !a.race.hold);
        run(10f, null);
        shot("23b_multi_race.png");
        run(5f, null);
        shot("23c_multi_race.png");
        // pause: the race goes on
        tap(a, a.vw - 52, 52);
        run(0.5f, null);
        shot("23d_multi_pause.png");
        tap(a, a.vw / 2, 317); // resume
        run(120f, () -> a.raceScreen.results && a.race.allFinished());
        run(1f, null);
        shot("24_multi_results.png");
        keep.net.disconnect();
        b.net.disconnect();
    }
}
