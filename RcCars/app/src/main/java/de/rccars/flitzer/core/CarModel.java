package de.rccars.flitzer.core;

import de.rccars.flitzer.core.gl.Gl;
import de.rccars.flitzer.core.gl.GlMesh;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * A car as GPU meshes, made from the same faces the 2D renderer and the sprite baker use: the body
 * (smooth normals, materials per vertex), each wheel on its own (so it can steer, spin and spring),
 * and a paint atlas evaluated from the design with the very functions the baker uses (pattern, own
 * painting, start numbers, sponsor sticker), looked up in the shader by the model coordinates.
 * Coordinates are the car's own: u forward, v to the left side, w up, ground at w = 0.
 */
final class CarModel {
    /** Words per vertex: position (3 floats), normal (3 floats), color (RGBA bytes), material (bytes). */
    static final int STRIDE = 8;
    /** Material byte 0: the face kind (CarRenderer.K_*). */
    static final int ATLAS_W = 512, ATLAS_H = 1024;
    /** Rows of the atlas layers: top pattern, top number, own painting (all u, v), side pattern, side decals right / left (u, w). */
    static final int[] LAYER_Y = {0, 176, 352, 528, 688, 848}, LAYER_H = {176, 176, 176, 160, 160, 160};

    final int style;
    final float len, wid;
    final int color, number;
    final Design design;
    final String key;
    float hl, hw, wMid;
    /** Extent of the atlas mapping: u in [-mapU, mapU], v in [-mapV, mapV], w in [0, CarBaker.HMAX]. */
    float mapU, mapV;

    GlMesh body;
    final ArrayList<Wheel> wheels = new ArrayList<Wheel>();
    int[] atlas;
    /** Where the antenna's whip starts (for the live antenna) and whether the car has one. */
    boolean antenna;

    static final class Wheel {
        float u, v, w, r;
        boolean steers;
        GlMesh mesh;
    }

    private int texGen = -1, tex;

    CarModel(int style, float len, float wid, int color, Design d, int number, String key) {
        this.style = style;
        this.len = len;
        this.wid = wid;
        this.color = color;
        this.design = d == null ? null : d.copy();
        this.number = number;
        this.key = key;
    }

    static String key(int style, float len, float wid, int color, Design d, int number) {
        return style + "|" + len + "|" + wid + "|" + color + "|" + (d == null ? 0 : d.version) + "|" + number;
    }

    // ------------------------------------------------------------------ cache

    private static final ArrayList<CarModel> cache = new ArrayList<CarModel>();
    private static final int CACHE = 12;

    /** The model for a car (built on the spot the first time; cheap enough for menus). */
    static synchronized CarModel get(int style, float len, float wid, int color, Design d, int number) {
        String k = key(style, len, wid, color, d, number);
        for (int i = 0; i < cache.size(); i++) {
            CarModel m = cache.get(i);
            if (m.key.equals(k)) {
                cache.remove(i);
                cache.add(m);
                return m;
            }
        }
        CarModel m = new CarModel(style, len, wid, color, d, number, k);
        m.build();
        cache.add(m);
        while (cache.size() > CACHE) evicted.add(cache.remove(0));
        return m;
    }

    /** Models dropped from the cache whose GPU objects are still to be freed (on the GL thread). */
    private static final ArrayList<CarModel> evicted = new ArrayList<CarModel>();

    /** Frees the GPU objects of the models dropped from the cache (call on the GL thread). */
    static synchronized void purge(de.rccars.flitzer.core.gl.GlGfx g) {
        for (int i = 0; i < evicted.size(); i++) {
            CarModel m = evicted.get(i);
            if (cache.contains(m)) continue;
            if (m.body != null) m.body.release(g.gl, g.generation);
            for (int k = 0; k < m.wheels.size(); k++) m.wheels.get(k).mesh.release(g.gl, g.generation);
            if (m.texGen == g.generation && m.tex != 0) g.gl.deleteTexture(m.tex);
            m.texGen = -1;
            m.tex = 0;
        }
        evicted.clear();
    }

    static CarModel forCar(Car c) {
        return get(c.spec.style, c.spec.length, c.spec.width, c.color, c.design, c.number);
    }

    // ------------------------------------------------------------------ building

    void build() {
        synchronized (TrackTiles.LOCK) {
            CarRenderer.WSEG = 28;
            try {
                buildLocked();
            } finally {
                CarRenderer.WSEG = 12;
            }
        }
    }

    private void buildLocked() {
        {
            CarRenderer.antennaState(0, 0);
            CarRenderer.build(style, len, wid, color, design, number, 0, 0, 0, 0, 0, 0, 0, 0, CarRenderer.PART_BODY);
            hl = CarRenderer.pcHl;
            hw = CarRenderer.pcHw;
            wMid = CarRenderer.pcWMid;
            body = facesToMesh(0, CarRenderer.nf, 0, 0, 0, true);
            buildWheels();
            CarRenderer.build(style, len, wid, color, design, number, 0, 0, 0, 0, 0, 0, 0, 0, CarRenderer.PART_ANTENNA);
            antenna = CarRenderer.nf > 0;
            bakeAtlas();
        }
    }

    private void buildWheels() {
        CarRenderer.build(style, len, wid, color, design, number, 0, 0, 0, 0, 0, 0, 0, 0,
                CarRenderer.PART_FAR | CarRenderer.PART_NEAR);
        int nf = CarRenderer.nf;
        float[] x0 = new float[nf * CarRenderer.MAXV];
        System.arraycopy(CarRenderer.FX, 0, x0, 0, x0.length);
        float[] y0 = new float[nf * CarRenderer.MAXV];
        System.arraycopy(CarRenderer.FY, 0, y0, 0, y0.length);
        // the same with the wheels turned: faces that moved belong to steering wheels
        CarRenderer.build(style, len, wid, color, design, number, 0, 0, 0, 0, 0, 0, 0.5f, 0,
                CarRenderer.PART_FAR | CarRenderer.PART_NEAR);
        boolean[] moved = new boolean[nf];
        for (int f = 0; f < Math.min(nf, CarRenderer.nf); f++) {
            int o = f * CarRenderer.MAXV;
            for (int k = 0; k < CarRenderer.FN[f]; k++) {
                if (Math.abs(CarRenderer.FX[o + k] - x0[o + k]) > 1e-3f || Math.abs(CarRenderer.FY[o + k] - y0[o + k]) > 1e-3f) {
                    moved[f] = true;
                    break;
                }
            }
        }
        CarRenderer.build(style, len, wid, color, design, number, 0, 0, 0, 0, 0, 0, 0, 0,
                CarRenderer.PART_FAR | CarRenderer.PART_NEAR);
        // group faces by their reference point: the wheel's center
        int f = 0;
        while (f < nf) {
            float ru = CarRenderer.FREFX[f], rv = CarRenderer.FREFY[f], rw = CarRenderer.FREFZ[f];
            int g = f;
            boolean steers = false;
            float rmax = 0;
            while (g < nf && CarRenderer.FREFX[g] == ru && CarRenderer.FREFY[g] == rv && CarRenderer.FREFZ[g] == rw) {
                steers |= moved[g];
                int o = g * CarRenderer.MAXV;
                for (int k = 0; k < CarRenderer.FN[g]; k++) {
                    float du = CarRenderer.FX[o + k] - ru, dw = CarRenderer.FZ[o + k] - rw;
                    rmax = Math.max(rmax, M.sqrt(du * du + dw * dw));
                }
                g++;
            }
            Wheel wh = new Wheel();
            wh.u = ru;
            wh.v = rv;
            wh.w = rw;
            wh.r = rmax;
            wh.steers = steers;
            wh.mesh = facesToMesh(f, g, ru, rv, rw, false);
            wheels.add(wh);
            f = g;
        }
    }

    // ------------------------------------------------------------------ faces to triangles

    private static final class Builder {
        int[] v = new int[4096 * STRIDE];
        int nv;
        int[] idx = new int[8192];
        int ni;

        int vertex(float x, float y, float z, float nx, float ny, float nz, int abgr, int mat) {
            if ((nv + 1) * STRIDE > v.length) v = java.util.Arrays.copyOf(v, v.length * 2);
            int o = nv * STRIDE;
            v[o] = Float.floatToRawIntBits(x);
            v[o + 1] = Float.floatToRawIntBits(y);
            v[o + 2] = Float.floatToRawIntBits(z);
            v[o + 3] = Float.floatToRawIntBits(nx);
            v[o + 4] = Float.floatToRawIntBits(ny);
            v[o + 5] = Float.floatToRawIntBits(nz);
            v[o + 6] = abgr;
            v[o + 7] = mat;
            return nv++;
        }

        void tri(int a, int b, int c) {
            if (ni + 3 > idx.length) idx = java.util.Arrays.copyOf(idx, idx.length * 2);
            idx[ni++] = a;
            idx[ni++] = b;
            idx[ni++] = c;
        }

        GlMesh mesh() {
            return new GlMesh(STRIDE, java.util.Arrays.copyOf(v, nv * STRIDE), nv, java.util.Arrays.copyOf(idx, ni), ni,
                    0, 3, Gl.FLOAT, 0, 0,
                    1, 3, Gl.FLOAT, 0, 3,
                    2, 4, Gl.UNSIGNED_BYTE, 1, 6,
                    3, 4, Gl.UNSIGNED_BYTE, 1, 7);
        }
    }

    static int abgr(int argb) {
        return (argb & 0xFF00FF00) | ((argb >> 16) & 0xFF) | ((argb & 0xFF) << 16);
    }

    /** Material word: kind, painted, tone (0..2 as 0..255), spare. */
    static int mat(int kind, boolean paint, float tone) {
        int t = Math.max(0, Math.min(255, Math.round(tone / 2f * 255f)));
        return (kind & 255) | ((paint ? 255 : 0) << 8) | (t << 16);
    }

    /**
     * Turns faces [f0, f1) of CarRenderer's buffers into a mesh, positions relative to (ou, ov, ow).
     * Normals point away from each face's reference point; with smooth, faces of a kind meeting at a
     * corner within ~55 degrees share their normal there (like the baker).
     */
    private static GlMesh facesToMesh(int f0, int f1, float ou, float ov, float ow, boolean smooth) {
        int maxv = CarRenderer.MAXV;
        int n = f1 - f0;
        float[] fnx = new float[n], fny = new float[n], fnz = new float[n];
        boolean[] ok = new boolean[n];
        for (int i = 0; i < n; i++) {
            int f = f0 + i;
            int kind = CarRenderer.FKIND[f], cnt = CarRenderer.FN[f], o = f * maxv;
            if (kind == CarRenderer.K_LINE || cnt < 3) continue;
            float nx = 0, ny = 0, nz = 0, mx = 0, my = 0, mz = 0;
            for (int k = 0; k < cnt; k++) {
                int j = (k + 1) % cnt;
                float x1 = CarRenderer.FX[o + k], y1 = CarRenderer.FY[o + k], z1 = CarRenderer.FZ[o + k];
                float x2 = CarRenderer.FX[o + j], y2 = CarRenderer.FY[o + j], z2 = CarRenderer.FZ[o + j];
                nx += (y1 - y2) * (z1 + z2);
                ny += (z1 - z2) * (x1 + x2);
                nz += (x1 - x2) * (y1 + y2);
                mx += x1;
                my += y1;
                mz += z1;
            }
            mx /= cnt;
            my /= cnt;
            mz /= cnt;
            float l = M.sqrt(nx * nx + ny * ny + nz * nz);
            if (l < 1e-6f) continue;
            nx /= l;
            ny /= l;
            nz /= l;
            if (kind != CarRenderer.K_FLAG
                    && nx * (mx - CarRenderer.FREFX[f]) + ny * (my - CarRenderer.FREFY[f]) + nz * (mz - CarRenderer.FREFZ[f]) < 0) {
                nx = -nx;
                ny = -ny;
                nz = -nz;
            }
            fnx[i] = nx;
            fny[i] = ny;
            fnz[i] = nz;
            ok[i] = true;
        }
        // corners: which faces touch each (quantized) position
        HashMap<Long, ArrayList<Integer>> corners = new HashMap<Long, ArrayList<Integer>>();
        if (smooth) {
            for (int i = 0; i < n; i++) {
                if (!ok[i]) continue;
                int f = f0 + i, o = f * maxv;
                for (int k = 0; k < CarRenderer.FN[f]; k++) {
                    long key = posKey(CarRenderer.FX[o + k], CarRenderer.FY[o + k], CarRenderer.FZ[o + k]);
                    ArrayList<Integer> l = corners.get(key);
                    if (l == null) corners.put(key, l = new ArrayList<Integer>(4));
                    if (!l.contains(i)) l.add(i);
                }
            }
        }
        Builder b = new Builder();
        int[] vi = new int[maxv];
        for (int i = 0; i < n; i++) {
            int f = f0 + i, o = f * maxv;
            int kind = CarRenderer.FKIND[f], cnt = CarRenderer.FN[f];
            int col = abgr(CarRenderer.FCOL[f]);
            int m = mat(kind, CarRenderer.FPAINT[f], CarRenderer.FTONE[f]);
            if (kind == CarRenderer.K_LINE) {
                if (cnt == 2) tubeMesh(b, f, ou, ov, ow, col, mat(CarRenderer.K_PAINT, false, 1f));
                continue;
            }
            if (!ok[i]) continue;
            // decals and lights sit a little above the surface they are painted on
            float lift = kind == CarRenderer.K_DECAL || kind == CarRenderer.K_LIGHT ? 0.06f : 0f;
            for (int k = 0; k < cnt; k++) {
                float x = CarRenderer.FX[o + k], y = CarRenderer.FY[o + k], z = CarRenderer.FZ[o + k];
                float nx = fnx[i], ny = fny[i], nz = fnz[i];
                if (smooth && kind != CarRenderer.K_LIGHT && kind != CarRenderer.K_FLAG) {
                    ArrayList<Integer> l = corners.get(posKey(x, y, z));
                    if (l != null) {
                        float sx = 0, sy = 0, sz = 0;
                        for (int q = 0; q < l.size(); q++) {
                            int g = l.get(q);
                            if (CarRenderer.FKIND[f0 + g] != kind) continue;
                            if (fnx[g] * fnx[i] + fny[g] * fny[i] + fnz[g] * fnz[i] < 0.57f) continue;
                            sx += fnx[g];
                            sy += fny[g];
                            sz += fnz[g];
                        }
                        float sl = M.sqrt(sx * sx + sy * sy + sz * sz);
                        if (sl > 1e-4f) {
                            nx = sx / sl;
                            ny = sy / sl;
                            nz = sz / sl;
                        }
                    }
                }
                vi[k] = b.vertex(x - ou + fnx[i] * lift, y - ov + fny[i] * lift, z - ow + fnz[i] * lift, nx, ny, nz, col, m);
            }
            // a fan, wound so the face normal points out (counter-clockwise seen from outside)
            float ax = CarRenderer.FX[o], ay = CarRenderer.FY[o], az = CarRenderer.FZ[o];
            for (int k = 1; k + 1 < cnt; k++) {
                float bx = CarRenderer.FX[o + k] - ax, by = CarRenderer.FY[o + k] - ay, bz = CarRenderer.FZ[o + k] - az;
                float cx = CarRenderer.FX[o + k + 1] - ax, cy = CarRenderer.FY[o + k + 1] - ay, cz = CarRenderer.FZ[o + k + 1] - az;
                float tx = by * cz - bz * cy, ty = bz * cx - bx * cz, tz = bx * cy - by * cx;
                boolean out = tx * fnx[i] + ty * fny[i] + tz * fnz[i] >= 0;
                if (out) b.tri(vi[0], vi[k], vi[k + 1]);
                else b.tri(vi[0], vi[k + 1], vi[k]);
            }
            if (kind == CarRenderer.K_FLAG) {
                // the back of the cloth
                int[] back = new int[cnt];
                for (int k = 0; k < cnt; k++) {
                    float x = CarRenderer.FX[o + k], y = CarRenderer.FY[o + k], z = CarRenderer.FZ[o + k];
                    back[k] = b.vertex(x - ou, y - ov, z - ow, -fnx[i], -fny[i], -fnz[i], col, m);
                }
                for (int k = 1; k + 1 < cnt; k++) {
                    float bx = CarRenderer.FX[o + k] - ax, by = CarRenderer.FY[o + k] - ay, bz = CarRenderer.FZ[o + k] - az;
                    float cx = CarRenderer.FX[o + k + 1] - ax, cy = CarRenderer.FY[o + k + 1] - ay, cz = CarRenderer.FZ[o + k + 1] - az;
                    float tx = by * cz - bz * cy, ty = bz * cx - bx * cz, tz = bx * cy - by * cx;
                    boolean out = tx * fnx[i] + ty * fny[i] + tz * fnz[i] >= 0;
                    if (out) b.tri(back[0], back[k + 1], back[k]);
                    else b.tri(back[0], back[k], back[k + 1]);
                }
            }
        }
        return b.mesh();
    }

    private static long posKey(float x, float y, float z) {
        long qx = Math.round(x * 20), qy = Math.round(y * 20), qz = Math.round(z * 20);
        return (qx & 0x1FFFFF) | ((qy & 0x1FFFFF) << 21) | ((qz & 0x1FFFFF) << 42);
    }

    /** A K_LINE face as an eight sided tube with round normals. */
    private static void tubeMesh(Builder b, int f, float ou, float ov, float ow, int col, int m) {
        int o = f * CarRenderer.MAXV;
        float x1 = CarRenderer.FX[o] - ou, y1 = CarRenderer.FY[o] - ov, z1 = CarRenderer.FZ[o] - ow;
        float x2 = CarRenderer.FX[o + 1] - ou, y2 = CarRenderer.FY[o + 1] - ov, z2 = CarRenderer.FZ[o + 1] - ow;
        tube(b, x1, y1, z1, x2, y2, z2, Math.max(0.35f, CarRenderer.FWIDTH[f] * 0.5f), col, m);
    }

    static void tube(Builder b, float x1, float y1, float z1, float x2, float y2, float z2, float r, int col, int m) {
        float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        float l = M.sqrt(dx * dx + dy * dy + dz * dz);
        if (l < 1e-5f) return;
        dx /= l;
        dy /= l;
        dz /= l;
        // two axes across the tube
        float ax, ay, az;
        if (Math.abs(dz) < 0.9f) {
            ax = -dy;
            ay = dx;
            az = 0;
        } else {
            ax = 0;
            ay = -dz;
            az = dy;
        }
        float al = M.sqrt(ax * ax + ay * ay + az * az);
        ax /= al;
        ay /= al;
        az /= al;
        float bx = dy * az - dz * ay, by = dz * ax - dx * az, bz = dx * ay - dy * ax;
        final int seg = 8;
        int base = b.nv;
        for (int s = 0; s <= seg; s++) {
            float a = s * M.TAU / seg;
            float c = M.cos(a), sn = M.sin(a);
            float nx = ax * c + bx * sn, ny = ay * c + by * sn, nz = az * c + bz * sn;
            b.vertex(x1 + nx * r, y1 + ny * r, z1 + nz * r, nx, ny, nz, col, m);
            b.vertex(x2 + nx * r, y2 + ny * r, z2 + nz * r, nx, ny, nz, col, m);
        }
        for (int s = 0; s < seg; s++) {
            int i0 = base + s * 2;
            // wound counter-clockwise seen from outside
            b.tri(i0, i0 + 2, i0 + 1);
            b.tri(i0 + 1, i0 + 2, i0 + 3);
        }
    }

    // ------------------------------------------------------------------ live antenna

    /** The antenna's faces for the given bend and flag time, as triangles into a reusable builder. */
    private final Builder antennaBuilder = new Builder();

    GlMesh antennaMesh(float bend, float time) {
        synchronized (TrackTiles.LOCK) {
            CarRenderer.antennaState(bend, time);
            CarRenderer.build(style, len, wid, color, design, number, 0, 0, 0, 0, 0, 0, 0, 0, CarRenderer.PART_ANTENNA);
            if (CarRenderer.nf == 0) return null;
            return facesToMesh(0, CarRenderer.nf, 0, 0, 0, false);
        }
    }

    // ------------------------------------------------------------------ paint atlas

    /**
     * Evaluates the paint of the design into the atlas layers (premultiplied RGBA as ABGR words):
     * patterns without the own painting, the own painting alone, and the decals (numbers, sticker)
     * with their transparency.
     */
    private void bakeAtlas() {
        mapU = hl * 1.3f + 2f;
        mapV = hw * 1.3f + 2f;
        atlas = new int[ATLAS_W * ATLAS_H];
        Design pat = design == null ? null : design.copy();
        if (pat != null) java.util.Arrays.fill(pat.paint, (byte) 0);
        boolean cells = design != null && design.painted();
        int num = design != null ? design.number : number;
        float numU = CarRenderer.pcNumU, numR = CarRenderer.pcNumR, sideU = CarRenderer.pcSideU, sideW = CarRenderer.pcSideW,
                sideR = CarRenderer.pcSideR, stickU = CarRenderer.pcStickU, stickW = CarRenderer.pcStickW;
        int base = color;
        for (int layer = 0; layer < 6; layer++) {
            int y0 = LAYER_Y[layer], h = LAYER_H[layer];
            for (int ty = 0; ty < h; ty++) {
                float fy = (ty + 0.5f) / h;
                for (int tx = 0; tx < ATLAS_W; tx++) {
                    float u = ((tx + 0.5f) / ATLAS_W * 2f - 1f) * mapU;
                    int c;
                    if (layer < 3) {
                        float v = (fy * 2f - 1f) * mapV;
                        if (layer == 0) {
                            c = pat != null ? pat.paint(base, u, v, wMid, hl, hw, wMid, 0f) : base;
                        } else if (layer == 1) {
                            c = num > 0 ? Design.numberDisc(num, v, -(u - numU), numR) : 0;
                        } else {
                            c = 0;
                            if (cells) {
                                float uf = u / hl, vf = v / hw;
                                int col = M.clamp((int) Math.floor((uf + 1f) * 0.5f * Design.GW), 0, Design.GW - 1);
                                int row = M.clamp((int) Math.floor((vf + 1f) * 0.5f * Design.GH), 0, Design.GH - 1);
                                int p = design.paint[row * Design.GW + col];
                                if (p > 0) c = Design.PALETTE[p - 1];
                            }
                        }
                    } else {
                        float w = fy * CarBaker.HMAX;
                        if (layer == 3) {
                            c = pat != null ? pat.paint(base, u, hw, w, hl, hw, wMid, 1f) : base;
                        } else {
                            float rs = layer == 4 ? 1f : -1f;
                            c = 0;
                            if (num > 0) c = Design.numberDisc(num, (u - sideU) * rs, -(w - sideW), sideR);
                            if (c == 0 && design == null) {
                                float du = (u - stickU) * rs, dw = w - stickW;
                                if (Math.abs(du) < 3.6f && Math.abs(dw) < 1.6f) {
                                    c = 0xFFF5F5F5;
                                    if (Math.abs(dw) < 0.6f && du > -2.2f) c = number % 2 == 0 ? 0xFF1565C0 : 0xFFD32F2F;
                                    else if (du < -2.4f) c = 0xFF263238;
                                }
                            }
                        }
                    }
                    atlas[(y0 + ty) * ATLAS_W + tx] = abgr(c);
                }
            }
        }
    }

    /** The atlas texture in this GL context (made on first use). */
    int texture(Gl gl, int generation) {
        if (texGen == generation) return tex;
        texGen = generation;
        tex = gl.genTexture();
        gl.bindTexture(Gl.TEXTURE_2D, tex);
        ByteBuffer bb = ByteBuffer.allocateDirect(ATLAS_W * ATLAS_H * 4).order(ByteOrder.nativeOrder());
        bb.asIntBuffer().put(atlas);
        gl.pixelStorei(Gl.UNPACK_ALIGNMENT, 4);
        gl.texImage2D(Gl.TEXTURE_2D, 0, Gl.RGBA8, ATLAS_W, ATLAS_H, Gl.RGBA, Gl.UNSIGNED_BYTE, bb);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MAG_FILTER, Gl.LINEAR);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MIN_FILTER, Gl.LINEAR_MIPMAP_LINEAR);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_S, Gl.CLAMP_TO_EDGE);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_T, Gl.CLAMP_TO_EDGE);
        gl.generateMipmap(Gl.TEXTURE_2D);
        return tex;
    }
}
