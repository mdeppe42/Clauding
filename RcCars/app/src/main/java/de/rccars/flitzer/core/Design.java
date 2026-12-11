package de.rccars.flitzer.core;

/**
 * The player's own look for one car model: paint pattern, a hand painted top view, start number and
 * parts (tires, rims, spoiler, antenna, helmet, underglow, turbo flame, headlights). Purely visual:
 * nothing here changes how the car drives.
 */
public final class Design {
    public static final String[] PATTERNS = {"Uni", "Streifen", "Flammen", "Punkte", "Karo", "Blitz", "Tarnung",
            "Zweifarbig", "Gemalt"};
    public static final int P_PLAIN = 0, P_STRIPES = 1, P_FLAMES = 2, P_DOTS = 3, P_CHECK = 4, P_BOLT = 5, P_CAMO = 6,
            P_TWOTONE = 7, P_PAINT = 8;

    /** Accent, helmet and brush colors. */
    public static final int[] PALETTE = {
            0xFFF5F5F5, 0xFF212121, 0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF7CB342,
            0xFF2E7D32, 0xFF00897B, 0xFF29B6F6, 0xFF1E88E5, 0xFF5E35B1, 0xFFEC407A,
            0xFFB0BEC5, 0xFFFFB300, 0xFF6D4C41, 0xFF616161};

    public static final String[] COLOR_NAMES = {"Weiß", "Schwarz", "Rot", "Orange", "Gelb", "Hellgrün", "Grün", "Petrol",
            "Himmelblau", "Blau", "Lila", "Pink", "Silber", "Gold", "Braun", "Grau"};

    public static final String[] TIRES = {"Standard", "Slicks", "Stollen", "Breit"};
    public static final String[] RIMS = {"Silber", "Gold", "Schwarz", "Stern", "Weiß", "Akzent"};
    public static final String[] SPOILERS = {"Ohne", "Klein", "Groß", "Doppel"};
    /** Antenna kinds; "Normal" is a plain whip without a flag (added last, so saved designs keep theirs). */
    public static final String[] ANTENNAS = {"Ohne", "Fähnchen", "Zielflagge", "Normal"};
    public static final int ANT_NONE = 0, ANT_FLAG = 1, ANT_CHECKER = 2, ANT_PLAIN = 3;
    public static final String[] GLOWS = {"Aus", "Blau", "Grün", "Pink", "Orange"};
    public static final int[] GLOW_COLORS = {0, 0xFF40C4FF, 0xFF69F0AE, 0xFFFF4081, 0xFFFFAB40};
    public static final String[] FLAMES = {"Orange", "Blau", "Grün", "Lila"};
    public static final int[][] FLAME_COLORS = {{0xFFFF9100, 0xFFFFEA00}, {0xFF2979FF, 0xFF80D8FF},
            {0xFF00E676, 0xFFCCFF90}, {0xFFD500F9, 0xFFFF80AB}};
    public static final String[] LIGHTS = {"Weiß", "Gelb", "Xenon"};
    public static final int[] LIGHT_COLORS = {0xFFFFF8E1, 0xFFFFE082, 0xFFE1F5FE};

    /** Size of the painting grid (top view, front to the right). */
    public static final int GW = 24, GH = 12;

    public int pattern = P_STRIPES;
    public int accent;          // palette index
    public int number;          // 0 = none, 1..99
    public int tires, rims, spoiler, antenna = 1, helmet = 2, glow, flame, lights;
    /** Painting: 0 = not painted (pattern shows), 1..16 = palette index + 1. */
    public final byte[] paint = new byte[GW * GH];
    /** Changes whenever the design changes (for caches). */
    public int version;

    private static int stamp = 1;

    public Design() {
        touch();
    }

    public void touch() {
        synchronized (Design.class) {
            version = stamp++;
        }
    }

    private int paintedVersion = -1;
    private boolean painted;

    /** Whether any cell is painted (checked again after each {@link #touch}). */
    public boolean painted() {
        int v = version;
        if (paintedVersion != v) {
            boolean any = false;
            for (int i = 0; i < paint.length && !any; i++) any = paint[i] != 0;
            painted = any;
            paintedVersion = v;
        }
        return painted;
    }

    public static Design defaults(int car) {
        Design d = new Design();
        d.number = 7;
        // stadium truck with a small wing, the baja bug on knobbly tyres with a plain antenna
        d.spoiler = car == 1 ? 1 : 0;
        d.tires = car == 2 ? 2 : 0;
        d.antenna = car == 2 ? ANT_PLAIN : ANT_FLAG;
        d.helmet = car == 3 ? 2 : 9;
        return d;
    }

    public Design copy() {
        Design d = new Design();
        d.pattern = pattern;
        d.accent = accent;
        d.number = number;
        d.tires = tires;
        d.rims = rims;
        d.spoiler = spoiler;
        d.antenna = antenna;
        d.helmet = helmet;
        d.glow = glow;
        d.flame = flame;
        d.lights = lights;
        System.arraycopy(paint, 0, d.paint, 0, paint.length);
        d.version = version;
        return d;
    }

    /** A random but pleasant design (keeps nothing of the old one except the painting). */
    public void randomize(java.util.Random r) {
        pattern = r.nextInt(P_PAINT);
        accent = r.nextInt(PALETTE.length);
        number = 1 + r.nextInt(99);
        tires = r.nextInt(TIRES.length);
        rims = r.nextInt(RIMS.length);
        spoiler = r.nextInt(SPOILERS.length);
        antenna = r.nextInt(ANTENNAS.length);
        helmet = r.nextInt(PALETTE.length);
        glow = r.nextInt(GLOWS.length);
        flame = r.nextInt(FLAMES.length);
        lights = r.nextInt(LIGHTS.length);
        touch();
    }

    public int accentColor() {
        return PALETTE[accent];
    }

    // ------------------------------------------------------------------ storage

    public String encode() {
        StringBuilder sb = new StringBuilder("D1;");
        int[] v = {pattern, accent, number, tires, rims, spoiler, antenna, helmet, glow, flame, lights};
        for (int i = 0; i < v.length; i++) sb.append(v[i]).append(';');
        for (int i = 0; i < paint.length; i++) sb.append((char) ('a' + paint[i]));
        return sb.toString();
    }

    public static Design decode(String s, int car) {
        Design d = defaults(car);
        if (s == null || !s.startsWith("D1;")) return d;
        try {
            String[] p = s.split(";");
            int[] v = new int[11];
            for (int i = 0; i < v.length; i++) v[i] = Integer.parseInt(p[1 + i]);
            d.pattern = M.clamp(v[0], 0, PATTERNS.length - 1);
            d.accent = M.clamp(v[1], 0, PALETTE.length - 1);
            d.number = M.clamp(v[2], 0, 99);
            d.tires = M.clamp(v[3], 0, TIRES.length - 1);
            d.rims = M.clamp(v[4], 0, RIMS.length - 1);
            d.spoiler = M.clamp(v[5], 0, SPOILERS.length - 1);
            d.antenna = M.clamp(v[6], 0, ANTENNAS.length - 1);
            d.helmet = M.clamp(v[7], 0, PALETTE.length - 1);
            d.glow = M.clamp(v[8], 0, GLOWS.length - 1);
            d.flame = M.clamp(v[9], 0, FLAMES.length - 1);
            d.lights = M.clamp(v[10], 0, LIGHTS.length - 1);
            if (p.length > 12) {
                String g = p[12];
                for (int i = 0; i < d.paint.length && i < g.length(); i++) d.paint[i] = (byte) M.clamp(g.charAt(i) - 'a', 0, 16);
            }
        } catch (RuntimeException e) {
            return defaults(car);
        }
        d.touch();
        return d;
    }

    public static Design load(Settings st, int car) {
        return decode(st.getString("design_" + car, ""), car);
    }

    public void save(Settings st, int car) {
        st.putString("design_" + car, encode());
    }

    // ------------------------------------------------------------------ painting the body

    /**
     * Color of a painted body point. u, v, w are local coordinates in world units (u forward, v to the
     * right, w up), hl / hw the half length and half width, wMid the height of the side's middle line,
     * side the share of the surface normal pointing sideways (0 = top, 1 = side).
     */
    public int paint(int base, float u, float v, float w, float hl, float hw, float wMid, float side) {
        int acc = PALETTE[accent];
        float uf = u / hl, vf = v / hw;
        // the hand painted cells lie on top of every pattern
        if (painted()) {
            int col = M.clamp((int) Math.floor((uf + 1f) * 0.5f * GW), 0, GW - 1);
            int row = M.clamp((int) Math.floor((vf + 1f) * 0.5f * GH), 0, GH - 1);
            int p = paint[row * GW + col];
            if (p > 0) return PALETTE[p - 1];
        }
        boolean isSide = side > 0.62f;
        switch (pattern) {
            case P_STRIPES:
                if (!isSide) {
                    float av = Math.abs(vf);
                    if (av > 0.09f && av < 0.30f) return acc;
                } else if (Math.abs(w - wMid) < 0.9f && uf > -0.85f && uf < 0.9f) {
                    return acc;
                }
                return base;
            case P_FLAMES: {
                float t = 1f - uf;  // 0 at the nose
                float across = isSide ? (w - wMid) * 0.45f : vf * 2.2f;
                float len = 0.5f + 0.42f * (0.5f + 0.5f * M.sin(across * 5.2f + 1.1f)) * (0.55f + 0.45f * M.cos(across * 1.7f));
                if (t < len * 0.55f) return M.mix(acc, 0xFFFFEB3B, 0.65f);
                if (t < len) return acc;
                return base;
            }
            case P_DOTS: {
                float a = isSide ? w : v;
                float cu = u / 6.5f, ca = a / 6.5f + (((int) Math.floor(cu)) & 1) * 0.5f;
                float du = cu - (float) Math.floor(cu) - 0.5f, da = ca - (float) Math.floor(ca) - 0.5f;
                return du * du + da * da < 0.075f ? acc : base;
            }
            case P_CHECK: {
                float a = isSide ? w : v;
                int k = (int) Math.floor(u / 4.5f + 100) + (int) Math.floor(a / 4.5f + 100);
                return (k & 1) == 0 ? acc : base;
            }
            case P_BOLT: {
                float tri = Math.abs(((u / 7f) % 2f + 2f) % 2f - 1f) * 2f - 1f;
                if (isSide) {
                    float c = wMid + tri * 2.0f;
                    if (Math.abs(w - c) < 1.1f && uf > -0.9f && uf < 0.92f) return acc;
                } else {
                    float c = tri * hw * 0.22f;
                    if (Math.abs(v - c) < 1.3f) return acc;
                }
                return base;
            }
            case P_CAMO: {
                float a = isSide ? w : v;
                float n = Noise.fbm(u * 0.11f + 17f, a * 0.11f + (isSide ? 40f : 3f));
                if (n < 0.42f) return acc;
                if (n > 0.6f) return M.mix(base, 0xFF1B1B1B, 0.45f);
                return base;
            }
            case P_TWOTONE:
                return w > wMid + 0.5f || !isSide ? acc : base;
            case P_PAINT: {
                int col = (int) Math.floor((uf + 1f) * 0.5f * GW), row = (int) Math.floor((vf + 1f) * 0.5f * GH);
                col = M.clamp(col, 0, GW - 1);
                row = M.clamp(row, 0, GH - 1);
                int p = paint[row * GW + col];
                return p > 0 ? PALETTE[p - 1] : base;
            }
            default:
                return base;
        }
    }

    // ------------------------------------------------------------------ start numbers

    /** Whether the digit (0..9) covers the point (x, y) of a cell 0..1 wide and 0..1.6 high (y down). */
    public static boolean seg7(int digit, float x, float y) {
        final int[] masks = {0x3F, 0x06, 0x5B, 0x4F, 0x66, 0x6D, 0x7D, 0x07, 0x7F, 0x6F};
        int m = masks[digit];
        float t = 0.2f;
        if (x < -0.02f || x > 1.02f || y < -0.02f || y > 1.62f) return false;
        boolean left = x < t, right = x > 1 - t, top = y < t, mid = Math.abs(y - 0.8f) < t / 2, bot = y > 1.6f - t;
        boolean upper = y < 0.8f, lower = y > 0.8f;
        if ((m & 1) != 0 && top) return true;
        if ((m & 2) != 0 && right && upper) return true;
        if ((m & 4) != 0 && right && lower) return true;
        if ((m & 8) != 0 && bot) return true;
        if ((m & 16) != 0 && left && lower) return true;
        if ((m & 32) != 0 && left && upper) return true;
        return (m & 64) != 0 && mid;
    }

    /**
     * Start number disc: returns the color at offset (a, b) from the disc center (radius r, b along the
     * reading direction downwards) or 0 if the point is outside the disc.
     */
    public static int numberDisc(int number, float a, float b, float r) {
        float d2 = a * a + b * b;
        if (d2 > r * r) return 0;
        if (d2 > r * r * 0.78f) return 0xFF212121;
        if (number <= 0) return 0xFFF5F5F5;
        int digits = number >= 10 ? 2 : 1;
        float ch = r * 1.05f, cw = ch / 1.6f, gap = cw * 0.25f;
        float total = digits * cw + (digits - 1) * gap;
        float x = (a + total / 2) / cw, y = (b + ch / 2) / ch * 1.6f;
        if (digits == 2) {
            if (x < 1f) return seg7(number / 10, x, y) ? 0xFF212121 : 0xFFF5F5F5;
            x -= 1f + gap / cw;
            return seg7(number % 10, x, y) ? 0xFF212121 : 0xFFF5F5F5;
        }
        return seg7(number % 10, x, y) ? 0xFF212121 : 0xFFF5F5F5;
    }
}
