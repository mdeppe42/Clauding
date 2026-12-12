package de.rccars.flitzer.core;

import de.rccars.flitzer.core.net.Proto;

/** Persistent player choices, progress (coins, tuning, challenges, championship) and records. */
public final class Settings {
    public static final int[] LAP_OPTIONS = {2, 3, 5};
    public static final String[] DIFFICULTY = {"Leicht", "Mittel", "Schwer"};
    public static final String[] STEER = {"Tasten", "Joystick", "Neigen"};
    public static final String[] ASSIST = {"Aus", "Leicht", "Stark"};
    public static final String[] QUALITY = {"Niedrig", "Mittel", "Hoch"};
    public static final String[] MODES = {"Rennen", "Zeitfahren", "Meisterschaft", "Mehrspieler"};
    public static final String[] VARIANTS = {"Normal", "Rückwärts", "Gespiegelt", "Gesp. rückw."};
    public static final String[] WEATHER = {"Sonnig", "Regen", "Abend"};
    /** The four championships: tracks 1 to 4, tracks 5 to 8, all tracks, four tracks drawn at random. */
    public static final String[] CUPS = {"Strecken 1–4", "Strecken 5–8", "Alle Strecken", "4 zufällige"};
    public static final int CUP_EASY = 0, CUP_HARD = 1, CUP_ALL = 2, CUP_RANDOM = 3;

    public static final int MODE_RACE = 0, MODE_TRIAL = 1, MODE_CUP = 2, MODE_MULTI = 3;
    public static final int STEER_KEYS = 0, STEER_STICK = 1, STEER_TILT = 2;
    public static final int SUN = 0, RAIN = 1, EVENING = 2;
    /** Upgrade kinds and their highest level. */
    public static final int UP_TIRES = 0, UP_MOTOR = 1, UP_BATTERY = 2, UP_CHARGER = 3, UP_MAX = 3, UP_KINDS = 4;
    public static final String[] UP_NAMES = {"Reifen", "Motor", "Akku", "Turbolader"};
    public static final int[] UP_COST = {60, 120, 200};

    public int track;
    public int car;
    public int color;
    public int difficulty = 1;
    public int lapOption = 1;
    public boolean sound = true;
    public boolean music = true;
    public int steer;
    public int assist;
    public int quality = 2;
    public boolean battery;
    /** Miniature look: the top and bottom of the picture are blurred (quality "Hoch" only). */
    public boolean tiltShift;
    /** Screen effects of the 3D world (glow, color mood, shock waves, lens drops; graphics "high"). */
    public boolean shaders = true;
    public int mode;
    public int variant;
    public int weather;
    public int coins;
    /** Multiplayer: the name the others see and the last server address. */
    public String netName;
    public String netServer;
    /** The player has chosen a name (asked for on the very first start). */
    public boolean nameSet;

    // championship: kind and its tracks, race index (-1 = none running), difficulty, seed of the field
    // and the points per grid slot
    public int cupType;
    public int[] cupTracks = cupList(CUP_EASY, 0);
    public int cupRace = -1;
    public int cupDifficulty = 1;
    public int cupSeed;
    public final int[] cupPoints = new int[4];
    /** The car, color and design (encoded) a running championship is driven with; -1 = not fixed yet. */
    public int cupCar = -1, cupColor;
    public String cupDesign;

    /** Custom tracks before version 5.2: three slots after the built-in tracks. */
    private static final int OLD_SLOTS = 3;

    private final Storage storage;
    /** The custom tracks (any number, with title and author). */
    final TrackLib lib;

    public Settings(Storage storage) {
        this.storage = storage;
        migrateCars();
        migrateTracks();
        lib = new TrackLib(storage);
        migrateLibrary();
        track = storage.getInt("track", 0);
        car = storage.getInt("car", 0);
        color = storage.getInt("color", 0);
        difficulty = storage.getInt("difficulty", 1);
        lapOption = storage.getInt("laps", 1);
        sound = storage.getInt("sound", 1) != 0;
        music = storage.getInt("music", 1) != 0;
        steer = storage.getInt("steer", storage.getInt("tilt", 0) != 0 ? STEER_TILT : STEER_KEYS);
        assist = storage.getInt("assist", 0);
        quality = storage.getInt("quality", 2);
        battery = storage.getInt("battery", 0) != 0;
        tiltShift = storage.getInt("tiltshift", 0) != 0;
        shaders = storage.getInt("shaders", 1) != 0;
        mode = storage.getInt("mode", 0);
        variant = storage.getInt("variant", 0);
        weather = storage.getInt("weather", 0);
        coins = storage.getInt("coins", 0);
        netName = storage.getString("net_name", "");
        netServer = storage.getString("net_server", "");
        nameSet = storage.getInt("name_set", 0) != 0;
        if (nameSet && !Proto.validName(netName)) netName = Proto.cleanName(netName);
        cupType = M.clamp(storage.getInt("cup_type", CUP_EASY), 0, CUPS.length - 1);
        cupTracks = parseTracks(storage.getString("cup_tracks", ""));
        if (cupTracks == null) cupTracks = cupList(cupType, System.nanoTime());
        cupRace = storage.getInt("cup_race", -1);
        cupDifficulty = storage.getInt("cup_diff", 1);
        cupSeed = storage.getInt("cup_seed", 1);
        for (int i = 0; i < 4; i++) cupPoints[i] = storage.getInt("cup_pts_" + i, 0);
        cupCar = storage.getInt("cup_car", -1);
        cupColor = storage.getInt("cup_color", 0);
        cupDesign = storage.getString("cup_design", null);
        track = M.clamp(track, 0, TrackDefs.count() + lib.size() - 1);
        car = M.clamp(car, 0, CarSpec.ALL.length - 1);
        color = M.clamp(color, 0, CarSpec.COLORS.length - 1);
        difficulty = M.clamp(difficulty, 0, 2);
        lapOption = M.clamp(lapOption, 0, LAP_OPTIONS.length - 1);
        steer = M.clamp(steer, 0, 2);
        assist = M.clamp(assist, 0, 2);
        quality = M.clamp(quality, 0, 2);
        mode = M.clamp(mode, 0, 3);
        variant = M.clamp(variant, 0, 3);
        weather = M.clamp(weather, 0, 2);
        cupRace = M.clamp(cupRace, -1, cupTracks.length - 1);
        cupDifficulty = M.clamp(cupDifficulty, 0, 2);
        cupCar = M.clamp(cupCar, -1, CarSpec.ALL.length - 1);
        cupColor = M.clamp(cupColor, 0, CarSpec.COLORS.length - 1);
    }

    /**
     * Version 4.5 has four cars in a new order (monster truck, stadium truck, baja bug, buggy) instead
     * of three (racer, buggy, truck): the designs and tuning of the old ones move to their new places,
     * the old racer's go to the stadium truck.
     */
    private void migrateCars() {
        if (storage.getInt("car_layout", 1) >= 2) return;
        boolean any = storage.getString("design_0", "").length() > 0 || storage.getString("design_1", "").length() > 0
                || storage.getString("design_2", "").length() > 0 || storage.getInt("car", -1) >= 0;
        if (any) {
            int[] to = {1, 3, 0};
            String[] des = new String[3];
            int[][] up = new int[3][3];
            for (int c = 0; c < 3; c++) {
                des[c] = storage.getString("design_" + c, "");
                for (int k = 0; k < 3; k++) up[c][k] = storage.getInt("up_" + c + "_" + k, 0);
            }
            storage.putString("design_2", "");
            for (int k = 0; k < 3; k++) storage.putInt("up_2_" + k, 0);
            for (int c = 0; c < 3; c++) {
                storage.putString("design_" + to[c], des[c]);
                for (int k = 0; k < 3; k++) storage.putInt("up_" + to[c] + "_" + k, up[c][k]);
            }
            int car = storage.getInt("car", 0);
            storage.putInt("car", to[M.clamp(car, 0, 2)]);
            int cc = storage.getInt("cup_car", -1);
            if (cc >= 0) storage.putInt("cup_car", to[M.clamp(cc, 0, 2)]);
        }
        storage.putInt("car_layout", 2);
    }

    /**
     * Version 4.5 has eight reworked tracks: golf and the graveyard move up a place (the race circuit
     * comes before them, the jump arena last) and the custom tracks two places. Wins move along; lap
     * times and ghosts of the built-in tracks are dropped, as the old layouts are gone.
     */
    private void migrateTracks() {
        if (storage.getInt("track_layout", 1) >= 2) return;
        final int oldCount = 6, add = 2;
        boolean any = storage.getInt("track", -1) >= 0 || storage.getInt("cup_race", -1) >= 0;
        for (int i = 0; i < oldCount + OLD_SLOTS && !any; i++) any = storage.getInt("wins_" + i, 0) > 0;
        if (any) {
            // custom tracks keep their records, from the last slot down so nothing is overwritten
            for (int s = OLD_SLOTS - 1; s >= 0; s--) moveRecords(String.valueOf(oldCount + s), String.valueOf(oldCount + add + s));
            int[] oldWins = new int[oldCount];
            for (int i = 0; i < oldCount; i++) {
                oldWins[i] = storage.getInt("wins_" + i, 0);
                clearRecordsOf(String.valueOf(i));
                storage.putInt("wins_" + i, 0);
            }
            for (int i = 0; i < oldCount; i++) storage.putInt("wins_" + newIndex(i), oldWins[i]);
            int t = storage.getInt("track", 0);
            storage.putInt("track", t >= oldCount ? t + add : newIndex(M.clamp(t, 0, oldCount - 1)));
            // a championship that runs goes on over all tracks
            if (storage.getInt("cup_race", -1) >= 0) {
                storage.putInt("cup_type", CUP_ALL);
                storage.putString("cup_tracks", joinTracks(cupList(CUP_ALL, 0)));
            }
        }
        storage.putInt("track_layout", 2);
    }

    private static int newIndex(int old) {
        return old < 4 ? old : old + 1;
    }

    /**
     * Version 5.2 keeps any number of custom tracks under fixed ids instead of three slots after the
     * built-in tracks: the filled slots become the first tracks of the library and keep their records.
     */
    private void migrateLibrary() {
        if (storage.getInt("lib_version", 0) >= 1) return;
        int nb = TrackDefs.count();
        int oldTrack = storage.getInt("track", 0);
        int newTrack = oldTrack >= nb ? 0 : oldTrack;
        String name = storage.getString("net_name", "");
        for (int s = 0; s < OLD_SLOTS; s++) {
            String layout = storage.getString("editor_" + s, "");
            if (layout.length() == 0) continue;
            TrackLib.Entry e = lib.add("Eigene Strecke " + (s + 1), name, false, layout);
            if (e == null) continue;
            moveRecords(String.valueOf(nb + s), "c" + e.id);
            if (oldTrack == nb + s) newTrack = nb + lib.indexOf(e);
            storage.putString("editor_" + s, "");
        }
        storage.putInt("track", newTrack);
        storage.putInt("lib_version", 1);
    }

    /** Moves the records kept under one track key to another. */
    private void moveRecords(String from, String to) {
        for (int v = 0; v < 4; v++) {
            String f = rawKey(from, v), t = rawKey(to, v);
            storage.putInt("bestlap_" + t, storage.getInt("bestlap_" + f, -1));
            for (int i = 0; i < LAP_OPTIONS.length; i++) {
                storage.putInt("bestrace_" + t + "_" + LAP_OPTIONS[i], storage.getInt("bestrace_" + f + "_" + LAP_OPTIONS[i], -1));
            }
            storage.putString("ghost_" + t, storage.getString("ghost_" + f, ""));
        }
        storage.putInt("wins_" + to, storage.getInt("wins_" + from, 0));
        clearRecordsOf(from);
        storage.putInt("wins_" + from, 0);
    }

    // ------------------------------------------------------------------ championship

    /** The tracks of a championship of the given kind; the random one draws four with the seed. */
    public static int[] cupList(int type, long seed) {
        int n = TrackDefs.count();
        switch (type) {
            case CUP_HARD:
                return new int[]{n - 4, n - 3, n - 2, n - 1};
            case CUP_ALL: {
                int[] a = new int[n];
                for (int i = 0; i < n; i++) a[i] = i;
                return a;
            }
            case CUP_RANDOM: {
                int[] a = new int[n];
                for (int i = 0; i < n; i++) a[i] = i;
                java.util.Random r = new java.util.Random(seed);
                for (int i = n - 1; i > 0; i--) {
                    int j = r.nextInt(i + 1), tmp = a[i];
                    a[i] = a[j];
                    a[j] = tmp;
                }
                int[] pick = java.util.Arrays.copyOf(a, 4);
                java.util.Arrays.sort(pick);
                return pick;
            }
            default:
                return new int[]{0, 1, 2, 3};
        }
    }

    /** Chooses the kind of the next championship and draws its tracks. */
    public void setCupType(int type) {
        cupType = M.clamp(type, 0, CUPS.length - 1);
        cupTracks = cupList(cupType, System.nanoTime());
    }

    /** Track index of the current (or next) championship race. */
    public int cupTrack() {
        return cupTracks[M.clamp(cupRace, 0, cupTracks.length - 1)];
    }

    private static String joinTracks(int[] a) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < a.length; i++) {
            if (i > 0) b.append(',');
            b.append(a[i]);
        }
        return b.toString();
    }

    private static int[] parseTracks(String s) {
        if (s == null || s.length() == 0) return null;
        String[] p = s.split(",");
        int[] a = new int[p.length];
        try {
            for (int i = 0; i < p.length; i++) {
                a[i] = Integer.parseInt(p[i].trim());
                if (a[i] < 0 || a[i] >= TrackDefs.count()) return null;
            }
        } catch (NumberFormatException e) {
            return null;
        }
        return a.length > 0 ? a : null;
    }

    public int laps() {
        return LAP_OPTIONS[lapOption];
    }

    public boolean tilt() {
        return steer == STEER_TILT;
    }

    public void save() {
        storage.putInt("track", track);
        storage.putInt("car", car);
        storage.putInt("color", color);
        storage.putInt("difficulty", difficulty);
        storage.putInt("laps", lapOption);
        storage.putInt("sound", sound ? 1 : 0);
        storage.putInt("music", music ? 1 : 0);
        storage.putInt("steer", steer);
        storage.putInt("assist", assist);
        storage.putInt("quality", quality);
        storage.putInt("tiltshift", tiltShift ? 1 : 0);
        storage.putInt("shaders", shaders ? 1 : 0);
        storage.putInt("battery", battery ? 1 : 0);
        storage.putInt("mode", mode);
        storage.putInt("variant", variant);
        storage.putInt("weather", weather);
        storage.putInt("coins", coins);
        storage.putString("net_name", netName == null ? "" : netName);
        storage.putString("net_server", netServer == null ? "" : netServer);
        storage.putInt("name_set", nameSet ? 1 : 0);
        saveCup();
    }

    public void saveCup() {
        storage.putInt("cup_race", cupRace);
        storage.putInt("cup_type", cupType);
        storage.putString("cup_tracks", joinTracks(cupTracks));
        storage.putInt("cup_diff", cupDifficulty);
        storage.putInt("cup_seed", cupSeed);
        for (int i = 0; i < 4; i++) storage.putInt("cup_pts_" + i, cupPoints[i]);
        storage.putInt("cup_car", cupCar);
        storage.putInt("cup_color", cupColor);
        storage.putString("cup_design", cupDesign != null ? cupDesign : "");
    }

    // ------------------------------------------------------------------ coins & tuning

    public void addCoins(int n) {
        coins = Math.max(0, coins + n);
        storage.putInt("coins", coins);
    }

    public int upgrade(int carIdx, int kind) {
        return M.clamp(storage.getInt("up_" + carIdx + "_" + kind, 0), 0, UP_MAX);
    }

    public void setUpgrade(int carIdx, int kind, int level) {
        storage.putInt("up_" + carIdx + "_" + kind, M.clamp(level, 0, UP_MAX));
    }

    /** The car's spec with the bought upgrades applied. */
    public CarSpec tunedCar(int carIdx) {
        return CarSpec.ALL[carIdx].tuned(upgrade(carIdx, UP_TIRES), upgrade(carIdx, UP_MOTOR), upgrade(carIdx, UP_BATTERY),
                upgrade(carIdx, UP_CHARGER));
    }

    /**
     * Multiplayer tuning: free levels per car, set in the multiplayer menu, independent of what was
     * bought. Used only in games whose host allows tuning.
     */
    public int mpUpgrade(int carIdx, int kind) {
        return M.clamp(storage.getInt("mp_up_" + carIdx + "_" + kind, 0), 0, UP_MAX);
    }

    public void setMpUpgrade(int carIdx, int kind, int level) {
        storage.putInt("mp_up_" + carIdx + "_" + kind, M.clamp(level, 0, UP_MAX));
    }

    // ------------------------------------------------------------------ challenges

    public boolean challengeDone(int id) {
        return storage.getInt("ch_" + id, 0) != 0;
    }

    public void setChallengeDone(int id) {
        storage.putInt("ch_" + id, 1);
    }

    public int stat(String key) {
        return storage.getInt("st_" + key, 0);
    }

    public void setStat(String key, int v) {
        storage.putInt("st_" + key, v);
    }

    // ------------------------------------------------------------------ records (per track and variant)

    /**
     * The name a track's records are kept under: the index of a built-in track, "c" and the id of a custom
     * one (so they stay with it when other tracks are deleted), "net" for a track from a multiplayer game.
     */
    String trackKey(int trackIdx) {
        int nb = TrackDefs.count();
        if (trackIdx < nb) return String.valueOf(trackIdx);
        int i = trackIdx - nb;
        return i < lib.size() ? "c" + lib.get(i).id : "net";
    }

    private String key(int trackIdx, int variant) {
        return rawKey(trackKey(trackIdx), variant);
    }

    private static String rawKey(String base, int variant) {
        return variant == 0 ? base : base + "v" + variant;
    }

    public int bestLap(int trackIdx, int variant) {
        return storage.getInt("bestlap_" + key(trackIdx, variant), -1);
    }

    public void setBestLap(int trackIdx, int variant, int ms) {
        storage.putInt("bestlap_" + key(trackIdx, variant), ms);
    }

    public int bestRace(int trackIdx, int variant, int laps) {
        return storage.getInt("bestrace_" + key(trackIdx, variant) + "_" + laps, -1);
    }

    public void setBestRace(int trackIdx, int variant, int laps, int ms) {
        storage.putInt("bestrace_" + key(trackIdx, variant) + "_" + laps, ms);
    }

    public int wins(int trackIdx) {
        return storage.getInt("wins_" + trackKey(trackIdx), 0);
    }

    public void addWin(int trackIdx) {
        storage.putInt("wins_" + trackKey(trackIdx), wins(trackIdx) + 1);
    }

    /** Ghost of the best time trial lap (encoded), or null. */
    public String ghost(int trackIdx, int variant) {
        String s = storage.getString("ghost_" + key(trackIdx, variant), "");
        return s.length() == 0 ? null : s;
    }

    public void setGhost(int trackIdx, int variant, String data) {
        storage.putString("ghost_" + key(trackIdx, variant), data == null ? "" : data);
    }

    /** Forgets the records of a track (a custom track that was changed). */
    public void clearRecords(int trackIdx) {
        clearRecordsOf(trackKey(trackIdx));
    }

    /** Forgets the records of a custom track (changed or deleted). */
    void clearRecords(TrackLib.Entry e) {
        clearRecordsOf("c" + e.id);
    }

    /** Forgets everything kept for a deleted custom track, its wins too. */
    void forgetTrack(TrackLib.Entry e) {
        clearRecordsOf("c" + e.id);
        storage.putInt("wins_c" + e.id, 0);
    }

    private void clearRecordsOf(String base) {
        for (int v = 0; v < 4; v++) {
            String k = rawKey(base, v);
            storage.putInt("bestlap_" + k, -1);
            for (int i = 0; i < LAP_OPTIONS.length; i++) storage.putInt("bestrace_" + k + "_" + LAP_OPTIONS[i], -1);
            storage.putString("ghost_" + k, "");
        }
    }

    public int getInt(String key, int def) {
        return storage.getInt(key, def);
    }

    public void putInt(String key, int value) {
        storage.putInt(key, value);
    }

    public String getString(String key, String def) {
        return storage.getString(key, def);
    }

    public void putString(String key, String value) {
        storage.putString(key, value);
    }
}
