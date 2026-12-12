package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.CarSpec;
import de.rccars.flitzer.core.Editor;
import de.rccars.flitzer.core.Game;
import de.rccars.flitzer.core.Items;
import de.rccars.flitzer.core.Race;
import de.rccars.flitzer.core.Settings;
import de.rccars.flitzer.core.TrackDefs;

import javax.imageio.ImageIO;
import java.io.File;

/** Drives the real game headlessly and saves screenshots of menu, race, pause and results. */
public final class Screens {
    private final Game game;
    private final int w, h;
    private final File dir;
    private java.awt.image.BufferedImage frame;
    /** The game is drawn only with OpenGL (LWJGL on the class path, under xvfb-run on a server). */
    private final FrameRenderer glFrames = FrameRenderer.openGl();

    private final DesktopPlatform platform = new DesktopPlatform(null);

    private Screens(int w, int h, File dir) {
        this.w = w;
        this.h = h;
        this.dir = dir;
        library(platform);
        game = new Game(platform);
        game.resize(w, h);
    }

    /** A few custom tracks in the library: own ones and two saved from multiplayer games. */
    private static void library(DesktopPlatform pf) {
        String[][] t = {{"Teichrunde", "Lena", "0"}, {"Baustellen-Sprint", "Lena", "0"}, {"Mias Gartenkurs", "Mia", "1"},
                {"Friedhofsschleife", "Lena", "0"}, {"Minigolf-Acht", "Tom", "1"}};
        int[] theme = {0, 1, 3, 5, 4};
        StringBuilder ids = new StringBuilder();
        for (int i = 0; i < t.length; i++) {
            Editor e = Editor.starter(theme[i]);
            // a little different from the plain starter
            e.circles.get(3)[1] += i * 40;
            e.circles.get(1)[2] -= i * 6;
            int id = i + 1;
            pf.putString("lib_" + id + "_layout", e.encode());
            pf.putString("lib_" + id + "_title", t[i][0]);
            pf.putString("lib_" + id + "_author", t[i][1]);
            pf.putInt("lib_" + id + "_foreign", Integer.parseInt(t[i][2]));
            ids.append(i > 0 ? "," : "").append(id);
        }
        pf.putString("lib_ids", ids.toString());
        pf.putInt("lib_next", t.length + 1);
        pf.putInt("lib_version", 1);
    }

    private void frames(int n) {
        for (int i = 0; i < n; i++) game.update(1f / 60f);
        render();
    }

    private void render() {
        frame = glFrames.render(game, w, h);
    }

    private void shot(String name) throws Exception {
        render();
        ImageIO.write(frame, "png", new File(dir, name));
        System.out.println("saved " + name);
    }

    /** A shot with the screen effects and the same moment without them (name_plain). */
    private void shotBoth(String name) throws Exception {
        Settings st = game.settings();
        shot(name + ".png");
        st.shaders = false;
        shot(name + "_plain.png");
        st.shaders = true;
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
        if (args.length > 3 && args[3].startsWith("scan")) {
            s.scan(Integer.parseInt(args[3].substring(4)), args.length > 5 ? Integer.parseInt(args[5]) : 120);
            return;
        }
        s.run(args.length > 3 && (args[3].equals("tracks") || args[3].equals("all")));
    }

    /**
     * Drives one track on autopilot and saves a picture every half second (scan_NNN.png), with the
     * share of almost black pixels in the world area printed for each: finds rendering errors that only
     * show at some places or moments.
     */
    private void scan(int track, int pictures) throws Exception {
        Settings st = game.settings();
        st.mode = Settings.MODE_RACE;
        st.track = track;
        frames(2);
        startAndLoad();
        for (int i = 0; i < pictures; i++) {
            seconds(0.5f);
            render();
            int dark = 0, n = 0;
            for (int y = frame.getHeight() / 8; y < frame.getHeight() * 7 / 8; y += 2) {
                for (int x = frame.getWidth() / 5; x < frame.getWidth() * 4 / 5; x += 2) {
                    int c = frame.getRGB(x, y);
                    int l = ((c >> 16) & 255) * 3 + ((c >> 8) & 255) * 6 + (c & 255);
                    if (l < 10 * 30) dark++;
                    n++;
                }
            }
            String name = String.format("scan_%03d.png", i);
            ImageIO.write(frame, "png", new File(dir, name));
            System.out.println(name + " dark " + String.format("%.3f", dark / (float) n) + " x " + (int) game.race().player.x + " y " + (int) game.race().player.y);
        }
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

    private void finishRace() {
        Race r = game.race();
        int guard = 0;
        while (r.state != Race.PLAYER_DONE && guard++ < 60 * 400) game.update(1f / 60f);
    }

    /** Center x of the mode card for mode (cards: championship, single race, time trial, multiplayer). */
    private float modeX(int mode) {
        return modeX(game.virtualWidth(), mode);
    }

    /** The same for any screen width (the four cards shrink together on narrow screens). */
    public static float modeX(float vw, int mode) {
        int idx = mode == Settings.MODE_CUP ? 0 : mode == Settings.MODE_RACE ? 1 : mode == Settings.MODE_TRIAL ? 2 : 3;
        float w = 290, gap = 20, total = w * 4 + gap * 3;
        float k = Math.min(1f, (vw - 40) / total);
        return vw / 2 - total * k / 2 + (idx * (w + gap) + w / 2) * k;
    }

    /** From any menu step to the last one (track or championship) of the mode in the settings. */
    private void toTrackStep() {
        float cx = game.virtualWidth() / 2;
        if (game.menuStep() == 0) tap(modeX(game.settings().mode), 350);
        frames(1);
        if (game.menuStep() == 1) tap(cx, 634); // Weiter
        frames(1);
    }

    /** Lets the background baking of the menu car catch up. */
    private void settle() throws InterruptedException {
        for (int i = 0; i < 40; i++) {
            Thread.sleep(25);
            game.update(1f / 60f);
            if (i % 10 == 0) render();
        }
        frames(1);
    }

    /** Waits for the podium cars and the stadium to be painted in the background. */
    private void settleCeremony() throws InterruptedException {
        for (int i = 0; i < 80; i++) {
            Thread.sleep(25);
            if (i % 10 == 0) render();
        }
    }

    private void startAndLoad() throws InterruptedException {
        float cx = game.virtualWidth() / 2;
        toTrackStep();
        tap(cx, 634); // START
        frames(2);
        waitLoading();
        frames(2);
        game.race().autopilot = true;
    }

    /** From the results to the menu. */
    /** Skips the award ceremony if it is showing (a tap anywhere). */
    private void skipPodium() {
        tap(game.virtualWidth() / 2, 330);
        seconds(0.6f);
    }

    private void resultsToMenu() {
        seconds(4f);
        skipPodium();
        tap(game.virtualWidth() / 2 + 265, 623);
        frames(2);
    }

    private void item(Race r, int kind, float wait) {
        r.player.item = kind;
        r.player.itemCount = 1;
        r.player.aiItemWait = 99;
        r.fire = true;
        seconds(wait);
    }

    private void run(boolean allTracks) throws Exception {
        float vw = game.virtualWidth(), cx = vw / 2;
        Settings st = game.settings();
        st.coins = 450;
        // the very first start asks for the name
        frames(1);
        shot("00_name.png");
        platform.textAnswers.add("Lena");
        game.key(Game.KEY_ENTER, true);
        frames(2);
        shot("00b_name_typed.png");
        game.key(Game.KEY_ENTER, true);
        frames(1);
        waitThumbs();
        settle();
        shot("01_menu.png");
        tap(modeX(st.mode), 350);
        settle();
        shot("01a_menu_car.png");
        tap(cx, 634); // Weiter
        settle();
        shot("01c_menu_track.png");
        tap(cx, 634); // START
        frames(2);
        shot("01b_loading.png");
        waitLoading();
        frames(2);
        Race r = game.race();
        r.autopilot = true;
        seconds(1.2f);
        shot("02_countdown.png");
        seconds(9f);
        shotBoth("03_race");
        // power-ups
        r.player.item = Items.LIGHTNING;
        r.player.itemCount = 2;
        r.player.aiItemWait = 99;
        seconds(0.5f);
        shot("03a_item.png");
        r.fire = true;
        seconds(0.1f);
        shot("03b_lightning.png");
        seconds(1.5f);
        item(r, Items.MISSILE, 0.3f);
        shot("03c_missile.png");
        seconds(1.2f);
        shotBoth("03d_explosion");
        item(r, Items.OIL, 0.4f);
        item(r, Items.BOMB, 0.45f);
        shot("03e_oil_bomb.png");
        seconds(1.5f);
        item(r, Items.SHIELD, 0.6f);
        item(r, Items.MAGNET, 0.8f);
        shot("03f_shield_magnet.png");
        seconds(3f);
        item(r, Items.JAMMER, 0.25f);
        shot("03g_jammer.png");
        seconds(1.2f);
        item(r, Items.SPRING, 0.35f);
        shot("03h_spring.png");
        tap(vw - 52, 52); // pause
        shot("04_pause.png");
        tap(cx, 313); // resume
        finishRace();
        seconds(1.0f);
        shot("05_finish.png");
        seconds(4.8f);
        shot("05b_podium.png");
        skipPodium();
        shot("06_results.png");
        tap(cx, 623); // replay
        seconds(4f);
        shot("06b_replay.png");
        tap(vw - 180, Game.VH - 33); // end replay
        resultsToMenu();

        // menu screens
        tap(cx - 230, 626); // options
        frames(2);
        shot("09_options.png");
        tap(cx + 150, 658); // done
        tap(modeX(st.mode), 350); // to the car
        frames(2);
        tap(cx - 275, 634); // tuning
        frames(2);
        tap(cx + 348, 220); // buy tires
        frames(10);
        shot("10_garage.png");
        // design your car
        tap(cx - 155, 658);
        frames(3);
        tap(cx + 476, 234); // flames
        tap(cx - 110 + 48 + 3 * 56, 436); // orange accent
        frames(3);
        shot("10b_design_paint.png");
        tap(cx + 165, 138); // tab "Malen"
        frames(2);
        tap(cx - 86 + 24 * 22 + 44 + 44, 196 + 12 + 4 * 38); // brush
        float s = game.scale();
        for (int k = 0; k < 2; k++) {
            float y0 = 196 + 22 * (3 + k * 5) + 11;
            game.touchDown(1, (cx - 80) * s, y0 * s);
            for (int x = 0; x < 24; x++) game.touchMove(1, (cx - 86 + x * 22 + 11) * s, (y0 + (x % 4) * 6) * s);
            game.touchUp(1, (cx - 86 + 23 * 22) * s, y0 * s);
        }
        frames(3);
        shot("10c_design_draw.png");
        tap(cx + 335, 138); // tab "Teile"
        frames(1);
        tap(cx + 200, 205); // tires
        tap(cx + 200, 205);
        tap(cx + 200, 321); // spoiler
        tap(cx + 200, 495); // underglow
        tap(cx + 200, 437); // helmet
        frames(3);
        shot("10d_design_parts.png");
        // special designs: some challenges done
        int[] doneIds = {0, 3, 4, 8, 10, 11, 14};
        for (int id : doneIds) st.setChallengeDone(id);
        tap(cx + 505, 138); // tab "Sonder"
        frames(2);
        tap(cx - 90 + 4 * 136 + 68, 178 + 74); // "Regenbogen"
        frames(3);
        shot("10e_design_special.png");
        tap(52, 52); // back to the garage
        frames(2);
        tap(cx + 155, 658); // garage done: back to the car
        frames(2);
        tap(52, 52); // back to the modes
        frames(1);
        tap(cx, 626); // challenges
        frames(2);
        shot("11_challenges.png");
        tap(cx, 658);
        tap(cx + 230, 626); // editor: the list of the own tracks
        frames(3);
        shot("12_editor_list.png");
        tap(cx - 429, 234); // the first one
        frames(3);
        shot("12_editor.png");
        tap(vw - 151, 595); // test drive
        frames(2);
        waitLoading();
        frames(2);
        game.race().autopilot = true;
        seconds(8f);
        shot("13_testdrive.png");
        tap(vw - 52, 52);
        tap(cx, 489); // back to the editor
        frames(2);
        tap(52, 52); // editor -> list
        frames(2);
        tap(52, 52); // list -> menu
        frames(2);
        // a track saved from a multiplayer game, in the menu
        st.track = TrackDefs.count() + 2;
        toTrackStep();
        render();
        waitThumbs();
        settle();
        shot("12b_menu_foreign_track.png");
        tap(52, 52);
        frames(1);
        tap(52, 52);
        frames(1);

        // weather
        st.track = 2;
        st.weather = Settings.RAIN;
        st.steer = Settings.STEER_STICK;
        st.assist = 1;
        startAndLoad();
        seconds(10f);
        shotBoth("14_rain");
        finishRace();
        resultsToMenu();
        st.steer = Settings.STEER_KEYS;
        st.assist = 0;
        st.track = 1;
        st.weather = Settings.EVENING;
        startAndLoad();
        seconds(12f);
        shotBoth("15_evening");
        finishRace();
        resultsToMenu();
        // night track with the miniature look
        st.track = 6;
        st.weather = Settings.SUN;
        st.tiltShift = true;
        startAndLoad();
        seconds(12f);
        shotBoth("15c_night_tiltshift");
        finishRace();
        resultsToMenu();
        st.tiltShift = false;
        // low graphics quality with the battery saver
        st.quality = 0;
        st.battery = true;
        st.track = 3;
        st.weather = Settings.SUN;
        startAndLoad();
        seconds(10f);
        shot("15b_low_quality.png");
        finishRace();
        resultsToMenu();
        st.quality = 2;
        st.battery = false;

        // time trial: the second run races the ghost of the first
        st.weather = Settings.SUN;
        st.track = 0;
        st.mode = Settings.MODE_TRIAL;
        st.lapOption = 0;
        toTrackStep();
        settle();
        shot("16_menu_trial.png");
        startAndLoad();
        finishRace();
        seconds(4f);
        tap(cx - 265, 623); // again
        frames(2);
        game.race().autopilot = true;
        seconds(9f);
        shot("16b_trial_ghost.png");
        finishRace();
        resultsToMenu();

        // variants
        st.mode = Settings.MODE_RACE;
        st.lapOption = 1;
        st.track = 5;
        st.variant = 3;
        toTrackStep();
        settle();
        shot("17_menu_variant.png");
        startAndLoad();
        seconds(10f);
        shot("17b_variant_race.png");
        finishRace();
        resultsToMenu();

        // championship
        st.variant = 0;
        st.mode = Settings.MODE_CUP;
        toTrackStep();
        settle();
        shot("18_menu_cup.png");
        startAndLoad();
        finishRace();
        seconds(4f);
        skipPodium();
        shot("18b_cup_results.png");
        if (game.settings().cupRace > 0) {
            tap(cx - 265, 623); // next: the championship overview
            settle();
            shot("18c_menu_cup_progress.png");
            tap(cx - 280, 634); // workshop: car and design stay as they are
            settle();
            shot("18e_cup_garage.png");
            game.back();
            frames(2);
            // straight to the last race, with points as if the cup had been close
            st.cupRace = st.cupTracks.length - 1;
            int[] pts = {34, 30, 22, 38};
            System.arraycopy(pts, 0, st.cupPoints, 0, 4);
            st.cupDifficulty = 0; // so the autopilot makes the top three
            startAndLoad();
            // the autopilot is no champion: a few tries until it makes the top three
            for (int k = 0; k < 5; k++) {
                if (k > 0) {
                    tap(cx - 265, 623); // again
                    frames(2);
                    waitLoading();
                    frames(2);
                    game.race().autopilot = true;
                }
                finishRace();
                seconds(4f);
                skipPodium();
                if (game.settings().cupRace < 0) break;
            }
            shot("18f_cup_final_results.png");
            if (game.settings().cupRace < 0) {
                tap(cx - 265, 623); // the award ceremony
                settleCeremony();
                seconds(0.8f);
                shot("19a_ceremony_start.png");
                seconds(2.3f);
                shot("19b_ceremony_second.png");
                seconds(1.8f);
                shot("19c_ceremony_winner.png");
                seconds(1.5f);
                shot("19d_ceremony_party.png");
                seconds(1.8f);
                shot("19e_ceremony_standings.png");
                tap(cx + 600 - 167, 548 + 104); // main menu
                frames(2);
            } else {
                resultsToMenu();
            }
            frames(1);
            shot("18d_menu_modes.png");
        } else {
            resultsToMenu();
        }
        st.mode = Settings.MODE_RACE;
        if (!allTracks) return;
        for (int t = 1; t < TrackDefs.count(); t++) {
            st.track = t;
            st.car = t % 4;
            st.color = (t + 1) % CarSpec.COLORS.length;
            toTrackStep();
            settle();
            shot("07_menu_track" + t + ".png");
            startAndLoad();
            r = game.race();
            for (int k = 0; k < 3; k++) {
                seconds(3.5f + 4f + t * 1.3f + k * 3f);
                shot("08_race_track" + t + "_" + k + ".png");
            }
            finishRace();
            resultsToMenu();
            if (glFrames != null) {
                render();
                System.out.println("gpu after track " + t + ": " + glFrames.stats());
            }
        }
    }
}
