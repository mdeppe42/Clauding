package de.rccars.flitzer.core;

/** One RC car: arcade physics plus its race bookkeeping. */
public final class Car {
    public final CarSpec spec;
    public final int color;
    public final String name;
    public final boolean player;
    public final int number;

    // physics state
    public float x, y, a;
    public float vx, vy;
    public float spin;
    public float steer;
    public float turbo;
    public float speedMul = 1f;
    public int surface = Track.ROAD;
    public float skid;
    public float hitCooldown;

    // driver input (-1..1 / 0..1)
    public float inSteer, inThrottle, inBrake;

    // race state
    public int idx;
    public int laps = -1;      // completed laps; -1 before first crossing of the start line
    public int sector;         // highest sector reached in the current lap
    public boolean finished;
    public int finishMs = -1;
    public int lapStartMs;
    public int lastLapMs = -1;
    public int bestLapMs = -1;
    public float progress;
    public int place;
    public float wrongWay;     // seconds driving the wrong way
    public int hits;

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

    public void step(float dt, Track t) {
        TrackDef def = t.def;
        float fx = M.cos(a), fy = M.sin(a);
        float rx = -fy, ry = fx;
        float vf = vx * fx + vy * fy;
        float vr = vx * rx + vy * ry;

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
            case Track.WATER:
                sMul = 1f - 0.6f * (0.4f + 0.6f * pen);
                gMul = 0.6f;
                extraDrag = 2.4f * (0.4f + 0.6f * pen);
                aMul = 0.6f;
                break;
            default:
                break;
        }
        boolean boost = turbo > 0;
        float max = spec.maxSpeed * sMul * speedMul * (boost ? 1.32f : 1f);
        float acc = spec.accel * aMul * (boost ? 1.8f : 1f);

        steer = M.approach(steer, inSteer, dt * 7f);

        if (inThrottle > 0) {
            if (vf < 0) vf = Math.min(0, vf + spec.brake * dt);
            else if (vf < max) vf = Math.min(max, vf + acc * inThrottle * dt);
        }
        if (inBrake > 0) {
            if (vf > 12) vf = Math.max(0, vf - spec.brake * inBrake * dt);
            else if (vf > -max * 0.45f) vf = Math.max(-max * 0.45f, vf - acc * 0.7f * inBrake * dt);
        }
        if (vf > max) vf = M.approach(vf, max, ((vf - max) * 2.2f + 40f) * dt);
        vf -= vf * (0.16f + extraDrag) * dt;
        if (inThrottle <= 0 && inBrake <= 0) vf = M.approach(vf, 0, 110f * dt);

        float grip = spec.grip * gMul;
        skid = Math.abs(vr);
        vr *= M.exp(-grip * dt);

        float absV = Math.abs(vf);
        float low = M.clamp(absV / 130f, 0f, 1f);
        float high = 1f - 0.28f * M.clamp((absV - 320f) / 300f, 0f, 1f);
        float yaw = spec.turn * steer * low * high * (vf >= 0 ? 1f : -1f);
        a = M.wrapAngle(a + (yaw + spin) * dt);
        spin *= M.exp(-5f * dt);

        vx = fx * vf + rx * vr;
        vy = fy * vf + ry * vr;
        x += vx * dt;
        y += vy * dt;
        if (turbo > 0) turbo -= dt;
        if (hitCooldown > 0) hitCooldown -= dt;
    }

    public void place(float x, float y, float a) {
        this.x = x;
        this.y = y;
        this.a = a;
        vx = vy = spin = steer = 0;
        turbo = 0;
    }
}
