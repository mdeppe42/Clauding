package de.rccars.flitzer.core;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Locale;
import java.util.Random;

/**
 * Performance test: drives the same sequence on its own, first with the 2D graphics (pictures drawn on the
 * canvas), then with the 3D world on the graphics chip, and records frames per second, the game's
 * computing time per frame, CPU load and GPU load. Every run starts calm (pond in the sun, one car) and
 * turns demanding (graveyard at night in the rain, four cars with weapons, explosions and lightning).
 * The graphics setting of the options is used; the battery saver is off while the test runs.
 * Everything here runs on the thread that runs the game.
 */
final class Bench {
    static final int CALM = 0, HEAVY = 1;
    private static final String[] PHASE = {"ruhig", "aufwändig"};
    private static final int[] TRACK = {0, 6};
    private static final int[] WEATHER = {Settings.SUN, Settings.RAIN};
    /** Measured seconds per phase (after the race is loaded and has settled). */
    static final float[] MEASURE = {15f, 25f};
    private static final float SETTLE = 1.5f, WINDOW = 0.5f, SWITCH_WAIT = 12f;

    private static final int OFF = 0, INTRO = 1, SWITCH = 2, LOAD = 3, SETTLING = 4, MEASURING = 5, RESTORE = 6, RESULTS = 7;
    private static final int B_BACK = 1, B_START = 2, B_CANCEL = 3, B_SHARE = 4, B_AGAIN = 5, B_DONE = 6;

    /** The two series of the charts (2D, 3D): validated categorical pair for a light surface. */
    private static final int[] SERIES = {0xFF257DE0, 0xFFF47230};
    private static final int INK = 0xFF263238, INK2 = 0xFF607D8B, GRID = 0xFFE3E7EB, SURFACE = 0xFFFFFFFF;

    /** A growing list of floats. */
    static final class Series {
        float[] v = new float[64];
        int n;

        void add(float x) {
            if (n == v.length) v = Arrays.copyOf(v, n * 2);
            v[n++] = x;
        }
    }

    /** One phase (calm or demanding) of one run. */
    static final class Phase {
        boolean done;
        String note;
        float loadSec = -1, seconds;
        final Series frameMs = new Series();
        double workSum;
        int workN;
        long cpuNs = -1, threadNs = -1, gpuNs = -1, gpuFrames;
        int cores = 1;
        float busySum;
        int busyN;
        /** Samples every WINDOW seconds: end time, fps, worst frame, game ms, cpu %, cores, thread %, gpu ms, gpu %. */
        final Series t = new Series(), fps = new Series(), worst = new Series(), work = new Series(), cpu = new Series(),
                cpuCores = new Series(), thread = new Series(), gpuMs = new Series(), gpuPct = new Series();

        float avgFps() {
            if (frameMs.n == 0) return -1;
            double s = 0;
            for (int i = 0; i < frameMs.n; i++) s += frameMs.v[i];
            return (float) (1000.0 * frameMs.n / s);
        }

        /** Frames per second of the slowest 1 % of the frames. */
        float lowFps() {
            int n = frameMs.n;
            if (n == 0) return -1;
            float[] s = Arrays.copyOf(frameMs.v, n);
            Arrays.sort(s);
            int k = Math.max(1, (int) Math.ceil(n * 0.01));
            double sum = 0;
            for (int i = n - k; i < n; i++) sum += s[i];
            return (float) (1000.0 * k / sum);
        }

        float workMs() {
            return workN > 0 ? (float) (workSum / workN) : -1;
        }

        float cpuPct() {
            return cpuNs < 0 || seconds <= 0 ? -1 : (float) (cpuNs / 1e7 / seconds / cores);
        }

        float cpuCoresUsed() {
            return cpuNs < 0 || seconds <= 0 ? -1 : (float) (cpuNs / 1e9 / seconds);
        }

        float threadPct() {
            return threadNs < 0 || seconds <= 0 ? -1 : (float) (threadNs / 1e7 / seconds);
        }

        float gpuFrameMs() {
            return gpuNs < 0 || gpuFrames <= 0 ? -1 : (float) (gpuNs / 1e6 / gpuFrames);
        }

        /** Driver utilisation if it could be read, else the share of the time the GPU spent on frames. */
        float gpuLoad() {
            if (busyN > 0) return busySum / busyN * 100f;
            float g = gpuFrameMs(), f = avgFps();
            return g < 0 || f <= 0 ? -1 : g * f / 10f;
        }
    }

    /** One run: 2D or 3D graphics, both phases. */
    static final class Run {
        final boolean is3d;
        String note;
        String gpuTimeSource = "";
        final Phase[] ph = {new Phase(), new Phase()};

        Run(boolean is3d) {
            this.is3d = is3d;
        }

        void reset() {
            note = null;
            gpuTimeSource = "";
            ph[0] = new Phase();
            ph[1] = new Phase();
        }
    }

    final Ui ui = new Ui();
    private final Game game;
    private int state = OFF;
    private long stateNs;
    private int mode, phase;
    private boolean orig3d, origBattery, glFailed;
    private String stopNote;
    final Run[] runs = {new Run(false), new Run(true)};
    private String device = "", when = "", setup = "", busySource = "";
    private float refreshHz = 60f;
    private int screenW, screenH;

    private final Perf perf = new Perf(), pPhase = new Perf(), pWin = new Perf();
    private long lastFrameNs, updateNs, winNs, phaseNs;
    private int winFrames, winWorkN;
    private float winWorst;
    private double winWork;
    private boolean inFrame;
    private float fxT, nextBlast, nextBolt, nextItem;
    private int fxSide = 1;
    private final Random fxRnd = new Random(7);
    private float t;
    private String shareCache;

    Bench(Game game) {
        this.game = game;
    }

    // ------------------------------------------------------------------ state

    /** While the test drives (switching, loading, measuring, restoring). */
    boolean running() {
        return state >= SWITCH && state <= RESTORE;
    }

    /** Touches go to the test's own buttons (its pages and the overlay while it drives). */
    boolean capturesInput() {
        return state != OFF;
    }

    private void enter(int s) {
        state = s;
        stateNs = System.nanoTime();
    }

    private float secs() {
        return (System.nanoTime() - stateNs) / 1e9f;
    }

    private Phase cur() {
        return runs[Math.min(mode, 1)].ph[phase];
    }

    /** Opens the start page. */
    void open() {
        enter(INTRO);
        game.show(Game.BENCH);
    }

    /** Starts the test right away (the start page's button, and desktop tools). */
    void start() {
        for (Run r : runs) r.reset();
        stopNote = null;
        glFailed = false;
        shareCache = null;
        orig3d = game.platform.graphics3d() == 1;
        origBattery = game.settings.battery;
        game.settings.battery = false;
        game.applyQuality();
        Settings st = game.settings;
        setup = "Grafik " + Settings.QUALITY[st.quality] + " · Shader-Effekte " + (st.shaders ? "an" : "aus") + " · Miniatur-Look "
                + (st.tiltShift ? "an" : "aus");
        Calendar c = Calendar.getInstance();
        when = String.format(Locale.GERMANY, "%02d.%02d.%04d %02d:%02d", c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.YEAR), c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
        busySource = "";
        game.platform.perfTiming(true);
        startRun(0);
    }

    private void startRun(int m) {
        mode = m;
        phase = CALM;
        if (m >= runs.length) {
            restore();
            return;
        }
        Run r = runs[m];
        if (r.is3d && game.platform.graphics3d() < 0) {
            r.note = "nicht möglich: das Gerät hat kein OpenGL ES 3";
            startRun(m + 1);
            return;
        }
        leaveRace();
        if (game.usesGl() != r.is3d) {
            // the 2D pictures of the last track are not needed by the 3D world: their memory is freed first
            if (r.is3d) game.dropTiles();
            game.platform.setGraphics3d(r.is3d);
        }
        enter(SWITCH);
    }

    private void leaveRace() {
        if (game.screen == Game.RACE || game.screen == Game.LOADING) game.toMenu();
        game.show(Game.BENCH);
    }

    private void startPhase(int p) {
        phase = p;
        game.loadBench(TRACK[p], WEATHER[p]);
        enter(LOAD);
    }

    /** The race of the phase being loaded (called by the game instead of the menu's race setup). */
    Race createRace() {
        Race.Options o = new Race.Options();
        o.weather = WEATHER[phase];
        o.opponents = phase == CALM ? 0 : 3;
        o.items = phase == HEAVY;
        o.assist = 0;
        o.rosterSeed = 20261211L;
        Race r = new Race(game.track(TRACK[phase], 0), CarSpec.ALL[1], CarSpec.COLORS[0], 99, 2, true, 4242L + phase, o);
        if (r.player != null) r.player.design = Design.defaults(1);
        return r;
    }

    private boolean raceOn() {
        return game.screen == Game.RACE && game.race != null && game.race.autopilot;
    }

    /** Something ended the run early (the 3D graphics failed, loading was cancelled). */
    private void broken(String note) {
        Run r = runs[mode];
        if (cur().note == null) cur().note = note;
        if (r.note == null) r.note = note;
        if (r.is3d && !game.usesGl()) glFailed = true;
        startRun(mode + 1);
    }

    private void restore() {
        leaveRace();
        game.settings.battery = origBattery;
        game.applyQuality();
        game.platform.perfTiming(false);
        if (game.platform.graphics3d() >= 0 && game.usesGl() != orig3d && !(orig3d && glFailed)) game.platform.setGraphics3d(orig3d);
        enter(RESTORE);
    }

    /** Stops the test (button, back key, app sent to the background); what was measured is kept. */
    void cancel(String why) {
        if (!running()) return;
        if (state == LOAD || state == SETTLING || state == MEASURING) {
            Phase ph = cur();
            if (ph.note == null) ph.note = why;
        }
        stopNote = why;
        if (state != RESTORE) restore();
    }

    /** Called at the start of every game update, before anything else. */
    void tick(float dt) {
        t += dt;
        switch (state) {
            case SWITCH: {
                boolean want = runs[mode].is3d;
                if (game.usesGl() == want) {
                    if (secs() > 0.6f) startPhase(CALM);
                } else if (secs() > SWITCH_WAIT) {
                    runs[mode].note = want ? "3D-Grafik ließ sich nicht einschalten" : "2D-Grafik ließ sich nicht einschalten";
                    if (want) glFailed = true;
                    startRun(mode + 1);
                }
                break;
            }
            case LOAD:
                if (game.screen == Game.RACE && game.race != null) {
                    cur().loadSec = secs();
                    Race r = game.race;
                    r.autopilot = true;
                    if (r.state == Race.COUNTDOWN) r.countdown = Math.min(r.countdown, 0.05f);
                    enter(SETTLING);
                } else if (game.screen != Game.LOADING) {
                    broken(runs[mode].is3d && !game.usesGl() ? "3D-Grafik ausgefallen" : "Laden abgebrochen");
                }
                break;
            case SETTLING:
                if (!raceOn()) broken(runs[mode].is3d && !game.usesGl() ? "3D-Grafik ausgefallen" : "Rennen abgebrochen");
                else if (secs() >= SETTLE) beginMeasure();
                break;
            case MEASURING:
                if (!raceOn()) {
                    broken(runs[mode].is3d && !game.usesGl() ? "3D-Grafik ausgefallen" : "Rennen abgebrochen");
                    break;
                }
                if (phase == HEAVY) effects(dt);
                if ((System.nanoTime() - phaseNs) / 1e9f >= MEASURE[phase]) endMeasure();
                break;
            case RESTORE:
                if (game.usesGl() == orig3d || (orig3d && glFailed) || secs() > SWITCH_WAIT) {
                    device = game.platform.deviceInfo();
                    screenW = game.screenW();
                    screenH = game.screenH();
                    enter(RESULTS);
                }
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------------ measuring

    /** Start of a frame (top of the game update). */
    void frameBegin() {
        long now = System.nanoTime();
        if (state == MEASURING) {
            if (lastFrameNs != 0) {
                float ms = (now - lastFrameNs) / 1e6f;
                cur().frameMs.add(ms);
                winFrames++;
                if (ms > winWorst) winWorst = ms;
            }
            if (now - winNs >= (long) (WINDOW * 1e9f)) closeWindow(now);
        }
        lastFrameNs = now;
        updateNs = now;
        inFrame = true;
    }

    /** End of a frame (after the game drew it). */
    void frameEnd() {
        if (!inFrame) return;
        inFrame = false;
        if (state != MEASURING) return;
        double w = (System.nanoTime() - updateNs) / 1e6;
        winWork += w;
        winWorkN++;
        Phase ph = cur();
        ph.workSum += w;
        ph.workN++;
    }

    private void beginMeasure() {
        long now = System.nanoTime();
        game.platform.perf(pPhase);
        pWin.copyFrom(pPhase);
        phaseNs = winNs = now;
        winFrames = 0;
        winWorst = 0;
        winWork = 0;
        winWorkN = 0;
        Phase ph = cur();
        ph.cores = Math.max(1, pPhase.cores);
        refreshHz = pPhase.refreshHz > 0 ? pPhase.refreshHz : 60f;
        fxT = 0;
        nextBlast = 0.4f;
        nextBolt = 1.1f;
        nextItem = 0.8f;
        enter(MEASURING);
    }

    private static float rate(long a, long b, float seconds) {
        return a < 0 || b < 0 || seconds <= 0 ? -1 : (float) ((a - b) / 1e7 / seconds);
    }

    private void closeWindow(long now) {
        game.platform.perf(perf);
        float sec = (now - winNs) / 1e9f;
        if (sec <= 0) return;
        Phase ph = cur();
        ph.t.add((now - phaseNs) / 1e9f);
        ph.fps.add(winFrames / sec);
        ph.worst.add(winWorst);
        ph.work.add(winWorkN > 0 ? (float) (winWork / winWorkN) : -1);
        float cpu = rate(perf.cpuNs, pWin.cpuNs, sec);
        ph.cpu.add(cpu < 0 ? -1 : cpu / Math.max(1, perf.cores));
        ph.cpuCores.add(cpu < 0 ? -1 : cpu / 100f);
        ph.thread.add(rate(perf.threadNs, pWin.threadNs, sec));
        long df = perf.gpuFrames - pWin.gpuFrames;
        float gms = perf.gpuNs >= 0 && pWin.gpuNs >= 0 && df > 0 ? (perf.gpuNs - pWin.gpuNs) / 1e6f / df : -1;
        ph.gpuMs.add(gms);
        float gp;
        if (perf.gpuBusy >= 0) {
            gp = perf.gpuBusy * 100f;
            ph.busySum += perf.gpuBusy;
            ph.busyN++;
            busySource = perf.gpuBusySource;
        } else {
            gp = gms >= 0 ? gms * winFrames / sec / 10f : -1;
        }
        ph.gpuPct.add(gp);
        if (perf.gpuNs >= 0 && perf.gpuTimeSource.length() > 0) runs[mode].gpuTimeSource = perf.gpuTimeSource;
        pWin.copyFrom(perf);
        winNs = now;
        winFrames = 0;
        winWorst = 0;
        winWork = 0;
        winWorkN = 0;
    }

    private void endMeasure() {
        long now = System.nanoTime();
        if (now - winNs > (long) (WINDOW * 0.5e9f)) closeWindow(now);
        game.platform.perf(perf);
        Phase ph = cur();
        ph.seconds = (now - phaseNs) / 1e9f;
        ph.cpuNs = perf.cpuNs >= 0 && pPhase.cpuNs >= 0 ? perf.cpuNs - pPhase.cpuNs : -1;
        ph.threadNs = perf.threadNs >= 0 && pPhase.threadNs >= 0 ? perf.threadNs - pPhase.threadNs : -1;
        ph.gpuNs = perf.gpuNs >= 0 && pPhase.gpuNs >= 0 ? perf.gpuNs - pPhase.gpuNs : -1;
        ph.gpuFrames = perf.gpuFrames - pPhase.gpuFrames;
        ph.done = true;
        if (phase == CALM) startPhase(HEAVY);
        else startRun(mode + 1);
    }

    /** The demanding part: explosions beside the road ahead, lightning and weapons for the cars. */
    private void effects(float dt) {
        Race r = game.race;
        Car p = r.player;
        Track tr = r.track;
        if (p == null) return;
        fxT += dt;
        if (fxT >= nextBlast) {
            nextBlast += 0.9f;
            int i = tr.wrap(p.idx + 9 + fxRnd.nextInt(6));
            float lat = fxSide * (tr.hwAt(i) + 26 + fxRnd.nextFloat() * 30);
            fxSide = -fxSide;
            r.items.blastFx(tr.offX(i, lat), tr.offY(i, lat), 0, 0.8f + 0.4f * fxRnd.nextFloat());
        }
        if (fxT >= nextBolt) {
            nextBolt += 1.7f;
            int i = tr.wrap(p.idx + 5 + fxRnd.nextInt(5));
            float lat = (fxRnd.nextFloat() * 2 - 1) * (tr.hwAt(i) + 40);
            r.items.boltFx(tr.offX(i, lat), tr.offY(i, lat), 0);
        }
        if (fxT >= nextItem) {
            nextItem += 2.3f;
            Car c = r.cars[fxRnd.nextInt(r.cars.length)];
            if (c.item == Items.NONE) r.items.collect(c, fxRnd.nextBoolean() ? Items.MISSILE : Items.BOMB);
        }
    }

    // ------------------------------------------------------------------ input

    void click(int id) {
        switch (id) {
            case B_START:
            case B_AGAIN:
                game.sfx(Sfx.CLICK, 0.8f);
                start();
                break;
            case B_CANCEL:
                cancel("abgebrochen");
                break;
            case B_SHARE:
                game.platform.share("RC Flitzer – Leistungstest", shareText());
                break;
            case B_BACK:
            case B_DONE:
                back();
                break;
            default:
                break;
        }
    }

    /** Back key: stops a running test, else leaves to the options. */
    void back() {
        if (running()) {
            cancel("abgebrochen");
            return;
        }
        enter(OFF);
        game.show(Game.OPTIONS);
    }

    void key(int code) {
        if (code == Game.KEY_ENTER) {
            if (state == INTRO) click(B_START);
            else if (state == RESULTS) click(B_DONE);
        }
    }

    // ------------------------------------------------------------------ drawing

    /** The test's own pages: start, switching, results. */
    void render(Gfx g) {
        ui.beginFrame();
        float vw = game.vw;
        game.backdrop.draw(g, vw, Backdrop.TRACK_DUSK, 0f, null);
        if (state == RESULTS) {
            results(g);
        } else if (state == INTRO || state == OFF) {
            intro(g);
        } else {
            busy(g);
        }
    }

    private void intro(Gfx g) {
        float vw = game.vw, cx = vw / 2;
        Ui.backButton(g, ui, B_BACK);
        Ui.text(g, "LEISTUNGSTEST", cx, 74, 48, Gfx.ALIGN_CENTER, 0xFFFFD740);
        float l = cx - 470, r = cx + 470;
        Ui.panel(g, l, 104, r, 600, 0xF2F5F7FA);
        float x = l + 40, y = 150;
        Ui.plainText(g, "Das Spiel fährt dieselbe Strecke zweimal von allein:", x, y, 24, Gfx.ALIGN_LEFT, INK, true);
        Ui.plainText(g, "zuerst mit 2D-Grafik, dann mit 3D-Grafik.", x, y + 32, 24, Gfx.ALIGN_LEFT, INK, true);
        y += 84;
        step(g, x, y, "1", "Ruhig, 15 Sekunden", "Seerosenteich bei Sonne, nur ein Auto");
        y += 70;
        step(g, x, y, "2", "Aufwändig, 25 Sekunden",
                "Geisterfriedhof bei Nacht und Regen, vier Autos, Waffen, Explosionen und Blitze");
        y += 84;
        Ui.plainText(g, "Gemessen werden Bilder pro Sekunde, Rechenzeit, CPU-Last und GPU-Last.", x, y, 19, Gfx.ALIGN_LEFT, INK,
                false);
        y += 30;
        Settings st = game.settings;
        Ui.plainText(g, "Grafik „" + Settings.QUALITY[st.quality] + "“ wie in den Optionen, Akkusparmodus während des Tests aus.", x, y,
                19, Gfx.ALIGN_LEFT, INK, false);
        y += 30;
        Ui.plainText(g, "Dauer etwa 2 Minuten. Bitte das Handy so lange nicht bedienen.", x, y, 19, Gfx.ALIGN_LEFT, INK, false);
        if (game.platform.graphics3d() < 0) {
            y += 30;
            Ui.plainText(g, "Dieses Gerät kann keine 3D-Grafik: gemessen wird nur 2D.", x, y, 19, Gfx.ALIGN_LEFT, 0xFFC62828, true);
        }
        Ui.pill(g, ui, B_START, cx - 160, 520, cx + 160, 584, "Test starten", 0xFF43A047, 0xFFFFFFFF, 28);
    }

    private static void step(Gfx g, float x, float y, String n, String head, String text) {
        g.setColor(0xFF1565C0);
        g.fillCircle(x + 18, y - 8, 18);
        g.setColor(0xFFFFFFFF);
        g.text(n, x + 18, y, 22, Gfx.ALIGN_CENTER, true);
        Ui.plainText(g, head, x + 52, y - 4, 22, Gfx.ALIGN_LEFT, INK, true);
        Ui.plainText(g, text, x + 52, y + 24, 18, Gfx.ALIGN_LEFT, INK2, false);
    }

    private void busy(Gfx g) {
        float cx = game.vw / 2;
        Ui.text(g, "LEISTUNGSTEST", cx, 74, 48, Gfx.ALIGN_CENTER, 0xFFFFD740);
        String s;
        if (state == RESTORE) s = "Fertig. Die Grafik wird zurückgestellt ...";
        else s = "Schalte auf " + (runs[Math.min(mode, 1)].is3d ? "3D" : "2D") + "-Grafik um ...";
        Ui.text(g, s, cx, 330, 30, Gfx.ALIGN_CENTER, 0xFFFFFFFF);
        for (int i = 0; i < 8; i++) {
            float a = i * M.TAU / 8 + t * 3f;
            g.setColor(M.withAlpha(0xFFFFFFFF, 60 + 24 * ((i + (int) (t * 8)) % 8)));
            g.fillCircle(cx + M.cos(a) * 34, 420 + M.sin(a) * 34, 6);
        }
        if (state != RESTORE) Ui.plainText(g, "Die Umschaltzeit wird nicht gemessen.", cx, 500, 18, Gfx.ALIGN_CENTER, 0xFFB0BEC5, false);
    }

    /** Status strip with progress and a cancel button, drawn over the loading screen and the race. */
    void overlay(Gfx g) {
        if (!running() || (game.screen != Game.RACE && game.screen != Game.LOADING)) return;
        ui.beginFrame();
        float cx = game.vw / 2, w = 600, top = 104, l = cx - w / 2, r = cx + w / 2;
        g.setColor(0xD910161F);
        g.fillRoundRect(l, top, r, top + 74, 18);
        Run run = runs[Math.min(mode, 1)];
        Ui.plainText(g, "Leistungstest · " + (run.is3d ? "3D" : "2D") + "-Grafik · " + PHASE[phase], l + 20, top + 30, 21,
                Gfx.ALIGN_LEFT, 0xFFFFFFFF, true);
        String sub;
        if (state == MEASURING) {
            int left = (int) Math.ceil(MEASURE[phase] - (System.nanoTime() - phaseNs) / 1e9f);
            sub = "misst noch " + Math.max(0, left) + " s";
        } else if (state == LOAD) {
            sub = "lädt die Strecke (Ladezeit wird gemessen)";
        } else {
            sub = "gleich geht es los";
        }
        Ui.plainText(g, sub, l + 20, top + 56, 17, Gfx.ALIGN_LEFT, 0xFFB0BEC5, false);
        float done = 0, total = 0;
        for (int m = 0; m < runs.length; m++) {
            if (runs[m].is3d && game.platform.graphics3d() < 0) continue;
            for (int p = 0; p < 2; p++) {
                total += MEASURE[p];
                if (runs[m].ph[p].done) done += MEASURE[p];
                else if (m == mode && p == phase && state == MEASURING) done += Math.min(MEASURE[p], (System.nanoTime() - phaseNs) / 1e9f);
            }
        }
        float pl = l + 20, pr = r - 170, py = top + 64;
        g.setColor(0x33FFFFFF);
        g.fillRoundRect(pl + 250, py - 14, pr, py - 6, 4);
        g.setColor(0xFFFFC107);
        g.fillRoundRect(pl + 250, py - 14, pl + 250 + Math.max(8, (pr - pl - 250) * (total > 0 ? done / total : 0)), py - 6, 4);
        Ui.pill(g, ui, B_CANCEL, r - 150, top + 14, r - 16, top + 60, "Abbrechen", 0xFFE53935, 0xFFFFFFFF, 19);
    }

    // ------------------------------------------------------------------ results

    private static String f1(float v) {
        return v < 0 ? "–" : String.format(Locale.GERMANY, "%.1f", v);
    }

    private static String f0(float v) {
        return v < 0 ? "–" : String.format(Locale.GERMANY, "%.0f", v);
    }

    private static final String[] ROWS = {"Bilder/s (Durchschnitt)", "Bilder/s (langsamste 1 %)", "Rechenzeit Spiel je Bild",
            "CPU-Last (alle Kerne)", "CPU belegt (Kerne)", "Spiel-Thread ausgelastet", "GPU-Zeit je Bild", "GPU-Last", "Ladezeit"};

    /** The value of table row `row` for a phase, formatted (with unit). */
    private String cell(int row, Phase ph) {
        if (!ph.done) return "–";
        switch (row) {
            case 0:
                return f1(ph.avgFps());
            case 1:
                return f1(ph.lowFps());
            case 2:
                return ph.workMs() < 0 ? "–" : f1(ph.workMs()) + " ms";
            case 3:
                return ph.cpuPct() < 0 ? "–" : f0(ph.cpuPct()) + " %";
            case 4:
                return f1(ph.cpuCoresUsed());
            case 5:
                return ph.threadPct() < 0 ? "–" : f0(ph.threadPct()) + " %";
            case 6:
                return ph.gpuFrameMs() < 0 ? "–" : f1(ph.gpuFrameMs()) + " ms";
            case 7: {
                float v = ph.gpuLoad();
                if (v < 0) return "–";
                return (ph.busyN > 0 ? "" : "≈ ") + f0(v) + " %";
            }
            default:
                return ph.loadSec < 0 ? "–" : f1(ph.loadSec) + " s";
        }
    }

    private void results(Gfx g) {
        float vw = game.vw, cx = vw / 2;
        Ui.backButton(g, ui, B_BACK);
        Ui.text(g, "LEISTUNGSTEST", cx, 66, 42, Gfx.ALIGN_CENTER, 0xFFFFD740);
        String head = device + (stopNote != null ? "  ·  " + stopNote : "");
        Ui.plainText(g, fit(g, head, vw - 220, 16), cx, 96, 16, Gfx.ALIGN_CENTER, 0xFFCFD8DC, false);
        float tl = 24, tr = Math.min(700, vw * 0.47f);
        table(g, tl, 112, tr, 612);
        charts(g, tr + 16, 112, vw - 24, 612);
        Ui.pill(g, ui, B_SHARE, cx - 330, 628, cx - 110, 690, "Teilen", 0xFF1565C0, 0xFFFFFFFF, 26);
        Ui.pill(g, ui, B_AGAIN, cx - 100, 628, cx + 100, 690, "Nochmal", 0xFF546E7A, 0xFFFFFFFF, 26);
        Ui.pill(g, ui, B_DONE, cx + 110, 628, cx + 330, 690, "Fertig", 0xFF43A047, 0xFFFFFFFF, 26);
    }

    /** Shortens s with an ellipsis until it fits into width w. */
    private static String fit(Gfx g, String s, float w, float size) {
        if (g.textWidth(s, size, false) <= w) return s;
        while (s.length() > 4 && g.textWidth(s + " …", size, false) > w) s = s.substring(0, s.length() - 1);
        return s + " …";
    }

    private void table(Gfx g, float l, float t, float r, float b) {
        Ui.panel(g, l, t, r, b, SURFACE);
        float lab = l + 18, c0 = l + Math.max(206, (r - l) * 0.38f), cw = (r - 14 - c0) / 4f;
        float y = t + 30;
        for (int m = 0; m < 2; m++) {
            float gx = c0 + cw * (m * 2 + 1);
            g.setColor(SERIES[m]);
            String name = (m == 0 ? "2D" : "3D") + "-Grafik";
            float tw = g.textWidth(name, 19, true), x0 = gx - (tw + 20) / 2;
            g.fillRoundRect(x0, y - 15, x0 + 12, y - 3, 3);
            Ui.plainText(g, name, x0 + 20, y, 19, Gfx.ALIGN_LEFT, INK, true);
        }
        y += 26;
        for (int c = 0; c < 4; c++) {
            Ui.plainText(g, PHASE[c % 2], c0 + cw * (c + 0.5f), y, 16, Gfx.ALIGN_CENTER, INK2, false);
        }
        y += 10;
        g.setColor(0xFFB0BEC5);
        g.fillRect(l + 12, y, r - 12, y + 1);
        float rowH = 37;
        for (int i = 0; i < ROWS.length; i++) {
            float ry = y + 4 + i * rowH;
            if (i % 2 == 1) {
                g.setColor(0xFFF3F5F7);
                g.fillRect(l + 12, ry, r - 12, ry + rowH);
            }
            Ui.plainText(g, ROWS[i], lab, ry + 25, 17, Gfx.ALIGN_LEFT, INK, i < 2);
            for (int c = 0; c < 4; c++) {
                Phase ph = runs[c / 2].ph[c % 2];
                Ui.plainText(g, cell(i, ph), c0 + cw * (c + 0.5f), ry + 25, 17, Gfx.ALIGN_CENTER, INK, i < 2);
            }
        }
        // column divider between 2D and 3D
        g.setColor(GRID);
        g.fillRect(c0 + cw * 2 - 1, t + 12, c0 + cw * 2, y + 4 + ROWS.length * rowH);
        float ny = y + 4 + ROWS.length * rowH + 22;
        String[] notes = notes();
        for (int i = 0; i < notes.length && ny < b - 6; i++, ny += 20) {
            Ui.plainText(g, fit(g, notes[i], r - l - 36, 14), lab, ny, 14, Gfx.ALIGN_LEFT, INK2, false);
        }
    }

    /** How the figures were measured, and why a run is missing. */
    private String[] notes() {
        String gt2 = runs[0].gpuTimeSource, gt3 = runs[1].gpuTimeSource;
        String gpu = "GPU-Zeit: 2D " + (gt2.length() > 0 ? gt2 : "nicht messbar") + ", 3D " + (gt3.length() > 0 ? gt3 : "nicht messbar");
        String busy = busySource.length() > 0 ? "GPU-Last vom Grafiktreiber (" + busySource + ")"
                : "GPU-Last: Treiberwert nicht lesbar, „≈“ = aus GPU-Zeit × Bilder/s";
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        out.add(setup + " · Bildwiederholrate " + f0(refreshHz) + " Hz" + (screenW > 0 ? " · " + screenW + "×" + screenH : ""));
        out.add(gpu);
        out.add(busy);
        for (Run r : runs) if (r.note != null) out.add((r.is3d ? "3D" : "2D") + "-Grafik: " + r.note);
        return out.toArray(new String[0]);
    }

    /** Small multiples: frames per second, CPU load and GPU load over time, 2D and 3D in each. */
    private void charts(Gfx g, float l, float t, float r, float b) {
        Ui.panel(g, l, t, r, b, SURFACE);
        // legend
        float lx = l + 22, ly = t + 28;
        for (int m = 0; m < 2; m++) {
            g.setColor(SERIES[m]);
            g.setStrokeWidth(3f);
            g.line(lx, ly - 6, lx + 22, ly - 6);
            Ui.plainText(g, (m == 0 ? "2D" : "3D") + "-Grafik", lx + 30, ly, 16, Gfx.ALIGN_LEFT, INK, true);
            lx += 140;
        }
        Ui.plainText(g, "Zeit in Sekunden, je Punkt 0,5 s", r - 18, ly, 14, Gfx.ALIGN_RIGHT, INK2, false);
        float top = t + 44, h = (b - 10 - top) / 3f;
        float maxFps = refreshHz;
        for (Run run : runs) for (Phase ph : run.ph) for (int i = 0; i < ph.fps.n; i++) maxFps = Math.max(maxFps, ph.fps.v[i]);
        float fpsTop = (float) Math.ceil(maxFps / 30f) * 30f;
        boolean derived = true, anyGpu = false;
        for (Run run : runs) for (Phase ph : run.ph) {
            if (ph.busyN > 0) derived = false;
            for (int i = 0; i < ph.gpuPct.n; i++) anyGpu |= ph.gpuPct.v[i] >= 0;
        }
        chart(g, l, top, r, top + h, "Bilder pro Sekunde", 0, fpsTop, 30, true, false);
        chart(g, l, top + h, r, top + 2 * h, "CPU-Last, % aller Kerne", 1, 100, 50, false, false);
        chart(g, l, top + 2 * h, r, top + 3 * h, anyGpu && derived ? "GPU-Last, % (≈ aus GPU-Zeit)" : "GPU-Last, %", 2, 100, 50,
                false, true);
        if (!anyGpu) {
            String na = "Auf diesem Gerät nicht messbar";
            float tw = g.textWidth(na, 16, false), ty = top + 2.55f * h;
            g.setColor(SURFACE);
            g.fillRect((l + r - tw) / 2 - 10, ty - 17, (l + r + tw) / 2 + 10, ty + 6);
            Ui.plainText(g, na, (l + r) / 2, ty, 16, Gfx.ALIGN_CENTER, INK2, false);
        }
    }

    private final float[] poly = new float[512];

    private Series metric(Phase ph, int k) {
        return k == 0 ? ph.fps : (k == 1 ? ph.cpu : ph.gpuPct);
    }

    /** One small chart: hairline grid, phase divider, a 2px line per run and its name at the end. */
    private void chart(Gfx g, float l, float t, float r, float b, String title, int k, float yMax, float step, boolean first,
                       boolean last) {
        Ui.plainText(g, title, l + 22, t + 18, 16, Gfx.ALIGN_LEFT, INK, true);
        float px0 = l + 56, px1 = r - 54, py0 = t + 30, py1 = b - (last ? 30 : 12);
        float total = MEASURE[0] + MEASURE[1];
        // grid and y labels
        for (float v = 0; v <= yMax + 0.01f; v += step) {
            float y = py1 - (py1 - py0) * v / yMax;
            g.setColor(GRID);
            g.fillRect(px0, y, px1, y + 1);
            Ui.plainText(g, f0(v), px0 - 8, y + 5, 13, Gfx.ALIGN_RIGHT, INK2, false);
        }
        // phase divider and names
        float xd = px0 + (px1 - px0) * MEASURE[0] / total;
        g.setColor(0xFFB0B7BF);
        g.fillRect(xd, py0 - 4, xd + 1, py1);
        if (first) {
            Ui.plainText(g, "ruhig", (px0 + xd) / 2, t + 18, 14, Gfx.ALIGN_CENTER, INK2, false);
            Ui.plainText(g, "aufwändig", (xd + px1) / 2, t + 18, 14, Gfx.ALIGN_CENTER, INK2, false);
        }
        if (last) {
            float[] ticks = {0, MEASURE[0], total};
            for (float tk : ticks) {
                float x = px0 + (px1 - px0) * tk / total;
                Ui.plainText(g, f0(tk) + " s", x, b - 10, 13, Gfx.ALIGN_CENTER, INK2, false);
            }
        }
        // reference line: the display's refresh rate
        if (k == 0) {
            float y = py1 - (py1 - py0) * refreshHz / yMax;
            g.setColor(INK2);
            g.setStrokeWidth(1.5f);
            for (float x = px0; x < px1; x += 10) g.line(x, y, Math.min(px1, x + 6), y);
            Ui.plainText(g, "Bildschirm " + f0(refreshHz) + " Hz", px1 - 4, y - 5, 13, Gfx.ALIGN_RIGHT, INK2, false);
        }
        // series
        float[] endY = new float[2];
        float[] endX = new float[2];
        boolean[] has = new boolean[2];
        for (int m = 0; m < 2; m++) {
            for (int p = 0; p < 2; p++) {
                Phase ph = runs[m].ph[p];
                Series s = metric(ph, k);
                int n = 0;
                for (int i = 0; i < s.n && n < poly.length / 2; i++) {
                    float v = s.v[i];
                    if (v < 0) continue;
                    float tt = (p == 0 ? 0 : MEASURE[0]) + Math.min(ph.t.v[i], MEASURE[p]);
                    float x = px0 + (px1 - px0) * tt / total;
                    float y = py1 - (py1 - py0) * Math.min(v, yMax) / yMax;
                    poly[n * 2] = x;
                    poly[n * 2 + 1] = y;
                    n++;
                }
                if (n == 0) continue;
                g.setColor(SERIES[m]);
                g.setStrokeWidth(2f);
                if (n == 1) g.fillCircle(poly[0], poly[1], 3);
                else g.strokePoly(poly, n, false);
                has[m] = true;
                endX[m] = poly[n * 2 - 2];
                endY[m] = poly[n * 2 - 1];
            }
        }
        // direct labels at the line ends, kept apart; a hairline leads to a label that had to move
        float[] ly = {endY[0], endY[1]};
        if (has[0] && has[1] && Math.abs(ly[0] - ly[1]) < 16) {
            float mid = (ly[0] + ly[1]) / 2, up = ly[0] <= ly[1] ? -8 : 8;
            ly[0] = mid + up;
            ly[1] = mid - up;
        }
        for (int m = 0; m < 2; m++) {
            if (!has[m]) continue;
            g.setColor(SURFACE);
            g.fillCircle(endX[m], endY[m], 6);
            g.setColor(SERIES[m]);
            g.fillCircle(endX[m], endY[m], 4);
            if (Math.abs(ly[m] - endY[m]) > 1) {
                g.setColor(INK2);
                g.setStrokeWidth(1f);
                g.line(endX[m] + 5, endY[m], px1 + 8, ly[m]);
            }
            Ui.plainText(g, m == 0 ? "2D" : "3D", px1 + 12, ly[m] + 5, 14, Gfx.ALIGN_LEFT, INK, true);
        }
    }

    // ------------------------------------------------------------------ sharing

    /** The results as text: summary table and every sample, for the share sheet. */
    String shareText() {
        if (shareCache != null) return shareCache;
        StringBuilder sb = new StringBuilder();
        sb.append("RC Flitzer – Leistungstest ").append(when).append('\n');
        sb.append(device).append('\n');
        for (String n : notes()) sb.append(n).append('\n');
        if (stopNote != null) sb.append("Test ").append(stopNote).append('\n');
        sb.append('\n');
        sb.append(String.format(Locale.GERMANY, "%-28s%14s%14s%14s%14s%n", "", "2D ruhig", "2D aufwändig", "3D ruhig", "3D aufwändig"));
        for (int i = 0; i < ROWS.length; i++) {
            sb.append(String.format(Locale.GERMANY, "%-28s", ROWS[i]));
            for (int c = 0; c < 4; c++) sb.append(String.format(Locale.GERMANY, "%14s", cell(i, runs[c / 2].ph[c % 2])));
            sb.append('\n');
        }
        sb.append("\nVerlauf (je 0,5 s; -1 = nicht messbar)\n");
        sb.append("grafik;phase;t_s;bilder_s;langsamstes_bild_ms;rechenzeit_ms;cpu_prozent;cpu_kerne;spielthread_prozent;gpu_ms;gpu_prozent\n");
        for (Run run : runs) {
            for (int p = 0; p < 2; p++) {
                Phase ph = run.ph[p];
                for (int i = 0; i < ph.t.n; i++) {
                    sb.append(run.is3d ? "3D" : "2D").append(';').append(PHASE[p]);
                    float[] vals = {ph.t.v[i], ph.fps.v[i], ph.worst.v[i], ph.work.v[i], ph.cpu.v[i], ph.cpuCores.v[i], ph.thread.v[i],
                            ph.gpuMs.v[i], ph.gpuPct.v[i]};
                    for (float v : vals) sb.append(';').append(String.format(Locale.ROOT, "%.2f", v));
                    sb.append('\n');
                }
            }
        }
        shareCache = sb.toString();
        return shareCache;
    }

    /** True while the results page shows (desktop tools). */
    boolean showsResults() {
        return state == RESULTS;
    }
}
