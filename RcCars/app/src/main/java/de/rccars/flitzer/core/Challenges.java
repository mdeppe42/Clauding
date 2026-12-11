package de.rccars.flitzer.core;

import java.util.ArrayList;

/**
 * Small goals; each one unlocks a special design that fits it (see {@link SpecialDesigns}). They are
 * checked when a race is over (and in the garage). Money only comes from the championship.
 */
public final class Challenges {
    public static final int WIN = 0, CLEAN_LAP = 1, ALL_SHORTCUTS = 2, HIT = 3, RAIN_WIN = 4, EVENING_WIN = 5,
            REVERSE = 6, HARD_WIN = 7, GHOST = 8, AIR = 9, CHAMPION = 10, FULL_TUNE = 11, OWN_TRACK = 12,
            ALL_TRACKS = 13, PRO = 14;
    public static final int COUNT = 15;

    public static final String[] TITLE = {
            "Erster Sieg", "Saubere Runde", "Abkürzungsprofi", "Volltreffer", "Regenkönig", "Abendsonne",
            "Andersrum", "Profi", "Geisterjäger", "Luftsprung", "Meister", "Werkstatt", "Baumeister",
            "Seriensieger", "Ohne Netz",
    };
    public static final String[] TEXT = {
            "Gewinne ein Rennen.",
            "Fahre eine Runde ohne Wandkontakt.",
            "Nimm in einem Rennen alle Abkürzungen einer Strecke.",
            "Triff einen Gegner mit Rakete oder Bombe.",
            "Gewinne ein Rennen im Regen.",
            "Gewinne ein Abendrennen.",
            "Beende ein Rennen auf einer Strecke rückwärts.",
            "Gewinne ein Rennen mit Gegnern auf „Schwer“.",
            "Schlage im Zeitfahren deine Bestzeit (den Geist).",
            "Fliege länger als eine Sekunde durch die Luft.",
            "Gewinne die Meisterschaft.",
            "Rüste ein Auto ganz auf (alles Stufe 3).",
            "Fahre ein Rennen auf deiner eigenen Strecke.",
            "Gewinne auf allen acht Strecken.",
            "Gewinne auf dem Geisterfriedhof ohne Lenkhilfe.",
    };
    /** The graveyard, where the pro challenge is won. */
    static final int PRO_TRACK = 6;

    private Challenges() {
    }

    /** What happened in a race, for the check. */
    public static final class Result {
        public int mode, trackIdx, variant, weather, difficulty, assist, place;
        public boolean finished, custom, beatGhost, cupWon;
        public Race race;
    }

    /** Marks newly reached challenges as done (unlocking their designs) and returns their ids. */
    public static ArrayList<Integer> check(Settings st, Result r) {
        ArrayList<Integer> out = new ArrayList<Integer>();
        Race race = r.race;
        boolean race4 = r.mode != Settings.MODE_TRIAL && race != null && race.cars.length > 1;
        boolean win = race4 && r.finished && r.place == 1;
        if (win) award(st, WIN, out);
        if (race != null && race.cleanLaps > 0) award(st, CLEAN_LAP, out);
        if (race != null && race.track.branches.length > 0
                && race.shortcutMask == (1 << race.track.branches.length) - 1) award(st, ALL_SHORTCUTS, out);
        if (race != null && race.items.playerHits > 0) award(st, HIT, out);
        if (win && r.weather == Settings.RAIN) award(st, RAIN_WIN, out);
        if (win && r.weather == Settings.EVENING) award(st, EVENING_WIN, out);
        if (r.finished && (r.variant & Variants.REVERSE) != 0) award(st, REVERSE, out);
        if (win && r.difficulty >= 2) award(st, HARD_WIN, out);
        if (r.beatGhost) award(st, GHOST, out);
        if (race != null && race.maxAir > 1.0f) award(st, AIR, out);
        if (r.cupWon) award(st, CHAMPION, out);
        if (r.finished && r.custom) award(st, OWN_TRACK, out);
        if (win && !r.custom) {
            boolean all = true;
            for (int i = 0; i < TrackDefs.count(); i++) if (st.wins(i) <= 0) all = false;
            if (all) award(st, ALL_TRACKS, out);
            if (r.trackIdx == PRO_TRACK && r.assist == 0) award(st, PRO, out);
        }
        return out;
    }

    /** Garage check: a car with every part at the top level. */
    public static ArrayList<Integer> checkGarage(Settings st) {
        ArrayList<Integer> out = new ArrayList<Integer>();
        for (int c = 0; c < CarSpec.ALL.length; c++) {
            boolean full = true;
            for (int k = 0; k < Settings.UP_KINDS; k++) if (st.upgrade(c, k) < Settings.UP_MAX) full = false;
            if (full) award(st, FULL_TUNE, out);
        }
        return out;
    }

    private static void award(Settings st, int id, ArrayList<Integer> out) {
        if (st.challengeDone(id) || out.contains(id)) return;
        st.setChallengeDone(id);
        out.add(id);
    }

    public static int doneCount(Settings st) {
        int n = 0;
        for (int i = 0; i < COUNT; i++) if (st.challengeDone(i)) n++;
        return n;
    }
}
