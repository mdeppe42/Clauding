package de.rccars.flitzer.core;

/**
 * A small software renderer that pre-renders the body of a car at one angle: z-buffered,
 * supersampled, with smooth (interpolated) normals, clear coat gloss, sky reflections, soft
 * ambient light, the paint pattern and start numbers evaluated per pixel, optional rain drops and a
 * separate mud layer. The wheels are part of the picture (so the body hides them where it should);
 * only the swinging antenna is drawn live.
 */
final class CarBaker {
    private static final int MAXF = CarRenderer.MAXF, MAXV = CarRenderer.MAXV;
    /** Highest point of any car above the ground (roof lights, double wings, helmets). */
    static final float HMAX = 40f;

    // copy of the faces
    private int nf;
    private final float[] fx = new float[MAXF * MAXV], fy = new float[MAXF * MAXV], fz = new float[MAXF * MAXV];
    private final float[] flu = new float[MAXF * MAXV], flv = new float[MAXF * MAXV], flw = new float[MAXF * MAXV];
    private final float[] vnx = new float[MAXF * MAXV], vny = new float[MAXF * MAXV], vnz = new float[MAXF * MAXV];
    private final int[] fn = new int[MAXF], fcol = new int[MAXF], fkind = new int[MAXF], order = new int[MAXF];
    private final float[] fwidth = new float[MAXF], ftone = new float[MAXF], fdepth = new float[MAXF];
    private final float[] fnx = new float[MAXF], fny = new float[MAXF], fnz = new float[MAXF];
    private final boolean[] fpaint = new boolean[MAXF], fvis = new boolean[MAXF];

    // paint context
    private Design design;
    private int number, base;
    private float hl, hw, wMid, numU, numR, sideU, sideW, sideR, stickU, stickW;
    private float ca, sa;

    // light
    private float lx, ly, lz, hx, hy, hz;
    private float sunR, sunG, sunB;
    private int horizon, zenith, groundCol;
    private boolean wet;

    // buffers
    private int bw, bh;
    private float[] zb = new float[0];
    private int[] cb = new int[0];
    private float[] mud = new float[0];
    private int[] mudCol = new int[0];
    /** Per sample: surface normal and material for the normal picture (0 = empty), see {@link #packNormal}. */
    private int[] nb = new int[0];
    private boolean withNormals;

    /**
     * Turn of the model about the screen's x axis (cos, sin) that gives a lower camera than the game's
     * own (see {@link #setView}); 1, 0 for the game's view.
     */
    private float tiltC = 1f, tiltS = 0f;

    /** The camera's height above the horizon in degrees; the game's own oblique view is about 53. */
    void setView(float elevDeg) {
        float own = (float) Math.asin(Proj.CZ);
        float d = own - elevDeg * M.PI / 180f;
        tiltC = M.cos(d);
        tiltS = M.sin(d);
    }

    /**
     * One picture of a car seen from a camera elevDeg degrees above the horizon (for scenes in
     * perspective; the game's view is about 53), turned by yaw (0 = to the right, PI/2 = towards the
     * camera). origin receives the pixel of the car's center on the ground.
     */
    static GImage still(Platform p, int style, float len, float wid, int color, Design d, int num, float yaw,
                        float elevDeg, float q, int ss, int[] origin) {
        CarBaker b = new CarBaker();
        b.setView(elevDeg);
        float r = 0.5f * M.sqrt((len + 10) * (len + 10) + (wid + 6) * (wid + 6));
        float minY = 1e9f, maxY = -1e9f;
        for (int i = 0; i < 4; i++) {
            float y = (i & 1) == 0 ? -r : r, z = (i & 2) == 0 ? 0 : HMAX;
            float yy = y * b.tiltC - z * b.tiltS, zz = y * b.tiltS + z * b.tiltC;
            float sy = yy * Proj.K - zz * Proj.H;
            minY = Math.min(minY, sy);
            maxY = Math.max(maxY, sy);
        }
        int w = (int) Math.ceil(2 * r * q) + 4;
        int h = (int) Math.ceil((maxY - minY) * q) + 6;
        int ox = w / 2, oy = (int) Math.ceil(-minY * q) + 3;
        int[] px = new int[w * h];
        b.bake(style, len, wid, color, d, num, yaw, q, ss, false, px, w, h, ox, oy, null, null);
        GImage img = p.createImage(w, h, false);
        img.setPixels(px, 0, 0, w, h);
        img.finishDrawing();
        origin[0] = ox;
        origin[1] = oy;
        return img;
    }

    /** Pixel size and origin of the pictures of a car with the given length and width at q pixels per unit. */
    static int[] frame(float len, float wid, float q) {
        float r = 0.5f * M.sqrt((len + 10) * (len + 10) + (wid + 6) * (wid + 6));
        int w = (int) Math.ceil(2 * r * q) + 2;
        int h = (int) Math.ceil((2 * r * Proj.K + HMAX * Proj.H + 4) * q) + 2;
        int ox = w / 2, oy = (int) Math.ceil((r * Proj.K + HMAX * Proj.H + 1) * q) + 1;
        return new int[]{w, h, ox, oy};
    }

    /** Materials in the normal picture (blue channel). */
    static final float MAT_MATTE = 0f, MAT_PAINT = 0.4f, MAT_GLASS = 0.7f, MAT_LIGHT = 1f;

    /**
     * Renders the car at yaw angle a into out (w x h ARGB, not premultiplied) and, if mudOut is not
     * null, the mud layer at half resolution into mudOut ((w+1)/2 x (h+1)/2). If nrmOut is not null,
     * the normal picture goes there, also at half resolution: red and green hold the surface normal
     * in the viewer's frame (0..1 for -1..1, see {@link #packNormal}), blue the material (MAT_*),
     * alpha 255 where the car is.
     */
    void bake(int style, float len, float wid, int color, Design d, int num, float a, float q, int ss, boolean rain,
              int[] out, int w, int h, int ox, int oy, int[] mudOut) {
        bake(style, len, wid, color, d, num, a, q, ss, rain, out, w, h, ox, oy, mudOut, null);
    }

    void bake(int style, float len, float wid, int color, Design d, int num, float a, float q, int ss, boolean rain,
              int[] out, int w, int h, int ox, int oy, int[] mudOut, int[] nrmOut) {
        synchronized (TrackTiles.LOCK) {
            CarRenderer.antennaState(0, 0);
            CarRenderer.build(style, len, wid, color, d, num, 0, 0, 0, a, 0, 0, 0, 0,
                    CarRenderer.PART_BODY | CarRenderer.PART_FAR | CarRenderer.PART_NEAR);
            copyFaces();
        }
        ca = M.cos(a);
        sa = M.sin(a);
        wet = rain;
        setupLight();
        prepare();
        bw = w * ss;
        bh = h * ss;
        int n = bw * bh;
        if (zb.length < n) {
            zb = new float[n];
            cb = new int[n];
            mud = new float[n];
            mudCol = new int[n];
        }
        withNormals = nrmOut != null;
        if (withNormals && nb.length < n) nb = new int[n];
        java.util.Arrays.fill(zb, 0, n, -1e9f);
        java.util.Arrays.fill(cb, 0, n, 0);
        if (withNormals) java.util.Arrays.fill(nb, 0, n, 0);
        if (mudOut != null) java.util.Arrays.fill(mud, 0, n, 0f);
        float s = q * ss;
        float px0 = ox * ss, py0 = oy * ss;
        // near faces first so most hidden pixels are rejected by the depth test
        int vis = 0;
        for (int f = 0; f < nf; f++) if (fvis[f]) order[vis++] = f;
        for (int i = 1; i < vis; i++) {
            int f = order[i];
            float dd = fdepth[f];
            int j = i - 1;
            while (j >= 0 && fdepth[order[j]] < dd) {
                order[j + 1] = order[j];
                j--;
            }
            order[j + 1] = f;
        }
        for (int i = 0; i < vis; i++) {
            int f = order[i];
            if (fkind[f] == CarRenderer.K_LINE) tube(f, s, px0, py0, mudOut != null);
            else face(f, s, px0, py0, mudOut != null);
        }
        resolve(out, w, h, ss);
        if (mudOut != null) resolveMud(mudOut, (w + 1) / 2, (h + 1) / 2, ss * 2);
        if (nrmOut != null) resolveNormals(nrmOut, (w + 1) / 2, (h + 1) / 2, ss * 2);
    }

    /**
     * One sample of the normal picture. The world normal (nx, ny, nz) is stored in the frame of the
     * viewer: red = along the screen's x axis, green = along U = (0, CZ, -CY); the rest, towards the
     * viewer (0, CY, CZ), is positive for every visible surface and follows from the other two.
     * Blue holds the material.
     */
    static int packNormal(float nx, float ny, float nz, float mat) {
        return packView(nx, ny * Proj.CZ - nz * Proj.CY, mat);
    }

    private static int packView(float va, float vb, float mat) {
        int r = Math.max(0, Math.min(255, Math.round((va * 0.5f + 0.5f) * 255f)));
        int g = Math.max(0, Math.min(255, Math.round((vb * 0.5f + 0.5f) * 255f)));
        int b = Math.max(0, Math.min(255, Math.round(mat * 255f)));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private float material(int f) {
        int kind = fkind[f];
        if (kind == CarRenderer.K_LIGHT) return MAT_LIGHT;
        if (kind == CarRenderer.K_GLASS) return MAT_GLASS;
        if (kind == CarRenderer.K_PAINT || kind == CarRenderer.K_DECAL || kind == CarRenderer.K_FLAG) return MAT_PAINT;
        return MAT_MATTE;
    }

    /** Averages the normals of f x f samples per pixel (as vectors in the viewer's frame, then normalized). */
    private void resolveNormals(int[] out, int w, int h, int f) {
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float sx = 0, sy = 0, sz = 0, sm = 0;
                int cnt = 0;
                for (int j = 0; j < f; j++) {
                    int yy = y * f + j;
                    if (yy >= bh) break;
                    for (int i = 0; i < f; i++) {
                        int xx = x * f + i;
                        if (xx >= bw) break;
                        int c = nb[yy * bw + xx];
                        if ((c >>> 24) == 0) continue;
                        float nx = ((c >> 16) & 255) / 127.5f - 1f, ny = ((c >> 8) & 255) / 127.5f - 1f;
                        sx += nx;
                        sy += ny;
                        sz += M.sqrt(Math.max(0f, 1f - nx * nx - ny * ny));
                        sm += (c & 255) / 255f;
                        cnt++;
                    }
                }
                if (cnt == 0) {
                    out[y * w + x] = 0;
                } else {
                    float l = Math.max(1e-4f, M.sqrt(sx * sx + sy * sy + sz * sz));
                    out[y * w + x] = packView(sx / l, sy / l, sm / cnt);
                }
            }
        }
    }

    private void copyFaces() {
        nf = CarRenderer.nf;
        for (int f = 0; f < nf; f++) {
            int n = CarRenderer.FN[f];
            fn[f] = n;
            fcol[f] = CarRenderer.FCOL[f];
            fkind[f] = CarRenderer.FKIND[f];
            fwidth[f] = CarRenderer.FWIDTH[f];
            ftone[f] = CarRenderer.FTONE[f];
            fpaint[f] = CarRenderer.FPAINT[f];
            int o = f * MAXV;
            System.arraycopy(CarRenderer.FX, o, fx, o, n);
            System.arraycopy(CarRenderer.FY, o, fy, o, n);
            System.arraycopy(CarRenderer.FZ, o, fz, o, n);
            System.arraycopy(CarRenderer.FLU, o, flu, o, n);
            System.arraycopy(CarRenderer.FLV, o, flv, o, n);
            System.arraycopy(CarRenderer.FLW, o, flw, o, n);
            float rfy = CarRenderer.FREFY[f], rfz = CarRenderer.FREFZ[f];
            if (tiltS != 0f) {
                for (int k = 0; k < n; k++) {
                    float y = fy[o + k], z = fz[o + k];
                    fy[o + k] = y * tiltC - z * tiltS;
                    fz[o + k] = y * tiltS + z * tiltC;
                }
                float y = rfy;
                rfy = y * tiltC - rfz * tiltS;
                rfz = y * tiltS + rfz * tiltC;
            }
            // face normal from the reference point
            float nx = 0, ny = 0, nz = 0, mx = 0, my = 0, mz = 0;
            for (int k = 0; k < n; k++) {
                int j = (k + 1) % n;
                float x1 = fx[o + k], y1 = fy[o + k], z1 = fz[o + k];
                float x2 = fx[o + j], y2 = fy[o + j], z2 = fz[o + j];
                nx += (y1 - y2) * (z1 + z2);
                ny += (z1 - z2) * (x1 + x2);
                nz += (x1 - x2) * (y1 + y2);
                mx += x1;
                my += y1;
                mz += z1;
            }
            mx /= n;
            my /= n;
            mz /= n;
            float nl = M.sqrt(nx * nx + ny * ny + nz * nz);
            fvis[f] = false;
            if (fkind[f] == CarRenderer.K_LINE) {
                fvis[f] = n == 2;
                fdepth[f] = my * Proj.CY + mz * Proj.CZ;
                continue;
            }
            if (nl < 1e-5f) continue;
            nx /= nl;
            ny /= nl;
            nz /= nl;
            if (nx * (mx - CarRenderer.FREFX[f]) + ny * (my - rfy) + nz * (mz - rfz) < 0) {
                nx = -nx;
                ny = -ny;
                nz = -nz;
            }
            fnx[f] = nx;
            fny[f] = ny;
            fnz[f] = nz;
            fvis[f] = ny * Proj.CY + nz * Proj.CZ > 0.01f;
            fdepth[f] = my * Proj.CY + mz * Proj.CZ;
        }
        design = CarRenderer.pcDesign;
        number = CarRenderer.pcNumber;
        base = CarRenderer.pcBase;
        hl = CarRenderer.pcHl;
        hw = CarRenderer.pcHw;
        wMid = CarRenderer.pcWMid;
        numU = CarRenderer.pcNumU;
        numR = CarRenderer.pcNumR;
        sideU = CarRenderer.pcSideU;
        sideW = CarRenderer.pcSideW;
        sideR = CarRenderer.pcSideR;
        stickU = CarRenderer.pcStickU;
        stickW = CarRenderer.pcStickW;
    }

    /** Smooth vertex normals: the face normals of all faces of the same kind meeting at a point, within ~55 degrees. */
    private void prepare() {
        for (int f = 0; f < nf; f++) {
            int o = f * MAXV;
            for (int k = 0; k < fn[f]; k++) {
                vnx[o + k] = fnx[f];
                vny[o + k] = fny[f];
                vnz[o + k] = fnz[f];
            }
        }
        for (int f = 0; f < nf; f++) {
            if (!fvis[f] || fkind[f] == CarRenderer.K_LINE || fkind[f] == CarRenderer.K_LIGHT) continue;
            int o = f * MAXV;
            for (int k = 0; k < fn[f]; k++) {
                float px = fx[o + k], py = fy[o + k], pz = fz[o + k];
                float sx = 0, sy = 0, sz = 0;
                for (int g = 0; g < nf; g++) {
                    if (fkind[g] != fkind[f] || fkind[g] == CarRenderer.K_LINE) continue;
                    float dot = fnx[g] * fnx[f] + fny[g] * fny[f] + fnz[g] * fnz[f];
                    if (dot < 0.57f) continue;
                    int og = g * MAXV;
                    for (int j = 0; j < fn[g]; j++) {
                        float dx = fx[og + j] - px, dy = fy[og + j] - py, dz = fz[og + j] - pz;
                        if (dx * dx + dy * dy + dz * dz < 0.02f) {
                            sx += fnx[g];
                            sy += fny[g];
                            sz += fnz[g];
                            break;
                        }
                    }
                }
                float l = M.sqrt(sx * sx + sy * sy + sz * sz);
                if (l > 1e-4f) {
                    vnx[o + k] = sx / l;
                    vny[o + k] = sy / l;
                    vnz[o + k] = sz / l;
                }
            }
        }
    }

    private void setupLight() {
        lx = Proj.LX;
        ly = Proj.LY * tiltC - Proj.LZ * tiltS;
        lz = Proj.LY * tiltS + Proj.LZ * tiltC;
        float vx = 0, vy = Proj.CY, vz = Proj.CZ;
        float l = M.sqrt((lx + vx) * (lx + vx) + (ly + vy) * (ly + vy) + (lz + vz) * (lz + vz));
        hx = (lx + vx) / l;
        hy = (ly + vy) / l;
        hz = (lz + vz) / l;
        int sc = Proj.sunColor;
        sunR = ((sc >> 16) & 255) / 255f;
        sunG = ((sc >> 8) & 255) / 255f;
        sunB = (sc & 255) / 255f;
        switch (Proj.sunKind()) {
            case 2:
                horizon = 0xFFFFC48A;
                zenith = 0xFF56628F;
                groundCol = 0xFF4A3A36;
                break;
            case 1:
                horizon = 0xFFC3CDD4;
                zenith = 0xFF7D8A96;
                groundCol = 0xFF3E4540;
                break;
            case 3:
                horizon = 0xFF4C5C7E;
                zenith = 0xFF131B33;
                groundCol = 0xFF1E2420;
                break;
            default:
                horizon = 0xFFEAF2F6;
                zenith = 0xFF6E9FD2;
                groundCol = 0xFF56634A;
                break;
        }
    }

    // ------------------------------------------------------------------ rasterizing

    private final float[] sx = new float[MAXV], sy = new float[MAXV], sd = new float[MAXV];

    private void face(int f, float s, float px0, float py0, boolean withMud) {
        int n = fn[f], o = f * MAXV;
        int kind = fkind[f];
        float bias = kind == CarRenderer.K_DECAL || kind == CarRenderer.K_LIGHT ? 0.35f : 0f;
        for (int k = 0; k < n; k++) {
            sx[k] = px0 + fx[o + k] * s;
            sy[k] = py0 + (fy[o + k] * Proj.K - fz[o + k] * Proj.H) * s;
            sd[k] = fy[o + k] * Proj.CY + fz[o + k] * Proj.CZ + bias;
        }
        for (int k = 1; k + 1 < n; k++) tri(f, o, 0, k, k + 1, withMud);
    }

    private void tri(int f, int o, int i0, int i1, int i2, boolean withMud) {
        float x0 = sx[i0], y0 = sy[i0], x1 = sx[i1], y1 = sy[i1], x2 = sx[i2], y2 = sy[i2];
        float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
        if (Math.abs(area) < 1e-6f) return;
        float inv = 1f / area;
        int minX = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2)))), maxX = Math.min(bw - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2))));
        int minY = Math.max(0, (int) Math.floor(Math.min(y0, Math.min(y1, y2)))), maxY = Math.min(bh - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));
        if (minX > maxX || minY > maxY) return;
        int a0 = o + i0, a1 = o + i1, a2 = o + i2;
        float d0 = sd[i0], d1 = sd[i1], d2 = sd[i2];
        for (int py = minY; py <= maxY; py++) {
            float cy = py + 0.5f;
            int row = py * bw;
            for (int px = minX; px <= maxX; px++) {
                float cx = px + 0.5f;
                float w1 = ((cx - x0) * (y2 - y0) - (x2 - x0) * (cy - y0)) * inv;
                float w2 = ((x1 - x0) * (cy - y0) - (cx - x0) * (y1 - y0)) * inv;
                float w0 = 1f - w1 - w2;
                if (w0 < -1e-4f || w1 < -1e-4f || w2 < -1e-4f) continue;
                float d = w0 * d0 + w1 * d1 + w2 * d2;
                int p = row + px;
                if (d <= zb[p]) continue;
                zb[p] = d;
                float nx = w0 * vnx[a0] + w1 * vnx[a1] + w2 * vnx[a2];
                float ny = w0 * vny[a0] + w1 * vny[a1] + w2 * vny[a2];
                float nz = w0 * vnz[a0] + w1 * vnz[a1] + w2 * vnz[a2];
                float nl = M.sqrt(nx * nx + ny * ny + nz * nz);
                if (nl > 1e-5f) {
                    nx /= nl;
                    ny /= nl;
                    nz /= nl;
                }
                float u = w0 * flu[a0] + w1 * flu[a1] + w2 * flu[a2];
                float v = w0 * flv[a0] + w1 * flv[a1] + w2 * flv[a2];
                float w = w0 * flw[a0] + w1 * flw[a1] + w2 * flw[a2];
                cb[p] = shade(f, nx, ny, nz, u, v, w);
                if (withNormals) nb[p] = packNormal(nx, ny, nz, material(f));
                if (withMud) mudAt(p, nz, u, v, w);
            }
        }
    }

    private void tube(int f, float s, float px0, float py0, boolean withMud) {
        int o = f * MAXV;
        float x0 = px0 + fx[o] * s, y0 = py0 + (fy[o] * Proj.K - fz[o] * Proj.H) * s;
        float x1 = px0 + fx[o + 1] * s, y1 = py0 + (fy[o + 1] * Proj.K - fz[o + 1] * Proj.H) * s;
        float d0 = fy[o] * Proj.CY + fz[o] * Proj.CZ, d1 = fy[o + 1] * Proj.CY + fz[o + 1] * Proj.CZ;
        float rad = Math.max(0.7f, fwidth[f] * 0.5f * s);
        float dx = x1 - x0, dy = y1 - y0, len2 = dx * dx + dy * dy;
        float pxn = len2 > 1e-6f ? -dy / M.sqrt(len2) : 1f, pyn = len2 > 1e-6f ? dx / M.sqrt(len2) : 0f;
        int minX = Math.max(0, (int) Math.floor(Math.min(x0, x1) - rad)), maxX = Math.min(bw - 1, (int) Math.ceil(Math.max(x0, x1) + rad));
        int minY = Math.max(0, (int) Math.floor(Math.min(y0, y1) - rad)), maxY = Math.min(bh - 1, (int) Math.ceil(Math.max(y0, y1) + rad));
        int col = fcol[f];
        for (int py = minY; py <= maxY; py++) {
            for (int px = minX; px <= maxX; px++) {
                float cx = px + 0.5f - x0, cy = py + 0.5f - y0;
                float t = len2 > 1e-6f ? M.clamp((cx * dx + cy * dy) / len2, 0f, 1f) : 0f;
                float ex = cx - dx * t, ey = cy - dy * t;
                float dist2 = ex * ex + ey * ey;
                if (dist2 > rad * rad) continue;
                float ts = (ex * pxn + ey * pyn) / rad;
                float depth = d0 + (d1 - d0) * t + M.sqrt(Math.max(0f, 1f - ts * ts)) * rad / s * 0.5f + 0.4f;
                int p = py * bw + px;
                if (depth <= zb[p]) continue;
                zb[p] = depth;
                // normal: across the tube in the screen plane, bulging towards the camera
                float c = M.sqrt(Math.max(0f, 1f - ts * ts));
                float sxp = pxn * ts, syp = -pyn * ts;
                float nx = sxp, ny = -syp * Proj.CZ + c * Proj.CY, nz = syp * Proj.CY + c * Proj.CZ;
                float nl = M.sqrt(nx * nx + ny * ny + nz * nz);
                cb[p] = light(col, CarRenderer.K_PAINT, nx / nl, ny / nl, nz / nl, 1f);
                if (withNormals) nb[p] = packNormal(nx / nl, ny / nl, nz / nl, MAT_PAINT);
                if (withMud) mud[p] = 0f;
            }
        }
    }

    // ------------------------------------------------------------------ shading

    private int shade(int f, float nx, float ny, float nz, float u, float v, float w) {
        int kind = fkind[f];
        int col = fcol[f];
        if (kind == CarRenderer.K_LIGHT) {
            return M.mix(col, 0xFFFFFFFF, 0.25f);
        }
        if (fpaint[f]) {
            float side = Math.abs(-nx * sa + ny * ca);
            int c = design != null ? design.paint(base, u, v, w, hl, hw, wMid, side) : base;
            int num = design != null ? design.number : number;
            if (nz > 0.72f && num > 0) {
                int dc = Design.numberDisc(num, v, -(u - numU), numR);
                if (dc != 0) c = dc;
            } else if (side > 0.72f) {
                float rs = v > 0 ? 1f : -1f;
                if (num > 0) {
                    int dc = Design.numberDisc(num, (u - sideU) * rs, -(w - sideW), sideR);
                    if (dc != 0) c = dc;
                }
                if (design == null) {
                    // a small sticker of a made-up sponsor
                    float du = (u - stickU) * rs, dw = w - stickW;
                    if (Math.abs(du) < 3.6f && Math.abs(dw) < 1.6f) {
                        c = 0xFFF5F5F5;
                        if (Math.abs(dw) < 0.6f && du > -2.2f) c = number % 2 == 0 ? 0xFF1565C0 : 0xFFD32F2F;
                        else if (du < -2.4f) c = 0xFF263238;
                    }
                }
            }
            col = Proj.lit(c, ftone[f]);
        }
        float ao = 0.7f + 0.3f * M.clamp(w / 9f, 0f, 1f);
        int c = light(col, kind, nx, ny, nz, ao);
        if (wet && nz > 0.45f && (kind == CarRenderer.K_PAINT || kind == CarRenderer.K_GLASS)) {
            // rain drops sitting on the body
            float gu = u * 0.9f, gv = v * 0.9f;
            int iu = (int) Math.floor(gu + 50), iv = (int) Math.floor(gv + 50);
            float hsh = Noise.hash(iu * 3 + 1, iv * 7 + 2);
            if (hsh > 0.72f) {
                float du = gu - (float) Math.floor(gu) - 0.5f, dv = gv - (float) Math.floor(gv) - 0.5f;
                float r2 = du * du + dv * dv, rr = 0.06f + 0.05f * hsh;
                if (r2 < rr) c = M.mix(c, du + dv < -0.12f ? 0xFFFFFFFF : Proj.lit(c, 0.7f), 0.55f);
            }
        }
        return c;
    }

    private int light(int col, int kind, float nx, float ny, float nz, float ao) {
        float ndl = nx * lx + ny * ly + nz * lz;
        float diff = Math.max(0f, ndl);
        float hemi = 0.5f + 0.5f * nz;
        float amb = (0.36f + 0.24f * hemi) * ao;
        float kd = kind == CarRenderer.K_GLASS ? 0.35f : 0.62f;
        float r = ((col >> 16) & 255) * (amb * 0.97f + kd * diff * sunR);
        float g = ((col >> 8) & 255) * (amb * 0.99f + kd * diff * sunG);
        float b = (col & 255) * (amb * 1.05f + kd * diff * sunB);
        float nv = Math.max(0f, ny * Proj.CY + nz * Proj.CZ);
        float nh = Math.max(0f, nx * hx + ny * hy + nz * hz);
        float spec, fres;
        if (kind == CarRenderer.K_PAINT || kind == CarRenderer.K_DECAL) {
            float p = nh * nh;
            p *= p;
            p *= p;
            p *= p;
            p *= p;
            spec = p * p * (wet ? 1.15f : 0.85f) + p * 0.12f;
            float m = 1f - nv;
            fres = 0.06f + 0.5f * m * m * m + (wet ? 0.12f : 0f);
            if (kind == CarRenderer.K_DECAL) {
                spec *= 0.5f;
                fres *= 0.6f;
            }
        } else if (kind == CarRenderer.K_GLASS) {
            float p = nh * nh;
            p *= p;
            p *= p;
            p *= p;
            p *= p;
            p *= p;
            spec = p * 1.2f;
            float m = 1f - nv;
            fres = 0.32f + 0.5f * m * m;
        } else {
            float p = nh * nh;
            p *= p;
            p *= p;
            spec = p * (wet ? 0.3f : 0.1f);
            fres = wet ? 0.12f : 0.03f;
        }
        if (diff <= 0f) spec *= 0.2f;
        // reflection of the sky / ground
        float rx = 2 * nv * nx, ry = 2 * nv * ny - Proj.CY, rz = 2 * nv * nz - Proj.CZ;
        int env;
        if (rz >= 0) {
            env = M.mix(horizon, zenith, M.sqrt(Math.min(1f, rz)));
            float sun = rx * lx + ry * ly + rz * lz;
            if (sun > 0.96f) env = M.mix(env, 0xFFFFFFFF, Math.min(1f, (sun - 0.96f) * 25f));
        } else {
            env = M.mix(Proj.lit(groundCol, 1.25f), groundCol, Math.min(1f, -rz * 2.5f));
        }
        r = r * (1 - fres) + ((env >> 16) & 255) * fres + spec * 255 * sunR;
        g = g * (1 - fres) + ((env >> 8) & 255) * fres + spec * 255 * sunG;
        b = b * (1 - fres) + (env & 255) * fres + spec * 255 * sunB;
        int ir = Math.min(255, (int) r), ig = Math.min(255, (int) g), ib = Math.min(255, (int) b);
        return 0xFF000000 | (ir << 16) | (ig << 8) | ib;
    }

    /** Mud: a wavy dirty band low on the body plus splashes, fewer the higher up. */
    private void mudAt(int p, float nz, float u, float v, float w) {
        float m = 0f;
        float edge = 2.5f + wMid * 0.55f + 1.4f * M.sin(u * 0.9f + v * 0.3f) + 0.9f * M.sin(u * 2.3f + v * 1.1f + 1f);
        if (nz < 0.7f) m = M.clamp((edge - w) * 0.7f, 0f, 1f);
        // splashes: dots in cells of 2 units
        float a = u * 0.5f, b = (w + v * (nz > 0.7f ? 1f : 0.3f)) * 0.5f;
        int ia = (int) Math.floor(a + 100), ib = (int) Math.floor(b + 100);
        float hsh = Noise.hash(ia * 5 + 3, ib * 11 + 1);
        float chance = 0.75f - (w - 3f) / (wMid * 3.2f) - (nz > 0.7f ? 0.25f : 0f);
        if (hsh < chance) {
            float cx = 0.3f + 0.4f * Noise.hash(ia, ib + 7), cy = 0.3f + 0.4f * Noise.hash(ia + 3, ib);
            float du = a - (float) Math.floor(a) - cx, dv = b - (float) Math.floor(b) - cy;
            float r = 0.1f + 0.22f * Noise.hash(ia + 9, ib + 2);
            if (du * du + dv * dv < r * r) m = Math.max(m, 0.9f);
        }
        mud[p] = m;
        mudCol[p] = M.mix(0xFF4E3A2A, 0xFF826A4C, Noise.fbm(u * 1.3f + 5f, w * 1.3f + v));
    }

    private void resolve(int[] out, int w, int h, int ss) {
        int n2 = ss * ss;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int r = 0, g = 0, b = 0, cnt = 0;
                for (int j = 0; j < ss; j++) {
                    int row = (y * ss + j) * bw + x * ss;
                    for (int i = 0; i < ss; i++) {
                        int c = cb[row + i];
                        if ((c >>> 24) == 0) continue;
                        r += (c >> 16) & 255;
                        g += (c >> 8) & 255;
                        b += c & 255;
                        cnt++;
                    }
                }
                if (cnt == 0) {
                    out[y * w + x] = 0;
                } else {
                    int a = cnt * 255 / n2;
                    out[y * w + x] = (a << 24) | ((r / cnt) << 16) | ((g / cnt) << 8) | (b / cnt);
                }
            }
        }
    }

    private void resolveMud(int[] out, int w, int h, int f) {
        int n2 = f * f;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float sum = 0;
                int r = 0, g = 0, b = 0, cnt = 0;
                for (int j = 0; j < f; j++) {
                    int yy = y * f + j;
                    if (yy >= bh) break;
                    for (int i = 0; i < f; i++) {
                        int xx = x * f + i;
                        if (xx >= bw) break;
                        int p = yy * bw + xx;
                        if ((cb[p] >>> 24) == 0 || mud[p] <= 0) continue;
                        sum += mud[p];
                        int c = mudCol[p];
                        r += (c >> 16) & 255;
                        g += (c >> 8) & 255;
                        b += c & 255;
                        cnt++;
                    }
                }
                if (cnt == 0) {
                    out[y * w + x] = 0;
                } else {
                    int a = Math.min(255, (int) (sum / n2 * 255 * 1.1f));
                    out[y * w + x] = (a << 24) | ((r / cnt) << 16) | ((g / cnt) << 8) | (b / cnt);
                }
            }
        }
    }
}
