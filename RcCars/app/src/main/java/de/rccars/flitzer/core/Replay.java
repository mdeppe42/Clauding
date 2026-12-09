package de.rccars.flitzer.core;

/**
 * Records the cars of a race 30 times a second (the last 26 seconds) and plays them back after the
 * finish. The simulation is frozen during the playback; animals and other hazards keep moving.
 */
public final class Replay {
    public static final float HZ = 30f;
    private static final int MAXF = (int) (HZ * 26);
    private static final int F = 12;

    private final Race race;
    private final int nc;
    private final float[] buf;
    private int head, count;
    private float acc;

    // playback
    private float playT;
    private int start, total;
    private final float[] saved;

    Replay(Race race) {
        this.race = race;
        nc = race.cars.length;
        buf = new float[MAXF * nc * F];
        saved = new float[nc * F];
    }

    public int frames() {
        return count;
    }

    /** Seconds of the recording. */
    public float length() {
        return count / HZ;
    }

    /** Playback position 0..1. */
    public float progress() {
        return total > 1 ? M.clamp(playT * HZ / (total - 1), 0f, 1f) : 1f;
    }

    void record(float dt) {
        if (race.state == Race.COUNTDOWN) return;
        acc += dt;
        while (acc >= 1f / HZ) {
            acc -= 1f / HZ;
            int base = head * nc * F;
            for (int i = 0; i < nc; i++) write(race.cars[i], buf, base + i * F);
            head = (head + 1) % MAXF;
            if (count < MAXF) count++;
        }
    }

    private static void write(Car c, float[] b, int o) {
        b[o] = c.x;
        b[o + 1] = c.y;
        b[o + 2] = c.a;
        b[o + 3] = c.z;
        b[o + 4] = c.steer;
        b[o + 5] = c.pitch;
        b[o + 6] = c.roll;
        b[o + 7] = c.wheelSpin;
        b[o + 8] = c.turbo;
        b[o + 9] = c.respawn;
        b[o + 10] = c.shield;
        b[o + 11] = c.shock;
    }

    private static void read(Car c, float[] b, int o) {
        c.x = b[o];
        c.y = b[o + 1];
        c.a = b[o + 2];
        c.z = b[o + 3];
        c.steer = b[o + 4];
        c.pitch = b[o + 5];
        c.roll = b[o + 6];
        c.wheelSpin = b[o + 7];
        c.turbo = b[o + 8];
        c.respawn = b[o + 9];
        c.shield = b[o + 10];
        c.shock = b[o + 11];
    }

    void begin() {
        for (int i = 0; i < nc; i++) write(race.cars[i], saved, i * F);
        total = count;
        start = (head - count + MAXF) % MAXF;
        playT = 0;
        Items it = race.items;
        for (int i = 0; i < Items.MAXP; i++) it.pType[i] = Items.NONE;
        for (int i = 0; i < Items.MAXE; i++) it.eT[i] = 0;
        for (int i = 0; i < Items.MAXL; i++) it.lT[i] = 0;
        it.flash = 0;
        apply(0);
        Car f = race.focus();
        race.camX = f.x;
        race.camY = f.y;
    }

    /** Advances the playback; false when it is over. */
    boolean play(float dt) {
        playT += dt;
        float fr = playT * HZ;
        if (fr >= total - 1) {
            apply(total - 1);
            return false;
        }
        apply(fr);
        for (int i = 0; i < race.critters.length; i++) race.critters[i].update(dt, race);
        return true;
    }

    private final float[] tmpA = new float[F], tmpB = new float[F];

    private void apply(float fr) {
        int i0 = Math.min(total - 1, (int) fr);
        int i1 = Math.min(total - 1, i0 + 1);
        float u = fr - i0;
        int f0 = (start + i0) % MAXF, f1 = (start + i1) % MAXF;
        for (int k = 0; k < nc; k++) {
            int a = f0 * nc * F + k * F, b = f1 * nc * F + k * F;
            boolean jump = M.len(buf[b] - buf[a], buf[b + 1] - buf[a + 1]) > 60f;
            for (int j = 0; j < F; j++) {
                tmpA[j] = buf[a + j];
                tmpB[j] = buf[b + j];
            }
            if (!jump) {
                for (int j = 0; j < F; j++) {
                    if (j == 2) tmpA[j] = tmpA[j] + M.wrapAngle(tmpB[j] - tmpA[j]) * u;
                    else tmpA[j] = M.lerp(tmpA[j], tmpB[j], u);
                }
            }
            read(race.cars[k], tmpA, 0);
        }
    }

    void end() {
        for (int i = 0; i < nc; i++) read(race.cars[i], saved, i * F);
    }
}
