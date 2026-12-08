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

    final Platform platform;
    public final Synth synth = new Synth();
    final Settings settings;
    final TrackDef[] defs;
    private final Track[] tracks;
    GImage[] thumbs;

    int screen = MENU;
    Race race;
    TrackTiles tiles;
    private int tilesTrack = -1;
    float time;
    float scale = 1f, vw = 1280f;
    private int screenW, screenH;
    private int loadingFrames;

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
        menu = new MenuScreen(this);
        raceScreen = new RaceScreen(this);
        platform.setAudioEnabled(settings.sound);
        platform.setTiltEnabled(false);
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

    Track track(int i) {
        if (tracks[i] == null) tracks[i] = new Track(defs[i]);
        return tracks[i];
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
                if (++loadingFrames >= 3) startRaceNow();
                break;
            case RACE:
                raceScreen.update(dt);
                break;
            default:
                menu.update(dt);
                break;
        }
        if (race != null && screen == RACE) {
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
        Ui.text(g, d.name, vw / 2, VH / 2 - 20, 54, Gfx.ALIGN_CENTER, 0xFFFFFFFF);
        Ui.text(g, "Strecke wird aufgebaut ...", vw / 2, VH / 2 + 40, 26, Gfx.ALIGN_CENTER, 0xFFB0BEC5);
        float w = 300, p = (loadingFrames % 30) / 30f;
        g.setColor(0x33FFFFFF);
        g.fillRoundRect(vw / 2 - w / 2, VH / 2 + 70, vw / 2 + w / 2, VH / 2 + 82, 6);
        g.setColor(0xFFFFC107);
        float x = vw / 2 - w / 2 + p * (w - 60);
        g.fillRoundRect(x, VH / 2 + 70, x + 60, VH / 2 + 82, 6);
    }

    // ------------------------------------------------------------------ screen changes

    void startRace() {
        settings.save();
        screen = LOADING;
        loadingFrames = 0;
        sfx(Sfx.CLICK, 1f);
    }

    private void startRaceNow() {
        Track t = track(settings.track);
        if (tiles == null || tilesTrack != settings.track) {
            if (tiles != null) tiles.dispose();
            tiles = new TrackTiles(platform, t, scale);
            tilesTrack = settings.track;
        }
        race = new Race(t, CarSpec.ALL[settings.car], CarSpec.COLORS[settings.color], settings.laps(),
                settings.difficulty, true, System.nanoTime());
        raceScreen.begin();
        screen = RACE;
        platform.setTiltEnabled(settings.tilt);
        clearPointers();
    }

    void restartRace() {
        race = new Race(track(settings.track), CarSpec.ALL[settings.car], CarSpec.COLORS[settings.color],
                settings.laps(), settings.difficulty, true, System.nanoTime());
        raceScreen.begin();
        clearPointers();
    }

    void toMenu() {
        screen = MENU;
        race = null;
        if (tiles != null) {
            tiles.dispose();
            tiles = null;
            tilesTrack = -1;
        }
        synth.setEngine(0, 0, false);
        synth.setSkid(0);
        synth.setOther(0, 0);
        platform.setTiltEnabled(false);
        clearPointers();
    }

    void setSound(boolean on) {
        settings.sound = on;
        platform.setAudioEnabled(on);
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
        return true;
    }

    /** The app goes to the background. */
    public void onPause() {
        if (screen == RACE) raceScreen.autoPause();
        clearPointers();
        settings.save();
    }
}
