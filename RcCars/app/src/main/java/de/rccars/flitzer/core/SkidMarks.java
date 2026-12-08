package de.rccars.flitzer.core;

/** Ring buffer of tire mark segments on the ground. Two kinds (road / soft ground), each drawn in one batch. */
public final class SkidMarks {
    private static final int MAX = 2400;
    private final float[] seg = new float[MAX * 4];
    private final byte[] kind = new byte[MAX];
    private final float[] batch = new float[MAX * 4];
    private final int[] colors;
    private int next, count;

    public SkidMarks(int roadColor, int offroadColor) {
        colors = new int[]{roadColor, offroadColor};
    }

    public void add(float x1, float y1, float x2, float y2, int k) {
        int i = next;
        seg[i * 4] = x1;
        seg[i * 4 + 1] = y1;
        seg[i * 4 + 2] = x2;
        seg[i * 4 + 3] = y2;
        kind[i] = (byte) k;
        next = (next + 1) % MAX;
        if (count < MAX) count++;
    }

    /** Draws in ground coordinates (the caller has applied the ground transform). */
    public void draw(Gfx g, float l, float t, float r, float b, float width) {
        g.setStrokeWidth(width);
        for (int k = 0; k < colors.length; k++) {
            int n = 0;
            for (int i = 0; i < count; i++) {
                if (kind[i] != k) continue;
                float x1 = seg[i * 4], y1 = seg[i * 4 + 1];
                if (x1 < l - 20 || x1 > r + 20 || y1 < t - 20 || y1 > b + 20) continue;
                System.arraycopy(seg, i * 4, batch, n * 4, 4);
                n++;
            }
            if (n > 0) {
                g.setColor(colors[k]);
                g.lines(batch, n);
            }
        }
    }

    public void clear() {
        next = 0;
        count = 0;
    }
}
