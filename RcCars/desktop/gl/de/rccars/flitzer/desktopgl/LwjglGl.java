package de.rccars.flitzer.desktopgl;

import de.rccars.flitzer.core.GImage;
import de.rccars.flitzer.core.gl.Gl;
import de.rccars.flitzer.core.gl.Glyph;
import de.rccars.flitzer.desktop.J2DImage;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengles.GLES30;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;

/** {@link Gl} on LWJGL's OpenGL ES bindings (Mesa on the desktop test machine). */
public final class LwjglGl implements Gl {
    // ---- bookkeeping of live GPU objects (to find leaks on the desktop)
    private final java.util.HashMap<Integer, Long> texBytes = new java.util.HashMap<Integer, Long>(),
            bufBytes = new java.util.HashMap<Integer, Long>(), rbBytes = new java.util.HashMap<Integer, Long>();
    private final int[] boundTex = new int[32];
    private int unit, boundArray, boundElements, boundRb, programs, vaos, fbos;

    /** Live textures, buffers, renderbuffers (count and MB), programs, vertex arrays and framebuffers. */
    public String stats() {
        return String.format("textures %d (%.1f MB)  buffers %d (%.1f MB)  renderbuffers %d (%.1f MB)  programs %d  vaos %d  fbos %d",
                texBytes.size(), sum(texBytes) / 1048576.0, bufBytes.size(), sum(bufBytes) / 1048576.0, rbBytes.size(),
                sum(rbBytes) / 1048576.0, programs, vaos, fbos);
    }

    private static long sum(java.util.HashMap<Integer, Long> m) {
        long t = 0;
        for (long v : m.values()) t += v;
        return t;
    }

    private static final Font BASE = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    private static final Font BASE_BOLD = new Font(Font.SANS_SERIF, Font.BOLD, 12);
    private final FloatBuffer fb = BufferUtils.createFloatBuffer(4096);
    private final IntBuffer ib = BufferUtils.createIntBuffer(64);

    private static ByteBuffer bytes(Buffer data, int size) {
        if (data == null) return null;
        if (!(data instanceof ByteBuffer)) throw new IllegalArgumentException("byte buffers only");
        ByteBuffer d = ((ByteBuffer) data).duplicate();
        d.order(((ByteBuffer) data).order());
        if (size >= 0) d.limit(d.position() + size);
        return d;
    }

    @Override public void viewport(int x, int y, int w, int h) { GLES30.glViewport(x, y, w, h); }
    @Override public void scissor(int x, int y, int w, int h) { GLES30.glScissor(x, y, w, h); }
    @Override public void enable(int cap) { GLES30.glEnable(cap); }
    @Override public void disable(int cap) { GLES30.glDisable(cap); }
    @Override public void clearColor(float r, float g, float b, float a) { GLES30.glClearColor(r, g, b, a); }
    @Override public void clear(int mask) { GLES30.glClear(mask); }
    @Override public void clearDepthf(float d) { GLES30.glClearDepthf(d); }
    @Override public void clearStencil(int s) { GLES30.glClearStencil(s); }
    @Override public void depthFunc(int func) { GLES30.glDepthFunc(func); }
    @Override public void depthMask(boolean on) { GLES30.glDepthMask(on); }
    @Override public void colorMask(boolean r, boolean g, boolean b, boolean a) { GLES30.glColorMask(r, g, b, a); }
    @Override public void blendFunc(int src, int dst) { GLES30.glBlendFunc(src, dst); }
    @Override public void blendFuncSeparate(int a, int b, int c, int d) { GLES30.glBlendFuncSeparate(a, b, c, d); }
    @Override public void blendEquation(int mode) { GLES30.glBlendEquation(mode); }
    @Override public void cullFace(int face) { GLES30.glCullFace(face); }
    @Override public void frontFace(int dir) { GLES30.glFrontFace(dir); }
    @Override public void stencilFunc(int func, int ref, int mask) { GLES30.glStencilFunc(func, ref, mask); }
    @Override public void stencilOp(int fail, int zfail, int zpass) { GLES30.glStencilOp(fail, zfail, zpass); }
    @Override public void stencilMask(int mask) { GLES30.glStencilMask(mask); }
    @Override public void polygonOffset(float factor, float units) { GLES30.glPolygonOffset(factor, units); }

    @Override public int createShader(int type) { return GLES30.glCreateShader(type); }
    @Override public void shaderSource(int shader, String src) { GLES30.glShaderSource(shader, src); }
    @Override public void compileShader(int shader) { GLES30.glCompileShader(shader); }
    @Override public int getShaderi(int shader, int pname) { return GLES30.glGetShaderi(shader, pname); }
    @Override public String getShaderInfoLog(int shader) { return GLES30.glGetShaderInfoLog(shader); }
    @Override public int createProgram() { programs++; return GLES30.glCreateProgram(); }
    @Override public void attachShader(int program, int shader) { GLES30.glAttachShader(program, shader); }
    @Override public void bindAttribLocation(int program, int index, String name) { GLES30.glBindAttribLocation(program, index, name); }
    @Override public void linkProgram(int program) { GLES30.glLinkProgram(program); }
    @Override public int getProgrami(int program, int pname) { return GLES30.glGetProgrami(program, pname); }
    @Override public String getProgramInfoLog(int program) { return GLES30.glGetProgramInfoLog(program); }
    @Override public void useProgram(int program) { GLES30.glUseProgram(program); }
    @Override public int getUniformLocation(int program, String name) { return GLES30.glGetUniformLocation(program, name); }
    @Override public void deleteShader(int shader) { GLES30.glDeleteShader(shader); }
    @Override public void deleteProgram(int program) { if (program != 0) programs--; GLES30.glDeleteProgram(program); }
    @Override public void uniform1i(int loc, int v) { GLES30.glUniform1i(loc, v); }
    @Override public void uniform1f(int loc, float v) { GLES30.glUniform1f(loc, v); }
    @Override public void uniform2f(int loc, float x, float y) { GLES30.glUniform2f(loc, x, y); }
    @Override public void uniform3f(int loc, float x, float y, float z) { GLES30.glUniform3f(loc, x, y, z); }
    @Override public void uniform4f(int loc, float x, float y, float z, float w) { GLES30.glUniform4f(loc, x, y, z, w); }

    private FloatBuffer floats(float[] v, int offset, int n) {
        fb.clear();
        fb.put(v, offset, n);
        fb.flip();
        return fb;
    }

    @Override public void uniform3fv(int loc, int count, float[] v, int offset) { GLES30.glUniform3fv(loc, floats(v, offset, count * 3)); }
    @Override public void uniform4fv(int loc, int count, float[] v, int offset) { GLES30.glUniform4fv(loc, floats(v, offset, count * 4)); }
    @Override public void uniformMatrix4fv(int loc, int count, float[] m, int offset) { GLES30.glUniformMatrix4fv(loc, false, floats(m, offset, count * 16)); }

    @Override public int genBuffer() { int b = GLES30.glGenBuffers(); bufBytes.put(b, 0L); return b; }
    @Override public void deleteBuffer(int id) { bufBytes.remove(id); GLES30.glDeleteBuffers(id); }
    @Override public void bindBuffer(int target, int id) {
        if (target == ARRAY_BUFFER) boundArray = id;
        else if (target == ELEMENT_ARRAY_BUFFER) boundElements = id;
        GLES30.glBindBuffer(target, id);
    }

    @Override
    public void bufferData(int target, int size, Buffer data, int usage) {
        int b = target == ARRAY_BUFFER ? boundArray : (target == ELEMENT_ARRAY_BUFFER ? boundElements : 0);
        if (b != 0) bufBytes.put(b, (long) size);
        if (data == null) GLES30.glBufferData(target, (long) size, usage);
        else GLES30.glBufferData(target, bytes(data, size), usage);
    }

    @Override public void bufferSubData(int target, int offset, int size, Buffer data) { GLES30.glBufferSubData(target, offset, bytes(data, size)); }
    @Override public int genVertexArray() { vaos++; return GLES30.glGenVertexArrays(); }
    @Override public void deleteVertexArray(int id) { if (id != 0) vaos--; GLES30.glDeleteVertexArrays(id); }
    @Override public void bindVertexArray(int id) { GLES30.glBindVertexArray(id); }
    @Override public void enableVertexAttribArray(int index) { GLES30.glEnableVertexAttribArray(index); }
    @Override public void disableVertexAttribArray(int index) { GLES30.glDisableVertexAttribArray(index); }

    @Override
    public void vertexAttribPointer(int index, int size, int type, boolean normalized, int stride, int offset) {
        GLES30.glVertexAttribPointer(index, size, type, normalized, stride, (long) offset);
    }

    @Override public void vertexAttribDivisor(int index, int divisor) { GLES30.glVertexAttribDivisor(index, divisor); }
    @Override public void vertexAttrib4f(int index, float x, float y, float z, float w) { GLES30.glVertexAttrib4f(index, x, y, z, w); }
    @Override public void drawArrays(int mode, int first, int count) { GLES30.glDrawArrays(mode, first, count); }
    @Override public void drawElements(int mode, int count, int type, int offset) { GLES30.glDrawElements(mode, count, type, (long) offset); }
    @Override public void drawArraysInstanced(int mode, int first, int count, int n) { GLES30.glDrawArraysInstanced(mode, first, count, n); }
    @Override public void drawElementsInstanced(int mode, int count, int type, int offset, int n) { GLES30.glDrawElementsInstanced(mode, count, type, (long) offset, n); }

    @Override public int genTexture() { int t = GLES30.glGenTextures(); texBytes.put(t, 0L); return t; }
    @Override public void deleteTexture(int id) { texBytes.remove(id); GLES30.glDeleteTextures(id); }
    @Override public void bindTexture(int target, int id) { boundTex[unit] = id; GLES30.glBindTexture(target, id); }
    @Override public void activeTexture(int unit) { this.unit = (unit - TEXTURE0) & 31; GLES30.glActiveTexture(unit); }

    private static void texImage(int target, int level, int ifmt, int w, int h, int fmt, int type, Buffer data) {
        if (data == null) GLES30.glTexImage2D(target, level, ifmt, w, h, 0, fmt, type, (ByteBuffer) null);
        else if (data instanceof ByteBuffer) GLES30.glTexImage2D(target, level, ifmt, w, h, 0, fmt, type, (ByteBuffer) data);
        else if (data instanceof ShortBuffer) GLES30.glTexImage2D(target, level, ifmt, w, h, 0, fmt, type, (ShortBuffer) data);
        else if (data instanceof IntBuffer) GLES30.glTexImage2D(target, level, ifmt, w, h, 0, fmt, type, (IntBuffer) data);
        else if (data instanceof FloatBuffer) GLES30.glTexImage2D(target, level, ifmt, w, h, 0, fmt, type, (FloatBuffer) data);
        else throw new IllegalArgumentException();
    }

    @Override
    public void texImage2D(int target, int level, int ifmt, int w, int h, int fmt, int type, Buffer data) {
        if (level == 0 && boundTex[unit] != 0) texBytes.put(boundTex[unit], (long) w * h * 4);
        texImage(target, level, ifmt, w, h, fmt, type, data);
    }

    @Override
    public void texSubImage2D(int target, int level, int x, int y, int w, int h, int fmt, int type, Buffer data) {
        if (data instanceof ByteBuffer) GLES30.glTexSubImage2D(target, level, x, y, w, h, fmt, type, (ByteBuffer) data);
        else if (data instanceof ShortBuffer) GLES30.glTexSubImage2D(target, level, x, y, w, h, fmt, type, (ShortBuffer) data);
        else if (data instanceof IntBuffer) GLES30.glTexSubImage2D(target, level, x, y, w, h, fmt, type, (IntBuffer) data);
        else if (data instanceof FloatBuffer) GLES30.glTexSubImage2D(target, level, x, y, w, h, fmt, type, (FloatBuffer) data);
        else throw new IllegalArgumentException();
    }

    @Override public void texParameteri(int target, int pname, int param) { GLES30.glTexParameteri(target, pname, param); }
    @Override public void generateMipmap(int target) { GLES30.glGenerateMipmap(target); }
    @Override public void pixelStorei(int pname, int param) { GLES30.glPixelStorei(pname, param); }

    @Override public int genFramebuffer() { fbos++; return GLES30.glGenFramebuffers(); }
    @Override public void deleteFramebuffer(int id) { if (id != 0) fbos--; GLES30.glDeleteFramebuffers(id); }
    @Override public void bindFramebuffer(int target, int id) { GLES30.glBindFramebuffer(target, id); }
    @Override public void framebufferTexture2D(int target, int att, int tt, int tex, int level) { GLES30.glFramebufferTexture2D(target, att, tt, tex, level); }
    @Override public void framebufferRenderbuffer(int target, int att, int rbt, int rb) { GLES30.glFramebufferRenderbuffer(target, att, rbt, rb); }
    @Override public int checkFramebufferStatus(int target) { return GLES30.glCheckFramebufferStatus(target); }
    @Override public int genRenderbuffer() { int r = GLES30.glGenRenderbuffers(); rbBytes.put(r, 0L); return r; }
    @Override public void deleteRenderbuffer(int id) { rbBytes.remove(id); GLES30.glDeleteRenderbuffers(id); }
    @Override public void bindRenderbuffer(int target, int id) { boundRb = id; GLES30.glBindRenderbuffer(target, id); }
    @Override public void renderbufferStorage(int target, int fmt, int w, int h) { if (boundRb != 0) rbBytes.put(boundRb, (long) w * h * 4); GLES30.glRenderbufferStorage(target, fmt, w, h); }
    @Override public void renderbufferStorageMultisample(int target, int s, int fmt, int w, int h) { if (boundRb != 0) rbBytes.put(boundRb, (long) w * h * 4 * Math.max(1, s)); GLES30.glRenderbufferStorageMultisample(target, s, fmt, w, h); }

    @Override
    public void blitFramebuffer(int sx0, int sy0, int sx1, int sy1, int dx0, int dy0, int dx1, int dy1, int mask, int filter) {
        GLES30.glBlitFramebuffer(sx0, sy0, sx1, sy1, dx0, dy0, dx1, dy1, mask, filter);
    }

    @Override
    public void drawBuffers(int n, int[] bufs) {
        ib.clear();
        ib.put(bufs, 0, n);
        ib.flip();
        GLES30.glDrawBuffers(ib);
    }

    @Override
    public void invalidateFramebuffer(int target, int n, int[] att) {
        ib.clear();
        ib.put(att, 0, n);
        ib.flip();
        GLES30.glInvalidateFramebuffer(target, ib);
    }

    @Override
    public void readPixels(int x, int y, int w, int h, int fmt, int type, Buffer data) {
        GLES30.glReadPixels(x, y, w, h, fmt, type, (ByteBuffer) data);
    }

    @Override public int getError() { return GLES30.glGetError(); }
    @Override public String getString(int name) { return GLES30.glGetString(name); }
    @Override public int getInteger(int pname) { return GLES30.glGetInteger(pname); }

    // ------------------------------------------------------------------ platform services

    @Override
    public void uploadImage(GImage img) {
        BufferedImage bi = ((J2DImage) img).image();
        int w = bi.getWidth(), h = bi.getHeight();
        int[] px = bi.getRGB(0, 0, w, h, null, 0, w);
        boolean opaque = bi.getType() == BufferedImage.TYPE_INT_RGB;
        ByteBuffer b = BufferUtils.createByteBuffer(w * h * 4);
        for (int p : px) {
            int a = opaque ? 255 : (p >>> 24);
            int r = (p >> 16) & 255, g = (p >> 8) & 255, bl = p & 255;
            if (a < 255) {
                r = (r * a + 127) / 255;
                g = (g * a + 127) / 255;
                bl = (bl * a + 127) / 255;
            }
            b.put((byte) r).put((byte) g).put((byte) bl).put((byte) a);
        }
        b.flip();
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 4);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, b);
    }

    @Override
    public Glyph glyph(int codepoint, float sizePx, boolean bold) {
        Font f = (bold ? BASE_BOLD : BASE).deriveFont(sizePx);
        FontRenderContext frc = new FontRenderContext(null, true, true);
        GlyphVector gv = f.createGlyphVector(frc, new String(Character.toChars(codepoint)));
        Glyph g = new Glyph();
        g.advance = (float) gv.getGlyphMetrics(0).getAdvanceX();
        Rectangle pb = gv.getPixelBounds(frc, 0, 0);
        if (pb.width <= 0 || pb.height <= 0 || Character.isWhitespace(codepoint)) return g;
        int pad = 1;
        int w = pb.width + 2 * pad, h = pb.height + 2 * pad;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(java.awt.Color.WHITE);
        g2.drawGlyphVector(gv, pad - pb.x, pad - pb.y);
        g2.dispose();
        g.w = w;
        g.h = h;
        g.left = pb.x - pad;
        g.top = pb.y - pad;
        g.alpha = new byte[w * h];
        img.getRaster().getDataElements(0, 0, w, h, g.alpha);
        return g;
    }
}
