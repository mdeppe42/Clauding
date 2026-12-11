package de.rccars.flitzer.core;

import de.rccars.flitzer.core.gl.Gl;
import de.rccars.flitzer.core.gl.GlMesh;

/**
 * Builds lit triangle meshes for the 3D world: position, normal, color and a material word per
 * vertex (the layout of {@link CarModel}). Shapes are placed through a current affine transform;
 * every triangle is wound so that (b - a) x (c - a) points out of the shape.
 */
public final class Mesh3 {
    public static final int STRIDE = 8;
    /** Material kinds: matte, glossy (paint, plastic), foliage (swaying, soft light), lamp (unlit), metal, glow (lit and shining). */
    public static final int MATTE = 0, GLOSSY = 1, FOLIAGE = 2, LAMP = 3, METAL = 4, GLOW = 5;

    private int[] v = new int[STRIDE * 512];
    private int nv;
    private int[] ix = new int[1536];
    private int ni;
    private final float[] m = new float[12];
    private float[] stack = new float[12 * 16];
    private int sp;
    private int col = 0xFFFFFFFF, mat;
    /** Bounds of everything added (world units, after the transform). */
    public float minX = 1e9f, minY = 1e9f, minZ = 1e9f, maxX = -1e9f, maxY = -1e9f, maxZ = -1e9f;

    public Mesh3() {
        identity();
    }

    public int vertexCount() {
        return nv;
    }

    public int indexCount() {
        return ni;
    }

    public void clear() {
        nv = ni = 0;
        sp = 0;
        stripeF = 0;
        jitter = 0;
        sway = 0;
        identity();
        minX = minY = minZ = 1e9f;
        maxX = maxY = maxZ = -1e9f;
    }

    // ------------------------------------------------------------------ state

    /** Sets the color (ARGB) and material of the following shapes. */
    public Mesh3 paint(int argb, int kind, float gloss) {
        col = argb;
        mat = kind | (M.clamp(Math.round(gloss * 255), 0, 255) << 8) | (sway << 16);
        return this;
    }

    public Mesh3 paint(int argb) {
        return paint(argb, MATTE, 0.1f);
    }

    private int sway;
    private float jitter;

    /** Varies the brightness of the following vertices a little by their position (leaves, stone). */
    public Mesh3 jitter(float j) {
        jitter = j;
        return this;
    }

    private int stripeCol;
    private float stripeF, stripeX, stripeY, stripeZ;

    /** Darker bands (tabby fur) across the direction (dx, dy, dz), freq radians per unit; 0 switches them off. */
    public Mesh3 stripes(int dark, float freq, float dx, float dy, float dz) {
        stripeCol = dark;
        stripeF = freq;
        stripeX = dx;
        stripeY = dy;
        stripeZ = dz;
        return this;
    }

    /** How much the following vertices sway in the wind, per unit of height (0..1). */
    public Mesh3 sway(float s) {
        sway = M.clamp(Math.round(s * 255), 0, 255);
        mat = (mat & 0xFF00FFFF) | (sway << 16);
        return this;
    }

    public void identity() {
        m[0] = 1;
        m[1] = 0;
        m[2] = 0;
        m[3] = 0;
        m[4] = 0;
        m[5] = 1;
        m[6] = 0;
        m[7] = 0;
        m[8] = 0;
        m[9] = 0;
        m[10] = 1;
        m[11] = 0;
    }

    public void push() {
        if (sp + 12 > stack.length) stack = java.util.Arrays.copyOf(stack, stack.length * 2);
        System.arraycopy(m, 0, stack, sp, 12);
        sp += 12;
    }

    public void pop() {
        sp -= 12;
        System.arraycopy(stack, sp, m, 0, 12);
    }

    /** Row-major 3x4: x' = m0 x + m1 y + m2 z + m3 ... */
    private void mulRight(float a0, float a1, float a2, float a3, float a4, float a5, float a6, float a7, float a8, float a9,
                          float a10, float a11) {
        float[] r = new float[12];
        for (int row = 0; row < 3; row++) {
            float r0 = m[row * 4], r1 = m[row * 4 + 1], r2 = m[row * 4 + 2], r3 = m[row * 4 + 3];
            r[row * 4] = r0 * a0 + r1 * a4 + r2 * a8;
            r[row * 4 + 1] = r0 * a1 + r1 * a5 + r2 * a9;
            r[row * 4 + 2] = r0 * a2 + r1 * a6 + r2 * a10;
            r[row * 4 + 3] = r0 * a3 + r1 * a7 + r2 * a11 + r3;
        }
        System.arraycopy(r, 0, m, 0, 12);
    }

    public Mesh3 translate(float x, float y, float z) {
        mulRight(1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z);
        return this;
    }

    public Mesh3 scale(float x, float y, float z) {
        mulRight(x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0);
        return this;
    }

    /** Turns about the z axis (from x towards y). */
    public Mesh3 rotZ(float a) {
        float c = M.cos(a), s = M.sin(a);
        mulRight(c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0);
        return this;
    }

    /** Turns about the x axis (from y towards z). */
    public Mesh3 rotX(float a) {
        float c = M.cos(a), s = M.sin(a);
        mulRight(1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0);
        return this;
    }

    /** Turns about the y axis (from z towards x). */
    public Mesh3 rotY(float a) {
        float c = M.cos(a), s = M.sin(a);
        mulRight(c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0);
        return this;
    }

    /** Maps local x to direction (ux, uy, uz), y to (vx, vy, vz) and z to (wx, wy, wz) at (ox, oy, oz). */
    public Mesh3 basis(float ox, float oy, float oz, float ux, float uy, float uz, float vx, float vy, float vz, float wx, float wy,
                       float wz) {
        mulRight(ux, vx, wx, ox, uy, vy, wy, oy, uz, vz, wz, oz);
        return this;
    }

    private float det() {
        return m[0] * (m[5] * m[10] - m[6] * m[9]) - m[1] * (m[4] * m[10] - m[6] * m[8]) + m[2] * (m[4] * m[9] - m[5] * m[8]);
    }

    // ------------------------------------------------------------------ raw vertices

    /** Adds a vertex (local position and normal) and returns its index. */
    public int vertex(float x, float y, float z, float nx, float ny, float nz) {
        return vertexC(x, y, z, nx, ny, nz, col);
    }

    /** As {@link #vertex} with its own color. */
    public int vertexC(float x, float y, float z, float nx, float ny, float nz, int argb) {
        if ((nv + 1) * STRIDE > v.length) v = java.util.Arrays.copyOf(v, v.length * 2);
        float wx = m[0] * x + m[1] * y + m[2] * z + m[3];
        float wy = m[4] * x + m[5] * y + m[6] * z + m[7];
        float wz = m[8] * x + m[9] * y + m[10] * z + m[11];
        // normals through the inverse transpose (cofactors; the scale is normalized away)
        float c0 = m[5] * m[10] - m[6] * m[9], c1 = m[6] * m[8] - m[4] * m[10], c2 = m[4] * m[9] - m[5] * m[8];
        float c3 = m[2] * m[9] - m[1] * m[10], c4 = m[0] * m[10] - m[2] * m[8], c5 = m[1] * m[8] - m[0] * m[9];
        float c6 = m[1] * m[6] - m[2] * m[5], c7 = m[2] * m[4] - m[0] * m[6], c8 = m[0] * m[5] - m[1] * m[4];
        float tx = c0 * nx + c1 * ny + c2 * nz, ty = c3 * nx + c4 * ny + c5 * nz, tz = c6 * nx + c7 * ny + c8 * nz;
        float l = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
        if (det() < 0) l = -l;
        if (l != 0) {
            tx /= l;
            ty /= l;
            tz /= l;
        }
        int o = nv * STRIDE;
        v[o] = Float.floatToRawIntBits(wx);
        v[o + 1] = Float.floatToRawIntBits(wy);
        v[o + 2] = Float.floatToRawIntBits(wz);
        v[o + 3] = Float.floatToRawIntBits(tx);
        v[o + 4] = Float.floatToRawIntBits(ty);
        v[o + 5] = Float.floatToRawIntBits(tz);
        if (jitter > 0) {
            int hx = Math.round(wx * 0.7f), hy = Math.round(wy * 0.7f), hz = Math.round(wz * 0.7f);
            float k = 1f + jitter * (Noise.hash(hx * 31 + hz * 17, hy * 13 - hz * 7) * 2f - 1f);
            int r = M.clamp(Math.round(((argb >> 16) & 255) * k), 0, 255);
            int gg = M.clamp(Math.round(((argb >> 8) & 255) * k), 0, 255);
            int bb = M.clamp(Math.round((argb & 255) * k), 0, 255);
            argb = (argb & 0xFF000000) | (r << 16) | (gg << 8) | bb;
        }
        if (stripeF > 0) {
            float u = (wx * stripeX + wy * stripeY + wz * stripeZ) * stripeF
                    + 1.6f * Noise.hash(Math.round(wx * 0.3f) * 7 + Math.round(wz * 0.3f), Math.round(wy * 0.3f) * 5);
            float sv = M.sin(u);
            float k = M.clamp((sv - 0.25f) / 0.5f, 0f, 1f) * 0.75f;
            int r = Math.round(M.lerp((argb >> 16) & 255, (stripeCol >> 16) & 255, k));
            int gg = Math.round(M.lerp((argb >> 8) & 255, (stripeCol >> 8) & 255, k));
            int bb = Math.round(M.lerp(argb & 255, stripeCol & 255, k));
            argb = (argb & 0xFF000000) | (r << 16) | (gg << 8) | bb;
        }
        // ABGR byte order (RGBA in memory)
        v[o + 6] = (argb & 0xFF00FF00) | ((argb >> 16) & 0xFF) | ((argb & 0xFF) << 16);
        v[o + 7] = mat;
        if (wx < minX) minX = wx;
        if (wx > maxX) maxX = wx;
        if (wy < minY) minY = wy;
        if (wy > maxY) maxY = wy;
        if (wz < minZ) minZ = wz;
        if (wz > maxZ) maxZ = wz;
        return nv++;
    }

    public void tri(int a, int b, int c) {
        if (ni + 3 > ix.length) ix = java.util.Arrays.copyOf(ix, ix.length * 2);
        if (det() < 0) {
            int t = b;
            b = c;
            c = t;
        }
        ix[ni++] = a;
        ix[ni++] = b;
        ix[ni++] = c;
    }

    /** Quad a b c d in order around its face. */
    public void quad(int a, int b, int c, int d) {
        tri(a, b, c);
        tri(a, c, d);
    }

    /** A flat quad from four local corners (in order, outward by the right hand rule). */
    public void face(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy,
                     float dz) {
        float ux = bx - ax, uy = by - ay, uz = bz - az, wx = dx - ax, wy = dy - ay, wz = dz - az;
        float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
        if (nx == 0 && ny == 0 && nz == 0) {
            ux = cx - bx;
            uy = cy - by;
            uz = cz - bz;
            nx = uy * wz - uz * wy;
            ny = uz * wx - ux * wz;
            nz = ux * wy - uy * wx;
        }
        int a = vertex(ax, ay, az, nx, ny, nz), b = vertex(bx, by, bz, nx, ny, nz);
        int c = vertex(cx, cy, cz, nx, ny, nz), d = vertex(dx, dy, dz, nx, ny, nz);
        quad(a, b, c, d);
    }

    /** A flat triangle from three local corners. */
    public void face3(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz) {
        float ux = bx - ax, uy = by - ay, uz = bz - az, wx = cx - ax, wy = cy - ay, wz = cz - az;
        float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
        tri(vertex(ax, ay, az, nx, ny, nz), vertex(bx, by, bz, nx, ny, nz), vertex(cx, cy, cz, nx, ny, nz));
    }

    // ------------------------------------------------------------------ shapes

    /** Axis aligned box from (x0, y0, z0) to (x1, y1, z1); the bottom face only with bottom. */
    public void box(float x0, float y0, float z0, float x1, float y1, float z1, boolean bottom) {
        face(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1); // top (+z): x then y is counterclockwise from above
        face(x1, y1, z0, x0, y1, z0, x0, y1, z1, x1, y1, z1); // +y
        face(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1); // -y
        face(x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1); // +x
        face(x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1); // -x
        if (bottom) face(x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0);
    }

    /** Box centered on (cx, cy) standing on z0, half sizes hx, hy, height h. */
    public void boxC(float cx, float cy, float z0, float hx, float hy, float h) {
        box(cx - hx, cy - hy, z0, cx + hx, cy + hy, z0 + h, false);
    }

    /**
     * Frustum (cylinder or cone) along z from z0 with radii r0 (bottom) and r1 (top) and height h;
     * smooth sides, flat caps (top with top, bottom with bottom).
     */
    public void frustum(float cx, float cy, float z0, float r0, float r1, float h, int seg, boolean top, boolean bottom) {
        float slope = (r0 - r1) / Math.max(1e-4f, h);
        int base = nv;
        for (int k = 0; k <= seg; k++) {
            float a = k * M.TAU / seg, c = M.cos(a), s = M.sin(a);
            float nl = (float) Math.sqrt(1 + slope * slope);
            vertex(cx + c * r0, cy + s * r0, z0, c / nl, s / nl, slope / nl);
            vertex(cx + c * r1, cy + s * r1, z0 + h, c / nl, s / nl, slope / nl);
        }
        for (int k = 0; k < seg; k++) {
            int a = base + k * 2;
            // outward: bottom k, bottom k+1, top k+1 is counterclockwise seen from outside
            quad(a, a + 2, a + 3, a + 1);
        }
        if (top && r1 > 0.01f) disc(cx, cy, z0 + h, r1, seg, true);
        if (bottom && r0 > 0.01f) disc(cx, cy, z0, r0, seg, false);
    }

    public void cylinder(float cx, float cy, float z0, float r, float h, int seg) {
        frustum(cx, cy, z0, r, r, h, seg, true, false);
    }

    /** Flat disc at height z facing up (or down). */
    public void disc(float cx, float cy, float z, float r, int seg, boolean up) {
        float nz = up ? 1 : -1;
        int c = vertex(cx, cy, z, 0, 0, nz);
        int first = nv;
        for (int k = 0; k <= seg; k++) {
            float a = k * M.TAU / seg;
            vertex(cx + M.cos(a) * r, cy + M.sin(a) * r, z, 0, 0, nz);
        }
        for (int k = 0; k < seg; k++) {
            if (up) tri(c, first + k, first + k + 1);
            else tri(c, first + k + 1, first + k);
        }
    }

    /** Ellipsoid centered at (cx, cy, cz) with radii rx, ry, rz; zCut cuts it off below that local z (-1..1, -1: whole). */
    public void ellipsoid(float cx, float cy, float cz, float rx, float ry, float rz, int seg, int rings, float zCut) {
        int base = nv;
        float t0 = (float) Math.acos(M.clamp(zCut, -1f, 1f));
        for (int r = 0; r <= rings; r++) {
            float t = t0 * r / rings; // from the top pole down to the cut
            float st = M.sin(t), ct = M.cos(t);
            for (int k = 0; k <= seg; k++) {
                float a = k * M.TAU / seg, c = M.cos(a), s = M.sin(a);
                float nx = st * c / rx, ny = st * s / ry, nz = ct / rz;
                vertex(cx + rx * st * c, cy + ry * st * s, cz + rz * ct, nx, ny, nz);
            }
        }
        int row = seg + 1;
        for (int r = 0; r < rings; r++) {
            for (int k = 0; k < seg; k++) {
                int a = base + r * row + k, b = a + row;
                // a: upper ring, b: lower ring; outward winding
                quad(a, b, b + 1, a + 1);
            }
        }
        if (zCut > -0.999f) {
            float rr = M.sin(t0);
            if (rr > 0.01f) {
                push();
                translate(cx, cy, cz + rz * M.cos(t0));
                scale(rx, ry, 1);
                disc(0, 0, 0, rr, seg, false);
                pop();
            }
        }
    }

    /** Tube (round rod) from point a to point b with radius r; caps on both ends with caps. */
    public void tube(float ax, float ay, float az, float bx, float by, float bz, float r0, float r1, int seg, boolean caps) {
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (l < 1e-4f) return;
        float wx = dx / l, wy = dy / l, wz = dz / l;
        // a vector across the axis
        float px, py, pz;
        if (Math.abs(wz) < 0.9f) {
            px = -wy;
            py = wx;
            pz = 0;
        } else {
            px = 1;
            py = 0;
            pz = 0;
        }
        float pl = (float) Math.sqrt(px * px + py * py + pz * pz);
        px /= pl;
        py /= pl;
        pz /= pl;
        float qx = wy * pz - wz * py, qy = wz * px - wx * pz, qz = wx * py - wy * px;
        push();
        basis(ax, ay, az, px, py, pz, qx, qy, qz, wx, wy, wz);
        frustum(0, 0, 0, r0, r1, l, seg, caps, caps);
        pop();
    }

    /**
     * A strip with a cross-section profile swept along a polyline on the ground. Profile points are
     * (lateral offset to the right of the direction, height), listed counterclockwise in that plane
     * (lateral to the right, height up), so the outside of each face is to the right of its edge.
     * flat: each face gets its own normals (hard edges), else they are smoothed across the profile.
     */
    public void sweep(float[] path, int np, float[] zs, float[] prof, int nprof, boolean flat) {
        if (np < 2) return;
        // directions and right normals at each point (miter averaged)
        float[] rx = new float[np], ry = new float[np], sc = new float[np];
        for (int i = 0; i < np; i++) {
            int a = Math.max(0, i - 1), b = Math.min(np - 1, i + 1);
            float tx = path[b * 2] - path[a * 2], ty = path[b * 2 + 1] - path[a * 2 + 1];
            float tl = Math.max(1e-4f, M.len(tx, ty));
            tx /= tl;
            ty /= tl;
            rx[i] = -ty;
            ry[i] = tx;
            sc[i] = 1f;
            if (i > 0 && i < np - 1) {
                float ax = path[i * 2] - path[a * 2], ay = path[i * 2 + 1] - path[a * 2 + 1];
                float al = Math.max(1e-4f, M.len(ax, ay));
                float d = (-ay / al) * rx[i] + (ax / al) * ry[i];
                sc[i] = 1f / Math.max(0.5f, d);
            }
        }
        for (int s = 0; s < nprof - 1; s++) {
            float l0 = prof[s * 2], h0 = prof[s * 2 + 1], l1 = prof[s * 2 + 2], h1 = prof[s * 2 + 3];
            // profile edge normal in (lateral, up): the edge goes from 0 to 1; outward is its left side
            float el = l1 - l0, eh = h1 - h0;
            float nl = eh, nh = -el; // rotate (el, eh) by -90 degrees: right side of the edge direction
            float nn = Math.max(1e-4f, M.len(nl, nh));
            nl /= nn;
            nh /= nn;
            int base = nv;
            for (int i = 0; i < np; i++) {
                float x = path[i * 2], y = path[i * 2 + 1], z = zs == null ? 0 : zs[i];
                float k = sc[i];
                float nx = rx[i] * nl, ny = ry[i] * nl;
                vertex(x + rx[i] * l0 * k, y + ry[i] * l0 * k, z + h0, nx, ny, nh);
                vertex(x + rx[i] * l1 * k, y + ry[i] * l1 * k, z + h1, nx, ny, nh);
            }
            for (int i = 0; i < np - 1; i++) {
                int a = base + i * 2;
                // corners: (i, p0), (i, p1), (i+1, p1), (i+1, p0)
                quadOut(a, a + 1, a + 3, a + 2);
            }
        }
    }

    /**
     * A body of revolution about the z axis through (cx, cy, z0): the profile is (radius, height)
     * pairs listed counterclockwise around the cross-section (radius to the right, height up), e.g.
     * from the bottom up along the outside. smooth shares the normals of neighbouring profile edges.
     */
    public void lathe(float cx, float cy, float z0, float[] prof, int np, int seg, boolean smooth) {
        int ne = np - 1;
        float[] en = new float[ne * 2];
        for (int e = 0; e < ne; e++) {
            float dr = prof[e * 2 + 2] - prof[e * 2], dz = prof[e * 2 + 3] - prof[e * 2 + 1];
            float l = Math.max(1e-5f, M.len(dr, dz));
            en[e * 2] = dz / l;
            en[e * 2 + 1] = -dr / l;
        }
        for (int e = 0; e < ne; e++) {
            float r0 = prof[e * 2], h0 = prof[e * 2 + 1], r1 = prof[e * 2 + 2], h1 = prof[e * 2 + 3];
            float n0r = en[e * 2], n0z = en[e * 2 + 1], n1r = n0r, n1z = n0z;
            if (smooth) {
                if (e > 0) {
                    n0r += en[e * 2 - 2];
                    n0z += en[e * 2 - 1];
                }
                if (e < ne - 1) {
                    n1r += en[e * 2 + 2];
                    n1z += en[e * 2 + 3];
                }
            }
            int base = nv;
            for (int k = 0; k <= seg; k++) {
                float a = k * M.TAU / seg, c = M.cos(a), s = M.sin(a);
                vertex(cx + c * r0, cy + s * r0, z0 + h0, c * n0r, s * n0r, n0z);
                vertex(cx + c * r1, cy + s * r1, z0 + h1, c * n1r, s * n1r, n1z);
            }
            for (int k = 0; k < seg; k++) {
                int a = base + k * 2;
                quadOut(a, a + 2, a + 3, a + 1);
            }
        }
    }

    /** A quad whose winding is chosen so its face normal agrees with the vertex normals. */
    public void quadOut(int a, int b, int c, int d) {
        // the diagonals' cross product: robust when two corners coincide
        float ux = f(c, 0) - f(a, 0), uy = f(c, 1) - f(a, 1), uz = f(c, 2) - f(a, 2);
        float wx = f(d, 0) - f(b, 0), wy = f(d, 1) - f(b, 1), wz = f(d, 2) - f(b, 2);
        float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
        float dot = nx * (f(a, 3) + f(c, 3)) + ny * (f(a, 4) + f(c, 4)) + nz * (f(a, 5) + f(c, 5));
        // indices are in world space already: wind without the transform's mirror flip
        if (ni + 6 > ix.length) ix = java.util.Arrays.copyOf(ix, ix.length * 2);
        if (dot >= 0) {
            ix[ni++] = a;
            ix[ni++] = b;
            ix[ni++] = c;
            ix[ni++] = a;
            ix[ni++] = c;
            ix[ni++] = d;
        } else {
            ix[ni++] = a;
            ix[ni++] = c;
            ix[ni++] = b;
            ix[ni++] = a;
            ix[ni++] = d;
            ix[ni++] = c;
        }
    }

    /** A triangle wound to agree with its vertex normals. */
    public void triOut(int a, int b, int c) {
        float ax = f(a, 0), ay = f(a, 1), az = f(a, 2);
        float ux = f(b, 0) - ax, uy = f(b, 1) - ay, uz = f(b, 2) - az;
        float wx = f(c, 0) - ax, wy = f(c, 1) - ay, wz = f(c, 2) - az;
        float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
        float dot = nx * (f(a, 3) + f(b, 3) + f(c, 3)) + ny * (f(a, 4) + f(b, 4) + f(c, 4)) + nz * (f(a, 5) + f(b, 5) + f(c, 5));
        if (ni + 3 > ix.length) ix = java.util.Arrays.copyOf(ix, ix.length * 2);
        ix[ni++] = a;
        if (dot >= 0) {
            ix[ni++] = b;
            ix[ni++] = c;
        } else {
            ix[ni++] = c;
            ix[ni++] = b;
        }
    }

    private float f(int vi, int k) {
        return Float.intBitsToFloat(v[vi * STRIDE + k]);
    }

    // ------------------------------------------------------------------ output

    /** The finished mesh (null if empty). */
    public GlMesh build() {
        if (ni == 0) return null;
        return new GlMesh(STRIDE, java.util.Arrays.copyOf(v, nv * STRIDE), nv, java.util.Arrays.copyOf(ix, ni), ni,
                0, 3, Gl.FLOAT, 0, 0,
                1, 3, Gl.FLOAT, 0, 3,
                2, 4, Gl.UNSIGNED_BYTE, 1, 6,
                3, 4, Gl.UNSIGNED_BYTE, 1, 7);
    }
}
