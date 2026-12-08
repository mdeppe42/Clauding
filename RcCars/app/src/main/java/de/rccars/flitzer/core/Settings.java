package de.rccars.flitzer.core;

/** Persistent player choices. */
public final class Settings {
    public static final int[] LAP_OPTIONS = {2, 3, 5};
    public static final String[] DIFFICULTY = {"Leicht", "Mittel", "Schwer"};

    public int track;
    public int car;
    public int color;
    public int difficulty = 1;
    public int lapOption = 1;
    public boolean sound = true;
    public boolean music = true;
    public boolean tilt;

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
        tilt = storage.getInt("tilt", 0) != 0;
        int nt = TrackDefs.all().length;
        track = M.clamp(track, 0, nt - 1);
        car = M.clamp(car, 0, CarSpec.ALL.length - 1);
        color = M.clamp(color, 0, CarSpec.COLORS.length - 1);
        difficulty = M.clamp(difficulty, 0, 2);
        lapOption = M.clamp(lapOption, 0, LAP_OPTIONS.length - 1);
    }

    public int laps() {
        return LAP_OPTIONS[lapOption];
    }

    public void save() {
        storage.putInt("track", track);
        storage.putInt("car", car);
        storage.putInt("color", color);
        storage.putInt("difficulty", difficulty);
        storage.putInt("laps", lapOption);
        storage.putInt("sound", sound ? 1 : 0);
        storage.putInt("music", music ? 1 : 0);
        storage.putInt("tilt", tilt ? 1 : 0);
    }

    public int bestLap(int trackIdx) {
        return storage.getInt("bestlap_" + trackIdx, -1);
    }

    public void setBestLap(int trackIdx, int ms) {
        storage.putInt("bestlap_" + trackIdx, ms);
    }

    public int bestRace(int trackIdx, int laps) {
        return storage.getInt("bestrace_" + trackIdx + "_" + laps, -1);
    }

    public void setBestRace(int trackIdx, int laps, int ms) {
        storage.putInt("bestrace_" + trackIdx + "_" + laps, ms);
    }

    public int wins(int trackIdx) {
        return storage.getInt("wins_" + trackIdx, 0);
    }

    public void addWin(int trackIdx) {
        storage.putInt("wins_" + trackIdx, wins(trackIdx) + 1);
    }
}
