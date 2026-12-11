package de.rccars.flitzer.core;

import java.util.ArrayList;
import java.util.Random;

/** One race: cars, physics, collisions, hazards, lap counting and the camera. Drawing is done by {@link WorldRenderer}. */
public final class Race {
    public static final float DT = 1f / 120f;
    public static final int COUNTDOWN = 0;
    public static final int RUNNING = 1;
    public static final int PLAYER_DONE = 2;
    public static final float[] SKILL = {0.85f, 0.92f, 0.99f};
    public static final float[] CORNER = {0.86f, 0.95f, 1.03f};

    public final Track track;
    public final Car[] cars;
    public final Car player;
    public final Car[] order;
    private final AiDriver[] ai;
    private final float[] progMark, progT;
    public final int laps;
    public final ArrayList<Obstacle> statics = new ArrayList<Obstacle>();
    public final ArrayList<Obstacle> dynamics = new ArrayList<Obstacle>();
    public final Critter[] critters;
    public final Items items;
    private final int difficulty;
    /** Milliseconds of vibration requested by the race (read and cleared by the game). */
    public int vibrate;
    /** Set by the controls: the player fires the item. */
    public boolean fire;
    /** The player pressed the turbo button. */
    public boolean turboFire;
    /** How often the player fired the turbo. */
    public int turbosUsed;

    public int state = COUNTDOWN;
    public float countdown = 3.5f;
    public float time;
    public float stateTime;
    private float acc;
    public float simTime;

    public float inSteer, inThrottle, inBrake;
    public boolean autopilot;

    // camera (ground point in the middle of the screen, visible height in view units)
    public float camX, camY, viewH = 470f;
    float shake, shakeX, shakeY;

    public final SkidMarks skids;
    /** Bow waves of cars driving through water. */
    public final Wakes wakes = new Wakes();
    private float[] wakeT;
    public final Particles particles = new Particles();
    private final float[] lastRear;
    private final boolean[] wasSkidding;

    private final int[] events = new int[48];
    private final float[] eventVol = new float[48];
    private int eventCount;
    public String banner;
    public float bannerTime;
    public int bannerColor = 0xFFFFFFFF;

    private final Random rnd = new Random(7);
    private final float[] tmp = new float[3];

    // hazards for the AI
    final float[] hzX = new float[160], hzY = new float[160], hzR = new float[160];

    /** Race setup beyond track, car and laps. */
    public static final class Options {
        /** Computer cars (0 for a time trial). */
        public int opponents = 3;
        public boolean items = true;
        public int weather = Settings.SUN;
        /** Steering assist for the player: 0 off, 1 light, 2 strong. */
        public int assist;
        /** Seed of the field (names, colors, cars) - the same for every race of a championship; 0 = race seed. */
        public long rosterSeed;
        /** Best lap to race against (see {@link Ghost}), or null. */
        public Ghost ghost;
        /** Time trial: the ghost is shown and replaced by every faster lap. */
        public boolean trial;
        /** Multiplayer: the field in grid order (replaces the computer cars of {@link #opponents}). */
        public Entry[] roster;
        /** Multiplayer: the connection to the other players. */
        public Link link;
    }

    /** One car of a multiplayer field. */
    public static final class Entry {
        public CarSpec spec;
        public int color;
        public String name;
        public Design design;
        /** Driven on this device (the player's car, or a computer car of the host). */
        public boolean local;
        /** A computer driver (on the host's device). */
        public boolean ai;
    }

    /**
     * Multiplayer: the race's connection to the other players. Each device drives its own cars; the
     * others are moved by what arrives ({@link Car#remote}).
     */
    public interface Link {
        /** Before every simulation step: move the remote cars, apply what the others did. */
        void step(Race r, float dt);

        /** A car of this device used an item (its effect has started here). */
        void itemUsed(Race r, Car c, int kind, Car target);
    }

    /** Multiplayer: the connection, or null. */
    public final Link link;
    /** Multiplayer: the countdown waits until all players have loaded the track. */
    public boolean hold;

    public final Options options;
    public final int weather;
    /** Grip factor of the weather (rain makes everything slippery). */
    public final float gripFactor;
    private AiDriver assistAi;

    // puddles (rain)
    public float[] pdX = new float[0], pdY = new float[0], pdRx = new float[0], pdRy = new float[0], pdA = new float[0];
    private float thunderT = 9f;

    // ghost of the best lap: playback and recording of the player's current lap
    public Ghost ghost;
    public final Ghost.Sample ghostNow = new Ghost.Sample();
    public boolean ghostVisible;
    private Ghost lapRec = new Ghost();
    /** Best lap of this session (time trial), to be saved by the screen. */
    public Ghost sessionBest;

    // replay of the last seconds
    public final Replay replay;
    public boolean replaying;

    // statistics for the challenges
    public int cleanLaps, shortcutMask, lapHitsStart, itemsUsedByPlayer;
    public float maxAir;

    public Race(Track track, CarSpec playerSpec, int playerColor, int laps, int difficulty, boolean withPlayer, long seed) {
        this(track, playerSpec, playerColor, laps, difficulty, withPlayer, seed, new Options());
    }

    public Race(Track track, CarSpec playerSpec, int playerColor, int laps, int difficulty, boolean withPlayer, long seed,
                Options opt) {
        this.track = track;
        this.laps = laps;
        this.options = opt;
        this.weather = opt.weather;
        this.gripFactor = weather == Settings.RAIN ? 0.8f : 1f;
        this.link = opt.link;
        this.hold = opt.link != null;
        Random r = new Random(opt.rosterSeed != 0 ? opt.rosterSeed : seed);
        int nOpp = M.clamp(opt.opponents, 0, 3);
        int total = nOpp + (withPlayer ? 1 : 0);
        if (total == 0) total = nOpp = 1;
        Entry[] roster = opt.roster;
        if (roster != null) total = roster.length;
        cars = new Car[total];
        ai = new AiDriver[total];
        progMark = new float[total];
        progT = new float[total];
        java.util.Arrays.fill(progMark, -1e9f);
        int[] cols = new int[CarSpec.COLORS.length - 1];
        int k = 0;
        for (int i = 0; i < CarSpec.COLORS.length; i++) if (CarSpec.COLORS[i] != playerColor) cols[k++] = CarSpec.COLORS[i];
        shuffle(cols, r);
        int[] names = {0, 1, 2, 3, 4, 5};
        shuffle(names, r);
        float[] bias = {-0.5f, 0.35f, 0.65f, -0.15f};
        int[] specs = {0, 1, 2, 3};
        shuffle(specs, r);
        int d = M.clamp(difficulty, 0, 2);
        Car pl = null;
        for (int i = 0; i < total; i++) {
            boolean isPlayer = roster != null ? roster[i].local && !roster[i].ai : withPlayer && i == total - 1;
            Car c;
            if (roster != null) {
                Entry e = roster[i];
                c = new Car(e.spec, e.color, isPlayer ? "Du" : e.name, isPlayer, i + 1);
                c.design = e.design;
                c.remote = !e.local;
                if (c.remote && !e.ai) c.tag = e.name;
                if (isPlayer) pl = c;
                if (e.local && e.ai) {
                    float var = (i - 1) * 0.012f;
                    float pace = track.def.aiPace;
                    ai[i] = new AiDriver((SKILL[d] + var) * pace, (CORNER[d] + var) * pace, bias[i % bias.length], seed + i * 31);
                }
            } else if (isPlayer) {
                c = new Car(playerSpec, playerColor, "Du", true, i + 1);
                pl = c;
            } else {
                CarSpec spec = CarSpec.ALL[specs[i] % CarSpec.ALL.length];
                c = new Car(spec, cols[i % cols.length], CarSpec.AI_NAMES[names[i]], false, i + 1);
                float var = (i - 1) * 0.012f;
                float pace = track.def.aiPace;
                ai[i] = new AiDriver((SKILL[d] + var) * pace, (CORNER[d] + var) * pace, bias[i], seed + i * 31);
            }
            track.gridSlot(total == 1 ? 0 : i, tmp);
            c.place(tmp[0], tmp[1], tmp[2]);
            c.idx = track.nearestGlobal(c.x, c.y);
            c.safeIdx = c.idx;
            c.sector = Track.SECTORS - 1;
            c.laps = -1;
            c.speedMul = ai[i] != null ? ai[i].skill : 1f;
            c.weatherGrip = gripFactor;
            cars[i] = c;
        }
        player = pl;
        order = cars.clone();
        lastRear = new float[cars.length * 4];
        wasSkidding = new boolean[cars.length];

        for (int i = 0; i < track.obstacles.size(); i++) {
            Obstacle o = track.obstacles.get(i);
            if (o.dynamic()) dynamics.add(o.copy());
            else if (track.wallDist(o.x, o.y) - o.extent() < track.margin + 40f) statics.add(o);
        }
        critters = new Critter[track.critterSpawns.size()];
        for (int i = 0; i < critters.length; i++) {
            float[] cs = track.critterSpawns.get(i);
            critters[i] = new Critter((int) cs[0], cs[1], cs[2], cs[3], cs[4], cs[5], seed * 7 + i);
        }
        skids = new SkidMarks(Theme.of(track.def.theme));
        wakeT = new float[cars.length];
        Car focus = player != null ? player : cars[0];
        camX = focus.x;
        camY = focus.y;
        this.difficulty = d;
        items = new Items(this, seed, opt.items);
        if (player != null && opt.assist > 0) {
            assistAi = new AiDriver(1f, 1f, 0f, seed + 5);
            assistAi.noShortcuts = true;
        }
        if (weather == Settings.RAIN) makePuddles(new Random(seed * 3 + 1));
        ghost = opt.trial ? opt.ghost : null;
        replay = new Replay(this);
    }

    /** Puddles on the road for a rainy race: along the lap, away from the grid, bridges and tunnels. */
    private void makePuddles(Random r) {
        int n = M.clamp(track.n / 26, 8, 26);
        float[] x = new float[n], y = new float[n], rx = new float[n], ry = new float[n], a = new float[n];
        int m = 0;
        for (int tries = 0; tries < n * 6 && m < n; tries++) {
            int i = 24 + r.nextInt(track.n - 40);
            if (track.zMain[i] > 0.5f || track.walled[i]) continue;
            float lat = (r.nextFloat() * 2f - 1f) * track.hwAt(i) * 0.55f;
            float px = track.offX(i, lat), py = track.offY(i, lat);
            if (track.surfaceAt(px, py) != Track.ROAD) continue;
            boolean close = false;
            for (int j = 0; j < m; j++) if (M.len(x[j] - px, y[j] - py) < 160) close = true;
            if (close) continue;
            x[m] = px;
            y[m] = py;
            rx[m] = 30 + r.nextFloat() * 26;
            ry[m] = rx[m] * (0.45f + r.nextFloat() * 0.25f);
            a[m] = (float) Math.atan2(track.ty[i], track.tx[i]) + (r.nextFloat() - 0.5f) * 0.6f;
            m++;
        }
        pdX = java.util.Arrays.copyOf(x, m);
        pdY = java.util.Arrays.copyOf(y, m);
        pdRx = java.util.Arrays.copyOf(rx, m);
        pdRy = java.util.Arrays.copyOf(ry, m);
        pdA = java.util.Arrays.copyOf(a, m);
    }

    private boolean inPuddle(float x, float y) {
        for (int i = 0; i < pdX.length; i++) {
            float dx = x - pdX[i], dy = y - pdY[i];
            if (Math.abs(dx) > pdRx[i] || Math.abs(dy) > pdRx[i]) continue;
            float c = M.cos(pdA[i]), sn = M.sin(pdA[i]);
            float u = (dx * c + dy * sn) / pdRx[i], v = (-dx * sn + dy * c) / pdRy[i];
            if (u * u + v * v < 1f) return true;
        }
        return false;
    }

    /** The opponents' names of a championship (same order as the cars, without the player). */
    static String[] rosterNames(long seed) {
        Random r = new Random(seed);
        shuffle(new int[CarSpec.COLORS.length - 1], r);
        int[] names = {0, 1, 2, 3, 4, 5};
        shuffle(names, r);
        String[] out = new String[3];
        for (int i = 0; i < 3; i++) out[i] = CarSpec.AI_NAMES[names[i]];
        return out;
    }

    float rndF() {
        return rnd.nextFloat();
    }

    private static void shuffle(int[] a, Random r) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            int t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }

    public int timeMs() {
        return Math.round(time * 1000f);
    }

    // ------------------------------------------------------------------ events

    void event(int id, float vol) {
        if (eventCount < events.length) {
            events[eventCount] = id;
            eventVol[eventCount] = vol;
            eventCount++;
        }
    }

    public int pollEvents(int[] out, float[] vol) {
        int n = Math.min(eventCount, out.length);
        System.arraycopy(events, 0, out, 0, n);
        System.arraycopy(eventVol, 0, vol, 0, n);
        eventCount = 0;
        return n;
    }

    void showBanner(String text, float seconds, int color) {
        banner = text;
        bannerTime = seconds;
        bannerColor = color;
    }

    /** Sound of an animal / hazard, quieter with distance from the camera. */
    void critterEvent(Critter c, int sfx) {
        float d = M.len(c.x - camX, c.y - camY);
        float v = M.clamp(1f - d / 1100f, 0f, 1f);
        if (v > 0.05f) event(sfx, v);
    }

    void feathers(Critter c) {
        int col1, col2;
        switch (c.type) {
            case Critter.CHICKEN:
                col1 = 0xFFFFFFFF;
                col2 = 0xFFF5E6C8;
                break;
            case Critter.FROG:
                col1 = 0xCC9CCC65;
                col2 = 0xCCE3F2FD;
                break;
            default:
                col1 = 0xCC8D6E63;
                col2 = 0xCCBCAAA4;
                break;
        }
        for (int k = 0; k < 10; k++) {
            float a = rnd.nextFloat() * M.TAU;
            float sp = 50 + rnd.nextFloat() * 120;
            particles.spawn(c.x, c.y, 12, M.cos(a) * sp, M.sin(a) * sp, 60 + rnd.nextFloat() * 80, 0.9f, 3.5f, 0f,
                    k % 2 == 0 ? col1 : col2, Particles.FLUTTER);
        }
    }

    // ------------------------------------------------------------------ update

    public void update(float frameDt) {
        float dt = Math.min(frameDt, 0.1f);
        if (replaying) {
            replaying = replay.play(dt);
            camera(dt);
            particles.update(dt);
            wakes.update(dt);
            return;
        }
        acc += dt;
        int steps = 0;
        while (acc >= DT && steps < 12) {
            step(DT);
            acc -= DT;
            steps++;
        }
        if (steps >= 12) acc = 0;
        frameEffects(dt);
        camera(dt);
        particles.update(dt);
        wakes.update(dt);
        if (bannerTime > 0) bannerTime -= dt;
        replay.record(dt);
        updateGhost();
        if (weather == Settings.RAIN && state != COUNTDOWN) {
            thunderT -= dt;
            if (thunderT <= 0) {
                thunderT = 14f + rnd.nextFloat() * 18f;
                items.flash = Math.max(items.flash, 0.55f);
                event(Sfx.THUNDER, 0.8f);
            }
        }
    }

    /** Starts the replay of the last seconds (after the finish). */
    public void startReplay() {
        if (replay.frames() < 10) return;
        replaying = true;
        replay.begin();
    }

    public void stopReplay() {
        if (!replaying) return;
        replaying = false;
        replay.end();
    }

    private void updateGhost() {
        ghostVisible = false;
        if (ghost == null || player == null || state == COUNTDOWN || player.finished) return;
        float t = (timeMs() - player.lapStartMs) / 1000f;
        ghostVisible = ghost.sample(t, ghostNow);
    }

    public void step(float dt) {
        simTime += dt;
        stateTime += dt;
        if (link != null) link.step(this, dt);
        if (state == COUNTDOWN) {
            float before = countdown;
            if (!hold) countdown -= dt;
            for (int k = 3; k >= 1; k--) {
                if (before > k && countdown <= k) event(Sfx.COUNT, 1f);
            }
            if (countdown <= 0) {
                state = RUNNING;
                stateTime = 0;
                time = 0;
                event(Sfx.GO, 1f);
                showBanner("LOS!", 1.0f, 0xFF76FF03);
            }
        } else {
            time += dt;
        }

        if (fire && player != null && items.use(player)) itemsUsedByPlayer++;
        fire = false;
        if (turboFire && player != null && !player.finished && fireTurbo(player)) turbosUsed++;
        turboFire = false;
        chargeTurbos(dt);
        boolean playerRacing = player != null && !player.finished;
        for (int i = 0; i < cars.length; i++) {
            Car c = cars[i];
            if (c.remote) continue;
            if (state == COUNTDOWN || c.respawn > 0) {
                c.inThrottle = 0;
                c.inBrake = 0;
                c.inSteer = 0;
                if (state == COUNTDOWN) c.vx = c.vy = 0;
                continue;
            }
            if (c == player && !c.finished && !autopilot) {
                playerInput(c, dt);
                c.speedMul = 1f;
                continue;
            }
            AiDriver d = ai[i];
            if (d == null) d = ai[i] = new AiDriver(0.8f, 0.9f, 0f, 99 + i);
            float mul = d.skill;
            if (c.finished) mul *= 0.65f;
            else if (playerRacing && link == null) {
                float diff = c.progress - player.progress;
                mul *= 1f - M.clamp(diff / 1700f, -1f, 1f) * 0.06f;
            }
            c.speedMul = mul;
            d.drive(c, this, dt);
            items.ai(c, dt, difficulty);
            aiTurbo(c);
            // watchdog: a computer car that makes no headway for a while is put back on the road
            if (c.progress > progMark[i] + 160f || c.respawn > 0 || c.finished) {
                progMark[i] = c.progress;
                progT[i] = 0;
            } else {
                progT[i] += dt;
            }
            if ((d.offTrack() > 4f || progT[i] > 5f) && !c.air && c.respawn <= 0) {
                d.resetRescue();
                progT[i] = 0;
                startRespawn(c, false);
            }
        }

        for (int i = 0; i < cars.length; i++) if (!cars[i].remote) physics(cars[i], dt);
        stepDynamics(dt);
        for (int i = 0; i < critters.length; i++) critters[i].update(dt, this);
        collisions();

        for (int i = 0; i < cars.length; i++) if (!cars[i].remote) track(cars[i]);
        if (options.trial && player != null && state != COUNTDOWN && !player.finished) lapRec.track(timeMs() - player.lapStartMs, player);
        items.update(dt);
        rank();
    }

    // ------------------------------------------------------------------ turbo

    /** Fills every car's turbo meter while the race runs; a burning turbo empties it. */
    private void chargeTurbos(float dt) {
        if (state == COUNTDOWN) return;
        for (int i = 0; i < cars.length; i++) {
            Car c = cars[i];
            if (c.turbo > 0 && !c.turboItem) {
                c.turboCharge = Math.max(0, c.turbo / c.spec.turboTime());
                c.turboFull = 0;
                continue;
            }
            if (c.turbo > 0) continue;
            if (c.finished || c.respawn > 0) continue;
            float rate = 1f / CarSpec.TURBO_CHARGE;
            // drifting and flying fill it a little faster
            if (c.air) rate *= 1.8f;
            else if (c.skid > 110f && c.speed() > 160f) rate *= 1.5f;
            c.turboCharge = Math.min(1f, c.turboCharge + rate * dt);
            if (c.turboCharge >= 1f) c.turboFull += dt;
        }
    }

    /** Fires the turbo of car c if its meter is full; it then burns until the meter is empty. */
    boolean fireTurbo(Car c) {
        if (state != RUNNING || c.turboCharge < 1f || c.turbo > 0 || c.respawn > 0) return false;
        c.turbo = c.spec.turboTime();
        c.turboItem = false;
        c.turboFull = 0;
        event(Sfx.TURBO, volumeFor(c, 1f));
        if (c == player) showBanner("TURBO!", 0.9f, 0xFFFFEB3B);
        return true;
    }

    /** Computer drivers fire a full turbo on a straight, before loose ground or when they fall behind. */
    private void aiTurbo(Car c) {
        if (c.turboCharge < 1f || c.air || c.respawn > 0 || c.finished || c.br >= 0) return;
        boolean straight = track.maxCurvAhead(c.idx, 24) < 1f / 280f;
        boolean slowAhead = false;
        for (int k = 4; k < 26 && !slowAhead; k += 3) {
            int i = track.wrap(c.idx + k);
            int s = track.surfaceAt(track.px[i], track.py[i]);
            if (s == Track.GRAVEL || s == Track.SAND || s == Track.MUD) slowAhead = true;
        }
        if (slowAhead || straight && (c.turboFull > 1.5f || c.place > 1) || c.turboFull > 6f) fireTurbo(c);
    }

    /** The player's controls, blended with the steering assist if it is on. */
    private void playerInput(Car c, float dt) {
        float st = inSteer, th = inThrottle, br = inBrake;
        if (assistAi != null && !c.air) {
            assistAi.resetRescue();
            assistAi.drive(c, this, dt);
            float aS = c.inSteer, aT = c.inThrottle, aB = c.inBrake;
            boolean strong = options.assist >= 2;
            boolean free = Math.abs(st) < 0.06f;
            if (strong) st = free ? aS : M.clamp(st * 0.6f + aS * 0.4f, -1f, 1f);
            else st = free ? aS * 0.5f : M.clamp(st + (aS - st) * 0.2f, -1f, 1f);
            float v = c.forwardSpeed();
            if (th > 0 && aB > 0 && v > 140f) {
                // lift (and with the strong assist brake) before a corner that is too fast
                if (strong) {
                    th = 0;
                    br = Math.max(br, 0.75f);
                } else {
                    th = Math.min(th, 0.35f);
                }
            } else if (strong && th > 0 && aT < 0.5f) {
                th = Math.min(th, 0.5f);
            }
        }
        c.inSteer = st;
        c.inThrottle = th;
        c.inBrake = br;
        if (c.airTime > maxAir && c.air) maxAir = c.airTime;
    }

    private void physics(Car c, float dt) {
        if (c.ghost > 0) c.ghost -= dt;
        if (c.respawn > 0) {
            c.respawn -= dt;
            c.vx *= M.exp(-3 * dt);
            c.vy *= M.exp(-3 * dt);
            c.x += c.vx * dt;
            c.y += c.vy * dt;
            c.z -= 30 * dt;
            if (c.respawn <= 0) finishRespawn(c);
            return;
        }
        boolean onBridge = onBridge(c);
        c.level = onBridge ? 1 : 0;
        int before = c.surface;
        int s = track.surfaceAt(c.x, c.y);
        if (onBridge) s = Track.ROAD;
        if (!c.air && items.onOil(c)) {
            if (before != Track.OIL && c.speed() > 140f) {
                // a slick spins the car
                c.spin += (rnd.nextBoolean() ? 1f : -1f) * (2.5f + c.speed() / 220f);
                c.stun = Math.max(c.stun, 0.5f);
                event(Sfx.SLIP, volumeFor(c, 0.9f));
                if (c == player) showBanner("Rutsch!", 0.8f, 0xFFB0BEC5);
            }
            s = Track.OIL;
        }
        c.surface = s;
        boolean wasPuddle = c.puddle;
        c.puddle = pdX.length > 0 && !c.air && c.level == 0 && s == Track.ROAD && inPuddle(c.x, c.y);
        if (c.puddle && !wasPuddle && c.speed() > 160) {
            event(Sfx.SPLASH, volumeFor(c, 0.45f));
            for (int k = 0; k < 10; k++) {
                float a = rnd.nextFloat() * M.TAU;
                particles.spawn(c.x, c.y, 2, M.cos(a) * 90 + c.vx * 0.3f, M.sin(a) * 90 + c.vy * 0.3f,
                        100 + rnd.nextFloat() * 90, 0.6f, 3f, 2f, 0xCCD6E6F0, Particles.GRAVITY);
            }
        }
        if (!c.air && (s == Track.WATER || s == Track.MUD) && before != s && c.speed() > 140) {
            event(s == Track.WATER ? Sfx.SPLASH : Sfx.BUMP, volumeFor(c, 0.8f));
            int col = s == Track.WATER ? 0xDDCFE8F5 : 0xDD5D4037;
            for (int k = 0; k < 12; k++) {
                float a = rnd.nextFloat() * M.TAU;
                particles.spawn(c.x, c.y, 2, M.cos(a) * 110 + c.vx * 0.25f, M.sin(a) * 110 + c.vy * 0.25f,
                        120 + rnd.nextFloat() * 120, 0.7f, 3.5f, 2f, col, Particles.GRAVITY);
            }
        }
        c.step(dt, track);
        float g = track.rampHeight(c.x, c.y);
        if (onBridge) g = Math.max(g, track.bridgeHeight(c.idx, c.x, c.y));
        boolean wasAir = c.air;
        float impact = c.stepHeight(dt, g);
        if (wasAir && impact > 0) landed(c, impact);
        if (!wasAir && c.air && c.br < 0) jumpLaunch(c);
        if (!c.air && c.level == 0 && c.z < 2f && c.br < 0 && fellOffJump(c)) return;
        if (!c.air && c.level == 0 && track.wallDist(c.x, c.y) > track.margin + 30f) {
            // squeezed through a wall somehow: back onto the road
            startRespawn(c, false);
            return;
        }
        if (!c.air && c.z < 2f && c.level == 0) {
            if (c.surface == Track.DEEP) {
                startRespawn(c, true);
                return;
            }
            for (int i = 0; i < critters.length; i++) {
                Critter p = critters[i];
                if (p.type != Critter.PIT || p.val < 0.6f) continue;
                if (M.len(c.x - p.x, c.y - p.y) < p.r - 6) {
                    startRespawn(c, false);
                    event(Sfx.FALL, volumeFor(c, 1f));
                    return;
                }
            }
        }
        if (!c.air && c.br < 0 && (s == Track.ROAD) && Math.abs(track.lateral(c.idx, c.x, c.y)) < track.hwAt(c.idx)) c.safeIdx = c.idx;
    }

    /**
     * Leaving the lip of a jump: a car that is fast enough gets the lift it needs to reach the landing,
     * so the gap is cleared by everyone who takes it with some speed.
     */
    private void jumpLaunch(Car c) {
        int k = track.jumpAt(c.idx);
        if (k < 0) return;
        int[] jr = track.jumpRanges.get(k);
        int toLip = track.wrap(jr[1] - c.idx), past = track.wrap(c.idx - jr[1]);
        if (toLip > 3 && past > track.wrap(jr[2] - jr[1])) return;
        float v = c.vx * track.tx[c.idx] + c.vy * track.ty[c.idx];
        if (v < 150f) return;
        float dist = (track.wrap(jr[2] - c.idx) + 1) * track.spacing - track.along(c.idx, c.x, c.y);
        float t = dist / v;
        float need = (jr[5] + 6f - c.z + 0.5f * Car.GRAVITY * t * t) / t;
        if (need > c.vz) c.vz = Math.min(need, 560f);
    }

    /** A car that drops into the gap of a jump or short of its landing is put down behind the jump. */
    private boolean fellOffJump(Car c) {
        int k = track.jumpAt(c.idx);
        if (k < 0) return false;
        int[] jr = track.jumpRanges.get(k);
        if (!track.gap[c.idx] && !(track.solid[c.idx] && track.zMain[c.idx] > 14f)) return false;
        c.safeIdx = track.wrap(jr[3] + 3);
        startRespawn(c, false);
        event(Sfx.FALL, volumeFor(c, 0.8f));
        return true;
    }

    private boolean onBridge(Car c) {
        if (c.br >= 0) return false;
        if (track.gap[c.idx]) {
            // flying over the gap of a jump: above the road below, it counts as on the jump
            return c.z > 14f && Math.abs(track.lateral(c.idx, c.x, c.y)) <= track.hwAt(c.idx) + 26;
        }
        if (track.zMain[c.idx] < 0.5f) return false;
        if (Math.abs(track.lateral(c.idx, c.x, c.y)) > track.hwAt(c.idx) + 26) return false;
        return c.z >= track.bridgeHeight(c.idx, c.x, c.y) - 14f;
    }

    private void landed(Car c, float impact) {
        if (impact > 180) {
            event(Sfx.LAND, volumeFor(c, impact / 700f));
            int col = Theme.of(track.def.theme).dust;
            for (int k = 0; k < 10; k++) {
                float a = rnd.nextFloat() * M.TAU;
                particles.spawn(c.x + M.cos(a) * 14, c.y + M.sin(a) * 10, c.z, M.cos(a) * 90, M.sin(a) * 90, 30,
                        0.7f, 5f, 16f, col, 0);
            }
            if (c == player) shake = Math.max(shake, Math.min(8f, impact / 90f));
        }
    }

    private void startRespawn(Car c, boolean water) {
        c.respawn = water ? 1.3f : 1.0f;
        c.air = false;
        c.vz = 0;
        if (water) {
            event(Sfx.SPLASH, volumeFor(c, 1f));
            for (int k = 0; k < 18; k++) {
                float a = rnd.nextFloat() * M.TAU;
                particles.spawn(c.x, c.y, 2, M.cos(a) * 90, M.sin(a) * 90, 150 + rnd.nextFloat() * 160, 0.8f, 4f, 2f,
                        0xEEDDEEF8, Particles.GRAVITY);
            }
            if (c == player) showBanner("Platsch!", 1.2f, 0xFF81D4FA);
        } else if (c == player && c.respawn > 0) {
            showBanner(track.def.theme == TrackDef.THEME_HAUNT ? "Huch!" : "Hoppla!", 1.0f, 0xFFFFCC80);
        }
    }

    private void finishRespawn(Car c) {
        int i = track.wrap(c.safeIdx - 2);
        float lat = 0;
        // keep a little distance from cars near the spot
        for (int k = 0; k < cars.length; k++) {
            Car o = cars[k];
            if (o != c && M.len(o.x - track.px[i], o.y - track.py[i]) < 50) lat = -track.hwAt(i) * 0.45f;
        }
        c.place(track.offX(i, lat), track.offY(i, lat), (float) Math.atan2(track.ty[i], track.tx[i]));
        // back on a bridge or ramp: on its deck, not under it
        c.z = track.gap[i] ? 0 : track.zMain[i];
        c.level = c.z > 0.5f ? 1 : 0;
        c.br = -1;
        c.idx = i;
        c.ghost = 1.6f;
        c.respawn = 0;
        c.surface = Track.ROAD;
    }

    // ------------------------------------------------------------------ dynamic objects

    private void stepDynamics(float dt) {
        for (int i = 0; i < dynamics.size(); i++) {
            Obstacle o = dynamics.get(i);
            float fr = o.kind == Obstacle.BALL || o.kind == Obstacle.GOLFBALL ? 0.8f
                    : (o.kind == Obstacle.PUMPKIN ? 2.2f : 3.2f);
            int s = track.surfaceAt(o.x, o.y);
            if (s == Track.WATER || s == Track.DEEP || s == Track.MUD) fr += 3f;
            else if (s == Track.GROUND || s == Track.SAND) fr *= 1.6f;
            float f = M.exp(-fr * dt);
            o.vx *= f;
            o.vy *= f;
            o.x += o.vx * dt;
            o.y += o.vy * dt;
            float sp = M.len(o.vx, o.vy);
            if (o.kind == Obstacle.CONE) {
                o.angle += sp * dt * 0.02f;
                o.tilt = M.approach(o.tilt, sp > 60 ? 1 : o.tilt, dt * 4);
            } else o.angle += sp * dt / o.r * 0.6f;
            float w = Track.WALL + o.r;
            if (o.x < w) {
                o.x = w;
                o.vx = Math.abs(o.vx) * 0.5f;
            }
            if (o.y < w) {
                o.y = w;
                o.vy = Math.abs(o.vy) * 0.5f;
            }
            if (o.x > track.worldW - w) {
                o.x = track.worldW - w;
                o.vx = -Math.abs(o.vx) * 0.5f;
            }
            if (o.y > track.worldH - w) {
                o.y = track.worldH - w;
                o.vy = -Math.abs(o.vy) * 0.5f;
            }
            if (sp < 1f) continue;
            for (int k = 0; k < statics.size(); k++) {
                Obstacle st = statics.get(k);
                if (Math.abs(st.x - o.x) > st.extent() + o.r + 4 || Math.abs(st.y - o.y) > st.extent() + o.r + 4) continue;
                if (contact(o.x, o.y, o.r, st)) {
                    o.x += cn[0] * cn[2];
                    o.y += cn[1] * cn[2];
                    float vn = o.vx * cn[0] + o.vy * cn[1];
                    if (vn < 0) {
                        o.vx -= 1.5f * vn * cn[0];
                        o.vy -= 1.5f * vn * cn[1];
                    }
                }
            }
            if (wallContact(o.x, o.y, o.r)) {
                o.x += cn[0] * cn[2];
                o.y += cn[1] * cn[2];
                float vn = o.vx * cn[0] + o.vy * cn[1];
                if (vn < 0) {
                    o.vx -= 1.5f * vn * cn[0];
                    o.vy -= 1.5f * vn * cn[1];
                }
            }
            for (int k = i + 1; k < dynamics.size(); k++) {
                Obstacle p = dynamics.get(k);
                float dx = o.x - p.x, dy = o.y - p.y;
                float dd = M.len(dx, dy), rr = o.r + p.r;
                if (dd >= rr || dd < 1e-3f) continue;
                float nx = dx / dd, ny = dy / dd, pen = rr - dd;
                float im1 = 1f / o.mass, im2 = 1f / p.mass;
                o.x += nx * pen * im1 / (im1 + im2);
                o.y += ny * pen * im1 / (im1 + im2);
                p.x -= nx * pen * im2 / (im1 + im2);
                p.y -= ny * pen * im2 / (im1 + im2);
                float rv = (o.vx - p.vx) * nx + (o.vy - p.vy) * ny;
                if (rv < 0) {
                    float j = -1.6f * rv / (im1 + im2);
                    o.vx += j * im1 * nx;
                    o.vy += j * im1 * ny;
                    p.vx -= j * im2 * nx;
                    p.vy -= j * im2 * ny;
                }
            }
        }
    }

    // ------------------------------------------------------------------ collisions

    private final float[] cn = new float[3];

    private boolean contact(float cx, float cy, float rad, Obstacle o) {
        if (o.box) {
            float qx = M.clamp(cx, o.x - o.hw, o.x + o.hw), qy = M.clamp(cy, o.y - o.hh, o.y + o.hh);
            float dx = cx - qx, dy = cy - qy;
            float d2 = dx * dx + dy * dy;
            if (d2 >= rad * rad) return false;
            if (d2 > 1e-6f) {
                float d = M.sqrt(d2);
                cn[0] = dx / d;
                cn[1] = dy / d;
                cn[2] = rad - d;
            } else {
                float px = o.hw - Math.abs(cx - o.x), py = o.hh - Math.abs(cy - o.y);
                if (px < py) {
                    cn[0] = cx > o.x ? 1 : -1;
                    cn[1] = 0;
                    cn[2] = px + rad;
                } else {
                    cn[0] = 0;
                    cn[1] = cy > o.y ? 1 : -1;
                    cn[2] = py + rad;
                }
            }
            return true;
        }
        return circleContact(cx, cy, rad, o.x, o.y, o.r);
    }

    private boolean circleContact(float cx, float cy, float rad, float ox, float oy, float or) {
        float dx = cx - ox, dy = cy - oy;
        float rr = rad + or;
        float d2 = dx * dx + dy * dy;
        if (d2 >= rr * rr) return false;
        float d = M.sqrt(d2);
        if (d < 1e-3f) {
            cn[0] = 1;
            cn[1] = 0;
        } else {
            cn[0] = dx / d;
            cn[1] = dy / d;
        }
        cn[2] = rr - d;
        return true;
    }

    /** Contact with the walls along the roads (the edge of the drivable corridor). */
    private boolean wallContact(float cx, float cy, float rad) {
        float pen = track.wallDist(cx, cy) + rad - track.margin;
        if (pen <= 0) return false;
        track.wallNormal(cx, cy, cn);
        cn[0] = -cn[0];
        cn[1] = -cn[1];
        cn[2] = pen;
        return true;
    }

    private void collisions() {
        for (int i = 0; i < cars.length; i++) {
            Car c = cars[i];
            if (c.respawn > 0 || c.netGone) continue;
            float fx = M.cos(c.a), fy = M.sin(c.a);
            float off = c.circleOffset(), rad = c.radius();
            for (int k = -1; k <= 1; k += 2) {
                float cx = c.x + fx * off * k, cy = c.y + fy * off * k;
                if (c.remote) {
                    // a car of another player only pushes the loose objects here; its own device moves it
                    remotePush(c, cx, cy, rad);
                    continue;
                }
                float w = Track.WALL;
                if (cx - rad < w) hitStatic(c, cx, cy, 1, 0, w - (cx - rad), rad);
                else if (cx + rad > track.worldW - w) hitStatic(c, cx, cy, -1, 0, cx + rad - (track.worldW - w), rad);
                if (cy - rad < w) hitStatic(c, cx, cy, 0, 1, w - (cy - rad), rad);
                else if (cy + rad > track.worldH - w) hitStatic(c, cx, cy, 0, -1, cy + rad - (track.worldH - w), rad);
                if (c.level == 0) {
                    for (int j = 0; j < statics.size(); j++) {
                        Obstacle o = statics.get(j);
                        if (c.z > o.height - 4) continue;
                        if (Math.abs(o.x - cx) > o.extent() + rad + 4 || Math.abs(o.y - cy) > o.extent() + rad + 4) continue;
                        if (contact(cx, cy, rad, o)) hitStatic(c, cx, cy, cn[0], cn[1], cn[2], rad);
                    }
                    if (wallContact(cx, cy, rad)) hitStatic(c, cx, cy, cn[0], cn[1], cn[2], rad);
                }
                walls(c, cx, cy, rad);
                for (int j = 0; j < dynamics.size(); j++) {
                    Obstacle o = dynamics.get(j);
                    if (c.z > o.height || c.level != 0) continue;
                    if (!contact(cx, cy, rad, o)) continue;
                    float nx = cn[0], ny = cn[1], pen = cn[2];
                    c.pressed = 0.25f;
                    float im1 = 1f / c.spec.mass, im2 = 1f / o.mass;
                    c.x += nx * pen * im1 / (im1 + im2);
                    c.y += ny * pen * im1 / (im1 + im2);
                    o.x -= nx * pen * im2 / (im1 + im2);
                    o.y -= ny * pen * im2 / (im1 + im2);
                    float rv = (c.vx - o.vx) * nx + (c.vy - o.vy) * ny;
                    if (rv < 0) {
                        float e = o.kind == Obstacle.BALL || o.kind == Obstacle.GOLFBALL ? 0.7f : 0.3f;
                        float jj = -(1 + e) * rv / (im1 + im2);
                        c.vx += jj * im1 * nx;
                        c.vy += jj * im1 * ny;
                        o.vx -= jj * im2 * nx;
                        o.vy -= jj * im2 * ny;
                        if (-rv > 120 && c.hitCooldown <= 0) {
                            event(Sfx.BUMP, volumeFor(c, -rv / 500f));
                            c.hitCooldown = 0.25f;
                        }
                    }
                }
                if (c.level == 0) {
                    for (int j = 0; j < critters.length; j++) {
                        Critter cr = critters[j];
                        if (cr.type >= Critter.BIRD && cr.type != Critter.GOLFBALL || cr.type == Critter.PIT) continue;
                        if (c.z > cr.z + 30) continue;
                        // the windmill only blocks the lane while a blade sweeps through it
                        if (cr.type == Critter.WINDMILL && cr.val <= 0) continue;
                        if (c.phantom <= 0 && circleContact(cx, cy, rad, cr.contactX(), cr.contactY(), cr.r)) cr.touch(c, this, cn[0], cn[1], cn[2]);
                    }
                }
            }
        }
        for (int i = 0; i < cars.length; i++) {
            for (int j = i + 1; j < cars.length; j++) carCar(cars[i], cars[j]);
        }
    }

    /** A remote car shoves the loose objects it drives into (the car itself is not moved here). */
    private void remotePush(Car c, float cx, float cy, float rad) {
        if (c.level != 0) return;
        for (int j = 0; j < dynamics.size(); j++) {
            Obstacle o = dynamics.get(j);
            if (c.z > o.height || !contact(cx, cy, rad, o)) continue;
            float nx = cn[0], ny = cn[1];
            o.x -= nx * cn[2];
            o.y -= ny * cn[2];
            float rv = (c.vx - o.vx) * nx + (c.vy - o.vy) * ny;
            if (rv < 0) {
                float e = o.kind == Obstacle.BALL || o.kind == Obstacle.GOLFBALL ? 0.7f : 0.3f;
                float im1 = 1f / c.spec.mass, im2 = 1f / o.mass;
                float jj = -(1 + e) * rv / (im1 + im2);
                o.vx -= jj * im2 * nx;
                o.vy -= jj * im2 * ny;
            }
        }
    }

    /** Railings on bridges and the walls of tunnels. */
    private void walls(Car c, float cx, float cy, float rad) {
        if (c.br >= 0) return;
        int i = c.idx;
        if (!track.walled[i]) return;
        float lat = track.lateral(i, cx, cy);
        float latC = track.lateral(i, c.x, c.y);
        float edge = track.hwAt(i) + 6;
        float nxr = -track.ty[i], nyr = track.tx[i];
        if (Math.abs(latC) <= edge) {
            if (lat + rad > edge) hitStatic(c, cx, cy, -nxr, -nyr, lat + rad - edge, rad);
            else if (lat - rad < -edge) hitStatic(c, cx, cy, nxr, nyr, -edge - (lat - rad), rad);
        } else if (c.level == 0 && c.z < 30) {
            float outer = edge + 14;
            if (lat > 0 && lat - rad < outer) hitStatic(c, cx, cy, nxr, nyr, outer - (lat - rad), rad);
            else if (lat < 0 && lat + rad > -outer) hitStatic(c, cx, cy, -nxr, -nyr, lat + rad + outer, rad);
        }
    }

    private void hitStatic(Car c, float cx, float cy, float nx, float ny, float pen, float rad) {
        c.x += nx * pen;
        c.y += ny * pen;
        c.pressed = 0.25f;
        float vn = c.vx * nx + c.vy * ny;
        if (vn >= 0) return;
        float soft = track.def.wallSoft;
        float e = 0.35f - 0.15f * soft;
        float jx = -(1 + e) * vn * nx, jy = -(1 + e) * vn * ny;
        c.vx += jx;
        c.vy += jy;
        float tvx = c.vx - (c.vx * nx + c.vy * ny) * nx, tvy = c.vy - (c.vx * nx + c.vy * ny) * ny;
        // friction along the wall: a hard knock or a fast scrape costs speed, a slow push lets the car slide free
        float tang0 = M.len(tvx, tvy);
        if (tang0 > 1e-3f) {
            float slide = 0.08f * M.clamp((tang0 - 120f) / 200f, 0f, 1f) * tang0 + 0.05f * (1 + e) * -vn;
            float k = Math.min(1f, slide * (1f - 0.6f * soft) / tang0);
            c.vx -= tvx * k;
            c.vy -= tvy * k;
        }
        float rx = cx - c.x, ry = cy - c.y;
        c.spin += (rx * jy - ry * jx) * 0.0006f;
        float impact = -vn;
        if (impact > 130 && c.hitCooldown <= 0) {
            c.hitCooldown = 0.2f;
            c.hits++;
            event(Sfx.HIT, volumeFor(c, impact / 450f));
            float px = cx - nx * rad, py = cy - ny * rad;
            int nSparks = 8 + (int) Math.min(16f, impact / 40f);
            for (int k = 0; k < nSparks; k++) {
                float a = rnd.nextFloat() * M.TAU;
                float sp = 80 + rnd.nextFloat() * 260;
                particles.spawn(px, py, c.z + 8, M.cos(a) * sp + nx * 110, M.sin(a) * sp + ny * 110, 80 + rnd.nextFloat() * 140,
                        0.3f + rnd.nextFloat() * 0.25f, 1.6f, -2f, k % 3 == 0 ? 0xFFFFFFFF : (k % 3 == 1 ? 0xFFFFD54F : 0xFFFF8F00),
                        Particles.GRAVITY | Particles.GLOW | Particles.SPARK);
            }
            // chips of paint and dust
            for (int k = 0; k < 3; k++) {
                float a = rnd.nextFloat() * M.TAU;
                particles.spawn(px, py, c.z + 6, M.cos(a) * 60 + nx * 40, M.sin(a) * 60 + ny * 40, 40, 0.6f, 4f, 14f,
                        0x66CFC6B8, 0);
            }
            if (c == player) shake = Math.max(shake, Math.min(14f, impact / 30f));
        }
        // scraping along the wall: sparks and scratches on the ground at the foot of the wall
        float tang = M.len(tvx, tvy);
        if (tang > 220f && c.z < 6f) {
            float px = cx - nx * rad, py = cy - ny * rad;
            float tx = tvx / tang, ty = tvy / tang;
            skids.add(px - tx * 6f, py - ty * 6f, px + tx * 6f, py + ty * 6f, SkidMarks.SCRATCH);
            if (rnd.nextFloat() < 0.6f) {
                particles.spawn(px, py, c.z + 5, -tx * 120 + nx * 60 + (rnd.nextFloat() - 0.5f) * 80,
                        -ty * 120 + ny * 60 + (rnd.nextFloat() - 0.5f) * 80, 50 + rnd.nextFloat() * 60, 0.22f, 1.3f, -2f,
                        rnd.nextBoolean() ? 0xFFFFE082 : 0xFFFFFFFF, Particles.GRAVITY | Particles.GLOW | Particles.SPARK);
            }
        }
    }

    /** A moving heavy object (swing, wrecking ball, roller) hits car c. */
    void solidHit(Car c, float nx, float ny, float pen, float ovx, float ovy, float weight) {
        c.x += nx * pen;
        c.y += ny * pen;
        c.pressed = 0.25f;
        float rvx = c.vx - ovx, rvy = c.vy - ovy;
        float vn = rvx * nx + rvy * ny;
        if (vn < 0) {
            float j = -(1.4f) * vn * Math.min(1f, weight / (weight + c.spec.mass * 0.4f));
            c.vx += j * nx;
            c.vy += j * ny;
            c.spin += (M.sign(nx * c.vy - ny * c.vx) + 0.3f) * Math.min(4f, -vn / 160f);
            if (-vn > 90 && c.hitCooldown <= 0) {
                c.hitCooldown = 0.3f;
                c.hits++;
                event(Sfx.HIT, volumeFor(c, -vn / 400f));
                if (c == player) shake = Math.max(shake, Math.min(12f, -vn / 35f));
            }
        }
    }

    private void carCar(Car a, Car b) {
        if (a.respawn > 0 || b.respawn > 0 || a.ghost > 0 || b.ghost > 0 || a.phantom > 0 || b.phantom > 0) return;
        // two cars of other players: their devices sort it out
        if (a.remote && b.remote || a.netGone || b.netGone) return;
        if (Math.abs(a.z - b.z) > 22 || a.level != b.level) return;
        float fax = M.cos(a.a), fay = M.sin(a.a), fbx = M.cos(b.a), fby = M.sin(b.a);
        float oa = a.circleOffset(), ob = b.circleOffset();
        if (Math.abs(a.x - b.x) > 80 || Math.abs(a.y - b.y) > 80) return;
        for (int i = -1; i <= 1; i += 2) {
            float ax = a.x + fax * oa * i, ay = a.y + fay * oa * i;
            for (int j = -1; j <= 1; j += 2) {
                float bx = b.x + fbx * ob * j, by = b.y + fby * ob * j;
                float dx = ax - bx, dy = ay - by;
                float rr = a.radius() + b.radius();
                float d2 = dx * dx + dy * dy;
                if (d2 >= rr * rr || d2 < 1e-4f) continue;
                float d = M.sqrt(d2);
                float nx = dx / d, ny = dy / d, pen = rr - d;
                float ima = 1f / a.spec.mass, imb = 1f / b.spec.mass;
                // a remote car takes its share of the knock on its own device: here only the local one moves
                float ka = a.remote ? 0f : 1f, kb = b.remote ? 0f : 1f;
                a.x += nx * pen * ima / (ima + imb) * ka;
                a.y += ny * pen * ima / (ima + imb) * ka;
                b.x -= nx * pen * imb / (ima + imb) * kb;
                b.y -= ny * pen * imb / (ima + imb) * kb;
                float rv = (a.vx - b.vx) * nx + (a.vy - b.vy) * ny;
                if (rv < 0) {
                    float jj = -1.3f * rv / (ima + imb);
                    a.vx += jj * ima * nx * ka;
                    a.vy += jj * ima * ny * ka;
                    b.vx -= jj * imb * nx * kb;
                    b.vy -= jj * imb * ny * kb;
                    float rax = ax - a.x, ray = ay - a.y, rbx = bx - b.x, rby = by - b.y;
                    a.spin += (rax * ny - ray * nx) * jj * ima * 0.0005f * ka;
                    b.spin -= (rbx * ny - rby * nx) * jj * imb * 0.0005f * kb;
                    if (-rv > 110 && a.hitCooldown <= 0 && b.hitCooldown <= 0) {
                        a.hitCooldown = b.hitCooldown = 0.25f;
                        float vol = Math.max(volumeFor(a, -rv / 450f), volumeFor(b, -rv / 450f));
                        event(Sfx.BUMP, vol);
                        if (a == player || b == player) shake = Math.max(shake, Math.min(8f, -rv / 50f));
                    }
                }
            }
        }
    }

    float volumeFor(Car c, float v) {
        v = M.clamp(v, 0.15f, 1f);
        if (c == player || player == null) return v;
        float d = M.len(c.x - camX, c.y - camY);
        return v * M.clamp(1f - d / 900f, 0f, 1f) * 0.7f;
    }

    // ------------------------------------------------------------------ laps & ranking

    private void track(Car c) {
        if (c.respawn > 0) return;
        int prev = c.idx;
        int idx;
        if (c.br < 0) {
            idx = track.nearestLocal(c.x, c.y, prev, 10);
            float d2 = track.distSq(idx, c.x, c.y);
            float far = track.hwAt(idx) * 2.6f;
            if (d2 > far * far) {
                int g = track.nearestGlobal(c.x, c.y);
                if (track.distSq(g, c.x, c.y) < d2 * 0.3f) idx = g;
            }
            // entering a shortcut?
            for (int b = 0; b < track.branches.length; b++) {
                Track.Branch br = track.branches[b];
                int rel = track.wrap(idx - br.from);
                if (rel > 30 && rel < track.n - 6) continue;
                int j = br.path.nearestLocal(c.x, c.y, 6, 8);
                if (j < 3) continue;
                float bd = br.path.distSq(j, c.x, c.y);
                if (bd < d2 * 0.6f && bd < br.path.hw * br.path.hw * 1.6f) {
                    c.br = b;
                    c.bj = j;
                    if (c == player) shortcutMask |= 1 << b;
                    idx = track.branchToMain(b, j);
                    break;
                }
            }
        } else {
            Track.Branch br = track.branches[c.br];
            int j = br.path.nearestLocal(c.x, c.y, c.bj, 8);
            float bd = br.path.distSq(j, c.x, c.y);
            int mi = track.nearestLocal(c.x, c.y, track.branchToMain(c.br, j), 14);
            float md = track.distSq(mi, c.x, c.y);
            boolean atEnd = j >= br.path.n - 3;
            boolean atStart = j <= 1;
            if ((atEnd || atStart) && md < bd * 1.2f || md < bd * 0.35f && md < track.hwAt(mi) * track.hwAt(mi)) {
                c.br = -1;
                idx = mi;
            } else {
                c.bj = j;
                idx = track.branchToMain(c.br, j);
            }
        }
        c.idx = idx;
        int sPrev = track.sectorOf(prev), sNew = track.sectorOf(idx);
        if (sPrev == Track.SECTORS - 1 && sNew == 0) {
            if (c.sector == Track.SECTORS - 1) {
                c.laps++;
                c.sector = 0;
                lapCompleted(c);
            }
        } else if (sPrev == 0 && sNew == Track.SECTORS - 1) {
            if (c.sector == 0) {
                c.laps--;
                c.sector = Track.SECTORS - 1;
            }
        } else if (sNew == c.sector + 1) {
            c.sector = sNew;
        } else if (sNew == c.sector - 1 && sNew >= 0) {
            c.sector = sNew;
        }
        float s = idx * track.spacing;
        float cap = c.sector >= Track.SECTORS - 1 ? track.length : track.sectorStart(c.sector + 1) * track.spacing + track.spacing;
        if (c.sector == Track.SECTORS - 1 && sNew == 0) s = track.length;
        c.progress = c.laps * track.length + Math.min(s, cap);
        if (c.finished) c.progress = 1e9f - c.finishMs;

        float ptx, pty;
        if (c.br >= 0) {
            Path p = track.branches[c.br].path;
            ptx = p.tx[c.bj];
            pty = p.ty[c.bj];
        } else {
            ptx = track.tx[idx];
            pty = track.ty[idx];
        }
        float dot = M.cos(c.a) * ptx + M.sin(c.a) * pty;
        float vdot = c.vx * ptx + c.vy * pty;
        if (state != COUNTDOWN && dot < -0.4f && vdot < -40f) c.wrongWay += DT;
        else c.wrongWay = Math.max(0, c.wrongWay - DT * 3);
    }

    private void lapCompleted(Car c) {
        if (c.laps <= 0 || c.finished) return;
        int now = timeMs();
        int lap = now - c.lapStartMs;
        c.lapStartMs = now;
        c.lastLapMs = lap;
        boolean best = c.bestLapMs < 0 || lap < c.bestLapMs;
        if (best) c.bestLapMs = lap;
        if (c == player) {
            if (c.hits == lapHitsStart) cleanLaps++;
            lapHitsStart = c.hits;
            lapRec.finish(lap);
            if (options.trial) {
                if (lapRec.valid() && (sessionBest == null || lap < sessionBest.lapMs)) sessionBest = lapRec;
                if (lapRec.valid() && (ghost == null || lap < ghost.lapMs)) ghost = lapRec;
            }
            lapRec = new Ghost();
        }
        if (c.laps >= laps) {
            c.finished = true;
            c.finishMs = now;
            if (c == player) {
                state = PLAYER_DONE;
                stateTime = 0;
                rank();
                event(Sfx.FINISH, 1f);
                showBanner("ZIEL!  Platz " + c.place, 3f, c.place == 1 ? 0xFFFFD740 : 0xFFFFFFFF);
            }
            return;
        }
        if (c == player) {
            event(Sfx.LAP, 1f);
            if (c.laps == laps - 1) showBanner("Letzte Runde!", 1.8f, 0xFFFFD740);
            else showBanner("Runde " + (c.laps + 1) + "/" + laps, 1.6f, 0xFFFFFFFF);
        }
    }

    private void rank() {
        for (int i = 1; i < order.length; i++) {
            Car c = order[i];
            int j = i - 1;
            while (j >= 0 && ahead(c, order[j])) {
                order[j + 1] = order[j];
                j--;
            }
            order[j + 1] = c;
        }
        for (int i = 0; i < order.length; i++) order[i].place = i + 1;
    }

    private static boolean ahead(Car a, Car b) {
        if (a.finished != b.finished) return a.finished;
        if (a.finished) return a.finishMs < b.finishMs;
        return a.progress > b.progress;
    }

    public boolean allFinished() {
        for (int i = 0; i < cars.length; i++) if (!cars[i].finished) return false;
        return true;
    }

    // ------------------------------------------------------------------ effects & camera

    private void frameEffects(float dt) {
        Theme th = Theme.of(track.def.theme);
        for (int i = 0; i < cars.length; i++) {
            Car c = cars[i];
            float fx = M.cos(c.a), fy = M.sin(c.a);
            float rx = -fy, ry = fx;
            float bx = c.x - fx * c.spec.length * 0.3f, by = c.y - fy * c.spec.length * 0.3f;
            float w = c.spec.width * 0.42f;
            float lx = bx - rx * w, ly = by - ry * w, rrx = bx + rx * w, rry = by + ry * w;
            float sp = c.speed();
            boolean ground = !c.air && c.respawn <= 0 && c.z < 3;
            boolean skidding = ground && ((c.skid > 95f && sp > 90f)
                    || (c.inBrake > 0 && c.forwardSpeed() > 220f)
                    || ((c.surface == Track.OIL || c.surface == Track.ICE) && sp > 110f));
            if (c.surface == Track.WATER || c.surface == Track.DEEP) skidding = false;
            boolean soft = c.surface == Track.MUD || c.surface == Track.SAND || c.surface == Track.GROUND
                    || c.surface == Track.GRAVEL;
            boolean grassy = c.surface == Track.GROUND && th.grass;
            boolean trail = ground && sp > 60f && ((soft && th.tracksOffroad) || grassy || c.surface == Track.MUD);
            if ((skidding || trail) && wasSkidding[i]) {
                int kind;
                if (c.surface == Track.ROAD || c.surface == Track.OIL || c.surface == Track.ICE) kind = SkidMarks.ROAD;
                else if (c.surface == Track.MUD) kind = SkidMarks.RUT;
                else if (grassy) kind = SkidMarks.GRASS;
                else kind = SkidMarks.SOFT;
                skids.add(lastRear[i * 4], lastRear[i * 4 + 1], lx, ly, kind);
                skids.add(lastRear[i * 4 + 2], lastRear[i * 4 + 3], rrx, rry, kind);
            }
            // bow waves in water
            if (!c.air && (c.surface == Track.WATER || c.surface == Track.DEEP) && sp > 50f) {
                wakeT[i] -= dt;
                if (wakeT[i] <= 0) {
                    wakeT[i] = 0.07f;
                    wakes.add(c.x + fx * c.spec.length * 0.3f, c.y + fy * c.spec.length * 0.3f, c.a, sp);
                }
            }
            wasSkidding[i] = skidding || trail;
            lastRear[i * 4] = lx;
            lastRear[i * 4 + 1] = ly;
            lastRear[i * 4 + 2] = rrx;
            lastRear[i * 4 + 3] = rry;

            // mud on the body: picked up on soft ground, washed off in water and puddles
            if (ground) {
                int su = c.surface;
                float k = sp / 300f;
                if (su == Track.MUD) c.dirt += dt * k * 0.7f;
                else if (su == Track.SAND) c.dirt += dt * k * 0.22f;
                else if (su == Track.GROUND && th.tracksOffroad) c.dirt += dt * k * 0.1f;
                else if (su == Track.WATER || su == Track.DEEP) c.dirt -= dt * (0.5f + k);
                if (c.puddle) c.dirt -= dt * 0.6f;
            }
            if (weather == Settings.RAIN) c.dirt -= dt * 0.015f;
            if (c.respawn > 0 && c.surface == Track.DEEP) c.dirt -= dt;
            c.dirt = M.clamp(c.dirt, 0f, 1f);
            if (!ground) {
                if (c.turbo > 0 && rnd.nextFloat() < dt * 40f) turboFlame(c, fx, fy);
                continue;
            }
            int s = c.surface;
            if (s == Track.GRAVEL && sp > 70f && rnd.nextFloat() < dt * sp * 0.08f) {
                // flying pebbles
                particles.spawn(bx + (rnd.nextFloat() - 0.5f) * 12, by + (rnd.nextFloat() - 0.5f) * 12, 3,
                        -c.vx * 0.25f + (rnd.nextFloat() - 0.5f) * 90, -c.vy * 0.25f + (rnd.nextFloat() - 0.5f) * 90,
                        140 + rnd.nextFloat() * 80, 0.5f, 2f, 0, rnd.nextBoolean() ? 0xFF8F8A80 : 0xFFB5AEA2, Particles.GRAVITY);
            }
            if ((s == Track.GROUND || s == Track.SAND || s == Track.MUD || s == Track.GRAVEL) && sp > 110f
                    && rnd.nextFloat() < dt * sp * 0.05f) {
                int col = s == Track.SAND ? th.sandDust : (s == Track.MUD ? 0xCC4E342E : (rnd.nextBoolean() ? th.dust : th.dust2));
                particles.spawn(bx + (rnd.nextFloat() - 0.5f) * 14, by + (rnd.nextFloat() - 0.5f) * 14, 3,
                        -c.vx * 0.15f + (rnd.nextFloat() - 0.5f) * 60, -c.vy * 0.15f + (rnd.nextFloat() - 0.5f) * 60,
                        s == Track.MUD ? 90 : 20, 0.6f, s == Track.MUD ? 3f : 4f, s == Track.MUD ? 0 : 14f, col,
                        s == Track.MUD ? Particles.GRAVITY : 0);
            }
            if (s == Track.ROAD && th.roadDust && sp > 260f && rnd.nextFloat() < dt * sp * 0.015f) {
                particles.spawn(bx, by, 3, -c.vx * 0.1f, -c.vy * 0.1f, 15, 0.7f, 4f, 16f, th.dust, 0);
            }
            if (s == Track.WATER && sp > 60f && rnd.nextFloat() < dt * sp * 0.08f) {
                particles.spawn(bx, by, 3, (rnd.nextFloat() - 0.5f) * 120, (rnd.nextFloat() - 0.5f) * 120,
                        100 + rnd.nextFloat() * 80, 0.6f, 3f, 2f, 0xDDE1F5FE, Particles.GRAVITY);
            }
            if (skidding && (s == Track.ROAD || s == Track.ICE) && rnd.nextFloat() < dt * 18f) {
                particles.spawn(rnd.nextBoolean() ? lx : rrx, rnd.nextBoolean() ? ly : rry, 3,
                        (rnd.nextFloat() - 0.5f) * 40, (rnd.nextFloat() - 0.5f) * 40, 20, 0.7f, 5f, 16f, 0x66DDDDDD, 0);
            }
            if (c.turbo > 0 && rnd.nextFloat() < dt * 40f) turboFlame(c, fx, fy);
            if (weather == Settings.RAIN && s == Track.ROAD && sp > 150f && rnd.nextFloat() < dt * sp * (c.puddle ? 0.12f : 0.03f)) {
                // spray from the wet road
                float side = rnd.nextBoolean() ? 1f : -1f;
                particles.spawn(bx + rx * w * side, by + ry * w * side, 3, -c.vx * 0.2f + rx * side * 50f,
                        -c.vy * 0.2f + ry * side * 50f, 60 + rnd.nextFloat() * 50, 0.45f, 3.2f, 10f, 0x88E3EEF5,
                        Particles.GRAVITY);
            }
        }
    }

    private void turboFlame(Car c, float fx, float fy) {
        float ex = c.x - fx * c.spec.length * 0.55f, ey = c.y - fy * c.spec.length * 0.55f;
        int[] fc = Design.FLAME_COLORS[c.design != null ? c.design.flame : 0];
        particles.spawn(ex, ey, c.z + 8, -fx * 120 + (rnd.nextFloat() - 0.5f) * 50, -fy * 120 + (rnd.nextFloat() - 0.5f) * 50,
                10, 0.3f, 4f, -6f, rnd.nextBoolean() ? fc[0] : fc[1], Particles.GLOW);
        // the electric motor sparks under full power
        if (rnd.nextFloat() < 0.35f) {
            float side = rnd.nextBoolean() ? 1f : -1f;
            float px = c.x - fx * c.spec.length * 0.32f - fy * side * c.spec.width * 0.3f;
            float py = c.y - fy * c.spec.length * 0.32f + fx * side * c.spec.width * 0.3f;
            particles.spawn(px, py, c.z + 6, (rnd.nextFloat() - 0.5f) * 160 - fy * side * 60, (rnd.nextFloat() - 0.5f) * 160 + fx * side * 60,
                    90 + rnd.nextFloat() * 90, 0.18f, 1.4f, -4f, rnd.nextBoolean() ? 0xFFB3E5FC : 0xFFFFFFFF,
                    Particles.GLOW | Particles.GRAVITY | Particles.SPARK);
        }
    }

    private float camAheadX, camAheadY, camZoom;

    /**
     * Follows the focus car: leads in the driving direction and looks ahead into the coming bend,
     * zooms out with speed and in while the car is in the air.
     */
    private void camera(float dt) {
        Car f = player != null ? player : order[0];
        float lead = 0.3f;
        float tx = f.x + M.clamp(f.vx * lead, -260, 260), ty = f.y + M.clamp(f.vy * lead, -200, 200) - f.z * 0.4f;
        // look ahead along the road: the point some way down the track pulls the view into the curve
        float ax = 0, ay = 0;
        Path p = f.br >= 0 ? track.branches[f.br].path : track.main;
        int idx = f.br >= 0 ? f.bj : f.idx;
        float sp = f.speed();
        if (p != null && idx >= 0 && idx < p.n) {
            int ahead = Math.round((120f + sp * 0.35f) / p.spacing);
            int j = p.closed ? p.idx(idx + ahead) : Math.min(p.n - 1, idx + ahead);
            float lx = p.px[j] - f.x, ly = p.py[j] - f.y;
            float l = M.len(lx, ly);
            float maxA = 110f;
            if (l > maxA) {
                lx *= maxA / l;
                ly *= maxA / l;
            }
            ax = lx * 0.55f;
            ay = ly * 0.55f;
        }
        float ka = 1f - M.exp(-2f * dt);
        camAheadX += (ax - camAheadX) * ka;
        camAheadY += (ay - camAheadY) * ka;
        tx += camAheadX;
        ty += camAheadY;
        if (state == COUNTDOWN) {
            // before the start: show the start bridge with its lights as well
            tx = M.lerp(tx, track.px[0], 0.4f);
            ty = M.lerp(ty, track.py[0] - 40f, 0.4f);
        }
        float k = 1f - M.exp(-4.5f * dt);
        camX += (tx - camX) * k;
        camY += (ty - camY) * k;
        // in the air: come closer for the jump
        float zoomIn = f.air ? M.clamp((f.z - 8f) * 1.1f, 0f, 70f) : 0f;
        camZoom += (zoomIn - camZoom) * (1f - M.exp(-(zoomIn > camZoom ? 3f : 1.8f) * dt));
        float vh = 425f + Math.min(sp, 700f) * 0.17f - camZoom;
        viewH += (vh - viewH) * (1f - M.exp(-1.5f * dt));
        shake *= M.exp(-7f * dt);
        shakeX = (rnd.nextFloat() - 0.5f) * shake;
        shakeY = (rnd.nextFloat() - 0.5f) * shake;
    }

    /** Fills hzX/hzY/hzR with obstacles and hazards near (x, y); returns the count. */
    int hazardsNear(float x, float y, float range) {
        int n = 0;
        int cap = hzX.length;
        for (int i = 0; i < statics.size() && n < cap; i++) {
            Obstacle o = statics.get(i);
            if (Math.abs(o.x - x) < range + o.extent() && Math.abs(o.y - y) < range + o.extent()) {
                hzX[n] = o.x;
                hzY[n] = o.y;
                hzR[n] = o.box ? Math.max(o.hw, o.hh) : o.r;
                n++;
            }
        }
        for (int i = 0; i < dynamics.size() && n < cap; i++) {
            Obstacle o = dynamics.get(i);
            if (Math.abs(o.x - x) < range && Math.abs(o.y - y) < range) {
                hzX[n] = o.x;
                hzY[n] = o.y;
                hzR[n] = o.r;
                n++;
            }
        }
        for (int i = 0; i < Items.MAXO && n < cap; i++) {
            if (items.oLife[i] <= 0) continue;
            float ox = items.oX[i], oy = items.oY[i];
            if (Math.abs(ox - x) < range && Math.abs(oy - y) < range) {
                hzX[n] = ox;
                hzY[n] = oy;
                hzR[n] = items.oR[i] * 0.8f;
                n++;
            }
        }
        for (int i = 0; i < Items.MAXP && n < cap; i++) {
            if (items.pType[i] != Items.BOMB) continue;
            float ox = items.pX[i], oy = items.pY[i];
            if (Math.abs(ox - x) < range && Math.abs(oy - y) < range) {
                hzX[n] = ox;
                hzY[n] = oy;
                hzR[n] = 22f;
                n++;
            }
        }
        for (int i = 0; i < critters.length && n < cap; i++) {
            Critter c = critters[i];
            if (!c.dangerous()) continue;
            float cx = c.contactX() + c.vx * 0.25f, cy = c.contactY() + c.vy * 0.25f;
            if (Math.abs(cx - x) < range && Math.abs(cy - y) < range) {
                hzX[n] = cx;
                hzY[n] = cy;
                hzR[n] = c.r + (c.type == Critter.SWING || c.type == Critter.WRECKER || c.type == Critter.SCYTHE ? 20 : 4);
                n++;
            }
        }
        return n;
    }

    /** The car the camera follows. */
    public Car focus() {
        return player != null ? player : order[0];
    }
}
