package de.rccars.flitzer.core;

/**
 * Top level of the game: screens, input routing and settings. Everything is drawn in a virtual
 * coordinate system that is {@link #VH} units high; its width follows the screen's aspect ratio.
 */
public final class Game {
    public static final float VH = 720f;
    static final int MENU = 0;
    static final int LOADING = 1;
    static final int RACE = 2;

    public static final int KEY_LEFT = 1;
    public static final int KEY_RIGHT = 2;
    public static final int KEY_UP = 3;
    public static final int KEY_DOWN = 4;
    public static final int KEY_ENTER = 5;
    public static final int KEY_BACK = 6;
    public static final int KEY_PAUSE = 7;
    public static final int KEY_FIRE = 8;

    final Platform platform;
    public final Synth synth = new Synth();
    final Settings settings;
    final TrackDef[] defs;
    private final Track[] tracks;
    private final Scenery[] sceneries;
    private final GImage[] thumbs;
    private Thread thumbThread;

    int screen = MENU;
    Race race;
    WorldRenderer world;
    TrackTiles tiles;
    private int tilesTrack = -1;
    float time;
    float scale = 1f, vw = 1280f;
    private int screenW, screenH;

    // background loading of a track's pictures
    private TrackTiles loadingTiles;
    private int loadingTrack = -1;
    private boolean loadDone;
    private float loadT;

    final MenuScreen menu;
    final RaceScreen raceScreen;

    // touch pointers in virtual coordinates
    static final int MAXP = 10;
    final boolean[] pDown = new boolean[MAXP];
    final float[] pX = new float[MAXP], pY = new float[MAXP];
    final int[] pButton = new int[MAXP];

    float tilt;
    boolean kLeft, kRight, kUp, kDown;

    private final int[] evBuf = new int[32];
    private final float[] evVol = new float[32];

    public Game(Platform platform) {
        this.platform = platform;
        settings = new Settings(platform.storage());
        defs = TrackDefs.all();
        tracks = new Track[defs.length];
        sceneries = new Scenery[defs.length];
        thumbs = new GImage[defs.length];
        menu = new MenuScreen(this);
        raceScreen = new RaceScreen(this);
        applyAudio();
        synth.setSong(Music.MENU);
        platform.setTiltEnabled(false);
    }

    private void applyAudio() {
        synth.setEffects(settings.sound);
        synth.setMusicLevel(settings.music ? (screen == RACE ? 0.7f : 1f) : 0f);
        platform.setAudioEnabled(settings.sound || settings.music);
    }

    /** The running race, or null (for tests and tools). */
    public Race race() {
        return race;
    }

    public Settings settings() {
        return settings;
    }

    public float virtualWidth() {
        return vw;
    }

    public float scale() {
        return scale;
    }

    synchronized Track track(int i) {
        if (tracks[i] == null) tracks[i] = new Track(defs[i]);
        return tracks[i];
    }

    synchronized Scenery scenery(int i) {
        if (sceneries[i] == null) sceneries[i] = new Scenery(track(i));
        return sceneries[i];
    }

    /** True while a track is being prepared (for tools that drive the game). */
    public boolean isLoading() {
        return screen == LOADING;
    }

    /** True once all menu pictures are made (for tools that drive the game). */
    public synchronized boolean thumbsReady() {
        for (int i = 0; i < thumbs.length; i++) if (thumbs[i] == null) return false;
        return true;
    }

    /** The menu picture of track i, or null while it is being made. */
    synchronized GImage thumb(int i) {
        return thumbs[i];
    }

    /** Starts making the menu pictures in the background (once the screen size is known). */
    void ensureThumbs(final int widthPx) {
        if (thumbThread != null) return;
        thumbThread = new Thread(new Runnable() {
            @Override
            public void run() {
                int first = settings.track;
                for (int k = 0; k < defs.length; k++) {
                    int i = (first + k) % defs.length;
                    GImage img = TrackTiles.overview(platform, track(i), widthPx);
                    synchronized (Game.this) {
                        thumbs[i] = img;
                    }
                }
            }
        }, "thumbs");
        thumbThread.setPriority(Thread.MIN_PRIORITY);
        thumbThread.start();
    }

    private static int threads() {
        return M.clamp(Runtime.getRuntime().availableProcessors(), 1, 4);
    }

    public boolean wantsTilt() {
        return settings.tilt && screen == RACE;
    }

    public void resize(int w, int h) {
        screenW = w;
        screenH = h;
        scale = h / VH;
        vw = w / scale;
    }

    // ------------------------------------------------------------------ loop

    public void update(float dt) {
        dt = Math.min(dt, 0.1f);
        time += dt;
        switch (screen) {
            case LOADING:
                loadT += dt;
                boolean ready;
                synchronized (this) {
                    ready = loadDone;
                }
                if (ready && loadT > 0.3f) startRaceNow();
                break;
            case RACE:
                raceScreen.update(dt);
                break;
            default:
                menu.update(dt);
                break;
        }
        if (race != null && screen == RACE) {
            if (race.vibrate > 0) {
                platform.vibrate(race.vibrate);
                race.vibrate = 0;
            }
            int n = race.pollEvents(evBuf, evVol);
            for (int i = 0; i < n; i++) {
                sfx(evBuf[i], evVol[i]);
                if (evBuf[i] == Sfx.HIT && evVol[i] > 0.55f) platform.vibrate(25);
            }
        }
    }

    public void render(Gfx g, int w, int h) {
        if (w != screenW || h != screenH) resize(w, h);
        g.save();
        g.scale(scale, scale);
        switch (screen) {
            case LOADING:
                renderLoading(g);
                break;
            case RACE:
                raceScreen.render(g);
                break;
            default:
                menu.render(g);
                break;
        }
        g.restore();
    }

    private void renderLoading(Gfx g) {
        g.setColor(0xFF1B2333);
        g.fillRect(0, 0, vw, VH);
        TrackDef d = defs[settings.track];
        GImage th = thumb(settings.track);
        float cy = VH / 2;
        if (th != null) {
            float tw = 520, thh = tw * th.height() / th.width();
            float tx = vw / 2 - tw / 2, ty = 70;
            g.setColor(0x55000000);
            g.fillRoundRect(tx - 6, ty - 6, tx + tw + 6, ty + thh + 6, 12);
            g.image(th, 0, 0, th.width(), th.height(), tx, ty, tw, thh);
            cy = ty + thh + 70;
        }
        Ui.text(g, d.name, vw / 2, cy, 50, Gfx.ALIGN_CENTER, 0xFFFFFFFF);
        Ui.plainText(g, d.subtitle, vw / 2, cy + 36, 22, Gfx.ALIGN_CENTER, 0xFFB0BEC5, false);
        TrackTiles lt = loadingTiles;
        float p = lt != null ? lt.progress() : 1f;
        float w = 360, by = cy + 64;
        g.setColor(0x33FFFFFF);
        g.fillRoundRect(vw / 2 - w / 2, by, vw / 2 + w / 2, by + 14, 7);
        g.setColor(0xFFFFC107);
        g.fillRoundRect(vw / 2 - w / 2, by, vw / 2 - w / 2 + Math.max(14, w * p), by + 14, 7);
        Ui.plainText(g, "Strecke wird aufgebaut ...", vw / 2, by + 44, 18, Gfx.ALIGN_CENTER, 0xFF90A4AE, false);
    }

    // ------------------------------------------------------------------ screen changes

    void startRace() {
        settings.save();
        screen = LOADING;
        loadT = 0;
        sfx(Sfx.CLICK, 1f);
        final int ti = settings.track;
        synchronized (this) {
            if (tiles != null && tilesTrack == ti) {
                loadDone = true;
                return;
            }
            if (tiles != null) {
                tiles.dispose();
                tiles = null;
                tilesTrack = -1;
            }
            loadDone = false;
            loadingTrack = ti;
            // as sharp as the screen shows the track at normal zoom; TrackTiles caps it by memory
            loadingTiles = new TrackTiles(platform, track(ti), scenery(ti), scale * VH / 560f);
        }
        final TrackTiles tt = loadingTiles;
        Thread th = new Thread(new Runnable() {
            @Override
            public void run() {
                tt.buildAll(threads());
                synchronized (Game.this) {
                    if (tt.cancelled()) tt.dispose();
                    else loadDone = true;
                }
            }
        }, "loader");
        th.setPriority(Thread.NORM_PRIORITY - 1);
        th.start();
    }

    private void cancelLoading() {
        synchronized (this) {
            if (loadingTiles != null) {
                if (loadDone) loadingTiles.dispose();
                else loadingTiles.cancel();
            }
            loadingTiles = null;
            loadDone = false;
        }
    }

    private void startRaceNow() {
        synchronized (this) {
            if (loadingTiles != null) {
                tiles = loadingTiles;
                tilesTrack = loadingTrack;
                loadingTiles = null;
            }
            loadDone = false;
        }
        newRace();
        screen = RACE;
        synth.setSong(1 + defs[tilesTrack].theme);
        applyAudio();
        platform.setTiltEnabled(settings.tilt);
        clearPointers();
    }

    private void newRace() {
        race = new Race(track(tilesTrack), CarSpec.ALL[settings.car], CarSpec.COLORS[settings.color], settings.laps(),
                settings.difficulty, true, System.nanoTime());
        world = new WorldRenderer(race, scenery(tilesTrack), tiles);
        raceScreen.begin();
    }

    void restartRace() {
        newRace();
        clearPointers();
    }

    void toMenu() {
        if (screen == LOADING) cancelLoading();
        screen = MENU;
        race = null;
        world = null;
        // keep the pictures of the last track: starting it again is then instant
        synth.setEngine(0, 0, false);
        synth.setSkid(0);
        synth.setSurface(Track.ROAD, 0);
        synth.setOther(0, 0, 0, 1);
        synth.setOther(1, 0, 0, 1);
        synth.setDuck(1f);
        synth.setSong(Music.MENU);
        applyAudio();
        platform.setTiltEnabled(false);
        clearPointers();
    }

    void setSound(boolean on) {
        settings.sound = on;
        applyAudio();
        settings.save();
    }

    void setMusic(boolean on) {
        settings.music = on;
        applyAudio();
        settings.save();
    }

    void sfx(int id, float vol) {
        if (settings.sound) synth.play(id, vol);
    }

    // ------------------------------------------------------------------ input

    private void clearPointers() {
        for (int i = 0; i < MAXP; i++) {
            pDown[i] = false;
            pButton[i] = -1;
        }
    }

    private Ui activeUi() {
        return screen == RACE ? raceScreen.ui : menu.ui;
    }

    public void touchDown(int id, float x, float y) {
        if (id < 0 || id >= MAXP) return;
        pDown[id] = true;
        pX[id] = x / scale;
        pY[id] = y / scale;
        if (screen == LOADING) {
            pButton[id] = -1;
            return;
        }
        Ui ui = activeUi();
        int b = ui.hit(pX[id], pY[id]);
        pButton[id] = b;
        if (b >= 0) ui.press(b);
    }

    public void touchMove(int id, float x, float y) {
        if (id < 0 || id >= MAXP || !pDown[id]) return;
        pX[id] = x / scale;
        pY[id] = y / scale;
    }

    public void touchUp(int id, float x, float y) {
        if (id < 0 || id >= MAXP) return;
        pX[id] = x / scale;
        pY[id] = y / scale;
        pDown[id] = false;
        int b = pButton[id];
        pButton[id] = -1;
        if (b < 0 || screen == LOADING) return;
        Ui ui = activeUi();
        ui.press(-1);
        if (ui.hit(pX[id], pY[id]) == b) {
            if (screen == RACE) raceScreen.click(b);
            else menu.click(b);
        }
    }

    public void touchCancelAll() {
        clearPointers();
        menu.ui.press(-1);
        raceScreen.ui.press(-1);
    }

    public void key(int code, boolean down) {
        switch (code) {
            case KEY_LEFT:
                kLeft = down;
                break;
            case KEY_RIGHT:
                kRight = down;
                break;
            case KEY_UP:
                kUp = down;
                break;
            case KEY_DOWN:
                kDown = down;
                break;
            default:
                break;
        }
        if (!down) return;
        if (screen == MENU) menu.key(code);
        else if (screen == RACE) raceScreen.key(code);
    }

    /** Steering from the tilt sensor, -1 (left) .. 1 (right). */
    public void setTilt(float steer) {
        tilt = steer;
    }

    /** Back button. Returns false if the app should close. */
    public boolean back() {
        if (screen == MENU) return false;
        if (screen == RACE) raceScreen.back();
        else if (screen == LOADING) toMenu();
        return true;
    }

    /** The app goes to the background. */
    public void onPause() {
        if (screen == RACE) raceScreen.autoPause();
        clearPointers();
        settings.save();
    }
}
