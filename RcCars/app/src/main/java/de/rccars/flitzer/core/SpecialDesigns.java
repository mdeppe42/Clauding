package de.rccars.flitzer.core;

/**
 * Special designs, one for each challenge (same order as {@link Challenges}): finishing a challenge
 * unlocks the design that belongs to it. Each one is an ordinary {@link Design} (pattern, painting,
 * parts) plus a body color, so it can be changed further in the design screen after choosing it.
 */
public final class SpecialDesigns {
    public static final String[] NAME = {
            "Lorbeer", "Blitzblank", "Pfadfinder", "Zielscheibe", "Regenbogen", "Sonnenuntergang", "Kehrtwende",
            "Rennprofi", "Spuk", "Überflieger", "Goldstück", "Schrauber", "Baustelle", "Sternenfahrer", "Nachtfalke",
    };

    /** Body color of each design (index into {@link CarSpec#COLORS}). */
    public static final int[] BODY = {3, 1, 3, 0, 1, 4, 6, 0, 1, 1, 2, 2, 4, 1, 5};

    // palette indexes (see Design.PALETTE)
    private static final int WHITE = 0, BLACK = 1, RED = 2, ORANGE = 3, YELLOW = 4, LIME = 5, GREEN = 6, TEAL = 7, SKY = 8,
            BLUE = 9, PURPLE = 10, PINK = 11, SILVER = 12, GOLD = 13, BROWN = 14;

    static {
        if (NAME.length != Challenges.COUNT || BODY.length != Challenges.COUNT) throw new IllegalStateException();
    }

    private SpecialDesigns() {
    }

    /** Whether design id is unlocked (its challenge is done). */
    public static boolean unlocked(Settings st, int id) {
        return st.challengeDone(id);
    }

    /** The special design id for car model car. */
    public static Design make(int id, int car) {
        Design d = Design.defaults(car);
        d.pattern = Design.P_PLAIN;
        d.number = 0;
        java.util.Arrays.fill(d.paint, (byte) 0);
        switch (id) {
            case Challenges.WIN:
                d.pattern = Design.P_STRIPES;
                d.accent = GOLD;
                d.number = 1;
                d.rims = 1;
                d.antenna = 2;
                d.helmet = GOLD;
                laurel(d);
                break;
            case Challenges.CLEAN_LAP:
                fill(d, WHITE);
                rect(d, 0, 2, 23, 2, SILVER);
                rect(d, 0, 9, 23, 9, SILVER);
                rect(d, 0, 5, 23, 6, SKY);
                d.accent = SKY;
                d.rims = 4;
                d.tires = 1;
                d.lights = 2;
                d.helmet = WHITE;
                d.number = 0;
                break;
            case Challenges.ALL_SHORTCUTS:
                d.pattern = Design.P_CAMO;
                d.accent = BROWN;
                d.tires = 2;
                d.rims = 2;
                d.antenna = 1;
                d.lights = 1;
                d.helmet = GREEN;
                break;
            case Challenges.HIT:
                for (int k = 4; k >= 0; k--) circle(d, 11.5f, 5.5f, 1.2f + k * 1.25f, (k & 1) == 0 ? WHITE : RED);
                d.accent = WHITE;
                d.flame = 0;
                d.helmet = WHITE;
                break;
            case Challenges.RAIN_WIN: {
                int[] bands = {RED, ORANGE, YELLOW, LIME, SKY, BLUE, PURPLE};
                for (int r = 0; r < Design.GH; r++)
                    for (int c = 0; c < Design.GW; c++) {
                        int b = mod(c + r - 4, 18);
                        if (b < bands.length * 2) set(d, c, r, bands[b / 2]);
                    }
                d.glow = 1;
                d.rims = 4;
                d.accent = SKY;
                d.helmet = SKY;
                break;
            }
            case Challenges.EVENING_WIN: {
                int[] bands = {PURPLE, PINK, RED, ORANGE, ORANGE, YELLOW, GOLD};
                for (int c = 0; c < Design.GW; c++) rect(d, c, 0, c, Design.GH - 1, bands[c * bands.length / Design.GW]);
                circle(d, 19.5f, 5.5f, 2.6f, YELLOW);
                d.glow = 4;
                d.lights = 1;
                d.flame = 0;
                d.accent = ORANGE;
                d.helmet = ORANGE;
                break;
            }
            case Challenges.REVERSE:
                // chevrons pointing backwards
                for (int k = 0; k < 4; k++) chevron(d, 4 + k * 5, WHITE);
                d.accent = WHITE;
                d.number = 69;
                d.rims = 4;
                d.helmet = WHITE;
                break;
            case Challenges.HARD_WIN:
                fill(d, BLACK);
                rect(d, 0, 3, 23, 4, RED);
                rect(d, 0, 7, 23, 8, RED);
                d.accent = RED;
                d.rims = 5;
                d.tires = 1;
                d.spoiler = 2;
                d.number = 99;
                d.helmet = RED;
                break;
            case Challenges.GHOST:
                fill(d, SILVER);
                rect(d, 0, 0, 23, 0, WHITE);
                rect(d, 0, 11, 23, 11, WHITE);
                // a friendly ghost face on the roof
                circle(d, 13.5f, 3.6f, 1.4f, BLACK);
                circle(d, 13.5f, 7.4f, 1.4f, BLACK);
                rect(d, 9, 4, 9, 7, BLACK);
                d.glow = 2;
                d.flame = 2;
                d.lights = 2;
                d.accent = LIME;
                d.helmet = WHITE;
                break;
            case Challenges.AIR:
                fill(d, SKY);
                cloud(d, 4, 3);
                cloud(d, 13, 8);
                cloud(d, 19, 2);
                d.spoiler = 3;
                d.flame = 1;
                d.accent = WHITE;
                d.helmet = WHITE;
                break;
            case Challenges.CHAMPION:
                fill(d, GOLD);
                for (int r = 0; r < Design.GH; r++)
                    for (int c = 10; c <= 13; c++) set(d, c, r, ((c + r) & 1) == 0 ? BLACK : WHITE);
                d.accent = GOLD;
                d.rims = 1;
                d.number = 1;
                d.antenna = 2;
                d.flame = 0;
                d.glow = 4;
                d.helmet = GOLD;
                break;
            case Challenges.FULL_TUNE:
                for (int r = 0; r < Design.GH; r++)
                    for (int c = 0; c < Design.GW; c++) set(d, c, r, mod(c - r, 6) < 3 ? YELLOW : BLACK);
                d.accent = YELLOW;
                d.rims = 2;
                d.tires = 3;
                d.helmet = YELLOW;
                break;
            case Challenges.OWN_TRACK:
                for (int r = 0; r < Design.GH; r++)
                    for (int c = 0; c < 3; c++) {
                        set(d, c, r, mod(c + r, 4) < 2 ? RED : WHITE);
                        set(d, 23 - c, r, mod(c - r, 4) < 2 ? RED : WHITE);
                    }
                rect(d, 3, 5, 20, 6, WHITE);
                d.accent = WHITE;
                d.lights = 1;
                d.antenna = 1;
                d.tires = 2;
                d.helmet = YELLOW;
                break;
            case Challenges.ALL_TRACKS:
                fill(d, BLUE);
                star(d, 4, 3);
                star(d, 9, 8);
                star(d, 14, 3);
                star(d, 19, 8);
                star(d, 21, 2);
                star(d, 3, 9);
                d.accent = GOLD;
                d.number = 6;
                d.rims = 1;
                d.glow = 1;
                d.helmet = GOLD;
                break;
            default: // Challenges.PRO
                d.pattern = Design.P_FLAMES;
                d.accent = BLACK;
                d.glow = 3;
                d.flame = 3;
                d.rims = 2;
                d.lights = 2;
                d.helmet = BLACK;
                break;
        }
        d.touch();
        return d;
    }

    /** Puts design id onto the player's car model car (design and body color) and saves it. */
    static void apply(Game game, int id) {
        Settings st = game.settings;
        int car = st.car;
        Design src = make(id, car);
        Design d = game.designs[car];
        d.pattern = src.pattern;
        d.accent = src.accent;
        d.number = src.number;
        d.tires = src.tires;
        d.rims = src.rims;
        d.spoiler = src.spoiler;
        d.antenna = src.antenna;
        d.helmet = src.helmet;
        d.glow = src.glow;
        d.flame = src.flame;
        d.lights = src.lights;
        System.arraycopy(src.paint, 0, d.paint, 0, d.paint.length);
        d.touch();
        d.save(st, car);
        st.color = BODY[id];
        st.save();
    }

    // ------------------------------------------------------------------ painting helpers (grid: front to the right)

    private static int mod(int a, int m) {
        return ((a % m) + m) % m;
    }

    private static void set(Design d, int c, int r, int pal) {
        if (c < 0 || r < 0 || c >= Design.GW || r >= Design.GH) return;
        d.paint[r * Design.GW + c] = (byte) (pal + 1);
    }

    private static void fill(Design d, int pal) {
        java.util.Arrays.fill(d.paint, (byte) (pal + 1));
    }

    private static void rect(Design d, int c0, int r0, int c1, int r1, int pal) {
        for (int r = r0; r <= r1; r++) for (int c = c0; c <= c1; c++) set(d, c, r, pal);
    }

    private static void circle(Design d, float cx, float cy, float rad, int pal) {
        for (int r = 0; r < Design.GH; r++)
            for (int c = 0; c < Design.GW; c++) {
                float dx = c - cx, dy = r - cy;
                if (dx * dx + dy * dy <= rad * rad) set(d, c, r, pal);
            }
    }

    /** A chevron at column c pointing to the back (left). */
    private static void chevron(Design d, int c, int pal) {
        for (int r = 0; r < Design.GH; r++) {
            int off = Math.abs(r * 2 - (Design.GH - 1)) / 2;
            set(d, c + off, r, pal);
            set(d, c + off + 1, r, pal);
        }
    }

    private static void cloud(Design d, int c, int r) {
        circle(d, c, r, 1.6f, 0);
        circle(d, c + 1.8f, r - 0.6f, 1.4f, 0);
        circle(d, c - 1.7f, r + 0.4f, 1.1f, 0);
    }

    private static void star(Design d, int c, int r) {
        set(d, c, r, GOLD);
        set(d, c - 1, r, GOLD);
        set(d, c + 1, r, GOLD);
        set(d, c, r - 1, GOLD);
        set(d, c, r + 1, GOLD);
    }

    /** Two branches of laurel along the sides, meeting at the front. */
    private static void laurel(Design d) {
        for (int c = 4; c < 20; c += 2) {
            int r = 1 + (c - 4) / 8;
            set(d, c, r, GREEN);
            set(d, c + 1, r + 1, LIME);
            set(d, c, Design.GH - 1 - r, GREEN);
            set(d, c + 1, Design.GH - 2 - r, LIME);
        }
    }
}
