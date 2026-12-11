package de.rccars.flitzer.core;

/**
 * Procedural audio: the electric RC motor with gear whine and speed controller, tire noise on each
 * surface, skidding, wind, the motors of nearby opponents, effect sounds, the background music and a
 * small room reverb. {@link #render} is called from the platform's audio thread; the parameters are
 * set from the game thread.
 */
public final class Synth {
    public static final int RATE = 22050;

    // parameters (written by the game thread)
    private volatile float engineSpeed;    // 0..1.4
    private volatile float engineThrottle; // 0..1
    private volatile float engineOn;       // 0 or 1
    private volatile float skidAmount;     // 0..1
    private volatile int surface = Track.ROAD;
    private volatile float surfaceSpeed;   // 0..1.4
    private final float[] otherSpeed = new float[2], otherVol = new float[2], otherPitch = {1f, 1f};
    private volatile float master = 1f;
    private volatile boolean effects = true;
    private volatile float musicLevel = 1f, duck = 1f;
    private volatile float rainLevel;

    private final Music music = new Music();

    // smoothed state (audio thread only)
    private float sSpeed, sThrottle, sOn, sSkid, sSurfSpeed, sMusic = 1f, sDuck = 1f, sRain;
    private float rainLp, rainHp, drop, dropF;
    private double dropPh;
    private final float[] sSurf = new float[5];
    private final float[] sOther = new float[2], sOtherVol = new float[2];
    private double phM, phG, phC, phP, phS;
    private final double[] phO = new double[2], phOG = new double[2];
    private int noise = 12345;
    private float jit, jitT;
    // filter states
    private float rLow, rBand, gLow, gBand, wLp, sLow, sBand, crackle, bub, bubPh, mudLp, rumble;

    private static final int VOICES = 12;
    private final int[] vType = new int[VOICES];
    private final float[] vTime = new float[VOICES];
    private final float[] vVol = new float[VOICES];
    private final double[] vPhase = new double[VOICES], vPhase2 = new double[VOICES], vPhase3 = new double[VOICES];
    private final float[] fLow0 = new float[VOICES], fBand0 = new float[VOICES], fLow1 = new float[VOICES],
            fBand1 = new float[VOICES], vAux = new float[VOICES];

    // reverb: four combs and two allpasses (Freeverb lengths at half rate)
    private final float[][] comb = {new float[558], new float[594], new float[639], new float[678]};
    private final int[] combPos = new int[4];
    private final float[] combLp = new float[4];
    private final float[][] ap = {new float[278], new float[220]};
    private final int[] apPos = new int[2];

    // ------------------------------------------------------------------ parameters

    public void setEngine(float speed, float throttle, boolean on) {
        engineSpeed = speed;
        engineThrottle = throttle;
        engineOn = on ? 1f : 0f;
    }

    public void setSkid(float amount) {
        skidAmount = amount;
    }

    /** Surface under the player's car and its speed ratio (tire noise). */
    public void setSurface(int s, float speed) {
        surface = s;
        surfaceSpeed = speed;
    }

    /** Motor of an opponent nearby: slot 0 or 1, speed ratio, volume and pitch factor (Doppler). */
    public void setOther(int slot, float speed, float vol, float pitch) {
        otherSpeed[slot] = speed;
        otherVol[slot] = vol;
        otherPitch[slot] = pitch;
    }

    public void setMaster(float m) {
        master = m;
    }

    /** Engine, tires and effect sounds on or off (the music is separate). */
    public void setEffects(boolean on) {
        effects = on;
    }

    /** Selects a tune: {@link Music#MENU}, 1 + track theme, or -1 for none. */
    public void setSong(int id) {
        music.request(id);
    }

    public void setMusicLevel(float level) {
        musicLevel = level;
    }

    /** Steady rain noise with single drops, 0 = dry. */
    public void setRain(float level) {
        rainLevel = level;
    }

    /** Turns the music down (pause menu) without stopping it. */
    public void setDuck(float d) {
        duck = d;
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
        vPhase[slot] = vPhase2[slot] = vPhase3[slot] = 0;
        fLow0[slot] = fBand0[slot] = fLow1[slot] = fBand1[slot] = vAux[slot] = 0;
    }

    private float rand() {
        noise = noise * 1103515245 + 12345;
        return ((noise >> 9) & 0xFFFF) / 32768f - 1f;
    }

    private static float sin(double ph) {
        return Music.sin(ph);
    }

    // ------------------------------------------------------------------ rendering

    /** Fills buf[0..n) with mono 16 bit samples. */
    public synchronized void render(short[] buf, int n) {
        float dt = 1f / RATE;
        float m = master;
        boolean fx = effects;
        int surf = surface;
        float musicTarget = musicLevel * duck;
        for (int i = 0; i < n; i++) {
            // smooth parameters
            sSpeed += (engineSpeed - sSpeed) * 0.0012f;
            sThrottle += (engineThrottle - sThrottle) * 0.0025f;
            sOn += (engineOn - sOn) * 0.0008f;
            sSkid += (skidAmount - sSkid) * 0.002f;
            sSurfSpeed += (surfaceSpeed - sSurfSpeed) * 0.002f;
            sMusic += (musicTarget - sMusic) * 0.0004f;
            sRain += (rainLevel - sRain) * 0.0003f;
            for (int k = 0; k < 5; k++) sSurf[k] += ((surfCat(surf) == k ? 1f : 0f) - sSurf[k]) * 0.0015f;
            for (int k = 0; k < 2; k++) {
                sOther[k] += (otherSpeed[k] * otherPitch[k] - sOther[k]) * 0.001f;
                sOtherVol[k] += (otherVol[k] - sOtherVol[k]) * 0.001f;
            }

            float drive = 0;
            if (fx) {
                if (sOn > 0.001f) drive += motor(dt);
                drive += others(dt);
                drive += tires();
                if (sSkid > 0.002f) drive += skid(dt);
                if (sRain > 0.002f) drive += rain(dt);
            }
            float sfx = 0;
            if (fx) {
                for (int v = 0; v < VOICES; v++) {
                    if (vType[v] == 0) continue;
                    sfx += voice(v, dt) * vVol[v];
                }
            }
            float mus = sMusic > 0.001f ? music.next() * 0.55f * sMusic : 0f;
            float wet = reverb(sfx * 0.3f + mus * 0.35f);
            float out = (drive + sfx + mus + wet * 0.4f) * m;
            // soft limiter
            float a = Math.abs(out);
            if (a > 0.6f) {
                float over = a - 0.6f;
                out = Math.signum(out) * (0.6f + over / (1f + over * 2.5f));
            }
            int s = (int) (out * 30000f);
            if (s > 32767) s = 32767;
            if (s < -32768) s = -32768;
            buf[i] = (short) s;
        }
    }

    private static int surfCat(int s) {
        switch (s) {
            case Track.ROAD:
                return 0;
            case Track.GROUND:
            case Track.SAND:
            case Track.GRAVEL:
                return 1;
            case Track.WATER:
            case Track.DEEP:
                return 2;
            case Track.MUD:
                return 3;
            default:
                return 4;
        }
    }

    /** The player's motor: a brushed electric motor with spur gear whine and the speed controller's PWM tone. */
    private float motor(float dt) {
        // slow random wander of the revs
        jitT += dt;
        if (jitT > 0.05f) {
            jitT = 0;
            jit += (rand() * 0.6f - jit) * 0.3f;
        }
        float load = 0.35f + 0.65f * sThrottle;
        float f = (36f + 410f * sSpeed + 26f * sThrottle) * (1f + jit * 0.012f);
        phM += f * dt;
        phG += f * 4.6f * dt;
        phC += Math.min(3000f, f * 11f) * dt;
        float body = sin(phM) * 0.5f + sin(phM * 2) * 0.32f * load + sin(phM * 3) * 0.2f * sThrottle
                + sin(phM * 5) * 0.08f * sThrottle;
        float gear = sin(phG) * (0.18f + 0.3f * Math.min(1f, sSpeed)) * (0.5f + 0.5f * sThrottle);
        float comm = sin(phC) * 0.07f * Math.min(1f, sSpeed);
        // speed controller whine at low revs under throttle
        float pwmAmt = sThrottle * Math.max(0f, 1f - sSpeed * 2.2f);
        float pwm = 0;
        if (pwmAmt > 0.01f) {
            phP += 1750f * dt;
            pwm = (sin(phP) + 0.15f * sin(phP * 3)) * pwmAmt * 0.14f;
        }
        // drivetrain rattle: band limited noise
        float nz = rand();
        float ff = 0.22f;
        rLow += ff * rBand;
        float hi = nz - rLow - 0.7f * rBand;
        rBand += ff * hi;
        float rattle = rBand * (0.08f + 0.2f * Math.min(1f, sSpeed)) * (0.3f + 0.7f * sThrottle);
        float vol = (0.09f + 0.07f * sThrottle + 0.08f * Math.min(1f, sSpeed)) * sOn;
        return (body * 0.9f + gear + comm + pwm + rattle) * vol;
    }

    private float others(float dt) {
        float out = 0;
        for (int k = 0; k < 2; k++) {
            if (sOtherVol[k] < 0.002f) continue;
            float f = 40f + 410f * sOther[k];
            phO[k] += f * dt;
            phOG[k] += f * 4.6f * dt;
            float s = sin(phO[k]) * 0.55f + sin(phO[k] * 2) * 0.3f + sin(phOG[k]) * 0.22f;
            out += s * 0.07f * sOtherVol[k];
        }
        return out;
    }

    /** Tire noise depending on the surface. */
    private float tires() {
        float sp = Math.min(1.3f, sSurfSpeed);
        if (sp < 0.01f) return 0f;
        float nz = rand();
        float out = 0;
        // road: low rumble
        if (sSurf[0] > 0.01f) {
            rumble += (nz - rumble) * 0.06f;
            out += rumble * 0.25f * sp * sSurf[0];
        }
        // dirt, gravel and sand: crunch with little stones
        if (sSurf[1] > 0.01f) {
            float ff = 0.5f;
            gLow += ff * gBand;
            float hi = nz - gLow - 0.8f * gBand;
            gBand += ff * hi;
            if (rand() > 1f - 0.012f * sp) crackle = rand() * 0.8f;
            crackle *= 0.92f;
            out += (gBand * 0.07f + crackle * 0.35f) * sp * sSurf[1];
        }
        // water: splashy, bubbling
        if (sSurf[2] > 0.01f) {
            wLp += (nz - wLp) * 0.25f;
            bubPh += (180f + 400f * Math.abs(bub)) / RATE;
            if (rand() > 0.9985f) bub = rand();
            bub *= 0.9995f;
            out += (wLp * 0.22f + sin(bubPh) * 0.12f * Math.abs(bub)) * sp * sSurf[2];
        }
        // mud: low squelch
        if (sSurf[3] > 0.01f) {
            mudLp += (nz - mudLp) * 0.04f;
            out += mudLp * 0.55f * sp * (0.7f + 0.3f * sin(phM * 0.25)) * sSurf[3];
        }
        // ice and oil: a faint hiss
        if (sSurf[4] > 0.01f) out += (nz - rumble) * 0.015f * sp * sSurf[4];
        // wind at high speed
        wLp += (nz - wLp) * 0.02f;
        out += wLp * 0.08f * sp * sp;
        return out;
    }

    private float skid(float dt) {
        phS += (760f + 90f * sin(phM * 0.013) + rand() * 30f) * dt;
        float nz = rand();
        float ff = 0.6f;
        sLow += ff * sBand;
        float hi = nz - sLow - 0.25f * sBand;
        sBand += ff * hi;
        return (sin(phS) * 0.06f + sBand * 0.025f) * sSkid;
    }

    /** Rain: band limited hiss plus random drops plinking on leaves and plastic. */
    private float rain(float dt) {
        float nz = rand();
        rainLp += (nz - rainLp) * 0.35f;
        rainHp += (rainLp - rainHp) * 0.02f;
        float hiss = (rainLp - rainHp) * 0.14f;
        if (rand() > 0.9965f) {
            drop = 0.5f + 0.5f * Math.abs(rand());
            dropF = 1800f + 2600f * Math.abs(rand());
            dropPh = 0;
        }
        float plink = 0;
        if (drop > 0.002f) {
            dropPh += dropF * dt;
            dropF *= 0.9996f;
            plink = sin(dropPh) * drop * 0.05f;
            drop *= 0.9975f;
        }
        return (hiss + plink) * sRain;
    }

    private float reverb(float in) {
        float out = 0;
        for (int k = 0; k < 4; k++) {
            float[] b = comb[k];
            int p = combPos[k];
            float y = b[p];
            combLp[k] += (y - combLp[k]) * 0.6f;
            b[p] = in + combLp[k] * 0.77f;
            combPos[k] = p + 1 >= b.length ? 0 : p + 1;
            out += y;
        }
        out *= 0.25f;
        for (int k = 0; k < 2; k++) {
            float[] b = ap[k];
            int p = apPos[k];
            float y = b[p];
            b[p] = out + y * 0.5f;
            out = y - out * 0.5f;
            apPos[k] = p + 1 >= b.length ? 0 : p + 1;
        }
        return out;
    }

    // ------------------------------------------------------------------ effect sounds

    private float tone(int v, float freq, float dt) {
        vPhase[v] += freq * dt;
        return sin(vPhase[v]);
    }

    /** State variable band pass on the voice's first or second filter. */
    private float bp(int v, int which, float x, float fc, float damp) {
        float f = Math.min(1.1f, 6.2832f * fc / RATE);
        if (which == 0) {
            fLow0[v] += f * fBand0[v];
            float hi = x - fLow0[v] - damp * fBand0[v];
            fBand0[v] += f * hi;
            return fBand0[v];
        }
        fLow1[v] += f * fBand1[v];
        float hi = x - fLow1[v] - damp * fBand1[v];
        fBand1[v] += f * hi;
        return fBand1[v];
    }

    /** One pole low pass on the voice's aux state. */
    private float lp(int v, float x, float k) {
        vAux[v] += (x - vAux[v]) * k;
        return vAux[v];
    }

    private float bell(int v, float f, float t, float decay, float dt) {
        vPhase[v] += f * dt;
        vPhase2[v] += f * 2.76f * dt;
        vPhase3[v] += f * 5.4f * dt;
        return (sin(vPhase[v]) + 0.35f * sin(vPhase2[v]) * M.exp(-t * decay * 2f) + 0.15f * sin(vPhase3[v]) * M.exp(-t * decay * 4f))
                * M.exp(-t * decay) * Math.min(1f, t / 0.002f);
    }

    private float voice(int v, float dt) {
        float t = vTime[v];
        vTime[v] = t + dt;
        switch (vType[v]) {
            case Sfx.COUNT:
                if (t > 0.35f) return end(v);
                return bell(v, 880, t, 9f, dt) * 0.35f;
            case Sfx.GO:
                if (t > 0.8f) return end(v);
                return bell(v, 1760, t, 4.5f, dt) * 0.35f;
            case Sfx.HIT: {
                // plastic body hitting something hard: two resonances, a thump and a short rattle
                if (t > 0.35f) return end(v);
                float nz = rand();
                float crack = bp(v, 0, nz, 950f, 0.25f) * 0.35f + bp(v, 1, nz, 2300f, 0.3f) * 0.22f;
                float thump = tone(v, 90f - t * 70f, dt) * 0.55f * M.exp(-t * 16f);
                float rattle = (rand() > 0.97f ? rand() : 0f) * 0.5f * M.exp(-t * 18f);
                return crack * M.exp(-t * 24f) + thump + rattle;
            }
            case Sfx.BUMP: {
                if (t > 0.18f) return end(v);
                float nz = rand();
                return bp(v, 0, nz, 1450f, 0.3f) * 0.32f * M.exp(-t * 40f) + tone(v, 170, dt) * 0.35f * M.exp(-t * 30f);
            }
            case Sfx.LAND: {
                if (t > 0.45f) return end(v);
                float nz = rand();
                float thump = tone(v, 72f - t * 60f, dt) * 0.6f * M.exp(-t * 14f);
                vPhase2[v] += (215f + 25f * sin(t * 18f)) * dt;
                float spring = sin(vPhase2[v]) * 0.1f * M.exp(-t * 9f);
                return thump + bp(v, 0, nz, 1100f, 0.35f) * 0.3f * M.exp(-t * 22f) + spring;
            }
            case Sfx.PICKUP: {
                if (t > 0.36f) return end(v);
                float f = 520f * (float) Math.pow(2, Math.floor(t / 0.06f) * 4 / 12.0);
                return bell(v, f, t % 0.06f + 0.01f, 6f, dt) * 0.25f;
            }
            case Sfx.LAP: {
                if (t > 0.6f) return end(v);
                float f = t < 0.13f ? 1318f : 1760f;
                return bell(v, f, t < 0.13f ? t : t - 0.13f, 5f, dt) * 0.3f;
            }
            case Sfx.FINISH:
            case Sfx.RECORD: {
                float step = vType[v] == Sfx.RECORD ? 0.09f : 0.14f;
                float base = vType[v] == Sfx.RECORD ? 784f : 523f;
                float total = step * 3 + 0.9f;
                if (t > total) return end(v);
                int k = Math.min(3, (int) (t / step));
                float f = base * SEMI[k];
                float lt = t - k * step;
                return bell(v, f, lt, k < 3 ? 8f : 2.5f, dt) * 0.3f;
            }
            case Sfx.CLICK:
                if (t > 0.03f) return end(v);
                return bp(v, 0, rand(), 2600f, 0.4f) * 0.4f * M.exp(-t * 160f) + tone(v, 1500, dt) * 0.1f * M.exp(-t * 150f);
            case Sfx.SPLASH: {
                if (t > 0.7f) return end(v);
                float nz = rand();
                float body = lp(v, nz, 0.35f - t * 0.3f) * 0.45f * M.exp(-t * 5f);
                if (rand() > 0.995f) vPhase2[v] = 1f;
                vPhase2[v] *= 0.9985f;
                vPhase3[v] += (300f + 900f * (float) vPhase2[v]) * dt;
                return body + sin(vPhase3[v]) * 0.12f * (float) vPhase2[v];
            }
            case Sfx.CROAK: {
                if (t > 0.42f) return end(v);
                float f = 150f + 40f * M.sin(t * 9f);
                float w = tone(v, f, dt);
                float buzz = w > 0.3f ? 1f : (w < -0.3f ? -1f : w * 3f);
                float pulse = M.sin(t * 2f * M.PI * 26f) > -0.2f ? 1f : 0.15f;
                float gap = t > 0.17f && t < 0.24f ? 0f : 1f;
                return buzz * pulse * gap * 0.2f * env(t, 0.42f);
            }
            case Sfx.CLUCK: {
                if (t > 0.42f) return end(v);
                float lt = t % 0.14f;
                if (lt > 0.07f) return tone(v, 1, dt) * 0f;
                return tone(v, 950f - lt * 5000f, dt) * 0.22f * M.exp(-lt * 28f) + rand() * 0.04f * M.exp(-lt * 40f);
            }
            case Sfx.BARK: {
                if (t > 0.5f) return end(v);
                float lt = t % 0.27f;
                if (lt > 0.16f) return tone(v, 1, dt) * 0f;
                float f = 480f - lt * 1500f;
                float w = tone(v, f, dt);
                float raw = w * 0.6f + (w > 0 ? 0.2f : -0.2f) + rand() * 0.25f;
                return bp(v, 0, raw, 900f, 0.8f) * 0.5f * env(lt, 0.16f);
            }
            case Sfx.SQUEAK:
                if (t > 0.14f) return end(v);
                return tone(v, 1900f + t * 6000f, dt) * 0.15f * env(t, 0.14f);
            case Sfx.GHOST: {
                if (t > 1.1f) return end(v);
                float f = 260f + 70f * M.sin(t * 5f) + 12f * M.sin(t * 38f);
                float e = M.sin(M.PI * t / 1.1f);
                return (tone(v, f, dt) * 0.8f + rand() * 0.05f) * 0.2f * e * e;
            }
            case Sfx.CREAK: {
                if (t > 0.6f) return end(v);
                float f = 95f + 45f * M.sin(t * 7f);
                double p = vPhase[v] - Math.floor(vPhase[v]);
                tone(v, f, dt);
                float tick = (float) Math.exp(-p * 9.0);
                return bp(v, 0, tick, 700f, 0.5f) * 0.5f * env(t, 0.6f) * (0.7f + 0.3f * M.sin(t * 60f));
            }
            case Sfx.HISS:
                if (t > 0.55f) return end(v);
                return bp(v, 0, rand(), 3500f, 0.7f) * 0.2f * M.sin(M.PI * t / 0.55f);
            case Sfx.FLAP: {
                if (t > 0.5f) return end(v);
                float lt = t % 0.11f;
                return lp(v, rand(), 0.3f) * 0.3f * M.exp(-lt * 45f) * env(t, 0.5f);
            }
            case Sfx.FALL:
                if (t > 0.75f) return end(v);
                return tone(v, 820f * M.exp(-t * 2.6f), dt) * 0.25f * env(t, 0.75f);
            // ---------------------------------------------- power-ups
            case Sfx.BOX: {
                // cardboard pop and a sparkle
                if (t > 0.5f) return end(v);
                float pop = bp(v, 0, rand(), 650f, 0.5f) * 0.4f * M.exp(-t * 35f);
                float sp = 0;
                if (t > 0.03f) {
                    float lt = t - 0.03f;
                    vPhase2[v] += 1568f * dt;
                    vPhase3[v] += 2093f * dt;
                    sp = (sin(vPhase2[v]) * 0.5f + sin(vPhase3[v]) * (lt > 0.07f ? 0.5f : 0f)) * 0.16f * M.exp(-lt * 7f);
                }
                return pop + sp;
            }
            case Sfx.TICK:
                if (t > 0.015f) return end(v);
                return tone(v, 2400, dt) * 0.16f * M.exp(-t * 300f);
            case Sfx.GOT: {
                if (t > 0.7f) return end(v);
                float f = t < 0.08f ? 1318f : 1975f;
                return bell(v, f, t < 0.08f ? t : t - 0.08f, 5f, dt) * 0.25f;
            }
            case Sfx.TURBO: {
                if (t > 0.8f) return end(v);
                float fc = 400f + 2600f * Math.min(1f, t / 0.5f);
                float wh = bp(v, 0, rand(), fc, 0.5f) * 0.35f * M.sin(M.PI * Math.min(1f, t / 0.8f));
                float rise = tone(v, 300f + 900f * t, dt) * 0.08f * env(t, 0.8f);
                return wh + rise;
            }
            case Sfx.MISSILE: {
                // launch thump and a rocket hiss that fades away
                if (t > 1.1f) return end(v);
                float thump = tone(v, 110f - t * 90f, dt) * 0.4f * M.exp(-t * 20f);
                float fc = 900f + 1500f * M.exp(-t * 2f);
                float hiss = bp(v, 0, rand(), fc, 0.6f) * 0.35f * Math.min(1f, t / 0.03f) * M.exp(-t * 2.4f);
                return thump + hiss;
            }
            case Sfx.EXPLODE: {
                if (t > 1.8f) return end(v);
                vPhase2[v] += (58f * M.exp(-t * 1.4f) + 24f) * dt;
                float boom = sin(vPhase2[v]) * 0.6f * M.exp(-t * 3.2f);
                float k = Math.max(0.02f, 0.3f * M.exp(-t * 3f));
                float rum = lp(v, rand(), k) * 1.4f * M.exp(-t * 2.4f) * Math.min(1f, t / 0.004f);
                float crack = t < 0.45f && rand() > 0.985f ? rand() * 0.6f * M.exp(-t * 6f) : 0f;
                return boom + rum + crack;
            }
            case Sfx.DROP: {
                if (t > 0.6f) return end(v);
                vPhase2[v] += 912f * dt;
                vPhase3[v] += 1630f * dt;
                float metal = tone(v, 340, dt) * 0.3f * M.exp(-t * 10f) + sin(vPhase2[v]) * 0.18f * M.exp(-t * 18f)
                        + sin(vPhase3[v]) * 0.1f * M.exp(-t * 30f);
                return metal + lp(v, rand(), 0.2f) * 0.5f * M.exp(-t * 40f);
            }
            case Sfx.BEEP:
                if (t > 0.07f) return end(v);
                return tone(v, 2100, dt) * 0.18f * Math.min(1f, (0.07f - t) / 0.01f) * Math.min(1f, t / 0.003f);
            case Sfx.ZAP: {
                if (t > 2.0f) return end(v);
                float out = 0;
                if (t < 0.4f) {
                    // electric crackle and buzz
                    float buzzP = tone(v, 118f, dt);
                    float buzz = (buzzP > 0 ? 1f : -1f) * 0.12f + (rand() > 0.9f ? rand() * 0.6f : 0f);
                    out += (buzz + bp(v, 0, rand(), 3200f, 0.5f) * 0.3f) * (1f - t / 0.4f);
                }
                if (t > 0.18f) {
                    // thunder rumble
                    float lt = t - 0.18f;
                    vPhase2[v] += dt * 3f;
                    float mod = 0.6f + 0.4f * sin(vPhase2[v] * 1.7) * sin(vPhase2[v] * 0.6 + 0.3);
                    out += lp(v, rand(), 0.05f) * 1.5f * mod * Math.min(1f, lt / 0.05f) * M.exp(-lt * 1.8f);
                }
                return out;
            }
            case Sfx.OIL: {
                if (t > 0.45f) return end(v);
                float gl = tone(v, 300f * M.exp(-t * 5f) + 70f, dt) * 0.35f * M.exp(-t * 9f);
                return gl + lp(v, rand(), 0.15f) * 0.6f * M.exp(-t * 22f);
            }
            case Sfx.SLIP: {
                if (t > 0.5f) return end(v);
                float f = 1100f - 500f * t + rand() * 40f;
                return (tone(v, f, dt) * 0.12f + bp(v, 0, rand(), 1400f, 0.4f) * 0.08f) * M.sin(M.PI * t / 0.5f);
            }
            case Sfx.SHIELD: {
                // shimmering rising chord
                if (t > 0.7f) return end(v);
                float f = 520f + 380f * Math.min(1f, t / 0.25f);
                vPhase2[v] += f * 1.25f * dt;
                vPhase3[v] += f * 1.5f * dt;
                float trem = 0.75f + 0.25f * M.sin(t * 70f);
                return (tone(v, f, dt) + sin(vPhase2[v]) * 0.7f + sin(vPhase3[v]) * 0.5f) * 0.09f * trem * env(t, 0.7f);
            }
            case Sfx.MAGNET: {
                // warbling electric hum
                if (t > 0.9f) return end(v);
                float f = 140f + 30f * M.sin(t * 22f);
                float w = tone(v, f, dt);
                float buzz = w > 0 ? 1f : -1f;
                return bp(v, 0, buzz, 900f + 400f * M.sin(t * 9f), 0.4f) * 0.16f * M.sin(M.PI * t / 0.9f);
            }
            case Sfx.SPRING: {
                // boing: a falling then wobbling tone
                if (t > 0.6f) return end(v);
                float f = 180f + 260f * M.exp(-t * 6f) + 40f * M.sin(t * 60f) * M.exp(-t * 4f);
                return tone(v, f, dt) * 0.3f * env(t, 0.6f) + bp(v, 0, rand(), 600f, 0.5f) * 0.2f * M.exp(-t * 50f);
            }
            case Sfx.JAMMER: {
                // radio static with a sweeping whistle
                if (t > 1.0f) return end(v);
                float nz = rand();
                float stat = bp(v, 0, nz, 2400f, 0.9f) * (M.sin(t * 40f) > 0 ? 0.35f : 0.15f);
                float wh = tone(v, 1200f + 900f * M.sin(t * 13f), dt) * 0.08f;
                return (stat + wh) * M.sin(M.PI * t / 1.0f);
            }
            case Sfx.COIN: {
                if (t > 0.45f) return end(v);
                float f = t < 0.07f ? 1976f : 2637f;
                return bell(v, f, t < 0.07f ? t : t - 0.07f, 7f, dt) * 0.22f;
            }
            case Sfx.DEFLECT: {
                if (t > 0.35f) return end(v);
                return (bell(v, 1400f, t, 10f, dt) * 0.25f + bp(v, 0, rand(), 3000f, 0.6f) * 0.2f * M.exp(-t * 30f));
            }
            case Sfx.THUNDER: {
                if (t > 2.6f) return end(v);
                vPhase2[v] += dt * 2.2f;
                float mod = 0.55f + 0.45f * sin(vPhase2[v] * 1.3) * sin(vPhase2[v] * 0.7 + 0.5);
                float k = 0.04f + 0.1f * M.exp(-t * 3f);
                return lp(v, rand(), k) * 1.6f * mod * Math.min(1f, t / 0.08f) * M.exp(-t * 1.3f);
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
