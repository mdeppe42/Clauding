package de.rccars.flitzer.core;

import de.rccars.flitzer.core.gl.Gl;
import de.rccars.flitzer.core.gl.GlGfx;
import de.rccars.flitzer.core.gl.GlMesh;
import de.rccars.flitzer.core.gl.GlProgram;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * The ground of the 3D world: the track's procedural ground seen straight from above, rendered
 * into texture tiles while the race loads (with the flat decorations painted on), laid on the
 * ground and on the earth humps, lit per pixel with the sun's shadows. A small tiling detail
 * texture adds grain and bumps up close and makes the water ripple; a coarse map tells the shader
 * where water and road are.
 */
public final class Ground3 {
    private static final int TILE_PX = 1024;
    /** Texels per unit of the material map. */
    private static final float MASK_Q = 0.5f;
    private static final int DETAIL = 256;

    private final Platform platform;
    private final Track track;
    private final Scenery scenery;
    private final Theme th;
    public final float x0, y0, w, h, q;
    private final float tw;
    private final int cols, rows;
    private final GImage[] tileImg;
    private final int[] tileTex;
    private int[] mask;
    private int maskW, maskH;
    private int[] detail;
    public int weather;
    private final java.util.concurrent.atomic.AtomicInteger next = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger built = new java.util.concurrent.atomic.AtomicInteger();
    private volatile boolean cancelled;

    public Ground3(Platform p, Track t, Scenery sc, float texelsPerUnit) {
        platform = p;
        track = t;
        scenery = sc;
        th = sc.theme;
        x0 = -260;
        y0 = -320;
        w = t.worldW + 520;
        h = t.worldH + 580;
        float qq = Math.min(texelsPerUnit, M.sqrt(12_000_000f / (w * h)));
        q = M.clamp(qq, 0.4f, 2f);
        tw = TILE_PX / q;
        cols = (int) Math.ceil(w / tw);
        rows = (int) Math.ceil(h / tw);
        tileImg = new GImage[cols * rows];
        tileTex = new int[cols * rows];
    }

    public boolean done() {
        return built.get() >= tileImg.length + 1;
    }

    public float progress() {
        return built.get() / (float) (tileImg.length + 1);
    }

    public void cancel() {
        cancelled = true;
    }

    public boolean cancelled() {
        return cancelled;
    }

    // ------------------------------------------------------------------ building (any thread)

    /** Renders tiles until none is left; can run in several threads at once. Job 0 is the material and detail maps. */
    public void work() {
        GroundPainter gp = new GroundPainter(track);
        gp.weather = weather;
        gp.topDown = true;
        int[] buf = new int[TILE_PX * TILE_PX];
        while (!cancelled) {
            int i = next.getAndIncrement();
            if (i > tileImg.length) break;
            if (i == tileImg.length) {
                buildMaps(gp);
            } else {
                tileImg[i] = renderTile(gp, i, buf);
            }
            built.incrementAndGet();
        }
    }

    public void buildAll(int threads) {
        Thread[] helpers = new Thread[Math.max(0, threads - 1)];
        for (int k = 0; k < helpers.length; k++) {
            helpers[k] = new Thread(new Runnable() {
                @Override
                public void run() {
                    work();
                }
            }, "ground-" + k);
            helpers[k].setPriority(Thread.NORM_PRIORITY - 1);
            helpers[k].start();
        }
        work();
        for (int k = 0; k < helpers.length; k++) {
            try {
                helpers[k].join();
            } catch (InterruptedException e) {
                cancelled = true;
                Thread.currentThread().interrupt();
            }
        }
    }

    private GImage renderTile(GroundPainter gp, int i, int[] buf) {
        int c = i % cols, r = i / cols;
        float tx0 = x0 + c * tw, ty0 = y0 + r * tw;
        Track t = track;
        float inv = 1f / q;
        for (int y = 0; y < TILE_PX; y++) {
            float wy = ty0 + (y + 0.5f) * inv;
            int o = y * TILE_PX;
            boolean rowOut = wy < 0 || wy > t.worldH;
            int gy = Math.round(wy * 1.25f);
            for (int x = 0; x < TILE_PX; x++) {
                float wx = tx0 + (x + 0.5f) * inv;
                if (rowOut || wx < 0 || wx > t.worldW) {
                    buf[o + x] = th.background;
                    continue;
                }
                buf[o + x] = gp.shade(wx, wy, Math.round(wx * 1.25f), gy);
            }
            if (cancelled) return null;
        }
        GImage img = platform.createImage(TILE_PX, TILE_PX, true);
        img.setPixels(buf, 0, 0, TILE_PX, TILE_PX);
        Gfx g = img.graphics();
        g.save();
        g.scale(q, q);
        g.translate(-tx0, -ty0);
        float l = tx0, top = ty0, rr = tx0 + tw, b = ty0 + tw;
        g.clipRect(l, top, rr, b);
        synchronized (TrackTiles.LOCK) {
            paintFlat(g, gp, l, top, rr, b);
        }
        g.restore();
        img.finishDrawing();
        return img;
    }

    /** What lies flat on the ground, in ground coordinates. */
    private void paintFlat(Gfx g, GroundPainter gp, float l, float top, float r, float b) {
        Track t = track;
        float W = Track.WALL, ww = t.worldW, wh = t.worldH;
        // the band outside the world's walls
        g.setColor(th.border1);
        g.fillRect(-600, -600, ww + 600, W);
        g.fillRect(-600, wh - W, ww + 600, wh + 600);
        g.fillRect(-600, 0, W, wh);
        g.fillRect(ww - W, 0, ww + 600, wh);
        gp.decals(g, l - 50, top - 50, r + 50, b + 120);
        // the old painters draw flat things in the oblique view: squash it back to the ground
        g.save();
        g.scale(1, 1f / Proj.K);
        float vt = top * Proj.K, vb = b * Proj.K;
        for (int k = 0; k < t.tunnelRanges.size(); k++) {
            int[] tr = t.tunnelRanges.get(k);
            StructurePainter.tunnelFloor(g, t, tr[0], tr[1]);
        }
        float m = 260;
        for (int i = 0; i < t.obstacles.size(); i++) {
            Obstacle o = t.obstacles.get(i);
            if (o.dynamic()) continue;
            float vy = o.y * Proj.K;
            if (o.x < l - m || o.x > r + m || vy < vt - m || vy > vb + m) continue;
            if (Obj3.has(o)) contactShade(g, o);
            else PropPainter.shadow(g, o);
        }
        TrackTiles.contactShadows(g, t, l, vt, r, vb);
        for (int i = 0; i < scenery.flat.size(); i++) {
            Obstacle o = scenery.flat.get(i);
            if (Obj3.has(o)) continue;
            float vy = o.y * Proj.K;
            float e = o.extent() + 30;
            if (o.x < l - e || o.x > r + e || vy < vt - e || vy > vb + e) continue;
            PropPainter.draw(g, o, 0);
        }
        for (int i = 0; i < t.critterSpawns.size(); i++) {
            float[] cs = t.critterSpawns.get(i);
            int type = (int) cs[0];
            if (type == Critter.MOLE || type == Critter.HAND) CritterPainter.mound(g, type, cs[1], cs[2], 14);
        }
        g.restore();
    }

    /** Soft darkening of the ground right around a modelled object (where the sky is hidden). */
    private static void contactShade(Gfx g, Obstacle o) {
        float a = M.clamp(0.12f + o.height * 0.0016f, 0.12f, 0.3f);
        switch (o.kind) {
            case Obstacle.TREE:
            case Obstacle.WILLOW:
                G3.shadow(g, o.x, o.y, o.r * 4.2f, o.r * 4f, 0.22f);
                G3.shadow(g, o.x, o.y, o.r * 1.8f, o.r * 1.7f, 0.3f);
                return;
            case Obstacle.FLAG:
            case Obstacle.LANTERN:
            case Obstacle.SIGN:
            case Obstacle.FLOODLIGHT:
            case Obstacle.CRANE:
            case Obstacle.DEADTREE:
            case Obstacle.SCARECROW:
                G3.shadow(g, o.x, o.y, 12, 12, 0.25f);
                return;
            default:
                break;
        }
        if (o.box) G3.shadow(g, o.x, o.y, o.hw * 1.3f + 6, o.hh * 1.3f + 6, a);
        else G3.shadow(g, o.x, o.y, o.r * 1.35f + 4, o.r * 1.35f + 4, a);
    }

    /** The material map (water, depth, road) and the tiling detail texture. */
    private void buildMaps(GroundPainter gp) {
        Track t = track;
        int mw = Math.min(2048, Math.round(w * MASK_Q)), mh = Math.min(2048, Math.round(h * MASK_Q));
        int[] mk = new int[mw * mh];
        float sx = w / mw, sy = h / mh;
        for (int y = 0; y < mh && !cancelled; y++) {
            float wy = y0 + (y + 0.5f) * sy;
            for (int x = 0; x < mw; x++) {
                float wx = x0 + (x + 0.5f) * sx;
                mk[y * mw + x] = wx < 0 || wy < 0 || wx > t.worldW || wy > t.worldH ? 0xFF000000 : gp.fxMask(wx, wy);
            }
        }
        maskW = mw;
        maskH = mh;
        mask = mk;
        detail = detailTexture();
    }

    /** Value noise that repeats every period cells. */
    private static float pnoise(float x, float y, int period, int seed) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        int x0 = ((ix % period) + period) % period, y0 = ((iy % period) + period) % period;
        int x1 = (x0 + 1) % period, y1 = (y0 + 1) % period;
        float a = Noise.hash(x0 + seed * 131, y0 - seed * 71), b = Noise.hash(x1 + seed * 131, y0 - seed * 71);
        float c = Noise.hash(x0 + seed * 131, y1 - seed * 71), d = Noise.hash(x1 + seed * 131, y1 - seed * 71);
        return M.lerp(M.lerp(a, b, fx), M.lerp(c, d, fx), fy);
    }

    private static int[] detailTexture() {
        int n = DETAIL;
        float[] hgt = new float[n * n];
        int[] out = new int[n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float u = x / (float) n, v = y / (float) n;
                hgt[y * n + x] = pnoise(u * 16, v * 16, 16, 3) * 0.5f + pnoise(u * 32, v * 32, 32, 4) * 0.3f
                        + pnoise(u * 64, v * 64, 64, 5) * 0.2f;
            }
        }
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float u = x / (float) n, v = y / (float) n;
                float grain = pnoise(u * 64, v * 64, 64, 1) * 0.45f + pnoise(u * 128, v * 128, 128, 2) * 0.35f
                        + Noise.hash(x * 7 + 3, y * 13 + 5) * 0.2f;
                float gx = hgt[y * n + (x + 1) % n] - hgt[y * n + (x + n - 1) % n];
                float gy = hgt[((y + 1) % n) * n + x] - hgt[((y + n - 1) % n) * n + x];
                float med = pnoise(u * 6, v * 6, 6, 9) * 0.6f + pnoise(u * 12, v * 12, 12, 10) * 0.4f;
                int r = M.clamp(Math.round(grain * 255), 0, 255);
                int g = M.clamp(Math.round(128 - gx * 900), 0, 255);
                int b = M.clamp(Math.round(128 - gy * 900), 0, 255);
                int a = M.clamp(Math.round(med * 255), 0, 255);
                out[y * n + x] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ GL (render thread)

    private int gen = -1, maskTex, detailTex;
    private GlMesh[] tileMesh;
    private GlProgram prog;
    private int progGen = -1;
    private ByteBuffer up;

    private static final String FS =
            "precision highp float;\n"
                    + Scene3.LIGHT
                    + "uniform sampler2D uTex, uMask, uDetail;\n"
                    + "uniform vec4 uTile, uMRect;\n"
                    + "uniform float uTime, uWet;\n"
                    + "in highp vec3 vWorld; in vec3 vN; in vec4 vCol; in vec4 vMat;\n"
                    + "out vec4 o;\n"
                    + "void main() {\n"
                    + "  vec3 alb = texture(uTex, (vWorld.xy - uTile.xy) * uTile.zw).rgb;\n"
                    + "  vec4 mk = texture(uMask, (vWorld.xy - uMRect.xy) * uMRect.zw);\n"
                    + "  float water = mk.r, road = mk.b, dry = 1.0 - water;\n"
                    + "  vec4 d1 = texture(uDetail, vWorld.xy * 0.043);\n"
                    + "  vec4 d2 = texture(uDetail, vWorld.xy * 0.0113 + vec2(0.37, 0.61));\n"
                    + "  alb *= 1.0 + ((d1.r - 0.5) * mix(0.24, 0.13, road) + (d2.a - 0.5) * 0.12) * dry;\n"
                    + "  vec3 n = normalize(vN);\n"
                    + "  vec2 b = (d1.gb - 0.5) * mix(0.55, 0.28, road) * dry;\n"
                    + "  if (water > 0.004) {\n"
                    + "    vec2 w1 = texture(uDetail, vWorld.xy * 0.017 + vec2(uTime * 0.021, uTime * 0.013)).gb;\n"
                    + "    vec2 w2 = texture(uDetail, vWorld.xy * 0.029 - vec2(uTime * 0.017, -uTime * 0.019)).gb;\n"
                    + "    b = mix(b, (w1 + w2 - 1.0) * 0.5, water);\n"
                    + "  }\n"
                    + "  n = normalize(n + vec3(b, 0.0));\n"
                    + "  float sv = sunShadow(vWorld, n);\n"
                    + "  float gloss = mix(0.03, 0.2 + 0.6 * uWet, road) * dry;\n"
                    + "  vec3 c = lit(alb, n, vWorld, 1.0, gloss, sv, 0.0);\n"
                    + "  if (water > 0.004) {\n"
                    + "    float dep = mk.g;\n"
                    + "    c *= mix(1.0, 0.7, dep * water);\n"
                    + "    vec3 V = vec3(normalize(uEye - vWorld));\n"
                    + "    vec3 R = reflect(-V, n);\n"
                    + "    float f = 0.16 + 0.6 * pow(1.0 - max(dot(n, V), 0.0), 3.0);\n"
                    + "    vec3 sky = uSky * vec3(0.78, 0.98, 1.32) * 1.45;\n"
                    + "    vec3 env = mix(uFog.rgb * 0.8, sky, clamp(R.z * 1.3, 0.0, 1.0));\n"
                    + "    c = mix(c, env, f * water);\n"
                    + "    vec3 H = normalize(uLight + V);\n"
                    + "    float sp = pow(max(dot(n, H), 0.0), 240.0);\n"
                    + "    c += uSun * (sp * 2.4 * sv * water);\n"
                    + "  }\n"
                    + "  o = vec4(haze(c, vWorld), 1.0);\n"
                    + "}\n";

    /** Uploads the textures and builds the meshes in this context (once per context). */
    private void ensure(GlGfx g) {
        Gl gl = g.gl;
        if (prog == null || progGen != g.generation) {
            prog = GlProgram.build(gl, "ground3", Scene3.MESH_VS, FS);
            progGen = g.generation;
        }
        if (gen == g.generation) return;
        gen = g.generation;
        for (int i = 0; i < tileImg.length; i++) {
            GImage img = tileImg[i];
            if (img == null) {
                tileTex[i] = 0;
                continue;
            }
            int[] px = new int[TILE_PX * TILE_PX];
            img.getPixels(px, 0, 0, TILE_PX, TILE_PX);
            tileTex[i] = upload(gl, px, TILE_PX, TILE_PX, true, false);
        }
        maskTex = mask == null ? 0 : upload(gl, mask, maskW, maskH, false, false);
        detailTex = detail == null ? 0 : upload(gl, detail, DETAIL, DETAIL, true, true);
        if (tileMesh == null) buildMeshes();
    }

    /** Uploads ARGB pixels as an RGBA texture. */
    private int upload(Gl gl, int[] argb, int w, int h, boolean mip, boolean repeat) {
        int n = w * h;
        if (up == null || up.capacity() < n * 4) up = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder());
        up.clear();
        java.nio.IntBuffer ib = up.asIntBuffer();
        for (int i = 0; i < n; i++) {
            int c = argb[i];
            ib.put((c & 0xFF00FF00) | ((c >> 16) & 0xFF) | ((c & 0xFF) << 16));
        }
        up.position(0);
        int tex = gl.genTexture();
        gl.bindTexture(Gl.TEXTURE_2D, tex);
        gl.pixelStorei(Gl.UNPACK_ALIGNMENT, 4);
        gl.texImage2D(Gl.TEXTURE_2D, 0, Gl.RGBA8, w, h, Gl.RGBA, Gl.UNSIGNED_BYTE, up);
        if (mip) gl.generateMipmap(Gl.TEXTURE_2D);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MIN_FILTER, mip ? Gl.LINEAR_MIPMAP_LINEAR : Gl.LINEAR);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MAG_FILTER, Gl.LINEAR);
        int wrap = repeat ? Gl.REPEAT : Gl.CLAMP_TO_EDGE;
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_S, wrap);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_T, wrap);
        return tex;
    }

    /** Height of the earth humps as seen (the driving profile with soft sides). */
    public static float humpHeight(Track.Ramp r, float x, float y) {
        float dx = x - r.x, dy = y - r.y;
        float u = dx * r.ux + dy * r.uy;
        if (u <= 0 || u >= r.len) return 0;
        float v = Math.abs(-dx * r.uy + dy * r.ux);
        float e0 = r.halfW + 18f, e1 = r.halfW - 6f;
        float s = M.clamp((v - e0) / (e1 - e0), 0f, 1f);
        s = s * s * (3 - 2 * s);
        if (s <= 0) return 0;
        float f = u / r.len;
        return r.height * (0.5f - 0.5f * M.cos(f * M.TAU)) * s;
    }

    private float humps(float x, float y) {
        float hh = 0;
        for (int i = 0; i < track.ramps.length; i++) {
            Track.Ramp r = track.ramps[i];
            if (r.type != TrackDef.RAMP_HUMP) continue;
            hh = Math.max(hh, humpHeight(r, x, y));
        }
        return hh;
    }

    /** One flat quad per tile, plus a fine grid over each earth hump in it. */
    private void buildMeshes() {
        tileMesh = new GlMesh[tileImg.length];
        Mesh3 mb = new Mesh3();
        for (int i = 0; i < tileImg.length; i++) {
            mb.clear();
            int c = i % cols, r = i / cols;
            float ax = x0 + c * tw, ay = y0 + r * tw, bx = ax + tw, by = ay + tw;
            mb.paint(0xFFFFFFFF);
            mb.face(ax, ay, 0, bx, ay, 0, bx, by, 0, ax, by, 0);
            for (int k = 0; k < track.ramps.length; k++) {
                Track.Ramp rp = track.ramps[k];
                if (rp.type != TrackDef.RAMP_HUMP) continue;
                float ext = rp.len + rp.halfW + 24;
                float hx0 = Math.max(ax, rp.x - ext), hx1 = Math.min(bx, rp.x + ext);
                float hy0 = Math.max(ay, rp.y - ext), hy1 = Math.min(by, rp.y + ext);
                if (hx1 <= hx0 || hy1 <= hy0) continue;
                float step = 3f;
                int nx = Math.max(1, (int) Math.ceil((hx1 - hx0) / step)), ny = Math.max(1, (int) Math.ceil((hy1 - hy0) / step));
                int base = mb.vertexCount();
                for (int yy = 0; yy <= ny; yy++) {
                    for (int xx = 0; xx <= nx; xx++) {
                        float px = hx0 + (hx1 - hx0) * xx / nx, py = hy0 + (hy1 - hy0) * yy / ny;
                        float z = humps(px, py);
                        float e = 1.5f;
                        float gx = (humps(px + e, py) - humps(px - e, py)) / (2 * e);
                        float gy = (humps(px, py + e) - humps(px, py - e)) / (2 * e);
                        // a hair above the flat ground where the hump ends, so the two never fight
                        mb.vertex(px, py, z > 0.001f ? z + 0.05f : -0.3f, -gx, -gy, 1f);
                    }
                }
                for (int yy = 0; yy < ny; yy++) {
                    for (int xx = 0; xx < nx; xx++) {
                        int a = base + yy * (nx + 1) + xx;
                        mb.quadOut(a, a + 1, a + nx + 2, a + nx + 1);
                    }
                }
            }
            tileMesh[i] = mb.build();
        }
    }

    /** Draws the ground (depth written, no blending). */
    public void draw(GlGfx g, Scene3 s, float wet) {
        ensure(g);
        Gl gl = g.gl;
        prog.use();
        gl.uniformMatrix4fv(prog.loc("uVP"), 1, s.vp, 0);
        gl.uniform4f(prog.loc("uWind"), 0, 0, 0, 0);
        s.applyLight(gl, prog);
        gl.uniform1f(prog.loc("uTime"), s.time);
        gl.uniform1f(prog.loc("uWet"), wet);
        gl.uniform4f(prog.loc("uMRect"), x0, y0, 1f / w, 1f / h);
        gl.uniform1i(prog.loc("uTex"), 0);
        gl.uniform1i(prog.loc("uMask"), 1);
        gl.uniform1i(prog.loc("uDetail"), 2);
        gl.activeTexture(Gl.TEXTURE0 + 1);
        gl.bindTexture(Gl.TEXTURE_2D, maskTex);
        gl.activeTexture(Gl.TEXTURE0 + 2);
        gl.bindTexture(Gl.TEXTURE_2D, detailTex);
        gl.activeTexture(Gl.TEXTURE0);
        gl.disable(Gl.CULL_FACE);
        // only the tiles in sight
        float vx0 = 1e9f, vy0 = 1e9f, vx1 = -1e9f, vy1 = -1e9f;
        for (int k = 0; k < 4; k++) {
            s.unproject((k & 1) == 0 ? -1.05f : 1.05f, (k & 2) == 0 ? -1.05f : 1.05f, 0f, cor);
            vx0 = Math.min(vx0, cor[0]);
            vx1 = Math.max(vx1, cor[0]);
            vy0 = Math.min(vy0, cor[1]);
            vy1 = Math.max(vy1, cor[1]);
        }
        vy0 -= 60;
        for (int i = 0; i < tileMesh.length; i++) {
            if (tileMesh[i] == null || tileTex[i] == 0) continue;
            int c = i % cols, r = i / cols;
            float ax = x0 + c * tw, ay = y0 + r * tw;
            if (ax > vx1 || ax + tw < vx0 || ay > vy1 || ay + tw < vy0) continue;
            gl.uniform4f(prog.loc("uTile"), ax, ay, 1f / tw, 1f / tw);
            gl.bindTexture(Gl.TEXTURE_2D, tileTex[i]);
            Scene3.draw(g, prog, tileMesh[i], null);
        }
        gl.bindVertexArray(0);
    }

    private final float[] cor = new float[2];

    /** Frees the pictures (the GPU textures go with the context or with release). */
    public void dispose() {
        for (int i = 0; i < tileImg.length; i++) {
            if (tileImg[i] != null) tileImg[i].dispose();
            tileImg[i] = null;
        }
    }

    public void release(GlGfx g) {
        if (gen != g.generation) return;
        Gl gl = g.gl;
        for (int i = 0; i < tileTex.length; i++) if (tileTex[i] != 0) gl.deleteTexture(tileTex[i]);
        if (maskTex != 0) gl.deleteTexture(maskTex);
        if (detailTex != 0) gl.deleteTexture(detailTex);
        if (tileMesh != null) for (GlMesh m : tileMesh) if (m != null) m.release(gl, g.generation);
        if (prog != null && progGen == g.generation) prog.delete();
        prog = null;
        progGen = -1;
        java.util.Arrays.fill(tileTex, 0);
        maskTex = detailTex = 0;
        gen = -1;
    }
}
