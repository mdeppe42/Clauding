package de.rccars.flitzer.core;

/** Persistent player choices, progress (coins, tuning, challenges, championship) and records. */
public final class Settings {
    public static final int[] LAP_OPTIONS = {2, 3, 5};
    public static final String[] DIFFICULTY = {"Leicht", "Mittel", "Schwer"};
    public static final String[] STEER = {"Tasten", "Joystick", "Neigen"};
    public static final String[] ASSIST = {"Aus", "Leicht", "Stark"};
    public static final String[] QUALITY = {"Niedrig", "Mittel", "Hoch"};
    public static final String[] MODES = {"Rennen", "Zeitfahren", "Meisterschaft"};
    public static final String[] VARIANTS = {"Normal", "Rückwärts", "Gespiegelt", "Gesp. rückw."};
    public static final String[] WEATHER = {"Sonnig", "Regen", "Abend"};

    public static final int MODE_RACE = 0, MODE_TRIAL = 1, MODE_CUP = 2;
    public static final int STEER_KEYS = 0, STEER_STICK = 1, STEER_TILT = 2;
    public static final int SUN = 0, RAIN = 1, EVENING = 2;
    /** Upgrade kinds and their highest level. */
    public static final int UP_TIRES = 0, UP_MOTOR = 1, UP_BATTERY = 2, UP_MAX = 3;
    public static final String[] UP_NAMES = {"Reifen", "Motor", "Akku"};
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
    /** Screen shaders (water, glow, color mood; Android 13 and newer, graphics "high"). */
    public boolean shaders = true;
    public int mode;
    public int variant;
    public int weather;
    public int coins;

    // championship: race index (-1 = none running), difficulty, seed of the field and the points per grid slot
    public int cupRace = -1;
    public int cupDifficulty = 1;
    public int cupSeed;
    public final int[] cupPoints = new int[4];
    /** The car, color and design (encoded) a running championship is driven with; -1 = not fixed yet. */
    public int cupCar = -1, cupColor;
    public String cupDesign;

    private final Storage storage;

    public Settings(Storage storage) {
        this.storage = storage;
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
        cupRace = storage.getInt("cup_race", -1);
        cupDifficulty = storage.getInt("cup_diff", 1);
        cupSeed = storage.getInt("cup_seed", 1);
        for (int i = 0; i < 4; i++) cupPoints[i] = storage.getInt("cup_pts_" + i, 0);
        cupCar = storage.getInt("cup_car", -1);
        cupColor = storage.getInt("cup_color", 0);
        cupDesign = storage.getString("cup_design", null);
        track = M.clamp(track, 0, TrackDefs.count() + Editor.SLOTS - 1);
        car = M.clamp(car, 0, CarSpec.ALL.length - 1);
        color = M.clamp(color, 0, CarSpec.COLORS.length - 1);
        difficulty = M.clamp(difficulty, 0, 2);
        lapOption = M.clamp(lapOption, 0, LAP_OPTIONS.length - 1);
        steer = M.clamp(steer, 0, 2);
        assist = M.clamp(assist, 0, 2);
        quality = M.clamp(quality, 0, 2);
        mode = M.clamp(mode, 0, 2);
        variant = M.clamp(variant, 0, 3);
        weather = M.clamp(weather, 0, 2);
        cupRace = M.clamp(cupRace, -1, TrackDefs.count() - 1);
        cupDifficulty = M.clamp(cupDifficulty, 0, 2);
        cupCar = M.clamp(cupCar, -1, CarSpec.ALL.length - 1);
        cupColor = M.clamp(cupColor, 0, CarSpec.COLORS.length - 1);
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
        saveCup();
    }

    public void saveCup() {
        storage.putInt("cup_race", cupRace);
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
        return CarSpec.ALL[carIdx].tuned(upgrade(carIdx, UP_TIRES), upgrade(carIdx, UP_MOTOR), upgrade(carIdx, UP_BATTERY));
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

    private static String key(int trackIdx, int variant) {
        return variant == 0 ? String.valueOf(trackIdx) : trackIdx + "v" + variant;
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
        return storage.getInt("wins_" + trackIdx, 0);
    }

    public void addWin(int trackIdx) {
        storage.putInt("wins_" + trackIdx, wins(trackIdx) + 1);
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
        for (int v = 0; v < 4; v++) {
            setBestLap(trackIdx, v, -1);
            for (int i = 0; i < LAP_OPTIONS.length; i++) setBestRace(trackIdx, v, LAP_OPTIONS[i], -1);
            setGhost(trackIdx, v, null);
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
