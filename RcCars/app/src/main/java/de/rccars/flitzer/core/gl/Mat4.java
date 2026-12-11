package de.rccars.flitzer.core.gl;

/** 4x4 matrices in column-major float arrays (as GL wants them), allocation free. */
public final class Mat4 {
    private static final float[] T = new float[16];

    private Mat4() {
    }

    public static float[] identity(float[] m) {
        java.util.Arrays.fill(m, 0f);
        m[0] = m[5] = m[10] = m[15] = 1f;
        return m;
    }

    /** out = a * b (out may be a or b). */
    public static float[] mul(float[] out, float[] a, float[] b) {
        float[] r = new float[16];
        for (int c = 0; c < 4; c++) {
            for (int rr = 0; rr < 4; rr++) {
                float s = 0;
                for (int k = 0; k < 4; k++) s += a[k * 4 + rr] * b[c * 4 + k];
                r[c * 4 + rr] = s;
            }
        }
        System.arraycopy(r, 0, out, 0, 16);
        return out;
    }

    /** m = m * translate(x, y, z). */
    public static void translate(float[] m, float x, float y, float z) {
        for (int r = 0; r < 4; r++) m[12 + r] += m[r] * x + m[4 + r] * y + m[8 + r] * z;
    }

    /** m = m * scale(x, y, z). */
    public static void scale(float[] m, float x, float y, float z) {
        for (int r = 0; r < 4; r++) {
            m[r] *= x;
            m[4 + r] *= y;
            m[8 + r] *= z;
        }
    }

    /** m = m * rotation about the axis (x, y, z) (normalized) by a radians. */
    public static void rotate(float[] m, float a, float x, float y, float z) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a), t = 1 - c;
        float[] r;
        synchronized (T) {
            r = T;
            identity(r);
            r[0] = t * x * x + c;
            r[1] = t * x * y + s * z;
            r[2] = t * x * z - s * y;
            r[4] = t * x * y - s * z;
            r[5] = t * y * y + c;
            r[6] = t * y * z + s * x;
            r[8] = t * x * z + s * y;
            r[9] = t * y * z - s * x;
            r[10] = t * z * z + c;
            mul(m, m, r);
        }
    }

    public static float[] perspective(float[] m, float fovY, float aspect, float near, float far) {
        float f = (float) (1.0 / Math.tan(fovY / 2));
        java.util.Arrays.fill(m, 0f);
        m[0] = f / aspect;
        m[5] = f;
        m[10] = (far + near) / (near - far);
        m[11] = -1f;
        m[14] = 2 * far * near / (near - far);
        return m;
    }

    public static float[] ortho(float[] m, float l, float r, float b, float t, float n, float f) {
        java.util.Arrays.fill(m, 0f);
        m[0] = 2 / (r - l);
        m[5] = 2 / (t - b);
        m[10] = -2 / (f - n);
        m[12] = -(r + l) / (r - l);
        m[13] = -(t + b) / (t - b);
        m[14] = -(f + n) / (f - n);
        m[15] = 1f;
        return m;
    }

    /** A view matrix looking from eye at the target with the given up direction. */
    public static float[] lookAt(float[] m, float ex, float ey, float ez, float tx, float ty, float tz, float ux, float uy, float uz) {
        float fx = tx - ex, fy = ty - ey, fz = tz - ez;
        float fl = (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
        fx /= fl;
        fy /= fl;
        fz /= fl;
        float sx = fy * uz - fz * uy, sy = fz * ux - fx * uz, sz = fx * uy - fy * ux;
        float sl = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
        sx /= sl;
        sy /= sl;
        sz /= sl;
        float vx = sy * fz - sz * fy, vy = sz * fx - sx * fz, vz = sx * fy - sy * fx;
        m[0] = sx;
        m[4] = sy;
        m[8] = sz;
        m[1] = vx;
        m[5] = vy;
        m[9] = vz;
        m[2] = -fx;
        m[6] = -fy;
        m[10] = -fz;
        m[3] = m[7] = m[11] = 0f;
        m[12] = -(sx * ex + sy * ey + sz * ez);
        m[13] = -(vx * ex + vy * ey + vz * ez);
        m[14] = fx * ex + fy * ey + fz * ez;
        m[15] = 1f;
        return m;
    }

    /** General inverse; returns false (and leaves out unchanged) if m is singular. */
    public static boolean invert(float[] out, float[] m) {
        float[] inv = new float[16];
        inv[0] = m[5] * m[10] * m[15] - m[5] * m[11] * m[14] - m[9] * m[6] * m[15] + m[9] * m[7] * m[14] + m[13] * m[6] * m[11] - m[13] * m[7] * m[10];
        inv[4] = -m[4] * m[10] * m[15] + m[4] * m[11] * m[14] + m[8] * m[6] * m[15] - m[8] * m[7] * m[14] - m[12] * m[6] * m[11] + m[12] * m[7] * m[10];
        inv[8] = m[4] * m[9] * m[15] - m[4] * m[11] * m[13] - m[8] * m[5] * m[15] + m[8] * m[7] * m[13] + m[12] * m[5] * m[11] - m[12] * m[7] * m[9];
        inv[12] = -m[4] * m[9] * m[14] + m[4] * m[10] * m[13] + m[8] * m[5] * m[14] - m[8] * m[6] * m[13] - m[12] * m[5] * m[10] + m[12] * m[6] * m[9];
        inv[1] = -m[1] * m[10] * m[15] + m[1] * m[11] * m[14] + m[9] * m[2] * m[15] - m[9] * m[3] * m[14] - m[13] * m[2] * m[11] + m[13] * m[3] * m[10];
        inv[5] = m[0] * m[10] * m[15] - m[0] * m[11] * m[14] - m[8] * m[2] * m[15] + m[8] * m[3] * m[14] + m[12] * m[2] * m[11] - m[12] * m[3] * m[10];
        inv[9] = -m[0] * m[9] * m[15] + m[0] * m[11] * m[13] + m[8] * m[1] * m[15] - m[8] * m[3] * m[13] - m[12] * m[1] * m[11] + m[12] * m[3] * m[9];
        inv[13] = m[0] * m[9] * m[14] - m[0] * m[10] * m[13] - m[8] * m[1] * m[14] + m[8] * m[2] * m[13] + m[12] * m[1] * m[10] - m[12] * m[2] * m[9];
        inv[2] = m[1] * m[6] * m[15] - m[1] * m[7] * m[14] - m[5] * m[2] * m[15] + m[5] * m[3] * m[14] + m[13] * m[2] * m[7] - m[13] * m[3] * m[6];
        inv[6] = -m[0] * m[6] * m[15] + m[0] * m[7] * m[14] + m[4] * m[2] * m[15] - m[4] * m[3] * m[14] - m[12] * m[2] * m[7] + m[12] * m[3] * m[6];
        inv[10] = m[0] * m[5] * m[15] - m[0] * m[7] * m[13] - m[4] * m[1] * m[15] + m[4] * m[3] * m[13] + m[12] * m[1] * m[7] - m[12] * m[3] * m[5];
        inv[14] = -m[0] * m[5] * m[14] + m[0] * m[6] * m[13] + m[4] * m[1] * m[14] - m[4] * m[2] * m[13] - m[12] * m[1] * m[6] + m[12] * m[2] * m[5];
        inv[3] = -m[1] * m[6] * m[11] + m[1] * m[7] * m[10] + m[5] * m[2] * m[11] - m[5] * m[3] * m[10] - m[9] * m[2] * m[7] + m[9] * m[3] * m[6];
        inv[7] = m[0] * m[6] * m[11] - m[0] * m[7] * m[10] - m[4] * m[2] * m[11] + m[4] * m[3] * m[10] + m[8] * m[2] * m[7] - m[8] * m[3] * m[6];
        inv[11] = -m[0] * m[5] * m[11] + m[0] * m[7] * m[9] + m[4] * m[1] * m[11] - m[4] * m[3] * m[9] - m[8] * m[1] * m[7] + m[8] * m[3] * m[5];
        inv[15] = m[0] * m[5] * m[10] - m[0] * m[6] * m[9] - m[4] * m[1] * m[10] + m[4] * m[2] * m[9] + m[8] * m[1] * m[6] - m[8] * m[2] * m[5];
        float det = m[0] * inv[0] + m[1] * inv[4] + m[2] * inv[8] + m[3] * inv[12];
        if (Math.abs(det) < 1e-20f) return false;
        det = 1f / det;
        for (int i = 0; i < 16; i++) out[i] = inv[i] * det;
        return true;
    }

    /** Transforms the point (x, y, z, 1); out gets x, y, z, w. */
    public static void apply(float[] m, float x, float y, float z, float[] out) {
        float rx = m[0] * x + m[4] * y + m[8] * z + m[12];
        float ry = m[1] * x + m[5] * y + m[9] * z + m[13];
        float rz = m[2] * x + m[6] * y + m[10] * z + m[14];
        float rw = m[3] * x + m[7] * y + m[11] * z + m[15];
        out[0] = rx;
        out[1] = ry;
        out[2] = rz;
        out[3] = rw;
    }

    /** out = m * (x, y, z, w). */
    public static void apply4(float[] m, float x, float y, float z, float w, float[] out) {
        float rx = m[0] * x + m[4] * y + m[8] * z + m[12] * w;
        float ry = m[1] * x + m[5] * y + m[9] * z + m[13] * w;
        float rz = m[2] * x + m[6] * y + m[10] * z + m[14] * w;
        float rw = m[3] * x + m[7] * y + m[11] * z + m[15] * w;
        out[0] = rx;
        out[1] = ry;
        out[2] = rz;
        out[3] = rw;
    }
}
