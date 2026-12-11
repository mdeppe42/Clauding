package de.rccars.flitzer.core;

import java.util.Random;

/**
 * Procedural background music. A small band (drums, bass, chords, arpeggio, pad and a lead voice) plays
 * one tune per track theme and one for the menu; the melodies are composed from the chord progression
 * when a tune starts. Runs on the audio thread inside {@link Synth}.
 */
final class Music {
    static final int MENU = 0;
    static final int SONGS = 9;
    private static final int RATE = Synth.RATE;

    // ------------------------------------------------------------------ tables and helpers

    static final int TN = 4096;
    static final float[] SIN = new float[TN];

    static {
        for (int i = 0; i < TN; i++) SIN[i] = (float) Math.sin(i * Math.PI * 2 / TN);
    }

    static float sin(double phase) {
        return SIN[(int) ((phase - Math.floor(phase)) * TN) & (TN - 1)];
    }

    private static float blep(float t, float dt) {
        if (t < dt) {
            t /= dt;
            return t + t - t * t - 1f;
        }
        if (t > 1f - dt) {
            t = (t - 1f) / dt;
            return t * t + t + t + 1f;
        }
        return 0f;
    }

    /** Band limited saw wave, phase 0..1. */
    private static float saw(float t, float dt) {
        return 2f * t - 1f - blep(t, dt);
    }

    private static float pulse(float t, float dt, float w) {
        float t2 = t + w;
        if (t2 >= 1f) t2 -= 1f;
        return saw(t, dt) - saw(t2, dt);
    }

    static float midiHz(float m) {
        return 440f * (float) Math.pow(2, (m - 69) / 12.0);
    }

    // ------------------------------------------------------------------ instruments

    static final int KICK = 1, SNARE = 2, HAT = 3, OHAT = 4, CLAP = 5, SHAKER = 6, RIM = 7, TOM = 8, CLANK = 9, BRUSH = 10;
    static final int BASS = 20, SUB = 21, PLUCK = 22, BANJO = 23, HARPSI = 24, ORGAN = 25, EPIANO = 26, MARIMBA = 27,
            PAD = 28, LEAD = 29, FLUTE = 30, THEREMIN = 31, FIDDLE = 32, BELL = 33, WHISTLE = 34, POWER = 35;

    // chord qualities (semitones above the root)
    static final int[][] QUAL = {
            {0, 4, 7},          // 0 major
            {0, 3, 7},          // 1 minor
            {0, 4, 7, 10},      // 2 dominant 7
            {0, 4, 7, 11},      // 3 major 7
            {0, 3, 7, 10},      // 4 minor 7
            {0, 3, 6},          // 5 diminished
            {0, 7, 12},         // 6 power chord
    };
    static final int MAJ = 0, MIN = 1, DOM7 = 2, MAJ7 = 3, MIN7 = 4, DIM = 5, POW = 6;
    static final int[] MAJOR = {0, 2, 4, 5, 7, 9, 11}, MINOR = {0, 2, 3, 5, 7, 8, 10}, HARM = {0, 2, 3, 5, 7, 8, 11};

    /** A tune: tempo, key, chords and the patterns each player follows. */
    static final class Song {
        float bpm = 120, swing;
        int steps = 16;
        int key = 60;
        int[] scale = MAJOR;
        int[] chords; // 16 bars: root (semitones above the key) and quality, pairs
        String kick, snare, hat, ohat, perc, fill;
        int snareInst = SNARE, hatInst = HAT, percInst = RIM;
        String bass;
        int bassInst = BASS, bassOct = 2;
        String comp;
        int compInst = ORGAN, compOct = 4;
        float compVel = 0.5f;
        boolean compPower;
        String arp;
        int arpInst = PLUCK, arpOct = 4;
        float arpVel = 0.45f;
        int padInst;
        int padOct = 4;
        float padVel = 0.3f;
        int leadInst = LEAD, leadOct = 5;
        float leadVel = 0.55f;
        String[] rhythms;
        int[] form; // rhythm per bar
        long seed;
        float drumVel = 0.8f;
    }

    private static int[] chords(int... c) {
        return c;
    }

    static Song song(int id) {
        Song s = new Song();
        switch (id) {
            case 1: // pond: lazy, swinging, marimba and plucked guitar
                s.bpm = 96;
                s.swing = 0.17f;
                s.key = 53; // F
                s.chords = chords(0, MAJ7, 9, MIN7, 2, MIN7, 7, DOM7, 0, MAJ7, 9, MIN7, 2, MIN7, 7, DOM7,
                        5, MAJ7, 7, DOM7, 9, MIN7, 2, MIN7, 2, MIN7, 7, DOM7, 0, MAJ7, 7, DOM7);
                s.kick = "x.......x.x.....";
                s.snare = "....x.......x...";
                s.snareInst = RIM;
                s.hat = "x.xxx.xxx.xxx.xx";
                s.hatInst = SHAKER;
                s.bass = "R.....R.F.....F.";
                s.bassInst = SUB;
                s.arp = "0.1.2.3.2.1.0.1.";
                s.arpInst = PLUCK;
                s.arpOct = 4;
                s.arpVel = 0.4f;
                s.padInst = PAD;
                s.padVel = 0.16f;
                s.leadInst = MARIMBA;
                s.leadOct = 5;
                s.leadVel = 0.6f;
                s.rhythms = new String[]{"x.x.x...x-x.....", "x...x.x.x-------", "..x.x.x.x.x.x...", "x-----x-x-------",
                        "x.x...x.x.x.x...", "x-x-x-x-x-------"};
                s.form = new int[]{0, 1, 0, 3, 0, 1, 2, 3, 4, 1, 4, 5, 0, 1, 2, 3};
                s.seed = 11;
                break;
            case 2: // building site: driving rock with power chords and anvil clanks
                s.bpm = 138;
                s.key = 52; // E minor
                s.scale = MINOR;
                s.chords = chords(0, MIN, 0, MIN, 8, MAJ, 10, MAJ, 0, MIN, 0, MIN, 8, MAJ, 7, DOM7,
                        5, MIN, 5, MIN, 0, MIN, 0, MIN, 8, MAJ, 10, MAJ, 7, DOM7, 7, DOM7);
                s.kick = "x.....x.x.x.....";
                s.snare = "....X.......X...";
                s.fill = "....X...X.XXXXXX";
                s.hat = "x.x.x.x.x.x.x.x.";
                s.perc = "x.......x..x....";
                s.percInst = CLANK;
                s.bass = "R.R.R.R.R.R.F.r.";
                s.bassInst = BASS;
                s.comp = "X-----x---x-x---";
                s.compInst = POWER;
                s.compOct = 3;
                s.compPower = true;
                s.compVel = 0.55f;
                s.leadInst = LEAD;
                s.leadOct = 5;
                s.leadVel = 0.42f;
                s.rhythms = new String[]{"x.x.x-x.x---x.x.", "x-x-x-x-x---....", "x.xx.xx.x.x.x---", "x-------x-x-x---",
                        "x---x---x-x-x-x-", "x.x.x.x.x-------"};
                s.form = new int[]{0, 1, 0, 3, 0, 1, 2, 3, 4, 5, 4, 1, 0, 1, 2, 3};
                s.seed = 23;
                break;
            case 3: // farm: bluegrass with banjo rolls and fiddle
                s.bpm = 150;
                s.key = 55; // G
                s.chords = chords(0, MAJ, 0, MAJ, 5, MAJ, 0, MAJ, 0, MAJ, 0, MAJ, 7, MAJ, 7, MAJ,
                        5, MAJ, 5, MAJ, 0, MAJ, 0, MAJ, 7, MAJ, 7, MAJ, 0, MAJ, 0, MAJ);
                s.kick = "x.......x.......";
                s.snare = "....x.......x...";
                s.snareInst = BRUSH;
                s.hat = "..x...x...x...x.";
                s.hatInst = SHAKER;
                s.bass = "R.......F.......";
                s.bassInst = SUB;
                s.arp = "0120412041204120";
                s.arpInst = BANJO;
                s.arpOct = 4;
                s.arpVel = 0.34f;
                s.leadInst = FIDDLE;
                s.leadOct = 5;
                s.leadVel = 0.42f;
                s.rhythms = new String[]{"x-x-x-x-x---x-x-", "x---x-x-x-------", "x-x-x-x-x-x-x-x-", "x-------x-------",
                        "x.x.x-x-x-x-x---"};
                s.form = new int[]{0, 1, 0, 3, 0, 1, 2, 3, 4, 1, 4, 3, 0, 1, 2, 3};
                s.seed = 37;
                break;
            case 4: // backyard: sunny surf pop
                s.bpm = 120;
                s.swing = 0.08f;
                s.key = 57; // A
                s.chords = chords(0, MAJ, 9, MIN, 5, MAJ, 7, MAJ, 0, MAJ, 9, MIN, 5, MAJ, 7, MAJ,
                        5, MAJ, 7, MAJ, 4, MIN, 9, MIN, 5, MAJ, 7, MAJ, 0, MAJ, 7, MAJ);
                s.kick = "x.....x...x.....";
                s.snare = "....x.......x...";
                s.snareInst = CLAP;
                s.hat = "x.x.x.x.x.x.x.x.";
                s.ohat = "......x.......x.";
                s.bass = "R.RR..R.R.RR..F.";
                s.bassInst = BASS;
                s.comp = "..x...x...x...x.";
                s.compInst = ORGAN;
                s.compVel = 0.32f;
                s.arp = "0.2.1.2.0.2.1.2.";
                s.arpInst = PLUCK;
                s.arpOct = 4;
                s.arpVel = 0.26f;
                s.leadInst = WHISTLE;
                s.leadOct = 6;
                s.leadVel = 0.36f;
                s.rhythms = new String[]{"x.x.x-x.x-x.....", "x-x-x---x-------", "..x.x.x.x-x-x...", "x-------x---x---",
                        "x---x.x.x---x.x.", "x.x.x.x.x-------"};
                s.form = new int[]{0, 1, 0, 3, 0, 1, 2, 3, 4, 5, 4, 3, 0, 1, 2, 3};
                s.seed = 41;
                break;
            case 5: // mini golf: bossa nova lounge
                s.bpm = 104;
                s.key = 60; // C
                s.chords = chords(0, MAJ7, 0, MAJ7, 2, MIN7, 7, DOM7, 4, MIN7, 9, DOM7, 2, MIN7, 7, DOM7,
                        5, MAJ7, 5, MIN7, 4, MIN7, 9, DOM7, 2, MIN7, 7, DOM7, 0, MAJ7, 7, DOM7);
                s.kick = "x..x....x..x....";
                s.snare = "x..x..x...x..x..";
                s.snareInst = RIM;
                s.hat = "xxxxxxxxxxxxxxxx";
                s.hatInst = SHAKER;
                s.bass = "R..F....R..F....";
                s.bassInst = SUB;
                s.comp = "x.x..x.x..x..x..";
                s.compInst = EPIANO;
                s.compVel = 0.33f;
                s.leadInst = FLUTE;
                s.leadOct = 5;
                s.leadVel = 0.48f;
                s.rhythms = new String[]{"x-----x-x---x---", "x---x---x-------", "..x-x-x-x-x-x---", "x-------x-------",
                        "x.x-x.x-x-------"};
                s.form = new int[]{0, 1, 0, 3, 2, 1, 4, 3, 0, 1, 0, 3, 2, 1, 4, 3};
                s.seed = 53;
                s.drumVel = 0.6f;
                break;
            case 6: // haunted cemetery: spooky waltz with harpsichord, organ and a theremin
                s.bpm = 96;
                s.steps = 12;
                s.key = 50; // D minor
                s.scale = HARM;
                s.chords = chords(0, MIN, 0, MIN, 5, MIN, 7, DOM7, 0, MIN, 10, MAJ, 5, MIN, 7, DOM7,
                        10, MAJ, 5, MIN, 0, MIN, 7, DOM7, 5, MIN, 0, MIN, 7, DOM7, 0, MIN);
                s.kick = "x...........";
                s.perc = "......o.....";
                s.percInst = TOM;
                s.bass = "R...........";
                s.bassInst = SUB;
                s.bassOct = 2;
                s.comp = "....x...x...";
                s.compInst = HARPSI;
                s.compVel = 0.24f;
                s.padInst = ORGAN;
                s.padOct = 3;
                s.padVel = 0.11f;
                s.leadInst = THEREMIN;
                s.leadOct = 5;
                s.leadVel = 0.36f;
                s.rhythms = new String[]{"x-----x-----", "x-----------", "x---x---x---", "x-x-x-x-----", "x-----x---x-"};
                s.form = new int[]{0, 1, 2, 1, 0, 1, 3, 1, 4, 1, 2, 1, 0, 1, 3, 1};
                s.seed = 66;
                s.drumVel = 0.7f;
                break;
            case 7: // race circuit: fast synth rock with a pumping bass and a soaring lead
                s.bpm = 146;
                s.key = 57; // A minor
                s.scale = MINOR;
                s.chords = chords(0, MIN, 0, MIN, 8, MAJ, 10, MAJ, 5, MIN, 5, MIN, 7, MAJ, 7, DOM7,
                        0, MIN, 3, MAJ, 10, MAJ, 5, MIN, 8, MAJ, 10, MAJ, 7, DOM7, 7, DOM7);
                s.kick = "x...x...x...x...";
                s.snare = "....X.......X...";
                s.fill = "....X...X.X.XXXX";
                s.hat = "xxxxxxxxxxxxxxxx";
                s.ohat = "..x...x...x...x.";
                s.bass = "RrRrRrRrRrRrRrFr";
                s.bassInst = BASS;
                s.comp = "x--x--x---x-x---";
                s.compInst = POWER;
                s.compOct = 3;
                s.compPower = true;
                s.compVel = 0.4f;
                s.arp = "0.1.2.1.0.1.2.3.";
                s.arpInst = PLUCK;
                s.arpOct = 5;
                s.arpVel = 0.22f;
                s.leadInst = LEAD;
                s.leadOct = 5;
                s.leadVel = 0.44f;
                s.rhythms = new String[]{"x-x-x-x-x---x-x-", "x-------x-x-x---", "x.x.x.x.x.x.x---", "x---x---x-------",
                        "x-x-x.x.x-x-x-x-", "x-----x-x-------"};
                s.form = new int[]{0, 1, 0, 3, 0, 1, 2, 3, 4, 5, 4, 1, 0, 1, 2, 3};
                s.seed = 71;
                break;
            case 8: // jump arena: stomping big-beat with claps, clanks and a whistle hook
                s.bpm = 132;
                s.swing = 0.06f;
                s.key = 50; // D
                s.scale = MINOR;
                s.chords = chords(0, MIN7, 0, MIN7, 5, DOM7, 5, DOM7, 0, MIN7, 0, MIN7, 7, MIN7, 10, MAJ,
                        3, MAJ, 3, MAJ, 5, DOM7, 5, DOM7, 0, MIN7, 10, MAJ, 7, DOM7, 7, DOM7);
                s.kick = "x..x..x...x..x..";
                s.snare = "....x.......x...";
                s.snareInst = CLAP;
                s.fill = "....x...x.x.xxxx";
                s.hat = "..x...x...x...x.";
                s.perc = "x.......x..x..x.";
                s.percInst = CLANK;
                s.bass = "R..R..R.r.R..F..";
                s.bassInst = SUB;
                s.bassOct = 2;
                s.comp = "..x-..x-..x-..xx";
                s.compInst = ORGAN;
                s.compVel = 0.26f;
                s.leadInst = WHISTLE;
                s.leadOct = 6;
                s.leadVel = 0.34f;
                s.rhythms = new String[]{"x.x.x-x.x---....", "x---x-x-x-------", "x.xx.xx.x.x.x---", "x-------x-x-x---",
                        "..x.x.x-x-x.....", "x-x-x---x-------"};
                s.form = new int[]{0, 1, 0, 3, 0, 1, 2, 3, 4, 5, 4, 3, 0, 1, 2, 3};
                s.seed = 83;
                break;
            default: // menu: upbeat pop rock
                s.bpm = 126;
                s.key = 62; // D
                s.chords = chords(0, MAJ, 7, MAJ, 9, MIN, 5, MAJ, 0, MAJ, 7, MAJ, 9, MIN, 5, MAJ,
                        5, MAJ, 0, MAJ, 7, MAJ, 9, MIN, 5, MAJ, 0, MAJ, 2, MIN, 7, MAJ);
                s.kick = "x...x...x...x...";
                s.snare = "....x.......x...";
                s.fill = "....x.......x.xx";
                s.hat = "..x...x...x...x.";
                s.bass = "R.Rr.RR.R.Rr.RF.";
                s.bassInst = BASS;
                s.comp = "..x-..x-..x-..x-";
                s.compInst = ORGAN;
                s.compVel = 0.3f;
                s.leadInst = LEAD;
                s.leadOct = 5;
                s.leadVel = 0.4f;
                s.rhythms = new String[]{"x.x.x-x.x---....", "x-x-x-x-x-------", "x.x.x.x.x.x.x---", "x-------x---x---",
                        "..x.x.x-x-x.....", "x-x-x---x-------"};
                s.form = new int[]{0, 1, 0, 3, 0, 1, 2, 3, 4, 5, 4, 3, 0, 1, 2, 3};
                s.seed = 7;
                break;
        }
        return s;
    }

    // ------------------------------------------------------------------ voices

    private static final int MAXV = 28;
    private final int[] vInst = new int[MAXV];
    private final float[] vFreq = new float[MAXV], vVel = new float[MAXV], vTarget = new float[MAXV];
    private final double[] vPh = new double[MAXV], vPh2 = new double[MAXV];
    private final int[] vAge = new int[MAXV], vGate = new int[MAXV], vKs = new int[MAXV];
    private final float[] vEnv = new float[MAXV], vLow = new float[MAXV], vBand = new float[MAXV], vLp = new float[MAXV];
    private final boolean[] vRel = new boolean[MAXV];
    private int theremin = -1;

    private static final int KSN = 12, KSL = 700;
    private final float[][] ks = new float[KSN][KSL];
    private final int[] ksLen = new int[KSN], ksPos = new int[KSN];
    private final int[] ksOwner = new int[KSN];
    private final float[] ksDecay = new float[KSN];

    private int noise = 99991;

    private float rnd() {
        noise = noise * 1103515245 + 12345;
        return ((noise >> 9) & 0xFFFF) / 32768f - 1f;
    }

    private int alloc() {
        int best = 0, oldest = -1;
        for (int i = 0; i < MAXV; i++) {
            if (vInst[i] == 0) return i;
            int age = vAge[i] + (vRel[i] ? 1000000 : 0);
            if (age > oldest) {
                oldest = age;
                best = i;
            }
        }
        freeVoice(best);
        return best;
    }

    private void freeVoice(int v) {
        if (vKs[v] >= 0) ksOwner[vKs[v]] = -1;
        vKs[v] = -1;
        if (theremin == v) theremin = -1;
        vInst[v] = 0;
    }

    private void noteOn(int inst, float midi, float vel, int gateSamples) {
        if (inst == 0 || vel <= 0) return;
        float f = midiHz(midi);
        if (inst == THEREMIN && theremin >= 0 && vInst[theremin] == THEREMIN) {
            // one gliding voice
            int v = theremin;
            vTarget[v] = f;
            vGate[v] = vAge[v] + gateSamples;
            vRel[v] = false;
            vVel[v] = vel;
            return;
        }
        int v = alloc();
        vInst[v] = inst;
        vFreq[v] = inst == WHISTLE ? f * 0.94f : f;
        vTarget[v] = f;
        vVel[v] = vel;
        vPh[v] = 0;
        vPh2[v] = 0;
        vAge[v] = 0;
        vGate[v] = gateSamples;
        vEnv[v] = 0;
        vLow[v] = vBand[v] = vLp[v] = 0;
        vRel[v] = false;
        vKs[v] = -1;
        if (inst == THEREMIN) theremin = v;
        if (inst == PLUCK || inst == BANJO || inst == HARPSI || inst == POWER) {
            int k = -1;
            for (int i = 0; i < KSN; i++) {
                if (ksOwner[i] < 0) {
                    k = i;
                    break;
                }
            }
            if (k < 0) {
                k = noise & 0x7FFFFFFF;
                k %= KSN;
                int owner = ksOwner[k];
                if (owner >= 0) {
                    vKs[owner] = -1;
                    vInst[owner] = 0;
                }
            }
            ksOwner[k] = v;
            vKs[v] = k;
            int len = M.clamp(Math.round(RATE / f), 4, KSL - 1);
            ksLen[k] = len;
            ksPos[k] = 0;
            float bright = inst == PLUCK ? 0.45f : (inst == POWER ? 0.7f : (inst == HARPSI ? 0.68f : 0.85f));
            ksDecay[k] = inst == BANJO ? 0.992f : (inst == HARPSI ? 0.994f : (inst == POWER ? 0.9985f : 0.996f));
            float lp = 0;
            float[] b = ks[k];
            for (int i = 0; i < len; i++) {
                lp += (rnd() - lp) * bright;
                b[i] = lp;
            }
        }
    }

    // ------------------------------------------------------------------ sequencer

    private Song song;
    private int songId = -1;
    private volatile int wantId = -1;
    private float fade = 0f;
    private int bar, step;
    private double sampleInStep, stepLen;
    private boolean firstPass;
    private int[][] melody; // [bar][step]: midi note, -1 rest, -2 hold
    private int[] mGate;   // scratch

    /** Selects the tune (or -1 for silence); switches with a short fade. */
    void request(int id) {
        wantId = id;
    }

    private void start(int id) {
        songId = id;
        for (int v = 0; v < MAXV; v++) if (vInst[v] != 0) freeVoice(v);
        if (id < 0) {
            song = null;
            return;
        }
        song = song(id);
        stepLen = RATE * 60.0 / song.bpm / 4.0;
        bar = 0;
        step = 0;
        sampleInStep = stepLen; // trigger the first step right away
        firstPass = true;
        compose();
    }

    private int pcs(int bar, int[] out) {
        int root = song.chords[(bar % 16) * 2], q = song.chords[(bar % 16) * 2 + 1];
        int[] iv = QUAL[q];
        for (int i = 0; i < iv.length; i++) out[i] = (root + iv[i]) % 12;
        return iv.length;
    }

    private int noteOfDegree(int deg) {
        int[] sc = song.scale;
        int o = deg >= 0 ? deg / 7 : -((6 - deg) / 7);
        int d = deg - o * 7;
        return song.key + (song.leadOct - 4) * 12 + o * 12 + sc[d];
    }

    private boolean inChord(int midi, int[] pc, int n) {
        int p = ((midi - song.key) % 12 + 12) % 12;
        for (int i = 0; i < n; i++) if (pc[i] == p) return true;
        return false;
    }

    private boolean clashes(int midi, int[] pc, int n) {
        int p = ((midi - song.key) % 12 + 12) % 12;
        for (int i = 0; i < n; i++) {
            int d = Math.abs(pc[i] - p);
            if (d == 1 || d == 11) return true;
        }
        return false;
    }

    private int nearestChordDegree(int deg, int[] pc, int n) {
        for (int k = 0; k <= 4; k++) {
            if (inChord(noteOfDegree(deg - k), pc, n)) return deg - k;
            if (inChord(noteOfDegree(deg + k), pc, n)) return deg + k;
        }
        return deg;
    }

    /** Writes the lead melody for the 16 bars from the rhythms, the chords and a seeded dice. */
    private void compose() {
        Random r = new Random(song.seed);
        int steps = song.steps;
        melody = new int[16][steps];
        mGate = new int[steps];
        int[] pc = new int[4];
        int[][] contour = new int[song.rhythms.length][];
        int deg = 2 + r.nextInt(3);
        for (int b = 0; b < 16; b++) {
            int ri = song.form[b];
            String rh = song.rhythms[ri];
            int n = pcs(b, pc);
            int[] row = melody[b];
            boolean cadence = b == 7 || b == 15;
            boolean reuse = contour[ri] != null && !cadence;
            int[] cont = reuse ? contour[ri] : new int[steps];
            int start = nearestChordDegree(deg, pc, n);
            int k = 0;
            int prev = start;
            for (int s = 0; s < steps; s++) {
                char ch = s < rh.length() ? rh.charAt(s) : '.';
                if (ch == 'x') {
                    int d;
                    if (k == 0) d = start;
                    else if (reuse) d = start + cont[s];
                    else {
                        int move = r.nextInt(10);
                        int delta = move < 4 ? 1 : (move < 8 ? -1 : (move < 9 ? 2 : -2));
                        if (prev > 6) delta = -Math.abs(delta);
                        if (prev < 0) delta = Math.abs(delta);
                        d = prev + delta;
                    }
                    boolean strong = s % 4 == 0;
                    int len = 1;
                    while (s + len < steps && s + len < rh.length() && rh.charAt(s + len) == '-') len++;
                    if (strong || len >= 3) d = nearestChordDegree(d, pc, n);
                    if (cadence && s >= steps / 2) {
                        // end the phrase on the root
                        int target = d;
                        for (int q = 0; q <= 4; q++) {
                            int m1 = noteOfDegree(d - q), m2 = noteOfDegree(d + q);
                            if (((m1 - song.key) % 12 + 12) % 12 == pc[0]) {
                                target = d - q;
                                break;
                            }
                            if (((m2 - song.key) % 12 + 12) % 12 == pc[0]) {
                                target = d + q;
                                break;
                            }
                        }
                        d = target;
                    }
                    int midi = noteOfDegree(d);
                    if (len >= 2 && clashes(midi, pc, n) && !inChord(midi, pc, n)) {
                        d = nearestChordDegree(d, pc, n);
                        midi = noteOfDegree(d);
                    }
                    if (!reuse) cont[s] = d - start;
                    row[s] = midi;
                    prev = d;
                    k++;
                } else if (ch == '-') {
                    row[s] = k > 0 ? -2 : -1;
                } else {
                    row[s] = -1;
                }
            }
            if (!reuse) contour[ri] = cont;
            deg = prev;
        }
    }

    private static int gateLen(String p, int s, int steps) {
        int len = 1;
        while (s + len < steps && s + len < p.length() && p.charAt(s + len) == '-') len++;
        return len;
    }

    private void doStep() {
        Song so = song;
        int steps = so.steps;
        int b = bar % 16;
        int root = so.chords[b * 2], q = so.chords[b * 2 + 1];
        int[] iv = QUAL[so.compPower ? POW : q];
        int[] ivFull = QUAL[q];
        int s = step;
        int sl = (int) stepLen;
        float dv = so.drumVel;
        boolean fillBar = so.fill != null && b % 8 == 7;
        // drums
        hit(so.kick, s, KICK, 0.95f * dv);
        hit(fillBar ? so.fill : so.snare, s, so.snareInst, 0.75f * dv);
        hit(so.hat, s, so.hatInst, 0.4f * dv);
        hit(so.ohat, s, OHAT, 0.35f * dv);
        hit(so.perc, s, so.percInst, 0.5f * dv);
        // bass
        if (so.bass != null && s < so.bass.length()) {
            char c = so.bass.charAt(s);
            int n = so.key + root - 12 * (4 - so.bassOct);
            int off = -1;
            switch (c) {
                case 'R':
                    off = 0;
                    break;
                case 'r':
                    off = 12;
                    break;
                case 'F':
                    off = 7;
                    break;
                case 'T':
                    off = ivFull[1];
                    break;
                case 'S':
                    off = ivFull.length > 3 ? ivFull[3] : 10;
                    break;
                default:
                    break;
            }
            if (off >= 0) noteOn(so.bassInst, n + off, 0.6f, sl * gateLen(so.bass, s, steps) - sl / 4);
        }
        // chords
        if (so.comp != null && s < so.comp.length()) {
            char c = so.comp.charAt(s);
            if (c == 'x' || c == 'X') {
                int base = so.key + root - 12 * (4 - so.compOct);
                int g = sl * gateLen(so.comp, s, steps) - sl / 3;
                float vel = so.compVel * (c == 'X' ? 1.2f : 1f);
                for (int i = 0; i < iv.length; i++) {
                    int n = base + iv[i];
                    // keep the voicing compact
                    if (!so.compPower && n > so.key + 12 * (so.compOct - 4) + 14) n -= 12;
                    noteOn(so.compInst, n, vel, g);
                }
            }
        }
        // arpeggio
        if (so.arp != null && s < so.arp.length()) {
            char c = so.arp.charAt(s);
            if (c >= '0' && c <= '9') {
                int k = c - '0';
                int n = so.key + root - 12 * (4 - so.arpOct) + ivFull[k % ivFull.length] + 12 * (k / ivFull.length);
                noteOn(so.arpInst, n, so.arpVel, sl * 3);
            }
        }
        // pad
        if (so.padInst != 0 && s == 0) {
            int base = so.key + root - 12 * (4 - so.padOct);
            for (int i = 0; i < ivFull.length && i < 3; i++) noteOn(so.padInst, base + ivFull[i], so.padVel, sl * steps - sl / 2);
        }
        // melody
        boolean leadOn = !(firstPass && bar < 4);
        if (leadOn && melody != null) {
            int m = melody[b][s];
            if (m >= 0) {
                int len = 1;
                while (s + len < steps && melody[b][s + len] == -2) len++;
                noteOn(so.leadInst, m, so.leadVel, sl * len - sl / 5);
            }
        }
    }

    private void hit(String p, int s, int inst, float vel) {
        if (p == null || s >= p.length()) return;
        char c = p.charAt(s);
        if (c == 'x') noteOn(inst, 60, vel, 0);
        else if (c == 'X') noteOn(inst, 60, vel * 1.25f, 0);
        else if (c == 'o') noteOn(inst, 60, vel * 0.45f, 0);
    }

    // ------------------------------------------------------------------ rendering

    /** One mono sample of the music. */
    float next() {
        if (wantId != songId) {
            fade -= 1f / (RATE * 0.5f);
            if (fade <= 0 || song == null) {
                fade = 0;
                start(wantId);
            }
        } else if (fade < 1f) {
            fade = Math.min(1f, fade + 1f / (RATE * 0.3f));
        }
        if (song == null) return 0f;
        sampleInStep += 1;
        double len = stepLen * (step % 2 == 0 ? 1 + song.swing : 1 - song.swing);
        if (sampleInStep >= len) {
            sampleInStep -= len;
            if (sampleInStep > len) sampleInStep = 0;
            doStep();
            step++;
            if (step >= song.steps) {
                step = 0;
                bar++;
                if (bar >= 16) {
                    bar = 0;
                    firstPass = false;
                }
            }
        }
        float out = 0;
        for (int v = 0; v < MAXV; v++) {
            if (vInst[v] == 0) continue;
            out += voice(v);
        }
        return out * fade;
    }

    private float env(int v, float a, float d, float s, float r) {
        int age = vAge[v];
        if (!vRel[v] && age >= vGate[v]) vRel[v] = true;
        float e = vEnv[v];
        if (vRel[v]) {
            e -= e * (1f / (r * RATE)) * 5f;
            if (e < 0.0005f) {
                freeVoice(v);
                return 0;
            }
        } else if (age < a * RATE) {
            e = Math.min(1f, age / (a * RATE));
        } else {
            e += (s - e) * (5f / (d * RATE));
        }
        vEnv[v] = e;
        return e;
    }

    private float voice(int v) {
        int inst = vInst[v];
        int age = vAge[v]++;
        float t = age / (float) RATE;
        float vel = vVel[v];
        float f = vFreq[v];
        float x;
        switch (inst) {
            // ------------------------------------------------ drums
            case KICK: {
                if (t > 0.45f) return end(v);
                float fr = 46f + 120f * M.exp(-t * 32f);
                vPh[v] += fr / RATE;
                x = sin(vPh[v]) * M.exp(-t * 8f) + rnd() * 0.25f * M.exp(-t * 300f);
                return x * vel * 0.9f;
            }
            case SNARE: {
                if (t > 0.3f) return end(v);
                vPh[v] += 190f / RATE;
                float n = rnd();
                vLp[v] += (n - vLp[v]) * 0.5f;
                x = sin(vPh[v]) * 0.45f * M.exp(-t * 22f) + (n - vLp[v] * 0.6f) * 0.55f * M.exp(-t * 15f);
                return x * vel * 0.7f;
            }
            case HAT:
            case OHAT: {
                float dec = inst == HAT ? 70f : 11f;
                if (t > (inst == HAT ? 0.08f : 0.4f)) return end(v);
                float n = rnd();
                float hp = n - vLp[v];
                vLp[v] = n;
                x = (hp - vLow[v]) * 0.5f;
                vLow[v] = hp;
                return x * M.exp(-t * dec) * vel * 0.5f;
            }
            case SHAKER: {
                if (t > 0.09f) return end(v);
                float n = rnd();
                float hp = n - vLp[v];
                vLp[v] = n;
                float e = Math.min(1f, t / 0.012f) * M.exp(-t * 45f);
                return hp * e * vel * 0.22f;
            }
            case CLAP: {
                if (t > 0.3f) return end(v);
                float n = rnd();
                vLow[v] += vBand[v] * 0.5f;
                float hi = n - vLow[v] - vBand[v] * 0.6f;
                vBand[v] += hi * 0.5f;
                float tt = t < 0.03f ? t % 0.01f : t - 0.02f;
                return vBand[v] * M.exp(-tt * (t < 0.03f ? 200f : 18f)) * vel * 0.6f;
            }
            case BRUSH: {
                if (t > 0.25f) return end(v);
                float n = rnd();
                vLp[v] += (n - vLp[v]) * 0.3f;
                float e = Math.min(1f, t / 0.03f) * M.exp(-t * 12f);
                return (n - vLp[v]) * e * vel * 0.35f;
            }
            case RIM: {
                if (t > 0.07f) return end(v);
                vPh[v] += 1650f / RATE;
                vPh2[v] += 430f / RATE;
                return (sin(vPh[v]) * M.exp(-t * 110f) + sin(vPh2[v]) * 0.6f * M.exp(-t * 60f)) * vel * 0.45f;
            }
            case TOM: {
                if (t > 0.6f) return end(v);
                vPh[v] += (78f + 40f * M.exp(-t * 12f)) / RATE;
                return sin(vPh[v]) * M.exp(-t * 6f) * vel * 0.7f;
            }
            case CLANK: {
                // a hammer on steel
                if (t > 0.5f) return end(v);
                vPh[v] += 1320f / RATE;
                vPh2[v] += 2010f / RATE;
                float p3 = sin(vPh[v] * 2.37);
                return (sin(vPh[v]) * 0.5f + sin(vPh2[v]) * 0.35f + p3 * 0.2f) * M.exp(-t * 11f) * vel * 0.28f
                        + rnd() * M.exp(-t * 200f) * 0.2f * vel;
            }
            // ------------------------------------------------ tones
            case BASS: {
                float e = env(v, 0.004f, 0.25f, 0.75f, 0.06f);
                if (vInst[v] == 0) return 0;
                float dt = f / RATE;
                vPh[v] += dt;
                if (vPh[v] >= 1) vPh[v] -= 1;
                float ph = (float) vPh[v];
                float raw = saw(ph, dt) * 0.6f + pulse(ph, dt, 0.5f) * 0.4f;
                float fc = 160f + 1300f * M.exp(-t * 14f);
                float ff = Math.min(0.9f, 6.28f * fc / RATE);
                vLow[v] += ff * vBand[v];
                float hi = raw - vLow[v] - 0.9f * vBand[v];
                vBand[v] += ff * hi;
                return vLow[v] * e * vel * 0.55f;
            }
            case SUB: {
                float e = env(v, 0.003f, 0.35f, 0.45f, 0.08f);
                if (vInst[v] == 0) return 0;
                vPh[v] += f / RATE;
                x = sin(vPh[v]) + 0.28f * sin(vPh[v] * 2) + 0.1f * sin(vPh[v] * 3);
                return (x * e + rnd() * 0.12f * M.exp(-t * 180f)) * vel * 0.6f;
            }
            case PLUCK:
            case BANJO:
            case HARPSI:
            case POWER: {
                int k = vKs[v];
                if (k < 0) return end(v);
                if (vRel[v] || age >= vGate[v] + RATE / 20) {
                    if (!vRel[v]) {
                        vRel[v] = true;
                        vEnv[v] = 1f;
                    }
                    vEnv[v] *= inst == POWER ? 0.9993f : 0.9997f;
                    if (vEnv[v] < 0.01f) return end(v);
                } else {
                    vEnv[v] = 1f;
                }
                if (t > 3f) return end(v);
                float[] b = ks[k];
                int len = ksLen[k], p = ksPos[k];
                int p1 = p + 1 >= len ? 0 : p + 1;
                float out = b[p];
                b[p] = (out + b[p1]) * 0.5f * ksDecay[k];
                ksPos[k] = p1;
                if (inst == POWER) {
                    float d = out * 4f;
                    out = d / (1f + Math.abs(d)) * 0.5f;
                }
                if (inst == BANJO) out *= 1f + 0.3f * M.exp(-t * 30f);
                return out * vEnv[v] * vel * (inst == HARPSI ? 0.6f : 0.75f);
            }
            case ORGAN: {
                float e = env(v, 0.01f, 0.1f, 1f, 0.08f);
                if (vInst[v] == 0) return 0;
                float vib = 1f + 0.004f * sin(t * 6.2f);
                vPh[v] += f * vib / RATE;
                double p = vPh[v];
                x = sin(p) * 0.55f + sin(p * 2) * 0.35f + sin(p * 3) * 0.22f + sin(p * 4) * 0.12f;
                return x * e * vel * 0.4f;
            }
            case EPIANO: {
                float e = env(v, 0.003f, 0.9f, 0.25f, 0.2f);
                if (vInst[v] == 0) return 0;
                vPh[v] += f / RATE;
                vPh2[v] += f / RATE;
                float idx = 1.8f * M.exp(-t * 5f) + 0.25f;
                x = sin(vPh[v] + sin(vPh2[v]) * idx * 0.16f) + 0.15f * sin(vPh[v] * 2);
                return x * e * vel * 0.5f;
            }
            case MARIMBA: {
                if (t > 1.6f) return end(v);
                vPh[v] += f / RATE;
                x = sin(vPh[v]) * M.exp(-t * 6f) + 0.35f * sin(vPh[v] * 3.93) * M.exp(-t * 22f)
                        + 0.12f * sin(vPh[v] * 9.2) * M.exp(-t * 60f);
                float a = Math.min(1f, t / 0.002f);
                return x * a * vel * 0.6f;
            }
            case BELL: {
                if (t > 2.5f) return end(v);
                vPh[v] += f / RATE;
                vPh2[v] += f * 3.5f / RATE;
                float idx = 2.2f * M.exp(-t * 1.8f);
                x = sin(vPh[v] + sin(vPh2[v]) * idx * 0.16f);
                return x * M.exp(-t * 1.6f) * Math.min(1f, t / 0.002f) * vel * 0.4f;
            }
            case PAD: {
                float e = env(v, 0.45f, 0.6f, 0.9f, 0.7f);
                if (vInst[v] == 0) return 0;
                float dt1 = f * 0.996f / RATE, dt2 = f * 1.005f / RATE;
                vPh[v] += dt1;
                vPh2[v] += dt2;
                if (vPh[v] >= 1) vPh[v] -= 1;
                if (vPh2[v] >= 1) vPh2[v] -= 1;
                float raw = saw((float) vPh[v], dt1) + saw((float) vPh2[v], dt2);
                vLp[v] += (raw - vLp[v]) * 0.12f;
                vLow[v] += (vLp[v] - vLow[v]) * 0.12f;
                return vLow[v] * e * vel * 0.35f;
            }
            case LEAD: {
                float e = env(v, 0.005f, 0.2f, 0.7f, 0.08f);
                if (vInst[v] == 0) return 0;
                float vib = t > 0.22f ? 1f + 0.005f * sin(t * 5.6f) : 1f;
                float dt = f * vib / RATE;
                vPh[v] += dt;
                if (vPh[v] >= 1) vPh[v] -= 1;
                float raw = pulse((float) vPh[v], dt, 0.35f);
                float ff = Math.min(0.9f, 6.28f * (1400f + 2200f * M.exp(-t * 8f)) / RATE);
                vLp[v] += (raw - vLp[v]) * ff;
                return vLp[v] * e * vel * 0.32f;
            }
            case FIDDLE: {
                float e = env(v, 0.035f, 0.2f, 0.85f, 0.09f);
                if (vInst[v] == 0) return 0;
                float vib = t > 0.1f ? 1f + 0.007f * sin(t * 6.3f) : 1f;
                float dt = f * vib / RATE;
                vPh[v] += dt;
                if (vPh[v] >= 1) vPh[v] -= 1;
                float raw = saw((float) vPh[v], dt) + rnd() * 0.04f;
                vLp[v] += (raw - vLp[v]) * 0.38f;
                vLow[v] += (vLp[v] - vLow[v]) * 0.6f;
                return vLow[v] * e * vel * 0.4f;
            }
            case FLUTE: {
                float e = env(v, 0.06f, 0.2f, 0.85f, 0.1f);
                if (vInst[v] == 0) return 0;
                float vib = t > 0.2f ? 1f + 0.006f * sin(t * 5.2f) : 1f;
                vPh[v] += f * vib / RATE;
                float n = rnd();
                vLp[v] += (n - vLp[v]) * 0.2f;
                x = sin(vPh[v]) + 0.12f * sin(vPh[v] * 2) + vLp[v] * 0.18f * (0.5f + 0.5f * M.exp(-t * 8f));
                return x * e * vel * 0.42f;
            }
            case WHISTLE: {
                float e = env(v, 0.012f, 0.15f, 0.8f, 0.06f);
                if (vInst[v] == 0) return 0;
                vFreq[v] += (vTarget[v] - vFreq[v]) * 0.004f;
                float vib = 1f + 0.004f * sin(t * 6f);
                vPh[v] += vFreq[v] * vib / RATE;
                return sin(vPh[v]) * e * vel * 0.4f;
            }
            case THEREMIN: {
                float e = env(v, 0.09f, 0.3f, 0.9f, 0.35f);
                if (vInst[v] == 0) return 0;
                vFreq[v] += (vTarget[v] - vFreq[v]) * 0.0009f;
                float vib = 1f + 0.016f * sin(t * 5.8f);
                vPh[v] += vFreq[v] * vib / RATE;
                x = sin(vPh[v]) + 0.08f * sin(vPh[v] * 2);
                return x * e * vel * 0.45f;
            }
            default:
                return end(v);
        }
    }

    private float end(int v) {
        freeVoice(v);
        return 0;
    }
}
