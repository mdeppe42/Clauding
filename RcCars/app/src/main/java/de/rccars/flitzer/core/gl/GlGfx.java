package de.rccars.flitzer.core.gl;

import de.rccars.flitzer.core.CarLights;
import de.rccars.flitzer.core.Fx;
import de.rccars.flitzer.core.GImage;
import de.rccars.flitzer.core.Gfx;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * {@link Gfx} on OpenGL ES 3: shapes are tessellated on the CPU into one batched vertex stream
 * (solid colors, gradients, pictures and text in a single shader), edges are smoothed by the
 * target's multisampling. Pictures are uploaded to textures when drawn and kept while in use; text
 * comes from a glyph atlas rasterized by the platform font at the size it appears on screen.
 * Follows the Android canvas semantics: the opacity is applied when a color is set, gradients are
 * in the local coordinates at drawing time and interpolate unpremultiplied colors.
 */
public final class GlGfx implements Gfx {
    private static final int FLOATS = 7, MAXV = 24000;
    private static final int M_SOLID = 0, M_LINEAR = 1, M_RADIAL = 2, M_IMAGE = 3, M_GLYPH = 4;

    public final Gl gl;
    /** Counts the contexts this renderer was set up in: GPU objects of other generations are gone. */
    public int generation;
    private GlProgram prog;
    private int vbo, vao;
    private final int[] data = new int[MAXV * FLOATS];
    private final IntBuffer ibuf;
    private final ByteBuffer bbuf;
    private int nv;

    private int width, height, frame;
    private int targetFbo;

    // transform and clip
    private float ma = 1, mb, mc, md = 1, me, mf;
    private float[] stack = new float[11 * 32];
    private int sp;
    private boolean clipOn;
    private float cl, ct, cr, cb;
    // state applied to GL for the pending batch
    private boolean appliedClip;
    private int aL, aT, aR, aB;
    private int appliedBlend;
    private int boundImage;

    // paint
    private int paint = M_SOLID;
    private int color = 0xFF000000;
    private float gx0, gy0, gdx, gdy, ginv, gr = 1;
    private int gc0, gc1;
    private float alpha = 1f, strokeW = 1f;
    private int blend = BLEND_NORMAL;
    private int strokeId;

    public GlGfx(Gl gl) {
        this.gl = gl;
        bbuf = ByteBuffer.allocateDirect(MAXV * FLOATS * 4).order(ByteOrder.nativeOrder());
        ibuf = bbuf.asIntBuffer();
    }

    // ------------------------------------------------------------------ setup

    private static final String VS =
            "layout(location=0) in vec2 aPos;\n"
                    + "layout(location=1) in vec2 aUv;\n"
                    + "layout(location=2) in vec4 aC0;\n"
                    + "layout(location=3) in vec4 aC1;\n"
                    + "layout(location=4) in float aMode;\n"
                    + "uniform vec4 uXf;\n"
                    + "uniform mat4 uPlane;\n"
                    + "uniform float uUsePlane;\n"
                    + "out vec2 vUv; out vec4 vC0; out vec4 vC1; out float vMode;\n"
                    + "void main() {\n"
                    + "  gl_Position = uUsePlane > 0.5 ? uPlane * vec4(aPos, 0.0, 1.0) : vec4(aPos * uXf.xy + uXf.zw, 0.0, 1.0);\n"
                    + "  vUv = aUv; vC0 = aC0; vC1 = aC1; vMode = aMode;\n"
                    + "}\n";
    private static final String FS =
            "uniform sampler2D uTex;\n"
                    + "uniform sampler2D uGlyph;\n"
                    + "in highp vec2 vUv; in vec4 vC0; in vec4 vC1; in float vMode;\n"
                    + "out vec4 o;\n"
                    + "void main() {\n"
                    + "  vec4 c;\n"
                    + "  if (vMode < 0.5) c = vC0;\n"
                    + "  else if (vMode < 1.5) c = mix(vC0, vC1, clamp(vUv.x, 0.0, 1.0));\n"
                    + "  else if (vMode < 2.5) c = mix(vC0, vC1, clamp(length(vUv), 0.0, 1.0));\n"
                    + "  else if (vMode < 3.5) { o = texture(uTex, vUv) * vC0.a; return; }\n"
                    + "  else c = vec4(vC0.rgb, vC0.a * texture(uGlyph, vUv).r);\n"
                    + "  o = vec4(c.rgb * c.a, c.a);\n"
                    + "}\n";

    /** (Re)creates all GL objects: call once a context exists and again after it was lost. */
    public void contextCreated() {
        generation++;
        prog = GlProgram.build(gl, "gfx2d", VS, FS);
        vbo = gl.genBuffer();
        vao = gl.genVertexArray();
        gl.bindVertexArray(vao);
        gl.bindBuffer(Gl.ARRAY_BUFFER, vbo);
        gl.bufferData(Gl.ARRAY_BUFFER, MAXV * FLOATS * 4, null, Gl.STREAM_DRAW);
        int stride = FLOATS * 4;
        gl.enableVertexAttribArray(0);
        gl.vertexAttribPointer(0, 2, Gl.FLOAT, false, stride, 0);
        gl.enableVertexAttribArray(1);
        gl.vertexAttribPointer(1, 2, Gl.FLOAT, false, stride, 8);
        gl.enableVertexAttribArray(2);
        gl.vertexAttribPointer(2, 4, Gl.UNSIGNED_BYTE, true, stride, 16);
        gl.enableVertexAttribArray(3);
        gl.vertexAttribPointer(3, 4, Gl.UNSIGNED_BYTE, true, stride, 20);
        gl.enableVertexAttribArray(4);
        gl.vertexAttribPointer(4, 1, Gl.FLOAT, false, stride, 24);
        gl.bindVertexArray(0);
        textures.clear();
        glyphs.clear();
        atlas = 0;
        layerPool.clear();
        layerDepth = 0;
        sceneOpen = false;
    }

    /** Starts a frame drawn into framebuffer fbo (0: the screen) of the given size. */
    public void beginFrame(int fbo, int w, int h) {
        targetFbo = fbo;
        width = w;
        height = h;
        frame++;
        ma = 1;
        mb = mc = me = mf = 0;
        md = 1;
        sp = 0;
        clipOn = false;
        paint = M_SOLID;
        color = 0xFF000000;
        alpha = 1f;
        strokeW = 1f;
        blend = BLEND_NORMAL;
        layerDepth = 0;
        sceneOpen = false;
        gl.bindFramebuffer(Gl.FRAMEBUFFER, fbo);
        gl.viewport(0, 0, w, h);
        gl.disable(Gl.SCISSOR_TEST);
        gl.depthMask(true);
        gl.stencilMask(0xFF);
        gl.colorMask(true, true, true, true);
        gl.clearColor(0, 0, 0, 1);
        gl.clearStencil(0);
        gl.clearDepthf(1f);
        gl.clear(Gl.COLOR_BUFFER_BIT | Gl.STENCIL_BUFFER_BIT | Gl.DEPTH_BUFFER_BIT);
        resetState();
        strokeId = 0;
    }

    /** Finishes the frame: draws what is pending and lets go of pictures no longer drawn. */
    public void endFrame() {
        flush();
        while (layerDepth > 0) endLayer();
        sweepTextures();
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** The framebuffer the 2D drawing currently goes to. */
    public int currentFbo() {
        return layerDepth > 0 ? layerPool.get(layerDepth - 1).drawFbo : targetFbo;
    }

    /**
     * Sets the GL state the 2D drawing expects (after a 3D renderer drew in between). Pending shapes
     * must have been flushed before the other renderer started.
     */
    public void resetState() {
        planeOn = false;
        planeScale = 1f;
        gl.bindFramebuffer(Gl.FRAMEBUFFER, currentFbo());
        gl.viewport(0, 0, width, height);
        gl.disable(Gl.DEPTH_TEST);
        gl.disable(Gl.CULL_FACE);
        gl.depthMask(false);
        gl.enable(Gl.BLEND);
        gl.blendEquation(Gl.FUNC_ADD);
        gl.blendFunc(Gl.ONE, Gl.ONE_MINUS_SRC_ALPHA);
        gl.disable(Gl.STENCIL_TEST);
        gl.disable(Gl.SCISSOR_TEST);
        gl.colorMask(true, true, true, true);
        appliedBlend = BLEND_NORMAL;
        appliedClip = false;
        boundImage = 0;
    }

    // ------------------------------------------------------------------ drawing into the 3D scene

    private boolean planeOn;
    private final float[] plane = new float[16];
    private float planeScale = 1f;

    /**
     * Places the following 2D drawing in the 3D scene: drawn coordinates (x, y, after the 2D
     * transform) go through the column-major matrix m as (x, y, 0, 1) to clip space. With depthTest
     * the shapes are hidden behind what the 3D renderer drew (without writing depth). pxPerUnit is
     * about how many pixels one unit covers on screen (for the smoothness of curves). Clips are
     * ignored while a plane is set. null returns to plain 2D drawing.
     */
    public void setPlane(float[] m, boolean depthTest, float pxPerUnit) {
        flush();
        if (m == null) {
            if (planeOn) {
                planeOn = false;
                planeScale = 1f;
                gl.disable(Gl.DEPTH_TEST);
                gl.depthMask(false);
            }
            return;
        }
        planeOn = true;
        System.arraycopy(m, 0, plane, 0, 16);
        planeScale = Math.max(0.05f, pxPerUnit);
        if (depthTest) {
            gl.enable(Gl.DEPTH_TEST);
            gl.depthFunc(Gl.LEQUAL);
        } else {
            gl.disable(Gl.DEPTH_TEST);
        }
        gl.depthMask(false);
    }

    /** True while 2D drawing goes into the 3D scene. */
    public boolean planeOn() {
        return planeOn;
    }

    /** The current transform as a, b, c, d, e, f (x' = a x + c y + e, y' = b x + d y + f). */
    public void getTransform(float[] out) {
        out[0] = ma;
        out[1] = mb;
        out[2] = mc;
        out[3] = md;
        out[4] = me;
        out[5] = mf;
    }

    /** The current clip in pixels (l, t, r, b), or the whole target. */
    public void getClip(float[] out) {
        if (clipOn) {
            out[0] = cl;
            out[1] = ct;
            out[2] = cr;
            out[3] = cb;
        } else {
            out[0] = 0;
            out[1] = 0;
            out[2] = width;
            out[3] = height;
        }
    }

    @Override
    public GlGfx gl() {
        return this;
    }

    // ------------------------------------------------------------------ transform

    @Override
    public void save() {
        if ((sp + 1) * 11 > stack.length) stack = java.util.Arrays.copyOf(stack, stack.length * 2);
        int o = sp * 11;
        stack[o] = ma;
        stack[o + 1] = mb;
        stack[o + 2] = mc;
        stack[o + 3] = md;
        stack[o + 4] = me;
        stack[o + 5] = mf;
        stack[o + 6] = clipOn ? 1 : 0;
        stack[o + 7] = cl;
        stack[o + 8] = ct;
        stack[o + 9] = cr;
        stack[o + 10] = cb;
        sp++;
    }

    @Override
    public void restore() {
        if (sp <= 0) return;
        sp--;
        int o = sp * 11;
        ma = stack[o];
        mb = stack[o + 1];
        mc = stack[o + 2];
        md = stack[o + 3];
        me = stack[o + 4];
        mf = stack[o + 5];
        clipOn = stack[o + 6] != 0;
        cl = stack[o + 7];
        ct = stack[o + 8];
        cr = stack[o + 9];
        cb = stack[o + 10];
    }

    @Override
    public void translate(float dx, float dy) {
        me += ma * dx + mc * dy;
        mf += mb * dx + md * dy;
    }

    @Override
    public void rotate(float rad) {
        float c = (float) Math.cos(rad), s = (float) Math.sin(rad);
        transform(c, s, -s, c, 0, 0);
    }

    @Override
    public void scale(float sx, float sy) {
        ma *= sx;
        mb *= sx;
        mc *= sy;
        md *= sy;
    }

    @Override
    public void transform(float a, float b, float c, float d, float e, float f) {
        float na = ma * a + mc * b, nb = mb * a + md * b;
        float nc = ma * c + mc * d, nd = mb * c + md * d;
        float ne = ma * e + mc * f + me, nf = mb * e + md * f + mf;
        ma = na;
        mb = nb;
        mc = nc;
        md = nd;
        me = ne;
        mf = nf;
    }

    @Override
    public void clipRect(float l, float t, float r, float b) {
        float x0 = ma * l + mc * t + me, y0 = mb * l + md * t + mf;
        float x1 = ma * r + mc * t + me, y1 = mb * r + md * t + mf;
        float x2 = ma * r + mc * b + me, y2 = mb * r + md * b + mf;
        float x3 = ma * l + mc * b + me, y3 = mb * l + md * b + mf;
        float nl = Math.min(Math.min(x0, x1), Math.min(x2, x3)), nr = Math.max(Math.max(x0, x1), Math.max(x2, x3));
        float nt = Math.min(Math.min(y0, y1), Math.min(y2, y3)), nb = Math.max(Math.max(y0, y1), Math.max(y2, y3));
        if (clipOn) {
            nl = Math.max(nl, cl);
            nt = Math.max(nt, ct);
            nr = Math.min(nr, cr);
            nb = Math.min(nb, cb);
        }
        clipOn = true;
        cl = nl;
        ct = nt;
        cr = Math.max(nl, nr);
        cb = Math.max(nt, nb);
    }

    /** Average scale of the current transform (pixels per local unit). */
    private float pxScale() {
        return (float) Math.sqrt(Math.abs(ma * md - mb * mc)) * planeScale;
    }

    // ------------------------------------------------------------------ paint

    private float mulA(int argb) {
        return ((argb >>> 24) & 0xFF) * alpha;
    }

    private int withA(int argb) {
        if (alpha >= 1f) return argb;
        int a = Math.round(((argb >>> 24) & 0xFF) * alpha);
        return (a << 24) | (argb & 0xFFFFFF);
    }

    @Override
    public void setColor(int argb) {
        paint = M_SOLID;
        color = withA(argb);
    }

    @Override
    public void setAlpha(float a) {
        alpha = Math.max(0f, Math.min(1f, a));
    }

    @Override
    public float alpha() {
        return alpha;
    }

    @Override
    public void linearGradient(float x0, float y0, int c0, float x1, float y1, int c1) {
        paint = M_LINEAR;
        gx0 = x0;
        gy0 = y0;
        gdx = x1 - x0;
        gdy = y1 - y0;
        float l2 = gdx * gdx + gdy * gdy;
        ginv = l2 > 1e-12f ? 1f / l2 : 0f;
        gc0 = withA(c0);
        gc1 = withA(c1);
    }

    @Override
    public void radialGradient(float cx, float cy, float r, int c0, int c1) {
        paint = M_RADIAL;
        gx0 = cx;
        gy0 = cy;
        gr = Math.max(1e-3f, r);
        gc0 = withA(c0);
        gc1 = withA(c1);
    }

    @Override
    public void setStrokeWidth(float w) {
        strokeW = w;
    }

    @Override
    public void setBlend(int mode) {
        blend = mode;
    }

    private boolean translucent() {
        if (paint == M_SOLID) return (color >>> 24) < 255;
        return (gc0 >>> 24) < 255 || (gc1 >>> 24) < 255;
    }

    private static int abgr(int argb) {
        return (argb & 0xFF00FF00) | ((argb >> 16) & 0xFF) | ((argb & 0xFF) << 16);
    }

    // ------------------------------------------------------------------ batch

    /** Makes sure the pending batch matches the state the next shape needs (flushing if not). */
    private void prepare(int verts, int image) {
        boolean clipNow = clipOn && !planeOn;
        int l = 0, t = 0, r = 0, b = 0;
        if (clipNow) {
            l = (int) Math.floor(cl);
            t = (int) Math.floor(ct);
            r = (int) Math.ceil(cr);
            b = (int) Math.ceil(cb);
        }
        boolean clipChange = clipNow != appliedClip || (clipNow && (l != aL || t != aT || r != aR || b != aB));
        if (clipChange || blend != appliedBlend || (image != 0 && image != boundImage) || nv + verts > MAXV) {
            flush();
            if (clipChange) {
                appliedClip = clipNow;
                if (clipNow) {
                    aL = l;
                    aT = t;
                    aR = r;
                    aB = b;
                    gl.enable(Gl.SCISSOR_TEST);
                    gl.scissor(l, height - b, Math.max(0, r - l), Math.max(0, b - t));
                } else {
                    gl.disable(Gl.SCISSOR_TEST);
                }
            }
            if (blend != appliedBlend) {
                appliedBlend = blend;
                if (blend == BLEND_LIGHT) gl.blendFunc(Gl.ONE, Gl.ONE_MINUS_SRC_COLOR);
                else if (blend == BLEND_ERASE) gl.blendFunc(Gl.ZERO, Gl.ONE_MINUS_SRC_ALPHA);
                else gl.blendFunc(Gl.ONE, Gl.ONE_MINUS_SRC_ALPHA);
            }
            if (image != 0 && image != boundImage) {
                boundImage = image;
                gl.activeTexture(Gl.TEXTURE0);
                gl.bindTexture(Gl.TEXTURE_2D, image);
            }
        }
    }

    /** Draws everything pending. */
    public void flush() {
        if (nv == 0) return;
        ibuf.clear();
        ibuf.put(data, 0, nv * FLOATS);
        bbuf.position(0);
        bbuf.limit(nv * FLOATS * 4);
        prog.use();
        gl.uniform4f(prog.loc("uXf"), 2f / width, -2f / height, -1f, 1f);
        gl.uniform1f(prog.loc("uUsePlane"), planeOn ? 1f : 0f);
        if (planeOn) gl.uniformMatrix4fv(prog.loc("uPlane"), 1, plane, 0);
        gl.uniform1i(prog.loc("uTex"), 0);
        gl.uniform1i(prog.loc("uGlyph"), 1);
        if (atlas != 0) {
            gl.activeTexture(Gl.TEXTURE0 + 1);
            gl.bindTexture(Gl.TEXTURE_2D, atlas);
            gl.activeTexture(Gl.TEXTURE0);
        }
        gl.bindVertexArray(vao);
        gl.bindBuffer(Gl.ARRAY_BUFFER, vbo);
        gl.bufferData(Gl.ARRAY_BUFFER, MAXV * FLOATS * 4, null, Gl.STREAM_DRAW);
        gl.bufferSubData(Gl.ARRAY_BUFFER, 0, nv * FLOATS * 4, bbuf);
        gl.drawArrays(Gl.TRIANGLES, 0, nv);
        gl.bindVertexArray(0);
        bbuf.limit(bbuf.capacity());
        nv = 0;
    }

    private void put(float x, float y, float u, float v, int c0, int c1, int mode) {
        if (nv >= MAXV && nv % 3 == 0) flush();
        int o = nv * FLOATS;
        int[] d = data;
        d[o] = Float.floatToRawIntBits(x);
        d[o + 1] = Float.floatToRawIntBits(y);
        d[o + 2] = Float.floatToRawIntBits(u);
        d[o + 3] = Float.floatToRawIntBits(v);
        d[o + 4] = c0;
        d[o + 5] = c1;
        d[o + 6] = Float.floatToRawIntBits(mode);
        nv++;
    }

    // packed colors of the current paint
    private int pc0, pc1;

    private void paintColors() {
        if (paint == M_SOLID) {
            pc0 = abgr(color);
            pc1 = pc0;
        } else {
            pc0 = abgr(gc0);
            pc1 = abgr(gc1);
        }
    }

    /** One vertex of a shape in local coordinates with the current paint. */
    private void v(float lx, float ly) {
        float x = ma * lx + mc * ly + me, y = mb * lx + md * ly + mf;
        float u = 0, w = 0;
        if (paint == M_LINEAR) {
            u = ((lx - gx0) * gdx + (ly - gy0) * gdy) * ginv;
        } else if (paint == M_RADIAL) {
            u = (lx - gx0) / gr;
            w = (ly - gy0) / gr;
        }
        put(x, y, u, w, pc0, pc1, paint);
    }

    private void tri(float x0, float y0, float x1, float y1, float x2, float y2) {
        v(x0, y0);
        v(x1, y1);
        v(x2, y2);
    }

    // ------------------------------------------------------------------ "draw each pixel once" for translucent strokes

    private boolean once;

    /** Starts a shape whose overlapping parts must not blend twice (translucent strokes). */
    private void beginOnce() {
        once = translucent();
        if (!once) return;
        flush();
        strokeId++;
        if (strokeId > 127) {
            strokeId = 1;
            gl.stencilMask(0x7F);
            boolean sc = appliedClip;
            if (sc) gl.disable(Gl.SCISSOR_TEST);
            gl.clearStencil(0);
            gl.clear(Gl.STENCIL_BUFFER_BIT);
            if (sc) gl.enable(Gl.SCISSOR_TEST);
        }
        gl.enable(Gl.STENCIL_TEST);
        gl.stencilMask(0x7F);
        gl.stencilFunc(Gl.NOTEQUAL, strokeId, 0x7F);
        gl.stencilOp(Gl.KEEP, Gl.KEEP, Gl.REPLACE);
    }

    private void endOnce() {
        if (!once) return;
        flush();
        gl.disable(Gl.STENCIL_TEST);
        gl.stencilMask(0xFF);
        once = false;
    }

    // ------------------------------------------------------------------ shapes

    @Override
    public void fillRect(float l, float t, float r, float b) {
        prepare(6, 0);
        paintColors();
        tri(l, t, r, t, r, b);
        tri(l, t, r, b, l, b);
    }

    private static int arcSegments(float rPx) {
        if (rPx < 0.5f) return 6;
        double a = Math.acos(Math.max(-1.0, 1.0 - 0.3 / rPx));
        int n = (int) Math.ceil(2 * Math.PI / Math.max(1e-3, a));
        return Math.max(8, Math.min(160, n));
    }

    private float[] pts = new float[512];

    private void ensurePts(int n) {
        if (pts.length < n * 2) pts = new float[n * 2 + 64];
    }

    /** Builds the outline of a rounded rectangle into pts; returns the point count. */
    private int roundRectPts(float l, float t, float r, float b, float rad) {
        rad = Math.max(0f, Math.min(rad, Math.min((r - l) / 2, (b - t) / 2)));
        int q = Math.max(2, arcSegments(rad * pxScale()) / 4);
        ensurePts(4 * (q + 1));
        int n = 0;
        float[] cxs = {r - rad, r - rad, l + rad, l + rad}, cys = {t + rad, b - rad, b - rad, t + rad};
        float a0 = (float) (-Math.PI / 2);
        for (int c = 0; c < 4; c++) {
            for (int i = 0; i <= q; i++) {
                float a = a0 + (float) (Math.PI / 2) * (c + i / (float) q);
                pts[n * 2] = cxs[c] + rad * (float) Math.cos(a);
                pts[n * 2 + 1] = cys[c] + rad * (float) Math.sin(a);
                n++;
            }
        }
        return n;
    }

    private int ovalPts(float cx, float cy, float rx, float ry) {
        float s = pxScale();
        int n = arcSegments(Math.max(rx, ry) * s);
        ensurePts(n);
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            pts[i * 2] = cx + rx * (float) Math.cos(a);
            pts[i * 2 + 1] = cy + ry * (float) Math.sin(a);
        }
        return n;
    }

    /** Fills the convex outline in pts as a fan. */
    private void fan(float[] p, int n) {
        if (n < 3) return;
        prepare((n - 2) * 3, 0);
        paintColors();
        for (int i = 1; i < n - 1; i++) tri(p[0], p[1], p[i * 2], p[i * 2 + 1], p[i * 2 + 2], p[i * 2 + 3]);
    }

    @Override
    public void fillRoundRect(float l, float t, float r, float b, float radius) {
        int n = roundRectPts(l, t, r, b, radius);
        fan(pts, n);
    }

    @Override
    public void strokeRoundRect(float l, float t, float r, float b, float radius) {
        int n = roundRectPts(l, t, r, b, radius);
        beginOnce();
        strokeOutline(pts, n, true);
        endOnce();
    }

    @Override
    public void fillOval(float cx, float cy, float rx, float ry) {
        int n = ovalPts(cx, cy, Math.abs(rx), Math.abs(ry));
        fan(pts, n);
    }

    @Override
    public void fillCircle(float cx, float cy, float r) {
        fillOval(cx, cy, r, r);
    }

    @Override
    public void strokeCircle(float cx, float cy, float r) {
        float hw = halfWidth();
        float s = pxScale();
        int n = arcSegments((Math.abs(r) + hw) * s);
        prepare(n * 6, 0);
        paintColors();
        float ri = Math.max(0f, r - hw), ro = r + hw;
        for (int i = 0; i < n; i++) {
            double a0 = 2 * Math.PI * i / n, a1 = 2 * Math.PI * (i + 1) / n;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            tri(cx + c0 * ri, cy + s0 * ri, cx + c0 * ro, cy + s0 * ro, cx + c1 * ro, cy + s1 * ro);
            tri(cx + c0 * ri, cy + s0 * ri, cx + c1 * ro, cy + s1 * ro, cx + c1 * ri, cy + s1 * ri);
        }
    }

    /** Half the stroke width in local units (a hairline is one pixel wide). */
    private float halfWidth() {
        if (strokeW > 0) return strokeW / 2;
        float s = pxScale();
        return s > 1e-6f ? 0.5f / s : 0.5f;
    }

    /** A segment as a quad, with round caps (outward half circles, so nothing overlaps). */
    private void segment(float x1, float y1, float x2, float y2, float hw, boolean caps) {
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len <= 1e-6f) {
            if (caps) dot(x1, y1, hw);
            return;
        }
        float ux = dx / len, uy = dy / len;
        float nx = -uy * hw, ny = ux * hw;
        prepare(6, 0);
        paintColors();
        tri(x1 + nx, y1 + ny, x2 + nx, y2 + ny, x2 - nx, y2 - ny);
        tri(x1 + nx, y1 + ny, x2 - nx, y2 - ny, x1 - nx, y1 - ny);
        if (caps) {
            halfDot(x2, y2, ux, uy, hw);
            halfDot(x1, y1, -ux, -uy, hw);
        }
    }

    /** Half a disc on the side (ux, uy) of the point. */
    private void halfDot(float cx, float cy, float ux, float uy, float r) {
        int n = Math.max(3, arcSegments(r * pxScale()) / 2);
        prepare(n * 3, 0);
        paintColors();
        float a0 = (float) Math.atan2(uy, ux) - (float) (Math.PI / 2);
        float px = cx + r * (float) Math.cos(a0), py = cy + r * (float) Math.sin(a0);
        for (int i = 1; i <= n; i++) {
            float a = a0 + (float) Math.PI * i / n;
            float qx = cx + r * (float) Math.cos(a), qy = cy + r * (float) Math.sin(a);
            tri(cx, cy, px, py, qx, qy);
            px = qx;
            py = qy;
        }
    }

    private void dot(float cx, float cy, float r) {
        int n = Math.max(6, arcSegments(r * pxScale()) / 2 * 2);
        prepare((n - 2) * 3, 0);
        paintColors();
        float px0 = cx + r, py0 = cy;
        for (int i = 1; i < n - 1; i++) {
            double a1 = 2 * Math.PI * i / n, a2 = 2 * Math.PI * (i + 1) / n;
            tri(px0, py0, cx + r * (float) Math.cos(a1), cy + r * (float) Math.sin(a1), cx + r * (float) Math.cos(a2),
                    cy + r * (float) Math.sin(a2));
        }
    }

    @Override
    public void line(float x1, float y1, float x2, float y2) {
        segment(x1, y1, x2, y2, halfWidth(), true);
    }

    @Override
    public void lines(float[] p, int count) {
        if (count <= 0) return;
        float hw = halfWidth();
        // independent segments: they may overlap each other like separate canvas lines
        for (int i = 0; i < count; i++) segment(p[i * 4], p[i * 4 + 1], p[i * 4 + 2], p[i * 4 + 3], hw, true);
    }

    /** Strokes a polyline with round joins and caps (segments plus a dot at every point). */
    private void strokeOutline(float[] p, int n, boolean closed) {
        float hw = halfWidth();
        if (n == 1) {
            dot(p[0], p[1], hw);
            return;
        }
        int segs = closed ? n : n - 1;
        for (int i = 0; i < segs; i++) {
            int j = (i + 1) % n;
            segment(p[i * 2], p[i * 2 + 1], p[j * 2], p[j * 2 + 1], hw, false);
        }
        for (int i = 0; i < n; i++) dot(p[i * 2], p[i * 2 + 1], hw);
    }

    @Override
    public void strokePoly(float[] xy, int n, boolean closed) {
        if (n <= 0) return;
        beginOnce();
        strokeOutline(xy, n, closed);
        endOnce();
    }

    @Override
    public void fillPoly(float[] xy, int n) {
        fillPolygon(xy, n);
    }

    @Override
    public void fillStrokePoly(float[] xy, int n) {
        if (n < 2) return;
        beginOnce();
        fillPolygon(xy, n);
        strokeOutline(xy, n, true);
        endOnce();
    }

    // ------------------------------------------------------------------ polygons

    private int[] idx = new int[256];
    private float[] tmpPoly = new float[512];

    private void fillPolygon(float[] xy, int n) {
        if (n < 3) return;
        // convex (consistent turn direction): a fan
        if (convex(xy, n)) {
            fan(xy, n);
            return;
        }
        if (!earClip(xy, n)) stencilFill(xy, n);
    }

    private static boolean convex(float[] p, int n) {
        int sign = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n, k = (i + 2) % n;
            float cr = (p[j * 2] - p[i * 2]) * (p[k * 2 + 1] - p[j * 2 + 1]) - (p[j * 2 + 1] - p[i * 2 + 1]) * (p[k * 2] - p[j * 2]);
            if (Math.abs(cr) < 1e-9f) continue;
            int s = cr > 0 ? 1 : -1;
            if (sign == 0) sign = s;
            else if (s != sign) return false;
        }
        // a star traced around twice turns one way only but is not convex: check the total turning
        double total = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n, k = (i + 2) % n;
            double a1 = Math.atan2(p[j * 2 + 1] - p[i * 2 + 1], p[j * 2] - p[i * 2]);
            double a2 = Math.atan2(p[k * 2 + 1] - p[j * 2 + 1], p[k * 2] - p[j * 2]);
            double d = a2 - a1;
            while (d > Math.PI) d -= 2 * Math.PI;
            while (d < -Math.PI) d += 2 * Math.PI;
            total += d;
        }
        return Math.abs(total) < 2 * Math.PI + 0.5;
    }

    /** Triangulates a simple polygon by ear clipping; false if it is not simple. */
    private boolean earClip(float[] p, int n) {
        if (idx.length < n) idx = new int[n * 2];
        double area = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            area += p[i * 2] * p[j * 2 + 1] - p[j * 2] * p[i * 2 + 1];
        }
        boolean ccw = area > 0;
        for (int i = 0; i < n; i++) idx[i] = i;
        int m = n;
        if (tmpPoly.length < n * 6 + 12) tmpPoly = new float[n * 6 + 12];
        int tris = 0;
        int guard = 0;
        int i = 0;
        while (m > 3) {
            if (guard++ > m * m + 10) return false;
            int a = idx[(i + m - 1) % m], b = idx[i % m], c = idx[(i + 1) % m];
            float ax = p[a * 2], ay = p[a * 2 + 1], bx = p[b * 2], by = p[b * 2 + 1], cx = p[c * 2], cy = p[c * 2 + 1];
            float cr = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
            boolean isConvex = ccw ? cr > 0 : cr < 0;
            boolean ear = isConvex;
            if (ear) {
                for (int k = 0; k < m; k++) {
                    int q = idx[k];
                    if (q == a || q == b || q == c) continue;
                    if (inTri(p[q * 2], p[q * 2 + 1], ax, ay, bx, by, cx, cy)) {
                        ear = false;
                        break;
                    }
                }
            } else if (Math.abs(cr) < 1e-9f) {
                // collinear point: drop it
                System.arraycopy(idx, i % m + 1, idx, i % m, m - i % m - 1);
                m--;
                continue;
            }
            if (ear) {
                if ((tris + 1) * 6 > tmpPoly.length) tmpPoly = java.util.Arrays.copyOf(tmpPoly, tmpPoly.length * 2);
                int o = tris * 6;
                tmpPoly[o] = ax;
                tmpPoly[o + 1] = ay;
                tmpPoly[o + 2] = bx;
                tmpPoly[o + 3] = by;
                tmpPoly[o + 4] = cx;
                tmpPoly[o + 5] = cy;
                tris++;
                System.arraycopy(idx, i % m + 1, idx, i % m, m - i % m - 1);
                m--;
                guard = 0;
                i = Math.max(0, i - 1);
            } else {
                i++;
            }
        }
        if ((tris + 1) * 6 > tmpPoly.length) tmpPoly = java.util.Arrays.copyOf(tmpPoly, tmpPoly.length * 2);
        int o = tris * 6;
        for (int k = 0; k < 3; k++) {
            tmpPoly[o + k * 2] = p[idx[k] * 2];
            tmpPoly[o + k * 2 + 1] = p[idx[k] * 2 + 1];
        }
        tris++;
        prepare(tris * 3, 0);
        paintColors();
        for (int t = 0; t < tris; t++) {
            int q = t * 6;
            tri(tmpPoly[q], tmpPoly[q + 1], tmpPoly[q + 2], tmpPoly[q + 3], tmpPoly[q + 4], tmpPoly[q + 5]);
        }
        return true;
    }

    private static boolean inTri(float px, float py, float ax, float ay, float bx, float by, float cx, float cy) {
        float d1 = (px - bx) * (ay - by) - (ax - bx) * (py - by);
        float d2 = (px - cx) * (by - cy) - (bx - cx) * (py - cy);
        float d3 = (px - ax) * (cy - ay) - (cx - ax) * (py - ay);
        boolean neg = d1 < 0 || d2 < 0 || d3 < 0, pos = d1 > 0 || d2 > 0 || d3 > 0;
        return !(neg && pos);
    }

    /** Any polygon (even-odd): a fan into the stencil, then a cover rectangle where it is odd. */
    private void stencilFill(float[] p, int n) {
        flush();
        gl.enable(Gl.STENCIL_TEST);
        gl.stencilMask(0x80);
        gl.stencilFunc(Gl.ALWAYS, 0, 0x80);
        gl.stencilOp(Gl.KEEP, Gl.KEEP, Gl.INVERT);
        gl.colorMask(false, false, false, false);
        prepare((n - 2) * 3, 0);
        paintColors();
        float minX = p[0], maxX = p[0], minY = p[1], maxY = p[1];
        for (int i = 1; i < n - 1; i++) tri(p[0], p[1], p[i * 2], p[i * 2 + 1], p[i * 2 + 2], p[i * 2 + 3]);
        for (int i = 0; i < n; i++) {
            minX = Math.min(minX, p[i * 2]);
            maxX = Math.max(maxX, p[i * 2]);
            minY = Math.min(minY, p[i * 2 + 1]);
            maxY = Math.max(maxY, p[i * 2 + 1]);
        }
        flush();
        gl.colorMask(true, true, true, true);
        // cover: draw where the bit is set and clear it again
        gl.stencilFunc(Gl.EQUAL, 0x80, 0x80);
        gl.stencilOp(Gl.ZERO, Gl.ZERO, Gl.ZERO);
        prepare(6, 0);
        paintColors();
        tri(minX, minY, maxX, minY, maxX, maxY);
        tri(minX, minY, maxX, maxY, minX, maxY);
        flush();
        if (once) {
            gl.stencilMask(0x7F);
            gl.stencilFunc(Gl.NOTEQUAL, strokeId, 0x7F);
            gl.stencilOp(Gl.KEEP, Gl.KEEP, Gl.REPLACE);
        } else {
            gl.disable(Gl.STENCIL_TEST);
            gl.stencilMask(0xFF);
        }
    }

    // ------------------------------------------------------------------ pictures

    private static final class Tex {
        int id, version, w, h, lastFrame;
    }

    private final IdentityHashMap<GImage, Tex> textures = new IdentityHashMap<GImage, Tex>();

    /** The texture of a picture, uploaded or refreshed when needed (0 if the picture is empty). */
    public int texture(GImage img) {
        Tex t = textures.get(img);
        int ver = img.version();
        if (t != null && t.version == ver && t.w == img.width() && t.h == img.height()) {
            t.lastFrame = frame;
            return t.id;
        }
        if (img.width() <= 0 || img.height() <= 0) return 0;
        flush();
        if (t == null) {
            t = new Tex();
            t.id = gl.genTexture();
            textures.put(img, t);
        }
        t.version = ver;
        t.w = img.width();
        t.h = img.height();
        t.lastFrame = frame;
        gl.activeTexture(Gl.TEXTURE0);
        gl.bindTexture(Gl.TEXTURE_2D, t.id);
        gl.uploadImage(img);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MAG_FILTER, Gl.LINEAR);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MIN_FILTER, Gl.LINEAR_MIPMAP_LINEAR);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_S, Gl.CLAMP_TO_EDGE);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_T, Gl.CLAMP_TO_EDGE);
        gl.generateMipmap(Gl.TEXTURE_2D);
        boundImage = t.id;
        return t.id;
    }

    private void sweepTextures() {
        if (frame % 60 != 0) return;
        Iterator<Map.Entry<GImage, Tex>> it = textures.entrySet().iterator();
        while (it.hasNext()) {
            Tex t = it.next().getValue();
            if (frame - t.lastFrame > 240) {
                gl.deleteTexture(t.id);
                if (boundImage == t.id) boundImage = 0;
                it.remove();
            }
        }
    }

    @Override
    public void image(GImage img, float sx, float sy, float sw, float sh, float dx, float dy, float dw, float dh) {
        if (img == null) return;
        int tex = texture(img);
        if (tex == 0) return;
        drawTexture(tex, img.width(), img.height(), sx, sy, sw, sh, dx, dy, dw, dh, false);
    }

    /**
     * Draws part of a premultiplied texture (tw x th pixels) into a local rectangle with the current
     * opacity; flipY for textures rendered by GL (bottom row first).
     */
    public void drawTexture(int tex, int tw, int th, float sx, float sy, float sw, float sh, float dx, float dy, float dw, float dh,
                            boolean flipY) {
        prepare(6, tex);
        float u0 = sx / tw, u1 = (sx + sw) / tw;
        float v0 = sy / th, v1 = (sy + sh) / th;
        if (flipY) {
            v0 = 1f - v0;
            v1 = 1f - v1;
        }
        int a = Math.round(alpha * 255);
        int c = (a << 24) | (a << 16) | (a << 8) | a;
        float x0 = dx, y0 = dy, x1 = dx + dw, y1 = dy + dh;
        imgV(x0, y0, u0, v0, c);
        imgV(x1, y0, u1, v0, c);
        imgV(x1, y1, u1, v1, c);
        imgV(x0, y0, u0, v0, c);
        imgV(x1, y1, u1, v1, c);
        imgV(x0, y1, u0, v1, c);
    }

    private void imgV(float lx, float ly, float u, float v, int c) {
        put(ma * lx + mc * ly + me, mb * lx + md * ly + mf, u, v, c, c, M_IMAGE);
    }

    // ------------------------------------------------------------------ text

    private static final class Slot {
        float u0, v0, u1, v1, left, top, advance;
        int w, h, bucket;
    }

    private final HashMap<Long, Slot> glyphs = new HashMap<Long, Slot>();
    private int atlas, atlasSize, shelfX, shelfY, shelfH;

    private static int bucket(float px) {
        if (px <= 40f) return Math.max(4, Math.round(px));
        int k = (int) Math.round(Math.log(px / 40.0) / Math.log(1.08));
        return Math.min(320, (int) Math.round(40.0 * Math.pow(1.08, k)));
    }

    private Slot glyph(int cp, int bucket, boolean bold) {
        long key = ((long) cp << 20) | (bold ? 1L << 19 : 0L) | bucket;
        Slot s = glyphs.get(key);
        if (s != null) return s;
        Glyph g = gl.glyph(cp, bucket, bold);
        s = new Slot();
        s.bucket = bucket;
        s.advance = g.advance;
        s.left = g.left;
        s.top = g.top;
        s.w = g.w;
        s.h = g.h;
        if (g.w > 0 && g.h > 0) {
            if (!place(s, g)) {
                // atlas full: start over (everything is rasterized again as it is drawn)
                flush();
                glyphs.clear();
                if (atlasSize < 2048) {
                    gl.deleteTexture(atlas);
                    atlas = 0;
                    atlasSize *= 2;
                }
                clearAtlas();
                if (!place(s, g)) s.w = 0;
            }
        }
        glyphs.put(key, s);
        return s;
    }

    private void clearAtlas() {
        if (atlas == 0) {
            atlas = gl.genTexture();
            if (atlasSize == 0) atlasSize = 1024;
        }
        gl.activeTexture(Gl.TEXTURE0 + 1);
        gl.bindTexture(Gl.TEXTURE_2D, atlas);
        ByteBuffer zero = ByteBuffer.allocateDirect(atlasSize * atlasSize);
        gl.pixelStorei(Gl.UNPACK_ALIGNMENT, 1);
        gl.texImage2D(Gl.TEXTURE_2D, 0, Gl.R8, atlasSize, atlasSize, Gl.RED, Gl.UNSIGNED_BYTE, zero);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MAG_FILTER, Gl.LINEAR);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MIN_FILTER, Gl.LINEAR);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_S, Gl.CLAMP_TO_EDGE);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_T, Gl.CLAMP_TO_EDGE);
        gl.activeTexture(Gl.TEXTURE0);
        shelfX = 1;
        shelfY = 1;
        shelfH = 0;
    }

    private ByteBuffer glyphBuf = ByteBuffer.allocateDirect(64 * 64);

    private boolean place(Slot s, Glyph g) {
        if (atlas == 0) clearAtlas();
        int w = g.w + 2, h = g.h + 2;
        if (w > atlasSize || h > atlasSize) return false;
        if (shelfX + w > atlasSize) {
            shelfX = 1;
            shelfY += shelfH;
            shelfH = 0;
        }
        if (shelfY + h > atlasSize) return false;
        int x = shelfX + 1, y = shelfY + 1;
        shelfX += w;
        shelfH = Math.max(shelfH, h);
        if (glyphBuf.capacity() < g.w * g.h) glyphBuf = ByteBuffer.allocateDirect(g.w * g.h * 2);
        glyphBuf.clear();
        glyphBuf.put(g.alpha, 0, g.w * g.h);
        glyphBuf.flip();
        gl.activeTexture(Gl.TEXTURE0 + 1);
        gl.bindTexture(Gl.TEXTURE_2D, atlas);
        gl.pixelStorei(Gl.UNPACK_ALIGNMENT, 1);
        gl.texSubImage2D(Gl.TEXTURE_2D, 0, x, y, g.w, g.h, Gl.RED, Gl.UNSIGNED_BYTE, glyphBuf);
        gl.activeTexture(Gl.TEXTURE0);
        s.u0 = x / (float) atlasSize;
        s.v0 = y / (float) atlasSize;
        s.u1 = (x + g.w) / (float) atlasSize;
        s.v1 = (y + g.h) / (float) atlasSize;
        return true;
    }

    @Override
    public void text(String s, float x, float y, float size, int align, boolean bold) {
        if (s == null || s.isEmpty() || size <= 0) return;
        int b = bucket(size * pxScale());
        float f = size / b;
        float w = width(s, b, bold) * f;
        float pen = align == ALIGN_CENTER ? x - w / 2 : (align == ALIGN_RIGHT ? x - w : x);
        int c = abgr(paint == M_SOLID ? color : gc0);
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            Slot g = glyph(cp, b, bold);
            if (g.w > 0) {
                prepare(6, 0);
                float x0 = pen + g.left * f, y0 = y + g.top * f, x1 = x0 + g.w * f, y1 = y0 + g.h * f;
                glyphV(x0, y0, g.u0, g.v0, c);
                glyphV(x1, y0, g.u1, g.v0, c);
                glyphV(x1, y1, g.u1, g.v1, c);
                glyphV(x0, y0, g.u0, g.v0, c);
                glyphV(x1, y1, g.u1, g.v1, c);
                glyphV(x0, y1, g.u0, g.v1, c);
            }
            pen += g.advance * f;
        }
    }

    private void glyphV(float lx, float ly, float u, float v, int c) {
        put(ma * lx + mc * ly + me, mb * lx + md * ly + mf, u, v, c, c, M_GLYPH);
    }

    private float width(String s, int b, boolean bold) {
        float w = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            w += glyph(cp, b, bold).advance;
        }
        return w;
    }

    @Override
    public float textWidth(String s, float size, boolean bold) {
        if (s == null || s.isEmpty() || size <= 0) return 0;
        int b = bucket(size * pxScale());
        return width(s, b, bold) * size / b;
    }

    // ------------------------------------------------------------------ layers

    private static final class Layer {
        int drawFbo, msFbo, colorRb, stencilRb, resolveFbo, tex, w, h;
    }

    private final ArrayList<Layer> layerPool = new ArrayList<Layer>();
    private int layerDepth;
    /** Samples of the screen (layers use the same, so their edges look alike). */
    public int samples = 4;

    private Layer layer(int i) {
        while (layerPool.size() <= i) layerPool.add(null);
        Layer l = layerPool.get(i);
        if (l != null && l.w == width && l.h == height) return l;
        if (l != null) deleteLayer(l);
        l = new Layer();
        l.w = width;
        l.h = height;
        l.tex = gl.genTexture();
        gl.bindTexture(Gl.TEXTURE_2D, l.tex);
        gl.texImage2D(Gl.TEXTURE_2D, 0, Gl.RGBA8, width, height, Gl.RGBA, Gl.UNSIGNED_BYTE, null);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MAG_FILTER, Gl.LINEAR);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MIN_FILTER, Gl.LINEAR);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_S, Gl.CLAMP_TO_EDGE);
        gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_T, Gl.CLAMP_TO_EDGE);
        l.resolveFbo = gl.genFramebuffer();
        gl.bindFramebuffer(Gl.FRAMEBUFFER, l.resolveFbo);
        gl.framebufferTexture2D(Gl.FRAMEBUFFER, Gl.COLOR_ATTACHMENT0, Gl.TEXTURE_2D, l.tex, 0);
        if (samples > 1) {
            l.msFbo = gl.genFramebuffer();
            gl.bindFramebuffer(Gl.FRAMEBUFFER, l.msFbo);
            l.colorRb = gl.genRenderbuffer();
            gl.bindRenderbuffer(Gl.RENDERBUFFER, l.colorRb);
            gl.renderbufferStorageMultisample(Gl.RENDERBUFFER, samples, Gl.RGBA8, width, height);
            gl.framebufferRenderbuffer(Gl.FRAMEBUFFER, Gl.COLOR_ATTACHMENT0, Gl.RENDERBUFFER, l.colorRb);
            l.stencilRb = gl.genRenderbuffer();
            gl.bindRenderbuffer(Gl.RENDERBUFFER, l.stencilRb);
            gl.renderbufferStorageMultisample(Gl.RENDERBUFFER, samples, Gl.DEPTH24_STENCIL8, width, height);
            gl.framebufferRenderbuffer(Gl.FRAMEBUFFER, Gl.DEPTH_STENCIL_ATTACHMENT, Gl.RENDERBUFFER, l.stencilRb);
            l.drawFbo = l.msFbo;
        } else {
            l.stencilRb = gl.genRenderbuffer();
            gl.bindRenderbuffer(Gl.RENDERBUFFER, l.stencilRb);
            gl.renderbufferStorage(Gl.RENDERBUFFER, Gl.DEPTH24_STENCIL8, width, height);
            gl.framebufferRenderbuffer(Gl.FRAMEBUFFER, Gl.DEPTH_STENCIL_ATTACHMENT, Gl.RENDERBUFFER, l.stencilRb);
            l.drawFbo = l.resolveFbo;
        }
        layerPool.set(i, l);
        return l;
    }

    private void deleteLayer(Layer l) {
        gl.deleteTexture(l.tex);
        gl.deleteFramebuffer(l.resolveFbo);
        if (l.msFbo != 0) gl.deleteFramebuffer(l.msFbo);
        if (l.colorRb != 0) gl.deleteRenderbuffer(l.colorRb);
        if (l.stencilRb != 0) gl.deleteRenderbuffer(l.stencilRb);
    }

    private final int[] strokeIds = new int[16];

    @Override
    public void beginLayer() {
        flush();
        Layer l = layer(layerDepth);
        if (layerDepth < strokeIds.length) strokeIds[layerDepth] = strokeId;
        layerDepth++;
        gl.bindFramebuffer(Gl.FRAMEBUFFER, l.drawFbo);
        gl.viewport(0, 0, width, height);
        boolean sc = appliedClip;
        if (sc) gl.disable(Gl.SCISSOR_TEST);
        gl.clearColor(0, 0, 0, 0);
        gl.clearStencil(0);
        gl.clear(Gl.COLOR_BUFFER_BIT | Gl.STENCIL_BUFFER_BIT);
        if (sc) gl.enable(Gl.SCISSOR_TEST);
        strokeId = 0;
    }

    @Override
    public void endLayer() {
        if (layerDepth <= 0) return;
        flush();
        layerDepth--;
        Layer l = layerPool.get(layerDepth);
        if (layerDepth < strokeIds.length) strokeId = strokeIds[layerDepth];
        boolean sc = appliedClip;
        if (sc) gl.disable(Gl.SCISSOR_TEST);
        if (l.msFbo != 0) {
            gl.bindFramebuffer(Gl.READ_FRAMEBUFFER, l.msFbo);
            gl.bindFramebuffer(Gl.DRAW_FRAMEBUFFER, l.resolveFbo);
            gl.blitFramebuffer(0, 0, width, height, 0, 0, width, height, Gl.COLOR_BUFFER_BIT, Gl.NEAREST);
        }
        gl.bindFramebuffer(Gl.FRAMEBUFFER, currentFbo());
        // composite in pixel space, untouched by the current transform, clip or opacity
        float sa = ma, sb = mb, sc2 = mc, sd = md, se = me, sf = mf, salpha = alpha;
        int sblend = blend;
        boolean sclip = clipOn;
        ma = 1;
        mb = mc = me = mf = 0;
        md = 1;
        alpha = 1;
        blend = BLEND_NORMAL;
        clipOn = false;
        drawTexture(l.tex, width, height, 0, 0, width, height, 0, 0, width, height, true);
        flush();
        ma = sa;
        mb = sb;
        mc = sc2;
        md = sd;
        me = se;
        mf = sf;
        alpha = salpha;
        blend = sblend;
        clipOn = sclip;
    }

    // ------------------------------------------------------------------ effects the canvas path has (done in 3D here)

    private GlPost post;
    /** The scene effect is open: its picture goes into a layer until endFx. */
    private boolean sceneOpen;
    /** Transform when the scene effect began (maps the positions of shock waves to pixels). */
    private float fxA, fxD, fxE, fxF;

    @Override
    public int fxLevel() {
        return FX_SHADERS;
    }

    @Override
    public boolean beginFx(int layer) {
        // the ground of the 3D world has its own water shader; only the whole picture is done here
        if (layer != Fx.SCENE || sceneOpen) return false;
        if (post == null) post = new GlPost(gl);
        if (!post.prepare(generation)) return false;
        beginLayer();
        sceneOpen = true;
        fxA = ma;
        fxD = md;
        fxE = me;
        fxF = mf;
        return true;
    }

    @Override
    public void endFx(int layer, Fx fx) {
        if (layer != Fx.SCENE || !sceneOpen || layerDepth <= 0) return;
        sceneOpen = false;
        flush();
        layerDepth--;
        Layer l = layerPool.get(layerDepth);
        if (layerDepth < strokeIds.length) strokeId = strokeIds[layerDepth];
        gl.disable(Gl.SCISSOR_TEST);
        if (l.msFbo != 0) {
            gl.bindFramebuffer(Gl.READ_FRAMEBUFFER, l.msFbo);
            gl.bindFramebuffer(Gl.DRAW_FRAMEBUFFER, l.resolveFbo);
            gl.blitFramebuffer(0, 0, width, height, 0, 0, width, height, Gl.COLOR_BUFFER_BIT, Gl.NEAREST);
        }
        post.run(l.tex, currentFbo(), width, height, fx, fx.shaders, fxA, fxD, fxE, fxF);
        resetState();
    }

    @Override
    public boolean imageLit(GImage img, float dx, float dy, float dw, float dh, GImage nrm, float nx, float ny, float nw, float nh,
                            CarLights lights) {
        return false;
    }
}
