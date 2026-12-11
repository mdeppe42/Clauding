package de.rccars.flitzer.core;

import java.util.Random;

/**
 * Computer driver: follows its route (main track or a shortcut it decided to take) with a personal lane,
 * brakes for corners and steers around obstacles, animals and other hazards.
 */
public final class AiDriver {
    public float skill;
    public float corner;
    /** Stays on the main track (steering assist of the player). */
    public boolean noShortcuts;
    private final float bias;
    private float lane;
    private float stuck, reverse, reverseSteer, forward, forwardSteer;
    private float wobbleT;
    private float offTrack;
    private final Random rnd;
    private boolean[] take = new boolean[0];
    private boolean[] decided = new boolean[0];

    private static final int RN = 64;
    private final float[] rx = new float[RN], ry = new float[RN], rtx = new float[RN], rty = new float[RN];
    private final float[] rc = new float[RN], rhw = new float[RN];

    public AiDriver(float skill, float corner, float bias, long seed) {
        this.skill = skill;
        this.corner = corner;
        this.bias = bias;
        rnd = new Random(seed);
    }

    /** Seconds the car has been far away from its route (the race puts it back after a while). */
    public float offTrack() {
        return offTrack;
    }

    private void buildRoute(Car c, Track t) {
        int nb = t.branches.length;
        if (take.length != nb) {
            take = new boolean[nb];
            decided = new boolean[nb];
        }
        if (c.br < 0) {
            for (int b = 0; b < nb; b++) {
                int ahead = t.wrap(t.branches[b].from - c.idx);
                if (ahead < RN && ahead > 0 && !decided[b]) {
                    decided[b] = true;
                    take[b] = !noShortcuts && rnd.nextFloat() < t.branches[b].aiChance;
                } else if (ahead >= RN + 8) {
                    decided[b] = false;
                }
            }
        }
        int br = c.br, j = c.bj, i = c.idx;
        for (int k = 0; k < RN; k++) {
            Path p;
            int s;
            if (br >= 0) {
                p = t.branches[br].path;
                s = j;
            } else {
                p = t.main;
                s = i;
            }
            rx[k] = p.px[s];
            ry[k] = p.py[s];
            rtx[k] = p.tx[s];
            rty[k] = p.ty[s];
            rc[k] = p.curv[s];
            rhw[k] = p.w[s];
            // advance one sample
            if (br >= 0) {
                j++;
                if (j >= t.branches[br].path.n) {
                    i = t.branches[br].to;
                    br = -1;
                }
            } else {
                i = t.wrap(i + 1);
                for (int b = 0; b < nb; b++) {
                    if (take[b] && t.branches[b].from == i) {
                        br = b;
                        j = 0;
                        break;
                    }
                }
            }
        }
    }

    private float lateralAt(int k, float x, float y) {
        return (x - rx[k]) * -rty[k] + (y - ry[k]) * rtx[k];
    }

    public void drive(Car c, Race race, float dt) {
        Track t = race.track;
        buildRoute(c, t);
        float v = c.forwardSpeed();
        wobbleT += dt;

        // distance from the route (for the rescue)
        float d0 = M.len(c.x - rx[0], c.y - ry[0]);
        if (d0 > rhw[0] * 2.4f) offTrack += dt;
        else offTrack = Math.max(0, offTrack - dt * 2);

        if (reverse > 0) {
            reverse -= dt;
            c.inThrottle = 0;
            c.inBrake = 1;
            c.inSteer = reverseSteer;
            // backed up against a wall: turn forward instead
            if (reverse < 0.55f && blocked(c, t, -1)) {
                reverse = 0;
                forward = 0.8f;
                forwardSteer = -reverseSteer;
            }
            return;
        }
        if (forward > 0) {
            forward -= dt;
            c.inThrottle = 0.75f;
            c.inBrake = 0;
            c.inSteer = forwardSteer;
            if (forward < 0.4f && blocked(c, t, 1)) {
                forward = 0;
                reverse = 0.6f;
                reverseSteer = -forwardSteer;
            }
            return;
        }

        float look = 70f + Math.abs(v) * 0.42f;
        int ahead = M.clamp(Math.round(look / Track.SPACING), 3, RN - 1);

        float cs = 0;
        int cn = 0;
        for (int k = ahead / 2; k < Math.min(RN, ahead * 2); k++) {
            cs += rc[k];
            cn++;
        }
        cs /= Math.max(1, cn);
        float hw = Math.min(rhw[0], rhw[ahead]);
        float maxLat = Math.max(4f, hw - c.radius() - 6f);
        float laneTarget = (bias * 0.45f + M.clamp(cs * 170f, -0.55f, 0.55f) + 0.12f * M.sin(wobbleT * 0.37f + bias * 5)) * hw;

        // power-up symbols ahead: steer onto a wanted one, around an unwanted one
        float fx = M.cos(c.a), fy = M.sin(c.a);
        float range = look + 170f;
        Items it = race.items;
        if (it != null && it.enabled) {
            float bestF = Float.MAX_VALUE, seekLat = 0;
            for (int q = 0; q < it.boxX.length; q++) {
                if (it.boxT[q] > 0) continue;
                float dx = it.boxX[q] - c.x, dy = it.boxY[q] - c.y;
                float fwd = dx * fx + dy * fy;
                if (fwd < 15 || fwd > range) continue;
                int k = M.clamp(Math.round(fwd / Track.SPACING), 0, RN - 1);
                float olat = lateralAt(k, it.boxX[q], it.boxY[q]);
                if (Math.abs(olat) > hw + 12) continue;
                int want = it.wants(c, it.boxKind[q]);
                if (want > 0 && fwd < bestF) {
                    bestF = fwd;
                    seekLat = olat;
                } else if (want < 0) {
                    float need = Items.PICK_R + c.radius() * 0.4f + 6f;
                    if (Math.abs(olat - laneTarget) < need) {
                        float left = olat - need, right = olat + need;
                        laneTarget = (Math.abs(left - laneTarget) < Math.abs(right - laneTarget) && left > -maxLat) || right > maxLat
                                ? left : right;
                    }
                }
            }
            if (bestF < Float.MAX_VALUE) laneTarget = M.clamp(seekLat, -maxLat, maxLat);
        }

        // hazards ahead: obstacles, animals, moving objects, open pits
        int hn = race.hazardsNear(c.x, c.y, range);
        for (int i = 0; i < hn; i++) {
            float hxp = race.hzX[i], hyp = race.hzY[i], hr = race.hzR[i];
            float dx = hxp - c.x, dy = hyp - c.y;
            float fwd = dx * fx + dy * fy;
            if (fwd < -10 || fwd > range) continue;
            int k = M.clamp(Math.round(Math.max(0, fwd) / Track.SPACING), 0, RN - 1);
            float olat = lateralAt(k, hxp, hyp);
            float need = hr + c.radius() + 18f;
            if (Math.abs(olat) - need > maxLat) continue;
            if (Math.abs(olat - laneTarget) < need) {
                float left = olat - need, right = olat + need;
                boolean leftOk = left > -maxLat, rightOk = right < maxLat;
                if (leftOk && (!rightOk || Math.abs(left - laneTarget) < Math.abs(right - laneTarget))) laneTarget = left;
                else if (rightOk) laneTarget = right;
                else laneTarget = olat > 0 ? -maxLat : maxLat;
            }
        }
        for (int i = 0; i < race.cars.length; i++) {
            Car o = race.cars[i];
            if (o == c || o.respawn > 0) continue;
            float dx = o.x - c.x, dy = o.y - c.y;
            float fwd = dx * fx + dy * fy;
            if (fwd < 10 || fwd > 170 || Math.abs(o.z - c.z) > 20) continue;
            if (o.forwardSpeed() > v - 20) continue;
            int k = M.clamp(Math.round(fwd / Track.SPACING), 0, RN - 1);
            float olat = lateralAt(k, o.x, o.y);
            float need = o.radius() + c.radius() + 16f;
            if (Math.abs(olat - laneTarget) < need) {
                float left = olat - need, right = olat + need;
                laneTarget = (Math.abs(left - laneTarget) < Math.abs(right - laneTarget) && left > -maxLat) || right > maxLat ? left : right;
            }
        }
        laneTarget = M.clamp(laneTarget, -maxLat, maxLat);
        lane = M.approach(lane, laneTarget, hw * 1.6f * dt);
        lane = M.clamp(lane, -maxLat, maxLat);

        float tx = rx[ahead] - rty[ahead] * lane, ty = ry[ahead] + rtx[ahead] * lane;
        float desired = (float) Math.atan2(ty - c.y, tx - c.x);
        float diff = M.wrapAngle(desired - c.a);
        c.inSteer = M.clamp(diff * 2.6f, -1f, 1f);

        // speed for the sharpest corner within braking distance
        float decel = c.spec.brake * 0.7f;
        float grip = t.def.roadGrip * race.gripFactor;
        float omega = c.spec.turn * 0.72f * corner * (0.7f + 0.3f * grip);
        float brakeDist = v * v / (2f * decel) + 90f;
        int span = M.clamp(Math.round(brakeDist / Track.SPACING), 8, RN);
        float target = 9999f;
        for (int k = 0; k < span; k++) {
            float kk = Math.abs(rc[k]);
            if (kk < 1e-4f) continue;
            float vCorner = omega / kk;
            float vNow = M.sqrt(vCorner * vCorner + 2f * decel * k * Track.SPACING);
            if (vNow < target) target = vNow;
        }
        if (Math.abs(diff) > 0.9f) target = Math.min(target, 230f);
        if (c.surface == Track.ICE || c.surface == Track.OIL) target = Math.min(target, 330f);

        if (v > target + 35f) {
            c.inThrottle = 0;
            c.inBrake = 1;
        } else if (v > target) {
            c.inThrottle = 0.3f;
            c.inBrake = 0;
        } else {
            c.inThrottle = 1;
            c.inBrake = 0;
        }

        if (Math.abs(diff) > 2.1f && Math.abs(v) < 140f) {
            if (blocked(c, t, -1)) {
                forward = 0.7f;
                forwardSteer = M.sign(diff);
            } else {
                reverse = 0.7f;
                reverseSteer = -M.sign(diff);
            }
        }
        if (c.inThrottle > 0.5f && Math.abs(v) < 30f && !c.air) stuck += dt;
        else stuck = Math.max(0, stuck - dt * 0.5f);
        if (stuck > 1.0f) {
            stuck = 0;
            if (blocked(c, t, -1)) {
                forward = 0.8f;
                forwardSteer = diff >= 0 ? 1 : -1;
            } else {
                reverse = 0.9f;
                reverseSteer = -M.sign(diff == 0 ? 1 : diff);
            }
        }
    }

    /** True if a wall is right in front of (dir 1) or behind (dir -1) the car. */
    private static boolean blocked(Car c, Track t, int dir) {
        float fx = M.cos(c.a), fy = M.sin(c.a);
        float reach = c.spec.length * 0.5f + 10f;
        float x = c.x + fx * reach * dir, y = c.y + fy * reach * dir;
        // tunnel walls and bridge railings
        if (c.br < 0 && t.walled[c.idx] && Math.abs(t.lateral(c.idx, x, y)) > t.hw - 4f) return true;
        return c.level == 0 && t.wallDist(x, y) > t.margin - 2f;
    }

    public void resetRescue() {
        offTrack = 0;
        stuck = 0;
        reverse = 0;
        forward = 0;
    }
}
