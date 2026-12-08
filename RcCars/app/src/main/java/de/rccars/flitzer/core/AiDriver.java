package de.rccars.flitzer.core;

import java.util.ArrayList;

/** Computer driver: follows the centerline with a personal lane, brakes for corners, avoids obstacles. */
public final class AiDriver {
    public float skill;          // top speed factor
    public float corner;         // cornering aggressiveness
    private final float bias;    // preferred lane (-1..1 of the half width)
    private float lane;          // current lane in world units (lateral)
    private float stuck, reverse, reverseSteer;
    private float wobbleT;

    public AiDriver(float skill, float corner, float bias) {
        this.skill = skill;
        this.corner = corner;
        this.bias = bias;
    }

    public void drive(Car c, Race race, float dt) {
        Track t = race.track;
        float v = c.forwardSpeed();
        wobbleT += dt;

        if (reverse > 0) {
            reverse -= dt;
            c.inThrottle = 0;
            c.inBrake = 1;
            c.inSteer = reverseSteer;
            return;
        }

        float look = 70f + Math.abs(v) * 0.42f;
        int ahead = Math.max(3, Math.round(look / t.spacing));

        // curvature ahead decides on which side of the road to drive (inside of the corner)
        float cs = 0;
        for (int k = ahead / 2; k < ahead * 2; k++) cs += t.curv[t.wrap(c.idx + k)];
        cs /= Math.max(1, ahead + ahead / 2);
        float maxLat = t.hw - c.radius() - 6f;
        float laneTarget = (bias * 0.45f + M.clamp(cs * 170f, -0.55f, 0.55f) + 0.12f * M.sin(wobbleT * 0.37f + bias * 5)) * t.hw;

        // avoid obstacles and slower cars ahead
        float fx = M.cos(c.a), fy = M.sin(c.a);
        float range = look + 160f;
        laneTarget = avoid(c, t, race.obstaclesNear(c.x, c.y, range), laneTarget, fx, fy, range, maxLat);
        for (int i = 0; i < race.cars.length; i++) {
            Car o = race.cars[i];
            if (o == c) continue;
            float dx = o.x - c.x, dy = o.y - c.y;
            float fwd = dx * fx + dy * fy;
            if (fwd < 10 || fwd > 170) continue;
            if (o.forwardSpeed() > v - 20) continue;
            int oi = t.wrap(c.idx + Math.round(fwd / t.spacing));
            float olat = t.lateral(oi, o.x, o.y);
            float need = o.radius() + c.radius() + 16f;
            if (Math.abs(olat - laneTarget) < need) {
                float left = olat - need, right = olat + need;
                laneTarget = (Math.abs(left - laneTarget) < Math.abs(right - laneTarget) && left > -maxLat) || right > maxLat ? left : right;
            }
        }
        laneTarget = M.clamp(laneTarget, -maxLat, maxLat);
        lane = M.approach(lane, laneTarget, t.hw * 1.6f * dt);

        int ti = t.wrap(c.idx + ahead);
        float tx = t.offX(ti, lane), ty = t.offY(ti, lane);
        float desired = (float) Math.atan2(ty - c.y, tx - c.x);
        float diff = M.wrapAngle(desired - c.a);
        c.inSteer = M.clamp(diff * 2.6f, -1f, 1f);

        // speed for the sharpest corner within braking distance
        float decel = c.spec.brake * 0.7f;
        float omega = c.spec.turn * 0.72f * corner * (0.7f + 0.3f * t.def.roadGrip);
        float brakeDist = v * v / (2f * decel) + 90f;
        int span = Math.max(8, Math.round(brakeDist / t.spacing));
        float target = 9999f;
        for (int k = 0; k < span; k++) {
            float kk = Math.abs(t.curv[t.wrap(c.idx + k)]);
            if (kk < 1e-4f) continue;
            float vCorner = omega / kk;
            // speed we may have now and still brake down to vCorner in time
            float vNow = M.sqrt(vCorner * vCorner + 2f * decel * k * t.spacing);
            if (vNow < target) target = vNow;
        }
        if (Math.abs(diff) > 0.9f) target = Math.min(target, 230f);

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

        // facing the wrong way or stuck: back up and turn
        if (Math.abs(diff) > 2.1f && Math.abs(v) < 140f) {
            reverse = 0.7f;
            reverseSteer = -M.sign(diff);
        }
        if (c.inThrottle > 0.5f && Math.abs(v) < 30f) stuck += dt;
        else stuck = Math.max(0, stuck - dt * 0.5f);
        if (stuck > 0.8f) {
            stuck = 0;
            reverse = 0.9f;
            reverseSteer = -M.sign(diff == 0 ? 1 : diff);
        }
    }

    private static float avoid(Car c, Track t, ArrayList<Obstacle> obs, float laneTarget, float fx, float fy,
                               float range, float maxLat) {
        for (int i = 0; i < obs.size(); i++) {
            Obstacle o = obs.get(i);
            float dx = o.x - c.x, dy = o.y - c.y;
            float fwd = dx * fx + dy * fy;
            if (fwd < -10 || fwd > range) continue;
            int oi = t.wrap(c.idx + Math.round(Math.max(0, fwd) / t.spacing));
            float olat = t.lateral(oi, o.x, o.y);
            float need = o.extent() + c.radius() + 20f;
            if (Math.abs(olat) - need > maxLat) continue; // off the road anyway
            if (Math.abs(olat - laneTarget) < need) {
                float left = olat - need, right = olat + need;
                boolean leftOk = left > -maxLat, rightOk = right < maxLat;
                if (leftOk && (!rightOk || Math.abs(left - laneTarget) < Math.abs(right - laneTarget))) laneTarget = left;
                else if (rightOk) laneTarget = right;
                else laneTarget = olat > 0 ? -maxLat : maxLat;
            }
        }
        return laneTarget;
    }
}
