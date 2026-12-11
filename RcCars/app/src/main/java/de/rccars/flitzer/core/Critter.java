package de.rccars.flitzer.core;

import java.util.Random;

/**
 * Moving hazards and animals: frogs hopping over the road, chickens, moles, a chained dog,
 * swinging tires and wrecking balls, rollers, a windmill, ghosts, zombie hands, opening graves,
 * cats and some harmless scenery life (birds, bats, ducks).
 */
public final class Critter {
    public static final int FROG = 0;
    public static final int CHICKEN = 1;
    public static final int MOLE = 2;
    public static final int DOG = 3;
    public static final int SWING = 4;
    public static final int WRECKER = 5;
    public static final int ROLLER = 6;
    public static final int WINDMILL = 7;
    public static final int GHOST = 8;
    public static final int HAND = 9;
    public static final int PIT = 10;
    public static final int SCYTHE = 11;
    public static final int CAT = 12;
    public static final int BIRD = 13;
    public static final int BAT = 14;
    public static final int DUCK = 15;
    public static final int GOLFBALL = 16;

    public final int type;
    public float x, y, z, a;
    public float vx, vy, vz;
    /** Anchor / home position and the direction of the track there. */
    public final float hx, hy, trackAng;
    /** Unit vector across the road at the anchor. */
    public final float ax, ay;
    public final float pa, pb;
    public float t, timer;
    public int state;
    public float phase;
    public float r;
    public float alpha = 1f;
    /** Pendulum / rotor angle, popup height 0..1, etc. */
    public float val;
    private final Random rnd;

    public Critter(int type, float x, float y, float trackAng, float pa, float pb, long seed) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.hx = x;
        this.hy = y;
        this.trackAng = trackAng;
        ax = -M.sin(trackAng);
        ay = M.cos(trackAng);
        this.pa = pa;
        this.pb = pb;
        rnd = new Random(seed);
        phase = rnd.nextFloat() * M.TAU;
        timer = 0.5f + rnd.nextFloat() * 3f;
        a = trackAng + (rnd.nextBoolean() ? 1 : -1) * M.PI / 2;
        switch (type) {
            case FROG: r = 10; break;
            case CHICKEN: r = 11; break;
            case MOLE: r = 14; break;
            case DOG: r = 16; break;
            case SWING: r = 19; break;
            case WRECKER: r = 28; break;
            case ROLLER: r = 36; break;
            case GOLFBALL: r = 13; break;
            case WINDMILL: r = 16; break;
            case GHOST: r = 24; break;
            case HAND: r = 13; break;
            case PIT: r = pa > 0 ? pa : 34; break;
            case SCYTHE: r = 18; break;
            case CAT: r = 26; break;
            default: r = 8; break;
        }
    }

    /** Solid or harmful right now (the AI steers around these). */
    public boolean dangerous() {
        switch (type) {
            case FROG:
            case CHICKEN:
                return z < 14;
            case CAT:
                return state != 2;
            case MOLE:
            case HAND:
                return val > 0.3f;
            case DOG:
                return state == 1;
            case PIT:
                return state >= 1;
            case GHOST:
                return alpha > 0.5f;
            case SWING:
            case WRECKER:
            case SCYTHE:
            case ROLLER:
            case GOLFBALL:
                return true;
            case WINDMILL:
                return val > 0;
            default:
                return false;
        }
    }

    public void update(float dt, Race race) {
        t += dt;
        switch (type) {
            case FROG:
                updateFrog(dt, race);
                break;
            case CHICKEN:
                updateWalker(dt, race);
                break;
            case CAT:
                updateCat(dt, race);
                break;
            case MOLE:
            case HAND:
                updatePopup(dt);
                break;
            case DOG:
                updateDog(dt, race);
                break;
            case SWING:
            case WRECKER:
            case SCYTHE: {
                // pendulum across the road: pa = amplitude (world units), pb = period
                float w = M.TAU / (pb > 0 ? pb : 2.6f);
                val = M.sin(t * w + phase);
                float off = pa * val;
                x = hx + ax * off;
                y = hy + ay * off;
                // the bob hangs lowest in the middle and rises on its arc towards the ends of the swing
                float low = type == WRECKER ? 6 : 8;
                float rope = CritterPainter.BEAM_Z - 4 - low - (type == SCYTHE ? 28 : r);
                z = low + rope - M.sqrt(Math.max(0f, rope * rope - off * off));
                vx = ax * pa * w * M.cos(t * w + phase);
                vy = ay * pa * w * M.cos(t * w + phase);
                break;
            }
            case ROLLER:
            case GOLFBALL: {
                // back and forth across the road: pa = half travel, pb = speed
                float travel = pa * 2, speed = pb > 0 ? pb : 120;
                float cycle = travel / speed * 2 + 2.4f;
                float u = (t + phase) % cycle;
                float half = cycle / 2, move = travel / speed;
                float s;
                int dir;
                if (u < move) {
                    s = u / move;
                    dir = 1;
                } else if (u < half) {
                    s = 1;
                    dir = 0;
                } else if (u < half + move) {
                    s = 1 - (u - half) / move;
                    dir = -1;
                } else {
                    s = 0;
                    dir = 0;
                }
                float off = -pa + travel * s;
                x = hx + ax * off;
                y = hy + ay * off;
                vx = ax * speed * dir;
                vy = ay * speed * dir;
                val += dir * speed * dt / r;
                break;
            }
            case WINDMILL: {
                // rotor in front of the opening; val > 0 while a blade sweeps through the lane
                phase += dt * (pa > 0 ? pa : 1.6f);
                float best = 0;
                for (int k = 0; k < 4; k++) {
                    float ang = M.wrapAngle(phase + k * M.PI / 2);
                    float dd = Math.abs(ang);
                    if (dd < 0.3f) best = Math.max(best, 1f - dd / 0.3f);
                }
                val = best;
                break;
            }
            case GHOST:
                updateGhost(dt);
                break;
            case PIT:
                updatePit(dt, race);
                break;
            case BIRD:
                updateBird(dt, race);
                break;
            case BAT: {
                float rad = pa > 0 ? pa : 160;
                x = hx + M.cos(t * 1.3f + phase) * rad + M.sin(t * 3.1f) * 30;
                y = hy + M.sin(t * 1.7f + phase) * rad * 0.6f;
                z = 110 + 30 * M.sin(t * 2.3f + phase);
                a = (float) Math.atan2(M.cos(t * 1.7f + phase), -M.sin(t * 1.3f + phase));
                break;
            }
            case DUCK: {
                float rad = pa > 0 ? pa : 120;
                float w = 0.25f;
                x = hx + M.cos(t * w + phase) * rad;
                y = hy + M.sin(t * w + phase) * rad * 0.7f;
                a = (float) Math.atan2(M.cos(t * w + phase) * 0.7f, -M.sin(t * w + phase));
                break;
            }
            default:
                break;
        }
    }

    // ------------------------------------------------------------------ behaviours

    private void updateFrog(float dt, Race race) {
        // state 0: sitting, 1: hopping towards (tx, ty) stored in vx/vy as target
        if (state == 2) {
            // knocked away: ballistic flight
            x += vx * dt;
            y += vy * dt;
            vz -= 900 * dt;
            z += vz * dt;
            if (z <= 0) {
                z = 0;
                state = 0;
                timer = 1.5f + rnd.nextFloat() * 2f;
            }
            return;
        }
        if (state == 0) {
            timer -= dt;
            if (timer <= 0) {
                // hop across the road to the opposite side of the anchor line
                float side = (x - hx) * ax + (y - hy) * ay;
                float target = side > 0 ? -pa : pa;
                tgtX = hx + ax * target + (rnd.nextFloat() - 0.5f) * 40;
                tgtY = hy + ay * target + (rnd.nextFloat() - 0.5f) * 40;
                state = 1;
                hopT = 0;
                hopX = x;
                hopY = y;
                a = (float) Math.atan2(tgtY - y, tgtX - x);
            }
            return;
        }
        // hopping: 0.42 s per hop of up to 80 units
        float dx = tgtX - hopX, dy = tgtY - hopY;
        float d = M.len(dx, dy);
        float hop = Math.min(80f, d);
        hopT += dt / 0.42f;
        float f = Math.min(1f, hopT);
        x = hopX + dx / Math.max(d, 1e-3f) * hop * f;
        y = hopY + dy / Math.max(d, 1e-3f) * hop * f;
        z = 4f * 24f * f * (1 - f);
        if (hopT >= 1f) {
            hopX = x;
            hopY = y;
            hopT = 0;
            z = 0;
            if (d - hop < 4f) {
                state = 0;
                timer = 2f + rnd.nextFloat() * 3.5f;
                a = (float) Math.atan2(hy - y, hx - x);
            } else {
                hopT = -0.12f / 0.42f; // short pause between hops
            }
        }
        if (hopT < 0) {
            z = 0;
            x = hopX;
            y = hopY;
        }
    }

    private float tgtX, tgtY, hopT, hopX, hopY;

    private void updateWalker(float dt, Race race) {
        boolean cat = type == CAT;
        Car near = nearestCar(race, cat ? 120 : 150);
        if (state == 3) {
            // knocked / startled jump
            x += vx * dt;
            y += vy * dt;
            vz -= 900 * dt;
            z += vz * dt;
            if (z <= 0) {
                z = 0;
                state = 0;
                timer = 1f + rnd.nextFloat() * 2;
            }
            return;
        }
        if (near != null && state != 2 && !cat) {
            // flee from the car
            state = 2;
            timer = 1.2f;
            float dx = x - near.x, dy = y - near.y;
            float d = Math.max(1, M.len(dx, dy));
            float side = (dx * -near.vy + dy * near.vx) >= 0 ? 1 : -1;
            float fx = dx / d * 0.5f + (-near.vy) / Math.max(1, near.speed()) * side;
            float fy = dy / d * 0.5f + near.vx / Math.max(1, near.speed()) * side;
            float l = Math.max(0.01f, M.len(fx, fy));
            vx = fx / l * 230;
            vy = fy / l * 230;
            a = (float) Math.atan2(vy, vx);
        } else if (near != null && cat && state != 2 && state != 3) {
            // the cat jumps aside with a hiss
            float dx = x - near.x, dy = y - near.y;
            float d = Math.max(1, M.len(dx, dy));
            vx = dx / d * 260;
            vy = dy / d * 260;
            vz = 260;
            state = 3;
            a = (float) Math.atan2(vy, vx);
            race.critterEvent(this, Sfx.HISS);
            return;
        }
        timer -= dt;
        if (state == 2) {
            x += vx * dt;
            y += vy * dt;
            z = Math.abs(M.sin(t * 22)) * 7;
            if (timer <= 0) {
                state = 0;
                z = 0;
                timer = 1 + rnd.nextFloat() * 2;
            }
        } else if (state == 1) {
            float dx = tgtX - x, dy = tgtY - y;
            float d = M.len(dx, dy);
            float sp = cat ? 115 : 55;
            if (d < 6 || timer <= 0) {
                state = 0;
                timer = cat ? 2.5f + rnd.nextFloat() * 4 : 0.8f + rnd.nextFloat() * 2.2f;
            } else {
                x += dx / d * sp * dt;
                y += dy / d * sp * dt;
                a = (float) Math.atan2(dy, dx);
            }
        } else {
            if (timer <= 0) {
                state = 1;
                timer = 6;
                if (cat) {
                    float side = (x - hx) * ax + (y - hy) * ay;
                    float target = side > 0 ? -pa : pa;
                    tgtX = hx + ax * target;
                    tgtY = hy + ay * target;
                } else {
                    float ang = rnd.nextFloat() * M.TAU, rr = rnd.nextFloat() * (pa > 0 ? pa : 140);
                    tgtX = hx + M.cos(ang) * rr;
                    tgtY = hy + M.sin(ang) * rr;
                }
            }
        }
        // keep inside the world
        x = M.clamp(x, 40, race.track.worldW - 40);
        y = M.clamp(y, 40, race.track.worldH - 40);
    }

    private void updatePopup(float dt) {
        // 0 hidden, 1 rising, 2 up, 3 sinking
        timer -= dt;
        switch (state) {
            case 0:
                val = 0;
                if (timer <= 0) {
                    state = 1;
                    timer = 0.25f;
                }
                break;
            case 1:
                val = 1 - timer / 0.25f;
                if (timer <= 0) {
                    state = 2;
                    timer = type == HAND ? 1.6f : 1.3f;
                }
                break;
            case 2:
                val = 1;
                if (timer <= 0) {
                    state = 3;
                    timer = 0.25f;
                }
                break;
            default:
                val = timer / 0.25f;
                if (timer <= 0) {
                    state = 0;
                    val = 0;
                    timer = 1.8f + rnd.nextFloat() * 2.6f;
                }
                break;
        }
        val = M.clamp(val, 0, 1);
    }

    private void updateDog(float dt, Race race) {
        float chain = pa > 0 ? pa : 170;
        Car target = nearestCar(race, chain + 140, hx, hy);
        timer -= dt;
        if (state == 2) {
            // walk back to the doghouse after biting
            moveTowards(hx, hy, 160, dt);
            if (timer <= 0) state = 0;
        } else if (target != null) {
            if (state != 1) race.critterEvent(this, Sfx.BARK);
            state = 1;
            float px = target.x + target.vx * 0.15f, py = target.y + target.vy * 0.15f;
            moveTowards(px, py, 360, dt);
            if (rnd.nextFloat() < dt * 1.2f) race.critterEvent(this, Sfx.BARK);
        } else {
            state = 0;
            moveTowards(hx + ax * 30, hy + ay * 30, 90, dt);
        }
        float dx = x - hx, dy = y - hy, d = M.len(dx, dy);
        if (d > chain) {
            x = hx + dx / d * chain;
            y = hy + dy / d * chain;
        }
        z = state == 1 ? Math.abs(M.sin(t * 16)) * 5 : 0;
    }

    private void moveTowards(float px, float py, float speed, float dt) {
        float dx = px - x, dy = py - y, d = M.len(dx, dy);
        if (d < 2) return;
        float s = Math.min(d, speed * dt);
        x += dx / d * s;
        y += dy / d * s;
        a = (float) Math.atan2(dy, dx);
    }

    private void updateGhost(float dt) {
        // drifts across the road on a figure-eight; fades out after scaring a car
        float w = pb > 0 ? pb : 0.55f;
        float s = M.sin(t * w + phase);
        float off = (pa > 0 ? pa : 160) * s;
        float along = 50 * M.sin(t * w * 2 + phase);
        float nx = hx + ax * off + ay * along, ny = hy + ay * off - ax * along;
        a = (float) Math.atan2(ny - y, nx - x);
        x = nx;
        y = ny;
        z = 26 + 8 * M.sin(t * 2.7f);
        if (timer > 0 && state == 1) {
            timer -= dt;
            alpha = Math.max(0.12f, alpha - dt * 2);
            if (timer <= 0) state = 0;
        } else {
            alpha = Math.min(0.85f, alpha + dt * 0.6f);
        }
    }

    private void updatePit(float dt, Race race) {
        // 0 closed, 1 shaking, 2 open, 3 closing
        timer -= dt;
        switch (state) {
            case 0:
                val = 0;
                if (timer <= 0) {
                    state = 1;
                    timer = 0.9f;
                }
                break;
            case 1:
                val = 0.08f * M.sin(t * 50);
                if (timer <= 0) {
                    state = 2;
                    timer = 2.4f;
                    race.critterEvent(this, Sfx.CREAK);
                }
                break;
            case 2:
                val = Math.min(1, val + dt * 5);
                if (timer <= 0) {
                    state = 3;
                    timer = 0.3f;
                }
                break;
            default:
                val = Math.max(0, timer / 0.3f);
                if (timer <= 0) {
                    state = 0;
                    timer = 3.5f + rnd.nextFloat() * 3.5f;
                }
                break;
        }
    }

    private void updateBird(float dt, Race race) {
        if (state == 0) {
            // pecking around home
            timer -= dt;
            if (timer <= 0) {
                timer = 0.6f + rnd.nextFloat() * 1.5f;
                a += (rnd.nextFloat() - 0.5f) * 2;
            }
            if (nearestCar(race, 170) != null) {
                state = 1;
                timer = 3.5f;
                float ang = rnd.nextFloat() * M.TAU;
                vx = M.cos(ang) * 260;
                vy = M.sin(ang) * 260 - 120;
                a = (float) Math.atan2(vy, vx);
                race.critterEvent(this, Sfx.FLAP);
            }
        } else if (state == 1) {
            x += vx * dt;
            y += vy * dt;
            z += 160 * dt;
            timer -= dt;
            alpha = M.clamp(timer, 0, 1);
            if (timer <= 0) {
                state = 2;
                timer = 7 + rnd.nextFloat() * 5;
            }
        } else {
            timer -= dt;
            if (timer <= 0 && nearestCar(race, 400) == null) {
                state = 0;
                x = hx + (rnd.nextFloat() - 0.5f) * 60;
                y = hy + (rnd.nextFloat() - 0.5f) * 60;
                z = 0;
                alpha = 1;
                timer = 1;
            }
        }
    }

    private Car nearestCar(Race race, float range) {
        return nearestCar(race, range, x, y);
    }

    private static Car nearestCar(Race race, float range, float px, float py) {
        Car best = null;
        float bd = range * range;
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (c.respawn > 0) continue;
            float dx = c.x - px, dy = c.y - py;
            float d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = c;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ contact with a car

    /** Lateral position of the windmill blade tip in the lane (only valid while val > 0). */
    private float bladeX() {
        float best = 0, bv = 0;
        for (int k = 0; k < 4; k++) {
            float ang = M.wrapAngle(phase + k * M.PI / 2);
            float v = 1 - Math.abs(ang) / 0.38f;
            if (v > bv) {
                bv = v;
                best = ang;
            }
        }
        return M.sin(best) * 70;
    }

    /** Position used for contact tests (some hazards are not at x, y). */
    public float contactX() {
        if (type == CAT) return pawX;
        return type == WINDMILL ? hx + ax * bladeX() : x;
    }

    public float contactY() {
        if (type == CAT) return pawY;
        return type == WINDMILL ? hy + ay * bladeX() : y;
    }

    // ------------------------------------------------------------------ the big garden cat

    /** How far the cat's paw reaches from where it sits. */
    public static final float CAT_REACH = 100f;
    /** Unit vector from the cat to the road. */
    public float rdx, rdy;
    /** Head turn relative to the body, the paw's position, its height and the side of the striking leg. */
    public float catLook, pawX, pawY, pawZ;
    public int pawSide = 1;
    private float pawTx, pawTy, swipeT;
    private boolean catInit, pawHit;

    /**
     * A cat much bigger than the toy cars sits behind the barrier, follows the cars with its head and
     * strikes with a paw at any car that comes too close: aimed at where the car will be.
     */
    private void updateCat(float dt, Race race) {
        if (!catInit) {
            catInit = true;
            int i = race.track.nearestGlobal(hx, hy);
            float dx = race.track.px[i] - hx, dy = race.track.py[i] - hy;
            float l = Math.max(1, M.len(dx, dy));
            rdx = dx / l;
            rdy = dy / l;
            a = (float) Math.atan2(rdy, rdx);
            x = hx;
            y = hy;
        }
        z = 0;
        Car near = nearestCar(race, 460, hx, hy);
        float rel = 0;
        if (near != null) rel = M.clamp(M.wrapAngle((float) Math.atan2(near.y - hy, near.x - hx) - a), -1.1f, 1.1f);
        catLook = M.approach(catLook, rel, 5f * dt);
        float restX = hx + rdx * 36, restY = hy + rdy * 36;
        float zoneX = hx + rdx * CAT_REACH * 0.9f, zoneY = hy + rdy * CAT_REACH * 0.9f;
        switch (state) {
            case 0: {
                val = 0;
                pawX = zoneX;
                pawY = zoneY;
                pawZ = 0;
                timer -= dt;
                if (timer > 0) break;
                for (int k = 0; k < race.cars.length; k++) {
                    Car c = race.cars[k];
                    if (c.respawn > 0 || c.phantom > 0 || c.level != 0 || c.z > 30) continue;
                    float fx = c.x + c.vx * 0.24f, fy = c.y + c.vy * 0.24f;
                    if (M.len(fx - zoneX, fy - zoneY) > r + 46 && M.len(c.x - zoneX, c.y - zoneY) > r + 30) continue;
                    // aim at where the car will be, as far as the paw reaches
                    float tx = fx - hx, ty = fy - hy;
                    float tl = M.len(tx, ty);
                    if (tl > CAT_REACH) {
                        tx *= CAT_REACH / tl;
                        ty *= CAT_REACH / tl;
                    }
                    pawTx = hx + tx;
                    pawTy = hy + ty;
                    pawSide = (rdx * ty - rdy * tx) >= 0 ? 1 : -1;
                    state = 1;
                    swipeT = 0;
                    pawHit = false;
                    race.critterEvent(this, Sfx.HISS);
                    break;
                }
                break;
            }
            case 1: {
                swipeT += dt;
                float u;
                if (swipeT < 0.1f) u = -0.25f * swipeT / 0.1f;              // wind up
                else if (swipeT < 0.24f) u = -0.25f + 1.25f * (swipeT - 0.1f) / 0.14f; // strike
                else if (swipeT < 0.4f) u = 1f;                              // hold
                else u = Math.max(0f, 1f - (swipeT - 0.4f) / 0.3f);          // pull back
                val = u;
                float e = Math.max(0, u);
                pawX = M.lerp(restX, pawTx, e) - rdx * Math.min(0, u) * 40;
                pawY = M.lerp(restY, pawTy, e) - rdy * Math.min(0, u) * 40;
                pawZ = u < 0 ? 46 * (-u / 0.25f) : 46 * (1 - e) * (swipeT < 0.24f ? 1 : 0) + 4;
                if (swipeT > 0.7f) {
                    state = 2;
                    timer = 1.1f + rnd.nextFloat() * 0.6f;
                }
                break;
            }
            default:
                val = 0;
                pawX = zoneX;
                pawY = zoneY;
                pawZ = 0;
                timer -= dt;
                if (timer <= 0) {
                    state = 0;
                    timer = 0;
                }
                break;
        }
    }

    /** The cat's paw catches car c: it is knocked back across the road, spinning, and slowed hard. */
    private void catSwat(Car c, Race race) {
        if (state != 1 || val < 0.55f || pawHit) return;
        pawHit = true;
        float push = 330f;
        c.vx = c.vx * 0.22f + rdx * push;
        c.vy = c.vy * 0.22f + rdy * push;
        c.spin += pawSide * (7f + c.speed() / 90f);
        c.stun = Math.max(c.stun, 0.8f);
        c.turbo = 0;
        if (!c.air) {
            c.vz = 230f;
            c.air = true;
            c.airTime = 0;
        }
        race.critterEvent(this, Sfx.HISS);
        race.event(Sfx.HIT, race.volumeFor(c, 0.9f));
        if (c == race.player) race.showBanner("Pfote!", 1.0f, 0xFFFFAB40);
    }

    /** Applies the effect of touching car c (called by the race when they overlap). */
    void touch(Car c, Race race, float nx, float ny, float pen) {
        switch (type) {
            case CAT:
                catSwat(c, race);
                break;
            case FROG:
            case CHICKEN: {
                if (z > 14 || state == 2 && type == FROG || state == 3) return;
                float sp = c.speed();
                vx = c.vx * 0.7f + nx * -160;
                vy = c.vy * 0.7f + ny * -160;
                vz = 240 + sp * 0.3f;
                state = type == FROG ? 2 : 3;
                a = (float) Math.atan2(vy, vx);
                c.vx *= 0.88f;
                c.vy *= 0.88f;
                c.spin += (rnd.nextBoolean() ? 1 : -1) * 1.2f;
                race.critterEvent(this, type == FROG ? Sfx.CROAK : (type == CAT ? Sfx.HISS : Sfx.CLUCK));
                race.feathers(this);
                break;
            }
            case MOLE:
            case HAND:
                if (val < 0.3f || state == 3) return; // one toss per appearance, then it ducks away
                if (!c.air) {
                    c.vz = 260;
                    c.air = true;
                    c.airTime = 0;
                }
                c.spin += (rnd.nextBoolean() ? 1 : -1) * 2.5f;
                c.vx *= 0.8f;
                c.vy *= 0.8f;
                state = 3;
                timer = 0.25f;
                race.critterEvent(this, type == MOLE ? Sfx.SQUEAK : Sfx.GHOST);
                break;
            case DOG:
                if (state != 1) return;
                c.spin += (rnd.nextBoolean() ? 1 : -1) * 4.5f;
                c.vx *= 0.55f;
                c.vy *= 0.55f;
                c.stun = 0.6f;
                state = 2;
                timer = 1.6f;
                race.critterEvent(this, Sfx.BARK);
                break;
            case GHOST:
                if (alpha < 0.5f) return;
                c.spin += (rnd.nextBoolean() ? 1 : -1) * 5.5f;
                c.vx *= 0.7f;
                c.vy *= 0.7f;
                c.stun = 0.8f;
                state = 1;
                timer = 2.5f;
                race.critterEvent(this, Sfx.GHOST);
                break;
            case PIT:
                break;
            default:
                // solid moving objects: push the car out and add their momentum
                race.solidHit(c, nx, ny, pen, vx, vy, type == WRECKER ? 3f : 1.4f);
                break;
        }
    }
}
