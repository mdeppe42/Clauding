package de.rccars.flitzer.core;

import java.util.Random;

/**
 * Power-ups. Floating symbols on the road show which item they give; it is fired with a button: a homing missile
 * that follows the road to the car in front, a bomb dropped behind, a lightning strike that slows the
 * cars nearby, an oil slick, a shield against attacks, a magnet that pulls towards the car ahead,
 * a spring that makes the car jump and a jammer that scrambles the radio of the cars nearby.
 * Also the explosions, scorch marks and lightning bolts they leave.
 */
public final class Items {
    public static final int NONE = 0, TURBO = 1, MISSILE = 2, BOMB = 3, LIGHTNING = 4, OIL = 5;
    public static final int SHIELD = 6, MAGNET = 7, SPRING = 8, JAMMER = 9, GHOST = 10;
    public static final int KINDS = 11;
    public static final String[] NAMES = {"", "Turbo", "Rakete", "Bombe", "Blitz", "Ölfleck", "Schild", "Magnet",
            "Sprungfeder", "Störsender", "Geist"};
    /** Seconds the ghost lasts. */
    public static final float GHOST_TIME = 6f;

    /** Seconds a symbol needs to come back after it was taken. */
    static final float BOX_RESPAWN = 5f;
    /** Distance from the car's centre at which a symbol is collected (small, so they can be dodged). */
    public static final float PICK_R = 22f;
    /** How many of the same item a car can hold. */
    public static final int MAX_STACK = 3;
    static final float BLAST_R = 105f;
    static final float LIGHTNING_R = 460f;
    static final float JAMMER_R = 620f;
    static final float MAGNET_RANGE = 720f;
    /** False in time trials: no power-ups on the road. */
    final boolean enabled;
    /** The player's missiles and bombs that hit another car (for the challenges). */
    public int playerHits;

    private final Race race;
    private final Track track;
    private final Random rnd;

    // power-up symbols on the road: position, respawn timer and the item each one gives
    public final float[] boxX, boxY, boxT;
    public final int[] boxKind;

    // missiles and bombs
    public static final int MAXP = 16;
    public final int[] pType = new int[MAXP];
    public final float[] pX = new float[MAXP], pY = new float[MAXP], pZ = new float[MAXP];
    public final float[] pVx = new float[MAXP], pVy = new float[MAXP], pVz = new float[MAXP];
    public final float[] pA = new float[MAXP], pAge = new float[MAXP], pLife = new float[MAXP];
    final Car[] pOwner = new Car[MAXP];
    private final Car[] pTarget = new Car[MAXP];
    private final int[] pBr = new int[MAXP];
    private final float[] pS = new float[MAXP], pLat = new float[MAXP], pSpeed = new float[MAXP];
    private final boolean[] pFree = new boolean[MAXP];
    public final int[] pLevel = new int[MAXP];

    // oil slicks
    public static final int MAXO = 12;
    public final float[] oX = new float[MAXO], oY = new float[MAXO], oZ = new float[MAXO], oR = new float[MAXO];
    public final float[] oLife = new float[MAXO], oAge = new float[MAXO];
    public final int[] oLevel = new int[MAXO];
    final Car[] oOwner = new Car[MAXO];

    // scorch marks
    public static final int MAXS = 12;
    public final float[] sX = new float[MAXS], sY = new float[MAXS], sZ = new float[MAXS], sLife = new float[MAXS];
    private int sNext;

    // explosion flashes and lightning bolts (visual)
    public static final int MAXE = 8;
    public final float[] eX = new float[MAXE], eY = new float[MAXE], eZ = new float[MAXE], eT = new float[MAXE];
    private int eNext;
    public static final int MAXL = 6;
    public final float[] lX = new float[MAXL], lY = new float[MAXL], lZ = new float[MAXL], lT = new float[MAXL];
    public final int[] lSeed = new int[MAXL];
    private int lNext;
    /** Screen flash of a lightning strike (0..1). */
    public float flash;
    /** How often each item was used (statistics for tests). */
    public final int[] used = new int[KINDS];

    Items(Race race, long seed, boolean enabled) {
        this.race = race;
        this.track = race.track;
        this.enabled = enabled;
        rnd = new Random(seed ^ 0x5DEECE66DL);
        // single symbols, or two side by side that leave a free lane next to them
        int n = enabled ? track.pickupX.length : 0;
        Random lay = new Random(track.def.name.hashCode() * 31L + 7);
        float[] tx = new float[n * 2], ty = new float[n * 2];
        int m = 0;
        for (int i = 0; i < n; i++) {
            int idx = track.nearestGlobal(track.pickupX[i], track.pickupY[i]);
            float hw = track.hwAt(idx);
            float lat0 = M.clamp(track.lateral(idx, track.pickupX[i], track.pickupY[i]), -hw * 0.58f, hw * 0.58f);
            if (lay.nextFloat() < 0.5f) {
                // a pair on one half of the road
                float side = lat0 > 4 ? 1f : (lat0 < -4 ? -1f : (lay.nextBoolean() ? 1f : -1f));
                float outer = side * hw * 0.58f, inner = outer - side * 34f;
                int j = M.clamp(idx + (lay.nextBoolean() ? 1 : -1), 0, track.n - 1);
                tx[m] = track.offX(idx, outer);
                ty[m++] = track.offY(idx, outer);
                tx[m] = track.offX(j, inner);
                ty[m++] = track.offY(j, inner);
            } else {
                tx[m] = track.offX(idx, lat0);
                ty[m++] = track.offY(idx, lat0);
            }
        }
        boxX = java.util.Arrays.copyOf(tx, m);
        boxY = java.util.Arrays.copyOf(ty, m);
        boxT = new float[m];
        boxKind = new int[m];
        for (int i = 0; i < m; i++) boxKind[i] = randomKind(i > 0 ? boxKind[i - 1] : NONE);
    }

    // ------------------------------------------------------------------ update

    void update(float dt) {
        boxes(dt);
        for (int i = 0; i < MAXP; i++) {
            if (pType[i] == MISSILE) missile(i, dt);
            else if (pType[i] == BOMB) bomb(i, dt);
        }
        for (int i = 0; i < MAXO; i++) {
            if (oLife[i] <= 0) continue;
            oLife[i] -= dt;
            oAge[i] += dt;
        }
        for (int i = 0; i < MAXS; i++) if (sLife[i] > 0) sLife[i] -= dt;
        for (int i = 0; i < MAXE; i++) if (eT[i] > 0) eT[i] -= dt;
        for (int i = 0; i < MAXL; i++) if (lT[i] > 0) lT[i] -= dt;
        if (flash > 0) flash = Math.max(0, flash - dt * 3.5f);
        if (jamT > 0) jamT -= dt;
        magnets();

        Car[] cars = race.cars;
        for (int k = 0; k < cars.length; k++) {
            Car c = cars[k];
            if (c.itemPop > 0) c.itemPop = Math.max(0, c.itemPop - dt);
            if (c.itemFireWait > 0) c.itemFireWait -= dt;
            if (c.item != NONE) c.itemT += dt;
            if (c.shock > 0 && race.rndF() < dt * 30f) {
                float a = race.rndF() * M.TAU;
                race.particles.spawn(c.x + M.cos(a) * 16, c.y + M.sin(a) * 12, c.z + 6 + race.rndF() * 14,
                        M.cos(a) * 60, M.sin(a) * 60, 40, 0.25f, 2.2f, -4f, race.rndF() < 0.5f ? 0xFFB3E5FC : 0xFFFFFFFF,
                        Particles.GLOW);
            }
        }
    }

    /** Magnets pull their cars towards the next car ahead while it is in range. */
    private void magnets() {
        Car[] cars = race.cars;
        for (int k = 0; k < cars.length; k++) {
            Car c = cars[k];
            c.magnetPull = 0;
            if (c.magnet <= 0 || c.respawn > 0 || c.finished) {
                c.magnetTarget = null;
                continue;
            }
            Car t = null;
            for (int i = c.place - 2; i >= 0; i--) {
                Car o = race.order[i];
                if (o.respawn <= 0 && !o.finished) {
                    t = o;
                    break;
                }
            }
            if (t != null && M.len(t.x - c.x, t.y - c.y) < MAGNET_RANGE && t.level == c.level) {
                float fwd = (t.x - c.x) * M.cos(c.a) + (t.y - c.y) * M.sin(c.a);
                c.magnetPull = fwd > 0 ? 1f : 0.4f;
                c.magnetTarget = t;
            } else {
                c.magnetTarget = null;
            }
        }
    }

    /** Effect of oil slicks on car c (called from the physics step). Returns true if it is on oil. */
    boolean onOil(Car c) {
        if (c.shield > 0 || c.phantom > 0) return false;
        for (int i = 0; i < MAXO; i++) {
            if (oLife[i] <= 0 || oLevel[i] != c.level) continue;
            if (oOwner[i] == c && oAge[i] < 1.5f) continue;
            float r = oR[i] * Math.min(1f, 0.3f + oAge[i] * 2f);
            float dx = c.x - oX[i], dy = (c.y - oY[i]) * 1.15f;
            if (dx * dx + dy * dy < r * r) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ symbols on the road

    private void boxes(float dt) {
        Car[] cars = race.cars;
        for (int i = 0; i < boxX.length; i++) {
            if (boxT[i] > 0) {
                boxT[i] -= dt;
                // a new item when it comes back
                if (boxT[i] <= 0) boxKind[i] = randomKind(boxKind[i]);
                continue;
            }
            float bx = boxX[i], by = boxY[i];
            for (int k = 0; k < cars.length; k++) {
                Car c = cars[k];
                if (c.respawn > 0 || c.level != 0 || c.z > 34) continue;
                if (Math.abs(c.x - bx) > PICK_R + 4 || Math.abs(c.y - by) > PICK_R + 4) continue;
                if (M.len(c.x - bx, c.y - by) > PICK_R) continue;
                boxT[i] = BOX_RESPAWN;
                int kind = boxKind[i];
                race.event(Sfx.BOX, race.volumeFor(c, 0.9f));
                int col = color(kind);
                for (int p = 0; p < 14; p++) {
                    float a = race.rndF() * M.TAU;
                    float sp = 60 + race.rndF() * 130;
                    race.particles.spawn(bx, by, 18, M.cos(a) * sp + c.vx * 0.3f, M.sin(a) * sp + c.vy * 0.3f,
                            90 + race.rndF() * 120, 0.55f, 2.4f, 0, p % 3 == 0 ? 0xFFFFFFFF : col, Particles.GLOW);
                }
                collect(c, kind);
                break;
            }
        }
    }

    /** Car c takes an item: a new kind replaces the one it holds, the same kind stacks up to three. */
    void collect(Car c, int kind) {
        // the device of a remote car hands out its items itself
        if (c.remote) return;
        if (c.item == kind) {
            if (c.itemCount < MAX_STACK) c.itemCount++;
        } else {
            c.item = kind;
            c.itemCount = 1;
            c.itemT = 0;
        }
        c.itemPop = 0.35f;
        c.aiItemWait = 0.6f + race.rndF() * 1.8f;
        if (c == race.player) {
            race.event(Sfx.GOT, 0.8f);
            race.showBanner(c.itemCount > 1 ? NAMES[kind] + " x" + c.itemCount : NAMES[kind], 0.7f, color(kind));
        }
    }

    /** How much computer car c wants the item on the road: 1 take it, 0 do not care, -1 dodge it. */
    int wants(Car c, int kind) {
        if (c.item == NONE) return 1;
        if (c.item == kind) return c.itemCount < MAX_STACK ? 1 : 0;
        // keep a stack, swap a single item now and then
        if (c.itemCount >= 2) return -1;
        return ((c.number * 7 + kind * 3) % 5) < 2 ? 1 : -1;
    }

    /** Colour of the symbol of an item. */
    public static int color(int kind) {
        switch (kind) {
            case MISSILE: return 0xFFFF5252;
            case BOMB: return 0xFFFF9100;
            case LIGHTNING: return 0xFFFFEE58;
            case OIL: return 0xFF9575CD;
            case SHIELD: return 0xFF26C6DA;
            case MAGNET: return 0xFFEC407A;
            case TURBO: return 0xFFFFB300;
            case GHOST: return 0xFFE1F5FE;
            case SPRING: return 0xFF9CCC65;
            case JAMMER: return 0xFFAB47BC;
            default: return 0xFFFFD740;
        }
    }

    static final int[] CONFETTI = {0xFFE53935, 0xFFFFEB3B, 0xFF43A047, 0xFF1E88E5, 0xFFFFFFFF, 0xFFAB47BC};

    /** Item of a symbol on the road (everybody sees it, so not by place), different from the last one. */
    private int randomKind(int not) {
        int[] w = SYMBOL_WEIGHTS;
        int sum = 0;
        for (int i = 0; i < w.length; i++) if (i + 1 != not) sum += w[i];
        int r = rnd.nextInt(sum);
        for (int i = 0; i < w.length; i++) {
            if (i + 1 == not) continue;
            r -= w[i];
            if (r < 0) return i + 1;
        }
        return MISSILE;
    }

    // turbo, missile, bomb, lightning, oil, shield, magnet, spring, jammer, ghost
    private static final int[] SYMBOL_WEIGHTS = {14, 20, 14, 8, 12, 10, 9, 8, 7, 9};

    // ------------------------------------------------------------------ using items

    /** Car c fires its item (if it has one and the roulette has stopped). */
    boolean use(Car c) {
        if (c.item == NONE || c.itemFireWait > 0 || c.respawn > 0 || race.state != Race.RUNNING || c.finished) return false;
        int it = c.item;
        if (--c.itemCount <= 0) {
            c.item = NONE;
            c.itemCount = 0;
        }
        c.itemT = 0;
        c.itemFireWait = 0.3f;
        used[it]++;
        lastTarget = null;
        effect(c, it, null);
        if (race.link != null && !c.remote) race.link.itemUsed(race, c, it, lastTarget);
        return true;
    }

    /** The car a missile was sent after by the last {@link #use}. */
    private Car lastTarget;

    /**
     * Multiplayer: car c of another player used an item. Projectiles, oil and the pulses are made here
     * as well; what they do to the cars of this device happens here, their own effects on c over there.
     */
    void useRemote(Car c, int kind, Car target) {
        if (kind <= NONE || kind >= KINDS) return;
        used[kind]++;
        effect(c, kind, target);
    }

    private void effect(Car c, int it, Car target) {
        if (c.remote) {
            switch (it) {
                case TURBO:
                    race.event(Sfx.TURBO, race.volumeFor(c, 1f));
                    return;
                case GHOST:
                case SHIELD:
                    race.event(Sfx.SHIELD, race.volumeFor(c, 0.8f));
                    return;
                case MAGNET:
                    race.event(Sfx.MAGNET, race.volumeFor(c, 1f));
                    return;
                case SPRING:
                    race.event(Sfx.SPRING, race.volumeFor(c, 1f));
                    return;
                default:
                    break;
            }
        }
        switch (it) {
            case TURBO:
                // full strength, like the built-in turbo with the best charger; the meter keeps its charge
                c.turbo = Math.max(c.turbo, c.spec.turboTime());
                c.turboItem = true;
                race.event(Sfx.TURBO, race.volumeFor(c, 1f));
                if (c == race.player) race.showBanner("TURBO!", 0.9f, 0xFFFFEB3B);
                break;
            case GHOST:
                c.phantom = GHOST_TIME;
                race.event(Sfx.SHIELD, race.volumeFor(c, 0.8f));
                if (c == race.player) race.showBanner("Geist!", 0.9f, 0xFFE1F5FE);
                break;
            case MISSILE:
                launchMissile(c, target);
                break;
            case BOMB:
                dropBomb(c);
                break;
            case LIGHTNING:
                lightning(c);
                break;
            case OIL:
                dropOil(c);
                break;
            case SHIELD:
                c.shield = 7f;
                race.event(Sfx.SHIELD, race.volumeFor(c, 1f));
                if (c == race.player) race.showBanner("Schild!", 0.9f, 0xFF80DEEA);
                break;
            case MAGNET: {
                c.magnet = 4.5f;
                c.magnetTarget = null;
                race.event(Sfx.MAGNET, race.volumeFor(c, 1f));
                if (c == race.player) race.showBanner(c.place > 1 ? "Magnet!" : "Magnet ... niemand vor dir", 0.9f, 0xFFEF5350);
                break;
            }
            case SPRING:
                spring(c);
                break;
            case JAMMER:
                jammer(c);
                break;
            default:
                break;
        }
    }

    private void spring(Car c) {
        race.event(Sfx.SPRING, race.volumeFor(c, 1f));
        if (!c.air) {
            c.air = true;
            c.airTime = 0;
        }
        c.vz = Math.max(c.vz, 470f);
        float fx = M.cos(c.a), fy = M.sin(c.a);
        float vf = c.vx * fx + c.vy * fy;
        if (vf < 260f) {
            c.vx += fx * (260f - vf) * 0.6f;
            c.vy += fy * (260f - vf) * 0.6f;
        }
        for (int k = 0; k < 10; k++) {
            float a = race.rndF() * M.TAU;
            race.particles.spawn(c.x + M.cos(a) * 12, c.y + M.sin(a) * 9, c.z, M.cos(a) * 80, M.sin(a) * 80, 20, 0.5f,
                    4f, 12f, Theme.of(track.def.theme).dust, 0);
        }
        if (c == race.player) race.showBanner("Hopp!", 0.8f, 0xFFAED581);
    }

    private void jammer(Car c) {
        race.event(Sfx.JAMMER, race.volumeFor(c, 1f));
        int hits = 0;
        Car[] cars = race.cars;
        for (int k = 0; k < cars.length; k++) {
            Car o = cars[k];
            if (o == c || o.respawn > 0 || o.phantom > 0 || o.finished) continue;
            if (M.len(o.x - c.x, o.y - c.y) > JAMMER_R) continue;
            if (o.shield > 0) {
                deflect(o);
                continue;
            }
            if (!o.remote) o.jammed = Math.max(o.jammed, 2.8f);
            hits++;
        }
        jamT = 0.6f;
        jamX = c.x;
        jamY = c.y;
        if (c == race.player) race.showBanner(hits > 0 ? "Störsender!" : "Störsender ... keiner da", 0.9f, 0xFFCE93D8);
        else if (race.player != null && race.player.jammed > 2.5f) race.showBanner("Funkstörung!", 1.0f, 0xFFCE93D8);
    }

    /** Visual ring of the last jammer pulse. */
    public float jamT, jamX, jamY;

    /** A shield takes the hit: it is used up with a flash. */
    private void deflect(Car c) {
        if (!c.remote) c.shield = 0;
        race.event(Sfx.DEFLECT, race.volumeFor(c, 1f));
        for (int k = 0; k < 14; k++) {
            float a = race.rndF() * M.TAU;
            race.particles.spawn(c.x + M.cos(a) * 24, c.y + M.sin(a) * 18, c.z + 12, M.cos(a) * 140, M.sin(a) * 140, 60,
                    0.4f, 2.5f, -3f, k % 2 == 0 ? 0xFFB2EBF2 : 0xFFFFFFFF, Particles.GLOW);
        }
        if (c == race.player) race.showBanner("Abgewehrt!", 0.9f, 0xFF80DEEA);
    }

    private int freeSlot() {
        for (int i = 0; i < MAXP; i++) if (pType[i] == NONE) return i;
        // replace the oldest
        int best = 0;
        for (int i = 1; i < MAXP; i++) if (pAge[i] > pAge[best]) best = i;
        return best;
    }

    private void launchMissile(Car c, Car aim) {
        int i = freeSlot();
        pType[i] = MISSILE;
        pOwner[i] = c;
        pAge[i] = 0;
        pLife[i] = 7f;
        pFree[i] = false;
        pLevel[i] = c.level;
        Car target = c.remote ? aim : aimFor(c);
        lastTarget = target;
        pTarget[i] = target;
        if (target == null) pLife[i] = 2.6f;
        int s;
        Path p;
        if (c.br >= 0) {
            pBr[i] = c.br;
            p = track.branches[c.br].path;
            s = Math.min(p.n - 1, c.bj + 2);
        } else {
            pBr[i] = -1;
            p = track.main;
            s = track.wrap(c.idx + 2);
        }
        pS[i] = s;
        float pw = pBr[i] >= 0 ? p.hw : track.hwAt(s);
        pLat[i] = M.clamp(p.lateral(s, c.x, c.y), -pw * 0.75f, pw * 0.75f);
        pSpeed[i] = Math.max(480f, c.forwardSpeed() + 200f);
        pX[i] = c.x + M.cos(c.a) * 30;
        pY[i] = c.y + M.sin(c.a) * 30;
        pZ[i] = c.z + 12;
        pA[i] = c.a;
        race.event(Sfx.MISSILE, race.volumeFor(c, 1f));
        if (c == race.player) race.showBanner(target != null ? "Rakete!" : "Rakete ...", 0.8f, 0xFFFF7043);
    }

    /** The car a missile fired by c now would chase: the next one ahead that is still racing. */
    public Car aimFor(Car c) {
        for (int k = c.place - 2; k >= 0; k--) {
            Car o = race.order[k];
            if (!o.finished && o.respawn <= 0) return o;
        }
        return null;
    }

    /** The car projectile i (a missile) is after, or null. */
    public Car missileTarget(int i) {
        return pType[i] == MISSILE ? pTarget[i] : null;
    }

    /** Whether missile i has locked on and turns straight towards its target. */
    public boolean missileLocked(int i) {
        return pType[i] == MISSILE && pFree[i];
    }

    private void missile(int i, float dt) {
        pAge[i] += dt;
        pLife[i] -= dt;
        pSpeed[i] = Math.min(900f, pSpeed[i] + 900f * dt);
        float sp = pSpeed[i];
        float ox = pX[i], oy = pY[i];
        Car tg = pTarget[i];
        if (tg != null && (tg.respawn > 0 || tg.finished)) tg = pTarget[i] = null;
        if (!pFree[i] && tg != null) {
            float d = M.len(tg.x - pX[i], tg.y - pY[i]);
            if (d < 230f && Math.abs(tg.z - pZ[i] + 12) < 40f && pAge[i] > 0.15f && clearLine(pX[i], pY[i], tg.x, tg.y)) {
                pFree[i] = true;
                pLife[i] = Math.min(pLife[i], 1.3f);
            }
        }
        if (pFree[i]) {
            // final approach: turn towards the target
            if (tg != null) {
                float want = (float) Math.atan2(tg.y + tg.vy * 0.05f - pY[i], tg.x + tg.vx * 0.05f - pX[i]);
                float diff = M.wrapAngle(want - pA[i]);
                pA[i] += M.clamp(diff, -14f * dt, 14f * dt);
                pZ[i] = M.approach(pZ[i], tg.z + 12, 120 * dt);
            }
            pX[i] += M.cos(pA[i]) * sp * dt;
            pY[i] += M.sin(pA[i]) * sp * dt;
            if (pZ[i] < 40 && track.wallDist(pX[i], pY[i]) > track.margin + 4f) {
                explode(pX[i], pY[i], pZ[i], null, 0.8f, pAge[i] < 1f ? pOwner[i] : null, pOwner[i]);
                pType[i] = NONE;
                return;
            }
        } else {
            // follow the road
            float adv = sp * dt / track.spacing;
            Path p;
            if (pBr[i] >= 0) {
                Track.Branch b = track.branches[pBr[i]];
                pS[i] += adv;
                if (pS[i] >= b.path.n - 1) {
                    pS[i] = b.to + (pS[i] - (b.path.n - 1));
                    pBr[i] = -1;
                }
            } else {
                pS[i] += adv;
            }
            if (pBr[i] < 0) {
                p = track.main;
                if (pS[i] >= p.n) pS[i] -= p.n;
            } else {
                p = track.branches[pBr[i]].path;
            }
            int i0 = (int) pS[i];
            float f = pS[i] - i0;
            int i1 = pBr[i] >= 0 ? Math.min(i0 + 1, p.n - 1) : track.wrap(i0 + 1);
            float cx = M.lerp(p.px[i0], p.px[i1], f), cy = M.lerp(p.py[i0], p.py[i1], f);
            float tx = M.lerp(p.tx[i0], p.tx[i1], f), ty = M.lerp(p.ty[i0], p.ty[i1], f);
            float tl = Math.max(1e-4f, M.len(tx, ty));
            tx /= tl;
            ty /= tl;
            float wantLat = 0;
            if (tg != null && M.len(tg.x - cx, tg.y - cy) < 600f) wantLat = (tg.x - cx) * -ty + (tg.y - cy) * tx;
            float pw = pBr[i] >= 0 ? p.hw : track.hwAt(i0);
            wantLat = M.clamp(wantLat, -pw * 0.75f, pw * 0.75f);
            pLat[i] = M.approach(pLat[i], wantLat, 140f * dt);
            pX[i] = cx - ty * pLat[i];
            pY[i] = cy + tx * pLat[i];
            float deck = pBr[i] < 0 ? M.lerp(track.zFly[i0], track.zFly[i1], f) : 0f;
            pLevel[i] = deck > 0.5f ? 1 : 0;
            float zWant = Math.max(deck, track.rampHeight(pX[i], pY[i])) + 12f;
            pZ[i] = M.approach(pZ[i], zWant, 260f * dt);
            float mx = pX[i] - ox, my = pY[i] - oy;
            if (mx * mx + my * my > 1e-3f) pA[i] = (float) Math.atan2(my, mx);
        }
        // smoke and flame
        float bx = pX[i] - M.cos(pA[i]) * 12, by = pY[i] - M.sin(pA[i]) * 12;
        if (race.rndF() < dt * 70f) {
            race.particles.spawn(bx, by, pZ[i], (race.rndF() - 0.5f) * 30, (race.rndF() - 0.5f) * 30, 14, 0.9f, 3.5f, 14f,
                    race.rndF() < 0.5f ? 0x99B0BEC5 : 0x88ECEFF1, 0);
        }
        if (race.rndF() < dt * 60f) {
            race.particles.spawn(bx, by, pZ[i], -M.cos(pA[i]) * 90, -M.sin(pA[i]) * 90, 0, 0.12f, 3.5f, -10f,
                    race.rndF() < 0.5f ? 0xFFFFD54F : 0xFFFF6D00, Particles.GLOW);
        }
        // hits
        Car[] cars = race.cars;
        for (int k = 0; k < cars.length; k++) {
            Car c = cars[k];
            if (c.respawn > 0 || c.ghost > 0 || c.phantom > 0) continue;
            if (c == pOwner[i] && pAge[i] < 0.6f) continue;
            if (Math.abs(c.z + 10 - pZ[i]) > 30) continue;
            if (M.len(c.x - pX[i], c.y - pY[i]) < c.radius() + 14f) {
                explode(pX[i], pY[i], pZ[i], c, 0.7f, null, pOwner[i]);
                pType[i] = NONE;
                return;
            }
        }
        if (pLife[i] <= 0) {
            explode(pX[i], pY[i], pZ[i], null, 0.45f, pAge[i] < 1f ? pOwner[i] : null, pOwner[i]);
            pType[i] = NONE;
        }
    }

    private void dropBomb(Car c) {
        int i = freeSlot();
        pType[i] = BOMB;
        pOwner[i] = c;
        pAge[i] = 0;
        pLife[i] = 4.0f;
        pLevel[i] = c.level;
        float fx = M.cos(c.a), fy = M.sin(c.a);
        float back = c.spec.length * 0.5f + 16f;
        pX[i] = c.x - fx * back;
        pY[i] = c.y - fy * back;
        pZ[i] = c.z + 14;
        pVx[i] = c.vx * 0.25f - fx * 40f;
        pVy[i] = c.vy * 0.25f - fy * 40f;
        pVz[i] = 120f;
        pA[i] = race.rndF() * M.TAU;
        race.event(Sfx.DROP, race.volumeFor(c, 0.9f));
        if (c == race.player) race.showBanner("Bombe gelegt!", 0.8f, 0xFFFFAB40);
    }

    private void bomb(int i, float dt) {
        pAge[i] += dt;
        pLife[i] -= dt;
        // fuse beeps faster towards the end
        float period = pLife[i] > 2f ? 0.5f : (pLife[i] > 1f ? 0.25f : 0.12f);
        if ((int) ((pAge[i] - dt) / period) != (int) (pAge[i] / period)) {
            float d = M.len(pX[i] - race.camX, pY[i] - race.camY);
            float v = M.clamp(1f - d / 900f, 0f, 1f) * 0.45f;
            if (v > 0.03f) race.event(Sfx.BEEP, v);
        }
        float ground = groundAt(pX[i], pY[i], pLevel[i]);
        pVz[i] -= Car.GRAVITY * dt;
        pZ[i] += pVz[i] * dt;
        if (pZ[i] <= ground) {
            pZ[i] = ground;
            pVz[i] = pVz[i] < -120f ? -pVz[i] * 0.3f : 0f;
            float f = M.exp(-3.5f * dt);
            pVx[i] *= f;
            pVy[i] *= f;
        }
        pX[i] += pVx[i] * dt;
        pY[i] += pVy[i] * dt;
        pA[i] += M.len(pVx[i], pVy[i]) * dt / 9f;
        if (pLevel[i] == 0) {
            float pen = track.wallDist(pX[i], pY[i]) + 9f - track.margin;
            if (pen > 0) {
                track.wallNormal(pX[i], pY[i], N);
                pX[i] -= N[0] * pen;
                pY[i] -= N[1] * pen;
                float vn = pVx[i] * N[0] + pVy[i] * N[1];
                if (vn > 0) {
                    pVx[i] -= 1.5f * vn * N[0];
                    pVy[i] -= 1.5f * vn * N[1];
                }
            }
        }
        Car[] cars = race.cars;
        for (int k = 0; k < cars.length; k++) {
            Car c = cars[k];
            if (c.respawn > 0 || c.ghost > 0 || c.phantom > 0) continue;
            if (c == pOwner[i] && pAge[i] < 1.5f) continue;
            if (Math.abs(c.z - pZ[i]) > 28) continue;
            if (M.len(c.x - pX[i], c.y - pY[i]) < c.radius() + 12f) {
                pLife[i] = 0;
                break;
            }
        }
        if (pLife[i] <= 0) {
            explode(pX[i], pY[i], pZ[i] + 6, null, 1f, null, pOwner[i]);
            pType[i] = NONE;
        }
    }

    private final float[] N = new float[3];

    /** True if the straight line between two points stays inside the roads. */
    private boolean clearLine(float x0, float y0, float x1, float y1) {
        float d = M.len(x1 - x0, y1 - y0);
        int n = Math.max(1, (int) (d / 12f));
        for (int k = 1; k < n; k++) {
            float f = k / (float) n;
            if (track.wallDist(M.lerp(x0, x1, f), M.lerp(y0, y1, f)) > track.margin - 4f) return false;
        }
        return true;
    }

    private float groundAt(float x, float y, int level) {
        if (level == 1) {
            int idx = track.nearestGlobal(x, y);
            return track.bridgeHeight(idx, x, y);
        }
        return track.rampHeight(x, y);
    }

    private void dropOil(Car c) {
        int best = 0;
        for (int i = 0; i < MAXO; i++) {
            if (oLife[i] <= 0) {
                best = i;
                break;
            }
            if (oLife[i] < oLife[best]) best = i;
        }
        float fx = M.cos(c.a), fy = M.sin(c.a);
        float back = c.spec.length * 0.5f + 22f;
        oX[best] = c.x - fx * back;
        oY[best] = c.y - fy * back;
        oLevel[best] = c.level;
        oZ[best] = c.level == 1 ? groundAt(oX[best], oY[best], 1) : 0f;
        oR[best] = 38f;
        oLife[best] = 24f;
        oAge[best] = 0;
        oOwner[best] = c;
        race.event(Sfx.OIL, race.volumeFor(c, 0.9f));
        if (c == race.player) race.showBanner("Ölfleck!", 0.8f, 0xFFB0BEC5);
    }

    private void lightning(Car c) {
        race.event(Sfx.ZAP, 1f);
        flash = 1f;
        int hits = 0;
        Car[] cars = race.cars;
        for (int k = 0; k < cars.length; k++) {
            Car o = cars[k];
            if (o == c || o.respawn > 0 || o.ghost > 0 || o.phantom > 0 || o.finished) continue;
            float d = M.len(o.x - c.x, o.y - c.y);
            if (d > LIGHTNING_R) continue;
            if (o.shield > 0) {
                deflect(o);
                bolt(o.x, o.y, o.z + 30);
                continue;
            }
            float f = 1f - d / LIGHTNING_R;
            if (o.remote) {
                bolt(o.x, o.y, o.z + 14);
                hits++;
                continue;
            }
            o.shock = Math.max(o.shock, 2.2f + 1.3f * f);
            o.vx *= 0.55f;
            o.vy *= 0.55f;
            o.stun = Math.max(o.stun, 0.35f);
            o.turbo = 0;
            if (!o.air) {
                o.air = true;
                o.vz = 120f;
            }
            bolt(o.x, o.y, o.z + 14);
            hits++;
        }
        if (hits == 0) bolt(c.x + M.cos(c.a) * 220, c.y + M.sin(c.a) * 220, 0);
        if (c == race.player) race.showBanner(hits > 0 ? "Blitz!" : "Blitz ... daneben", 0.9f, 0xFF80D8FF);
        else if (race.player != null && race.player.shock > 2f) race.showBanner("Geblitzt!", 0.9f, 0xFF80D8FF);
    }

    /** A lightning bolt striking (x, y, z) with a flash of the screen, without hitting anyone. */
    void boltFx(float x, float y, float z) {
        race.event(Sfx.ZAP, 0.7f);
        flash = Math.max(flash, 0.6f);
        bolt(x, y, z);
    }

    private void bolt(float x, float y, float z) {
        int i = lNext;
        lNext = (lNext + 1) % MAXL;
        lX[i] = x;
        lY[i] = y;
        lZ[i] = z;
        lT[i] = 0.5f;
        lSeed[i] = rnd.nextInt(1 << 20);
        for (int k = 0; k < 14; k++) {
            float a = race.rndF() * M.TAU;
            float sp = 80 + race.rndF() * 160;
            race.particles.spawn(x, y, z, M.cos(a) * sp, M.sin(a) * sp, 80 + race.rndF() * 120, 0.35f, 2.4f, -5f,
                    k % 2 == 0 ? 0xFFE1F5FE : 0xFF80D8FF, Particles.GLOW | Particles.GRAVITY);
        }
    }

    // ------------------------------------------------------------------ explosions

    /** An explosion at (x, y, z); `direct` is a car hit head-on by a missile. */
    void explode(float x, float y, float z, Car direct, float power) {
        explode(x, y, z, direct, power, null);
    }

    /** Explosion that spares `spare` (the shooter right after firing). */
    void explode(float x, float y, float z, Car direct, float power, Car spare) {
        explode(x, y, z, direct, power, spare, null);
    }

    void explode(float x, float y, float z, Car direct, float power, Car spare, Car owner) {
        blastFx(x, y, z, power);
        Car[] cars = race.cars;
        float radius = BLAST_R * (0.6f + 0.4f * power);
        for (int k = 0; k < cars.length; k++) {
            Car c = cars[k];
            if (c.respawn > 0 || c.ghost > 0 || c.phantom > 0 || c == spare) continue;
            if (Math.abs(c.z - z) > 60) continue;
            float dx = c.x - x, dy = c.y - y, d = M.len(dx, dy);
            if (c != direct && d > radius) continue;
            if (c.shield > 0) {
                deflect(c);
                continue;
            }
            float f = c == direct ? 1f : 1f - d / radius;
            if (owner != null && owner == race.player && c != owner) playerHits++;
            if (c.remote) continue;
            blast(c, d > 1e-3f ? dx / d : M.cos(c.a), d > 1e-3f ? dy / d : M.sin(c.a), f);
        }
        // light objects fly away too
        for (int k = 0; k < race.dynamics.size(); k++) {
            Obstacle o = race.dynamics.get(k);
            float dx = o.x - x, dy = o.y - y, d = M.len(dx, dy);
            if (d > radius * 1.3f || d < 1e-3f) continue;
            float f = (1f - d / (radius * 1.3f)) * 420f / Math.max(0.5f, o.mass);
            o.vx += dx / d * f;
            o.vy += dy / d * f;
        }
    }

    /** What an explosion looks and sounds like (fireball, smoke, debris, scorch mark, shake), without its push. */
    void blastFx(float x, float y, float z, float power) {
        int e = eNext;
        eNext = (eNext + 1) % MAXE;
        eX[e] = x;
        eY[e] = y;
        eZ[e] = z;
        eT[e] = 0.45f;
        int s = sNext;
        sNext = (sNext + 1) % MAXS;
        sX[s] = x;
        sY[s] = y;
        sZ[s] = z < 30 ? 0 : z - 12;
        sLife[s] = 14f;
        float d0 = M.len(x - race.camX, y - race.camY);
        race.event(Sfx.EXPLODE, M.clamp(1f - d0 / 1400f, 0.15f, 1f) * (0.6f + 0.4f * power));
        if (race.player != null) {
            float dp = M.len(x - race.player.x, y - race.player.y);
            race.shake = Math.max(race.shake, 18f * power * M.clamp(1f - dp / 700f, 0f, 1f));
        }
        Particles pt = race.particles;
        // fireball
        for (int k = 0; k < 22; k++) {
            float a = race.rndF() * M.TAU, sp = (60 + race.rndF() * 200) * power;
            pt.spawn(x, y, z + 4, M.cos(a) * sp, M.sin(a) * sp, 40 + race.rndF() * 160, 0.25f + race.rndF() * 0.3f,
                    6f + race.rndF() * 5f, 26f, k % 3 == 0 ? 0xFFFFF59D : (k % 3 == 1 ? 0xFFFFA726 : 0xFFFF5722),
                    Particles.GLOW);
        }
        // smoke
        for (int k = 0; k < 16; k++) {
            float a = race.rndF() * M.TAU, sp = (30 + race.rndF() * 90) * power;
            int col = k % 2 == 0 ? 0xAA424242 : 0x99616161;
            pt.spawn(x + M.cos(a) * 10, y + M.sin(a) * 10, z + 8, M.cos(a) * sp, M.sin(a) * sp, 40 + race.rndF() * 60,
                    1.1f + race.rndF() * 0.9f, 7f, 22f, col, 0);
        }
        // debris
        for (int k = 0; k < 14; k++) {
            float a = race.rndF() * M.TAU, sp = (100 + race.rndF() * 220) * power;
            pt.spawn(x, y, z + 6, M.cos(a) * sp, M.sin(a) * sp, 200 + race.rndF() * 260, 0.9f, 2f, 0f,
                    k % 2 == 0 ? 0xFF3E2723 : 0xFF212121, Particles.GRAVITY);
        }
    }

    private void blast(Car c, float nx, float ny, float f) {
        c.air = true;
        c.vz = Math.max(c.vz, 200f + 220f * f);
        float push = 170f * f;
        c.vx = c.vx * (0.35f - 0.15f * f) + nx * push;
        c.vy = c.vy * (0.35f - 0.15f * f) + ny * push;
        c.spin += (race.rndF() < 0.5f ? -1f : 1f) * (5f + 7f * f);
        c.stun = Math.max(c.stun, 0.6f + 0.7f * f);
        c.turbo = 0;
        c.hits++;
        c.hitCooldown = 0.4f;
        if (c == race.player) {
            race.showBanner("Bumm!", 1.0f, 0xFFFF7043);
            race.vibrate = Math.max(race.vibrate, 60);
        }
    }

    // ------------------------------------------------------------------ computer drivers

    /** Decides whether computer car c uses its item now. */
    void ai(Car c, float dt, int difficulty) {
        if (c.item == NONE || c.itemFireWait > 0 || c.respawn > 0 || c.air) return;
        c.aiItemWait -= dt;
        if (c.aiItemWait > 0) return;
        float patience = difficulty == 0 ? 1.8f : (difficulty == 1 ? 1.2f : 1f);
        boolean go;
        switch (c.item) {
            case TURBO: {
                int from = c.br >= 0 ? c.idx : c.idx;
                go = track.maxCurvAhead(from, 22) < 1f / 260f || c.itemT > 7f * patience;
                break;
            }
            case MISSILE:
                go = c.place > 1 && gapAhead(c) < 1600f || c.itemT > 9f * patience;
                break;
            case BOMB:
            case OIL:
                go = gapBehind(c) < 320f || c.itemT > 10f * patience;
                break;
            case LIGHTNING:
                go = nearCount(c, LIGHTNING_R * 0.75f) >= (c.itemT > 6f ? 1 : 2) || c.itemT > 12f * patience;
                break;
            case SHIELD:
                go = threatened(c) || c.itemT > 14f * patience;
                break;
            case MAGNET: {
                float gap = gapAhead(c);
                go = c.place > 1 && gap > 120f && gap < MAGNET_RANGE * 0.8f || c.itemT > 12f * patience && c.place > 1;
                break;
            }
            case SPRING:
                go = hazardAhead(c) || c.itemT > 10f * patience && track.maxCurvAhead(c.idx, 20) < 1f / 300f;
                break;
            case JAMMER:
                go = nearCount(c, JAMMER_R * 0.7f) >= 1 && (c.place > 1 || c.itemT > 4f) || c.itemT > 12f * patience;
                break;
            case GHOST:
                go = threatened(c) || slowGroundAhead(c) || c.itemT > 9f * patience;
                break;
            default:
                go = true;
                break;
        }
        if (go) {
            use(c);
            c.aiItemWait = 0.5f + race.rndF() * 1.2f;
        } else c.aiItemWait = 0.25f;
    }

    /** Mud, sand, gravel or water a little ahead of car c. */
    private boolean slowGroundAhead(Car c) {
        for (int k = 4; k < 22; k += 3) {
            int i = track.wrap(c.idx + k);
            int s = track.surfaceAt(track.px[i], track.py[i]);
            if (s == Track.GRAVEL || s == Track.SAND || s == Track.MUD || s == Track.WATER) return true;
        }
        return false;
    }

    /** A missile is after car c or a bomb lies right ahead. */
    private boolean threatened(Car c) {
        for (int i = 0; i < MAXP; i++) {
            if (pType[i] == MISSILE && pTarget[i] == c && M.len(pX[i] - c.x, pY[i] - c.y) < 700f) return true;
        }
        return hazardAhead(c);
    }

    /** Oil or a bomb close ahead of car c. */
    private boolean hazardAhead(Car c) {
        float fx = M.cos(c.a), fy = M.sin(c.a);
        for (int i = 0; i < MAXO; i++) {
            if (oLife[i] <= 0 || oOwner[i] == c) continue;
            float dx = oX[i] - c.x, dy = oY[i] - c.y;
            float fwd = dx * fx + dy * fy;
            if (fwd > 20 && fwd < 170 && Math.abs(-dx * fy + dy * fx) < oR[i] + 16) return true;
        }
        for (int i = 0; i < MAXP; i++) {
            if (pType[i] != BOMB || pOwner[i] == c) continue;
            float dx = pX[i] - c.x, dy = pY[i] - c.y;
            float fwd = dx * fx + dy * fy;
            if (fwd > 20 && fwd < 160 && Math.abs(-dx * fy + dy * fx) < 34) return true;
        }
        return false;
    }

    private float gapAhead(Car c) {
        if (c.place <= 1) return Float.MAX_VALUE;
        return race.order[c.place - 2].progress - c.progress;
    }

    private float gapBehind(Car c) {
        if (c.place >= race.order.length) return Float.MAX_VALUE;
        Car o = race.order[c.place];
        if (o.finished) return Float.MAX_VALUE;
        return c.progress - o.progress;
    }

    private int nearCount(Car c, float r) {
        int n = 0;
        for (int k = 0; k < race.cars.length; k++) {
            Car o = race.cars[k];
            if (o != c && o.respawn <= 0 && M.len(o.x - c.x, o.y - c.y) < r) n++;
        }
        return n;
    }
}
