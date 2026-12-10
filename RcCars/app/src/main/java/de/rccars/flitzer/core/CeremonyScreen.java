package de.rccars.flitzer.core;

import java.util.Random;

/**
 * The award ceremony after the last race of a championship, in the evening stadium: the camera
 * glides to the stage, the third, the second and then the winner drop onto the podium, confetti
 * and fireworks follow, and at the end the final standings and the prize money. A tap skips ahead.
 */
final class CeremonyScreen {
    private static final int SKIP = 1, MENU = 2;
    /** When the cars land (third, second, first) and when the standings come in. */
    private static final float[] LAND = {1.6f, 2.8f, 4.2f};
    private static final float FALL = 0.6f, PANEL = 7.2f;
    /** Scene units per game unit for the cars on the podium. */
    private static final float CAR_SCALE = 0.074f;

    final Ui ui = new Ui();
    private final Game game;
    private float t;
    private final int[] bySlot = new int[4];
    private final String[] names = new String[4];
    private final int[] points = new int[4];
    private final boolean[] me = new boolean[4];
    private int rank, prize, landed;
    /** Time spent in black waiting for the stadium and the cars to be painted. */
    private float wait;

    // pictures of the three cars on the podium, baked in the background
    private final GImage[] img = new GImage[3];
    private final int[][] org = new int[3][2];
    private final float[] q = new float[3];
    /** Size of each car on its block: the big truck is drawn a little smaller so it fits. */
    private final float[] fit = new float[3];
    private final boolean[] has = new boolean[3];
    private volatile boolean baked;
    private Thread baker;
    private StadiumArt spots;
    private final float[] tmp = new float[4];

    CeremonyScreen(Game game) {
        this.game = game;
    }

    /** Starts the ceremony for the championship that just ended (the race is still loaded). */
    void open(Race race, int finalRank, int coins) {
        t = 0;
        wait = 0;
        landed = 0;
        rank = finalRank;
        prize = coins;
        final int[] pts = game.settings.cupPoints;
        Integer[] idx = {0, 1, 2, 3};
        java.util.Arrays.sort(idx, new java.util.Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                if (pts[b] != pts[a]) return pts[b] - pts[a];
                // equal points: the player is placed ahead (as in the final rank)
                return (b == 3 ? 1 : 0) - (a == 3 ? 1 : 0);
            }
        });
        String[] roster = Race.rosterNames(game.settings.cupSeed);
        for (int i = 0; i < 4; i++) {
            int s = idx[i];
            bySlot[i] = s;
            points[i] = pts[s];
            me[i] = s == 3;
            names[i] = s == 3 ? "Du" : (race != null && s < race.cars.length ? race.cars[s].name : roster[Math.min(s, 2)]);
        }
        disposeCars();
        bake(race);
        game.backdrop.cut();
        game.backdrop.prepare(Backdrop.STADIUM, game.vw);
    }

    private void disposeCars() {
        final Thread b = baker;
        if (b != null) {
            try {
                b.join(3000);
            } catch (InterruptedException e) {
                // ignore
            }
        }
        for (int i = 0; i < 3; i++) {
            if (img[i] != null) img[i].dispose();
            img[i] = null;
            has[i] = false;
        }
        baked = false;
    }

    /** The three podium cars as seen from the camera, a little from above and turned to the front. */
    private void bake(Race race) {
        final Car[] cars = new Car[3];
        for (int p = 0; p < 3; p++) {
            int s = bySlot[p];
            cars[p] = race != null && s < race.cars.length ? race.cars[s] : null;
        }
        final Platform pf = game.platform;
        final float scale = Math.max(0.6f, Math.min(2.2f, game.scale));
        if (spots == null || spots.vw != Math.round(game.vw)) spots = new StadiumArt(Math.round(game.vw), 2);
        final float[] yaw = new float[3];
        final float[] px = new float[3];
        for (int p = 0; p < 3; p++) {
            spots.podiumSpot(p, tmp);
            float wd = cars[p] != null ? cars[p].spec.width : 30f;
            fit[p] = wd > 30f ? (float) Math.pow(30f / wd, 1.5) : 1f;
            px[p] = tmp[2] * CAR_SCALE * fit[p];
            // facing the camera at three quarters, the outer two turned towards the middle
            float off = (float) Math.atan2((tmp[0] - game.vw / 2) / tmp[2], (StadiumArt.POD_Z0 + StadiumArt.POD_Z1) / 2);
            float heading = p == 0 ? 2.05f : (p == 1 ? 1.15f : 2.25f);
            yaw[p] = heading - off;
        }
        baker = new Thread(new Runnable() {
            @Override
            public void run() {
                int[] o = new int[2];
                for (int p = 0; p < 3; p++) {
                    Car c = cars[p];
                    if (c == null) continue;
                    CarSpec cs = c.spec;
                    float qq = px[p] * scale;
                    GImage im = CarBaker.still(pf, cs.style, cs.length, cs.width, c.color, c.design, c.number, yaw[p], 16f,
                            qq, 2, o);
                    img[p] = im;
                    org[p][0] = o[0];
                    org[p][1] = o[1];
                    q[p] = qq;
                    has[p] = im != null;
                }
                baked = true;
            }
        }, "podium");
        baker.setPriority(Thread.MIN_PRIORITY + 1);
        baker.start();
    }

    void update(float dt) {
        // stay in black until the stadium and the cars are ready (for a moment at most)
        if (t == 0 && wait < 2.5f && !(baked && game.backdrop.showing(Backdrop.STADIUM))) {
            wait += dt;
            return;
        }
        t += dt;
        // a thump for every car that lands, a fanfare for the winner
        while (landed < 3 && t >= LAND[landed]) {
            landed++;
            game.sfx(Sfx.LAND, 0.9f);
            if (landed == 3) game.sfx(Sfx.RECORD, 1f);
        }
    }

    /** Height of a car above its block (in scene units): falling, then a small bounce. */
    private float lift(int p) {
        float t0 = LAND[2 - p];
        if (t < t0 - FALL) return -1f;
        if (t < t0) {
            float k = (t - (t0 - FALL)) / FALL;
            return 7f * (1f - k * k);
        }
        float b = (t - t0) / 0.38f;
        if (b < 1f) return 0.55f * M.sin(b * M.PI) * (1f - b * 0.4f);
        return 0f;
    }

    void render(Gfx g) {
        ui.beginFrame();
        float vw = game.vw, cx = vw / 2;
        float glide = M.clamp(t / 3.2f, 0f, 1f);
        glide = glide * glide * (3 - 2 * glide);
        game.backdrop.party = M.clamp((t - LAND[2]) / 0.8f, 0f, 1f);
        game.backdrop.draw(g, vw, Backdrop.STADIUM, -0.9f * (1f - glide), hook);
        confetti(g, vw);
        // fade in from black
        if (t < 0.6f) {
            g.setColor(M.alpha(0xFF000000, 1f - t / 0.6f));
            g.fillRect(0, 0, vw, Game.VH);
        }
        if (t < PANEL) ui.add(SKIP, 0, 0, vw, Game.VH);
        // title
        float ta = M.clamp((t - 0.5f) / 0.5f, 0f, 1f);
        if (ta > 0) {
            g.setAlpha(ta);
            Ui.text(g, "SIEGEREHRUNG", cx, 70 - (1 - ta) * 20, 46, Gfx.ALIGN_CENTER, 0xFFFFD740);
            String sub = rank == 1 ? "Du bist Meister!" : "Meisterschaft beendet";
            Ui.text(g, sub, cx, 108, 24, Gfx.ALIGN_CENTER, 0xFFFFFFFF);
            g.setAlpha(1f);
        }
        if (t >= PANEL) standings(g, vw, cx);
    }

    private final Backdrop.Hook hook = new Backdrop.Hook() {
        @Override
        public void live(int layer, Gfx g, float time) {
            if (layer == 2) podium(g);
        }
    };

    /** The cars on their blocks, with shadows, dust when they land and name tags. */
    private void podium(Gfx g) {
        if (spots == null || spots.vw != Math.round(game.vw)) spots = new StadiumArt(Math.round(game.vw), 2);
        // second and third first, the winner in the middle on top
        for (int k = 0; k < 3; k++) {
            int p = k == 0 ? 1 : (k == 1 ? 2 : 0);
            float h = lift(p);
            if (h < 0) continue;
            spots.podiumSpot(p, tmp);
            float sx = tmp[0], sy = tmp[1], unit = tmp[2];
            // shadow, smaller and lighter while the car is high
            float sh = M.clamp(1f - h / 7f, 0.2f, 1f);
            g.setColor(M.alpha(0xFF000000, 0.35f * sh));
            g.fillOval(sx, sy + unit * 0.15f, unit * 2.1f * (0.6f + 0.4f * sh), unit * 0.45f * (0.6f + 0.4f * sh));
            if (baked && has[p] && img[p] != null) {
                GImage im = img[p];
                float sc = unit * CAR_SCALE * fit[p] / q[p];
                float squash = 1f;
                float since = t - LAND[2 - p];
                if (since > 0 && since < 0.18f) squash = 1f - 0.1f * M.sin(since / 0.18f * M.PI);
                float dw = im.width() * sc, dh = im.height() * sc * squash;
                float dy = sy - h * unit - org[p][1] * sc * squash;
                g.image(im, 0, 0, im.width(), im.height(), sx - org[p][0] * sc, dy, dw, dh);
            }
            float since = t - LAND[2 - p];
            if (since > 0 && since < 0.7f) {
                // dust and a flash when it lands
                float a = 1f - since / 0.7f;
                g.setColor(M.alpha(0xFFE9E4DA, 0.55f * a));
                for (int i = 0; i < 7; i++) {
                    float d = (i - 3) / 3f;
                    g.fillCircle(sx + d * unit * (1.2f + since * 3f), sy - unit * 0.1f - since * unit * 0.6f * (1 - Math.abs(d)),
                            unit * (0.22f + since * 0.5f));
                }
                g.setBlend(Gfx.BLEND_LIGHT);
                g.radialGradient(sx, sy - unit, unit * 4f, M.alpha(0xFFFFF4D0, 0.6f * a), 0x00FFF4D0);
                g.fillCircle(sx, sy - unit, unit * 4f);
                g.setBlend(Gfx.BLEND_NORMAL);
            }
            if (since > 0.25f) {
                // name tag on the front of the block
                float a = M.clamp((since - 0.25f) / 0.3f, 0f, 1f);
                spots.podiumFront(p, tmp);
                float tx = tmp[0], ty = tmp[3] + 26;
                String label = names[p];
                float size = 20;
                float w = Math.max(120, g.textWidth(label, size, true) + 40);
                g.setAlpha(a);
                int col = me[p] ? 0xFFFFC107 : 0xEE263238;
                g.setColor(0x66000000);
                g.fillRoundRect(tx - w / 2 + 2, ty - 17 + 3, tx + w / 2 + 2, ty + 17 + 3, 17);
                g.setColor(col);
                g.fillRoundRect(tx - w / 2, ty - 17, tx + w / 2, ty + 17, 17);
                g.setColor(me[p] ? 0xFF3E2723 : 0xFFFFFFFF);
                g.text(label, tx, ty + size * 0.36f, size, Gfx.ALIGN_CENTER, true);
                g.setAlpha(1f);
            }
        }
        // the winner's cup above the car
        float since = t - LAND[2];
        if (since > 0.5f) {
            spots.podiumSpot(0, tmp);
            float a = M.clamp((since - 0.5f) / 0.4f, 0f, 1f);
            float y = tmp[1] - tmp[2] * 3.6f - (1 - a) * 30 + M.sin(t * 2f) * 4;
            g.setAlpha(a);
            g.setBlend(Gfx.BLEND_LIGHT);
            g.radialGradient(tmp[0], y, 90, 0x88FFE082, 0x00FFE082);
            g.fillCircle(tmp[0], y, 90);
            g.setBlend(Gfx.BLEND_NORMAL);
            g.save();
            g.translate(tmp[0], y);
            g.scale(0.55f, 0.55f);
            RaceScreen.trophy(g, 0, 0, 0xFFFFD740);
            g.restore();
            g.setAlpha(1f);
        }
    }

    private static final int[] PAPER = {0xFFFFD740, 0xFFFF5252, 0xFF40C4FF, 0xFF69F0AE, 0xFFE040FB, 0xFFFFFFFF,
            0xFFFF9100};

    /** Confetti: two bursts from the stage when the winner lands, then a soft rain. */
    private void confetti(Gfx g, float vw) {
        float since = t - LAND[2];
        if (since <= 0) return;
        Random r = new Random(5);
        int n = game.effectiveQuality() == 0 ? 70 : 150;
        for (int i = 0; i < n; i++) {
            int col = PAPER[r.nextInt(PAPER.length)];
            float x0, y0, vx, vy, delay;
            boolean burst = i < n / 2;
            if (burst) {
                boolean left = (i & 1) == 0;
                x0 = vw / 2 + (left ? -1 : 1) * 330;
                y0 = 470;
                vx = (left ? 1 : -1) * (40 + r.nextFloat() * 260) + (r.nextFloat() - 0.5f) * 120;
                vy = -(420 + r.nextFloat() * 380);
                delay = r.nextFloat() * 0.15f;
            } else {
                x0 = r.nextFloat() * vw;
                y0 = -20 - r.nextFloat() * 300;
                vx = (r.nextFloat() - 0.5f) * 40;
                vy = 0;
                delay = 0.3f + r.nextFloat() * 1.5f;
            }
            float spin = 4 + r.nextFloat() * 8, sway = 10 + r.nextFloat() * 20, ph = r.nextFloat() * 6;
            float tau = since - delay;
            if (tau <= 0) continue;
            // drag pulls the burst to a slow flutter downwards
            float k = 2.2f, fallV = 70 + r.nextFloat() * 50;
            float e = (float) Math.exp(-k * tau);
            float x = x0 + vx / k * (1 - e) + M.sin(tau * 2.2f + ph) * sway;
            float y = y0 + vy / k * (1 - e) + fallV * tau;
            if (!burst) y = ((y0 + fallV * tau) % (Game.VH + 340)) - 20;
            if (y > Game.VH + 20) continue;
            float w = 7 + r.nextFloat() * 4, h = 4 + r.nextFloat() * 3;
            float flip = M.cos(tau * spin + ph);
            float a = burst ? M.clamp(1.6f - tau * 0.25f, 0f, 1f) : 1f;
            if (a <= 0) continue;
            g.setColor(M.alpha(flip > 0 ? col : M.darker(col, 0.3f), a));
            g.save();
            g.translate(x, y);
            g.rotate(tau * spin * 0.5f + ph);
            g.fillRect(-w / 2, -h / 2 * Math.abs(flip) - 0.5f, w / 2, h / 2 * Math.abs(flip) + 0.5f);
            g.restore();
        }
    }

    /** The final standings and the prize money, sliding up from below. */
    private void standings(Gfx g, float vw, float cx) {
        float k = M.clamp((t - PANEL) / 0.45f, 0f, 1f);
        k = 1f - (1f - k) * (1f - k);
        float top = 548 + (1f - k) * 200;
        float l = cx - 600, r = cx + 600;
        Ui.panel(g, l, top, r, top + 156, 0xEE1B1F2E);
        int col = rank == 1 ? 0xFFFFD740 : (rank == 2 ? 0xFFCFD8DC : (rank == 3 ? 0xFFD7A27A : 0xFF90A4AE));
        String head = rank == 1 ? "Meister!" : rank + ". Platz in der Meisterschaft";
        Ui.text(g, head, l + 34, top + 46, 30, Gfx.ALIGN_LEFT, col);
        // the four drivers with their points
        float colW = 205;
        for (int i = 0; i < 4; i++) {
            float x = l + 34 + i * colW, y = top + 92;
            int c = me[i] ? 0xFFFFD740 : 0xFFFFFFFF;
            Ui.plainText(g, (i + 1) + ". " + names[i], x, y, 21, Gfx.ALIGN_LEFT, c, true);
            Ui.plainText(g, points[i] + " Punkte", x, y + 26, 18, Gfx.ALIGN_LEFT, me[i] ? 0xFFFFE082 : 0xFFB0BEC5, false);
        }
        // prize money and the way back
        String m = "+" + prize + " Münzen Preisgeld";
        float mw = g.textWidth(m, 22, true);
        float mx = r - 34 - mw;
        Ui.coin(g, mx - 22, top + 38, 13);
        Ui.plainText(g, m, mx, top + 46, 22, Gfx.ALIGN_LEFT, 0xFFFFE082, true);
        Ui.pill(g, ui, MENU, r - 300, top + 76, r - 34, top + 132, "Hauptmenü", 0xFF1E88E5, 0xFFFFFFFF, 28);
    }

    void click(int b) {
        if (b == SKIP) {
            if (t < PANEL) {
                t = PANEL;
                while (landed < 3) landed++;
            }
            return;
        }
        if (b == MENU) {
            game.sfx(Sfx.CLICK, 0.8f);
            disposeCars();
            game.toMainMenu();
        }
    }

    void key(int code) {
        if (code == Game.KEY_ENTER || code == Game.KEY_BACK) click(t < PANEL ? SKIP : MENU);
    }

    /** For tools that drive the game: jump to the end of the ceremony. */
    void skip() {
        click(SKIP);
    }
}
