package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.CarLights;
import de.rccars.flitzer.core.Fx;
import de.rccars.flitzer.core.Proj;

import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

/**
 * The screen shaders of {@link de.rccars.flitzer.core.Shaders} computed on the CPU, line for line, so
 * the desktop screenshots show what Android 13 and newer draws on the GPU. Slow: only used while
 * {@link #preview} is on (the screenshot runs), the desktop window keeps the plain picture.
 */
public final class SoftShaders {
    private SoftShaders() {
    }

    /** Whether the desktop target offers the shader effects. */
    public static volatile boolean preview;
    /** Whether the light on the cars is drawn (off for comparison shots). */
    public static volatile boolean carLights = true;

    // ------------------------------------------------------------------ helpers (as in AGSL)

    private static float fract(float x) {
        return x - (float) Math.floor(x);
    }

    private static float smoothstep(float e0, float e1, float x) {
        float t = clamp((x - e0) / (e1 - e0), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float clamp(float x, float lo, float hi) {
        return x < lo ? lo : (x > hi ? hi : x);
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float hash(float x, float y) {
        return fract((float) Math.sin(x * 127.1f + y * 311.7f) * 43758.5453f);
    }

    private static int[] pixels(BufferedImage img) {
        if (img.getRaster().getDataBuffer() instanceof DataBufferInt
                && (img.getType() == BufferedImage.TYPE_INT_ARGB || img.getType() == BufferedImage.TYPE_INT_RGB)) {
            return ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
        }
        int w = img.getWidth(), h = img.getHeight();
        return img.getRGB(0, 0, w, h, null, 0, w);
    }

    /** Bilinear sample (clamped) of packed pixels at pixel coordinates x, y; out = a, r, g, b in 0..1. */
    private static void sample(int[] px, int w, int h, boolean alpha, float x, float y, float[] out) {
        x -= 0.5f;
        y -= 0.5f;
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        float fx = x - x0, fy = y - y0;
        int xa = Math.max(0, Math.min(w - 1, x0)), xb = Math.max(0, Math.min(w - 1, x0 + 1));
        int ya = Math.max(0, Math.min(h - 1, y0)), yb = Math.max(0, Math.min(h - 1, y0 + 1));
        int c00 = px[ya * w + xa], c10 = px[ya * w + xb], c01 = px[yb * w + xa], c11 = px[yb * w + xb];
        float w00 = (1 - fx) * (1 - fy), w10 = fx * (1 - fy), w01 = (1 - fx) * fy, w11 = fx * fy;
        for (int k = 0; k < 4; k++) {
            int sh = 24 - k * 8;
            float v;
            if (k == 0 && !alpha) v = 255f;
            else v = ((c00 >>> sh) & 0xFF) * w00 + ((c10 >>> sh) & 0xFF) * w10 + ((c01 >>> sh) & 0xFF) * w01
                    + ((c11 >>> sh) & 0xFF) * w11;
            out[k] = v / 255f;
        }
    }

    private static int pack(float a, float r, float g, float b) {
        return (Math.round(clamp(a, 0, 1) * 255) << 24) | (Math.round(clamp(r, 0, 1) * 255) << 16)
                | (Math.round(clamp(g, 0, 1) * 255) << 8) | Math.round(clamp(b, 0, 1) * 255);
    }

    // ------------------------------------------------------------------ ground

    private static BufferedImage maskImg;
    private static int[] maskPx;

    /** Shaders.GROUND: m is the transform from view units to the pixels of src. */
    public static BufferedImage ground(BufferedImage src, Fx fx, AffineTransform m) {
        if (!(fx.mask instanceof J2DImage)) return src;
        BufferedImage mi = ((J2DImage) fx.mask).image;
        if (mi != maskImg) {
            maskPx = pixels(mi).clone();
            maskImg = mi;
        }
        int mw = mi.getWidth(), mh = mi.getHeight();
        int w = src.getWidth(), h = src.getHeight();
        int[] in = pixels(src);
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] out = pixels(dst);
        float scale = (float) m.getScaleX();
        float ox = (float) (-m.getTranslateX() / scale), oy = (float) (-m.getTranslateY() / scale);
        float time = fx.time;
        float skyR = ((fx.sky >> 16) & 0xFF) / 255f, skyG = ((fx.sky >> 8) & 0xFF) / 255f, skyB = (fx.sky & 0xFF) / 255f;
        float[] mk = new float[4], c = new float[4];
        // half vector for the glints
        float hx0 = fx.sunX * 0.75f, hy0 = fx.sunY * 0.75f - 0.3f, hz0 = 1f;
        float hl = (float) Math.sqrt(hx0 * hx0 + hy0 * hy0 + hz0 * hz0);
        float hx = hx0 / hl, hy = hy0 / hl, hz = hz0 / hl;
        float[] wd = {0.80f, 0.60f, 0.21f, 1.00f, 1.7f, -0.45f, 0.89f, 0.33f, 0.55f, 2.3f, 0.97f, -0.24f, 0.52f, 0.30f, 3.1f,
                -0.70f, -0.71f, 0.83f, 0.16f, 4.3f};
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                float px = x + 0.5f, py = y + 0.5f;
                float wx = ox + px / scale, wy = oy + py / scale;
                sample(maskPx, mw, mh, false, (wx - fx.maskX0) * fx.maskQ, (wy - fx.maskY0) * fx.maskQ, mk);
                float water = mk[1], depth = mk[2], road = mk[3] * fx.rain;
                if (water < 0.004f && road < 0.004f) {
                    out[i] = in[i];
                    continue;
                }
                float offX = 0, offY = 0, sheen = 0, glint = 0;
                if (water >= 0.004f) {
                    float vx = 0, vy = 0, vz = 0;
                    for (int k = 0; k < 4; k++) {
                        float dx = wd[k * 5], dy = wd[k * 5 + 1], kk = wd[k * 5 + 2], a = wd[k * 5 + 3], sp = wd[k * 5 + 4];
                        float ph = (dx * wx + dy * wy) * kk + time * sp;
                        float cs = (float) Math.cos(ph);
                        vx += dx * a * kk * cs;
                        vy += dy * a * kk * cs;
                        vz += a * (float) Math.sin(ph);
                    }
                    float amp = (1.1f + 1.8f * depth) * water;
                    offX += vx * amp;
                    offY += vy * amp;
                    float nx = -vx * 2.4f, ny = -vy * 2.4f, nz = 1f;
                    float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                    nx /= nl;
                    ny /= nl;
                    nz /= nl;
                    float d = Math.max(nx * hx + ny * hy + nz * hz, 0f);
                    glint = (float) Math.pow(d, 140.0) * water * (1f - 0.75f * fx.night);
                    sheen = (0.07f + 0.15f * depth) * water * clamp(0.7f + 1.2f * ny, 0f, 1.6f);
                }
                if (road >= 0.004f) {
                    float gx = wx / 7f, gy = wy / 7f;
                    float cx = (float) Math.floor(gx), cy = (float) Math.floor(gy);
                    float fxx = gx - cx, fyy = gy - cy;
                    float h0 = hash(cx, cy);
                    float ph = fract(time * 0.9f + h0);
                    float cenX = hash(cx + 3.1f, cy + 3.1f) * 0.3f + 0.35f, cenY = hash(cx + 7.7f, cy + 7.7f) * 0.3f + 0.35f;
                    float dx = (fxx - cenX) * 7f, dy = (fyy - cenY) * 7f;
                    float r = (float) Math.sqrt(dx * dx + dy * dy) + 0.0001f;
                    float xx = (r - ph * 2.2f) * 1.8f;
                    float k = (float) Math.exp(-xx * xx) * (1f - ph) * road * (hash(cx + 11.3f, cy + 11.3f) >= 0.35f ? 1f : 0f);
                    offX += dx / r * k * 0.8f;
                    offY += dy / r * k * 0.8f;
                    sheen += k * 0.22f;
                }
                sample(in, w, h, true, px + offX * scale, py + offY * scale, c);
                float sh = clamp(sheen, 0f, 1f);
                float r = mix(c[1], skyR, sh) + glint, g = mix(c[2], skyG, sh) + glint * 0.97f, b = mix(c[3], skyB, sh) + glint * 0.88f;
                out[i] = pack(c[0], r, g, b);
            }
        }
        return dst;
    }

    // ------------------------------------------------------------------ scene

    /** Shaders.BRIGHT, blurred and screened onto the scene, then Shaders.GRADE. */
    public static BufferedImage scene(BufferedImage src, Fx fx, AffineTransform m) {
        int w = src.getWidth(), h = src.getHeight();
        int[] in = pixels(src);
        int[] lit = in;
        if (fx.bloom > 0.01f) {
            float[] br = bright(in, w, h, fx.bloomThreshold, fx.bloom);
            float sigma = 0.57735f * Math.max(4f, h * 0.014f) + 0.5f;
            int[] glow = blur(br, w, h, sigma);
            lit = new int[w * h];
            for (int i = 0; i < lit.length; i++) {
                int a = in[i], b = glow[i];
                int r = 255 - (255 - ((a >> 16) & 0xFF)) * (255 - ((b >> 16) & 0xFF)) / 255;
                int g = 255 - (255 - ((a >> 8) & 0xFF)) * (255 - ((b >> 8) & 0xFF)) / 255;
                int bl = 255 - (255 - (a & 0xFF)) * (255 - (b & 0xFF)) / 255;
                lit[i] = 0xFF000000 | (r << 16) | (g << 8) | bl;
            }
        }
        float s = (float) m.getScaleX(), tx = (float) m.getTranslateX(), ty = (float) m.getTranslateY();
        float[][] shocks = new float[4][4];
        for (int k = 0; k < fx.shocks && k < 4; k++) {
            shocks[k][0] = fx.shock[k * 4] * s + tx;
            shocks[k][1] = fx.shock[k * 4 + 1] * s + ty;
            shocks[k][2] = fx.shock[k * 4 + 2] * s;
            shocks[k][3] = fx.shock[k * 4 + 3] * s;
        }
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        int[] out = pixels(dst);
        float[] c = new float[4];
        float time = fx.time;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float px = x + 0.5f, py = y + 0.5f;
                float qx = px, qy = py;
                for (int k = 0; k < 4; k++) {
                    float[] sk = shocks[k];
                    if (sk[3] <= 0) continue;
                    float dx = px - sk[0], dy = py - sk[1];
                    float r = (float) Math.sqrt(dx * dx + dy * dy) + 0.001f;
                    float xx = (r - sk[2]) / (0.18f * sk[2] + 6f);
                    float f = (float) Math.exp(-xx * xx) * xx * sk[3];
                    qx -= dx / r * f;
                    qy -= dy / r * f;
                }
                float rim = 0;
                if (fx.lensRain > 0) {
                    float size = h * 0.17f;
                    float gx = px / size, gy = py / size;
                    float cx = (float) Math.floor(gx), cy = (float) Math.floor(gy);
                    float fxx = gx - cx, fyy = gy - cy;
                    float life = fract(time * 0.11f + hash(cx, cy));
                    float cenX = 0.3f + 0.4f * hash(cx + 1.7f, cy + 1.7f);
                    float cenY = 0.25f + 0.35f * hash(cx + 4.3f, cy + 4.3f) + life * 0.2f;
                    float drop = hash(cx + 2.9f, cy + 2.9f) >= 0.62f ? 1f : 0f;
                    float r = 0.08f + 0.1f * hash(cx + 9.1f, cy + 9.1f);
                    float dx = fxx - cenX, dy = (fyy - cenY) * 0.85f;
                    float dist = (float) Math.sqrt(dx * dx + dy * dy);
                    float fade = smoothstep(0f, 0.12f, life) * (1f - smoothstep(0.75f, 1f, life)) * fx.lensRain * drop;
                    float inside = (1f - smoothstep(r * 0.82f, r, dist)) * fade;
                    qx -= dx * (inside * size * 0.9f);
                    qy -= dy * (inside * size * 0.9f);
                    rim = smoothstep(r * 0.55f, r * 0.95f, dist) * inside;
                }
                sample(lit, w, h, false, qx, qy, c);
                float r = c[1], g = c[2], b = c[3];
                float l = 0.299f * r + 0.587f * g + 0.114f * b;
                r = clamp(mix(l, r, fx.saturation), 0, 1);
                g = clamp(mix(l, g, fx.saturation), 0, 1);
                b = clamp(mix(l, b, fx.saturation), 0, 1);
                r = mix(r, r * r * (3 - 2 * r), fx.contrast);
                g = mix(g, g * g * (3 - 2 * g), fx.contrast);
                b = mix(b, b * b * (3 - 2 * b), fx.contrast);
                l = 0.299f * r + 0.587f * g + 0.114f * b;
                float t = smoothstep(0.1f, 0.9f, l);
                r *= mix(fx.shadowTint[0], fx.lightTint[0], t);
                g *= mix(fx.shadowTint[1], fx.lightTint[1], t);
                b *= mix(fx.shadowTint[2], fx.lightTint[2], t);
                r += rim * 0.18f;
                g += rim * 0.2f;
                b += rim * 0.22f;
                float vx = (px / w - 0.5f) * ((float) w / h), vy = py / h - 0.5f;
                float vig = 1f - fx.vignette * smoothstep(0.35f, 1.05f, (float) Math.sqrt(vx * vx + vy * vy));
                out[y * w + x] = pack(1f, r * vig, g * vig, b * vig) & 0xFFFFFF;
            }
        }
        return dst;
    }

    /** Shaders.BRIGHT: rgb in 0..255 (as floats), packed r, g, b per pixel. */
    private static float[] bright(int[] in, int w, int h, float threshold, float strength) {
        float[] out = new float[w * h * 3];
        for (int i = 0; i < w * h; i++) {
            int c = in[i];
            float r = ((c >> 16) & 0xFF) / 255f, g = ((c >> 8) & 0xFF) / 255f, b = (c & 0xFF) / 255f;
            float l = Math.max(r, Math.max(g, b));
            float k = smoothstep(threshold, 1f, l) * strength;
            out[i * 3] = r * k * 255f;
            out[i * 3 + 1] = g * k * 255f;
            out[i * 3 + 2] = b * k * 255f;
        }
        return out;
    }

    /** Gaussian-like blur (three box passes at quarter size, scaled back up). */
    private static int[] blur(float[] rgb, int w, int h, float sigma) {
        int f = 4, sw = Math.max(1, w / f), sh = Math.max(1, h / f);
        float[] small = new float[sw * sh * 3];
        for (int y = 0; y < sh; y++)
            for (int x = 0; x < sw; x++) {
                float r = 0, g = 0, b = 0;
                int n = 0;
                for (int yy = y * f; yy < Math.min(h, y * f + f); yy++)
                    for (int xx = x * f; xx < Math.min(w, x * f + f); xx++) {
                        int o = (yy * w + xx) * 3;
                        r += rgb[o];
                        g += rgb[o + 1];
                        b += rgb[o + 2];
                        n++;
                    }
                int o = (y * sw + x) * 3;
                small[o] = r / n;
                small[o + 1] = g / n;
                small[o + 2] = b / n;
            }
        float s = sigma / f;
        int rad = Math.max(1, Math.round((float) Math.sqrt(12 * s * s / 3 + 1) / 2));
        float[] tmp = new float[small.length];
        for (int pass = 0; pass < 3; pass++) {
            boxH(small, tmp, sw, sh, rad);
            boxV(tmp, small, sw, sh, rad);
        }
        int[] out = new int[w * h];
        float[] c = new float[3];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                float sx = (x + 0.5f) / f - 0.5f, sy = (y + 0.5f) / f - 0.5f;
                int x0 = (int) Math.floor(sx), y0 = (int) Math.floor(sy);
                float fx = sx - x0, fy = sy - y0;
                int xa = Math.max(0, Math.min(sw - 1, x0)), xb = Math.max(0, Math.min(sw - 1, x0 + 1));
                int ya = Math.max(0, Math.min(sh - 1, y0)), yb = Math.max(0, Math.min(sh - 1, y0 + 1));
                for (int k = 0; k < 3; k++) {
                    c[k] = small[(ya * sw + xa) * 3 + k] * (1 - fx) * (1 - fy) + small[(ya * sw + xb) * 3 + k] * fx * (1 - fy)
                            + small[(yb * sw + xa) * 3 + k] * (1 - fx) * fy + small[(yb * sw + xb) * 3 + k] * fx * fy;
                }
                out[y * w + x] = 0xFF000000 | (Math.min(255, Math.round(c[0])) << 16) | (Math.min(255, Math.round(c[1])) << 8)
                        | Math.min(255, Math.round(c[2]));
            }
        return out;
    }

    private static void boxH(float[] in, float[] out, int w, int h, int r) {
        float n = 2 * r + 1;
        for (int y = 0; y < h; y++)
            for (int k = 0; k < 3; k++) {
                float acc = 0;
                for (int x = -r; x <= r; x++) acc += in[(y * w + Math.max(0, Math.min(w - 1, x))) * 3 + k];
                for (int x = 0; x < w; x++) {
                    out[(y * w + x) * 3 + k] = acc / n;
                    acc += in[(y * w + Math.min(w - 1, x + r + 1)) * 3 + k] - in[(y * w + Math.max(0, x - r)) * 3 + k];
                }
            }
    }

    private static void boxV(float[] in, float[] out, int w, int h, int r) {
        float n = 2 * r + 1;
        for (int x = 0; x < w; x++)
            for (int k = 0; k < 3; k++) {
                float acc = 0;
                for (int y = -r; y <= r; y++) acc += in[(Math.max(0, Math.min(h - 1, y)) * w + x) * 3 + k];
                for (int y = 0; y < h; y++) {
                    out[(y * w + x) * 3 + k] = acc / n;
                    acc += in[(Math.min(h - 1, y + r + 1) * w + x) * 3 + k] - in[(Math.max(0, y - r) * w + x) * 3 + k];
                }
            }
    }

    // ------------------------------------------------------------------ lit car pictures (CAR_LIGHT)

    /** Bilinear sample (clamped) with premultiplied alpha; out = a, r*a, g*a, b*a in 0..1. */
    private static void samplePremul(int[] px, int w, int h, float x, float y, float[] out) {
        x -= 0.5f;
        y -= 0.5f;
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        float fx = x - x0, fy = y - y0;
        int xa = Math.max(0, Math.min(w - 1, x0)), xb = Math.max(0, Math.min(w - 1, x0 + 1));
        int ya = Math.max(0, Math.min(h - 1, y0)), yb = Math.max(0, Math.min(h - 1, y0 + 1));
        out[0] = out[1] = out[2] = out[3] = 0f;
        tap(px[ya * w + xa], (1 - fx) * (1 - fy), out);
        tap(px[ya * w + xb], fx * (1 - fy), out);
        tap(px[yb * w + xa], (1 - fx) * fy, out);
        tap(px[yb * w + xb], fx * fy, out);
    }

    private static void tap(int c, float wt, float[] out) {
        float a = (c >>> 24) / 255f * wt;
        out[0] += a;
        out[1] += ((c >> 16) & 0xFF) / 255f * a;
        out[2] += ((c >> 8) & 0xFF) / 255f * a;
        out[3] += (c & 0xFF) / 255f * a;
    }

    /**
     * The car picture ci stretched over (dx, dy, dw, dh) and lit through the normal picture ni over
     * (nx, ny, nw, nh), drawn with transform t: returns the device pixels around it (origin receives
     * their top left corner), or null if nothing shows.
     */
    public static BufferedImage carLight(BufferedImage ci, float dx, float dy, float dw, float dh, BufferedImage ni, float nx,
                                         float ny, float nw, float nh, CarLights l, AffineTransform t, int[] origin) {
        java.awt.geom.Rectangle2D b = t.createTransformedShape(new java.awt.geom.Rectangle2D.Float(dx, dy, dw, dh))
                .getBounds2D();
        int x0 = (int) Math.floor(b.getMinX()), y0 = (int) Math.floor(b.getMinY());
        int x1 = (int) Math.ceil(b.getMaxX()), y1 = (int) Math.ceil(b.getMaxY());
        x0 = Math.max(x0, -16);
        y0 = Math.max(y0, -16);
        x1 = Math.min(x1, x0 + 4096);
        y1 = Math.min(y1, y0 + 4096);
        int bw = x1 - x0, bh = y1 - y0;
        if (bw <= 0 || bh <= 0) return null;
        AffineTransform inv;
        try {
            inv = t.createInverse();
        } catch (java.awt.geom.NoninvertibleTransformException e) {
            return null;
        }
        int cw = ci.getWidth(), ch = ci.getHeight(), nwp = ni.getWidth(), nhp = ni.getHeight();
        int[] cp = pixels(ci), np = pixels(ni);
        BufferedImage out = new BufferedImage(bw, bh, BufferedImage.TYPE_INT_ARGB);
        int[] op = ((DataBufferInt) out.getRaster().getDataBuffer()).getData();
        float[] c = new float[4], e = new float[4];
        double[] pt = new double[2];
        float vy = Proj.CY, vz = Proj.CZ;
        for (int y = 0; y < bh; y++) {
            for (int x = 0; x < bw; x++) {
                pt[0] = x0 + x + 0.5;
                pt[1] = y0 + y + 0.5;
                inv.transform(pt, 0, pt, 0, 1);
                float px = (float) pt[0], py = (float) pt[1];
                if (px < dx || py < dy || px >= dx + dw || py >= dy + dh) continue;
                samplePremul(cp, cw, ch, (px - dx) / dw * cw, (py - dy) / dh * ch, c);
                if (c[0] < 0.004f) continue;
                samplePremul(np, nwp, nhp, (px - nx) / nw * nwp, (py - ny) / nh * nhp, e);
                float ea = Math.max(e[0], 0.004f);
                float na = e[1] / ea * 2f - 1f, nb = e[2] / ea * 2f - 1f, mat = e[3] / ea;
                float nv = (float) Math.sqrt(Math.max(0f, 1f - na * na - nb * nb));
                float n0 = na, n1 = nb * vz + nv * vy, n2 = nv * vz - nb * vy;
                float gloss = (mat < 0.2f ? 0.1f : (mat < 0.55f ? 0.8f : 1.2f)) * l.shine;
                float lit = (mat >= 0.85f ? 0f : 1f) * (e[0] >= 0.004f ? 1f : 0f);
                float p0 = px, p1 = (py + Proj.H * l.zMid) / Proj.K, p2 = l.zMid;
                float dr = 0, dg = 0, db = 0, sr = 0, sg = 0, sb = 0;
                for (int i = 0; i < l.n; i++) {
                    int o = i * 4;
                    float str = l.col[o + 3];
                    if (str <= 0f) continue;
                    float lx = l.pos[o] - p0, ly = l.pos[o + 1] - p1, lz = l.pos[o + 2] - p2;
                    float d = (float) Math.sqrt(lx * lx + ly * ly + lz * lz) + 0.001f;
                    lx /= d;
                    ly /= d;
                    lz /= d;
                    float r = Math.max(1f, l.pos[o + 3]);
                    float att = str / (1f + d * d / (r * r));
                    float nl = n0 * lx + n1 * ly + n2 * lz;
                    float wrap = Math.max((nl + 0.3f) / 1.3f, 0f) * att;
                    dr += l.col[o] * wrap;
                    dg += l.col[o + 1] * wrap;
                    db += l.col[o + 2] * wrap;
                    float hx = lx, hy = ly + vy, hz = lz + vz;
                    float hl = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
                    float nh2 = hl > 0f ? (n0 * hx + n1 * hy + n2 * hz) / hl : 0f;
                    float sp = (float) Math.pow(Math.max(nh2, 0f), 40.0) * gloss * (nl >= 0f ? 1f : 0f) * att;
                    sr += l.col[o] * sp;
                    sg += l.col[o + 1] * sp;
                    sb += l.col[o + 2] * sp;
                }
                float a = c[0];
                float cr = Math.min(a, c[1] + (c[1] * dr * 1.2f + sr * a) * lit);
                float cg = Math.min(a, c[2] + (c[2] * dg * 1.2f + sg * a) * lit);
                float cb = Math.min(a, c[3] + (c[3] * db * 1.2f + sb * a) * lit);
                op[y * bw + x] = pack(a, cr / a, cg / a, cb / a);
            }
        }
        origin[0] = x0;
        origin[1] = y0;
        return out;
    }
}
