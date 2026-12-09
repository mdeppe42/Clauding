package de.rccars.flitzer.core;

/** A recorded lap (position, heading and height every 50 ms) that is shown as a see-through car. */
public final class Ghost {
    public static final int STEP_MS = 50;
    private static final int F = 4;

    private float[] data = new float[F * 512];
    private int n;
    /** Lap time of the recording, -1 while it is still being recorded. */
    public int lapMs = -1;

    public static final class Sample {
        public float x, y, a, z;
    }

    /** Adds samples of car c up to the given time into the lap. */
    void track(int lapTimeMs, Car c) {
        if (lapTimeMs < 0) return;
        while (n * STEP_MS <= lapTimeMs && n < 6000) add(c.x, c.y, c.a, c.z);
    }

    private void add(float x, float y, float a, float z) {
        if ((n + 1) * F > data.length) data = java.util.Arrays.copyOf(data, data.length * 2);
        data[n * F] = x;
        data[n * F + 1] = y;
        data[n * F + 2] = a;
        data[n * F + 3] = z;
        n++;
    }

    void finish(int ms) {
        lapMs = ms;
    }

    public boolean valid() {
        return n > 20 && lapMs > 0;
    }

    public int samples() {
        return n;
    }

    /** Position at t seconds into the lap; false once the recording is over. */
    public boolean sample(float t, Sample out) {
        if (n < 2 || t < 0) return false;
        float f = t * 1000f / STEP_MS;
        int i = (int) f;
        if (i >= n - 1) return false;
        float u = f - i;
        int a = i * F, b = (i + 1) * F;
        out.x = M.lerp(data[a], data[b], u);
        out.y = M.lerp(data[a + 1], data[b + 1], u);
        out.a = data[a + 2] + M.wrapAngle(data[b + 2] - data[a + 2]) * u;
        out.z = M.lerp(data[a + 3], data[b + 3], u);
        return true;
    }

    /** Compact text form for the settings storage. */
    public String encode() {
        StringBuilder sb = new StringBuilder(n * 16 + 16);
        sb.append("G1;").append(lapMs).append(';');
        for (int i = 0; i < n; i++) {
            if (i > 0) sb.append(' ');
            sb.append(Math.round(data[i * F])).append(',').append(Math.round(data[i * F + 1])).append(',')
                    .append(Math.round(M.wrapAngle(data[i * F + 2]) * 1000f)).append(',').append(Math.round(data[i * F + 3]));
        }
        return sb.toString();
    }

    /** Reads a ghost written by {@link #encode}; null if the text is not a ghost. */
    public static Ghost decode(String s) {
        if (s == null || !s.startsWith("G1;")) return null;
        try {
            int p = s.indexOf(';', 3);
            Ghost g = new Ghost();
            g.lapMs = Integer.parseInt(s.substring(3, p));
            String body = s.substring(p + 1);
            if (body.length() == 0) return null;
            String[] parts = body.split(" ");
            for (int i = 0; i < parts.length; i++) {
                String[] v = parts[i].split(",");
                if (v.length < 4) return null;
                g.add(Integer.parseInt(v[0]), Integer.parseInt(v[1]), Integer.parseInt(v[2]) / 1000f, Integer.parseInt(v[3]));
            }
            return g.valid() ? g : null;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
