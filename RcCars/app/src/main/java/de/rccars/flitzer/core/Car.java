package de.rccars.flitzer.core;

/** One RC car: arcade physics with jumps plus its race bookkeeping. */
public final class Car {
    public static final float GRAVITY = 1000f;

    public final CarSpec spec;
    public final int color;
    public final String name;
    public final boolean player;
    public final int number;
    /** The player's own look (null: the standard look). */
    public Design design;
    /** Mud on the body (0..1): grows on soft ground, washed off in water. */
    public float dirt;
    /** Multiplayer: driven on another device; this one only shows where it is. */
    public boolean remote;
    /** Multiplayer: its player left the race (the car stays as a see-through wreck). */
    public boolean netGone;
    /** Multiplayer: the name shown above the car (another player's), or null. */
    public String tag;

    // physics state
    public float x, y, a;
    public float vx, vy;
    public float z, vz;
    public boolean air;
    public float ground;       // height of the surface below
    public float spin;
    public float steer;
    public float turbo;
    /** The turbo that burns comes from the power-up (full strength, the meter waits meanwhile). */
    public boolean turboItem;
    /** Seconds the ghost power-up lasts: weapons pass through, nothing slows the car down. */
    public float phantom;
    /** Turbo meter 0..1: fills while driving, can be fired when full and empties while the turbo burns. */
    public float turboCharge;
    /** Seconds the meter has been full (computer drivers). */
    public float turboFull;
    public float speedMul = 1f;
    public int surface = Track.ROAD;
    public float skid;
    public float hitCooldown;
    public float pitch, roll;  // visual body tilt
    public float wheelSpin;    // visual wheel rotation
    public float stun;         // seconds of reduced control after a bite / ghost
    public float pressed;      // seconds since the car last leaned on a wall or obstacle (counts down)
    public float shock;        // seconds slowed down by a lightning strike
    public float shield;       // seconds protected by a shield
    public float magnet;       // seconds the magnet pulls towards the car ahead
    public float magnetPull;   // 0..1 set by the race while the magnet holds on
    public Car magnetTarget;
    public float jammed;       // seconds the radio is jammed
    private float jamT;
    /** Grip factor from the weather (rain) and whether the car drives through a puddle. */
    public float weatherGrip = 1f;
    public boolean puddle;

    // power-up
    public int item;           // Items.NONE ... Items.JAMMER
    public int itemCount;      // 1..3 of the same item
    public float itemPop;      // seconds of the HUD pop after an item was taken
    public float itemFireWait; // short pause between two shots of a stack
    public float itemT;        // seconds the item has been held
    public float aiItemWait;

    /** 0 = on the ground, 1 = on a bridge. */
    public int level;
    /** Shortcut the car is on (-1 = main track) and its sample there. */
    public int br = -1, bj;

    /** Seconds until the car is put back on the track after falling into water or a pit. */
    public float respawn;
    /** Seconds of not colliding with other cars after a respawn. */
    public float ghost;
    public int safeIdx;

    // driver input (-1..1 / 0..1)
    public float inSteer, inThrottle, inBrake;

    // race state
    public int idx;
    public int laps = -1;
    public int sector;
    public boolean finished;
    public int finishMs = -1;
    public int lapStartMs;
    public int lastLapMs = -1;
    public int bestLapMs = -1;
    public float progress;
    public int place;
    public float wrongWay;
    public int hits;
    public float airTime;

    public Car(CarSpec spec, int color, String name, boolean player, int number) {
        this.spec = spec;
        this.color = color;
        this.name = name;
        this.player = player;
        this.number = number;
    }

    public float radius() {
        return spec.width * 0.52f;
    }

    public float circleOffset() {
        return spec.length * 0.5f - radius();
    }

    public float speed() {
        return M.len(vx, vy);
    }

    public float forwardSpeed() {
        return vx * M.cos(a) + vy * M.sin(a);
    }

    /** Horizontal physics. The vertical motion is handled by {@link #stepHeight}. */
    public void step(float dt, Track t) {
        TrackDef def = t.def;
        float fx = M.cos(a), fy = M.sin(a);
        float rx = -fy, ry = fx;
        float vf = vx * fx + vy * fy;
        float vr = vx * rx + vy * ry;

        float wantSteer = inSteer, throttle = inThrottle;
        if (jammed > 0) {
            // radio jammed: the steering twitches on its own and the motor stutters
            jamT += dt;
            wantSteer = M.clamp(inSteer * 0.35f + 0.8f * M.sin(jamT * 9.3f) * M.sin(jamT * 3.1f + 1f), -1f, 1f);
            throttle *= 0.55f + 0.45f * Math.max(0f, M.sin(jamT * 17f));
        }
        steer = M.approach(steer, wantSteer, dt * 7f);
        float absV0 = Math.abs(vf);
        wheelSpin += vf * dt * 0.12f;

        if (air) {
            // no traction in the air: keep momentum, tiny drag, slight rotation
            vf -= vf * 0.05f * dt;
            a = M.wrapAngle(a + spin * dt);
            spin *= M.exp(-1.5f * dt);
            vx = fx * vf + rx * vr;
            vy = fy * vf + ry * vr;
            x += vx * dt;
            y += vy * dt;
            if (turbo > 0) turbo -= dt;
            if (hitCooldown > 0) hitCooldown -= dt;
            if (stun > 0) stun -= dt;
            if (shock > 0) shock -= dt;
            timers(dt);
            pitch = M.approach(pitch, M.clamp(vz / 1100f, -0.3f, 0.3f), dt * 2f);
            roll = M.approach(roll, 0, dt * 2f);
            return;
        }

        float sMul = 1f, gMul = def.roadGrip, extraDrag = 0f, aMul = 1f;
        float pen = 1f - spec.offroad;
        switch (surface) {
            case Track.GROUND:
                sMul = 1f - (1f - def.offroadSpeed) * pen;
                gMul = 1f - (1f - def.offroadGrip) * pen;
                extraDrag = def.offroadDrag * pen;
                break;
            case Track.OIL:
                gMul = 0.2f;
                sMul = 0.97f;
                break;
            case Track.ICE:
                gMul = 0.16f;
                aMul = 0.55f;
                break;
            case Track.WATER:
                sMul = 1f - 0.55f * (0.4f + 0.6f * pen);
                gMul = 0.6f;
                extraDrag = 2.2f * (0.4f + 0.6f * pen);
                aMul = 0.6f;
                break;
            case Track.MUD:
                sMul = 1f - 0.5f * (0.3f + 0.7f * pen);
                gMul = 0.55f;
                extraDrag = 1.6f * (0.3f + 0.7f * pen);
                aMul = 0.7f;
                break;
            case Track.SAND:
                sMul = 1f - 0.45f * (0.25f + 0.75f * pen);
                gMul = 0.8f;
                extraDrag = 1.8f * (0.25f + 0.75f * pen);
                aMul = 0.75f;
                break;
            case Track.GRAVEL:
                // deep loose gravel: the wheels dig in, only a turbo pushes through with speed
                sMul = 1f - 0.6f * (0.35f + 0.65f * pen);
                gMul = 0.62f;
                extraDrag = 2.8f * (0.35f + 0.65f * pen);
                aMul = 0.5f;
                break;
            default:
                break;
        }
        if (surface != Track.ICE && surface != Track.OIL) gMul *= weatherGrip;
        if (puddle) {
            gMul *= 0.62f;
            sMul *= 0.94f;
            extraDrag += 0.45f;
        }
        if (phantom > 0) {
            // the ghost floats over everything that slows a car down
            sMul = 1f;
            aMul = 1f;
            extraDrag = 0f;
            gMul = def.roadGrip * weatherGrip;
            stun = 0;
        }
        if (stun > 0) {
            stun -= dt;
            gMul *= 0.5f;
        }
        boolean boost = turbo > 0;
        float max = spec.maxSpeed * sMul * speedMul * (boost ? (turboItem ? CarSpec.ITEM_BOOST : spec.turboBoost()) : 1f);
        float acc = spec.accel * aMul * (boost ? (turboItem ? CarSpec.ITEM_PUSH : spec.turboPush()) : 1f);
        if (shock > 0) {
            shock -= dt;
            max *= 0.5f;
            acc *= 0.45f;
        }
        if (magnetPull > 0) {
            max *= 1f + 0.16f * magnetPull;
            acc *= 1f + 0.5f * magnetPull;
        }
        timers(dt);

        if (throttle > 0) {
            if (vf < 0) vf = Math.min(0, vf + spec.brake * dt);
            else if (vf < max) vf = Math.min(max, vf + acc * throttle * dt);
        }
        if (inBrake > 0) {
            if (vf > 12) vf = Math.max(0, vf - spec.brake * inBrake * dt);
            else if (vf > -max * 0.45f) vf = Math.max(-max * 0.45f, vf - acc * 0.7f * inBrake * dt);
        }
        if (vf > max) vf = M.approach(vf, max, ((vf - max) * 2.2f + 40f) * dt);
        vf -= vf * (0.16f + extraDrag) * dt;
        if (throttle <= 0 && inBrake <= 0) vf = M.approach(vf, 0, 110f * dt);

        float grip = spec.grip * gMul;
        skid = Math.abs(vr);
        vr *= M.exp(-grip * dt);

        float absV = Math.abs(vf);
        float low = M.clamp(absV / 130f, 0f, 1f);
        float high = 1f - 0.28f * M.clamp((absV - 320f) / 300f, 0f, 1f);
        float dir = vf >= 0 ? 1f : -1f;
        if (pressed > 0) {
            // nose (or tail) against a wall: the spinning wheels turn the car away at once, as with a real one
            pressed -= dt;
            float push = throttle > 0 ? throttle : -inBrake;
            if (push != 0 && absV < 130f) {
                low = Math.max(low, Math.abs(push));
                dir = Math.signum(push);
            }
        }
        float yaw = spec.turn * steer * low * high * dir;
        a = M.wrapAngle(a + (yaw + spin) * dt);
        spin *= M.exp(-5f * dt);

        // body tilt for the renderer: lean out of corners, squat / dive with throttle and brakes
        float lat = yaw * absV;
        roll = M.approach(roll, M.clamp(-lat / 4200f, -0.14f, 0.14f), dt * 1.2f);
        float lon = (absV - absV0) / Math.max(dt, 1e-4f);
        pitch = M.approach(pitch, M.clamp(lon / 9000f, -0.08f, 0.08f), dt * 1.0f);

        vx = fx * vf + rx * vr;
        vy = fy * vf + ry * vr;
        x += vx * dt;
        y += vy * dt;
        if (turbo > 0) turbo -= dt;
        if (hitCooldown > 0) hitCooldown -= dt;
    }

    private void timers(float dt) {
        if (phantom > 0) phantom -= dt;
        if (turbo <= 0) turboItem = false;
        if (shield > 0) shield -= dt;
        if (magnet > 0) magnet -= dt;
        if (jammed > 0) jammed -= dt;
    }

    /**
     * Follows the ground or flies. Returns the landing impact speed (0 if none).
     */
    public float stepHeight(float dt, float groundZ) {
        ground = groundZ;
        if (!air) {
            float predicted = z + vz * dt - 0.5f * GRAVITY * dt * dt;
            // leaves the ground when it climbs off an edge, or when the ground falls away under it (a lip)
            if (predicted > groundZ + 0.6f && (vz > 40f || z - groundZ > 10f)) {
                air = true;
                airTime = 0;
            } else {
                float nvz = (groundZ - z) / dt;
                // a ramp can only lift the car as fast as it drives up the slope (no launch from its side)
                vz = M.clamp(nvz, -600f, Math.min(900f, speed() * 0.75f + 30f));
                z = groundZ;
                return 0;
            }
        }
        airTime += dt;
        vz -= GRAVITY * dt;
        z += vz * dt;
        if (z <= groundZ) {
            float impact = -vz;
            z = groundZ;
            air = false;
            vz = impact > 260f ? impact * 0.22f : 0f;
            if (vz > 0) air = true;
            return impact;
        }
        return 0;
    }

    public void place(float x, float y, float a) {
        this.x = x;
        this.y = y;
        this.a = a;
        vx = vy = spin = steer = 0;
        z = vz = 0;
        air = false;
        turbo = 0;
        turboItem = false;
        phantom = 0;
        shock = 0;
        stun = 0;
        pressed = 0;
        jammed = 0;
        magnet = 0;
        magnetPull = 0;
        pitch = roll = 0;
    }
}
