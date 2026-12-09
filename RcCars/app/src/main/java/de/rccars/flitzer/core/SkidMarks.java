package de.rccars.flitzer.core;

/**
 * Ring buffer of lasting marks on the ground: tire marks on the road, tracks in sand and dirt,
 * deep ruts in mud, flattened grass and scratches at the foot of walls. Each kind is drawn in one batch.
 */
public final class SkidMarks {
    public static final int ROAD = 0, SOFT = 1, SCRATCH = 2, RUT = 3, GRASS = 4;
    private static final int KINDS = 5;
    private static final int MAX = 4200;
    private final float[] seg = new float[MAX * 4];
    private final byte[] kind = new byte[MAX];
    private final float[] batch = new float[MAX * 4];
    private final int[] colors;
    private final float[] widths = {1f, 1f, 0.4f, 1.7f, 2.1f};
    private final int rutLight;
    private int next, count;

    public SkidMarks(Theme th) {
        int rut = M.mix(th.mud1, 0xFF20160E, 0.45f);
        colors = new int[]{th.skidRoad, th.skidOff, 0x88E0E0E0, M.withAlpha(rut, 0x99),
                M.withAlpha(M.mix(th.g2, 0xFFE6EE9C, 0.35f), 0x55)};
        rutLight = M.withAlpha(M.mix(th.mud2, 0xFFFFFFFF, 0.25f), 0x66);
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
        for (int k = 0; k < KINDS; k++) {
            int n = 0;
            for (int i = 0; i < count; i++) {
                if (kind[i] != k) continue;
                float x1 = seg[i * 4], y1 = seg[i * 4 + 1];
                if (x1 < l - 20 || x1 > r + 20 || y1 < t - 20 || y1 > b + 20) continue;
                System.arraycopy(seg, i * 4, batch, n * 4, 4);
                n++;
            }
            if (n == 0) continue;
            g.setStrokeWidth(width * widths[k]);
            g.setColor(colors[k]);
            g.lines(batch, n);
            if (k == RUT) {
                // the pushed up edge of the rut catches the light
                g.save();
                g.translate(-0.8f, -2.2f);
                g.setStrokeWidth(width * 0.45f);
                g.setColor(rutLight);
                g.lines(batch, n);
                g.restore();
            }
        }
    }

    public void clear() {
        next = 0;
        count = 0;
    }
}
