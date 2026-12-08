package de.rccars.flitzer.core;

/**
 * Procedural audio: the whine of an electric RC motor, tire squeal and short effect sounds.
 * {@link #render} is called from the platform's audio thread; parameters are set from the game thread.
 */
public final class Synth {
    public static final int RATE = 22050;

    // parameters (written by the game thread)
    private volatile float engineSpeed;    // 0..1.4
    private volatile float engineThrottle; // 0..1
    private volatile float engineOn;       // 0 or 1
    private volatile float skidAmount;     // 0..1
    private volatile float otherSpeed;     // nearest opponent 0..1
    private volatile float otherVol;       // 0..1
    private volatile float master = 1f;

    // smoothed state (audio thread only)
    private float sSpeed, sThrottle, sOn, sSkid, sOther, sOtherVol;
    private double phase, phase2, phaseO;
    private int noise = 12345;
    private float lp, lp2;

    private static final int VOICES = 10;
    private final int[] vType = new int[VOICES];
    private final float[] vTime = new float[VOICES];
    private final float[] vVol = new float[VOICES];
    private final double[] vPhase = new double[VOICES];

    public void setEngine(float speed, float throttle, boolean on) {
        engineSpeed = speed;
        engineThrottle = throttle;
        engineOn = on ? 1f : 0f;
    }

    public void setSkid(float amount) {
        skidAmount = amount;
    }

    public void setOther(float speed, float vol) {
        otherSpeed = speed;
        otherVol = vol;
    }

    public void setMaster(float m) {
        master = m;
    }

    public synchronized void play(int type, float vol) {
        int slot = 0;
        float oldest = -1;
        for (int i = 0; i < VOICES; i++) {
            if (vType[i] == 0) {
                slot = i;
                oldest = Float.MAX_VALUE;
                break;
            }
            if (vTime[i] > oldest) {
                oldest = vTime[i];
                slot = i;
            }
        }
        vType[slot] = type;
        vTime[slot] = 0;
        vVol[slot] = vol;
        vPhase[slot] = 0;
    }

    private float rand() {
        noise = noise * 1103515245 + 12345;
        return ((noise >> 9) & 0xFFFF) / 32768f - 1f;
    }

    /** Fills buf[0..n) with mono 16 bit samples. */
    public synchronized void render(short[] buf, int n) {
        float dt = 1f / RATE;
        float m = master;
        for (int i = 0; i < n; i++) {
            // smooth parameters
            sSpeed += (engineSpeed - sSpeed) * 0.0015f;
            sThrottle += (engineThrottle - sThrottle) * 0.002f;
            sOn += (engineOn - sOn) * 0.001f;
            sSkid += (skidAmount - sSkid) * 0.002f;
            sOther += (otherSpeed - sOther) * 0.001f;
            sOtherVol += (otherVol - sOtherVol) * 0.001f;

            float out = 0;
            if (sOn > 0.001f) {
                float f = 95f + 620f * sSpeed + 50f * sThrottle;
                phase += f * dt;
                phase2 += f * 2.01f * dt;
                double p = phase - Math.floor(phase);
                float saw = (float) (p * 2 - 1);
                float sine = (float) Math.sin(phase * Math.PI * 2);
                float sine2 = (float) Math.sin(phase2 * Math.PI * 2);
                // slightly gritty electric motor whine
                float tone = sine * 0.55f + sine2 * 0.25f + saw * 0.18f;
                float vol = (0.05f + 0.09f * sThrottle + 0.07f * Math.min(1f, sSpeed)) * sOn;
                out += tone * vol;
            }
            if (sOtherVol > 0.001f) {
                float f = 110f + 600f * sOther;
                phaseO += f * dt;
                float s = (float) Math.sin(phaseO * Math.PI * 2);
                double p = phaseO - Math.floor(phaseO);
                out += (s * 0.7f + (float) (p * 2 - 1) * 0.3f) * 0.05f * sOtherVol;
            }
            if (sSkid > 0.001f) {
                float nz = rand();
                lp += (nz - lp) * 0.35f;
                lp2 += (lp - lp2) * 0.35f;
                float sq = (float) Math.sin(phase * 7.3);
                out += (lp - lp2) * 0.35f * sSkid + sq * 0.015f * sSkid;
            }
            for (int v = 0; v < VOICES; v++) {
                if (vType[v] == 0) continue;
                out += voice(v, dt) * vVol[v];
            }
            out *= m;
            int s = (int) (out * 26000f);
            if (s > 32767) s = 32767;
            if (s < -32768) s = -32768;
            buf[i] = (short) s;
        }
    }

    private float tone(int v, float freq, float dt) {
        vPhase[v] += freq * dt;
        return (float) Math.sin(vPhase[v] * Math.PI * 2);
    }

    private float voice(int v, float dt) {
        float t = vTime[v];
        vTime[v] = t + dt;
        float s;
        switch (vType[v]) {
            case Sfx.COUNT:
                if (t > 0.2f) return end(v);
                s = tone(v, 660, dt) * 0.35f * env(t, 0.2f);
                return s;
            case Sfx.GO:
                if (t > 0.55f) return end(v);
                return tone(v, 1320, dt) * 0.35f * env(t, 0.55f);
            case Sfx.HIT:
                if (t > 0.3f) return end(v);
                return rand() * 0.5f * M.exp(-t * 22f) + tone(v, 85f - t * 60f, dt) * 0.5f * M.exp(-t * 14f);
            case Sfx.BUMP:
                if (t > 0.15f) return end(v);
                return rand() * 0.3f * M.exp(-t * 40f) + tone(v, 140, dt) * 0.4f * M.exp(-t * 25f);
            case Sfx.PICKUP: {
                if (t > 0.36f) return end(v);
                float f = 520f * (float) Math.pow(2, Math.floor(t / 0.06f) * 4 / 12.0);
                float sq = tone(v, f, dt) > 0 ? 1f : -1f;
                return sq * 0.12f * env(t, 0.36f);
            }
            case Sfx.LAP: {
                if (t > 0.36f) return end(v);
                float f = t < 0.13f ? 880f : 1175f;
                return tone(v, f, dt) * 0.3f * (t < 0.13f ? 1f : env(t - 0.13f, 0.23f));
            }
            case Sfx.FINISH:
            case Sfx.RECORD: {
                float step = vType[v] == Sfx.RECORD ? 0.09f : 0.14f;
                float base = vType[v] == Sfx.RECORD ? 784f : 523f;
                float total = step * 3 + 0.5f;
                if (t > total) return end(v);
                int k = Math.min(3, (int) (t / step));
                float f = base * SEMI[k];
                float e = k < 3 ? 1f : env(t - step * 3, 0.5f);
                float sq = tone(v, f, dt);
                return (sq * 0.7f + (sq > 0 ? 0.3f : -0.3f)) * 0.25f * e;
            }
            case Sfx.CLICK:
                if (t > 0.035f) return end(v);
                return tone(v, 1700, dt) * 0.25f * env(t, 0.035f);
            case Sfx.SPLASH: {
                if (t > 0.45f) return end(v);
                float nz = rand();
                return nz * 0.25f * M.exp(-t * 7f) * (0.6f + 0.4f * (float) Math.sin(t * 90));
            }
            default:
                return end(v);
        }
    }

    private static final float[] SEMI = {1f, 1.2599f, 1.4983f, 2f};

    private static float env(float t, float dur) {
        float a = Math.min(1f, t / 0.005f);
        return a * Math.max(0f, 1f - t / dur);
    }

    private float end(int v) {
        vType[v] = 0;
        return 0;
    }
}
