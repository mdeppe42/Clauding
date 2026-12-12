package de.rccars.flitzer.core;

import java.util.HashMap;

/**
 * Top level of the game: screens, input routing, settings and the race setup (mode, track variant,
 * weather, championship). Everything is drawn in a virtual coordinate system that is {@link #VH} units
 * high; its width follows the screen's aspect ratio.
 */
public final class Game {
    public static final float VH = 720f;
    static final int MENU = 0;
    static final int LOADING = 1;
    static final int RACE = 2;
    static final int OPTIONS = 3;
    static final int GARAGE = 4;
    static final int CHALLENGES = 5;
    static final int EDITOR = 6;
    static final int DESIGN = 7;
    static final int CEREMONY = 8;
    static final int BENCH = 9;
    static final int MULTI = 10;
    /** First start: the player chooses a name. */
    static final int NAME = 11;

    public static final int KEY_LEFT = 1;
    public static final int KEY_RIGHT = 2;
    public static final int KEY_UP = 3;
    public static final int KEY_DOWN = 4;
    public static final int KEY_ENTER = 5;
    public static final int KEY_BACK = 6;
    public static final int KEY_PAUSE = 7;
    public static final int KEY_FIRE = 8;
    public static final int KEY_TURBO = 9;

    /** Weather of the championship races, by race number. */
    static final int[] CUP_WEATHER = {Settings.SUN, Settings.RAIN, Settings.SUN, Settings.EVENING, Settings.SUN, Settings.RAIN,
            Settings.EVENING, Settings.SUN};
    static final int[] CUP_POINTS = {10, 6, 4, 2};
    /** Championship prize money: per race for places 1 to 3, and for the final standing. */
    static final int[] RACE_PRIZE = {60, 40, 25}, FINAL_PRIZE = {250, 150, 90, 40};
    private static final float[] PRIZE_DIFF = {0.8f, 1f, 1.3f};

    /** Prize money for place (1..) in a championship race at difficulty diff. */
    public static int racePrize(int place, int diff) {
        if (place < 1 || place > RACE_PRIZE.length) return 0;
        return Math.round(RACE_PRIZE[place - 1] * PRIZE_DIFF[M.clamp(diff, 0, 2)]);
    }

    /** Prize money for the final standing rank (1..4) of a championship at difficulty diff. */
    public static int finalPrize(int rank, int diff) {
        if (rank < 1 || rank > FINAL_PRIZE.length) return 0;
        return Math.round(FINAL_PRIZE[rank - 1] * PRIZE_DIFF[M.clamp(diff, 0, 2)]);
    }

    final Platform platform;
    public final Synth synth = new Synth();
    final Settings settings;
    /**
     * Built-in tracks, then the custom tracks of the library (null while one cannot be driven), then the
     * track of a multiplayer game (null while there is none).
     */
    TrackDef[] defs;
    /**
     * A fixed number per entry of defs, for the caches: the index of a built-in track, LIB_UID plus the id of
     * a custom track, NET_UID plus a counter for the multiplayer track. Deleting a track shifts the indices
     * behind it, not these.
     */
    private int[] uids;
    private static final int LIB_UID = 1000, NET_UID = 1000000;
    /** The drivable tracks built from the library, by uid (built once, again after a change). */
    private final HashMap<Integer, TrackDef> libDefs = new HashMap<Integer, TrackDef>();
    private TrackDef netDef;
    private int netUid = NET_UID;
    private final HashMap<Integer, Track> tracks = new HashMap<Integer, Track>();
    private final HashMap<Integer, Scenery> sceneries = new HashMap<Integer, Scenery>();
    /** The definition each cached track and scenery was made from (a changed track is made again). */
    private final HashMap<Integer, TrackDef> trackSrc = new HashMap<Integer, TrackDef>();
    private final HashMap<Integer, Track> scenerySrc = new HashMap<Integer, Track>();
    private final HashMap<Integer, GImage> thumbs = new HashMap<Integer, GImage>();
    private final HashMap<Integer, TrackDef> thumbSrc = new HashMap<Integer, TrackDef>();
    private Thread thumbThread;
    private int thumbWidth;

    int screen = MENU;
    Race race;
    WorldRenderer world;
    /** The 3D ground and built parts of the last track. */
    Ground3 ground3;
    Struct3 struct3;
    private int ground3Key = -1;
    private Ground3 loadingGround3;
    private Struct3 loadingStruct3;
    float time;
    float scale = 1f, vw = 1280f;
    private int screenW, screenH;

    // the race being set up / driven
    int curTrack, curVariant, curMode, curWeather, curLaps, curDifficulty;

    // background loading of a track's ground and models
    private int loadingKey = -1;
    private boolean loadDone;
    private float loadT;
    private int loadGen;
    // the race being loaded
    private Race pendingRace;
    private long rosterSeed;
    /** The player's own designs of the three cars. */
    final Design[] designs = new Design[CarSpec.ALL.length];

    final MenuScreen menu;
    final RaceScreen raceScreen;
    final OptionsScreen options;
    final GarageScreen garage;
    /** The painted scenes behind the menus. */
    final Backdrop backdrop = new Backdrop(this);
    final CeremonyScreen ceremony = new CeremonyScreen(this);
    /** The performance test (options). */
    final Bench bench = new Bench(this);
    final ChallengesScreen challenges;
    final EditorScreen editor;
    final DesignScreen design;
    /** Multiplayer: the connection, the room and the link of a race with others. */
    final NetPlay net = new NetPlay(this);
    final MultiScreen multi;
    final NameScreen name;
    /** Where the editor's test drive returns to. */
    boolean testDrive;

    // touch pointers in virtual coordinates
    static final int MAXP = 10;
    final boolean[] pDown = new boolean[MAXP];
    final float[] pX = new float[MAXP], pY = new float[MAXP];
    final int[] pButton = new int[MAXP];

    float tilt;
    boolean kLeft, kRight, kUp, kDown, kTurbo;

    private final int[] evBuf = new int[32];
    private final float[] evVol = new float[32];

    public Game(Platform platform) {
        this.platform = platform;
        settings = new Settings(platform.storage());
        rebuildDefs();
        for (int i = 0; i < designs.length; i++) designs[i] = Design.load(settings, i);
        // a championship saved by an older version: it goes on with the car chosen now
        if (settings.cupRace >= 0 && settings.cupCar < 0) {
            lockCupCar();
            settings.saveCup();
        }
        Proj.setSun(Settings.SUN, false);
        if (defs[settings.track] == null) settings.track = 0;
        menu = new MenuScreen(this);
        raceScreen = new RaceScreen(this);
        options = new OptionsScreen(this);
        garage = new GarageScreen(this);
        challenges = new ChallengesScreen(this);
        editor = new EditorScreen(this);
        design = new DesignScreen(this);
        multi = new MultiScreen(this);
        name = new NameScreen(this);
        if (!settings.nameSet) show(NAME);
        applyAudio();
        applyQuality();
        synth.setSong(Music.MENU);
        platform.setTiltEnabled(false);
    }

    void applyAudio() {
        synth.setEffects(settings.sound);
        synth.setMusicLevel(settings.music ? (screen == RACE ? 0.7f : 1f) : 0f);
        synth.setRain(screen == RACE && race != null && race.weather == Settings.RAIN ? 1f : 0f);
        platform.setAudioEnabled(settings.sound || settings.music);
    }

    /** Graphics quality and battery saver: particle count and effects. */
    void applyQuality() {
        float[] dens = {0.45f, 0.75f, 1f};
        Particles.density = dens[settings.quality] * (settings.battery ? 0.6f : 1f);
        if (world != null) world.quality = effectiveQuality();
        if (world != null && world.w3 != null) world.w3.quality = effectiveQuality();
    }

    int effectiveQuality() {
        return settings.battery ? Math.min(1, settings.quality) : settings.quality;
    }

    /** Milliseconds between frames the host should keep (0 = every display refresh). */
    public int frameIntervalMs() {
        return settings.battery ? 33 : 0;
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

    // ------------------------------------------------------------------ tracks

    /** Built-in and custom tracks (the menu's list; the multiplayer track comes after them). */
    int trackCount() {
        return TrackDefs.count() + settings.lib.size();
    }

    boolean hasTrack(int i) {
        return i >= 0 && i < defs.length && defs[i] != null;
    }

    boolean isCustom(int i) {
        return i >= TrackDefs.count();
    }

    /** The place of the multiplayer track in defs. */
    int netTrack() {
        return defs.length - 1;
    }

    /** The library entry of track i, or null for a built-in or the multiplayer track. */
    TrackLib.Entry libEntry(int i) {
        int k = i - TrackDefs.count();
        return k >= 0 && k < settings.lib.size() ? settings.lib.get(k) : null;
    }

    /** The index of a library entry in defs. */
    int trackIndex(TrackLib.Entry e) {
        return TrackDefs.count() + settings.lib.indexOf(e);
    }

    /** The next track of the menu's list that can be driven, going in direction dir. */
    int stepTrack(int from, int dir) {
        int n = trackCount();
        int i = M.clamp(from, 0, n - 1);
        for (int k = 0; k < n; k++) {
            i = ((i + dir) % n + n) % n;
            if (defs[i] != null) return i;
        }
        return from;
    }

    /** Fills defs anew from the built-in tracks, the library and the multiplayer track. */
    synchronized void rebuildDefs() {
        int nb = TrackDefs.count();
        TrackLib lib = settings.lib;
        TrackDef[] d = new TrackDef[nb + lib.size() + 1];
        int[] u = new int[d.length];
        for (int i = 0; i < nb; i++) {
            d[i] = defs != null ? defs[i] : TrackDefs.get(i);
            u[i] = i;
        }
        for (int k = 0; k < lib.size(); k++) {
            TrackLib.Entry e = lib.get(k);
            int uid = LIB_UID + e.id;
            if (!libDefs.containsKey(uid)) libDefs.put(uid, Editor.libDef(e));
            d[nb + k] = libDefs.get(uid);
            u[nb + k] = uid;
        }
        d[d.length - 1] = netDef;
        u[d.length - 1] = netUid;
        defs = d;
        uids = u;
    }

    /**
     * Multiplayer: the custom track of the next race. One from the own library (the same layout) is driven
     * as itself, with its records; any other gets the place after the library. Returns its index.
     */
    int useNetTrack(String layout, String title, String author) {
        TrackLib.Entry own = settings.lib.findLayout(layout);
        if (own != null && hasTrack(trackIndex(own))) return trackIndex(own);
        Editor e = Editor.decode(layout);
        if (e == null || e.validate() != null) return -1;
        synchronized (this) {
            netDef = e.build(title, author, true);
            netUid++;
            rebuildDefs();
            return netTrack();
        }
    }

    synchronized Track track(int i, int variant) {
        return trackFor(uids[i], defs[i], variant);
    }

    private synchronized Track trackFor(int uid, TrackDef def, int variant) {
        int key = uid * 4 + variant;
        Track t = tracks.get(key);
        if (t == null || trackSrc.get(key) != def) {
            if (variant != 0) {
                // keep the normal layouts and only the most recent variant
                java.util.Iterator<Integer> it = tracks.keySet().iterator();
                while (it.hasNext()) {
                    int k = it.next();
                    if (k % 4 != 0) {
                        it.remove();
                        trackSrc.remove(k);
                        sceneries.remove(k);
                        scenerySrc.remove(k);
                    }
                }
            }
            t = new Track(Variants.make(def, variant));
            tracks.put(key, t);
            trackSrc.put(key, def);
            if (uid >= LIB_UID) {
                // of the custom tracks only the last few stay made (there may be many)
                customTracks.remove(Integer.valueOf(uid));
                customTracks.add(uid);
                while (customTracks.size() > CUSTOM_TRACKS) forget(customTracks.remove(0));
            }
        }
        return t;
    }

    private static final int CUSTOM_TRACKS = 3;
    private final java.util.ArrayList<Integer> customTracks = new java.util.ArrayList<Integer>();

    /** Drops the cached tracks and sceneries made for uid. */
    private void forget(int uid) {
        for (int v = 0; v < 4; v++) {
            tracks.remove(uid * 4 + v);
            trackSrc.remove(uid * 4 + v);
            sceneries.remove(uid * 4 + v);
            scenerySrc.remove(uid * 4 + v);
        }
    }

    synchronized Scenery scenery(int i, int variant) {
        int key = uids[i] * 4 + variant;
        Track tr = track(i, variant);
        Scenery s = sceneries.get(key);
        if (s == null || scenerySrc.get(key) != tr) {
            s = new Scenery(tr);
            sceneries.put(key, s);
            scenerySrc.put(key, tr);
        }
        return s;
    }

    /** A custom track was added, changed, renamed or deleted: the list and everything made from it anew. */
    void customChanged(TrackLib.Entry e, boolean layoutChanged) {
        int uid = LIB_UID + e.id;
        synchronized (this) {
            libDefs.remove(uid);
            forget(uid);
            customTracks.remove(Integer.valueOf(uid));
            thumbs.remove(uid);
            thumbSrc.remove(uid);
            customThumbs.remove(Integer.valueOf(uid));
            if (ground3 != null && ground3Key / 10 / 3 / 4 == uid) {
                releaseTrack3();
                ground3.dispose();
                ground3 = null;
                struct3 = null;
                ground3Key = -1;
            }
            rebuildDefs();
        }
        if (layoutChanged) settings.clearRecords(e);
        if (!hasTrack(settings.track) || settings.track >= trackCount()) settings.track = 0;
        ensureThumbs(thumbWidth);
        net.libChanged();
    }

    /** Takes a track out of the library, with its records; the menu's choice stays on the same track. */
    void deleteCustom(TrackLib.Entry e) {
        int idx = trackIndex(e);
        int cur = settings.track;
        settings.forgetTrack(e);
        settings.lib.remove(e);
        customChanged(e, false);
        if (cur == idx) settings.track = 0;
        else if (cur > idx && cur < trackCount() + 1) settings.track = cur - 1;
        if (!hasTrack(settings.track)) settings.track = 0;
        settings.save();
    }

    /** True while a track is being prepared (for tools that drive the game). */
    public boolean isLoading() {
        return screen == LOADING;
    }

    /** Custom tracks get their menu picture only once it is shown, and only this many are kept. */
    private static final int CUSTOM_THUMBS = 4;
    private final java.util.ArrayList<Integer> customThumbs = new java.util.ArrayList<Integer>();
    /** The custom track whose picture was asked for last (-1 = none). */
    private int wantThumb = -1;

    private boolean thumbMissing(int i) {
        return defs[i] != null && thumbSrc.get(uids[i]) != defs[i];
    }

    /** True once the pictures of the built-in tracks (and of the custom track shown) are made (for tools). */
    public synchronized boolean thumbsReady() {
        for (int i = 0; i < TrackDefs.count(); i++) if (thumbMissing(i)) return false;
        for (int i = TrackDefs.count(); i < defs.length; i++) if (uids[i] == wantThumb && thumbMissing(i)) return false;
        return true;
    }

    /** The menu picture of track i, or null while it is being made (a custom track's is made now). */
    synchronized GImage thumb(int i) {
        if (i < 0 || i >= defs.length || defs[i] == null) return null;
        if (thumbMissing(i)) {
            if (i >= TrackDefs.count() && wantThumb != uids[i]) {
                wantThumb = uids[i];
                ensureThumbs(thumbWidth);
            }
            return null;
        }
        return thumbs.get(uids[i]);
    }

    /** Makes the missing menu pictures in the background (once the screen size is known). */
    void ensureThumbs(final int widthPx) {
        if (widthPx <= 0) return;
        thumbWidth = widthPx;
        if (thumbThread != null && thumbThread.isAlive()) return;
        thumbThread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (true) {
                    int uid = -1;
                    TrackDef d = null;
                    synchronized (Game.this) {
                        // the built-in tracks, starting with the chosen one, then the custom track asked for
                        int nb = TrackDefs.count();
                        int first = M.clamp(settings.track, 0, nb - 1);
                        for (int k = 0; k < nb && d == null; k++) {
                            int i = (first + k) % nb;
                            if (thumbMissing(i)) {
                                uid = uids[i];
                                d = defs[i];
                            }
                        }
                        for (int i = nb; i < defs.length && d == null; i++) {
                            if (uids[i] == wantThumb && thumbMissing(i)) {
                                uid = uids[i];
                                d = defs[i];
                            }
                        }
                    }
                    if (d == null) return;
                    Track t = trackFor(uid, d, 0);
                    GImage img = TrackArt.overview(platform, t, widthPx);
                    synchronized (Game.this) {
                        thumbs.put(uid, img);
                        thumbSrc.put(uid, d);
                        if (uid >= LIB_UID) {
                            customThumbs.remove(Integer.valueOf(uid));
                            customThumbs.add(uid);
                            while (customThumbs.size() > CUSTOM_THUMBS) {
                                int old = customThumbs.remove(0);
                                thumbs.remove(old);
                                thumbSrc.remove(old);
                            }
                        }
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
        return settings.tilt() && screen == RACE;
    }

    public void resize(int w, int h) {
        screenW = w;
        screenH = h;
        scale = h / VH;
        vw = w / scale;
    }

    // ------------------------------------------------------------------ loop

    public void update(float dt) {
        bench.frameBegin();
        dt = Math.min(dt, 0.1f);
        time += dt;
        bench.tick(dt);
        net.update(dt);
        switch (screen) {
            case BENCH:
                break;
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
            case OPTIONS:
                options.update(dt);
                break;
            case GARAGE:
                garage.update(dt);
                break;
            case CHALLENGES:
                challenges.update(dt);
                break;
            case EDITOR:
                editor.update(dt);
                break;
            case DESIGN:
                design.update(dt);
                break;
            case CEREMONY:
                ceremony.update(dt);
                break;
            case MULTI:
                multi.update(dt);
                break;
            case NAME:
                name.update(dt);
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

    int screenW() {
        return screenW;
    }

    int screenH() {
        return screenH;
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
            case OPTIONS:
                options.render(g);
                break;
            case GARAGE:
                garage.render(g);
                break;
            case CHALLENGES:
                challenges.render(g);
                break;
            case EDITOR:
                editor.render(g);
                break;
            case DESIGN:
                design.render(g);
                break;
            case CEREMONY:
                ceremony.render(g);
                break;
            case BENCH:
                bench.render(g);
                break;
            case MULTI:
                multi.render(g);
                break;
            case NAME:
                name.render(g);
                break;
            default:
                menu.render(g);
                break;
        }
        bench.overlay(g);
        g.restore();
        bench.frameEnd();
    }

    private void renderLoading(Gfx g) {
        g.setColor(0xFF1B2333);
        g.fillRect(0, 0, vw, VH);
        TrackDef d = defs[curTrack];
        GImage th = thumb(curTrack);
        float cy = VH / 2;
        if (th != null) {
            float tw = 520, thh = tw * th.height() / th.width();
            float tx = vw / 2 - tw / 2, ty = 70;
            g.setColor(0x55000000);
            g.fillRoundRect(tx - 6, ty - 6, tx + tw + 6, ty + thh + 6, 12);
            boolean mirror = (curVariant & Variants.MIRROR) != 0;
            g.save();
            if (mirror) {
                g.translate(tx * 2 + tw, 0);
                g.scale(-1, 1);
            }
            g.image(th, 0, 0, th.width(), th.height(), tx, ty, tw, thh);
            g.restore();
            cy = ty + thh + 70;
        }
        Ui.text(g, d.name, vw / 2, cy, 50, Gfx.ALIGN_CENTER, 0xFFFFFFFF);
        String sub = curMode == Settings.MODE_CUP
                ? "Meisterschaft · Rennen " + (Math.max(0, settings.cupRace) + 1) + " von " + settings.cupTracks.length
                : curMode == Settings.MODE_MULTI ? "Mehrspieler · " + net.peers.size() + " Spieler" : d.subtitle;
        if (curVariant != 0) sub += "  ·  " + Settings.VARIANTS[curVariant];
        if (curWeather != Settings.SUN) sub += "  ·  " + Settings.WEATHER[curWeather];
        Ui.plainText(g, sub, vw / 2, cy + 36, 22, Gfx.ALIGN_CENTER, 0xFFB0BEC5, false);
        Ground3 lg = loadingGround3;
        float p = lg != null ? lg.progress() : 1f;
        float w = 360, by = cy + 64;
        g.setColor(0x33FFFFFF);
        g.fillRoundRect(vw / 2 - w / 2, by, vw / 2 + w / 2, by + 14, 7);
        g.setColor(0xFFFFC107);
        g.fillRoundRect(vw / 2 - w / 2, by, vw / 2 - w / 2 + Math.max(14, w * p), by + 14, 7);
        Ui.plainText(g, "Strecke wird aufgebaut ...", vw / 2, by + 44, 18, Gfx.ALIGN_CENTER, 0xFF90A4AE, false);
    }

    // ------------------------------------------------------------------ screen changes

    void show(int s) {
        screen = s;
        clearPointers();
        if (s == MENU) menu.ui.press(-1);
        if (s == MULTI) multi.open();
        if (s == NAME) name.open();
    }

    /** The car with the player's free multiplayer tuning. */
    CarSpec multiTuned(int car) {
        return CarSpec.ALL[car].tuned(settings.mpUpgrade(car, Settings.UP_TIRES), settings.mpUpgrade(car, Settings.UP_MOTOR),
                settings.mpUpgrade(car, Settings.UP_BATTERY), settings.mpUpgrade(car, Settings.UP_CHARGER));
    }

    /** The player chose a name: own tracks made before get it as their author. */
    void ownTracksNamed(String player) {
        if (!settings.lib.nameOwnTracks(player)) return;
        synchronized (this) {
            libDefs.clear();
            rebuildDefs();
        }
    }

    /** Multiplayer: the host started a race; this phone loads it with the common seed. */
    void startNetRace(int track, int variant, int weather, int laps, int difficulty, long seed) {
        if (screen == LOADING) cancelLoading();
        if (screen == RACE && race != null) {
            race.stopReplay();
            releaseWorld3();
        }
        settings.save();
        testDrive = false;
        curMode = Settings.MODE_MULTI;
        curTrack = hasTrack(track) ? track : 0;
        curVariant = variant;
        curWeather = weather;
        curLaps = laps;
        curDifficulty = difficulty;
        screen = LOADING;
        loadT = 0;
        backdrop.trim();
        sfx(Sfx.CLICK, 1f);
        setRaceLight();
        rosterSeed = seed;
        loadGl(createRace(rosterSeed));
    }

    /** Multiplayer: the room was entered (from the car choice or a reconnect): the lobby shows. */
    void netRoomEntered() {
        if (screen != RACE && screen != LOADING && screen != MULTI) show(MULTI);
    }

    /** The app closes: leave a multiplayer game and close an own one. */
    public void netShutdown() {
        net.disconnect();
    }

    /** Multiplayer: from the race back to the room. */
    void toLobby() {
        if (screen != RACE && screen != LOADING) net.raceLeft();
        toMenu();
        show(MULTI);
    }

    /** Takes the race setup from the menu (or the championship) and loads the track. */
    void startRace() {
        if (settings.mode == Settings.MODE_MULTI) {
            // races with others are started by the host in the room
            show(MULTI);
            return;
        }
        settings.save();
        testDrive = false;
        curMode = settings.mode;
        if (curMode == Settings.MODE_CUP) {
            if (settings.cupRace < 0) newCup();
            curTrack = settings.cupTrack();
            curVariant = 0;
            curWeather = CUP_WEATHER[settings.cupRace % CUP_WEATHER.length];
            curLaps = 3;
            curDifficulty = settings.cupDifficulty;
        } else {
            curTrack = hasTrack(settings.track) ? settings.track : 0;
            curVariant = settings.variant;
            curWeather = settings.weather;
            curLaps = settings.laps();
            curDifficulty = settings.difficulty;
        }
        load();
    }

    /** Loads a race for the performance test (its setup comes from {@link Bench#createRace}). */
    void loadBench(int track, int weather) {
        testDrive = false;
        curMode = Settings.MODE_RACE;
        curTrack = track;
        curVariant = 0;
        curWeather = weather;
        curLaps = 99;
        curDifficulty = 2;
        load();
    }

    /** Starts the performance test at once (desktop tools). */
    public void startBenchmark() {
        bench.start();
    }

    /** While the performance test drives. */
    public boolean benchmarkRunning() {
        return bench.running();
    }

    /** The performance test is done and shows its results. */
    public boolean benchmarkDone() {
        return bench.showsResults();
    }

    /** The results of the performance test as text. */
    public String benchmarkText() {
        return bench.shareText();
    }

    /** Test drive of the editor's track (slot). */
    void startTestDrive(TrackLib.Entry e) {
        testDrive = true;
        curMode = Settings.MODE_RACE;
        curTrack = trackIndex(e);
        curVariant = 0;
        curWeather = Settings.SUN;
        curLaps = 2;
        curDifficulty = 0;
        load();
    }

    public void newCup() {
        settings.cupRace = 0;
        settings.cupDifficulty = settings.difficulty;
        settings.cupSeed = 1 + (int) (System.nanoTime() & 0x7FFFFFF);
        java.util.Arrays.fill(settings.cupPoints, 0);
        lockCupCar();
        settings.saveCup();
    }

    /** Fixes the chosen car, color and design for the championship that starts now. */
    private void lockCupCar() {
        Settings st = settings;
        st.cupCar = st.car;
        st.cupColor = st.color;
        st.cupDesign = designs[st.car].encode();
        cupDesignCache = null;
    }

    private Design cupDesignCache;
    private String cupDesignCode;

    /**
     * Whether a championship is under way: from its first start to its end the car, its color and its
     * design stay as they were (only tuning is allowed).
     */
    public boolean cupLocked() {
        return settings.cupRace >= 0 && settings.cupCar >= 0;
    }

    /** The car the player drives in the given mode (the championship's own while one runs). */
    public int raceCar(int mode) {
        return mode == Settings.MODE_CUP && cupLocked() ? settings.cupCar : settings.car;
    }

    public int raceColor(int mode) {
        return mode == Settings.MODE_CUP && cupLocked() ? settings.cupColor : settings.color;
    }

    public Design raceDesign(int mode) {
        if (!(mode == Settings.MODE_CUP && cupLocked())) return designs[settings.car];
        String code = settings.cupDesign;
        if (code == null || code.length() == 0) return designs[settings.cupCar];
        if (cupDesignCache == null || !code.equals(cupDesignCode)) {
            cupDesignCache = Design.decode(code, settings.cupCar);
            cupDesignCode = code;
        }
        return cupDesignCache;
    }

    /** Back to the first menu screen (the choice of the mode). */
    void toMainMenu() {
        toMenu();
        menu.step = MenuScreen.STEP_MODE;
    }

    /** After the last race of a championship: the award ceremony in the stadium. */
    void toCeremony(int rank, int coins) {
        Race r = race;
        toMenu();
        ceremony.open(r, rank, coins);
        screen = CEREMONY;
    }

    /** The screen on show (for tools that drive the game). */
    public int screen() {
        return screen;
    }

    /**
     * After a championship race: the championship overview with the standings and the next race,
     * where the car can be tuned before it starts.
     */
    void toCupOverview() {
        toMenu();
        settings.mode = Settings.MODE_CUP;
        menu.step = settings.cupRace < 0 ? MenuScreen.STEP_MODE : MenuScreen.STEP_TRACK;
    }

    /** The menu step (for tools that drive the game). */
    public int menuStep() {
        return menu.step;
    }

    private int groundKey(int track, int variant) {
        return ((uids[track] * 4 + variant) * 3 + curWeather) * 10 + effectiveQuality();
    }

    /** Sun and light of the race about to be loaded (the ground textures depend on it). */
    private void setRaceLight() {
        TrackDef d = defs[curTrack];
        Proj.setSun(curWeather, d != null && Theme.of(d.theme).night);
    }

    private void load() {
        screen = LOADING;
        loadT = 0;
        // the race needs the memory more than the menu pictures that are not on show
        backdrop.trim();
        sfx(Sfx.CLICK, 1f);
        setRaceLight();
        rosterSeed = System.nanoTime();
        loadGl(createRace(rosterSeed));
    }

    /** Loading in the background: the ground textures and the 3D models of the track and the cars. */
    private void loadGl(final Race r) {
        final int key = groundKey(curTrack, curVariant);
        final Ground3 gr;
        final Track tr = track(curTrack, curVariant);
        final int gen;
        synchronized (this) {
            gen = ++loadGen;
            pendingRace = r;
            loadDone = false;
            if (ground3 != null && ground3Key == key) {
                gr = null;
            } else {
                if (ground3 != null) {
                    releaseWorld3();
                    releaseTrack3();
                    ground3.dispose();
                    ground3 = null;
                    struct3 = null;
                    ground3Key = -1;
                }
                loadingKey = key;
                float[] qf = {0.75f, 1.05f, 1.45f};
                loadingGround3 = new Ground3(platform, tr, scenery(curTrack, curVariant), qf[effectiveQuality()]);
                loadingGround3.weather = curWeather;
                gr = loadingGround3;
            }
        }
        Thread th = new Thread(new Runnable() {
            @Override
            public void run() {
                Struct3 st = null;
                if (gr != null) {
                    gr.buildAll(threads());
                    st = new Struct3(tr);
                }
                for (int i = 0; i < r.cars.length; i++) CarModel.forCar(r.cars[i]);
                synchronized (Game.this) {
                    if (gr != null && gr.cancelled()) {
                        gr.dispose();
                    } else if (gen == loadGen) {
                        if (gr != null) loadingStruct3 = st;
                        loadDone = true;
                    }
                }
            }
        }, "loader");
        th.setPriority(Thread.NORM_PRIORITY - 1);
        th.start();
    }

    /** Whether races use the programmable screen effects (setting on, graphics "Hoch"). */
    boolean shadersWanted() {
        return effectiveQuality() == 2 && settings.shaders;
    }

    private void cancelLoading() {
        synchronized (this) {
            loadGen++;
            if (loadingGround3 != null) {
                if (loadDone) loadingGround3.dispose();
                else loadingGround3.cancel();
            }
            loadingGround3 = null;
            loadingStruct3 = null;
            loadDone = false;
            pendingRace = null;
        }
    }

    private void startRaceNow() {
        Race r;
        synchronized (this) {
            if (loadingGround3 != null && loadingStruct3 != null) {
                ground3 = loadingGround3;
                struct3 = loadingStruct3;
                ground3Key = loadingKey;
            }
            loadingGround3 = null;
            loadingStruct3 = null;
            loadDone = false;
            r = pendingRace;
            pendingRace = null;
        }
        if (r == null) r = createRace(rosterSeed);
        newRace(r);
        if (curMode == Settings.MODE_MULTI) net.raceLoaded(r);
        screen = RACE;
        synth.setSong(1 + defs[curTrack].theme);
        applyAudio();
        platform.setTiltEnabled(settings.tilt());
        clearPointers();
    }

    private Race createRace(long seed) {
        if (bench.running()) return bench.createRace();
        if (curMode == Settings.MODE_MULTI) return net.createRace(track(curTrack, curVariant));
        Race.Options o = new Race.Options();
        o.weather = curWeather;
        o.assist = settings.assist;
        o.rosterSeed = seed;
        if (curMode == Settings.MODE_TRIAL) {
            o.opponents = 0;
            o.items = false;
            o.trial = true;
            o.ghost = Ghost.decode(settings.ghost(curTrack, curVariant));
        } else if (curMode == Settings.MODE_CUP) {
            o.rosterSeed = settings.cupSeed;
        }
        int car = raceCar(curMode);
        Race r = new Race(track(curTrack, curVariant), settings.tunedCar(car), CarSpec.COLORS[raceColor(curMode)], curLaps,
                curDifficulty, true, System.nanoTime(), o);
        if (r.player != null) r.player.design = raceDesign(curMode);
        return r;
    }

    private void newRace(Race r) {
        releaseWorld3();
        race = r;
        world = new WorldRenderer(race);
        world.quality = effectiveQuality();
        world.tiltShift = settings.tiltShift && effectiveQuality() == 2;
        if (ground3 != null && struct3 != null) {
            world.w3 = new World3D(world, race, scenery(curTrack, curVariant), ground3, struct3);
            world.w3.quality = effectiveQuality();
        }
        raceScreen.begin();
    }

    void restartRace() {
        newRace(createRace(rosterSeed));
        applyAudio();
        clearPointers();
    }

    void toMenu() {
        if (screen == LOADING) cancelLoading();
        if (curMode == Settings.MODE_MULTI && (screen == RACE || screen == LOADING)) net.raceLeft();
        boolean fromTest = testDrive;
        testDrive = false;
        screen = fromTest ? EDITOR : MENU;
        releaseWorld3();
        race = null;
        world = null;
        Proj.setSun(Settings.SUN, false);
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

    Ui activeUi() {
        if (screen == BENCH || bench.running()) return bench.ui;
        switch (screen) {
            case RACE:
                return raceScreen.ui;
            case OPTIONS:
                return options.ui;
            case GARAGE:
                return garage.ui;
            case CHALLENGES:
                return challenges.ui;
            case EDITOR:
                return editor.ui;
            case DESIGN:
                return design.ui;
            case CEREMONY:
                return ceremony.ui;
            case MULTI:
                return multi.ui;
            case NAME:
                return name.ui;
            default:
                return menu.ui;
        }
    }

    private void click(int b) {
        if (screen == BENCH || bench.running()) {
            bench.click(b);
            return;
        }
        switch (screen) {
            case RACE:
                raceScreen.click(b);
                break;
            case OPTIONS:
                options.click(b);
                break;
            case GARAGE:
                garage.click(b);
                break;
            case CHALLENGES:
                challenges.click(b);
                break;
            case EDITOR:
                editor.click(b);
                break;
            case DESIGN:
                design.click(b);
                break;
            case CEREMONY:
                ceremony.click(b);
                break;
            case MULTI:
                multi.click(b);
                break;
            case NAME:
                name.click(b);
                break;
            default:
                menu.click(b);
                break;
        }
    }

    public void touchDown(int id, float x, float y) {
        if (id < 0 || id >= MAXP) return;
        pDown[id] = true;
        pX[id] = x / scale;
        pY[id] = y / scale;
        if (bench.running()) {
            // the test drives on its own: only its cancel button reacts
            int b = bench.ui.hit(pX[id], pY[id]);
            pButton[id] = b;
            if (b >= 0) bench.ui.press(b);
            else pDown[id] = false;
            return;
        }
        if (screen == LOADING) {
            pButton[id] = -1;
            return;
        }
        Ui ui = activeUi();
        int b = ui.hit(pX[id], pY[id]);
        pButton[id] = b;
        if (b >= 0) ui.press(b);
        else if (screen == EDITOR) editor.pointerDown(id, pX[id], pY[id]);
        else if (screen == DESIGN) design.pointerDown(id, pX[id], pY[id]);
        else if (screen == CHALLENGES) challenges.pointerDown(pX[id], pY[id]);
    }

    public void touchMove(int id, float x, float y) {
        if (id < 0 || id >= MAXP || !pDown[id]) return;
        pX[id] = x / scale;
        pY[id] = y / scale;
        if (pButton[id] < 0) {
            if (screen == EDITOR) editor.pointerMove(id, pX[id], pY[id]);
            else if (screen == DESIGN) design.pointerMove(id, pX[id], pY[id]);
            else if (screen == CHALLENGES) challenges.pointerMove(pX[id], pY[id]);
        }
    }

    public void touchUp(int id, float x, float y) {
        if (id < 0 || id >= MAXP) return;
        pX[id] = x / scale;
        pY[id] = y / scale;
        pDown[id] = false;
        int b = pButton[id];
        pButton[id] = -1;
        if (b < 0) {
            if (screen == EDITOR) editor.pointerUp(id, pX[id], pY[id]);
            else if (screen == DESIGN) design.pointerUp(id, pX[id], pY[id]);
            return;
        }
        if (screen == LOADING && !bench.running()) return;
        Ui ui = activeUi();
        ui.press(-1);
        if (ui.hit(pX[id], pY[id]) == b) click(b);
    }

    public void touchCancelAll() {
        clearPointers();
        menu.ui.press(-1);
        raceScreen.ui.press(-1);
        options.ui.press(-1);
        garage.ui.press(-1);
        challenges.ui.press(-1);
        editor.ui.press(-1);
        editor.cancelPointers();
        design.ui.press(-1);
        design.cancelPointers();
        ceremony.ui.press(-1);
        multi.ui.press(-1);
        name.ui.press(-1);
        bench.ui.press(-1);
    }

    public void key(int code, boolean down) {
        if (bench.running()) {
            if (down && (code == KEY_BACK || code == KEY_PAUSE)) bench.cancel("abgebrochen");
            return;
        }
        if (screen == BENCH) {
            if (down) bench.key(code);
            return;
        }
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
            case KEY_TURBO:
                kTurbo = down;
                break;
            default:
                break;
        }
        if (!down) return;
        switch (screen) {
            case MENU:
                menu.key(code);
                break;
            case RACE:
                raceScreen.key(code);
                break;
            case OPTIONS:
                options.key(code);
                break;
            case GARAGE:
                garage.key(code);
                break;
            case CHALLENGES:
                challenges.key(code);
                break;
            case EDITOR:
                editor.key(code);
                break;
            case DESIGN:
                design.key(code);
                break;
            case CEREMONY:
                ceremony.key(code);
                break;
            case MULTI:
                multi.key(code);
                break;
            case NAME:
                name.key(code);
                break;
            default:
                break;
        }
    }

    /** Steering from the tilt sensor, -1 (left) .. 1 (right). */
    public void setTilt(float steer) {
        tilt = steer;
    }

    /** Back button. Returns false if the app should close. */
    public boolean back() {
        if (screen == BENCH || bench.running()) {
            bench.back();
            return true;
        }
        switch (screen) {
            case MENU:
                return menu.back();
            case RACE:
                raceScreen.back();
                return true;
            case LOADING:
                if (curMode == Settings.MODE_MULTI) toLobby();
                else toMenu();
                return true;
            case EDITOR:
                editor.back();
                return true;
            case DESIGN:
                design.key(KEY_BACK);
                return true;
            case CEREMONY:
                ceremony.key(KEY_BACK);
                return true;
            case MULTI:
                multi.back();
                return true;
            case NAME:
                // without a name there is no way on: the app closes
                return false;
            default:
                show(MENU);
                return true;
        }
    }

    /** The app goes to the background. */
    // ------------------------------------------------------------------ OpenGL

    /** The OpenGL renderer once its context exists (null before the first frame and after it failed). */
    de.rccars.flitzer.core.gl.GlGfx glGfx;
    /** Counts OpenGL contexts: GPU objects made for an older one must be made again. */
    int glGeneration;

    /** A (new) OpenGL context exists; called on the GL thread before the first frame drawn in it. */
    public void glContextCreated(de.rccars.flitzer.core.gl.GlGfx g) {
        glGfx = g;
        glGeneration++;
    }

    /**
     * Frees the GPU objects of the race shown so far (shadow map, programs, models of animals and
     * objects). Only on the GL thread with the context alive; drawing that world again remakes them.
     */
    private void releaseWorld3() {
        if (glGfx != null && world != null && world.w3 != null) world.w3.release(glGfx);
    }

    /** Frees the GPU objects of the current track's ground and static models. */
    private void releaseTrack3() {
        if (glGfx == null) return;
        if (ground3 != null) ground3.release(glGfx);
        if (struct3 != null) struct3.release(glGfx);
    }

    /** OpenGL failed or its context is gone for good: the race stops, the GPU objects are forgotten. */
    public void glLost() {
        glGfx = null;
        glGeneration++;
        if (screen == LOADING || screen == RACE) {
            if (curMode == Settings.MODE_MULTI) toLobby();
            else toMenu();
        }
        synchronized (this) {
            // their GPU objects went with the context
            ground3 = null;
            struct3 = null;
            ground3Key = -1;
        }
    }

    /** True once the OpenGL context exists (the game is drawn only with it). */
    public boolean usesGl() {
        return glGfx != null;
    }

    public void onPause() {
        // measurements with the app in the background mean nothing: the test stops, the results so far stay
        bench.cancel("unterbrochen (App im Hintergrund)");
        // a race with others goes on without this phone: its car stands still until it comes back
        if (screen == RACE && curMode != Settings.MODE_MULTI) raceScreen.autoPause();
        clearPointers();
        settings.save();
    }
}
